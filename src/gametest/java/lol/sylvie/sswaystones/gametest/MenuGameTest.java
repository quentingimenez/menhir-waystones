/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.gui.IconChoices;
import lol.sylvie.sswaystones.gui.JavaViewerGui;
import lol.sylvie.sswaystones.gui.RenameDialog;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class MenuGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int SORT = 45;
    private static final int FILTER = 46;
    private static final int PREVIOUS = 48;
    private static final int NEXT = 50;
    private static final int SETTINGS = 53;
    // In the settings
    private static final int SHOW_NAME = 11;
    private static final int ICON = 12;
    private static final int ACCESS = 14;
    private static final int PLAYERS = 15;
    private static final int BACK = 18;
    private static final int SERVER = 25;

    private static ItemStack stack(SimpleGui gui, int slot) {
        return gui.getGuiElement(slot).getItemStack();
    }

    private static List<String> tooltip(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), player, TooltipFlag.NORMAL).stream()
                .map(Component::getString).toList();
    }

    private static boolean isDecoration(SimpleGui gui, int slot) {
        return stack(gui, slot).is(Items.STAINED_GLASS_PANE.gray());
    }

    private static SimpleGui openGui(ServerPlayer player) {
        return (SimpleGui) SguiUtils.getCurrentGui(player);
    }

    private static void click(SimpleGui gui, int slot) {
        click(gui, slot, ClickType.MOUSE_LEFT);
    }

    private static void click(SimpleGui gui, int slot, ClickType type) {
        gui.getGuiElement(slot).getGuiCallback().click(slot, type, ContainerInput.PICKUP, gui);
    }

    private static SimpleGui openSettings(ServerPlayer player, WaystoneRecord waystone) {
        click(new JavaViewerGui(player, waystone), SETTINGS);
        return openGui(player);
    }

    private static List<String> names(GameTestHelper helper, ServerPlayer player, SimpleGui gui) {
        return IntStream.range(0, 45).filter(slot -> gui.getGuiElement(slot) != null)
                .mapToObj(slot -> tooltip(helper, player, stack(gui, slot)).getFirst()).toList();
    }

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
        helper.assertValueEqual(listed.subList(0, 2), List.of("Other", "Owner"), "listed waystone");
        helper.assertTrue(listed.stream().noneMatch(line -> line.contains("Damage")), "Item details: " + listed);
        helper.assertValueEqual(tooltip(helper, player, stack(openSettings(player, mine), ICON)).size(), 1,
                "icon button lines");

        helper.assertTrue(isDecoration(gui, 47), "Slot 47 is decoration");
        helper.assertTrue(stack(gui, 47).get(DataComponents.TOOLTIP_DISPLAY).hideTooltip(), "Empty box is shown");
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

        click(players, 45);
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

        var players = helper.getLevel().getServer().getPlayerList();
        players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
        try {
            SimpleGui gui = openSettings(player, mine);
            click(gui, SERVER);
            helper.assertTrue(mine.getAccessSettings().isServerOwned(), "Not given to the server");
            click(gui, SERVER);
            helper.assertFalse(mine.getAccessSettings().isServerOwned(), "Not taken back");
        } finally {
            players.deop(player.nameAndId());
        }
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
        helper.assertTrue(storage.players.get(player.getUUID()).isFavorite(last.getHash()), "Not saved");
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
        WaystoneStorage.getPlayerState(player).discoveredWaystones.add(found.getHash());

        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        helper.assertFalse(storage.getAccessibleWaystones(player, null).isEmpty(), "Forgotten without asking");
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
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (var dimension : List.of(Level.END, Level.NETHER, Level.OVERWORLD)) {
            WaystoneRecord record = new WaystoneRecord(Fixtures.OWNER, "Owner", dimension.identifier().getPath(),
                    WAYSTONE, dimension, new WaystoneRecord.AccessSettings(PUBLIC, false, List.of()), null);
            storage.waystones.put(record.getHash(), record);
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
    public void leftClickLeaves(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.setBlock(WAYSTONE, ModBlocks.WAYSTONE);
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
        click(openGui(player), 44);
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
    private static void answer(ServerPlayer player, @Nullable Tag payload) {
        player.connection.handleCustomClickAction(
                new ServerboundCustomClickActionPacket(RenameDialog.ACTION, Optional.ofNullable(payload)));
    }

    private static CompoundTag answerWith(WaystoneRecord waystone, String name, boolean cancelled) {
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
}
