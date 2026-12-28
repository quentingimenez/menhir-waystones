/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.util.WaystonePermission;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

/** The waystones of the world and what each player knows about them, saved with the world. */
public class WaystoneStorage extends SavedData {
    public static final Codec<WaystoneStorage> CODEC = RecordCodecBuilder.create(instance -> instance
            .group(Codec.unboundedMap(Codec.STRING, WaystoneRecord.CODEC).fieldOf("waystones")
                    .forGetter(WaystoneStorage::getWaystones),
                    Codec.unboundedMap(UUIDUtil.AUTHLIB_CODEC, PlayerData.CODEC).fieldOf("players")
                            .forGetter(WaystoneStorage::getPlayers),
                    // Missing from the saves of the original mod
                    Codec.INT.optionalFieldOf("last_number", 0).forGetter(storage -> storage.lastNumber))
            .apply(instance, WaystoneStorage::new));
    public static final SavedDataType<WaystoneStorage> TYPE = new SavedDataType<>(Waystones.id("waystones"),
            WaystoneStorage::new, CODEC, null);

    private final Map<String, WaystoneRecord> waystones;
    private final Map<UUID, PlayerData> players;
    private int lastNumber;
    // Not saved: operators have to ask again after a restart
    private final Set<UUID> shownAll = new HashSet<>();

    public WaystoneStorage() {
        this(Map.of(), Map.of(), 0);
    }

    public WaystoneStorage(Map<String, WaystoneRecord> waystones, Map<UUID, PlayerData> players, int lastNumber) {
        this.waystones = new HashMap<>(waystones);
        this.players = new HashMap<>(players);
        this.lastNumber = lastNumber;
    }

    public static WaystoneStorage getServerState(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public static WaystoneStorage getServerState(ServerPlayer player) {
        return getServerState(player.level().getServer());
    }

    /** Always saved afterwards: the caller may change it. */
    public static PlayerData getPlayerState(ServerPlayer player) {
        WaystoneStorage storage = getServerState(player);
        storage.setDirty();
        return storage.players.computeIfAbsent(player.getUUID(), uuid -> new PlayerData());
    }

    /** By hash. */
    public Map<String, WaystoneRecord> getWaystones() {
        return Collections.unmodifiableMap(waystones);
    }

    public Map<UUID, PlayerData> getPlayers() {
        return Collections.unmodifiableMap(players);
    }

    public @Nullable WaystoneRecord getWaystone(String hash) {
        return waystones.get(hash);
    }

    /** Not any more once it is broken, even when there is another one in its place. */
    public boolean contains(WaystoneRecord record) {
        return this.getWaystone(record.getHash()) == record;
    }

    /** What the player may travel to, in the order they chose. */
    public List<WaystoneRecord> getAccessibleWaystones(ServerPlayer player, @Nullable WaystoneRecord except) {
        PlayerData data = getPlayerState(player);
        Comparator<SortOrder.Entry> order = data.getSortOrder().comparator();
        return waystones.values().stream().filter(record -> record != except && record.canPlayerAccess(player))
                .sorted(Comparator.comparing(record -> sortEntry(player, data, record), order)).toList();
    }

    private static SortOrder.Entry sortEntry(ServerPlayer player, PlayerData data, WaystoneRecord record) {
        return new SortOrder.Entry(record.getWaystoneName(), record.getAccessSettings().isServerOwned(),
                data.isFavorite(record.getHash()), record.getDistance(player), data.getLastUsed(record.getHash()));
    }

    /** Players the owner can pick: already invited, online, or who used a waystone before. */
    public List<NameAndId> getInvitablePlayers(MinecraftServer server, WaystoneRecord record) {
        Map<UUID, NameAndId> choices = new HashMap<>();
        for (UUID known : players.keySet())
            server.services().nameToIdCache().get(known).ifPresent(player -> choices.put(known, player));
        for (ServerPlayer online : server.getPlayerList().getPlayers())
            choices.put(online.getUUID(), online.nameAndId());
        for (NameAndId invited : record.getAccessSettings().getInvited())
            choices.putIfAbsent(invited.id(), invited);
        choices.remove(record.getOwnerUUID());

        return choices.values().stream().sorted(Comparator.comparing(NameAndId::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Whether the player may have one more waystone. Tells them why when they may not. */
    public boolean checkCreation(ServerPlayer player) {
        if (!WaystonePermission.CREATE_PLACE.isGrantedTo(player)) {
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.no_create_permission").withStyle(ChatFormatting.RED));
            return false;
        }
        if (this.hasReachedLimit(player)) {
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.reached_limit").withStyle(ChatFormatting.RED));
            return false;
        }
        return true;
    }

    /** A new waystone for the player, or nothing after telling them why. */
    public @Nullable WaystoneRecord createWaystone(BlockPos pos, Level world, ServerPlayer player) {
        if (!this.checkCreation(player))
            return null;

        WaystoneRecord record = new WaystoneRecord(player.getUUID(), player.getName().getString(), this.nextName(), pos,
                world.dimension(), new AccessSettings(), Items.PLAYER_HEAD);
        // The block of an old one may have been lost without us
        this.destroyWaystone(record);
        this.addWaystone(record);
        getPlayerState(player).discover(record.getHash());
        return record;
    }

    // A number is never given twice, even when its waystone is gone
    private String nextName() {
        this.lastNumber++;
        return String.format(Locale.ROOT, "W-%03d", lastNumber);
    }

    private boolean hasReachedLimit(ServerPlayer player) {
        int limit = Waystones.config().waystoneLimit;
        if (limit == 0 || WaystonePermission.MANAGER_NO_LIMIT.isGrantedTo(player))
            return false;
        return waystones.values().stream()
                .filter(record -> record.isOwner(player) && !record.getAccessSettings().isServerOwned())
                .count() >= limit;
    }

    public void addWaystone(WaystoneRecord record) {
        waystones.put(record.getHash(), record);
        this.setDirty();
    }

    /** Removes the waystone, also from what the players know. */
    public void destroyWaystone(WaystoneRecord record) {
        players.values().forEach(player -> player.forget(record.getHash()));
        waystones.remove(record.getHash());
        this.setDirty();
    }

    /** Whether the player sees every waystone, even private ones. */
    public boolean isShownAll(ServerPlayer player) {
        return shownAll.contains(player.getUUID()) && WaystonePermission.SHOW_ALL.isGrantedTo(player);
    }

    /** Whether it is now active. */
    public boolean toggleShowAll(ServerPlayer player) {
        if (shownAll.remove(player.getUUID()))
            return false;
        return shownAll.add(player.getUUID());
    }
}
