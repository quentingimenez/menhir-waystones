/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.button;
import static io.github.quentingimenez.menhir.gui.Buttons.line;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SlotBasedGui;
import io.github.quentingimenez.menhir.storage.PlayerData;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** The waystones in a menu: what they tell, and what the clicks do. */
final class WaystoneButtons {
    private final ServerPlayer player;
    private final @Nullable WaystoneRecord waystone;
    private final PlayerData data;
    private final Runnable update;

    /**
     * @param waystone
     *            the one in front of the player, if any
     * @param update
     *            draws the menu again
     */
    WaystoneButtons(ServerPlayer player, @Nullable WaystoneRecord waystone, Runnable update) {
        this.player = player;
        this.waystone = waystone;
        this.data = WaystoneStorage.getPlayerState(player);
        this.update = update;
    }

    GuiElementBuilder create(WaystoneRecord record) {
        boolean favorite = this.isFavorite(record);
        List<Component> lines = new ArrayList<>(this.explainPlace(record));
        if (data.isDetailed())
            lines.addAll(this.explainDetails(record));
        lines.add(Component.empty());
        lines.addAll(this.explainClicks(record, favorite));

        Component name = Component.literal((favorite ? "★ " : "") + record.getWaystoneName())
                .withStyle(favorite ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
        return button(Buttons.icon(record), name, lines.toArray(Component[]::new))
                .glow(record.getAccessSettings().isServerOwned())
                .setCallback((index, type, action, gui) -> this.onClicked(record, type, gui));
    }

    boolean isFavorite(WaystoneRecord record) {
        return data.isFavorite(record.getHash());
    }

    // What helps to choose
    private List<Component> explainPlace(WaystoneRecord record) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(Places.name(record.getWorldKey()), ChatFormatting.AQUA));
        Places.way(player, record).map(way -> line(way, ChatFormatting.AQUA)).ifPresent(lines::add);
        int cost = Teleporter.getXpCost(player, record);
        if (cost > 0)
            lines.add(line(Component.translatable(cost == 1 ? "gui.menhir.cost.one" : "gui.menhir.cost", cost),
                    ChatFormatting.GREEN));
        return lines;
    }

    private List<Component> explainDetails(WaystoneRecord record) {
        List<Component> lines = new ArrayList<>();
        lines.add(line(Places.coordinates(record), ChatFormatting.WHITE));
        Places.biome(player.level().getServer(), record).map(biome -> line(biome, ChatFormatting.WHITE))
                .ifPresent(lines::add);
        lines.add(line(record.getAccessSettings().isServerOwned()
                ? Component.translatable("gui.menhir.server_owned")
                : Component.translatable("gui.menhir.owner", record.getOwnerName()), ChatFormatting.WHITE));
        return lines;
    }

    private List<Component> explainClicks(WaystoneRecord record, boolean favorite) {
        List<Component> lines = new ArrayList<>();
        lines.add(line("gui.menhir.travel"));
        lines.add(line(favorite ? "gui.menhir.favorite.remove" : "gui.menhir.favorite.add"));
        if (data.isDetailed() && record.canPlayerForget(player))
            lines.add(line("gui.menhir.forget"));
        return lines;
    }

    private void onClicked(WaystoneRecord record, ClickType type, SlotBasedGui gui) {
        WaystoneStorage storage = WaystoneStorage.getServerState(player);
        if (type.isLeft) {
            gui.close();
            Teleporter.travel(player, record);
        } else if (!storage.contains(record)) {
            update.run();
        } else if (type.isRight && !type.shift) {
            data.setFavorite(record.getHash(), !this.isFavorite(record));
            storage.setDirty();
            update.run();
        } else if (type.isRight && record.canPlayerForget(player)) {
            new ConfirmDeleteGui(player, waystone, record).open();
        }
    }
}
