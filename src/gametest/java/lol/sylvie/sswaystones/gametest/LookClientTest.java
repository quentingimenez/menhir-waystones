/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import lol.sylvie.sswaystones.gui.JavaViewerGui;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.util.HashUtil;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Takes pictures of the waystones in a real client, to be looked at by a
 * person: ./gradlew runClientGameTest
 */
public class LookClientTest implements FabricClientGameTest {
    private static final int GROUND = -60;
    // Numbered by SDL
    private static final int LEFT_BUTTON = 1;
    private static final double[] CURSOR = new double[2];

    private static void picture(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }

    private static void look(TestServerContext server, double x, double y, double z, float yaw, float pitch) {
        server.runCommand("tp @a %s %s %s %s %s".formatted(x, y, z, yaw, pitch));
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> client.options.languageCode = "fr_fr");
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            int i = 0;
            for (WaystoneStyle style : WaystoneStyle.values()) {
                server.runCommand("setblock %d %d %d %s".formatted((i % 5) * 3, GROUND, -(i / 5) * 4, style.getId()));
                i++;
            }
            server.runCommand("gamemode creative @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            look(server, 6.5, GROUND + 3, 8, 180, 22);
            context.waitTicks(200); // Skins are downloaded
            context.runOnClient(client -> client.gui.hud.toggle());
            picture(context, "gallery");

            server.runCommand("gamemode survival @a");
            for (int column : new int[]{0, 1, 3}) {
                double x = column * 3 + 0.5;
                look(server, x + 1, GROUND, 2.6, 155, 5);
                context.waitTicks(20);
                picture(context, "rest" + column);
                look(server, x, GROUND, 2.3, 180, 5);
                context.waitTicks(20);
                context.getInput().holdKey(options -> options.keyAttack);
                for (int step = 1; step <= 4; step++) {
                    context.waitTicks(10);
                    picture(context, "mining" + column + "_" + step);
                }
                context.getInput().releaseKey(options -> options.keyAttack);
                context.waitTicks(30);
                picture(context, "after" + column);
            }

            photographMenus(context, server);
            rideToTheNether(context, server);
        }
    }

    private static void photographMenus(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            add(storage, player, "Mine de fer", new BlockPos(840, 12, 30), Level.OVERWORLD, Items.IRON_PICKAXE);
            add(storage, player, "Ferme", new BlockPos(120, 64, -40), Level.OVERWORLD, Items.WHEAT);
            add(storage, player, "Forteresse", new BlockPos(20, 60, 20), Level.NETHER, Items.BLAZE_ROD);
            add(storage, player, "Tour de l'End", new BlockPos(900, 70, 0), Level.END, Items.ELYTRA);
            WaystoneRecord base = add(storage, player, "Base", new BlockPos(-300, 70, 200), Level.OVERWORLD,
                    Items.CAMPFIRE);
            WaystoneStorage.getPlayerState(player).setFavorite(base.getHash(), true);
        });
        look(server, 6.5, GROUND, 2.6, 180, 5);
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(40);
        context.takeScreenshot("menu");
        hover(context, 0, 0, "menu_waystone");
        hover(context, 0, 5, "menu_sort");
        hover(context, 1, 5, "menu_filter");
        hover(context, 8, 5, "menu_settings");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        context.takeScreenshot("settings");
        context.setScreen(() -> null);
    }

    private static void hover(ClientGameTestContext context, int column, int row, String name) {
        context.runOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            double left = (client.getWindow().getGuiScaledWidth() - 176) / 2.0;
            double top = (client.getWindow().getGuiScaledHeight() - 222) / 2.0;
            CURSOR[0] = (left + 16 + column * 18) * scale;
            CURSOR[1] = (top + 26 + row * 18) * scale;
        });
        context.getInput().setCursorPos(CURSOR[0], CURSOR[1]);
        context.waitTicks(5);
        context.takeScreenshot(name);
    }

    private static WaystoneRecord add(WaystoneStorage storage, ServerPlayer owner, String name, BlockPos pos,
            ResourceKey<Level> level, Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner.getUUID(), owner.getName().getString(), name, pos, level,
                new WaystoneRecord.AccessSettings(), icon);
        storage.waystones.put(record.getHash(), record);
        return record;
    }

    // The game test server has no other dimension
    private static void rideToTheNether(ClientGameTestContext context, TestServerContext server) {
        BlockPos pos = new BlockPos(20, 60, 20);
        server.runOnServer(minecraft -> {
            ServerLevel nether = minecraft.getLevel(Level.NETHER);
            for (BlockPos block : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, 5, 5)))
                nether.setBlockAndUpdate(block, (block.getY() < 60 ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState());
            nether.setBlockAndUpdate(pos, ModBlocks.NETHER_BRICK_WAYSTONE.defaultBlockState());

            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            player.giveExperienceLevels(3);
            ServerLevel level = player.level();
            Horse horse = EntityTypes.HORSE.spawn(level, player.blockPosition(), EntitySpawnReason.COMMAND);
            horse.setTamed(true);
            horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            Sheep sheep = EntityTypes.SHEEP.spawn(level, player.blockPosition(), EntitySpawnReason.COMMAND);
            sheep.setLeashedTo(player, true);
            player.startRiding(horse);
        });
        context.waitTicks(10);
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            WaystoneStorage.getPlayerState(player).setFavorite(HashUtil.getHash(pos, Level.NETHER), true);
            new JavaViewerGui(player, null).open();
        });
        context.waitTicks(10);
        // After the other favorite
        hover(context, 1, 0, "menu_nether");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.runOnClient(client -> client.gui.hud.toggle());
        context.waitTicks(20);
        context.takeScreenshot("waiting");
        context.waitTicks(100);
        context.takeScreenshot("nether");
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            check(player.level().dimension() == Level.NETHER, "Not in the Nether");
            check(player.getVehicle() instanceof Horse, "Horse left behind: " + player.getVehicle());
            check(Leashable.leashableLeashedTo(player).size() == 1, "Sheep left behind");
            check(player.experienceLevel == 2, "Levels: " + player.experienceLevel);
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition)
            throw new AssertionError(message);
    }
}
