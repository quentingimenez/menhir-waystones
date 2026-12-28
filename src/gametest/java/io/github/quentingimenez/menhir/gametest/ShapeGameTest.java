/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import io.github.quentingimenez.menhir.block.PillarHitbox;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import io.github.quentingimenez.menhir.block.WaystoneBlockEntity;
import io.github.quentingimenez.menhir.block.WaystoneModel;
import io.github.quentingimenez.menhir.block.WaystoneStyle;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class ShapeGameTest {
    private static final String REFUSED = "error.menhir.no_break_permission";
    // In ticks, to mine a waystone by hand without touching the ground
    private static final int LONG_ENOUGH = 400;
    private static final BlockPos LOWER = new BlockPos(3, 2, 3);
    private static final BlockPos UPPER = LOWER.above();

    private static void place(GameTestHelper helper) {
        BlockState state = Fixtures.WAYSTONE_BLOCK.defaultBlockState();
        helper.setBlock(LOWER, state);
        helper.setBlock(UPPER, state.setValue(WaystoneBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static boolean isHalf(GameTestHelper helper, BlockPos pos, DoubleBlockHalf half) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof WaystoneBlock && state.getValue(WaystoneBlock.HALF) == half;
    }

    private static void useItem(GameTestHelper helper, ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.WAYSTONES.getFirst());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos ground = helper.absolutePos(LOWER.below());
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false)));
    }

    @GameTest
    public void playersPlaceBothHalves(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        helper.setBlock(LOWER.below(), Blocks.STONE);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setYRot(90);
        useItem(helper, player);
        helper.assertValueEqual(helper.getBlockState(LOWER).getValue(WaystoneBlock.FACING), Direction.EAST, "front");
        helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "No lower half");
        helper.assertTrue(isHalf(helper, UPPER, DoubleBlockHalf.UPPER), "No upper half");
        helper.assertValueEqual(storage.getWaystones().size(), 1, "waystones");
        helper.succeed();
    }

    @GameTest
    public void placingNeedsRoomAbove(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        helper.setBlock(LOWER.below(), Blocks.STONE);
        helper.setBlock(UPPER, Blocks.STONE);
        useItem(helper, helper.makeMockServerPlayerInLevel());
        helper.assertBlockPresent(Blocks.AIR, LOWER);
        helper.assertBlockPresent(Blocks.STONE, UPPER);
        helper.assertTrue(storage.getWaystones().isEmpty(), "Waystone recorded without a block");
        helper.succeed();
    }

    @GameTest
    public void bothHalvesOpenTheSameWaystone(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Tall", LOWER, DISCOVER);
        place(helper);
        helper.useBlock(UPPER, player);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).equals(List.of(record)), "Not discovered");
        helper.assertValueEqual(storage.getWaystones().size(), 1, "waystones");
        helper.succeed();
    }

    private static void breakHalf(GameTestHelper helper, BlockPos half, GameType mode, int drops) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(mode);
        Fixtures.add(helper, Fixtures.OWNER, "Broken", LOWER, PUBLIC);
        place(helper);
        player.gameMode.destroyBlock(helper.absolutePos(half));
        helper.assertBlockPresent(Blocks.AIR, LOWER);
        helper.assertBlockPresent(Blocks.AIR, UPPER);
        helper.assertTrue(storage.getWaystones().isEmpty(), "Waystone still recorded");
        int count = helper.getEntities(EntityTypes.ITEM).stream()
                .filter(item -> item.getItem().is(ModItems.WAYSTONES.getFirst()))
                .mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertValueEqual(count, drops, "dropped waystones");
        helper.succeed();
    }

    @GameTest
    public void breakingTheTopDropsOne(GameTestHelper helper) {
        breakHalf(helper, UPPER, GameType.SURVIVAL, 1);
    }

    @GameTest
    public void breakingTheBottomDropsOne(GameTestHelper helper) {
        breakHalf(helper, LOWER, GameType.SURVIVAL, 1);
    }

    @GameTest
    public void creativeDropsNothing(GameTestHelper helper) {
        breakHalf(helper, UPPER, GameType.CREATIVE, 0);
    }

    // Villages only have the lower half
    @GameTest
    public void lonelyLowerHalfGrows(GameTestHelper helper) {
        helper.setBlock(LOWER, Fixtures.WAYSTONE_BLOCK);
        helper.succeedWhen(() -> helper.assertTrue(isHalf(helper, UPPER, DoubleBlockHalf.UPPER), "Not grown"));
    }

    @GameTest
    public void growingKeepsOtherBlocks(GameTestHelper helper) {
        helper.setBlock(UPPER, Blocks.STONE);
        helper.setBlock(LOWER, Fixtures.WAYSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockPresent(Blocks.STONE, UPPER);
            helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "Lower half lost");
            helper.succeed();
        });
    }

    @GameTest
    public void aProtectedWaystoneIsSolidFromTopToBottom(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        place(helper);
        helper.assertTrue(canMine(helper, player, LOWER) && canMine(helper, player, UPPER), "Nobody owns it yet");
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Theirs", LOWER, DISCOVER);
        helper.assertFalse(canMine(helper, player, LOWER) || canMine(helper, player, UPPER), "Not protected");
        record.getAccessSettings().setMode(PUBLIC);
        helper.assertTrue(canMine(helper, player, LOWER) && canMine(helper, player, UPPER), "Public but solid");
        storage.destroyWaystone(record);
        helper.succeed();
    }

    private static boolean canMine(GameTestHelper helper, ServerPlayer player, BlockPos half) {
        return helper.getBlockState(half).getDestroyProgress(player, helper.getLevel(), helper.absolutePos(half)) > 0;
    }

    @GameTest
    public void aRefusedPlayerIsToldWhy(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = besideTheWaystone(helper);
        Fixtures.add(helper, Fixtures.OWNER, "Theirs", LOWER, DISCOVER);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            player.setGameMode(mode);
            for (BlockPos half : List.of(LOWER, UPPER)) {
                helper.assertValueEqual(messagesOfHitting(helper, player, half), List.of(REFUSED),
                        "messages in " + mode);
                helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "Lower half broken in " + mode);
                helper.assertTrue(isHalf(helper, UPPER, DoubleBlockHalf.UPPER), "Upper half broken in " + mode);
            }
            helper.assertValueEqual(messagesOfHittingThePillar(helper, player), List.of(REFUSED), "pillar in " + mode);
        }
        helper.succeed();
    }

    @GameTest
    public void anAllowedPlayerIsNotWarned(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = besideTheWaystone(helper);
        helper.assertValueEqual(messagesOfHittingThePillar(helper, player), List.of(), "messages without a record");
        Fixtures.add(helper, player.getUUID(), "Mine", LOWER, DISCOVER);
        helper.assertValueEqual(messagesOfHittingThePillar(helper, player), List.of(), "messages for the pillar");
        player.setGameMode(GameType.SURVIVAL);
        helper.assertValueEqual(messagesOfHitting(helper, player, LOWER), List.of(), "messages in survival");
        player.setGameMode(GameType.CREATIVE);
        helper.assertValueEqual(messagesOfHitting(helper, player, UPPER), List.of(), "messages in creative");
        helper.assertBlockPresent(Blocks.AIR, LOWER);
        helper.succeed();
    }

    private static ServerPlayer besideTheWaystone(GameTestHelper helper) {
        place(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(LOWER.west(2)));
        player.teleportTo(near.x, near.y, near.z);
        return player;
    }

    private static List<String> messagesOfHitting(GameTestHelper helper, ServerPlayer player, BlockPos half) {
        return Fixtures.overlayMessages(player, () -> hit(helper, player, half, Action.START_DESTROY_BLOCK));
    }

    private static void hit(GameTestHelper helper, ServerPlayer player, BlockPos half, Action action) {
        player.gameMode.handleBlockBreakAction(helper.absolutePos(half), action, Direction.WEST,
                helper.getLevel().getMaxY(), 0);
    }

    // The game keeps a block whose mining the client finished too early, to break it later
    @GameTest
    public void aRefusedHitIsNotRemembered(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = besideTheWaystone(helper);
        player.setGameMode(GameType.SURVIVAL);
        WaystoneRecord theirs = Fixtures.add(helper, Fixtures.OWNER, "Theirs", LOWER, DISCOVER);
        BlockPos mine = LOWER.south(2);
        Fixtures.add(helper, player.getUUID(), "Mine", mine, DISCOVER);
        helper.setBlock(mine, Fixtures.WAYSTONE_BLOCK);

        hit(helper, player, LOWER, Action.START_DESTROY_BLOCK);
        hit(helper, player, LOWER, Action.STOP_DESTROY_BLOCK);
        player.gameMode.tick();
        theirs.getAccessSettings().setMode(PUBLIC);
        for (int tick = 0; tick < LONG_ENOUGH; tick++)
            player.gameMode.tick();
        helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "Broken without being mined");

        hit(helper, player, mine, Action.START_DESTROY_BLOCK);
        for (int tick = 0; tick < LONG_ENOUGH; tick++)
            player.gameMode.tick();
        helper.assertBlockPresent(Blocks.AIR, mine);
        helper.succeed();
    }

    private static List<String> messagesOfHittingThePillar(GameTestHelper helper, ServerPlayer player) {
        return Fixtures.overlayMessages(player, () -> new PillarHitbox(helper.absolutePos(LOWER)).attack(player));
    }

    @GameTest
    public void travellingKeepsTheWaystoneWhole(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Walled in", LOWER, PUBLIC);
        place(helper);
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                if (x != 0 || z != 0)
                    for (int y = 0; y <= 2; y++)
                        helper.setBlock(LOWER.offset(x, y, z), Blocks.STONE);
        helper.setBlock(UPPER.above(), Blocks.STONE);

        Teleporter.travel(player, record);
        helper.assertTrue(isHalf(helper, UPPER, DoubleBlockHalf.UPPER), "Upper half destroyed");
        helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "Lower half destroyed");
        helper.assertTrue(player.blockPosition().equals(helper.absolutePos(UPPER.above())), "Not on top");
        helper.assertBlockPresent(Blocks.AIR, UPPER.above());
        helper.succeed();
    }

    @GameTest
    public void everyStyleHasAModel(GameTestHelper helper) {
        int engraved = 0;
        for (WaystoneStyle style : WaystoneStyle.values()) {
            WaystoneModel model = new WaystoneModel(style);
            long heads = model.getParts().stream().filter(part -> part.getItem().is(Items.PLAYER_HEAD)).count();
            helper.assertValueEqual(heads, style.isEngraved() ? 8L : 0L, "heads of " + style);
            helper.assertValueEqual(model.getParts().size() - (int) heads, 3, "stone parts of " + style);
            helper.assertTrue(model.getParts().stream().noneMatch(part -> part.getItem().isEmpty()), "Empty part");
            if (style.isEngraved())
                engraved++;
        }
        helper.assertValueEqual(engraved, 10, "engraved styles");
        helper.succeed();
    }

    private static boolean shows(WaystoneModel model, String sprite) {
        return model.getCracks().size() == 4
                && model.getCracks().stream().allMatch(side -> side.getText().toString().contains(sprite));
    }

    private static boolean showsNothing(WaystoneModel model) {
        return model.getCracks().stream().allMatch(side -> side.getText().getString().isEmpty());
    }

    // The engraving hides the cracks of the block behind it
    @GameTest(maxTicks = 60)
    public void miningCracksTheEngraving(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        place(helper);
        WaystoneModel model = helper.getBlockEntity(LOWER, WaystoneBlockEntity.class).getModel();
        helper.assertTrue(showsNothing(model), "Cracks at rest");
        for (BlockPos half : List.of(LOWER, UPPER)) {
            mine(helper, player, half, 3);
            helper.assertTrue(shows(model, "destroy_stage_3"), "No cracks while mining");
            mine(helper, player, half, -1);
            helper.assertTrue(showsNothing(model), "Cracks left when giving up");
        }

        mine(helper, player, UPPER, 9);
        helper.assertTrue(shows(model, "destroy_stage_9"), "No cracks while mining");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(showsNothing(model), "Cracks left by a player who disappeared");
            helper.succeed();
        });
    }

    private static void mine(GameTestHelper helper, ServerPlayer player, BlockPos half, int progress) {
        PolymerBlockUtils.BREAKING_PROGRESS_UPDATE.invoker().onBreakingProgressUpdate(player, helper.absolutePos(half),
                helper.getBlockState(half), progress);
    }

    @GameTest
    public void theNameAboveFollowsTheSettings(GameTestHelper helper) {
        helper.setBlock(LOWER, Fixtures.WAYSTONE_BLOCK);
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Home", LOWER, PUBLIC);
        WaystoneBlockEntity entity = helper.getBlockEntity(LOWER, WaystoneBlockEntity.class);

        entity.tick(helper.getLevel());
        helper.assertTrue(entity.getShownName() == null, "Shown by default");
        record.setNameShown(true);
        entity.tick(helper.getLevel());
        helper.assertValueEqual(entity.getShownName(), "Home", "name above");
        record.setWaystoneName("Farm");
        entity.tick(helper.getLevel());
        helper.assertValueEqual(entity.getShownName(), "Farm", "name above");
        record.setNameShown(false);
        entity.tick(helper.getLevel());
        helper.assertTrue(entity.getShownName() == null, "Still shown");
        helper.succeed();
    }
}
