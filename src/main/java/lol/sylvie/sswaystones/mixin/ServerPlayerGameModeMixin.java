/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.mixin;

import lol.sylvie.sswaystones.block.BreakProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Shadow
    protected ServerLevel level;

    @Shadow
    private boolean hasDelayedDestroy;

    @Shadow
    private BlockPos delayedDestroyPos;

    // The game waits for a block which the client finished mining too early, and mines nothing else until then. A
    // refused waystone would never break, or would do it by itself once its owner changes the access.
    @Inject(method = "tick", at = @At("HEAD"))
    private void sswaystones$forgetRefusedMining(CallbackInfo info) {
        if (hasDelayedDestroy
                && BreakProtection.isRefused(player, delayedDestroyPos, level.getBlockState(delayedDestroyPos)))
            this.hasDelayedDestroy = false;
    }
}
