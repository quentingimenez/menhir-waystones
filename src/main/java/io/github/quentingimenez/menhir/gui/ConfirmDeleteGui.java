/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.action;
import static io.github.quentingimenez.menhir.gui.Buttons.button;
import static io.github.quentingimenez.menhir.gui.Buttons.line;

import io.github.quentingimenez.menhir.storage.WaystoneRecord;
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
        this.setTitle(Component.translatable("gui.menhir.forget_waystone", target.getWaystoneName()));
        this.fillBackground(0);
        this.setSlot(DELETE, button(Items.LAVA_BUCKET, "gui.menhir.forget.confirm", ChatFormatting.RED,
                line("gui.menhir.forget.description")).setCallback(action(() -> {
                    target.forget(player);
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
