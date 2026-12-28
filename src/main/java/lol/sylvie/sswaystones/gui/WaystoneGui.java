/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.gui.SimpleGui;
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

    protected void fillBackground(int firstSlot) {
        for (int slot = firstSlot; slot < this.getSize(); slot++)
            this.setSlot(slot, Buttons.background());
    }
}
