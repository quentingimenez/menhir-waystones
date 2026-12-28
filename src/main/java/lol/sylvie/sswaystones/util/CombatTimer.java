/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lol.sylvie.sswaystones.Waystones;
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
        if (Waystones.config().pveCombat)
            return attacker.isAlive();
        return source.is(DamageTypeTags.IS_PLAYER_ATTACK) || attacker.isAlwaysTicking();
    }

    public static boolean isInCombat(Player player) {
        Long lastFight = LAST_FIGHTS.get(player.getUUID());
        return lastFight != null && lastFight + Waystones.config().combatCooldown * 1000L > System.currentTimeMillis();
    }
}
