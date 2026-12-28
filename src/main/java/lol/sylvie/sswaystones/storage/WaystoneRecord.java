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
import java.util.stream.Stream;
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
import net.minecraft.server.players.NameAndId;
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

    /** Whether the waystone is in the list of the player. */
    public boolean canPlayerAccess(ServerPlayer player) {
        WaystoneStorage storage = WaystoneStorage.getServerState(player);
        if (storage.isShownAll(player) || accessSettings.isServerOwned())
            return true;
        PlayerData data = WaystoneStorage.getPlayerState(player);
        // Without anybody else, the owner is the last one who can find it
        if (this.isOwner(player))
            return !data.isHidden(hash) || !this.isShared(storage);
        return accessSettings.getMode().allows(this.isGuest(player) && !data.isHidden(hash), data.hasDiscovered(hash));
    }

    /** Unlike travelling to it, using a waystone in front of you is only refused when it is private. */
    public boolean canPlayerOpen(ServerPlayer player) {
        return accessSettings.getMode() != AccessMode.PRIVATE || this.canPlayerAccess(player) || this.isGuest(player)
                || this.canPlayerEdit(player);
    }

    /**
     * Forgetting only makes sense when the waystone would leave the list. The last one who has it has to break it, or
     * nobody would find it again.
     */
    public boolean canPlayerForget(ServerPlayer player) {
        if (accessSettings.isServerOwned())
            return false;
        WaystoneStorage storage = WaystoneStorage.getServerState(player);
        PlayerData data = WaystoneStorage.getPlayerState(player);
        if (this.isOwner(player))
            return !data.isHidden(hash) && this.isShared(storage);
        return switch (accessSettings.getMode()) {
            // The owner gets it back after the last one
            case DISCOVER -> data.hasDiscovered(hash);
            case PUBLIC -> false;
            case PRIVATE ->
                this.isGuest(player) && !data.isHidden(hash) && this.isPrivatelyListed(storage, player.getUUID());
        };
    }

    private boolean isGuest(ServerPlayer player) {
        return accessSettings.isInvited(player.getUUID());
    }

    /** Whether somebody else than the owner has it. */
    private boolean isShared(WaystoneStorage storage) {
        return switch (accessSettings.getMode()) {
            case DISCOVER -> storage.getPlayers().entrySet().stream()
                    .anyMatch(player -> !player.getKey().equals(owner) && player.getValue().hasDiscovered(hash));
            case PUBLIC -> true;
            case PRIVATE -> this.isPrivatelyListed(storage, owner);
        };
    }

    /** Whether the owner or a guest has it, without counting one of them. */
    private boolean isPrivatelyListed(WaystoneStorage storage, UUID except) {
        return Stream.concat(Stream.of(owner), accessSettings.getInvited().stream().map(NameAndId::id))
                .filter(player -> !player.equals(except)).anyMatch(player -> {
                    PlayerData data = storage.getPlayers().get(player);
                    return data == null || !data.isHidden(hash);
                });
    }

    /** Takes the waystone out of the list of the player, until they touch it again. */
    public void forget(ServerPlayer player) {
        // They may have been asked a while ago
        if (!this.canPlayerForget(player))
            return;
        PlayerData data = WaystoneStorage.getPlayerState(player);
        if (this.isOwner(player) || accessSettings.getMode() == AccessMode.PRIVATE)
            data.hide(hash);
        else
            data.forget(hash);
    }

    /** An invitation puts the waystone in the list of the guest, even if they forgot it before. */
    public void setInvited(WaystoneStorage storage, NameAndId guest, boolean invited) {
        accessSettings.setInvited(guest, invited);
        PlayerData data = storage.getPlayers().get(guest.id());
        if (invited && data != null)
            data.show(hash);
    }

    public boolean canPlayerEdit(ServerPlayer player) {
        if (WaystonePermission.MANAGER.isGrantedTo(player))
            return true;
        return accessSettings.isServerOwned()
                ? WaystonePermission.CREATE_SERVER.isGrantedTo(player)
                : this.isOwner(player);
    }

    /** The players the owner gave access to may break the waystone too: having found it is not enough. */
    public boolean canPlayerBreak(ServerPlayer player) {
        if (accessSettings.isServerOwned())
            return WaystonePermission.CREATE_SERVER.isGrantedTo(player);
        return this.canPlayerEdit(player) || accessSettings.getMode().allows(this.isGuest(player), false);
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

    /** Players may change their name. */
    public void refreshOwnerName(Player player) {
        this.ownerName = player.getGameProfile().name();
    }

    /** The former owner stays invited: they may live next to it. */
    public void setOwner(ServerPlayer player) {
        accessSettings.setInvited(new NameAndId(owner, ownerName), true);
        this.owner = player.getUUID();
        this.refreshOwnerName(player);
        accessSettings.setInvited(player.nameAndId(), false);
        WaystoneStorage.getPlayerState(player).show(hash);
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
