/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import java.util.List;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.block.WaystoneBlockEntity;
import lol.sylvie.sswaystones.block.WaystoneModel;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import lol.sylvie.sswaystones.item.ModItems;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Teleporter;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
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
    private static final BlockPos LOWER = new BlockPos(3, 2, 3);
    private static final BlockPos UPPER = LOWER.above();

    private static void place(GameTestHelper helper) {
        BlockState state = ModBlocks.WAYSTONE.defaultBlockState();
        helper.setBlock(LOWER, state);
        helper.setBlock(UPPER, state.setValue(WaystoneBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static boolean isHalf(GameTestHelper helper, BlockPos pos, DoubleBlockHalf half) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof WaystoneBlock && state.getValue(WaystoneBlock.HALF) == half;
    }

    private static void useItem(GameTestHelper helper, ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.WAYSTONE);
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
        helper.assertValueEqual(storage.waystones.size(), 1, "waystones");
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
        helper.assertTrue(storage.waystones.isEmpty(), "Waystone recorded without a block");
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
        helper.assertValueEqual(storage.waystones.size(), 1, "waystones");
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
        helper.assertTrue(storage.waystones.isEmpty(), "Waystone still recorded");
        int count = helper.getEntities(EntityTypes.ITEM).stream().filter(item -> item.getItem().is(ModItems.WAYSTONE))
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

    // Villages and worlds from the original mod only have the lower half
    @GameTest
    public void lonelyLowerHalfGrows(GameTestHelper helper) {
        helper.setBlock(LOWER, ModBlocks.WAYSTONE);
        helper.succeedWhen(() -> helper.assertTrue(isHalf(helper, UPPER, DoubleBlockHalf.UPPER), "Not grown"));
    }

    @GameTest
    public void growingKeepsOtherBlocks(GameTestHelper helper) {
        helper.setBlock(UPPER, Blocks.STONE);
        helper.setBlock(LOWER, ModBlocks.WAYSTONE);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockPresent(Blocks.STONE, UPPER);
            helper.assertTrue(isHalf(helper, LOWER, DoubleBlockHalf.LOWER), "Lower half lost");
            helper.succeed();
        });
    }

    @GameTest
    public void serverWaystoneIsSolidFromTopToBottom(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Server", LOWER, PUBLIC);
        place(helper);
        for (BlockPos half : List.of(LOWER, UPPER)) {
            BlockPos pos = helper.absolutePos(half);
            record.getAccessSettings().setServerOwned(false);
            helper.assertTrue(helper.getBlockState(half).getDestroyProgress(player, helper.getLevel(), pos) > 0,
                    "A normal waystone can be broken");
            record.getAccessSettings().setServerOwned(true);
            helper.assertTrue(helper.getBlockState(half).getDestroyProgress(player, helper.getLevel(), pos) == 0,
                    "A server waystone cannot be broken");
        }
        helper.succeed();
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

    // Other tests empty the storage: everything happens in one tick
    @GameTest
    public void theNameAboveFollowsTheSettings(GameTestHelper helper) {
        helper.setBlock(LOWER, ModBlocks.WAYSTONE);
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Home", LOWER, PUBLIC);
        WaystoneBlockEntity entity = helper.getBlockEntity(LOWER, WaystoneBlockEntity.class);

        WaystoneBlockEntity.tick(helper.getLevel(), entity);
        helper.assertTrue(entity.getShownName() == null, "Shown by default");
        record.setNameShown(true);
        WaystoneBlockEntity.tick(helper.getLevel(), entity);
        helper.assertValueEqual(entity.getShownName(), "Home", "name above");
        record.setWaystoneName("Farm");
        WaystoneBlockEntity.tick(helper.getLevel(), entity);
        helper.assertValueEqual(entity.getShownName(), "Farm", "name above");
        record.setNameShown(false);
        WaystoneBlockEntity.tick(helper.getLevel(), entity);
        helper.assertTrue(entity.getShownName() == null, "Still shown");
        helper.succeed();
    }
}
