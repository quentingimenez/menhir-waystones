/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.gui.SearchGui;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.List;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class SearchGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int TEXT = 0;
    private static final int MIDDLE = 1;
    private static final int BACK = 2;
    private static final int FIRST_RESULT = 3;
    private static final int LAST_RESULT = 38;
    private static final int RIGHT_BUTTON = 1;

    private static void write(ServerPlayer player, String text) {
        player.connection.handleRenameItem(new ServerboundRenameItemPacket(text));
    }

    private static List<String> results(GameTestHelper helper, ServerPlayer player, SimpleGui gui) {
        return IntStream.rangeClosed(FIRST_RESULT, LAST_RESULT).filter(slot -> gui.getGuiElement(slot) != null)
                .mapToObj(slot -> tooltip(helper, player, stack(gui, slot)).getFirst()).toList();
    }

    private static SearchGui openSearch(ServerPlayer player) {
        SearchGui gui = new SearchGui(player, null);
        gui.open();
        return gui;
    }

    @GameTest
    public void theListLeadsToTheSearchAndBack(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        Fixtures.add(helper, Fixtures.OWNER, "Other", WAYSTONE.above(), PUBLIC);
        helper.assertTrue(isDecoration(new JavaViewerGui(player, mine), SEARCH), "Nothing to choose from");

        Fixtures.add(helper, Fixtures.OWNER, "Third", WAYSTONE.above(2), PUBLIC);
        JavaViewerGui list = new JavaViewerGui(player, mine);
        helper.assertValueEqual(tooltip(helper, player, stack(list, SEARCH)),
                List.of("Search for a waystone", "Type part of its name"), "button");
        click(list, SEARCH);
        SimpleGui search = openGui(player);
        helper.assertTrue(search instanceof SearchGui, "No search");
        helper.assertValueEqual(search.getTitle().getString(), "Search", "title");
        helper.assertValueEqual(tooltip(helper, player, stack(search, BACK)), List.of("Back", "Back to the whole list"),
                "back button");

        click(search, BACK);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "No way back");
        helper.assertValueEqual(openGui(player).getTitle().getString(), "Mine", "title of the list");
        helper.assertFalse(isDecoration(openGui(player), SETTINGS), "The waystone in front was forgotten");
        helper.succeed();
    }

    @GameTest
    public void theResultsFollowTheText(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String name : List.of("Aéroport", "Mine", "Port du nord"))
            Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.length()), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Secret port", WAYSTONE, PRIVATE);

        SearchGui gui = openSearch(player);
        helper.assertValueEqual(results(helper, player, gui), List.of("Aéroport", "Mine", "Port du nord"), "at first");
        write(player, "PORT");
        helper.assertValueEqual(results(helper, player, gui), List.of("Aéroport", "Port du nord"), "port");
        write(player, "aero");
        helper.assertValueEqual(results(helper, player, gui), List.of("Aéroport"), "without the accent");
        write(player, "aerodrome");
        helper.assertValueEqual(results(helper, player, gui), List.of(), "unknown name");
        write(player, "a".repeat(30_000));
        helper.assertValueEqual(results(helper, player, gui), List.of(), "huge text");
        write(player, "port");
        List.copyOf(storage.getWaystones().values()).stream()
                .filter(waystone -> waystone.getWaystoneName().equals("Port du nord"))
                .forEach(storage::destroyWaystone);
        write(player, "por");
        helper.assertValueEqual(results(helper, player, gui), List.of("Aéroport"), "after a destruction");
        helper.succeed();
    }

    // Only the names tell which one is meant: no key works while a player writes
    @GameTest
    public void theResultsAreButtons(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE, PUBLIC);
        WaystoneRecord last = Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE.above(), PUBLIC);
        helper.setBlock(WAYSTONE.above(), Fixtures.WAYSTONE_BLOCK);

        SearchGui gui = openSearch(player);
        List<String> lines = tooltip(helper, player, stack(gui, FIRST_RESULT));
        helper.assertValueEqual(lines.subList(lines.indexOf(""), lines.size()),
                List.of("", "Click: teleport", "Right click: add to favorites"), "actions");
        storage.setDirty(false);
        press(player, FIRST_RESULT + 1, RIGHT_BUTTON);
        helper.assertValueEqual(results(helper, player, gui), List.of("★ B", "A"), "list");
        helper.assertTrue(storage.isDirty() && storage.getPlayers().get(player.getUUID()).isFavorite(last.getHash()),
                "Not saved");
        helper.assertTrue(openGui(player) == gui, "Closed");

        click(gui, FIRST_RESULT);
        helper.assertTrue(player.position().closerThan(Vec3.atCenterOf(helper.absolutePos(WAYSTONE.above())), 3),
                "Stayed");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "Still open");
        helper.succeed();
    }

    @GameTest
    public void aResultWhichIsGoneDisappears(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE, PUBLIC);
        WaystoneRecord gone = Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE.above(), PUBLIC);
        SearchGui gui = openSearch(player);
        storage.destroyWaystone(gone);
        click(gui, FIRST_RESULT + 1, ClickType.MOUSE_RIGHT);
        helper.assertValueEqual(results(helper, player, gui), List.of("A"), "list");
        helper.assertFalse(WaystoneStorage.getPlayerState(player).isFavorite(gone.getHash()), "Favorite of nothing");
        helper.succeed();
    }

    // The inventory has no room for more
    @GameTest
    public void theFirstResultsAreShown(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int i = 10; i < 50; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);
        List<String> shown = results(helper, player, openSearch(player));
        helper.assertValueEqual(shown, IntStream.range(10, 46).mapToObj(i -> "W" + i).toList(), "list");
        helper.succeed();
    }

    @GameTest
    public void clearingStartsAgain(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String name : List.of("A", "B"))
            Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.charAt(0)), PUBLIC);
        SearchGui gui = openSearch(player);
        helper.assertTrue(gui.getGuiElement(MIDDLE) == null, "Nothing to clear");
        for (int slot : new int[]{TEXT, MIDDLE}) {
            write(player, "b");
            helper.assertValueEqual(tooltip(helper, player, stack(gui, MIDDLE)), List.of("Clear"), "button");
            // The field takes the name of the first item, but only when the window opens
            List<Packet<?>> packets = Fixtures.sent(player, () -> press(player, slot, 0));
            helper.assertTrue(packets.stream().anyMatch(ClientboundOpenScreenPacket.class::isInstance),
                    "The text stays, slot " + slot);
            helper.assertValueEqual(stack(gui, TEXT).getHoverName().getString(), "", "text");
            helper.assertValueEqual(gui.getInput(), "", "text on our side");
            helper.assertValueEqual(results(helper, player, gui), List.of("A", "B"), "list");
            helper.assertTrue(gui.getGuiElement(MIDDLE) == null && openGui(player) == gui, "Not as at first");
        }
        helper.succeed();
    }

    // It has the name of the text, which may be empty
    @GameTest
    public void theItemOfTheTextTellsNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (boolean hasPack : new boolean[]{false, true}) {
            Fixtures.setPack(player, hasPack);
            var text = stack(openSearch(player), TEXT);
            helper.assertTrue(text.get(DataComponents.TOOLTIP_DISPLAY).hideTooltip(), "Empty box is shown");
            helper.assertFalse(text.has(DataComponents.ENCHANTMENTS), "The game would ask levels to rename it");
            helper.assertTrue(text.is(hasPack ? Items.PAPER : Items.SPYGLASS), "Look: " + text);
        }
        helper.succeed();
    }

    // Their game empties the last slot of an anvil as soon as another one changes
    @GameTest
    public void theBackButtonIsSentLast(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String name : List.of("A", "B"))
            Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.charAt(0)), PUBLIC);
        for (boolean hasPack : new boolean[]{false, true}) {
            Fixtures.setPack(player, hasPack);
            openSearch(player);
            for (Runnable change : List.<Runnable>of(() -> write(player, "b"),
                    () -> press(player, FIRST_RESULT, RIGHT_BUTTON))) {
                List<Packet<?>> packets = Fixtures.sent(player, () -> {
                    change.run();
                    player.containerMenu.broadcastChanges();
                });
                int middle = lastSent(packets, MIDDLE);
                helper.assertTrue(middle >= 0 && lastSent(packets, BACK) >= middle, "Button lost, pack " + hasPack);
            }
        }
        helper.succeed();
    }

    private static int lastSent(List<Packet<?>> packets, int slot) {
        return IntStream.range(0, packets.size()).filter(i -> switch (packets.get(i)) {
            case ClientboundContainerSetSlotPacket packet -> packet.getSlot() == slot;
            case ClientboundContainerSetContentPacket packet -> true;
            default -> false;
        }).max().orElse(-1);
    }
}
