/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.mixin.compat;

import lol.sylvie.sswaystones.block.WaystoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Geyser asks the server which block a Bedrock player mines, and takes those it does not know for air: it would
 * announce the start and never the end. Optional: another version of Geyser must not stop the server.
 */
@Pseudo
@Mixin(targets = "org.geysermc.geyser.platform.mod.world.GeyserModWorldManager")
public abstract class GeyserWorldMixin {
    @ModifyArg(method = "getBlockAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getId(Lnet/minecraft/world/level/block/state/BlockState;)I"), require = 0)
    private BlockState sswaystones$showWhatPlayersSee(BlockState state) {
        return WaystoneBlock.getVisibleState(state);
    }
}
