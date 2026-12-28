/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.AccessSettings;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

final class Fixtures {
    static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000001");
    static final WaystoneBlock WAYSTONE_BLOCK = ModBlocks.WAYSTONES.getFirst();

    private Fixtures() {
    }

    /**
     * The tests share the list of waystones and the players. Each one that uses
     * them starts here and ends in the same tick, so they never overlap.
     */
    static WaystoneStorage emptyStorage(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        PlayerList players = server.getPlayerList();
        List.copyOf(players.getPlayers()).forEach(players::remove);
        server.getDataStorage().set(WaystoneStorage.TYPE, new WaystoneStorage());
        return WaystoneStorage.getServerState(server);
    }

    static WaystoneRecord add(MinecraftServer server, UUID owner, String name, BlockPos pos, ResourceKey<Level> level,
            AccessMode mode, Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner, "Owner", name, pos, level,
                new AccessSettings(mode, false, List.of()), icon);
        WaystoneStorage.getServerState(server).addWaystone(record);
        return record;
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode,
            Item icon) {
        return add(helper.getLevel().getServer(), owner, name, helper.absolutePos(relative),
                helper.getLevel().dimension(), mode, icon);
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode) {
        return add(helper, owner, name, relative, mode, Items.PLAYER_HEAD);
    }

    // As when the mod of a dimension is gone
    static WaystoneRecord addInLostDimension(GameTestHelper helper, BlockPos pos) {
        ResourceKey<Level> lost = ResourceKey.create(Registries.DIMENSION, Identifier.parse("lost:world"));
        return add(helper.getLevel().getServer(), OWNER, "Lost", pos, lost, AccessMode.PUBLIC, Items.PLAYER_HEAD);
    }

    static void discover(ServerPlayer player, WaystoneRecord waystone) {
        WaystoneStorage.getPlayerState(player).discover(waystone.getHash());
    }

    static void asOperator(ServerPlayer player, Runnable action) {
        PlayerList players = player.level().getServer().getPlayerList();
        players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
        try {
            action.run();
        } finally {
            players.deop(player.nameAndId());
        }
    }

    /** Runs with other options, then puts all of them back. */
    static void configured(Consumer<Configuration.Instance> change, Runnable action) {
        Configuration.Instance config = Waystones.config();
        Map<Field, Object> before = new LinkedHashMap<>();
        try {
            for (Field option : Configuration.Instance.class.getFields())
                before.put(option, option.get(config));
            try {
                change.accept(config);
                action.run();
            } finally {
                for (Map.Entry<Field, Object> option : before.entrySet())
                    option.getKey().set(config, option.getValue());
            }
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    // The mock player of the game is always in creative mode: it pays nothing and
    // cannot be hurt
    static ServerPlayer survivor(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie
                .createInitial(new GameProfile(UUID.randomUUID(), "test-survivor"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(),
                cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }
}
