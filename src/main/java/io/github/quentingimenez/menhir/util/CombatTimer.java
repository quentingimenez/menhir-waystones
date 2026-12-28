/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.util;

import io.github.quentingimenez.menhir.Menhir;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Remembers who was fighting: some servers do not want waystones to be a way out. */
public final class CombatTimer {
    // Milliseconds since 1970
    private static final Map<UUID, Long> LAST_FIGHTS = new HashMap<>();

    private CombatTimer() {
    }

    public static void onHurt(Player victim, DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null || attacker.equals(victim) || !isFight(source, attacker))
            return;

        long now = System.currentTimeMillis();
        LAST_FIGHTS.put(victim.getUUID(), now);
        if (attacker instanceof Player player)
            LAST_FIGHTS.put(player.getUUID(), now);
    }

    private static boolean isFight(DamageSource source, Entity attacker) {
        if (Menhir.config().pveCombat)
            return attacker.isAlive();
        return source.is(DamageTypeTags.IS_PLAYER_ATTACK) || attacker.isAlwaysTicking();
    }

    public static boolean isInCombat(Player player) {
        Long lastFight = LAST_FIGHTS.get(player.getUUID());
        return lastFight != null && lastFight + Menhir.config().combatCooldown * 1000L > System.currentTimeMillis();
    }
}
