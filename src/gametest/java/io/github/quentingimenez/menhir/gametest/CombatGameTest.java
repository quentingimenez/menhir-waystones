/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import io.github.quentingimenez.menhir.config.Configuration;
import io.github.quentingimenez.menhir.gui.ViewerUtil;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;

/** A waystone is not a way out of a fight, when the server wants it so. */
public class CombatGameTest {
    private static final Consumer<Configuration.Instance> COOLDOWN = config -> config.combatCooldown = 60;

    private static boolean mayOpen(ServerPlayer player) {
        ViewerUtil.openGui(player, null);
        boolean open = Menus.openGui(player) != null;
        player.closeContainer();
        return open;
    }

    private static void hurt(GameTestHelper helper, ServerPlayer player, DamageSource source) {
        helper.assertTrue(player.hurtServer(helper.getLevel(), source, 1), "The test needs a player who can be hurt");
    }

    @GameTest
    public void playersInAFightCannotLeave(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer victim = Fixtures.survivor(helper);
        ServerPlayer attacker = Fixtures.survivor(helper);
        ServerPlayer other = Fixtures.survivor(helper);
        hurt(helper, victim, helper.getLevel().damageSources().playerAttack(attacker));
        helper.assertTrue(mayOpen(victim) && mayOpen(attacker), "Refused without a cooldown");
        Fixtures.configured(COOLDOWN, () -> {
            helper.assertFalse(mayOpen(victim), "The victim leaves");
            helper.assertFalse(mayOpen(attacker), "The attacker leaves");
            helper.assertTrue(mayOpen(other), "Somebody else is refused");
        });
        helper.succeed();
    }

    // The list may have been opened before the fight
    @GameTest
    public void anOpenListIsNoWayOut(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, Fixtures.WAYSTONE_BLOCK);
        WaystoneRecord target = Fixtures.add(helper, Fixtures.OWNER, "Target", pos, PUBLIC);
        ServerPlayer victim = Fixtures.survivor(helper);
        hurt(helper, victim, helper.getLevel().damageSources().playerAttack(Fixtures.survivor(helper)));
        Fixtures.configured(COOLDOWN,
                () -> helper.assertValueEqual(Fixtures.overlayMessages(victim, () -> Teleporter.travel(victim, target)),
                        List.of("error.menhir.combat_cooldown"), "messages"));
        helper.assertTrue(Teleporter.travel(victim, target), "Refused without a cooldown");
        helper.succeed();
    }

    @GameTest
    public void monstersOnlyCountWhenAsked(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
        Fixtures.configured(COOLDOWN, () -> {
            ServerPlayer player = Fixtures.survivor(helper);
            hurt(helper, player, helper.getLevel().damageSources().mobAttack(zombie));
            helper.assertTrue(mayOpen(player), "Refused because of a monster");
        });
        Fixtures.configured(COOLDOWN.andThen(config -> config.pveCombat = true), () -> {
            ServerPlayer player = Fixtures.survivor(helper);
            hurt(helper, player, helper.getLevel().damageSources().mobAttack(zombie));
            helper.assertFalse(mayOpen(player), "Left a monster");
        });
        helper.succeed();
    }

    @GameTest
    public void accidentsAreNotFights(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        Fixtures.configured(COOLDOWN.andThen(config -> config.pveCombat = true), () -> {
            ServerPlayer player = Fixtures.survivor(helper);
            hurt(helper, player, helper.getLevel().damageSources().generic());
            helper.assertTrue(mayOpen(player), "Refused after an accident");
            ServerPlayer clumsy = Fixtures.survivor(helper);
            hurt(helper, clumsy, helper.getLevel().damageSources().playerAttack(clumsy));
            helper.assertTrue(mayOpen(clumsy), "Refused after hurting oneself");
        });
        helper.succeed();
    }
}
