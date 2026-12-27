/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

final class Fixtures {
    static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private Fixtures() {
    }

    static WaystoneStorage emptyStorage(GameTestHelper helper) {
        WaystoneStorage storage = WaystoneStorage.getServerState(helper.getLevel().getServer());
        storage.waystones.clear();
        storage.players.clear();
        return storage;
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode,
            Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner, "Owner", name, helper.absolutePos(relative),
                helper.getLevel().dimension(), new WaystoneRecord.AccessSettings(mode, false, java.util.List.of()),
                icon);
        WaystoneStorage.getServerState(helper.getLevel().getServer()).waystones.put(record.getHash(), record);
        return record;
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode) {
        return add(helper, owner, name, relative, mode, Items.PLAYER_HEAD);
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
