/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static lol.sylvie.sswaystones.gui.Buttons.action;
import static lol.sylvie.sswaystones.gui.Buttons.button;
import static lol.sylvie.sswaystones.gui.Buttons.line;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Icons to choose from, and anything the player carries. */
class IconGui extends WaystoneGui {
    private static final int BACK = 36;
    private static final int CURRENT = 40;
    private static final int OWNER = 44;
    private static final int HOTBAR_START = 27;

    private final WaystoneRecord waystone;

    IconGui(ServerPlayer player, WaystoneRecord waystone) {
        super(MenuType.GENERIC_9x5, player);
        this.waystone = waystone;
        this.updateMenu();
    }

    @Override
    protected void updateMenu() {
        this.setTitle(Component.translatable("gui.sswaystones.change_icon_title"));
        for (int slot = 0; slot < IconChoices.ALL.size(); slot++) {
            Item icon = IconChoices.ALL.get(slot);
            this.setSlot(slot, new GuiElementBuilder(icon).hideDefaultTooltip().glow(icon == waystone.getIcon())
                    .setCallback(editing(waystone, () -> this.choose(icon))));
        }
        this.fillBackground(IconChoices.ALL.size());

        this.setSlot(BACK, Buttons.back(this::close));
        this.setSlot(CURRENT, button(Buttons.icon(waystone), "gui.sswaystones.icon.current", ChatFormatting.YELLOW,
                line("gui.sswaystones.change_icon_instruction")));
        this.setSlot(OWNER,
                button(Buttons.head(waystone.getOwnerUUID()), "gui.sswaystones.icon.owner", ChatFormatting.YELLOW)
                        .setCallback(editing(waystone, () -> this.choose(Items.PLAYER_HEAD))));
    }

    private void choose(Item icon) {
        waystone.setIcon(icon);
        this.save();
        this.close();
    }

    @Override
    public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
        int carried = index - this.getSize();
        if (carried >= 0 && action == ContainerInput.PICKUP) {
            // The menu shows the hotbar last, the inventory stores it first
            ItemStack stack = player.getInventory()
                    .getItem(carried < HOTBAR_START ? carried + Inventory.getSelectionSize() : carried - HOTBAR_START);
            if (!stack.isEmpty())
                editing(waystone, () -> this.choose(stack.getItem())).click(index, type, action, this);
        }
        return super.onAnyClick(index, type, action);
    }

    @Override
    public void close() {
        super.close();
        new SettingsGui(player, waystone).open();
    }
}
