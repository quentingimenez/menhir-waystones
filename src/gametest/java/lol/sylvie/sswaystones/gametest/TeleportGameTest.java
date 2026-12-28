/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import java.util.List;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

public class TeleportGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(4, 2, 4);
    // Far enough for the arrival to be another place, near enough to stay loaded
    private static final BlockPos START = new BlockPos(4, 20, 4);

    private static WaystoneRecord waystone(GameTestHelper helper, Direction front) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8))
            helper.setBlock(pos, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(3, 19, 3, 5, 19, 5))
            helper.setBlock(pos, Blocks.STONE);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK.defaultBlockState().setValue(WaystoneBlock.FACING, front));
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
    public void aFallEndsWithTheTravel(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        ServerPlayer walker = traveller(helper);
        walker.fallDistance = 30;
        Teleporter.travel(walker, record);
        helper.assertValueEqual(walker.fallDistance, 0.0, "fall distance");

        ServerPlayer rider = traveller(helper);
        Horse horse = ride(helper, rider);
        rider.fallDistance = 30;
        horse.fallDistance = 30;
        Teleporter.travel(rider, record);
        helper.assertTrue(rider.getVehicle() != null, "Lost the horse");
        helper.assertValueEqual(rider.fallDistance, 0.0, "fall distance of the rider");
        helper.assertValueEqual(rider.getVehicle().fallDistance, 0.0, "fall distance of the horse");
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
        Fixtures.configured(config -> config.xpCost = 2, () -> {
            helper.assertFalse(Teleporter.travel(player, record), "Left without the levels");
            player.giveExperienceLevels(5);
            Teleporter.travel(player, record);
            helper.assertValueEqual(player.experienceLevel, 3, "levels after leaving");

            helper.setBlock(WAYSTONE, Blocks.AIR);
            helper.assertFalse(Teleporter.travel(player, record), "Left for a missing waystone");
            helper.assertValueEqual(player.experienceLevel, 3, "levels after a refusal");
        });
        helper.succeed();
    }

    @GameTest
    public void anotherDimensionHasItsOwnPrice(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        var server = helper.getLevel().getServer();
        WaystoneRecord near = Fixtures.add(helper, Fixtures.OWNER, "Near", WAYSTONE, PUBLIC);
        WaystoneRecord far = Fixtures.add(server, Fixtures.OWNER, "Far", WAYSTONE, Level.NETHER, PUBLIC, null);
        helper.assertValueEqual(Teleporter.getXpCost(player, near), 0, "price by default");
        helper.assertValueEqual(Teleporter.getXpCost(player, far), 1, "price of another dimension by default");
        Fixtures.configured(config -> {
            config.xpCost = 3;
            config.crossDimensionXpCost = 4;
        }, () -> {
            helper.assertValueEqual(Teleporter.getXpCost(player, near), 3, "price");
            helper.assertValueEqual(Teleporter.getXpCost(player, far), 4, "price of another dimension");
            player.setGameMode(GameType.CREATIVE);
            helper.assertValueEqual(Teleporter.getXpCost(player, far), 0, "price in creative mode");
        });
        helper.succeed();
    }

    @GameTest
    public void aMissingDimensionIsRefused(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = traveller(helper);
        player.giveExperienceLevels(5);
        WaystoneRecord record = Fixtures.addInLostDimension(helper, WAYSTONE);
        helper.assertFalse(Teleporter.travel(player, record), "Left for nowhere");
        helper.assertValueEqual(player.experienceLevel, 5, "levels");
        helper.assertValueEqual(storage.getWaystones().size(), 1, "waystones");
        helper.succeed();
    }

    @GameTest
    public void missingWaystonesAreForgottenWhenAsked(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        waystone(helper, Direction.EAST);
        helper.setBlock(WAYSTONE, Blocks.STONE);
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Target", WAYSTONE, PUBLIC);
        ServerPlayer player = traveller(helper);
        Fixtures.configured(config -> config.removeInvalidWaystones = false, () -> {
            helper.assertTrue(Teleporter.travel(player, record), "Refused");
            helper.assertFalse(storage.getWaystones().isEmpty(), "Forgotten");
        });
        helper.assertFalse(Teleporter.travel(player, record), "Left for a missing waystone");
        helper.assertTrue(storage.getWaystones().isEmpty(), "Still recorded");
        helper.succeed();
    }

    private static WaystoneRecord walledIn(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 5, 5, 5))
            if (pos.getX() != 4 || pos.getZ() != 4 || pos.getY() > 3)
                helper.setBlock(pos, Blocks.STONE);
        return record;
    }

    @GameTest
    public void nothingIsBrokenWithoutParanoia(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        Fixtures.configured(config -> config.safeTeleport = false,
                () -> helper.assertTrue(Teleporter.travel(traveller(helper), record), "Refused"));
        helper.assertBlockPresent(Blocks.STONE, WAYSTONE.above(2));
        helper.setBlock(WAYSTONE.above(2), Blocks.CHEST);
        Fixtures.configured(config -> config.safeTeleport = false,
                () -> helper.assertTrue(Teleporter.travel(traveller(helper), record), "Refused under a chest"));
        helper.assertBlockPresent(Blocks.CHEST, WAYSTONE.above(2));
        helper.succeed();
    }

    @GameTest
    public void protectedBlocksStay(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        helper.setBlock(WAYSTONE.above(3), Blocks.DIRT);
        Fixtures.configured(config -> config.safeTeleportUnremovableBlocks = List.of("minecraft:stone", "not an id"),
                () -> Teleporter.travel(traveller(helper), record));
        helper.assertBlockPresent(Blocks.STONE, WAYSTONE.above(2));
        helper.assertBlockPresent(Blocks.AIR, WAYSTONE.above(3));
        helper.succeed();
    }

    private static void refusedAndKept(GameTestHelper helper, WaystoneRecord record, String reason, Block... above) {
        for (int i = 0; i < above.length; i++)
            helper.setBlock(WAYSTONE.above(2 + i), above[i]);
        ServerPlayer player = traveller(helper);
        String what = above[0] + " and " + above[1];
        helper.assertValueEqual(Fixtures.overlayMessages(player, () -> Teleporter.travel(player, record)),
                List.of(reason), what);
        helper.assertTrue(isAt(helper, player.position(), START), "Moved to " + what);
        for (int i = 0; i < above.length; i++)
            helper.assertBlockPresent(above[i], WAYSTONE.above(2 + i));
    }

    // Anybody could put it over the waystone of somebody else
    @GameTest
    public void nobodyArrivesInADanger(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        for (boolean safe : new boolean[]{true, false}) {
            Fixtures.configured(config -> config.safeTeleport = safe, () -> {
                for (Block danger : List.of(Blocks.LAVA, Blocks.POWDER_SNOW, Blocks.MAGMA_BLOCK)) {
                    refusedAndKept(helper, record, "error.sswaystones.no_safe_place", danger, Blocks.STONE);
                    refusedAndKept(helper, record, "error.sswaystones.no_safe_place", Blocks.STONE, danger);
                }
            });
        }
        helper.setBlock(WAYSTONE.above(2), Blocks.AIR);
        helper.setBlock(WAYSTONE.above(3), Blocks.AIR);
        helper.succeed();
    }

    @GameTest
    public void theChestsOfOthersStay(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        refusedAndKept(helper, record, "error.sswaystones.no_safe_place", Blocks.STONE, Blocks.CHEST);
        refusedAndKept(helper, record, "error.sswaystones.no_safe_place", Blocks.CHEST, Blocks.STONE);
        helper.succeed();
    }

    // Like around the spawn of the world
    @GameTest
    public void nothingIsBrokenWhereThePlayerMayNot(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        whereNothingMayChange(helper,
                () -> refusedAndKept(helper, record, "error.sswaystones.no_safe_place", Blocks.STONE, Blocks.STONE));
        helper.succeed();
    }

    @GameTest
    public void nothingIsBuiltWhereThePlayerMayNot(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 8, 1, 8))
            helper.setBlock(pos, Blocks.AIR);
        ServerPlayer player = traveller(helper);
        whereNothingMayChange(helper, () -> helper.assertTrue(Teleporter.travel(player, record), "Refused"));
        helper.assertBlockPresent(Blocks.AIR, WAYSTONE.east().below());
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.above(2)), "Not on top");
        helper.succeed();
    }

    // The game answers the same outside the border and around the spawn of the world
    private static void whereNothingMayChange(GameTestHelper helper, Runnable action) {
        WorldBorder border = helper.getLevel().getWorldBorder();
        double x = border.getCenterX();
        double z = border.getCenterZ();
        double size = border.getSize();
        BlockPos here = helper.absolutePos(WAYSTONE);
        border.setCenter(here.getX() + 1000, here.getZ());
        border.setSize(10);
        try {
            action.run();
        } finally {
            border.setCenter(x, z);
            border.setSize(size);
        }
    }

    // Between two blocks which only touch by their edges
    @GameTest
    public void nobodyArrivesThroughACorner(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        WaystoneRecord record = walledIn(helper);
        for (int height = 0; height < 2; height++)
            helper.setBlock(WAYSTONE.offset(1, height, 1), Blocks.AIR);
        ServerPlayer player = traveller(helper);
        Teleporter.travel(player, record);
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.above(2)), "In the closed room");

        for (int height = 0; height < 2; height++)
            helper.setBlock(WAYSTONE.offset(1, height, 0), Blocks.IRON_BARS);
        helper.setBlock(WAYSTONE.offset(1, 1, 0), Blocks.AIR);
        Teleporter.travel(player, record);
        helper.assertTrue(isAt(helper, player.position(), WAYSTONE.offset(1, 0, 1)), "Not beside an open place");
        helper.succeed();
    }

    @GameTest
    public void waystonesAboveStay(GameTestHelper helper) {
        for (boolean safe : new boolean[]{true, false}) {
            for (int gap = 0; gap <= 1; gap++) {
                WaystoneStorage storage = Fixtures.emptyStorage(helper);
                WaystoneRecord record = walledIn(helper);
                BlockPos above = WAYSTONE.above(2 + gap);
                helper.setBlock(above, Fixtures.WAYSTONE_BLOCK);
                helper.setBlock(above.above(), Fixtures.WAYSTONE_BLOCK.defaultBlockState().setValue(WaystoneBlock.HALF,
                        DoubleBlockHalf.UPPER));
                WaystoneRecord other = Fixtures.add(helper, Fixtures.OWNER, "Above", above, DISCOVER);
                ServerPlayer player = traveller(helper);

                Fixtures.configured(config -> config.safeTeleport = safe, () -> Teleporter.travel(player, record));
                helper.assertBlockPresent(Fixtures.WAYSTONE_BLOCK, above);
                helper.assertBlockPresent(Fixtures.WAYSTONE_BLOCK, above.above());
                helper.assertTrue(storage.getWaystone(other.getHash()) == other, "Record lost");
                helper.assertTrue(isAt(helper, player.position(), above.above(2)), "Not above both");
                helper.setBlock(above, Blocks.AIR);
            }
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

    @GameTest
    public void ledAnimalsNeedRoom(GameTestHelper helper) {
        WaystoneRecord record = waystone(helper, Direction.EAST);
        for (BlockPos pos : BlockPos.betweenClosed(0, 4, 0, 8, 4, 8))
            helper.setBlock(pos, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 8, 3, 8))
            if (pos.getZ() != 4)
                helper.setBlock(pos, Blocks.STONE);
        ServerPlayer player = traveller(helper);
        Horse horse = helper.spawn(EntityTypes.HORSE, START);
        horse.setTamed(true);
        horse.setLeashedTo(player, true);
        helper.assertValueEqual(Fixtures.overlayMessages(player, () -> Teleporter.travel(player, record)),
                List.of("error.sswaystones.no_room_for_animals"), "messages");
        helper.assertTrue(isAt(helper, player.position(), START) && isAt(helper, horse.position(), START), "Moved");
        helper.assertTrue(horse.getLeashHolder() == player, "Lead lost");
        horse.removeLeash();
        helper.assertTrue(Teleporter.travel(player, record), "Refused alone");
        helper.succeed();
    }
}
