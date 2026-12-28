/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.mixin;

import lol.sylvie.sswaystones.block.PunchListener;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Polymer mines the waystones on the server, from what the client announces. But the client mines the blocks it sees:
 * it may finish too early, and it does not announce that it goes back to the last block with the button held. The
 * punches then tell whether the button is held.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin implements PunchListener {
    // In ticks. Nobody clicks that fast
    @Unique
    private static final int HELD = 2;
    @Unique
    private static final int RELEASED = 10;

    @Shadow
    @Final
    protected ServerPlayer player;

    @Shadow
    protected ServerLevel level;

    @Shadow
    private int gameTicks;

    @Shadow
    private boolean isDestroyingBlock;

    @Shadow
    private BlockPos destroyPos;

    @Unique
    private int sswaystones$lastPunch = -RELEASED;

    // The client will not announce the end of this one
    @Unique
    private boolean sswaystones$followsPunches;

    @Shadow
    public abstract void handleBlockBreakAction(BlockPos pos, Action action, Direction direction, int maxY,
            int sequence);

    @Unique
    private boolean sswaystones$isWaystone(BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof WaystoneBlock;
    }

    @Unique
    private void sswaystones$announce(Action action, BlockPos pos, Direction direction) {
        this.handleBlockBreakAction(pos, action, direction, level.getMaxY(), 0);
    }

    @Override
    public void sswaystones$onPunch() {
        boolean held = gameTicks - sswaystones$lastPunch <= HELD;
        this.sswaystones$lastPunch = gameTicks;
        if (player.getAbilities().instabuild)
            return;

        BlockHitResult aimed = this.sswaystones$getAimedWaystone();
        if (isDestroyingBlock) {
            if (aimed == null || !aimed.getBlockPos().equals(destroyPos))
                this.sswaystones$abandon();
        } else if (held && aimed != null) {
            this.sswaystones$announce(Action.START_DESTROY_BLOCK, aimed.getBlockPos(), aimed.getDirection());
            this.sswaystones$followsPunches = true;
        }
    }

    // Quick hits on an enemy in front of a waystone are not for the waystone
    @Unique
    private @Nullable BlockHitResult sswaystones$getAimedWaystone() {
        double reach = player.blockInteractionRange();
        if (!(player.pick(reach, 1, false) instanceof BlockHitResult aimed)
                || !this.sswaystones$isWaystone(aimed.getBlockPos()))
            return null;
        Vec3 eyes = player.getEyePosition();
        EntityHitResult enemy = ProjectileUtil.getEntityHitResult(player, eyes, aimed.getLocation(),
                player.getBoundingBox().inflate(reach), EntitySelector.CAN_BE_PICKED,
                eyes.distanceToSqr(aimed.getLocation()));
        return enemy == null ? aimed : null;
    }

    // The game would break the waystone at once, or later by itself
    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void sswaystones$ignoreEarlyEnd(BlockPos pos, Action action, Direction direction, int maxY, int sequence,
            CallbackInfo info) {
        if (action != Action.STOP_DESTROY_BLOCK || !this.sswaystones$isWaystone(pos))
            return;
        this.sswaystones$followsPunches = true;
        this.sswaystones$lastPunch = gameTicks;
        player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
        info.cancel();
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void sswaystones$leaveForAnotherBlock(BlockPos pos, Action action, Direction direction, int maxY,
            int sequence, CallbackInfo info) {
        if (action != Action.START_DESTROY_BLOCK)
            return;
        this.sswaystones$abandon();
        this.sswaystones$followsPunches = false;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void sswaystones$stopWhenReleased(CallbackInfo info) {
        if (gameTicks - sswaystones$lastPunch > RELEASED)
            this.sswaystones$abandon();
    }

    @Unique
    private void sswaystones$abandon() {
        if (isDestroyingBlock && sswaystones$followsPunches)
            this.sswaystones$announce(Action.ABORT_DESTROY_BLOCK, destroyPos, Direction.DOWN);
    }
}
