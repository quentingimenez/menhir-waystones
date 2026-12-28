/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static lol.sylvie.sswaystones.gui.Buttons.line;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.util.List;
import lol.sylvie.sswaystones.storage.AccessSettings;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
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
        this.setTitle(Component.translatable("gui.sswaystones.players"));
        this.showPage(choices, this::playerButton);
        this.setSlot(BACK, Buttons.back(this::close));
    }

    private GuiElementBuilder playerButton(NameAndId target) {
        AccessSettings access = waystone.getAccessSettings();
        boolean invited = access.isInvited(target.id());
        Component name = Component.literal(target.name())
                .withStyle(invited ? ChatFormatting.GREEN : ChatFormatting.GRAY);
        return Buttons
                .button(Buttons.head(target.id()), name,
                        line(invited ? "gui.sswaystones.players.allowed" : "gui.sswaystones.players.denied"))
                .glow(invited).setCallback(editing(waystone, () -> {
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
