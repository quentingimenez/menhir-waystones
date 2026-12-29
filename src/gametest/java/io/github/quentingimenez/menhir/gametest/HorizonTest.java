/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import com.sun.net.httpserver.HttpServer;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import io.github.quentingimenez.menhir.Menhir;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.server.MinecraftServer;

/** Plays the scenarios with Horizon on this server, then stops it: ./gradlew runHorizon */
public class HorizonTest implements ModInitializer {
    private static final String PROGRAM = System.getProperty("menhir.horizon");
    private static final int SECONDS_TO_JOIN = 60;

    @Override
    public void onInitialize() {
        if (PROGRAM != null)
            ServerLifecycleEvents.SERVER_STARTED.register(
                    server -> Thread.ofPlatform().name("Horizon test").start(() -> System.exit(play(server))));
    }

    private static int play(MinecraftServer server) {
        try (HorizonGameClient client = new HorizonGameClient(server, Path.of(PROGRAM), Path.of("horizon"))) {
            client.waitForGame();
            waitForPlayer(client);
            sendPack(client);
            for (String command : List.of("gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "time set 6000"))
                client.command(command);
            // The mining comes first: the other one ends in the Nether
            Scenario.MINING.play(() -> new MiningScenario(client).play());
            for (String command : List.of("fill -3 -60 -3 3 -57 3 air", "kill @e[type=item]", "clear @a"))
                client.command(command);
            Scenario.LOOK.play(() -> new LookScenario(client).play());
            Menhir.LOGGER.info("Horizon: every scenario passed");
            return 0;
        } catch (Throwable failure) {
            Menhir.LOGGER.error("Horizon: a scenario failed", failure);
            return 1;
        }
    }

    private static void waitForPlayer(HorizonGameClient client) {
        for (int i = 0; i < SECONDS_TO_JOIN * 10; i++) {
            if (client.askServer(server -> server.getPlayerList().getPlayerCount()) == 1) {
                client.ask("wait-for", "loaded");
                return;
            }
            HorizonGameClient.pause(100);
        }
        throw new AssertionError("Horizon did not join: " + client.ask("screen"));
    }

    /** The real pack of the mod, as a server sends it, accepted by the player. */
    private static void sendPack(HorizonGameClient client) throws Exception {
        Path pack = Files.createTempFile("menhir", ".zip");
        PolymerResourcePackUtils.getInstance().build(pack);
        byte[] content = Files.readAllBytes(pack);
        Files.delete(pack);
        CountDownLatch downloaded = new CountDownLatch(1);
        HttpServer web = serve(content, downloaded);
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(content));
            String url = "http://127.0.0.1:" + web.getAddress().getPort() + "/pack.zip";
            client.withPlayer(player -> player.connection.send(new ClientboundResourcePackPushPacket(
                    PolymerResourcePackUtils.getMainUuid(), url, hash, false, Optional.empty())));
            client.waitTicks(20);
            client.pointAtFirstButton();
            client.click();
            // Its answer comes before the download: a pack which is not loaded shows in the pictures
            if (!downloaded.await(SECONDS_TO_JOIN, TimeUnit.SECONDS))
                throw new AssertionError("The pack is refused: " + client.ask("ui"));
            client.waitTicks(60);
        } finally {
            web.stop(0);
        }
    }

    private static HttpServer serve(byte[] content, CountDownLatch downloaded) throws IOException {
        HttpServer web = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        web.createContext("/", exchange -> {
            exchange.sendResponseHeaders(200, content.length);
            exchange.getResponseBody().write(content);
            exchange.close();
            downloaded.countDown();
        });
        web.start();
        return web;
    }
}
