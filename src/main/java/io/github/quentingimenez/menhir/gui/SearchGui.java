/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.action;
import static io.github.quentingimenez.menhir.gui.Buttons.button;
import static io.github.quentingimenez.menhir.gui.Buttons.line;

import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.AnvilInputGui;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.gui.pack.PackWindows;
import io.github.quentingimenez.menhir.gui.pack.ResultsOverlay;
import io.github.quentingimenez.menhir.item.ItemModels;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the waystones by their names while the player writes. Only the window of an anvil has a text field: its results
 * take the place of the inventory.
 */
public class SearchGui extends AnvilInputGui {
    // Its name is the text of the field, as in an anvil
    private static final int TEXT = 0;
    private static final int MIDDLE = 1;
    private static final int BACK = 2;
    private static final int FIRST_RESULT = 3;
    private static final int RESULTS = 9 * 4;

    private final @Nullable WaystoneRecord waystone;
    private final WaystoneButtons buttons;
    private final boolean hasPack;

    /**
     * @param waystone
     *            the one in front of the player, if any
     */
    public SearchGui(ServerPlayer player, @Nullable WaystoneRecord waystone) {
        super(player, true);
        this.waystone = waystone;
        this.buttons = new WaystoneButtons(player, waystone, this::updateResults);
        this.hasPack = ItemModels.areSeen(player.connection.getPacketContext());

        this.setTitle(hasPack ? PackWindows.search(player) : Component.translatable("gui.menhir.search"));
        this.setSlot(TEXT, textButton());
        this.setSlot(BACK, backButton());
        this.updateResults();
    }

    @Override
    public void onInput(String input) {
        this.updateResults();
    }

    private void updateResults() {
        List<WaystoneRecord> accessible = WaystoneStorage.getServerState(player).getAccessibleWaystones(player,
                waystone);
        List<WaystoneRecord> found = NameSearch.find(accessible, this.getInput());

        List<Boolean> favorites = new ArrayList<>();
        for (int i = 0; i < RESULTS; i++) {
            if (i < found.size()) {
                this.setSlot(FIRST_RESULT + i, buttons.create(found.get(i)));
                favorites.add(buttons.isFavorite(found.get(i)));
            } else {
                this.clearSlot(FIRST_RESULT + i);
            }
        }

        if (hasPack)
            this.setSlot(MIDDLE,
                    new GuiElementBuilder(Items.PAPER).model(ResultsOverlay.ID)
                            .setComponent(DataComponents.CUSTOM_MODEL_DATA,
                                    ResultsOverlay.describe(player, found.size(), favorites))
                            .hideTooltip());
        else if (this.getInput().isEmpty())
            this.clearSlot(MIDDLE);
        else
            this.setSlot(MIDDLE, button(Items.SPONGE, "gui.menhir.search.clear", ChatFormatting.YELLOW)
                    .setCallback(action(this::clear)));
        this.sendMiddle();
    }

    // The game of the player works like an anvil: anything new in the middle empties the last slot
    private void sendMiddle() {
        if (!this.isOpen())
            return;
        for (int slot : new int[]{MIDDLE, BACK}) {
            GuiElement element = this.getGuiElement(slot);
            ItemStack stack = element == null ? ItemStack.EMPTY : element.getItemStack();
            SguiUtils.sendSlotUpdate(player, syncId, slot, stack, player.containerMenu.getStateId());
            player.containerMenu.setRemoteSlot(slot, stack);
        }
    }

    // The field only takes another text when the window opens
    private void clear() {
        this.inputText = "";
        this.updateResults();
        this.sendGui();
    }

    private GuiElementBuilder textButton() {
        ItemStack icon = (hasPack ? Items.PAPER : Items.SPYGLASS).getDefaultInstance();
        // An anvil would ask levels to rename it
        icon.remove(DataComponents.ENCHANTMENTS);
        GuiElementBuilder text = new GuiElementBuilder(icon).setName(Component.empty()).hideTooltip()
                .setCallback(action(this::clear));
        return hasPack ? text.model(PackIcon.CLEAR.getId()) : text;
    }

    private GuiElementBuilder backButton() {
        GuiElementBuilder back = button(Items.OAK_DOOR, "gui.menhir.back", ChatFormatting.YELLOW,
                line("gui.menhir.search.back")).setCallback(action(() -> new JavaViewerGui(player, waystone).open()));
        return hasPack ? back.model(PackIcon.BACK.getId()) : back;
    }
}
