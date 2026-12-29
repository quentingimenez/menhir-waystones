/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Plays the scenarios with the game of Mojang: ./gradlew runClientGameTest */
public class JavaClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        ReadmeClientTest.speak(context, "fr_fr");
        context.getInput().resizeWindow(1280, 720);
        // The window has to be large enough for it
        context.runOnClient(client -> client.options.guiScale().set(3));
        Scenario.MINING.play(() -> inNewWorld(context, client -> new MiningScenario(client).play()));
        Scenario.LOOK.play(() -> inNewWorld(context, client -> new LookScenario(client).play()));
        Scenario.README.play(() -> new ReadmeClientTest().runTest(context));
    }

    private static void inNewWorld(ClientGameTestContext context, Consumer<GameClient> scenario) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            scenario.accept(new JavaGameClient(context, world));
        }
    }
}
