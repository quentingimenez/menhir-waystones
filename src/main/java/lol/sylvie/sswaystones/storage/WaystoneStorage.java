/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.util.NameGenerator;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;

public class WaystoneStorage extends SavedData {
    public HashMap<String, WaystoneRecord> waystones;
    public HashMap<UUID, PlayerData> players;

    public WaystoneStorage() {
        this(new HashMap<>(), new HashMap<>());
    }

    public WaystoneStorage(Map<String, WaystoneRecord> waystones, Map<UUID, PlayerData> players) {
        this.waystones = new HashMap<>(waystones);
        this.players = new HashMap<>(players);
    }

    public static final Codec<WaystoneStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, WaystoneRecord.CODEC).fieldOf("waystones")
                    .forGetter(WaystoneStorage::getWaystones),
            Codec.unboundedMap(UUIDUtil.AUTHLIB_CODEC, PlayerData.CODEC).fieldOf("players")
                    .forGetter(WaystoneStorage::getPlayers))
            .apply(instance, WaystoneStorage::new));

    private static final SavedDataType<WaystoneStorage> TYPE = new SavedDataType<>(Waystones.id("waystones"),
            WaystoneStorage::new, CODEC, null);

    public Map<String, WaystoneRecord> getWaystones() {
        return waystones;
    }

    public Map<UUID, PlayerData> getPlayers() {
        return players;
    }

    public static WaystoneStorage getServerState(MinecraftServer server) {
        SavedDataStorage persistentStateManager = server.getDataStorage();
        WaystoneStorage state = persistentStateManager.computeIfAbsent(TYPE);

        state.setDirty();

        return state;
    }

    public static PlayerData getPlayerState(ServerPlayer player) {
        WaystoneStorage serverState = getServerState(Objects.requireNonNull(player.level().getServer()));

        return serverState.players.computeIfAbsent(player.getUUID(), uuid -> new PlayerData());
    }

    // Utility functions
    public WaystoneRecord getWaystone(String hash) {
        return this.waystones.get(hash);
    }

    public List<WaystoneRecord> getAccessibleWaystones(ServerPlayer player, WaystoneRecord record) {
        PlayerData data = this.players.computeIfAbsent(player.getUUID(), uuid -> new PlayerData());
        Comparator<SortOrder.Entry> order = data.getSortOrder().comparator();
        return this.waystones.values().stream()
                .filter(waystone -> waystone.canPlayerAccess(player) && waystone != record).sorted((first,
                        second) -> order.compare(sortEntry(player, data, first), sortEntry(player, data, second)))
                .toList();
    }

    private static SortOrder.Entry sortEntry(ServerPlayer player, PlayerData data, WaystoneRecord record) {
        return new SortOrder.Entry(record.getWaystoneName(), record.getAccessSettings().isServerOwned(),
                data.isFavorite(record.getHash()), record.getDistance(player), data.getLastUsed(record.getHash()));
    }

    // Players the owner can pick: the ones already invited, the ones online and the
    // ones who used a waystone before
    public List<NameAndId> getInvitablePlayers(MinecraftServer server, WaystoneRecord record) {
        Map<UUID, NameAndId> choices = new HashMap<>();
        for (UUID known : this.players.keySet())
            server.services().nameToIdCache().get(known).ifPresent(player -> choices.put(known, player));
        for (ServerPlayer online : server.getPlayerList().getPlayers())
            choices.put(online.getUUID(), online.nameAndId());
        for (NameAndId invited : record.getAccessSettings().getInvited())
            choices.putIfAbsent(invited.id(), invited);
        choices.remove(record.getOwnerUUID());

        return choices.values().stream().sorted(Comparator.comparing(NameAndId::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // Create a waystone
    public WaystoneRecord createWaystone(BlockPos pos, Level world, ServerPlayer player) {
        if (!WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_PLACE, PermissionLevel.ALL)) {
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.no_create_permission").withStyle(ChatFormatting.RED));
            return null;
        }

        int waystoneLimit = Waystones.configuration.getInstance().waystoneLimit;
        int waystoneCount = (int) waystones.values().stream()
                .filter(w -> w.getOwnerUUID().equals(player.getUUID()) && !w.getAccessSettings().isServerOwned())
                .count();
        if (waystoneLimit != 0 && waystoneCount >= waystoneLimit && !WaystonePermissions.checkOrLevel(player,
                WaystonePermissions.MANAGER_NO_LIMIT, PermissionLevel.ADMINS)) {
            player.sendSystemMessage(
                    Component.translatable("error.sswaystones.reached_limit").withStyle(ChatFormatting.RED));
            return null;
        }

        WaystoneRecord record = new WaystoneRecord(player.getUUID(), player.getName().getString(),
                NameGenerator.generateName(), pos, world.dimension(), new WaystoneRecord.AccessSettings(),
                Items.PLAYER_HEAD);
        String hash = record.getHash();
        this.waystones.put(hash, record);

        getPlayerState(player).discoveredWaystones.add(hash);

        return record;
    }

    // Make all players forget about waystone
    public void amnesiaWaystone(WaystoneRecord record) {
        String hash = record.getHash();

        for (PlayerData playerData : this.players.values()) {
            playerData.forget(hash);
        }
    }

    // Remove all traces of waystone
    public void destroyWaystone(WaystoneRecord record) {
        amnesiaWaystone(record);

        this.waystones.remove(record.getHash());
    }
}
