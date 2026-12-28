/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class MenuGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int SORT = 45;
    private static final int FILTER = 46;
    private static final int PREVIOUS = 48;
    private static final int NEXT = 50;

    @GameTest
    public void iconsAndDecorationShowNoItemDetails(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER,
                Items.NETHERITE_PICKAXE);
        Fixtures.add(helper, Fixtures.OWNER, "Other", WAYSTONE.above(), PUBLIC, Items.DIAMOND_SWORD);
        JavaViewerGui gui = new JavaViewerGui(player, mine);

        helper.assertTrue(tooltip(helper, player, Items.DIAMOND_SWORD.getDefaultInstance()).size() > 2,
                "The test needs an item with details");
        List<String> listed = tooltip(helper, player, stack(gui, 0));
        helper.assertValueEqual(listed.subList(0, 2), List.of("Other", "Overworld"), "listed waystone");
        helper.assertTrue(listed.stream().noneMatch(line -> line.contains("Damage")), "Item details: " + listed);
        helper.assertValueEqual(tooltip(helper, player, stack(openSettings(player, mine), 12)).size(), 1,
                "icon button lines");

        mine.setIcon(Items.PLAYER_HEAD);
        helper.assertValueEqual(tooltip(helper, player, stack(openSettings(player, mine), 12)).size(), 1,
                "head button lines");

        helper.assertTrue(isDecoration(gui, 49), "Slot 49 is decoration");
        helper.assertTrue(stack(gui, 49).get(DataComponents.TOOLTIP_DISPLAY).hideTooltip(), "Empty box is shown");
        helper.succeed();
    }

    @GameTest
    public void pageButtonsNeedSeveralPages(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int i = 0; i < 45; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);

        JavaViewerGui one = new JavaViewerGui(player, null);
        helper.assertTrue(isDecoration(one, PREVIOUS) && isDecoration(one, NEXT),
                "Page buttons shown for a single page");
        helper.assertValueEqual(one.getTitle().getString(), "Waystones", "title");

        Fixtures.add(helper, Fixtures.OWNER, "Last", WAYSTONE.above(45), PUBLIC);
        JavaViewerGui two = new JavaViewerGui(player, null);
        helper.assertTrue(isDecoration(two, PREVIOUS), "Nothing comes before the first page");
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (1/2)", "title");
        helper.assertValueEqual(tooltip(helper, player, stack(two, NEXT)), List.of("Next Page (2/2)"), "next");
        click(two, NEXT);
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (2/2)", "title");
        helper.assertTrue(two.getGuiElement(0) != null && two.getGuiElement(1) == null,
                "Second page holds one waystone");
        helper.assertTrue(isDecoration(two, NEXT), "Nothing comes after the last page");
        helper.assertValueEqual(tooltip(helper, player, stack(two, PREVIOUS)), List.of("Previous Page (1/2)"),
                "previous");
        click(two, PREVIOUS);
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (1/2)", "title");
        helper.succeed();
    }

    @GameTest
    public void favoritesAreOneClickAway(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 start = player.position();
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE, PUBLIC);
        WaystoneRecord last = Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE.above(), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        helper.assertValueEqual(names(helper, player, gui), List.of("A", "B"), "list");

        click(gui, 1, ClickType.MOUSE_RIGHT);
        helper.assertValueEqual(names(helper, player, gui), List.of("★ B", "A"), "list");
        helper.assertTrue(storage.getPlayers().get(player.getUUID()).isFavorite(last.getHash()), "Not saved");
        helper.assertTrue(tooltip(helper, player, stack(gui, 0)).contains("Right click: remove from favorites"),
                "Not told how to undo it");
        click(gui, 0, ClickType.MOUSE_RIGHT);
        helper.assertValueEqual(names(helper, player, gui), List.of("A", "B"), "list");
        helper.assertTrue(player.position().equals(start), "A right click must not travel");
        helper.succeed();
    }

    @GameTest
    public void forgettingAsksFirst(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord found = Fixtures.add(helper, Fixtures.OWNER, "Found", WAYSTONE, DISCOVER);
        Fixtures.discover(player, found);

        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        helper.assertFalse(storage.getAccessibleWaystones(player, null).isEmpty(), "Forgotten without asking");
        click(openGui(player), 10);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Not forgotten");
        helper.succeed();
    }

    @GameTest
    public void whatStaysInTheListIsNotForgotten(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "Public", WAYSTONE, PUBLIC);
        SimpleGui gui = new JavaViewerGui(player, null);
        gui.open();
        click(gui, 0, ClickType.MOUSE_RIGHT_SHIFT);
        helper.assertTrue(openGui(player) == gui, "Asks to forget it");
        helper.succeed();
    }

    @GameTest
    public void ownersAreToldHowToForget(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        WaystoneStorage.getPlayerState(player).setDetailed(true);
        String line = "Shift + right click: forget";
        helper.assertFalse(tooltip(helper, player, stack(new JavaViewerGui(player, null), 0)).contains(line),
                "Nobody else would have it");
        mine.getAccessSettings().setMode(PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        helper.assertTrue(tooltip(helper, player, stack(gui, 0)).contains(line), "Not told");
        WaystoneStorage.getPlayerState(player).setDetailed(false);
        click(gui, 0, ClickType.MOUSE_RIGHT_SHIFT);
        helper.assertValueEqual(tooltip(helper, player, stack(openGui(player), 10)),
                List.of("Forget", "Touch it again to get it back"), "button");
        click(openGui(player), 10);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Not forgotten");
        helper.succeed();
    }

    @GameTest
    public void controlsHideWhenUseless(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        JavaViewerGui empty = new JavaViewerGui(player, null);
        helper.assertValueEqual(names(helper, player, empty).size(), 1, "message in an empty list");

        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE, PUBLIC);
        JavaViewerGui one = new JavaViewerGui(player, null);
        helper.assertTrue(isDecoration(one, SORT) && isDecoration(one, FILTER), "Controls for one waystone");
        helper.assertTrue(isDecoration(one, SETTINGS), "Settings without a waystone");

        Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE.above(), PUBLIC);
        JavaViewerGui two = new JavaViewerGui(player, null);
        helper.assertFalse(isDecoration(two, SORT), "No sort button");
        helper.assertTrue(isDecoration(two, FILTER), "Filter for a single dimension");
        helper.succeed();
    }

    @GameTest
    public void filterGoesThroughTheDimensions(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (var dimension : List.of(Level.END, Level.NETHER, Level.OVERWORLD)) {
            Fixtures.add(helper.getLevel().getServer(), Fixtures.OWNER, dimension.identifier().getPath(), WAYSTONE,
                    dimension, PUBLIC, Items.PLAYER_HEAD);
        }
        JavaViewerGui gui = new JavaViewerGui(player, null);
        List<List<String>> seen = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            seen.add(names(helper, player, gui));
            click(gui, FILTER);
        }
        List<String> all = List.of("overworld", "the_end", "the_nether");
        helper.assertValueEqual(seen,
                List.of(all, List.of("overworld"), List.of("the_nether"), List.of("the_end"), all), "pages");
        helper.succeed();
    }

    @GameTest
    public void sortingIsRemembered(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 here = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE));
        player.teleportTo(here.x, here.y, here.z);
        Fixtures.add(helper, Fixtures.OWNER, "Far", WAYSTONE.above(30), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Near", WAYSTONE.above(12), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        helper.assertValueEqual(names(helper, player, gui), List.of("Far", "Near"), "by name");
        click(gui, SORT);
        helper.assertValueEqual(names(helper, player, gui), List.of("Near", "Far"), "by distance");
        helper.assertValueEqual(names(helper, player, new JavaViewerGui(player, null)), List.of("Near", "Far"),
                "opened again");
        helper.assertTrue(tooltip(helper, player, stack(gui, 0)).stream().anyMatch(line -> line.contains("12")),
                "No distance");
        helper.succeed();
    }

    @GameTest
    public void theListTellsWhichWayToGo(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 here = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE));
        player.teleportTo(here.x, here.y, here.z);
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE.north(20), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE.south(30).east(30), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "C", WAYSTONE.west(12).north(2), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "D", WAYSTONE.above(15), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        List<List<String>> places = IntStream.range(0, 4)
                .mapToObj(slot -> tooltip(helper, player, stack(gui, slot)).subList(1, 3)).toList();
        helper.assertValueEqual(places,
                List.of(List.of("Overworld", "20 blocks north"), List.of("Overworld", "42 blocks south-east"),
                        List.of("Overworld", "12 blocks west"), List.of("Overworld", "15 blocks away")),
                "places");
        helper.succeed();
    }

    @GameTest
    public void aKeyShowsTheDetails(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos pos = new BlockPos(840, 12, -30);
        Fixtures.discover(player, Fixtures.add(helper.getLevel().getServer(), Fixtures.OWNER, "A", pos, Level.END,
                DISCOVER, Items.PLAYER_HEAD));
        Fixtures.addInLostDimension(helper, pos).getAccessSettings().setServerOwned(true);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        gui.open();
        String key = Component.keybind("key.swapOffhand").getString();
        List<String> before = tooltip(helper, player, stack(gui, 1));
        helper.assertValueEqual(before,
                List.of("A", "The End", "", "Click: teleport", "Right click: add to favorites", key + ": more info"),
                "at first");

        swapHands(player, 1);
        List<String> after = tooltip(helper, player, stack(gui, 1));
        helper.assertValueEqual(after,
                List.of("A", "The End", "X 840, Y 12, Z -30", "Biome: The End", "Owner: Owner", "", "Click: teleport",
                        "Right click: add to favorites", "Shift + right click: forget", key + ": less info"),
                "details");
        List<String> lost = tooltip(helper, player, stack(gui, 0));
        helper.assertValueEqual(lost.subList(1, 5), List.of("world", "X 840, Y 12, Z -30", "Server waystone", ""),
                "unknown biome");
        helper.assertValueEqual(tooltip(helper, player, stack(new JavaViewerGui(player, null), 1)), after,
                "opened again");

        swapHands(player, 30);
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 1)), before, "after the key on an empty slot");
        helper.succeed();
    }

    @GameTest
    public void theCostIsToldBefore(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        Vec3 here = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE));
        player.teleportTo(here.x, here.y, here.z);
        Fixtures.add(helper, Fixtures.OWNER, "Here", WAYSTONE.north(20), PUBLIC);
        Fixtures.add(helper.getLevel().getServer(), Fixtures.OWNER, "There", WAYSTONE, Level.NETHER, PUBLIC,
                Items.PLAYER_HEAD);
        Fixtures.configured(config -> {
            config.xpCost = 0;
            config.crossDimensionXpCost = 1;
        }, () -> helper.assertValueEqual(costs(helper, player),
                List.of(List.of("Overworld", "20 blocks north"), List.of("Nether", "Costs 1 experience level")),
                "one level to change dimension"));
        Fixtures.configured(config -> {
            config.xpCost = 2;
            config.crossDimensionXpCost = 0;
        }, () -> {
            helper.assertValueEqual(costs(helper, player),
                    List.of(List.of("Overworld", "20 blocks north", "Costs 2 experience levels"), List.of("Nether")),
                    "two levels in the same one");
            player.setGameMode(GameType.CREATIVE);
            helper.assertValueEqual(costs(helper, player),
                    List.of(List.of("Overworld", "20 blocks north"), List.of("Nether")), "in creative mode");
        });
        helper.succeed();
    }

    // What comes between the name and the empty line
    private static List<List<String>> costs(GameTestHelper helper, ServerPlayer player) {
        JavaViewerGui gui = new JavaViewerGui(player, null);
        return IntStream.range(0, 2).mapToObj(slot -> tooltip(helper, player, stack(gui, slot)))
                .map(lines -> lines.subList(1, lines.indexOf(""))).toList();
    }

    // The game of the player does not wait for the answer to swap the icon with what they hold
    @GameTest
    public void theKeyOnlyShowsThePlaces(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "Far", WAYSTONE.above(30), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Near", WAYSTONE.above(12), PUBLIC);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        Vec3 start = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE));
        player.teleportTo(start.x, start.y, start.z);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        gui.open();
        List<String> names = names(helper, player, gui);
        for (int slot : List.of(0, SORT)) {
            boolean handSent = Fixtures.sent(player, () -> swapHands(player, slot)).stream()
                    .anyMatch(packet -> packet instanceof ClientboundSetPlayerInventoryPacket update
                            && update.slot() == Inventory.SLOT_OFFHAND && update.contents().is(Items.SHIELD));
            helper.assertTrue(handSent, "An icon stays in the hand");
        }
        helper.assertValueEqual(names(helper, player, gui), names, "list");
        helper.assertTrue(player.getOffhandItem().is(Items.SHIELD), "Hand changed");
        helper.assertTrue(player.position().equals(start), "Left");
        helper.assertTrue(openGui(player) == gui, "Closed");
        helper.succeed();
    }

    @GameTest
    public void leftClickLeaves(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE, PUBLIC);
        click(new JavaViewerGui(player, null), 0);
        helper.assertTrue(player.position().closerThan(Vec3.atCenterOf(helper.absolutePos(WAYSTONE)), 3), "Stayed");
        helper.succeed();
    }

    @GameTest
    public void theTitleIsTheName(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        helper.assertValueEqual(new JavaViewerGui(player, mine).getTitle().getString(), "Mine", "title");
        helper.succeed();
    }

    // On an open menu, a new title sends the whole window: buttons added later would blink
    @GameTest
    public void theButtonsAreThereWhenTheWindowIsSent(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        Fixtures.add(helper, Fixtures.OWNER, "Other", WAYSTONE.above(), PUBLIC);
        List<Boolean> sent = new ArrayList<>();
        JavaViewerGui gui = new JavaViewerGui(player, mine) {
            @Override
            public void setTitle(Component title) {
                super.setTitle(title);
                sent.add(!isDecoration(this, SETTINGS));
            }
        };
        click(gui, 0, ClickType.MOUSE_RIGHT);
        helper.assertValueEqual(sent, List.of(true, true), "settings button");
        helper.succeed();
    }

    @GameTest
    public void sortingGoesBackToTheFirstPage(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int i = 0; i < 46; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        click(gui, NEXT);
        click(gui, SORT);
        helper.assertValueEqual(gui.getTitle().getString(), "Waystones (1/2)", "title");
        helper.succeed();
    }

    @GameTest
    public void aShorterListKeepsNothingBehind(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int i = 0; i < 46; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        click(gui, NEXT);
        List.copyOf(storage.getWaystones().values()).forEach(storage::destroyWaystone);
        gui.updateMenu();
        helper.assertValueEqual(gui.getTitle().getString(), "Waystones", "title");
        helper.assertValueEqual(names(helper, player, gui).size(), 1, "message in an empty list");
        helper.assertTrue(isDecoration(gui, PREVIOUS) && isDecoration(gui, SORT), "Controls of the longer list");
        helper.succeed();
    }

    @GameTest
    public void cancellingForgetsNothing(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.discover(player, Fixtures.add(helper, Fixtures.OWNER, "Found", WAYSTONE, DISCOVER));

        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        helper.assertValueEqual(openGui(player).getTitle().getString(), "Forget Waystone? (Found)", "title");
        click(openGui(player), 16);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "Cancelling goes back to the list");
        helper.assertValueEqual(storage.getAccessibleWaystones(player, null).size(), 1, "waystones");
        helper.succeed();
    }

    @GameTest
    public void thePortableWaystoneOpensTheList(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ModItems.PORTABLE_WAYSTONE.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "No list");
        helper.assertValueEqual(openGui(player).getTitle().getString(), "Waystones", "title");
        helper.succeed();
    }
}
