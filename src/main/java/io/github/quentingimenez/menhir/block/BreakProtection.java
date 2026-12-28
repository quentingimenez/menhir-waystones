/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.block;

import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.util.HashUtil;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps the waystones from those who may not break them, and tells them why. */
public final class BreakProtection {
    private BreakProtection() {
    }

    // Mining is refused by the block itself: this is for what breaks blocks at once, like the creative mode
    public static void initialize() {
        PlayerBlockBreakEvents.BEFORE
                .register((level, player, pos, state, blockEntity) -> !warnIfRefused(player, pos, state));
    }

    public static boolean isRefused(Player player, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof WaystoneBlock) || !(player instanceof ServerPlayer serverPlayer))
            return false;
        // Nobody touched it yet when it is not recorded
        WaystoneRecord record = WaystoneStorage.getServerState(serverPlayer)
                .getWaystone(HashUtil.getHash(WaystoneBlock.getLowerPos(pos, state), serverPlayer.level().dimension()));
        return record != null && !record.canPlayerBreak(serverPlayer);
    }

    /** Whether it was refused. */
    static boolean warnIfRefused(Player player, BlockPos pos, BlockState state) {
        boolean refused = isRefused(player, pos, state);
        if (refused)
            player.sendOverlayMessage(
                    Component.translatable("error.menhir.no_break_permission").withStyle(ChatFormatting.RED));
        return refused;
    }
}
