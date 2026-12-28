/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import java.util.List;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** What the clients say while mining is not always what they do: only the server knows the waystones. */
public class MiningGameTest {
    private static final BlockPos LOWER = new BlockPos(3, 2, 3);
    private static final BlockPos UPPER = LOWER.above();
    private static final int LONG_ENOUGH = 400;

    private static ServerPlayer miner(GameTestHelper helper) {
        helper.setBlock(LOWER, Fixtures.WAYSTONE_BLOCK);
        helper.setBlock(UPPER,
                Fixtures.WAYSTONE_BLOCK.defaultBlockState().setValue(WaystoneBlock.HALF, DoubleBlockHalf.UPPER));
        ServerPlayer player = Fixtures.survivor(helper);
        Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(LOWER.west(2)));
        player.teleportTo(near.x, near.y, near.z);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(helper.absolutePos(UPPER)));
        return player;
    }

    private static void say(GameTestHelper helper, ServerPlayer player, Action action) {
        player.gameMode.handleBlockBreakAction(helper.absolutePos(UPPER), action, Direction.WEST,
                helper.getLevel().getMaxY(), 0);
    }

    /** The number of ticks before the block disappears. */
    private static int wait(GameTestHelper helper, ServerPlayer player, boolean held, int limit) {
        Block block = helper.getBlockState(UPPER).getBlock();
        for (int tick = 0; tick < limit; tick++) {
            if (!helper.getBlockState(UPPER).is(block))
                return tick;
            if (held)
                player.connection.handlePunch(ServerboundPunchPacket.INSTANCE);
            player.gameMode.tick();
        }
        return limit;
    }

    private static int normalTime(GameTestHelper helper) {
        ServerPlayer player = miner(helper);
        say(helper, player, Action.START_DESTROY_BLOCK);
        int ticks = wait(helper, player, true, LONG_ENOUGH);
        helper.assertTrue(ticks > 20 && ticks < LONG_ENOUGH, "Mined in " + ticks);
        // They would stand in front of the next one
        helper.getLevel().getServer().getPlayerList().remove(player);
        return ticks;
    }

    private static void assertClose(GameTestHelper helper, int ticks, int expected) {
        helper.assertTrue(Math.abs(ticks - expected) <= 2, "Mined in " + ticks + " instead of " + expected);
    }

    // Aiming again at the last mined block with the button held: the client does not announce it
    @GameTest
    public void aHeldButtonIsEnough(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        assertClose(helper, wait(helper, miner(helper), true, LONG_ENOUGH), normal);
        helper.succeed();
    }

    @GameTest
    public void releasingStopsAnUnannouncedMining(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        wait(helper, player, true, normal / 2);
        helper.assertValueEqual(wait(helper, player, false, LONG_ENOUGH), LONG_ENOUGH, "ticks after releasing");
        assertClose(helper, wait(helper, player, true, LONG_ENOUGH), normal);
        helper.succeed();
    }

    // It would keep its cracks
    @GameTest
    public void anotherBlockStopsAnUnannouncedMining(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = miner(helper);
        wait(helper, player, true, 60);
        BlockPos dirt = LOWER.north();
        helper.setBlock(dirt, Blocks.DIRT);
        List<Packet<?>> answer = Fixtures.sent(player,
                () -> player.gameMode.handleBlockBreakAction(helper.absolutePos(dirt), Action.START_DESTROY_BLOCK,
                        Direction.WEST, helper.getLevel().getMaxY(), 0));
        for (BlockPos half : List.of(UPPER, LOWER))
            helper.assertTrue(
                    answer.stream()
                            .anyMatch(packet -> packet instanceof ClientboundBlockDestructionPacket cracks
                                    && cracks.getPos().equals(helper.absolutePos(half)) && cracks.getProgress() < 0),
                    "Still cracked: " + half);
        for (int tick = 0; tick < LONG_ENOUGH; tick++)
            player.gameMode.tick();
        helper.assertTrue(helper.getBlockState(UPPER).getBlock() instanceof WaystoneBlock, "Broken");
        helper.succeed();
    }

    // A late message is not a released button
    @GameTest
    public void aShortSilenceIsForgiven(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        wait(helper, player, true, normal / 2);
        wait(helper, player, false, 5);
        assertClose(helper, wait(helper, player, true, LONG_ENOUGH), normal - normal / 2 - 5);
        helper.succeed();
    }

    @GameTest
    public void clicksDoNotMine(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = miner(helper);
        for (int click = 0; click < 40; click++) {
            wait(helper, player, true, 1);
            helper.assertValueEqual(wait(helper, player, false, 5), 5, "ticks after a click");
        }
        helper.succeed();
    }

    // The client mines the block it sees, which may be softer
    @GameTest
    public void finishingEarlyBreaksNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        say(helper, player, Action.START_DESTROY_BLOCK);
        say(helper, player, Action.ABORT_DESTROY_BLOCK);
        wait(helper, player, false, LONG_ENOUGH);
        say(helper, player, Action.STOP_DESTROY_BLOCK);
        helper.assertValueEqual(wait(helper, player, false, LONG_ENOUGH), LONG_ENOUGH, "ticks without a start");

        say(helper, player, Action.START_DESTROY_BLOCK);
        say(helper, player, Action.STOP_DESTROY_BLOCK);
        helper.assertValueEqual(wait(helper, player, false, LONG_ENOUGH), LONG_ENOUGH, "ticks after both");

        say(helper, player, Action.START_DESTROY_BLOCK);
        say(helper, player, Action.STOP_DESTROY_BLOCK);
        assertClose(helper, wait(helper, player, true, LONG_ENOUGH), normal);
        helper.succeed();
    }

    @GameTest
    public void anEarlyEndLeavesTimeToPunch(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        wait(helper, player, false, 50);
        say(helper, player, Action.START_DESTROY_BLOCK);
        List<Packet<?>> answer = Fixtures.sent(player, () -> say(helper, player, Action.STOP_DESTROY_BLOCK));
        helper.assertTrue(answer.stream().anyMatch(ClientboundBlockUpdatePacket.class::isInstance), "Not shown again");
        wait(helper, player, false, 5);
        assertClose(helper, wait(helper, player, true, LONG_ENOUGH), normal - 5);
        helper.succeed();
    }

    // Geyser asks it: a block it does not know would be air
    @GameTest
    public void bedrockPlayersMineWhatTheySee(GameTestHelper helper) {
        miner(helper);
        helper.assertTrue(WaystoneBlock.getVisibleState(helper.getBlockState(LOWER)).is(BlockTags.SLABS), "No foot");
        helper.assertFalse(
                WaystoneBlock.getVisibleState(helper.getBlockState(UPPER)).getBlock() instanceof WaystoneBlock,
                "The upper half stays unknown");
        BlockState other = Blocks.DIRT.defaultBlockState();
        helper.assertTrue(WaystoneBlock.getVisibleState(other) == other, "Another block changed");
        helper.succeed();
    }

    // Those who announce the start also announce the end
    @GameTest
    public void anAnnouncedMiningNeedsNoPunches(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        say(helper, player, Action.START_DESTROY_BLOCK);
        say(helper, player, Action.STOP_DESTROY_BLOCK);
        say(helper, player, Action.START_DESTROY_BLOCK);
        assertClose(helper, wait(helper, player, false, LONG_ENOUGH), normal);
        helper.succeed();
    }

    @GameTest
    public void aHeldButtonBreaksNothingElse(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = miner(helper);
        Fixtures.add(helper, Fixtures.OWNER, "Theirs", LOWER, DISCOVER);
        List<String> messages = Fixtures.overlayMessages(player, () -> helper
                .assertValueEqual(wait(helper, player, true, LONG_ENOUGH), LONG_ENOUGH, "ticks for a refused one"));
        helper.assertValueEqual(messages, List.of("error.sswaystones.no_break_permission"), "messages");

        ServerPlayer digger = miner(helper);
        helper.setBlock(UPPER, Blocks.DIRT);
        helper.assertValueEqual(wait(helper, digger, true, LONG_ENOUGH), LONG_ENOUGH, "ticks for dirt");
        say(helper, digger, Action.STOP_DESTROY_BLOCK);
        helper.assertBlockPresent(Blocks.DIRT, UPPER);
        helper.succeed();
    }

    // Quick clicks on an enemy look like a held button
    @GameTest
    public void fightingInFrontOfAWaystoneBreaksNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = miner(helper);
        Mob enemy = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, LOWER.west());
        helper.assertValueEqual(wait(helper, player, true, LONG_ENOUGH), LONG_ENOUGH, "ticks behind an enemy");
        enemy.discard();
        helper.assertTrue(wait(helper, player, true, LONG_ENOUGH) < LONG_ENOUGH, "Not mined without the enemy");
        helper.succeed();
    }

    @GameTest
    public void turningAwayStopsAnUnannouncedMining(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        int normal = normalTime(helper);
        ServerPlayer player = miner(helper);
        wait(helper, player, true, normal / 2);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(-5, 0, 0));
        helper.assertValueEqual(wait(helper, player, true, LONG_ENOUGH), LONG_ENOUGH, "ticks looking away");
        helper.succeed();
    }

    // Their client announces each block
    @GameTest
    public void creativePlayersClick(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = miner(helper);
        player.setGameMode(GameType.CREATIVE);
        helper.assertValueEqual(wait(helper, player, true, 20), 20, "ticks");
        helper.succeed();
    }
}
