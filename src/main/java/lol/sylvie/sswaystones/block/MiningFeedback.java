/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Mining one half of a waystone cracks both. */
public final class MiningFeedback {
    private static final int DISTANCE = 32;

    private MiningFeedback() {
    }

    public static void initialize() {
        PolymerBlockUtils.BREAKING_PROGRESS_UPDATE.register(MiningFeedback::onProgress);
    }

    private static void onProgress(ServerPlayer miner, BlockPos pos, BlockState state, int progress) {
        if (!(state.getBlock() instanceof WaystoneBlock))
            return;

        ServerLevel level = miner.level();
        BlockPos lower = WaystoneBlock.getLowerPos(pos, state);
        BlockPos otherHalf = pos.equals(lower) ? lower.above() : lower;

        // The game tracks cracks by breaker: the second half needs an id of its own
        int breaker = -2 - miner.getId();
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().closerThan(pos, DISTANCE))
                player.connection.send(new ClientboundBlockDestructionPacket(breaker, otherHalf, progress));
        }

        if (level.getBlockEntity(lower) instanceof WaystoneBlockEntity waystone)
            waystone.onMined(miner, progress);
    }
}
