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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lol.sylvie.sswaystones.storage.PlayerData;
import lol.sylvie.sswaystones.storage.SortOrder;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Teleporter;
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
    private static final int SETTINGS = 53;

    private final @Nullable WaystoneRecord waystone;
    private final PlayerData data;
    private @Nullable ResourceKey<Level> dimension = null;

    /**
     * @param waystone
     *            the one in front of the player, if any
     */
    public JavaViewerGui(ServerPlayer player, @Nullable WaystoneRecord waystone) {
        super(player);
        this.waystone = waystone;
        this.data = WaystoneStorage.getPlayerState(player);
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

        this.showPage(shown, this::waystoneButton);
        if (shown.isEmpty())
            this.setSlot(EMPTY, button(Items.COMPASS, "gui.sswaystones.empty", ChatFormatting.YELLOW,
                    line("gui.sswaystones.empty.description")));

        // Controls are only there when they have something to do
        if (accessible.size() > 1)
            this.setSlot(SORT, sortButton());
        if (dimensions.size() > 1)
            this.setSlot(FILTER, filterButton(dimensions));
        if (waystone != null && waystone.canPlayerEdit(player))
            this.setSlot(SETTINGS,
                    button(Items.COMPARATOR, "gui.sswaystones.settings", ChatFormatting.YELLOW,
                            line("gui.sswaystones.settings.description"))
                            .setCallback(editing(waystone, () -> new SettingsGui(player, waystone).open())));

        // Sends the whole window: what is drawn after it would blink
        this.setTitle(
                Component.literal(this.withPageNumber(waystone == null ? "Waystones" : waystone.getWaystoneName())));
    }

    private GuiElementBuilder waystoneButton(WaystoneRecord record) {
        boolean favorite = data.isFavorite(record.getHash());
        List<Component> lines = new ArrayList<>(this.explainPlace(record));
        if (data.isDetailed())
            lines.addAll(this.explainDetails(record));
        lines.add(Component.empty());
        lines.addAll(this.explainKeys(record, favorite));

        Component name = Component.literal((favorite ? "★ " : "") + record.getWaystoneName())
                .withStyle(favorite ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
        return button(Buttons.icon(record), name, lines.toArray(Component[]::new))
                .glow(record.getAccessSettings().isServerOwned())
                .setCallback((index, type, action, gui) -> this.onWaystoneClicked(record, type));
    }

    // What helps to choose
    private List<Component> explainPlace(WaystoneRecord record) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(Places.name(record.getWorldKey()), ChatFormatting.AQUA));
        Places.way(player, record).map(way -> line(way, ChatFormatting.AQUA)).ifPresent(lines::add);
        int cost = Teleporter.getXpCost(player, record);
        if (cost > 0)
            lines.add(
                    line(Component.translatable(cost == 1 ? "gui.sswaystones.cost.one" : "gui.sswaystones.cost", cost),
                            ChatFormatting.GREEN));
        return lines;
    }

    private List<Component> explainDetails(WaystoneRecord record) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(Places.coordinates(record), ChatFormatting.WHITE));
        Places.biome(player.level().getServer(), record).map(biome -> line(biome, ChatFormatting.WHITE))
                .ifPresent(lines::add);
        lines.add(line(
                record.getAccessSettings().isServerOwned()
                        ? Component.translatable("gui.sswaystones.server_owned")
                        : Component.translatable("gui.sswaystones.owner", record.getOwnerName()),
                ChatFormatting.WHITE));
        return lines;
    }

    private List<Component> explainKeys(WaystoneRecord record, boolean favorite) {
        List<Component> lines = new ArrayList<>();
        lines.add(line("gui.sswaystones.travel"));
        lines.add(line(favorite ? "gui.sswaystones.favorite.remove" : "gui.sswaystones.favorite.add"));
        if (data.isDetailed() && record.canPlayerForget(player))
            lines.add(line("gui.sswaystones.forget"));
        lines.add(line(data.isDetailed() ? "gui.sswaystones.details.hide" : "gui.sswaystones.details.show",
                Component.keybind("key.swapOffhand")));
        return lines;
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

    private void onWaystoneClicked(WaystoneRecord record, ClickType type) {
        if (type.isLeft) {
            this.close();
            Teleporter.travel(player, record);
        } else if (!WaystoneStorage.getServerState(player).contains(record)) {
            this.updateMenu();
        } else if (type.isRight && !type.shift) {
            data.setFavorite(record.getHash(), !data.isFavorite(record.getHash()));
            this.saveAndUpdate();
        } else if (type.isRight && record.canPlayerForget(player)) {
            new ConfirmDeleteGui(player, waystone, record).open();
        }
    }

    private GuiElementBuilder sortButton() {
        SortOrder current = data.getSortOrder();
        List<Component> choices = Arrays.stream(SortOrder.values())
                .<Component>map(order -> Component.translatable(order.translationKey())).toList();
        return Buttons.choice(Items.HOPPER, "gui.sswaystones.sort", choices, current.ordinal())
                .setCallback(action(() -> {
                    data.setSortOrder(current.next());
                    this.goToFirstPage();
                    this.saveAndUpdate();
                }));
    }

    private GuiElementBuilder filterButton(List<ResourceKey<Level>> dimensions) {
        List<Component> choices = new ArrayList<>();
        choices.add(Component.translatable("gui.sswaystones.dimension.all"));
        dimensions.forEach(key -> choices.add(Places.name(key)));
        // The first choice is all of them
        int current = dimensions.indexOf(dimension) + 1;

        return Buttons.choice(dimension == null ? Items.MAP : Places.icon(dimension), "gui.sswaystones.dimension",
                choices, current).setCallback(action(() -> {
                    this.dimension = current < dimensions.size() ? dimensions.get(current) : null;
                    this.goToFirstPage();
                    this.updateMenu();
                }));
    }
}
