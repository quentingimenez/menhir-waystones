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
import java.util.OptionalDouble;
import java.util.UUID;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import lol.sylvie.sswaystones.util.HashUtil;
import lol.sylvie.sswaystones.util.WaystoneNames;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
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
    private boolean nameShown = false;

    public static final Codec<WaystoneRecord> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(UUIDUtil.AUTHLIB_CODEC.fieldOf("waystone_owner").forGetter(WaystoneRecord::getOwnerUUID),
                    Codec.STRING.fieldOf("waystone_owner_name").forGetter(WaystoneRecord::getOwnerName),
                    Codec.STRING.fieldOf("waystone_name").forGetter(WaystoneRecord::getWaystoneName),
                    BlockPos.CODEC.fieldOf("position").forGetter(WaystoneRecord::getPos),
                    Level.RESOURCE_KEY_CODEC.fieldOf("world").forGetter(WaystoneRecord::getWorldKey),
                    AccessSettings.CODEC.optionalFieldOf("access_settings")
                            .forGetter((i) -> Optional.of(i.getAccessSettings())),
                    BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon", Items.PLAYER_HEAD)
                            .forGetter(WaystoneRecord::getIcon),
                    Codec.BOOL.optionalFieldOf("show_name", false).forGetter(WaystoneRecord::isNameShown))
            .apply(instance, WaystoneRecord::new));

    // Optional fields share the same instance of a default value, so we have to use
    // this weird workaround
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private WaystoneRecord(UUID owner, String ownerName, String waystoneName, BlockPos pos, ResourceKey<Level> world,
            Optional<AccessSettings> accessSettings, Item icon, boolean nameShown) {
        this(owner, ownerName, waystoneName, pos, world, accessSettings.orElseGet(AccessSettings::new), icon);
        this.nameShown = nameShown;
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

    /** In blocks, or empty in another dimension. */
    public OptionalDouble getDistance(ServerPlayer player) {
        return player.level().dimension().equals(world)
                ? OptionalDouble.of(Math.sqrt(player.distanceToSqr(Vec3.atBottomCenterOf(pos))))
                : OptionalDouble.empty();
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
        waystoneName = waystoneName.substring(0, Math.min(waystoneName.length(), WaystoneNames.MAX_LENGTH));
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

    /** Whether the name floats above the waystone. */
    public boolean isNameShown() {
        return nameShown;
    }

    public void setNameShown(boolean nameShown) {
        this.nameShown = nameShown;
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
