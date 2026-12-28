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

    public WaystoneRecord(UUID owner, String ownerName, String waystoneName, BlockPos pos, ResourceKey<Level> world,
            AccessSettings accessSettings, Item icon) {
        this.pos = pos;
        this.world = world;
        this.hash = HashUtil.getHash(pos, world);
        this.accessSettings = accessSettings;
        this.owner = owner;
        this.ownerName = ownerName;
        this.setWaystoneName(waystoneName);
        this.icon = icon;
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
        if (WaystoneStorage.getServerState(player).isShownAll(player) || accessSettings.isServerOwned())
            return true;
        PlayerData data = WaystoneStorage.getPlayerState(player);
        return this.isOwner(player)
                ? !data.isHidden(hash)
                : accessSettings.getMode().allows(accessSettings.isInvited(player.getUUID()), data.hasDiscovered(hash));
    }

    /** Unlike travelling to it, using a waystone in front of you is only refused when it is private. */
    public boolean canPlayerOpen(ServerPlayer player) {
        return accessSettings.getMode() != AccessMode.PRIVATE || this.canPlayerAccess(player)
                || this.canPlayerEdit(player);
    }

    /**
     * Forgetting only makes sense when having found the waystone is what gives access. Owners can forget theirs when
     * it is still of use to someone.
     */
    public boolean canPlayerForget(ServerPlayer player) {
        if (accessSettings.isServerOwned())
            return false;
        PlayerData data = WaystoneStorage.getPlayerState(player);
        return this.isOwner(player)
                ? !data.isHidden(hash) && this.isShared(WaystoneStorage.getServerState(player))
                : accessSettings.getMode() == AccessMode.DISCOVER && data.hasDiscovered(hash);
    }

    private boolean isShared(WaystoneStorage storage) {
        return switch (accessSettings.getMode()) {
            case DISCOVER -> storage.getPlayers().entrySet().stream()
                    .anyMatch(player -> !player.getKey().equals(owner) && player.getValue().hasDiscovered(hash));
            case PUBLIC -> true;
            case PRIVATE -> accessSettings.getInvited().stream().anyMatch(guest -> !guest.id().equals(owner));
        };
    }

    /** Takes the waystone out of the list of the player, until they touch it again. */
    public void forget(ServerPlayer player) {
        PlayerData data = WaystoneStorage.getPlayerState(player);
        if (this.isOwner(player))
            data.hide(hash);
        else
            data.forget(hash);
    }

    public boolean canPlayerEdit(ServerPlayer player) {
        return this.isOwner(player) || WaystonePermission.MANAGER.isGrantedTo(player);
    }

    /** The players the owner gave access to may break the waystone too: having found it is not enough. */
    public boolean canPlayerBreak(ServerPlayer player) {
        if (accessSettings.isServerOwned())
            return WaystonePermission.CREATE_SERVER.isGrantedTo(player);
        return this.canPlayerEdit(player)
                || accessSettings.getMode().allows(accessSettings.isInvited(player.getUUID()), false);
    }

    public boolean isOwner(ServerPlayer player) {
        return owner.equals(player.getUUID());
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
