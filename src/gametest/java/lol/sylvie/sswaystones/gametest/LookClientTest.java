/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import lol.sylvie.sswaystones.block.WaystoneStyle;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * Takes pictures of the waystones in a real client, to be looked at by a
 * person: ./gradlew runClientGameTest
 */
public class LookClientTest implements FabricClientGameTest {
    private static final int GROUND = -60;

    private static void picture(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private static void look(TestServerContext server, double x, double y, double z, float yaw, float pitch) {
        server.runCommand("tp @a %s %s %s %s %s".formatted(x, y, z, yaw, pitch));
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            int i = 0;
            for (WaystoneStyle style : WaystoneStyle.values()) {
                server.runCommand("setblock %d %d %d %s".formatted((i % 5) * 3, GROUND, -(i / 5) * 4, style.getId()));
                i++;
            }
            server.runCommand("gamemode creative @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            look(server, 6.5, GROUND + 3, 8, 180, 22);
            context.waitTicks(200); // Skins are downloaded
            context.runOnClient(client -> client.gui.hud.toggle());
            picture(context, "gallery");

            server.runCommand("gamemode survival @a");
            for (int column : new int[]{0, 1, 3}) {
                double x = column * 3 + 0.5;
                look(server, x + 1, GROUND, 2.6, 155, 5);
                context.waitTicks(20);
                picture(context, "rest" + column);
                look(server, x, GROUND, 2.3, 180, 5);
                context.waitTicks(20);
                context.getInput().holdKey(options -> options.keyAttack);
                for (int step = 1; step <= 4; step++) {
                    context.waitTicks(10);
                    picture(context, "mining" + column + "_" + step);
                }
                context.getInput().releaseKey(options -> options.keyAttack);
                context.waitTicks(30);
                picture(context, "after" + column);
            }

            look(server, 6.5, GROUND, 2.6, 180, 5);
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(20);
            picture(context, "menu");
            context.setScreen(() -> null);
            context.waitTicks(20);
            picture(context, "named");
        }
    }
}
