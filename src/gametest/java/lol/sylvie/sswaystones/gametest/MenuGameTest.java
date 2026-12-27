/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.List;
import java.util.Optional;
import lol.sylvie.sswaystones.gui.JavaViewerGui;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

public class MenuGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int ACCESS = 53;
    private static final int PLAYERS = 49;
    private static final int SERVER = 48;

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
        gui.getGuiElement(slot).getGuiCallback().click(slot, ClickType.MOUSE_LEFT, ContainerInput.PICKUP, gui);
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
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 0)), List.of("Other", "Owner"), "listed waystone");
        helper.assertValueEqual(tooltip(helper, player, stack(gui, 51)).size(), 1, "icon button lines");

        helper.assertTrue(isDecoration(gui, 46), "Slot 46 is decoration");
        helper.assertTrue(stack(gui, 46).get(DataComponents.TOOLTIP_DISPLAY).hideTooltip(), "Empty box is shown");
        helper.succeed();
    }

    @GameTest
    public void pageButtonsNeedSeveralPages(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int i = 0; i < 45; i++)
            Fixtures.add(helper, Fixtures.OWNER, "W" + i, WAYSTONE.above(i), PUBLIC);

        JavaViewerGui one = new JavaViewerGui(player, null);
        helper.assertTrue(isDecoration(one, 45) && isDecoration(one, 47), "Page buttons shown for a single page");
        helper.assertValueEqual(one.getTitle().getString(), "Waystones", "title");

        Fixtures.add(helper, Fixtures.OWNER, "Last", WAYSTONE.above(45), PUBLIC);
        JavaViewerGui two = new JavaViewerGui(player, null);
        helper.assertFalse(isDecoration(two, 45) || isDecoration(two, 47), "Page buttons missing");
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (1/2)", "title");
        click(two, 47);
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (2/2)", "title");
        helper.assertTrue(two.getGuiElement(0) != null && two.getGuiElement(1) == null,
                "Second page holds one waystone");
        click(two, 45);
        helper.assertValueEqual(two.getTitle().getString(), "Waystones (1/2)", "title");
        helper.succeed();
    }

    @GameTest
    public void accessButtonGoesThroughTheModes(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        JavaViewerGui gui = new JavaViewerGui(player, mine);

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
        helper.assertTrue(isDecoration(theirs, ACCESS), "Only the owner changes the access");
        helper.succeed();
    }

    @GameTest
    public void playersMenuLetsPlayersIn(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        NameAndId guest = new NameAndId(Fixtures.OWNER, "Zoe");
        mine.getAccessSettings().setInvited(guest, true);

        click(new JavaViewerGui(player, mine), PLAYERS);
        SimpleGui players = openGui(player);
        int slot = 0;
        while (!tooltip(helper, player, stack(players, slot)).getFirst().equals("Zoe"))
            slot++;
        helper.assertTrue(isDecoration(players, 45) && isDecoration(players, 47), "Page buttons for a single page");

        click(players, slot);
        helper.assertFalse(mine.getAccessSettings().isInvited(guest.id()), "Guest not removed");
        click(players, slot);
        helper.assertTrue(mine.getAccessSettings().isInvited(guest.id()), "Guest not added back");

        click(players, 53);
        helper.assertTrue(openGui(player) instanceof JavaViewerGui, "Done goes back to the waystone");
        helper.succeed();
    }

    @GameTest
    public void serverWaystoneButtonIsForOperators(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        helper.assertTrue(isDecoration(new JavaViewerGui(player, mine), SERVER), "Button shown to a normal player");

        var players = helper.getLevel().getServer().getPlayerList();
        players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
        try {
            JavaViewerGui gui = new JavaViewerGui(player, mine);
            click(gui, SERVER);
            helper.assertTrue(mine.getAccessSettings().isServerOwned(), "Not given to the server");
            click(gui, SERVER);
            helper.assertFalse(mine.getAccessSettings().isServerOwned(), "Not taken back");
        } finally {
            players.deop(player.nameAndId());
        }
        helper.succeed();
    }
}
