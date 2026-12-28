/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.action;
import static io.github.quentingimenez.menhir.gui.Buttons.button;
import static io.github.quentingimenez.menhir.gui.Buttons.line;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.gui.pack.PackWindows;
import io.github.quentingimenez.menhir.item.ItemModels;
import io.github.quentingimenez.menhir.storage.PlayerData;
import io.github.quentingimenez.menhir.storage.SortOrder;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The waystones a player can travel to. */
public class JavaViewerGui extends PagedGui {
    private static final int EMPTY = 22;
    private static final int SORT = 45;
    private static final int FILTER = 46;
    private static final int SEARCH = 47;
    private static final int SETTINGS = 53;
    // The search bar of the pack takes the usual place of the arrows
    private static final int PACK_PREVIOUS = 51;
    private static final int PACK_NEXT = 52;

    private final @Nullable WaystoneRecord waystone;
    private final PlayerData data;
    private final WaystoneButtons buttons;
    private final boolean hasPack;
    private @Nullable ResourceKey<Level> dimension = null;

    /**
     * @param waystone
     *            the one in front of the player, if any
     */
    public JavaViewerGui(ServerPlayer player, @Nullable WaystoneRecord waystone) {
        super(player);
        this.waystone = waystone;
        this.data = WaystoneStorage.getPlayerState(player);
        this.buttons = new WaystoneButtons(player, waystone, this::updateMenu);
        this.hasPack = ItemModels.areSeen(player.connection.getPacketContext());
        this.updateMenu();
    }

    @Override
    public void updateMenu() {
        List<WaystoneRecord> accessible = WaystoneStorage.getServerState(player).getAccessibleWaystones(player,
                waystone);
        List<ResourceKey<Level>> dimensions = Places.dimensions(accessible);
        if (!dimensions.contains(dimension))
            this.dimension = null;
        List<WaystoneRecord> shown = accessible.stream()
                .filter(record -> dimension == null || record.getWorldKey().equals(dimension)).toList();

        List<WaystoneRecord> page = this.showPage(shown, this::waystoneButton);
        if (shown.isEmpty())
            this.setSlot(EMPTY, button(Items.COMPASS, "gui.menhir.empty", ChatFormatting.YELLOW,
                    line("gui.menhir.empty.description")));

        // Controls are only there when they have something to do
        if (accessible.size() > 1) {
            this.setSlot(SORT, sortButton());
            this.showSearch();
        }
        if (dimensions.size() > 1)
            this.setSlot(FILTER, filterButton(dimensions));
        if (waystone != null && waystone.canPlayerEdit(player))
            this.setSlot(SETTINGS, this
                    .draw(PackIcon.SETTINGS,
                            button(Items.COMPARATOR, "gui.menhir.settings", ChatFormatting.YELLOW,
                                    line("gui.menhir.settings.description")))
                    .setCallback(editing(waystone, () -> new SettingsGui(player, waystone).open())));

        // Sends the whole window: what is drawn after it would blink
        String title = this.withPageNumber(waystone == null ? "Waystones" : waystone.getWaystoneName());
        this.setTitle(hasPack ? this.drawWindow(title, page) : Component.literal(title));
    }

    private Component drawWindow(String title, List<WaystoneRecord> page) {
        List<Integer> favorites = IntStream.range(0, page.size()).filter(slot -> buttons.isFavorite(page.get(slot)))
                .boxed().toList();
        List<Integer> controls = IntStream.range(SORT, this.getSize()).filter(slot -> this.getGuiElement(slot) != null)
                .boxed().toList();
        return PackWindows.list(player, title, favorites, controls);
    }

    private GuiElementBuilder draw(PackIcon icon, GuiElementBuilder button) {
        return hasPack ? button.model(icon.getId()) : button;
    }

    private void showSearch() {
        GuiElementBuilder search = button(Items.SPYGLASS, "gui.menhir.search.open", ChatFormatting.YELLOW,
                line("gui.menhir.search.description"))
                .setCallback(action(() -> new SearchGui(player, waystone).open()));
        this.setSlot(SEARCH, this.draw(PackIcon.FIND, search));
        // The rest of the bar does the same
        for (int slot = SEARCH + 1; hasPack && slot <= PackWindows.SEARCH_BAR_END; slot++)
            this.setSlot(slot, search.model(PackIcon.NOTHING));
    }

    // With the pack, the window has no slot where there is no button
    @Override
    protected void clearControls(int firstSlot) {
        if (!hasPack) {
            super.clearControls(firstSlot);
            return;
        }
        for (int slot = firstSlot; slot < this.getSize(); slot++)
            this.clearSlot(slot);
    }

    @Override
    protected void showPrevious(GuiElementBuilder button) {
        if (hasPack)
            this.setSlot(PACK_PREVIOUS, this.draw(PackIcon.PREVIOUS, button));
        else
            super.showPrevious(button);
    }

    @Override
    protected void showNext(GuiElementBuilder button) {
        if (hasPack)
            this.setSlot(PACK_NEXT, this.draw(PackIcon.NEXT, button));
        else
            super.showNext(button);
    }

    private GuiElementBuilder waystoneButton(WaystoneRecord record) {
        return buttons.create(record)
                .addLoreLine(line(data.isDetailed() ? "gui.menhir.details.hide" : "gui.menhir.details.show",
                        Component.keybind("key.swapOffhand")));
    }

    // The key to swap hands, one of the few that a game sends from a menu
    @Override
    public boolean click(int index, ClickType type, ContainerInput action) {
        if (type != ClickType.OFFHAND_SWAP)
            return super.click(index, type, action);

        data.setDetailed(!data.isDetailed());
        this.saveAndUpdate();
        // On their side, the player now holds the icon
        player.connection.send(player.getInventory().createInventoryUpdatePacket(Inventory.SLOT_OFFHAND));
        return true;
    }

    private GuiElementBuilder sortButton() {
        SortOrder current = data.getSortOrder();
        List<Component> choices = Arrays.stream(SortOrder.values())
                .<Component>map(order -> Component.translatable(order.translationKey())).toList();
        return this.draw(PackIcon.SORT, Buttons.choice(Items.HOPPER, "gui.menhir.sort", choices, current.ordinal()))
                .setCallback(action(() -> {
                    data.setSortOrder(current.next());
                    this.goToFirstPage();
                    this.saveAndUpdate();
                }));
    }

    private GuiElementBuilder filterButton(List<ResourceKey<Level>> dimensions) {
        List<Component> choices = new ArrayList<>();
        choices.add(Component.translatable("gui.menhir.dimension.all"));
        dimensions.forEach(key -> choices.add(Places.name(key)));
        // The first choice is all of them
        int current = dimensions.indexOf(dimension) + 1;

        GuiElementBuilder button = Buttons.choice(dimension == null ? Items.MAP : Places.icon(dimension),
                "gui.menhir.dimension", choices, current);
        return (dimension == null ? this.draw(PackIcon.WORLDS, button) : button).setCallback(action(() -> {
            this.dimension = current < dimensions.size() ? dimensions.get(current) : null;
            this.goToFirstPage();
            this.updateMenu();
        }));
    }
}
