/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gametest.DrawnWindow.Piece;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.gui.SearchGui;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

/** The menus of the players who have the resource pack: the windows of the game with our buttons. */
public class PackMenuGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int LIST_TITLE = 8;
    private static final int SEARCH_TITLE = 60;

    private static ServerPlayer playerWithPack(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.setPack(player, true);
        return player;
    }

    private static List<String> controls(SimpleGui gui) {
        return IntStream.range(45, 54).mapToObj(slot -> gui.getGuiElement(slot) == null ? "" : model(gui, slot))
                .toList();
    }

    private static String model(SimpleGui gui, int slot) {
        return Objects.requireNonNull(stack(gui, slot).get(DataComponents.ITEM_MODEL)).toString()
                .replace("menhir:menu/", "");
    }

    private static CustomModelData overlay(SimpleGui gui) {
        return stack(gui, 1).get(DataComponents.CUSTOM_MODEL_DATA);
    }

    @GameTest
    public void theListIsTheWindowOfTheGameWithOurButtons(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        JavaViewerGui alone = new JavaViewerGui(player, mine);
        helper.assertValueEqual(controls(alone), List.of("", "", "", "", "", "", "", "", "settings"), "one button");
        helper.assertValueEqual(DrawnWindow.read(alone.getTitle(), LIST_TITLE),
                List.of(new Piece("font/menu/controls", 7, 107), new Piece("font/menu/button", 151, 107),
                        new Piece("Mine", 8, 6)),
                "window with one button");

        Fixtures.add(helper, Fixtures.OWNER, "Other", WAYSTONE.above(), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        helper.assertValueEqual(controls(gui), List.of("sort", "", "find", "nothing", "nothing", "nothing", "", "", ""),
                "buttons");
        helper.assertValueEqual(DrawnWindow.read(gui.getTitle(), LIST_TITLE),
                List.of(new Piece("font/menu/controls", 7, 107), new Piece("font/menu/button", 7, 107),
                        new Piece("font/menu/search_bar", 43, 107), new Piece("Search", 61, 112),
                        new Piece("Waystones", 8, 6)),
                "window");
        Fixtures.speak(player, "fr_fr");
        helper.assertTrue(DrawnWindow.read(new JavaViewerGui(player, null).getTitle(), LIST_TITLE)
                .contains(new Piece("Chercher", 61, 112)), "Not in French");
        helper.succeed();
    }

    @GameTest
    public void theWholeBarOpensTheSearch(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        for (String name : List.of("A", "B"))
            Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.charAt(0)), PUBLIC);
        for (int slot = 47; slot <= 50; slot++) {
            JavaViewerGui gui = new JavaViewerGui(player, null);
            helper.assertValueEqual(tooltip(helper, player, stack(gui, slot)),
                    List.of("Search for a waystone", "Type part of its name"), "slot " + slot);
            click(gui, slot);
            helper.assertTrue(openGui(player) instanceof SearchGui, "No search from slot " + slot);
        }
        helper.succeed();
    }

    @GameTest
    public void favoritesHaveAFrame(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        List<WaystoneRecord> waystones = IntStream.range(10, 60)
                .mapToObj(i -> Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC)).toList();
        waystones.subList(0, 47)
                .forEach(waystone -> WaystoneStorage.getPlayerState(player).setFavorite(waystone.getHash(), true));
        JavaViewerGui gui = new JavaViewerGui(player, null);
        List<Piece> all = IntStream.range(0, 45)
                .mapToObj(slot -> new Piece("item/menu/favorite", 7 + slot % 9 * 18, 17 + slot / 9 * 18)).toList();
        helper.assertValueEqual(frames(gui), all, "first page");
        click(gui, 52);
        helper.assertValueEqual(frames(gui), all.subList(0, 2), "second page");
        helper.succeed();
    }

    private static List<Piece> frames(SimpleGui gui) {
        return DrawnWindow.read(gui.getTitle(), LIST_TITLE).stream()
                .filter(piece -> piece.content().equals("item/menu/favorite")).toList();
    }

    @GameTest
    public void theArrowsAreBesideTheSearchBar(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        for (int i = 0; i < 100; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        helper.assertValueEqual(controls(gui).subList(6, 8), List.of("", "next"), "arrows of the first page");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 52)), List.of("Next Page (2/3)"), "next");
        click(gui, 52);
        helper.assertValueEqual(controls(gui).subList(6, 8), List.of("previous", "next"), "arrows of the second page");
        helper.assertValueEqual(DrawnWindow.read(gui.getTitle(), LIST_TITLE).getLast(),
                new Piece("Waystones (2/3)", 8, 6), "title");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 51)), List.of("Previous Page (1/3)"), "previous");
        click(gui, 52);
        helper.assertValueEqual(controls(gui).subList(6, 8), List.of("previous", ""), "arrows of the last page");
        helper.succeed();
    }

    @GameTest
    public void theDimensionShowsItsBlock(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        for (var dimension : List.of(Level.OVERWORLD, Level.NETHER))
            Fixtures.add(helper.getLevel().getServer(), Fixtures.OWNER, "W", WAYSTONE, dimension, PUBLIC,
                    Items.PLAYER_HEAD);
        JavaViewerGui gui = new JavaViewerGui(player, null);
        List<String> seen = Stream.generate(() -> {
            String now = model(gui, 46);
            click(gui, 46);
            return now;
        }).limit(4).toList();
        helper.assertValueEqual(seen, List.of("worlds", "minecraft:grass_block", "minecraft:netherrack", "worlds"),
                "icons");
        helper.succeed();
    }

    @GameTest
    public void theSearchIsDrawnInTheAnvil(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        SearchGui english = new SearchGui(player, null);
        helper.assertValueEqual(DrawnWindow.read(english.getTitle(), SEARCH_TITLE), window("Clear", "Search"),
                "window");
        helper.assertValueEqual(List.of(model(english, 0), model(english, 1), model(english, 2)),
                List.of("clear", "results", "back"), "buttons");
        helper.assertTrue(stack(english, 1).get(DataComponents.TOOLTIP_DISPLAY).hideTooltip(), "Empty box is shown");
        Fixtures.speak(player, "fr_fr");
        helper.assertValueEqual(DrawnWindow.read(new SearchGui(player, null).getTitle(), SEARCH_TITLE),
                window("Effacer", "Chercher"), "window in French");
        helper.succeed();
    }

    private static List<Piece> window(String clear, String title) {
        return List.of(new Piece("font/menu/search_window", 7, 7), new Piece("font/menu/button", 26, 46),
                new Piece("font/menu/button", 133, 46), new Piece("font/menu/magnifier", 38, 20),
                new Piece("item/menu/back", 134, 47), new Piece(clear, 47, 51), new Piece(title, 8, 6));
    }

    @GameTest
    public void theSearchCountsItsResults(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        helper.assertValueEqual(overlay(new SearchGui(player, null)).strings(), List.of("Back", "None"), "nothing");
        WaystoneRecord first = Fixtures.add(helper, Fixtures.OWNER, "W10", WAYSTONE, PUBLIC);
        helper.assertValueEqual(overlay(new SearchGui(player, null)).strings(), List.of("Back", "found", "1"), "one");
        for (int i = 11; i < 130; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);
        WaystoneStorage.getPlayerState(player).setFavorite(first.getHash(), true);
        CustomModelData many = overlay(new SearchGui(player, null));
        helper.assertValueEqual(many.strings(), List.of("Back", "found", "0", "2", "1"), "from the last digit");
        helper.assertValueEqual(many.flags(), IntStream.range(0, 36).mapToObj(i -> i == 0).toList(), "frames");
        for (int i = 0; i < 1000; i++)
            Fixtures.add(helper, Fixtures.OWNER, "X", WAYSTONE.east(i + 1), PUBLIC);

        Fixtures.speak(player, "fr_fr");
        SearchGui french = new SearchGui(player, null);
        helper.assertValueEqual(overlay(french).strings(), List.of("Retour", "trouvées", "9", "9", "9"),
                "more than the room");
        french.receiveInput("W10");
        // W10, and W100 to W109
        helper.assertValueEqual(overlay(french).strings(), List.of("Retour", "trouvées", "1", "1"), "eleven");
        french.receiveInput("W12");
        french.receiveInput("w129");
        helper.assertValueEqual(overlay(french).strings(), List.of("Retour", "trouvée", "1"), "one in French");
        french.receiveInput("nothing");
        helper.assertValueEqual(overlay(french).strings(), List.of("Retour", "Aucune"), "none in French");
        helper.assertTrue(overlay(french).flags().isEmpty(), "Frames around nothing");
        helper.succeed();
    }

    // Geyser may accept the pack for a game which cannot read it: see ItemLookGameTest
    @GameTest
    public void theLookFollowsThePack(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        Fixtures.setPack(player, false);
        for (String name : List.of("A", "B"))
            Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.charAt(0)), PUBLIC);
        JavaViewerGui list = new JavaViewerGui(player, null);
        SearchGui search = new SearchGui(player, null);
        for (SimpleGui gui : List.of(list, search)) {
            List<Identifier> models = IntStream.range(0, gui.getSize()).filter(slot -> gui.getGuiElement(slot) != null)
                    .mapToObj(slot -> stack(gui, slot).get(DataComponents.ITEM_MODEL)).toList();
            helper.assertTrue(models.stream().allMatch(id -> id.getNamespace().equals("minecraft")),
                    "Unknown to their game: " + models);
        }
        helper.assertValueEqual(list.getTitle().getString(), "Waystones", "title of the list");
        helper.assertValueEqual(search.getTitle().getString(), "Search", "title of the search");
        helper.succeed();
    }
}
