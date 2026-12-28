/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.elements.GuiElement.ClickCallback;
import eu.pb4.sgui.api.gui.SimpleGui;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;

/** A menu which is drawn again after each change. */
abstract class WaystoneGui extends SimpleGui {
    WaystoneGui(MenuType<?> type, ServerPlayer player) {
        super(type, player, false);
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

    protected void fillBackground(int firstSlot) {
        for (int slot = firstSlot; slot < this.getSize(); slot++)
            this.setSlot(slot, Buttons.background());
    }
}
