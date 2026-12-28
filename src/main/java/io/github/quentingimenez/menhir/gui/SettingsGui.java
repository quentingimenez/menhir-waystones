/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static io.github.quentingimenez.menhir.gui.Buttons.button;
import static io.github.quentingimenez.menhir.gui.Buttons.line;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.util.WaystonePermission;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;

/** Everything the owner can change, away from the list. */
class SettingsGui extends WaystoneGui {
    private static final int NAME = 10;
    private static final int SHOW_NAME = 11;
    private static final int ICON = 12;
    private static final int ACCESS = 14;
    private static final int PLAYERS = 15;
    private static final int BACK = 18;
    // For the operators
    private static final int TAKE = 24;
    private static final int SERVER = 25;

    private final WaystoneRecord waystone;

    SettingsGui(ServerPlayer player, WaystoneRecord waystone) {
        super(MenuType.GENERIC_9x3, player);
        this.waystone = waystone;
        this.updateMenu();
    }

    @Override
    protected void updateMenu() {
        this.clearButtons(0);
        this.addAppearanceControls();
        this.addAccessControls();
        this.addOperatorControls();
        this.setSlot(BACK, this.draw(PackIcon.BACK, Buttons.back(() -> new JavaViewerGui(player, waystone).open())));
        this.showTitle(Component.translatable("gui.menhir.settings.title", waystone.getWaystoneName()), 0, List.of());
    }

    private void addAppearanceControls() {
        this.setSlot(NAME,
                this.draw(PackIcon.RENAME, button(Items.NAME_TAG, "gui.menhir.change_name", ChatFormatting.YELLOW))
                        .setCallback(editing(waystone, () -> {
                            this.close();
                            RenameDialog.open(player, waystone);
                        })));
        this.setSlot(SHOW_NAME, this
                .draw(waystone.isNameShown() ? PackIcon.NAME_SHOWN : PackIcon.NAME_HIDDEN,
                        Buttons.toggle(Items.OAK_SIGN, waystone.isNameShown(), "gui.menhir.show_name.on",
                                "gui.menhir.show_name.off", line("gui.menhir.change")))
                .setCallback(editing(waystone, () -> {
                    waystone.setNameShown(!waystone.isNameShown());
                    this.saveAndUpdate();
                })));
        this.setSlot(ICON, button(Buttons.icon(waystone), "gui.menhir.change_icon", ChatFormatting.YELLOW)
                .setCallback(editing(waystone, () -> new IconGui(player, waystone).open())));
    }

    private void addAccessControls() {
        AccessSettings access = waystone.getAccessSettings();
        boolean publicAllowed = WaystonePermission.CREATE_GLOBAL.isGrantedTo(player);
        PackIcon icon = switch (access.getMode()) {
            case DISCOVER -> PackIcon.DISCOVER;
            case PUBLIC -> PackIcon.PUBLIC;
            case PRIVATE -> PackIcon.PRIVATE;
        };
        this.setSlot(ACCESS, this.draw(icon, accessButton(access, publicAllowed)).setCallback(editing(waystone, () -> {
            access.setMode(access.getMode().next(publicAllowed));
            this.saveAndUpdate();
        })));

        if (access.getMode() == AccessMode.PRIVATE)
            this.setSlot(PLAYERS, this
                    .draw(PackIcon.PLAYERS,
                            button(Items.PLAYER_HEAD, "gui.menhir.players", ChatFormatting.YELLOW,
                                    line("gui.menhir.players.count", access.getInvited().size())))
                    .setCallback(editing(waystone, () -> new PlayersGui(player, waystone).open())));
    }

    private static GuiElementBuilder accessButton(AccessSettings access, boolean publicAllowed) {
        AccessMode current = access.getMode();
        List<AccessMode> modes = current.choices(publicAllowed);
        List<Component> choices = modes.stream().<Component>map(mode -> Component.translatable(mode.translationKey()))
                .toList();
        return Buttons.choice(switch (current) {
            case DISCOVER -> Items.COMPASS;
            case PUBLIC -> Items.BEACON;
            case PRIVATE -> Items.TRIAL_KEY;
        }, "gui.menhir.access", choices, modes.indexOf(current), explainAccess(access));
    }

    private static Component[] explainAccess(AccessSettings access) {
        return access.isServerOwned()
                ? new Component[]{line("gui.menhir.server_owned"), line("gui.menhir.server_owned.description")}
                : new Component[]{line(access.getMode().descriptionKey()), line(access.getMode().breakingKey())};
    }

    private void addOperatorControls() {
        if (WaystonePermission.MANAGER.isGrantedTo(player) && !waystone.isOwner(player))
            this.setSlot(TAKE, this
                    .draw(PackIcon.TAKE,
                            button(Items.GOLDEN_HELMET, "gui.menhir.steal_waystone", ChatFormatting.RED,
                                    line("gui.menhir.steal_waystone.description")))
                    .setCallback(editing(waystone, () -> {
                        waystone.setOwner(player);
                        this.saveAndUpdate();
                    })));

        if (WaystonePermission.CREATE_SERVER.isGrantedTo(player)) {
            AccessSettings access = waystone.getAccessSettings();
            this.setSlot(SERVER, this
                    .draw(access.isServerOwned() ? PackIcon.SERVER_ON : PackIcon.SERVER_OFF,
                            Buttons.toggle(Items.COMMAND_BLOCK, access.isServerOwned(), "gui.menhir.server_owned.on",
                                    "gui.menhir.server_owned.off", line("gui.menhir.server_owned.description")))
                    .setCallback(editing(waystone, () -> {
                        if (WaystonePermission.CREATE_SERVER.isGrantedTo(player))
                            access.setServerOwned(!access.isServerOwned());
                        this.saveAndUpdate();
                    })));
        }
    }
}
