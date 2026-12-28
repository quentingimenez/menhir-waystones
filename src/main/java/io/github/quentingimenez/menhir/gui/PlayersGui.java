/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.line;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;

/** The players who may use a private waystone. */
class PlayersGui extends PagedGui {
    private static final int BACK = 45;

    private final WaystoneRecord waystone;
    // Does not change while the menu is open: a head must not move under the mouse
    private final List<NameAndId> choices;

    PlayersGui(ServerPlayer player, WaystoneRecord waystone) {
        super(player);
        this.waystone = waystone;
        MinecraftServer server = player.level().getServer();
        this.choices = WaystoneStorage.getServerState(server).getInvitablePlayers(server, waystone);
        this.updateMenu();
    }

    @Override
    protected void updateMenu() {
        List<NameAndId> page = this.showPage(choices, this::playerButton);
        this.setSlot(BACK, this.draw(PackIcon.BACK, Buttons.back(this::close)));
        this.showPageTitle(Component.translatable("gui.menhir.players"), page,
                target -> waystone.getAccessSettings().isInvited(target.id()));
    }

    private GuiElementBuilder playerButton(NameAndId target) {
        AccessSettings access = waystone.getAccessSettings();
        boolean invited = access.isInvited(target.id());
        Component name = Component.literal(target.name())
                .withStyle(invited ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        return Buttons
                .button(Buttons.head(target.id()), name,
                        line(invited ? "gui.menhir.players.allowed" : "gui.menhir.players.denied"))
                .glow(!hasPack && invited).setCallback(editing(waystone, () -> {
                    waystone.setInvited(WaystoneStorage.getServerState(player), target, !access.isInvited(target.id()));
                    this.saveAndUpdate();
                }));
    }

    @Override
    public void close() {
        super.close();
        new SettingsGui(player, waystone).open();
    }
}
