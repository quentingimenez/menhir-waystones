/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/** The foot of a waystone is only half a block high: clicks on the pillar above it would go through. */
public record PillarHitbox(BlockPos waystone) implements VirtualElement.InteractionHandler {
    @Override
    public void interact(ServerPlayer player, InteractionHand hand, Vec3 at, boolean usingSecondaryAction) {
        // The game only checks the distance of what it knows
        if (hand == InteractionHand.MAIN_HAND && !usingSecondaryAction
                && player.isWithinBlockInteractionRange(waystone, 1))
            WaystoneBlock.open(player, waystone);
    }

    @Override
    public void attack(ServerPlayer player) {
        BreakProtection.warnIfRefused(player, waystone, player.level().getBlockState(waystone));
    }
}
