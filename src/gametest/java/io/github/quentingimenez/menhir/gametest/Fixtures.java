/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import com.mojang.authlib.GameProfile;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import io.github.quentingimenez.menhir.Menhir;
import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import io.github.quentingimenez.menhir.config.Configuration;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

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

    private static final Map<UUID, Identifier> PERMISSIONS = new HashMap<>();

    static {
        PermissionEvents.ON_REQUEST.register(new PermissionEvents.OnRequest() {
            @Override
            public <T> T handlePermissionRequest(PermissionContext context, PermissionNode<T> node) {
                return node.key().equals(PERMISSIONS.get(context.uuid())) ? node.cast(true) : null;
            }
        });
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

    /** With one permission of the mod, like the ones given by other mods. */
    static void allowed(ServerPlayer player, String permission, Runnable action) {
        PERMISSIONS.put(player.getUUID(), Menhir.id(permission));
        try {
            action.run();
        } finally {
            PERMISSIONS.remove(player.getUUID());
        }
    }

    /** Runs with other options, then puts all of them back, also in the file: another test reads it. */
    static void configured(Consumer<Configuration.Instance> change, Runnable action) {
        Configuration.Instance config = Menhir.config();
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
                Menhir.CONFIGURATION.save();
            }
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** The names of the texts the player gets above the hotbar during the action. */
    static List<String> overlayMessages(ServerPlayer player, Runnable action) {
        return sent(player, action).stream()
                .filter(packet -> packet instanceof ClientboundSystemChatPacket chat && chat.overlay())
                .map(packet -> ((ClientboundSystemChatPacket) packet).content().getContents())
                .filter(TranslatableContents.class::isInstance).map(text -> ((TranslatableContents) text).getKey())
                .toList();
    }

    /** What the game of the player receives during the action. */
    static List<Packet<?>> sent(ServerPlayer player, Runnable action) {
        List<Packet<?>> packets = new ArrayList<>();
        ServerGamePacketListenerImpl before = player.connection;
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.connection = new ServerGamePacketListenerImpl(player.level().getServer(), connection, player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {
                packets.add(packet);
            }
        };
        try {
            action.run();
        } finally {
            player.connection = before;
        }
        return packets;
    }

    /** Whether their game took the resource pack of the server. */
    static void setPack(ServerPlayer player, boolean hasPack) {
        PolymerCommonUtils.setHasResourcePack(player.connection, PolymerResourcePackUtils.getMainUuid(), hasPack);
    }

    /** Changes the language of their game. */
    static void speak(ServerPlayer player, String language) {
        ClientInformation now = player.clientInformation();
        player.updateOptions(new ClientInformation(language, now.viewDistance(), now.chatVisibility(), now.chatColors(),
                now.modelCustomisation(), now.mainHand(), now.textFilteringEnabled(), now.allowsListing(),
                now.particleStatus()));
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
        // Done while logging in
        connection.getPacketContext().set((PacketContext.Key<GameProfile>) PacketContext.GAME_PROFILE,
                cookie.gameProfile());
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }
}
