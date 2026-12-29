/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import io.github.quentingimenez.menhir.Menhir;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/** Mines a waystone, with the button pressed before or after aiming at it. */
final class MiningScenario {
    private static final int GROUND = -60;
    private static final BlockPos UPPER = new BlockPos(0, GROUND + 1, 0);
    private static final float WAYSTONE = 180;
    private static final float NEIGHBOUR = 213;
    private static final float SKY = 0;
    // In ticks
    private static final int NEVER = 120;
    private static final int TOLERANCE = 12;

    private final List<String> failures = new ArrayList<>();

    private final GameClient client;

    MiningScenario(GameClient client) {
        this.client = client;
    }

    void play() {
        client.command("gamemode survival @a");
        for (String tool : List.of("air", "iron_pickaxe", "netherite_pickaxe[enchantments={efficiency:5}]")) {
            int normal = mine(tool, WAYSTONE, NEVER);
            // The client does not announce the same block twice: both come after a first try
            for (float from : new float[]{SKY, NEIGHBOUR, SKY}) {
                int ticks = mine(tool, from, NEVER);
                check(Math.abs(ticks - normal) <= TOLERANCE,
                        "%s from %s: %d ticks, normally %d".formatted(tool, from, ticks, normal));
            }
            for (float from : new float[]{WAYSTONE, SKY, NEIGHBOUR}) {
                mine(tool, from, normal / 2);
                client.waitTicks(NEVER);
                check(isThere(), "%s from %s: released halfway".formatted(tool, from));
            }
        }
        if (!failures.isEmpty())
            throw new AssertionError(String.join("; ", failures));
    }

    private void check(boolean passed, String name) {
        Menhir.LOGGER.info("MINING {} {}", passed ? "ok" : "FAILED", name);
        if (!passed)
            failures.add(name);
    }

    private boolean isThere() {
        return client.askServer(server -> !server.overworld().getBlockState(UPPER).isAir());
    }

    private int now() {
        return client.askServer(MinecraftServer::getTickCount);
    }

    /** How long it takes once aimed at, when the button was pressed while looking elsewhere. */
    private int mine(String tool, float from, int limit) {
        client.command("fill -2 %d -2 2 %d 1 air".formatted(GROUND, GROUND + 2));
        client.waitTicks(5);
        client.command("setblock 0 %d 0 menhir:sandstone_waystone".formatted(GROUND));
        client.command("fill 1 %d 0 1 %d 0 obsidian".formatted(GROUND, GROUND + 1));
        client.command("item replace entity @a weapon.mainhand with " + tool);
        client.command("tp @a 0.5 %d 2.3 %s 5".formatted(GROUND, from));
        client.waitTicks(20);
        client.holdAttack(true);
        if (from != WAYSTONE) {
            // Longer than the pause of the client after a click in the air
            client.waitTicks(15);
            client.turn(WAYSTONE);
        }
        int start = now();
        while (now() - start < limit && isThere())
            client.waitTicks(1);
        int ticks = now() - start;
        client.holdAttack(false);
        client.waitTicks(10);
        return ticks;
    }
}
