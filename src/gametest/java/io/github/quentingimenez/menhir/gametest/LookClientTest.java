/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.block.WaystoneStyle;
import io.github.quentingimenez.menhir.gui.IconChoices;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.util.HashUtil;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.inventory.RecipeBookType;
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

            photographItems(context, server, false);
            photographItems(context, server, true);
            photographMenus(context, server);
            rideToTheNether(context, server);
        }
    }

    private static void photographItems(ClientGameTestContext context, TestServerContext server, boolean hasPack) {
        String name = hasPack ? "items_pack" : "items";
        BlockPos table = new BlockPos(6, GROUND, 4);
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, hasPack);
            player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            giveItems(player);
        });
        look(server, 6.5, GROUND, 2.6, 0, 40);
        context.runOnClient(client -> client.gui.hud.toggle());
        photographHand(context, server, name + "_hand", "sandstone_waystone", "mud_bricks_waystone");
        look(server, 6.5, GROUND, 2.6, 0, 25);
        server.runCommand("item replace entity @a weapon.mainhand with menhir:portable_waystone");
        photographHand(context, server, name + "_portable", "portable_waystone", "portable_waystone");
        server.runCommand("item replace entity @a weapon.mainhand with menhir:waystone");
        look(server, 6.5, GROUND, 2.6, 0, 40);
        context.waitTicks(20);
        context.runOnClient(client -> client.gui.hud.toggle());
        photographRecipeBook(context, name);
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            player.level().setBlockAndUpdate(table, Blocks.AIR.defaultBlockState());
            player.getInventory().clearContent();
        });
        context.waitTicks(10);
    }

    private static void giveItems(ServerPlayer player) {
        player.getInventory().clearContent();
        ModItems.WAYSTONES.forEach(item -> player.getInventory().add(new ItemStack(item)));
        player.getInventory().add(new ItemStack(ModItems.PORTABLE_WAYSTONE));
        player.getInventory().add(new ItemStack(Items.ENDER_EYE));
        player.getRecipeBook().setOpen(RecipeBookType.CRAFTING, true);
        player.getRecipeBook().sendInitialRecipeBook(player);
    }

    // With two items on the table
    private static void photographHand(ClientGameTestContext context, TestServerContext server, String name,
            String left, String right) {
        String dropped = "summon item %s %d 4.5 {PickupDelay:32767,Item:{id:\"menhir:%s\"}}";
        server.runCommand(dropped.formatted("6.8", GROUND + 1, left));
        server.runCommand(dropped.formatted("6.2", GROUND + 1, right));
        context.waitTicks(20);
        picture(context, name);
        server.runCommand("kill @e[type=item]");
    }

    private static void photographRecipeBook(ClientGameTestContext context, String name) {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(40);
        // In the book, on the left of the table
        point(context, -111, -40);
        check(context.computeOnClient(client -> client.gui.screen() != null), "The table is closed");
        context.takeScreenshot(name);
        context.setScreen(() -> null);
    }

    private static void photographMenus(ClientGameTestContext context, TestServerContext server) {
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, false);
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            add(storage, player, "Mine de fer", new BlockPos(840, 12, 30), Level.OVERWORLD, Items.IRON_PICKAXE);
            add(storage, player, "Ferme", new BlockPos(120, 64, -40), Level.OVERWORLD, Items.WHEAT);
            add(storage, player, "Forteresse", new BlockPos(20, 60, 20), Level.NETHER, Items.BLAZE_ROD);
            add(storage, player, "Tour de l'End", new BlockPos(900, 70, 0), Level.END, Items.ELYTRA);
            WaystoneRecord base = add(storage, player, "Base", new BlockPos(-300, 70, 200), Level.OVERWORLD,
                    Items.CAMPFIRE);
            base.getAccessSettings().setMode(AccessMode.PUBLIC);
            WaystoneStorage.getPlayerState(player).setFavorite(base.getHash(), true);
        });
        look(server, 6.5, GROUND, 2.6, 180, 5);
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(40);
        context.takeScreenshot("menu");
        hover(context, 6, 0, 0, "menu_waystone");
        hover(context, 6, 2, 0, "menu_cost");
        context.getInput().pressKey(options -> options.keySwapOffhand);
        context.waitTicks(20);
        hover(context, 6, 0, 0, "menu_details");
        check(context.computeOnClient(client -> client.player.getOffhandItem().isEmpty()), "An icon is in the hand");
        hover(context, 6, 0, 5, "menu_sort");
        hover(context, 6, 1, 5, "menu_filter");
        hover(context, 6, 8, 5, "menu_settings");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        context.takeScreenshot("settings");
        hover(context, 3, 5, 1, "settings_access");
        hover(context, 3, 2, 1, "settings_show_name");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        hover(context, 3, 3, 1, "settings_icon");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        hover(context, 5, 4, 4, "icons");
        hover(context, 5, 6, 0, "icons_chosen");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        hover(context, 3, 1, 1, "settings_name");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        context.takeScreenshot("rename");
        rename(context, "Port du nord");
        context.waitTicks(20);
        context.takeScreenshot("renamed");
        server.runOnServer(minecraft -> {
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            check(storage.getWaystones().values().stream()
                    .anyMatch(record -> record.getWaystoneName().equals("Port du nord")
                            && record.getIcon() == IconChoices.ALL.get(6)),
                    "Not renamed");
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            for (int i = 0; i < 100; i++)
                add(storage, player, "Zone " + i, new BlockPos(i, 100, 5000), Level.OVERWORLD,
                        IconChoices.ALL.get(i % IconChoices.ALL.size()));
            new JavaViewerGui(player, null).open();
        });
        context.waitTicks(10);
        hover(context, 6, 5, 5, "page_first");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        hover(context, 6, 8, 8, "page_middle");
        photographSettings(context, server);
        photographSearch(context, server, false);
        photographSearch(context, server, true);
        server.runOnServer(minecraft -> {
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().startsWith("Zone"))
                    .toList().forEach(storage::destroyWaystone);
        });
        context.setScreen(() -> null);
        look(server, 5, GROUND, 4.5, 200, -5);
        context.waitTicks(20);
        picture(context, "name_above");
    }

    // With the pack, and every button there is: an operator in front of the waystone of someone else
    private static void photographSettings(ClientGameTestContext context, TestServerContext server) {
        WaystoneRecord other = new WaystoneRecord(Fixtures.OWNER, "Owner", "Village", new BlockPos(60, 70, 60),
                Level.OVERWORLD, new AccessSettings(), Items.BELL);
        other.getAccessSettings().setMode(AccessMode.PRIVATE);
        for (String guest : new String[]{"Alex", "Bob", "Zoe"})
            other.getAccessSettings().setInvited(new NameAndId(UUID.nameUUIDFromBytes(guest.getBytes()), guest), true);
        openAsOperator(context, server, player -> {
            WaystoneStorage.getServerState(player).addWaystone(other);
            return Menus.openSettings(player, other);
        });
        hover(context, 3, 6, 2, "pack_settings");
        openAsOperator(context, server, player -> {
            Menus.click(Menus.openSettings(player, other), 12);
            return Menus.openGui(player);
        });
        hover(context, 5, 3, 4, "pack_icons");
        openAsOperator(context, server, player -> {
            Menus.click(Menus.openSettings(player, other), 15);
            return Menus.openGui(player);
        });
        hover(context, 6, 8, 5, "pack_players");
        openAsOperator(context, server, player -> {
            WaystoneStorage.getServerState(player).destroyWaystone(other);
            Menus.click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
            return Menus.openGui(player);
        });
        hover(context, 3, 1, 1, "pack_forget");
    }

    private static void openAsOperator(ClientGameTestContext context, TestServerContext server,
            Function<ServerPlayer, SimpleGui> menu) {
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, true);
            SimpleGui before = Menus.openGui(player);
            Fixtures.asOperator(player, () -> check(menu.apply(player) != before, "No menu"));
        });
        context.waitTicks(20);
    }

    private static void photographSearch(ClientGameTestContext context, TestServerContext server, boolean hasPack) {
        String name = hasPack ? "pack_" : "plain_";
        server.runOnServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, hasPack);
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().endsWith("7"))
                    .forEach(record -> WaystoneStorage.getPlayerState(player).setFavorite(record.getHash(), true));
            new JavaViewerGui(player, storage.getAccessibleWaystones(player, null).getFirst()).open();
        });
        context.waitTicks(20);
        if (hasPack) {
            hover(context, 6, 7, 5, name + "next");
            context.getInput().pressMouse(LEFT_BUTTON);
            context.waitTicks(20);
            hover(context, 6, 1, 5, name + "dimensions");
        }
        hover(context, 6, 2, 5, name + "list");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        point(context, 0, 100);
        context.takeScreenshot(name + "search");
        for (String text : new String[]{"zone 7", "PORT", "xyz", "zone 1"}) {
            search(context, text);
            context.takeScreenshot(name + "search_" + text.replace(' ', '_'));
            check(context.computeOnClient(client -> client.player.containerMenu.getSlot(2).hasItem()), "No way back");
        }
        // The first result, then the button which clears the text
        point(context, -72, 9);
        context.takeScreenshot(name + "search_result");
        point(context, -53, -28);
        context.getInput().pressMouse(LEFT_BUTTON);
        context.waitTicks(20);
        context.takeScreenshot(name + "search_cleared");
        check(context.computeOnClient(client -> find(client.gui.screen(), EditBox.class).getValue()).isEmpty(),
                "Text not cleared");
        context.setScreen(() -> null);
    }

    static void search(ClientGameTestContext context, String text) {
        context.runOnClient(client -> find(client.gui.screen(), EditBox.class).setValue(text));
        context.waitTicks(20);
    }

    private static void hover(ClientGameTestContext context, int rows, int column, int row, String name) {
        point(context, column * 18 - 72, row * 18 - 31 - rows * 9);
        context.takeScreenshot(name);
    }

    // From the middle of the window, in pixels of the menus
    private static void point(ClientGameTestContext context, int x, int y) {
        context.runOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            CURSOR[0] = (client.getWindow().getGuiScaledWidth() / 2.0 + x) * scale;
            CURSOR[1] = (client.getWindow().getGuiScaledHeight() / 2.0 + y) * scale;
        });
        context.getInput().setCursorPos(CURSOR[0], CURSOR[1]);
        context.waitTicks(5);
    }

    private static WaystoneRecord add(WaystoneStorage storage, ServerPlayer owner, String name, BlockPos pos,
            ResourceKey<Level> level, Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner.getUUID(), owner.getName().getString(), name, pos, level,
                new AccessSettings(), icon);
        storage.addWaystone(record);
        return record;
    }

    private static void rideToTheNether(ClientGameTestContext context, TestServerContext server) {
        BlockPos pos = new BlockPos(20, 60, 20);
        server.runOnServer(minecraft -> {
            ServerLevel nether = minecraft.getLevel(Level.NETHER);
            for (BlockPos block : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, 5, 5)))
                nether.setBlockAndUpdate(block, (block.getY() < 60 ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState());
            nether.setBlockAndUpdate(pos,
                    ModBlocks.WAYSTONES.get(WaystoneStyle.NETHER_BRICK.ordinal()).defaultBlockState());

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
        hover(context, 6, 1, 0, "menu_nether");
        context.getInput().pressMouse(LEFT_BUTTON);
        context.runOnClient(client -> client.gui.hud.toggle());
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

    // Types in the window of the game and presses its first button
    private static void rename(ClientGameTestContext context, String name) {
        context.runOnClient(client -> {
            EditBox field = find(client.gui.screen(), EditBox.class);
            field.setValue(name);
            Button done = find(client.gui.screen(), Button.class);
            CURSOR[0] = (done.getX() + done.getWidth() / 2.0) * client.getWindow().getGuiScale();
            CURSOR[1] = (done.getY() + done.getHeight() / 2.0) * client.getWindow().getGuiScale();
        });
        context.getInput().setCursorPos(CURSOR[0], CURSOR[1]);
        context.waitTicks(5);
        context.takeScreenshot("rename_typed");
        context.getInput().pressMouse(LEFT_BUTTON);
    }

    private static <T> T find(ContainerEventHandler parent, Class<T> type) {
        for (GuiEventListener child : parent.children()) {
            if (type.isInstance(child))
                return type.cast(child);
            T found = child instanceof ContainerEventHandler container ? find(container, type) : null;
            if (found != null)
                return found;
        }
        return null;
    }
}
