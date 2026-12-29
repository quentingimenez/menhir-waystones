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
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Function;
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

/** Takes pictures of the waystones and of their menus, to be looked at by a person. */
final class LookScenario {
    private static final int GROUND = -60;

    private final GameClient client;

    LookScenario(GameClient client) {
        this.client = client;
    }

    private void look(double x, double y, double z, float yaw, float pitch) {
        client.command("tp @a %s %s %s %s %s".formatted(x, y, z, yaw, pitch));
    }

    void play() {
        int i = 0;
        for (WaystoneStyle style : WaystoneStyle.values()) {
            client.command("setblock %d %d %d %s".formatted((i % 5) * 3, GROUND, -(i / 5) * 4, style.getId()));
            i++;
        }
        client.command("gamemode creative @a");
        client.command("effect give @a minecraft:night_vision infinite 0 true");
        look(6.5, GROUND + 3, 8, 180, 22);
        client.waitTicks(200); // Skins are downloaded
        client.showHud(false);
        client.picture("gallery");

        client.command("gamemode survival @a");
        for (int column : new int[]{0, 1, 3}) {
            double x = column * 3 + 0.5;
            look(x + 1, GROUND, 2.6, 155, 5);
            client.waitTicks(20);
            client.picture("rest" + column);
            look(x, GROUND, 2.3, 180, 5);
            client.waitTicks(20);
            client.holdAttack(true);
            for (int step = 1; step <= 3; step++) {
                client.waitTicks(10);
                client.picture("mining" + column + "_" + step);
            }
            client.holdAttack(false);
            client.waitTicks(30);
            client.picture("after" + column);
        }

        photographItems(false);
        photographItems(true);
        photographMenus();
        rideToTheNether();
    }

    private void photographItems(boolean hasPack) {
        String name = hasPack ? "items_pack" : "items";
        BlockPos table = new BlockPos(6, GROUND, 4);
        client.onServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, hasPack);
            player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            giveItems(player);
        });
        look(6.5, GROUND, 2.6, 0, 40);
        client.showHud(true);
        photographHand(name + "_hand", "sandstone_waystone", "mud_bricks_waystone");
        look(6.5, GROUND, 2.6, 0, 25);
        client.command("item replace entity @a weapon.mainhand with menhir:portable_waystone");
        photographHand(name + "_portable", "portable_waystone", "portable_waystone");
        client.command("item replace entity @a weapon.mainhand with menhir:waystone");
        look(6.5, GROUND, 2.6, 0, 40);
        client.waitTicks(20);
        client.showHud(false);
        photographRecipeBook(name);
        client.onServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            player.level().setBlockAndUpdate(table, Blocks.AIR.defaultBlockState());
            player.getInventory().clearContent();
        });
        client.waitTicks(10);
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
    private void photographHand(String name, String left, String right) {
        String dropped = "summon item %s %d 4.5 {PickupDelay:32767,Item:{id:\"menhir:%s\"}}";
        client.command(dropped.formatted("6.8", GROUND + 1, left));
        client.command(dropped.formatted("6.2", GROUND + 1, right));
        client.waitTicks(20);
        client.picture(name);
        client.command("kill @e[type=item]");
    }

    private void photographRecipeBook(String name) {
        client.use();
        client.waitTicks(40);
        // In the book, on the left of the table
        client.point(-111, -40);
        check(client.hasMenu(), "The table is closed");
        client.picture(name);
        client.closeMenu();
    }

    private void photographMenus() {
        client.onServer(minecraft -> {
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
        look(6.5, GROUND, 2.6, 180, 5);
        client.waitTicks(10);
        client.use();
        client.waitTicks(40);
        client.picture("menu");
        hover(6, 0, 0, "menu_waystone");
        hover(6, 2, 0, "menu_cost");
        client.swapHands();
        client.waitTicks(20);
        hover(6, 0, 0, "menu_details");
        check(!client.seesOffhandItem(), "An icon is in the hand");
        hover(6, 0, 5, "menu_sort");
        hover(6, 1, 5, "menu_filter");
        hover(6, 8, 5, "menu_settings");
        client.click();
        client.waitTicks(20);
        client.picture("settings");
        hover(3, 5, 1, "settings_access");
        hover(3, 2, 1, "settings_show_name");
        client.click();
        client.waitTicks(20);
        hover(3, 3, 1, "settings_icon");
        client.click();
        client.waitTicks(20);
        hover(5, 4, 4, "icons");
        hover(5, 6, 0, "icons_chosen");
        client.click();
        client.waitTicks(20);
        hover(3, 1, 1, "settings_name");
        client.click();
        client.waitTicks(20);
        client.picture("rename");
        rename("Port du nord");
        client.waitTicks(20);
        client.picture("renamed");
        client.onServer(minecraft -> {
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
        client.waitTicks(10);
        hover(6, 5, 5, "page_first");
        client.click();
        client.waitTicks(20);
        hover(6, 8, 8, "page_middle");
        photographSettings();
        photographSearch(false);
        photographSearch(true);
        client.onServer(minecraft -> {
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().startsWith("Zone"))
                    .toList().forEach(storage::destroyWaystone);
        });
        client.closeMenu();
        look(5, GROUND, 4.5, 200, -5);
        client.waitTicks(20);
        client.picture("name_above");
    }

    // With the pack, and every button there is: an operator in front of the waystone of someone else
    private void photographSettings() {
        WaystoneRecord other = new WaystoneRecord(Fixtures.OWNER, "Owner", "Village", new BlockPos(60, 70, 60),
                Level.OVERWORLD, new AccessSettings(), Items.BELL);
        other.getAccessSettings().setMode(AccessMode.PRIVATE);
        for (String guest : new String[]{"Alex", "Bob", "Zoe"})
            other.getAccessSettings().setInvited(new NameAndId(UUID.nameUUIDFromBytes(guest.getBytes()), guest), true);
        openAsOperator(player -> {
            WaystoneStorage.getServerState(player).addWaystone(other);
            return Menus.openSettings(player, other);
        });
        hover(3, 6, 2, "pack_settings");
        openAsOperator(player -> {
            Menus.click(Menus.openSettings(player, other), 12);
            return Menus.openGui(player);
        });
        hover(5, 3, 4, "pack_icons");
        openAsOperator(player -> {
            Menus.click(Menus.openSettings(player, other), 15);
            return Menus.openGui(player);
        });
        hover(6, 8, 5, "pack_players");
        openAsOperator(player -> {
            WaystoneStorage.getServerState(player).destroyWaystone(other);
            Menus.click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
            return Menus.openGui(player);
        });
        hover(3, 1, 1, "pack_forget");
    }

    private void openAsOperator(Function<ServerPlayer, SimpleGui> menu) {
        client.onServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, true);
            SimpleGui before = Menus.openGui(player);
            Fixtures.asOperator(player, () -> check(menu.apply(player) != before, "No menu"));
        });
        client.waitTicks(20);
    }

    private void photographSearch(boolean hasPack) {
        String name = hasPack ? "pack_" : "plain_";
        client.onServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            Fixtures.setPack(player, hasPack);
            WaystoneStorage storage = WaystoneStorage.getServerState(minecraft);
            storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().endsWith("7"))
                    .forEach(record -> WaystoneStorage.getPlayerState(player).setFavorite(record.getHash(), true));
            new JavaViewerGui(player, storage.getAccessibleWaystones(player, null).getFirst()).open();
        });
        client.waitTicks(20);
        if (hasPack) {
            hover(6, 7, 5, name + "next");
            client.click();
            client.waitTicks(20);
            hover(6, 1, 5, name + "dimensions");
        }
        hover(6, 2, 5, name + "list");
        client.click();
        client.waitTicks(20);
        client.point(0, 100);
        photographSearch(name + "search", hasPack);
        for (String text : new String[]{"zone 7", "PORT", "xyz", "zone 1"}) {
            client.write(text);
            client.waitTicks(20);
            check(client.written().equals(text), "Written: " + client.written());
            photographSearch(name + "search_" + text.replace(' ', '_'), hasPack);
            checkSearch(client.seesItem(2), "No way back");
        }
        // The first result, then the button which clears the text
        client.point(-72, 9);
        photographSearch(name + "search_result", hasPack);
        client.point(-53, -28);
        client.click();
        client.waitTicks(20);
        photographSearch(name + "search_cleared", hasPack);
        check(client.written().isEmpty(), "Text not cleared");
        // The last slot, drawn or not
        client.point(62, -28);
        client.click();
        client.waitTicks(20);
        client.withPlayer(player -> check(Menus.openGui(player) instanceof JavaViewerGui, "Back does not work"));
        client.closeMenu();
    }

    private void photographSearch(String name, boolean hasPack) {
        if (!hasPack) {
            client.picture(name);
            return;
        }
        Path picture = client.savePicture(name);
        check(!Pictures.missesTexture(picture), "Textures missing in " + picture);
        checkSearch(!Pictures.missesLetter(picture), "Letters missing in " + picture);
    }

    // A client which gets better has to be checked like the others
    private void checkSearch(boolean isRight, String fault) {
        check(isRight || !client.drawsSearchWell(), fault);
        check(!isRight || client.drawsSearchWell(), "This client now draws the search well: say it in its class");
    }

    private void hover(int rows, int column, int row, String name) {
        client.point(column * 18 - 72, row * 18 - 31 - rows * 9);
        client.picture(name);
    }

    private static WaystoneRecord add(WaystoneStorage storage, ServerPlayer owner, String name, BlockPos pos,
            ResourceKey<Level> level, Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner.getUUID(), owner.getName().getString(), name, pos, level,
                new AccessSettings(), icon);
        storage.addWaystone(record);
        return record;
    }

    private void rideToTheNether() {
        BlockPos pos = new BlockPos(20, 60, 20);
        client.onServer(minecraft -> {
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
        client.waitTicks(10);
        client.onServer(minecraft -> {
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            WaystoneStorage.getPlayerState(player).setFavorite(HashUtil.getHash(pos, Level.NETHER), true);
            new JavaViewerGui(player, null).open();
        });
        client.waitTicks(10);
        // After the other favorite
        hover(6, 1, 0, "menu_nether");
        client.click();
        client.waitTicks(20);
        client.showHud(true);
        client.waitTicks(80);
        client.picture("nether");
        client.onServer(minecraft -> {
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
    private void rename(String name) {
        client.write(name);
        client.pointAtFirstButton();
        client.picture("rename_typed");
        client.click();
    }
}
