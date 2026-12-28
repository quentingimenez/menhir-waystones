/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import java.util.ArrayList;
import java.util.List;
import lol.sylvie.sswaystones.Waystones;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;

/** Mines a waystone in a real client, with the button pressed before or after aiming at it. */
public class MiningClientTest implements FabricClientGameTest {
    private static final int GROUND = -60;
    private static final BlockPos UPPER = new BlockPos(0, GROUND + 1, 0);
    private static final float WAYSTONE = 180;
    private static final float NEIGHBOUR = 213;
    private static final float SKY = 0;
    // In ticks
    private static final int NEVER = 120;
    private static final int TOLERANCE = 12;

    private final List<String> failures = new ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            server.runCommand("gamemode survival @a");
            for (String tool : List.of("air", "iron_pickaxe", "netherite_pickaxe[enchantments={efficiency:5}]")) {
                int normal = mine(context, server, tool, WAYSTONE, NEVER);
                // The client does not announce the same block twice: both come after a first try
                for (float from : new float[]{SKY, NEIGHBOUR, SKY}) {
                    int ticks = mine(context, server, tool, from, NEVER);
                    check(Math.abs(ticks - normal) <= TOLERANCE,
                            "%s from %s: %d ticks, normally %d".formatted(tool, from, ticks, normal));
                }
                for (float from : new float[]{WAYSTONE, SKY, NEIGHBOUR}) {
                    mine(context, server, tool, from, normal / 2);
                    context.waitTicks(NEVER);
                    check(isThere(server), "%s from %s: released halfway".formatted(tool, from));
                }
            }
        }
        if (!failures.isEmpty())
            throw new AssertionError(String.join("; ", failures));
    }

    private void check(boolean passed, String name) {
        Waystones.LOGGER.info("MINING {} {}", passed ? "ok" : "FAILED", name);
        if (!passed)
            failures.add(name);
    }

    private static boolean isThere(TestServerContext server) {
        return server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(UPPER).isAir());
    }

    /** How long it takes once aimed at, when the button was pressed while looking elsewhere. */
    private static int mine(ClientGameTestContext context, TestServerContext server, String tool, float from,
            int limit) {
        server.runCommand("fill -2 %d -2 2 %d 1 air".formatted(GROUND, GROUND + 2));
        context.waitTicks(5);
        server.runCommand("setblock 0 %d 0 sswaystones:sandstone_waystone".formatted(GROUND));
        server.runCommand("fill 1 %d 0 1 %d 0 obsidian".formatted(GROUND, GROUND + 1));
        server.runCommand("item replace entity @a weapon.mainhand with " + tool);
        server.runCommand("tp @a 0.5 %d 2.3 %s 5".formatted(GROUND, from));
        context.waitTicks(20);
        context.getInput().holdKey(options -> options.keyAttack);
        if (from != WAYSTONE) {
            // Longer than the pause of the client after a click in the air
            context.waitTicks(15);
            context.runOnClient(client -> client.player.setYRot(WAYSTONE));
        }
        int ticks = 0;
        while (ticks < limit && isThere(server)) {
            context.waitTick();
            ticks++;
        }
        context.getInput().releaseKey(options -> options.keyAttack);
        context.waitTicks(10);
        return ticks;
    }
}
