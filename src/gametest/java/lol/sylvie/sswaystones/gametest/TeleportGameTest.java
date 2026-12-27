/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Departures;
import lol.sylvie.sswaystones.teleport.Teleporter;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class TeleportGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(4, 2, 4);
    // Far enough for the arrival to be another place, near enough to stay loaded
    private static final BlockPos START = new BlockPos(4, 20, 4);
    private static final int DELAY = 40;

    private static WaystoneRecord waystone(GameTestHelper helper, Direction front) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8))
            helper.setBlock(pos, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(3, 19, 3, 5, 19, 5))
            helper.setBlock(pos, Blocks.STONE);
        helper.setBlock(WAYSTONE, ModBlocks.WAYSTONE.defaultBlockState().setValue(WaystoneBlock.FACING, front));
        return Fixtures.add(helper, Fixtures.OWNER, "Target", WAYSTONE, PUBLIC);
    }

    private static ServerPlayer traveller(GameTestHelper helper) {
        ServerPlayer player = Fixtures.survivor(helper);
        Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(START));
        player.teleportTo(start.x, start.y, start.z);
        return player;
    }

    private static boolean isAt(GameTestHelper helper, Vec3 position, BlockPos pos) {
        return position.closerThan(Vec3.atBottomCenterOf(helper.absolutePos(pos)), 0.6);
    }

    @GameTest(maxTicks = 80)
    public void leavesAfterStandingStill(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        Departures.request(player, record);
        helper.assertTrue(isAt(helper, player.position(), START), "Left right away");
        helper.runAfterDelay(DELAY - 5,
                () -> helper.assertTrue(isAt(helper, player.position(), START), "Left too early"));
        helper.runAfterDelay(DELAY + 5, () -> {
            helper.assertTrue(isAt(helper, player.position(), WAYSTONE.east()), "Not arrived");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void movingCancels(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        Departures.request(player, record);
        helper.runAfterDelay(10, () -> player.teleportTo(player.getX() + 1, player.getY(), player.getZ()));
        helper.runAfterDelay(12, () -> player.teleportTo(player.getX() - 1, player.getY(), player.getZ()));
        helper.runAfterDelay(DELAY + 20, () -> {
            helper.assertTrue(isAt(helper, player.position(), START), "Left after moving");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void beingHurtCancels(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        Departures.request(player, record);
        helper.runAfterDelay(10, () -> {
            float health = player.getHealth();
            player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1);
            helper.assertTrue(player.getHealth() < health, "The test needs a player who can be hurt");
        });
        helper.runAfterDelay(DELAY + 20, () -> {
            helper.assertTrue(isAt(helper, player.position(), START), "Left after being hurt");
            helper.succeed();
        });
    }

    @GameTest
    public void arrivesInFrontFacingAway(GameTestHelper helper) {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            WaystoneRecord record = waystone(helper, front);
            ServerPlayer player = traveller(helper);
            helper.assertTrue(Teleporter.travel(player, record), "Refused");
            helper.assertTrue(isAt(helper, player.position(), WAYSTONE.relative(front)), "Not in front: " + front);
            helper.assertValueEqual(Direction.fromYRot(player.getYRot()), front, "look");
        }
        helper.succeed();
    }

    @GameTest
    public void takesAnotherSideWhenTheFrontIsClosedOrDangerous(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (int z = -1; z <= 1; z++)
            for (int y = 0; y <= 3; y++)
                helper.setBlock(WAYSTONE.offset(1, y, z), Blocks.STONE);
        helper.setBlock(WAYSTONE.south(), Blocks.LAVA);
        helper.setBlock(WAYSTONE.north().below(), Blocks.MAGMA_BLOCK);
        ServerPlayer player = traveller(helper);
        Teleporter.travel(player, record);
        Vec3 offset = player.position().subtract(Vec3.atBottomCenterOf(record.getPos()));
        helper.assertTrue(offset.x < -0.5, "Expected one of the three back places: " + offset);
        helper.assertTrue(helper.getBlockState(WAYSTONE.east()).is(Blocks.STONE), "The wall was destroyed");
        helper.succeed();
    }

    @GameTest
    public void followsTheGround(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        helper.setBlock(WAYSTONE.east(), Blocks.STONE);
        ServerPlayer player = traveller(helper);
        Teleporter.travel(player, record);
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.east().above()), "Not on the step in front");
        helper.succeed();
    }

    @GameTest
    public void buildsNothingWhenThereIsRoom(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        helper.setBlock(WAYSTONE.west().below(), Blocks.AIR);
        Teleporter.travel(traveller(helper), record);
        helper.assertBlockPresent(Blocks.AIR, WAYSTONE.west().below());
        helper.succeed();
    }

    @GameTest
    public void buildsAPlatformInTheVoid(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 1, 8))
            helper.setBlock(pos, Blocks.AIR);
        ServerPlayer player = traveller(helper);
        Teleporter.travel(player, record);
        helper.assertBlockPresent(Blocks.COBBLESTONE, WAYSTONE.east().below());
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.east()), "Not in front");
        helper.succeed();
    }

    @GameTest
    public void onlyPaysForARealTravel(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        var config = Waystones.configuration.getInstance();
        int cost = config.xpCost;
        config.xpCost = 2;
        try {
            helper.assertFalse(Teleporter.travel(player, record), "Left without the levels");
            player.giveExperienceLevels(5);
            Departures.request(player, record);
            helper.assertValueEqual(player.experienceLevel, 5, "levels while waiting");
            Teleporter.travel(player, record);
            helper.assertValueEqual(player.experienceLevel, 3, "levels after leaving");

            helper.setBlock(WAYSTONE, Blocks.AIR);
            helper.assertFalse(Teleporter.travel(player, record), "Left for a missing waystone");
            helper.assertValueEqual(player.experienceLevel, 3, "levels after a refusal");
        } finally {
            config.xpCost = cost;
        }
        helper.succeed();
    }

    @GameTest
    public void remembersTheLastUse(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        long before = System.currentTimeMillis();
        Teleporter.travel(player, record);
        helper.assertTrue(WaystoneStorage.getPlayerState(player).getLastUsed(record.getHash()) >= before, "Not kept");
        helper.succeed();
    }

    private static Horse ride(GameTestHelper helper, ServerPlayer player) {
        Horse horse = helper.spawn(EntityTypes.HORSE, START);
        horse.setTamed(true);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        player.startRiding(horse);
        helper.assertTrue(horse.getControllingPassenger() == player, "The test needs a ridden horse");
        return horse;
    }

    @GameTest
    public void theMountComesAlong(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        Horse horse = ride(helper, player);
        helper.assertTrue(Teleporter.travel(player, record), "Refused");
        helper.assertTrue(player.getVehicle() == horse, "Fell off");
        double distance = horse.position().distanceTo(Vec3.atBottomCenterOf(record.getPos()));
        helper.assertTrue(distance > 1 && distance < 5, "Horse at " + distance);
        helper.assertTrue(helper.getLevel().noCollision(horse), "Horse in a wall");
        helper.succeed();
    }

    @GameTest
    public void aMountNeedsRoom(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(0, 4, 0, 8, 4, 8))
            helper.setBlock(pos, Blocks.STONE);
        for (int side : new int[]{2, 6})
            for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 8, 3, 8))
                if (pos.getX() == side || pos.getZ() == side)
                    helper.setBlock(pos, Blocks.STONE);
        ServerPlayer player = traveller(helper);
        Horse horse = ride(helper, player);
        helper.assertFalse(Teleporter.travel(player, record), "Left without room for the horse");
        helper.assertTrue(player.getVehicle() == horse && isAt(helper, horse.position(), START), "Moved anyway");
        helper.succeed();
    }

    @GameTest
    public void nobodyIsTakenByTheDriver(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer driver = traveller(helper);
        ServerPlayer passenger = traveller(helper);
        var boat = helper.spawn(EntityTypes.OAK_BOAT, START);
        driver.startRiding(boat);
        passenger.startRiding(boat);
        helper.assertTrue(boat.getControllingPassenger() == driver, "The test needs a driver");
        helper.assertTrue(passenger.getVehicle() == boat, "The test needs a passenger");

        helper.assertTrue(Teleporter.travel(driver, record), "Refused");
        helper.assertTrue(isAt(helper, driver.position(), WAYSTONE.east()), "Driver not arrived");
        helper.assertTrue(isAt(helper, boat.position(), START), "Took the boat of the passenger");
        helper.assertTrue(passenger.getVehicle() == boat, "Passenger thrown out");
        helper.succeed();
    }

    @GameTest
    public void whatThePlayerDoesNotSteerStays(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        var minecart = helper.spawn(EntityTypes.MINECART, START);
        player.startRiding(minecart);
        helper.assertTrue(player.getVehicle() == minecart, "The test needs a ridden minecart");
        helper.assertTrue(Teleporter.travel(player, record), "Refused");
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.east()), "Not arrived");
        helper.assertTrue(isAt(helper, minecart.position(), START), "Took the minecart");
        helper.succeed();
    }

    @GameTest
    public void ledAnimalsComeAlong(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer player = traveller(helper);
        Sheep led = helper.spawn(EntityTypes.SHEEP, START);
        Sheep free = helper.spawn(EntityTypes.SHEEP, START);
        led.setLeashedTo(player, true);
        Teleporter.travel(player, record);
        helper.assertTrue(led.position().closerThan(player.position(), 3), "Sheep left behind");
        helper.assertTrue(led.getLeashHolder() == player, "Lead lost");
        helper.assertTrue(isAt(helper, free.position(), START), "Took somebody else's sheep");
        helper.assertTrue(helper.getEntities(EntityTypes.ITEM).isEmpty(), "Lead dropped");
        helper.succeed();
    }

    @GameTest
    public void ledAnimalsDoNotCrossWalls(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(3, 2, 3, 5, 4, 5))
            if (pos.getX() != 4 || pos.getZ() != 4)
                helper.setBlock(pos, Blocks.STONE);
        ServerPlayer player = traveller(helper);
        Sheep led = helper.spawn(EntityTypes.SHEEP, START);
        led.setLeashedTo(player, true);
        Teleporter.travel(player, record);
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.above(2)), "Player not on top");
        helper.assertTrue(isAt(helper, led.position(), WAYSTONE.above(2)), "Sheep behind the wall");
        helper.succeed();
    }
}
