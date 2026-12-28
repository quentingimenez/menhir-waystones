/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static lol.sylvie.sswaystones.gui.Buttons.action;
import static lol.sylvie.sswaystones.gui.Buttons.button;

import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** Asks before forgetting a waystone: the player would have to walk there again. */
class ConfirmDeleteGui extends WaystoneGui {
    private static final int DELETE = 10;
    private static final int CANCEL = 16;

    private final @Nullable WaystoneRecord waystone;
    private final WaystoneRecord target;

    /**
     * @param waystone
     *            the one in front of the player, if any
     */
    ConfirmDeleteGui(ServerPlayer player, @Nullable WaystoneRecord waystone, WaystoneRecord target) {
        super(MenuType.GENERIC_9x3, player);
        this.waystone = waystone;
        this.target = target;
        this.updateMenu();
    }

    @Override
    protected void updateMenu() {
        this.setTitle(Component.translatable("gui.sswaystones.forget_waystone", target.getWaystoneName()));
        this.fillBackground(0);
        this.setSlot(DELETE,
                button(Items.LAVA_BUCKET, "selectWorld.deleteButton", ChatFormatting.RED).setCallback(action(() -> {
                    WaystoneStorage.getPlayerState(player).forget(target.getHash());
                    this.close();
                })));
        this.setSlot(CANCEL,
                button(Items.OAK_DOOR, "gui.cancel", ChatFormatting.GREEN).setCallback(action(this::close)));
    }

    @Override
    public void close() {
        super.close();
        new JavaViewerGui(player, waystone).open();
    }
}
