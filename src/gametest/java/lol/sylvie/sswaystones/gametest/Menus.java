/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.gui.SimpleGui;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.List;
import java.util.stream.IntStream;
import lol.sylvie.sswaystones.gui.JavaViewerGui;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;

/**
 * Uses the menus like a player. The numbers of the slots are written here and
 * in the tests on purpose: a button that moves has to be noticed.
 */
final class Menus {
    static final int SETTINGS = 53;

    private Menus() {
    }

    static ItemStack stack(SimpleGui gui, int slot) {
        return gui.getGuiElement(slot).getItemStack();
    }

    static List<String> tooltip(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), player, TooltipFlag.NORMAL).stream()
                .map(Component::getString).toList();
    }

    static boolean isDecoration(SimpleGui gui, int slot) {
        return stack(gui, slot).is(Items.STAINED_GLASS_PANE.gray());
    }

    static SimpleGui openGui(ServerPlayer player) {
        return (SimpleGui) SguiUtils.getCurrentGui(player);
    }

    static void click(SimpleGui gui, int slot) {
        click(gui, slot, ClickType.MOUSE_LEFT);
    }

    static void click(SimpleGui gui, int slot, ClickType type) {
        gui.click(slot, type, ContainerInput.PICKUP);
    }

    static SimpleGui openSettings(ServerPlayer player, WaystoneRecord waystone) {
        click(new JavaViewerGui(player, waystone), SETTINGS);
        return openGui(player);
    }

    static List<String> names(GameTestHelper helper, ServerPlayer player, SimpleGui gui) {
        return IntStream.range(0, 45).filter(slot -> gui.getGuiElement(slot) != null)
                .mapToObj(slot -> tooltip(helper, player, stack(gui, slot)).getFirst()).toList();
    }

    // The key to swap hands, over a slot
    static void swapHands(ServerPlayer player, int slot) {
        AbstractContainerMenu menu = player.containerMenu;
        player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(),
                (short) slot, (byte) Inventory.SLOT_OFFHAND, ContainerInput.SWAP, Int2ObjectMaps.emptyMap(),
                HashedStack.EMPTY));
    }

    // The Escape key
    static void escape(ServerPlayer player) {
        player.connection.handleContainerClose(new ServerboundContainerClosePacket(player.containerMenu.containerId));
    }
}
