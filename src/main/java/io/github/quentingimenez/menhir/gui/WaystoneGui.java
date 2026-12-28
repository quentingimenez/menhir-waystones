/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import eu.pb4.sgui.api.elements.GuiElement.ClickCallback;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.gui.pack.PackWindows;
import io.github.quentingimenez.menhir.item.ItemModels;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;

/** A menu which is drawn again after each change. */
abstract class WaystoneGui extends SimpleGui {
    protected final boolean hasPack;

    WaystoneGui(MenuType<?> type, ServerPlayer player) {
        super(type, player, false);
        this.hasPack = ItemModels.areSeen(player.connection.getPacketContext());
    }

    protected abstract void updateMenu();

    protected void save() {
        WaystoneStorage.getServerState(player).setDirty();
    }

    protected void saveAndUpdate() {
        this.save();
        this.updateMenu();
    }

    /** For the buttons which change a waystone. */
    protected ClickCallback editing(WaystoneRecord waystone, Runnable change) {
        return Buttons.action(() -> {
            if (ViewerUtil.checkEdit(player, waystone))
                change.run();
            else
                // Without going back to the menu before, unlike close()
                player.closeContainer();
        });
    }

    protected GuiElementBuilder draw(PackIcon icon, GuiElementBuilder button) {
        return hasPack ? button.model(icon.getId()) : button;
    }

    /** With the pack, the window has no slot where there is no button. */
    protected void clearButtons(int firstSlot) {
        for (int slot = firstSlot; slot < this.getSize(); slot++)
            if (hasPack)
                this.clearSlot(slot);
            else
                this.setSlot(slot, Buttons.background());
    }

    /**
     * Sends the whole window: what is put in it after would blink.
     *
     * @param firstRow
     *            the first slot of the rows which only have buttons
     * @param framed
     *            the slots with a frame, above them
     */
    protected void showTitle(Component title, int firstRow, List<Integer> framed) {
        List<Integer> buttons = IntStream.range(firstRow, this.getSize())
                .filter(slot -> this.getGuiElement(slot) != null).boxed().toList();
        this.setTitle(hasPack ? this.drawWindow(title, firstRow, framed, buttons) : title);
    }

    protected Component drawWindow(Component title, int firstRow, List<Integer> framed, List<Integer> buttons) {
        return PackWindows.slots(title, this.getSize(), firstRow, framed, buttons);
    }
}
