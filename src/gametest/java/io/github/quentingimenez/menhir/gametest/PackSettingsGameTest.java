/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gametest.DrawnWindow.Piece;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Items;

/** The menus behind the list, for the players who have the resource pack. */
public class PackSettingsGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int SHOW_NAME = 11;
    private static final int ICON = 12;
    private static final int ACCESS = 14;
    private static final int PLAYERS = 15;
    private static final int SERVER = 25;

    private static WaystoneRecord addMine(GameTestHelper helper, ServerPlayer player) {
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        mine.setIcon(Items.BELL);
        return mine;
    }

    private static Map<Integer, String> models(SimpleGui gui, int firstSlot) {
        Map<Integer, String> models = new TreeMap<>();
        for (int slot = firstSlot; slot < gui.getSize(); slot++)
            if (gui.getGuiElement(slot) != null)
                models.put(slot, model(gui, slot));
        return models;
    }

    /** What is drawn when only these slots have something, below the first ones. */
    private static List<Piece> window(String title, List<Integer> rows, List<Integer> framed, List<Integer> buttons) {
        List<Piece> window = new ArrayList<>();
        rows.forEach(row -> window.add(new Piece("font/menu/controls", 7, 17 + row * 18)));
        framed.forEach(slot -> window.add(at("item/menu/favorite", slot)));
        buttons.forEach(slot -> window.add(at("font/menu/button", slot)));
        window.add(new Piece(title, 8, 6));
        return window;
    }

    private static Piece at(String picture, int slot) {
        return new Piece(picture, 7 + slot % 9 * 18, 17 + slot / 9 * 18);
    }

    private static List<Piece> window(SimpleGui gui) {
        return DrawnWindow.read(gui.getTitle(), 8);
    }

    @GameTest
    public void theSettingsHaveOurButtons(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        SimpleGui gui = openSettings(player, addMine(helper, player));
        helper.assertValueEqual(models(gui, 0),
                Map.of(10, "rename", 11, "name_hidden", 12, "minecraft:bell", 14, "discover", 18, "back"), "buttons");
        helper.assertValueEqual(window(gui),
                window("Settings: Mine", List.of(0, 1, 2), List.of(), List.of(10, 11, 12, 14, 18)), "window");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 18)), List.of("Back"), "words of the arrow");
        click(gui, 18);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "The arrow does not go back");
        helper.succeed();
    }

    @GameTest
    public void theButtonsShowWhatIsActive(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        WaystoneRecord mine = addMine(helper, player);
        SimpleGui gui = openSettings(player, mine);
        click(gui, SHOW_NAME);
        helper.assertValueEqual(model(gui, SHOW_NAME), "name_shown", "name");

        mine.getAccessSettings().setMode(PUBLIC);
        SimpleGui everyone = openSettings(player, mine);
        helper.assertValueEqual(model(everyone, ACCESS), "public", "access");
        helper.assertTrue(everyone.getGuiElement(PLAYERS) == null, "Players of a public waystone");
        click(everyone, ACCESS);
        helper.assertValueEqual(models(everyone, ACCESS), Map.of(14, "private", 15, "players", 18, "back"), "private");
        helper.assertValueEqual(window(everyone),
                window("Settings: Mine", List.of(0, 1, 2), List.of(), List.of(10, 11, 12, 14, 15, 18)), "window");
        helper.succeed();
    }

    @GameTest
    public void operatorsHaveTheirButtons(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        WaystoneRecord other = Fixtures.add(helper, Fixtures.OWNER, "Other", WAYSTONE, PUBLIC);
        Fixtures.asOperator(player, () -> {
            SimpleGui gui = openSettings(player, other);
            helper.assertValueEqual(models(gui, 18), Map.of(18, "back", 24, "take", 25, "server_off"), "buttons");
            click(gui, SERVER);
            helper.assertValueEqual(model(gui, SERVER), "server_on", "given to the server");
        });
        helper.succeed();
    }

    // The glint of the game would change the colours of the icon
    @GameTest
    public void theChosenIconHasAFrame(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        WaystoneRecord mine = addMine(helper, player);
        click(openSettings(player, mine), ICON);
        SimpleGui gui = openGui(player);
        helper.assertValueEqual(models(gui, 36), Map.of(36, "back", 40, "minecraft:bell", 44, "minecraft:player_head"),
                "buttons");
        helper.assertValueEqual(window(gui), window("Choose an icon", List.of(4), List.of(5), List.of(36, 40, 44)),
                "window");
        helper.assertFalse(stack(gui, 5).hasFoil(), "Frame and glint");

        mine.setIcon(Items.DIRT);
        click(openSettings(player, mine), ICON);
        helper.assertValueEqual(window(openGui(player)),
                window("Choose an icon", List.of(4), List.of(), List.of(36, 40, 44)), "icon from the inventory");
        helper.succeed();
    }

    @GameTest
    public void theAllowedPlayersHaveAFrame(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        WaystoneRecord mine = addMine(helper, player);
        mine.getAccessSettings().setMode(PRIVATE);
        for (int i = 10; i < 60; i++)
            mine.getAccessSettings().setInvited(new NameAndId(new UUID(7, i), "!" + i), true);
        click(openSettings(player, mine), PLAYERS);
        SimpleGui gui = openGui(player);
        helper.assertValueEqual(models(gui, 45), Map.of(45, "back", 50, "next"), "buttons");
        List<Integer> all = IntStream.range(0, 45).boxed().toList();
        helper.assertValueEqual(window(gui), window("Allowed Players", List.of(5), all, List.of(45, 50)), "window");
        helper.assertFalse(stack(gui, 0).hasFoil(), "Frame and glint");

        click(gui, 0);
        helper.assertValueEqual(window(gui), window("Allowed Players", List.of(5), all.subList(1, 45), List.of(45, 50)),
                "one removed");
        click(gui, 50);
        // The others are online: nobody allowed them
        helper.assertValueEqual(models(gui, 45), Map.of(45, "back", 48, "previous"), "buttons of the last page");
        helper.assertValueEqual(window(gui), window("Allowed Players", List.of(5), all.subList(0, 5), List.of(45, 48)),
                "last page");
        helper.succeed();
    }

    @GameTest
    public void forgettingIsNotTheCrossOfAWindow(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = playerWithPack(helper);
        Fixtures.discover(player, Fixtures.add(helper, Fixtures.OWNER, "Far", WAYSTONE, DISCOVER));
        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        SimpleGui gui = openGui(player);
        helper.assertValueEqual(models(gui, 0), Map.of(10, "forget", 16, "back"), "buttons");
        helper.assertValueEqual(window(gui),
                window("Forget Waystone? (Far)", List.of(0, 1, 2), List.of(), List.of(10, 16)), "window");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 16)), List.of("Cancel"), "words of the arrow");
        helper.succeed();
    }

    @GameTest
    public void withoutThePackNothingChanges(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.setPack(player, false);
        WaystoneRecord mine = addMine(helper, player);
        mine.getAccessSettings().setMode(PRIVATE);
        mine.getAccessSettings().setInvited(new NameAndId(new UUID(7, 1), "!"), true);
        SimpleGui settings = openSettings(player, mine);
        click(settings, ICON);
        SimpleGui icons = openGui(player);
        click(openSettings(player, mine), PLAYERS);
        SimpleGui players = openGui(player);
        for (SimpleGui gui : List.of(settings, icons, players))
            helper.assertTrue(models(gui, 0).values().stream().allMatch(model -> model.startsWith("minecraft:")),
                    "Unknown to their game: " + models(gui, 0));
        helper.assertValueEqual(List.of(window(settings), window(icons), window(players)),
                List.of(List.of(new Piece("Settings: Mine", 8, 6)), List.of(new Piece("Choose an icon", 8, 6)),
                        List.of(new Piece("Allowed Players", 8, 6))),
                "titles");
        helper.assertTrue(isDecoration(settings, 0) && isDecoration(icons, 37) && isDecoration(players, 46),
                "Empty slots");
        helper.assertTrue(stack(icons, 5).hasFoil() && stack(players, 0).hasFoil(), "The active ones do not shine");
        helper.succeed();
    }
}
