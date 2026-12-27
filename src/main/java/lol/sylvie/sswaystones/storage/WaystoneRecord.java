/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import lol.sylvie.sswaystones.util.HashUtil;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.IdentifierException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WaystoneRecord {
    private UUID owner;
    private String ownerName;
    private String waystoneName;
    private final BlockPos pos; // Must be final as the hash is calculated based on pos and world
    private final ResourceKey<Level> world;
    private final AccessSettings accessSettings;
    private Item icon;

    public static final Codec<WaystoneRecord> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(UUIDUtil.AUTHLIB_CODEC.fieldOf("waystone_owner").forGetter(WaystoneRecord::getOwnerUUID),
                    Codec.STRING.fieldOf("waystone_owner_name").forGetter(WaystoneRecord::getOwnerName),
                    Codec.STRING.fieldOf("waystone_name").forGetter(WaystoneRecord::getWaystoneName),
                    BlockPos.CODEC.fieldOf("position").forGetter(WaystoneRecord::getPos),
                    Level.RESOURCE_KEY_CODEC.fieldOf("world").forGetter(WaystoneRecord::getWorldKey),
                    AccessSettings.CODEC.optionalFieldOf("access_settings")
                            .forGetter((i) -> Optional.of(i.getAccessSettings())),
                    BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon", Items.PLAYER_HEAD)
                            .forGetter(WaystoneRecord::getIcon))
            .apply(instance, WaystoneRecord::new));

    // Optional fields share the same instance of a default value, so we have to use
    // this weird workaround
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private WaystoneRecord(UUID owner, String ownerName, String waystoneName, BlockPos pos, ResourceKey<Level> world,
            Optional<AccessSettings> accessSettings, Item icon) {
        this(owner, ownerName, waystoneName, pos, world, accessSettings.orElseGet(AccessSettings::new), icon);
    }

    public WaystoneRecord(UUID owner, String ownerName, String waystoneName, BlockPos pos, ResourceKey<Level> world,
            AccessSettings accessSettings, Item icon) {
        this.owner = owner;
        this.ownerName = ownerName;
        this.setWaystoneName(waystoneName); // Limits waystone name
        this.pos = pos;
        this.world = world;
        this.accessSettings = accessSettings;
        this.icon = icon == null ? Items.PLAYER_HEAD : icon;
    }

    public void handleTeleport(ServerPlayer player) {
        Level world = player.level();
        MinecraftServer server = world.getServer();
        assert server != null;

        // Run on main thread to avoid a race condition for Geyser players
        if (!server.isSameThread()) {
            server.execute(() -> handleTeleport(player));
            return;
        }

        // The access may have changed while the menu was open
        if (!this.canPlayerAccess(player)) {
            player.sendOverlayMessage(
                    Component.translatable("error.sswaystones.private_waystone").withStyle(ChatFormatting.RED));
            return;
        }

        Configuration.Instance config = Waystones.configuration.getInstance();

        // Experience cost
        int requiredXp = getXpCost(player);
        if (requiredXp > 0) {
            if (player.experienceLevel < requiredXp) {
                player.sendOverlayMessage(
                        Component.translatable("error.sswaystones.not_enough_xp", requiredXp - player.experienceLevel)
                                .withStyle(ChatFormatting.RED));
                return;
            } else {
                player.giveExperienceLevels(Math.min(-requiredXp, 0)); // Stop negative values from adding xp
            }
        }

        // This may happen if someone has a waystone in a dimension from a mod that is
        // no longer present
        ServerLevel targetWorld = this.getWorld(server);
        if (targetWorld == null) {
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.no_dimension").withStyle(ChatFormatting.RED));
            return;
        }

        // Remove invalid waystones
        BlockPos target = this.getPos();
        if (!(targetWorld.getBlockState(target).getBlock() instanceof WaystoneBlock) && config.removeInvalidWaystones) {
            WaystoneStorage.getServerState(server).destroyWaystone(this);
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.invalid_waystone").withStyle(ChatFormatting.RED));
            return;
        }

        if (config.safeTeleport) {
            // Remove any blocks trying to suffocate the player except those marked as
            // unremoveable
            List<Block> unremoveableBlocks = config.safeTeleportUnremovableBlocks.stream().map(x -> {
                try {
                    Identifier id = Identifier.parse(x);
                    return BuiltInRegistries.BLOCK.getValue(id);
                } catch (IdentifierException ignored) {
                }
                return null;
            }).toList();
            BlockPos head = target.offset(0, 1, 0);
            BlockState headState = targetWorld.getBlockState(head);
            if (!headState.getCollisionShape(targetWorld, head).isEmpty()) {
                if (headState.getDestroySpeed(targetWorld, head) != -1
                        && !unremoveableBlocks.contains(headState.getBlock())) {
                    server.executeIfPossible(() -> targetWorld.destroyBlock(head, true));
                }
            }

            // Make sure there is a platform beneath the waystone
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos ground = this.pos.offset(x, -1, z);
                    if (targetWorld.getBlockState(ground).isAir()) {
                        targetWorld.setBlockAndUpdate(ground, Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }

        // Search for a suitable teleport location
        List<Vec3i> positionChecks = List.of(new Vec3i(-1, -1, 0), new Vec3i(1, -1, 0), new Vec3i(0, -1, -1),
                new Vec3i(0, -1, 1), new Vec3i(-1, -1, -1), new Vec3i(1, -1, 1), new Vec3i(1, -1, -1),
                new Vec3i(-1, -1, 1));

        for (Vec3i checkPos : positionChecks) {
            BlockPos ground = target.offset(checkPos);
            BlockPos feet = ground.offset(0, 1, 0);
            BlockPos head = feet.offset(0, 1, 0);

            if (!targetWorld.getBlockState(ground).getCollisionShape(targetWorld, ground).isEmpty()
                    && targetWorld.getBlockState(feet).getCollisionShape(targetWorld, feet).isEmpty()
                    && targetWorld.getBlockState(head).getCollisionShape(targetWorld, head).isEmpty()) {
                target = feet;
                break;
            }
        }

        // Teleport!
        Vec3 center = Vec3.atBottomCenterOf(target);
        player.teleportTo(targetWorld, center.x(), center.y(), center.z(), Set.of(), player.getYRot(), player.getXRot(),
                false);
        targetWorld.playSound(null, target, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1f, 1f);
        targetWorld.sendParticles(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1f), center.x(),
                center.y() + 1f, center.z(), 16, 0.5d, 0.5d, 0.5d, 0.1d);
    }

    public boolean canPlayerAccess(ServerPlayer player) {
        if (ViewerUtil.mayAccessAll.contains(player.getUUID())
                && WaystonePermissions.checkOrLevel(player, WaystonePermissions.SHOW_ALL, PermissionLevel.ADMINS))
            return true;

        return accessSettings.isServerOwned() || accessSettings.getMode().allows(this.isOwner(player),
                accessSettings.isInvited(player.getUUID()), this.isDiscoveredBy(player));
    }

    // Unlike travelling to it, using a waystone in front of you is only refused
    // when
    // it is private
    public boolean canPlayerOpen(ServerPlayer player) {
        return accessSettings.getMode() != AccessMode.PRIVATE || this.canPlayerAccess(player)
                || this.canPlayerEdit(player);
    }

    // Forgetting only makes sense when having found the waystone is what gives
    // access
    public boolean canPlayerForget(ServerPlayer player) {
        return !accessSettings.isServerOwned() && accessSettings.getMode() == AccessMode.DISCOVER
                && !this.isOwner(player) && this.isDiscoveredBy(player);
    }

    private boolean isOwner(ServerPlayer player) {
        return this.getOwnerUUID().equals(player.getUUID());
    }

    private boolean isDiscoveredBy(ServerPlayer player) {
        return WaystoneStorage.getPlayerState(player).discoveredWaystones.contains(this.getHash());
    }

    public boolean canPlayerEdit(ServerPlayer player) {
        return this.isOwner(player)
                || WaystonePermissions.checkOrLevel(player, WaystonePermissions.MANAGER, PermissionLevel.ADMINS);
    }

    public int getXpCost(ServerPlayer player) {
        Configuration.Instance config = Waystones.configuration.getInstance();
        if (player.isCreative())
            return 0;
        return player.level().dimension().equals(this.getWorldKey()) ? config.xpCost : config.crossDimensionXpCost;
    }

    public ItemStack getIconOrHead(@Nullable MinecraftServer server) {
        if (icon != null && icon != Items.PLAYER_HEAD)
            return icon.getDefaultInstance();

        ItemStack head = Items.PLAYER_HEAD.getDefaultInstance();
        head.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(this.getOwnerUUID()));
        head.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.PROFILE, true));
        return head;
    }

    // Getters and setters
    public UUID getOwnerUUID() {
        return owner;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwner(Player player) {
        this.owner = player.getUUID();
        this.ownerName = player.getGameProfile().name();
    }

    public String getWaystoneName() {
        return waystoneName;
    }

    public void setWaystoneName(String waystoneName) {
        waystoneName = waystoneName.substring(0, Math.min(waystoneName.length(), 32));
        this.waystoneName = waystoneName;
    }

    public BlockPos getPos() {
        return pos;
    }

    public ResourceKey<Level> getWorldKey() {
        return world;
    }

    public AccessSettings getAccessSettings() {
        return accessSettings;
    }

    public Item getIcon() {
        return icon;
    }

    public void setIcon(Item icon) {
        this.icon = icon;
    }

    public static class AccessSettings {
        private AccessMode mode;
        private boolean server; // Hides the actual owner, open to everyone and unbreakable
        private final Map<UUID, NameAndId> invited = new LinkedHashMap<>();

        // "global" and "team" are what the original mod reads and writes: keeping them
        // lets both versions open the same world
        public static final Codec<AccessSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("global").forGetter(settings -> settings.mode == AccessMode.PUBLIC),
                Codec.BOOL.fieldOf("server").forGetter(AccessSettings::isServerOwned),
                Codec.STRING.fieldOf("team").forGetter(settings -> ""),
                Codec.BOOL.optionalFieldOf("private", false).forGetter(settings -> settings.mode == AccessMode.PRIVATE),
                NameAndId.CODEC.listOf().optionalFieldOf("invited", List.of()).forGetter(AccessSettings::getInvited))
                .apply(instance, AccessSettings::decode));

        public AccessSettings() {
            this(AccessMode.DISCOVER, false, List.of());
        }

        public AccessSettings(AccessMode mode, boolean server, List<NameAndId> invited) {
            this.mode = mode;
            this.server = server;
            invited.forEach(player -> this.invited.put(player.id(), player));
        }

        private static AccessSettings decode(boolean global, boolean server, String team, boolean privateAccess,
                List<NameAndId> invited) {
            AccessMode mode = privateAccess ? AccessMode.PRIVATE : global ? AccessMode.PUBLIC : AccessMode.DISCOVER;
            return new AccessSettings(mode, server, invited);
        }

        public AccessMode getMode() {
            return mode;
        }

        public void setMode(AccessMode mode) {
            this.mode = mode;
        }

        public boolean isServerOwned() {
            return server;
        }

        public void setServerOwned(boolean server) {
            this.server = server;
        }

        public List<NameAndId> getInvited() {
            return List.copyOf(invited.values());
        }

        public boolean isInvited(UUID player) {
            return invited.containsKey(player);
        }

        public void setInvited(NameAndId player, boolean isInvited) {
            if (isInvited)
                invited.put(player.id(), player);
            else
                invited.remove(player.id());
        }
    }

    public String asString() {
        return HashUtil.waystoneIdentifier(pos, world);
    }

    public String getHash() {
        return HashUtil.getHash(this);
    }

    public Component getWaystoneText() {
        return Component.literal(this.getWaystoneName());
    }

    public ServerLevel getWorld(MinecraftServer server) {
        return server.getLevel(this.getWorldKey());
    }
}
