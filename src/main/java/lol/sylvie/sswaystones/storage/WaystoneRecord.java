/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import lol.sylvie.sswaystones.util.HashUtil;
import lol.sylvie.sswaystones.util.WaystoneNames;
import lol.sylvie.sswaystones.util.WaystonePermission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A waystone of the world, and what a player may do with it. */
public final class WaystoneRecord {
    // The settings can change: a default value would be shared by every waystone without any
    public static final Codec<WaystoneRecord> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(UUIDUtil.AUTHLIB_CODEC.fieldOf("waystone_owner").forGetter(WaystoneRecord::getOwnerUUID),
                    Codec.STRING.fieldOf("waystone_owner_name").forGetter(WaystoneRecord::getOwnerName),
                    Codec.STRING.fieldOf("waystone_name").forGetter(WaystoneRecord::getWaystoneName),
                    BlockPos.CODEC.fieldOf("position").forGetter(WaystoneRecord::getPos),
                    Level.RESOURCE_KEY_CODEC.fieldOf("world").forGetter(WaystoneRecord::getWorldKey),
                    AccessSettings.CODEC.optionalFieldOf("access_settings")
                            .forGetter(record -> Optional.of(record.getAccessSettings())),
                    BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon", Items.PLAYER_HEAD)
                            .forGetter(WaystoneRecord::getIcon),
                    Codec.BOOL.optionalFieldOf("show_name", false).forGetter(WaystoneRecord::isNameShown))
            .apply(instance, WaystoneRecord::decode));

    private final BlockPos pos;
    private final ResourceKey<Level> world;
    private final String hash;
    private final AccessSettings accessSettings;
    private UUID owner;
    private String ownerName;
    private String waystoneName;
    private Item icon;
    private boolean nameShown = false;

    /**
     * @param icon
     *            the head of the owner when there is none
     */
    public WaystoneRecord(UUID owner, String ownerName, String waystoneName, BlockPos pos, ResourceKey<Level> world,
            AccessSettings accessSettings, @Nullable Item icon) {
        this.pos = pos;
        this.world = world;
        this.hash = HashUtil.getHash(pos, world);
        this.accessSettings = accessSettings;
        this.owner = owner;
        this.ownerName = ownerName;
        this.setWaystoneName(waystoneName);
        this.icon = icon == null ? Items.PLAYER_HEAD : icon;
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static WaystoneRecord decode(UUID owner, String ownerName, String waystoneName, BlockPos pos,
            ResourceKey<Level> world, Optional<AccessSettings> accessSettings, Item icon, boolean nameShown) {
        WaystoneRecord record = new WaystoneRecord(owner, ownerName, waystoneName, pos, world,
                accessSettings.orElseGet(AccessSettings::new), icon);
        record.setNameShown(nameShown);
        return record;
    }

    public boolean canPlayerAccess(ServerPlayer player) {
        return WaystoneStorage.getServerState(player).isShownAll(player) || accessSettings.isServerOwned()
                || accessSettings.getMode().allows(this.isOwner(player), accessSettings.isInvited(player.getUUID()),
                        this.isDiscoveredBy(player));
    }

    /** Unlike travelling to it, using a waystone in front of you is only refused when it is private. */
    public boolean canPlayerOpen(ServerPlayer player) {
        return accessSettings.getMode() != AccessMode.PRIVATE || this.canPlayerAccess(player)
                || this.canPlayerEdit(player);
    }

    /** Forgetting only makes sense when having found the waystone is what gives access. */
    public boolean canPlayerForget(ServerPlayer player) {
        return !accessSettings.isServerOwned() && accessSettings.getMode() == AccessMode.DISCOVER
                && !this.isOwner(player) && this.isDiscoveredBy(player);
    }

    public boolean canPlayerEdit(ServerPlayer player) {
        return this.isOwner(player) || WaystonePermission.MANAGER.isGrantedTo(player);
    }

    public boolean isOwner(ServerPlayer player) {
        return owner.equals(player.getUUID());
    }

    private boolean isDiscoveredBy(ServerPlayer player) {
        return WaystoneStorage.getPlayerState(player).hasDiscovered(hash);
    }

    /** In blocks, or empty in another dimension. */
    public OptionalDouble getDistance(ServerPlayer player) {
        return player.level().dimension().equals(world)
                ? OptionalDouble.of(Math.sqrt(player.distanceToSqr(Vec3.atBottomCenterOf(pos))))
                : OptionalDouble.empty();
    }

    /** Where the waystone is, for the operators. */
    public String asString() {
        return HashUtil.waystoneIdentifier(pos, world);
    }

    /** What the saves and the players know the waystone by. */
    public String getHash() {
        return hash;
    }

    public BlockPos getPos() {
        return pos;
    }

    public ResourceKey<Level> getWorldKey() {
        return world;
    }

    /** Nothing when the mod which adds the dimension is gone. */
    public @Nullable ServerLevel getWorld(MinecraftServer server) {
        return server.getLevel(world);
    }

    public AccessSettings getAccessSettings() {
        return accessSettings;
    }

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
        this.waystoneName = waystoneName.substring(0, Math.min(waystoneName.length(), WaystoneNames.MAX_LENGTH));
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
}
