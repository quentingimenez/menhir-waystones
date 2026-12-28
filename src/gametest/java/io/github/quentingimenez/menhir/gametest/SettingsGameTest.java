/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gui.IconChoices;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.gui.RenameDialog;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** The settings of a waystone, and the menus they lead to. */
public class SettingsGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int NAME = 10;
    private static final int SHOW_NAME = 11;
    private static final int ICON = 12;
    private static final int ACCESS = 14;
    private static final int PLAYERS = 15;
    private static final int BACK = 18;
    private static final int TAKE = 24;
    private static final int SERVER = 25;
    // In the menu of the icons
    private static final int ICONS_BACK = 36;
    private static final int ICONS_OWNER = 44;
    // In the menu of the players
    private static final int PLAYERS_BACK = 45;
    private static final int PREVIOUS = 48;
    private static final int NEXT = 50;

    @GameTest
    public void accessButtonGoesThroughTheModes(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        SimpleGui gui = openSettings(player, mine);

        helper.assertTrue(isDecoration(gui, PLAYERS), "Players button outside of private mode");
        click(gui, ACCESS);
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PUBLIC, "mode");
        click(gui, ACCESS);
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PRIVATE, "mode");
        helper.assertFalse(isDecoration(gui, PLAYERS), "Players button missing in private mode");
        click(gui, ACCESS);
        helper.assertValueEqual(mine.getAccessSettings().getMode(), DISCOVER, "mode");

        JavaViewerGui theirs = new JavaViewerGui(player,
                Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE.above(), PUBLIC));
        helper.assertTrue(isDecoration(theirs, SETTINGS), "Only the owner changes the settings");
        helper.succeed();
    }

    @GameTest
    public void theAccessTellsWhoMayBreak(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        Map<AccessMode, String> breaking = Map.of(DISCOVER, "Only the owner can break it", PUBLIC,
                "Anyone can break it", PRIVATE, "You and these players can break it");
        breaking.forEach((mode, line) -> {
            mine.getAccessSettings().setMode(mode);
            List<String> lines = tooltip(helper, player, stack(openSettings(player, mine), ACCESS));
            helper.assertTrue(lines.contains(line), "Not told for " + mode + ": " + lines);
        });

        mine.getAccessSettings().setServerOwned(true);
        Fixtures.asOperator(player, () -> {
            List<String> lines = tooltip(helper, player, stack(openSettings(player, mine), ACCESS));
            helper.assertTrue(
                    lines.containsAll(List.of("Server waystone", "Open to everyone, players cannot break it")),
                    "Server waystone: " + lines);
            helper.assertTrue(lines.stream().noneMatch(breaking::containsValue), "Two answers: " + lines);
        });
        helper.succeed();
    }

    @GameTest
    public void playersMenuLetsPlayersIn(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        NameAndId guest = new NameAndId(Fixtures.OWNER, "Zoe");
        mine.getAccessSettings().setInvited(guest, true);

        click(openSettings(player, mine), PLAYERS);
        SimpleGui players = openGui(player);
        int slot = 0;
        while (!tooltip(helper, player, stack(players, slot)).getFirst().equals("Zoe"))
            slot++;
        helper.assertTrue(isDecoration(players, PREVIOUS) && isDecoration(players, NEXT),
                "Page buttons for a single page");

        click(players, slot);
        helper.assertFalse(mine.getAccessSettings().isInvited(guest.id()), "Guest not removed");
        click(players, slot);
        helper.assertTrue(mine.getAccessSettings().isInvited(guest.id()), "Guest not added back");

        click(players, PLAYERS_BACK);
        helper.assertFalse(isDecoration(openGui(player), PLAYERS), "Back goes to the settings");
        click(openGui(player), BACK);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "Back goes to the list");
        helper.succeed();
    }

    @GameTest
    public void serverWaystoneButtonIsForOperators(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        helper.assertTrue(isDecoration(openSettings(player, mine), SERVER), "Button shown to a normal player");

        Fixtures.asOperator(player, () -> {
            SimpleGui gui = openSettings(player, mine);
            click(gui, SERVER);
            helper.assertTrue(mine.getAccessSettings().isServerOwned(), "Not given to the server");
            click(gui, SERVER);
            helper.assertFalse(mine.getAccessSettings().isServerOwned(), "Not taken back");
        });
        helper.succeed();
    }

    @GameTest
    public void iconsAreChosenInOneClick(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);

        for (int slot = 0; slot < IconChoices.ALL.size(); slot++) {
            click(openSettings(player, mine), ICON);
            helper.assertValueEqual(tooltip(helper, player, stack(openGui(player), slot)).size(), 1, "icon lines");
            click(openGui(player), slot);
            helper.assertValueEqual(mine.getIcon(), IconChoices.ALL.get(slot), "icon");
            helper.assertFalse(isDecoration(openGui(player), ACCESS), "Choosing goes back to the settings");
        }

        click(openGui(player), ICON);
        helper.assertValueEqual(tooltip(helper, player, stack(openGui(player), ICONS_OWNER)).size(), 1, "head lines");
        click(openGui(player), ICONS_OWNER);
        helper.assertValueEqual(mine.getIcon(), Items.PLAYER_HEAD, "icon");
        helper.succeed();
    }

    @GameTest
    public void iconsComeFromTheInventoryToo(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        player.getInventory().setItem(0, new ItemStack(Items.STICK));
        player.getInventory().setItem(8, new ItemStack(Items.APPLE));
        player.getInventory().setItem(9, new ItemStack(Items.BOWL));
        player.getInventory().setItem(35, new ItemStack(Items.BRICK));

        // Under the 45 slots of the menu: the inventory, then the hotbar
        Map<Integer, Item> expected = Map.of(45, Items.BOWL, 71, Items.BRICK, 72, Items.STICK, 80, Items.APPLE);
        expected.forEach((slot, item) -> {
            click(openSettings(player, mine), ICON);
            openGui(player).onAnyClick(slot, ClickType.MOUSE_LEFT, ContainerInput.PICKUP);
            helper.assertValueEqual(mine.getIcon(), item, "icon of slot " + slot);
        });
        click(openSettings(player, mine), ICON);
        openGui(player).onAnyClick(50, ClickType.MOUSE_LEFT, ContainerInput.PICKUP);
        helper.assertTrue(expected.containsValue(mine.getIcon()), "An empty slot is not an icon");
        helper.succeed();
    }

    // As sent by the client, from the window or by a cheater
    static void answer(ServerPlayer player, @Nullable Tag payload) {
        player.connection.handleCustomClickAction(
                new ServerboundCustomClickActionPacket(RenameDialog.ACTION, Optional.ofNullable(payload)));
    }

    static CompoundTag answerWith(WaystoneRecord waystone, String name, boolean cancelled) {
        CompoundTag tag = new CompoundTag();
        tag.putString(RenameDialog.WAYSTONE, waystone.getHash());
        tag.putString(RenameDialog.NAME, name);
        tag.putBoolean(RenameDialog.CANCELLED, cancelled);
        return tag;
    }

    @GameTest
    public void theOwnerRenames(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);

        answer(player, answerWith(mine, "Other", true));
        helper.assertValueEqual(mine.getWaystoneName(), "Mine", "name after a cancel");
        helper.assertFalse(isDecoration(openGui(player), ACCESS), "Back to the settings");
        answer(player, answerWith(mine, " \u00a7 ", false));
        helper.assertValueEqual(mine.getWaystoneName(), "Mine", "name after an empty one");

        answer(player, answerWith(mine, " My \u00a7base ", false));
        helper.assertValueEqual(mine.getWaystoneName(), "My base", "name");
        helper.succeed();
    }

    @GameTest
    public void nobodyElseRenames(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord theirs = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE, PUBLIC);
        answer(player, answerWith(theirs, "Stolen", false));
        helper.assertValueEqual(theirs.getWaystoneName(), "Theirs", "name");
        helper.assertTrue(openGui(player) == null, "Settings of somebody else");

        CompoundTag numbers = new CompoundTag();
        numbers.putInt(RenameDialog.WAYSTONE, 3);
        for (Tag payload : new Tag[]{null, StringTag.valueOf("x"), new CompoundTag(), numbers})
            answer(player, payload);
        helper.succeed();
    }

    @GameTest
    public void theNameAboveIsAChoice(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        SimpleGui gui = openSettings(player, mine);
        helper.assertFalse(mine.isNameShown(), "Shown by default");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, SHOW_NAME)).getFirst(),
                "Name above the waystone: hidden", "button");
        click(gui, SHOW_NAME);
        helper.assertTrue(mine.isNameShown(), "Not shown");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, SHOW_NAME)).getFirst(),
                "Name above the waystone: shown", "button");

        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonObject saved = WaystoneRecord.CODEC.encodeStart(ops, mine).getOrThrow().getAsJsonObject();
        helper.assertTrue(WaystoneRecord.CODEC.parse(ops, saved).getOrThrow().isNameShown(), "Choice not saved");
        saved.remove("show_name");
        helper.assertFalse(WaystoneRecord.CODEC.parse(ops, saved).getOrThrow().isNameShown(),
                "Shown on the waystones placed before");

        click(gui, SHOW_NAME);
        helper.assertFalse(mine.isNameShown(), "Not hidden again");
        helper.succeed();
    }

    @GameTest
    public void operatorsTakeOwnership(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord theirs = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE, DISCOVER);
        Fixtures.asOperator(player, () -> {
            SimpleGui gui = openSettings(player, theirs);
            helper.assertValueEqual(tooltip(helper, player, stack(gui, TAKE)),
                    List.of("Take Ownership", "The current owner stays invited"), "tooltip");
            click(gui, TAKE);
            helper.assertValueEqual(theirs.getOwnerUUID(), player.getUUID(), "owner");
            helper.assertValueEqual(theirs.getOwnerName(), player.getGameProfile().name(), "name of the owner");
            helper.assertTrue(isDecoration(gui, TAKE), "Nothing left to take");
        });
        helper.assertTrue(isDecoration(openSettings(player, theirs), TAKE), "Button shown to a normal player");
        helper.succeed();
    }

    @GameTest
    public void goingBackLeavesTheIconAlone(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER, Items.APPLE);
        click(openSettings(player, mine), ICON);
        click(openGui(player), ICONS_BACK);
        helper.assertValueEqual(mine.getIcon(), Items.APPLE, "icon");
        helper.assertFalse(isDecoration(openGui(player), ACCESS), "Back goes to the settings");
        helper.succeed();
    }

    @GameTest
    public void manyPlayersTakeSeveralPages(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        for (int i = 10; i < 56; i++)
            mine.getAccessSettings().setInvited(new NameAndId(new UUID(0, i), "Guest" + i), true);

        click(openSettings(player, mine), PLAYERS);
        SimpleGui gui = openGui(player);
        helper.assertValueEqual(names(helper, player, gui).size(), 45, "players on the first page");
        click(gui, NEXT);
        helper.assertValueEqual(names(helper, player, gui).getFirst(), "Guest55", "player on the last page");
        click(gui, 0);
        helper.assertValueEqual(mine.getAccessSettings().getInvited().size(), 45, "guests");
        helper.assertValueEqual(names(helper, player, gui).getFirst(), "Guest55", "same page after a click");
        click(gui, PREVIOUS);
        helper.assertValueEqual(names(helper, player, gui).getFirst(), "Guest10", "first player");
        helper.succeed();
    }

    // Unlike the back buttons, which close a menu to open another one
    @GameTest
    public void escapeLeavesTheMenus(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        for (int button : new int[]{ICON, PLAYERS}) {
            click(openSettings(player, mine), button);
            helper.assertTrue(openGui(player) != null, "The test needs an open menu");
            escape(player);
            helper.assertTrue(openGui(player) == null, "Still in a menu");
        }
        helper.succeed();
    }

    @GameTest
    public void theNameButtonLeavesTheMenu(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        click(openSettings(player, mine), NAME);
        helper.assertTrue(openGui(player) == null, "The menu hides the window of the name");
        helper.succeed();
    }
}
