/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static lol.sylvie.sswaystones.gui.Buttons.button;
import static lol.sylvie.sswaystones.gui.Buttons.line;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.util.List;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.AccessSettings;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.util.WaystonePermission;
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
        this.setTitle(Component.translatable("gui.sswaystones.settings.title", waystone.getWaystoneName()));
        this.fillBackground(0);
        this.addAppearanceControls();
        this.addAccessControls();
        this.addOperatorControls();
        this.setSlot(BACK, Buttons.back(() -> new JavaViewerGui(player, waystone).open()));
    }

    private void addAppearanceControls() {
        this.setSlot(NAME, button(Items.NAME_TAG, "gui.sswaystones.change_name", ChatFormatting.YELLOW)
                .setCallback(editing(waystone, () -> {
                    this.close();
                    RenameDialog.open(player, waystone);
                })));
        this.setSlot(SHOW_NAME,
                Buttons.toggle(Items.OAK_SIGN, waystone.isNameShown(), "gui.sswaystones.show_name.on",
                        "gui.sswaystones.show_name.off", line("gui.sswaystones.change"))
                        .setCallback(editing(waystone, () -> {
                            waystone.setNameShown(!waystone.isNameShown());
                            this.saveAndUpdate();
                        })));
        this.setSlot(ICON, button(Buttons.icon(waystone), "gui.sswaystones.change_icon", ChatFormatting.YELLOW)
                .setCallback(editing(waystone, () -> new IconGui(player, waystone).open())));
    }

    private void addAccessControls() {
        AccessSettings access = waystone.getAccessSettings();
        boolean publicAllowed = WaystonePermission.CREATE_GLOBAL.isGrantedTo(player);
        this.setSlot(ACCESS, accessButton(access, publicAllowed).setCallback(editing(waystone, () -> {
            access.setMode(access.getMode().next(publicAllowed));
            this.saveAndUpdate();
        })));

        if (access.getMode() == AccessMode.PRIVATE)
            this.setSlot(PLAYERS,
                    button(Items.PLAYER_HEAD, "gui.sswaystones.players", ChatFormatting.YELLOW,
                            line("gui.sswaystones.players.count", access.getInvited().size()))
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
        }, "gui.sswaystones.access", choices, modes.indexOf(current), explainAccess(access));
    }

    private static Component[] explainAccess(AccessSettings access) {
        return access.isServerOwned()
                ? new Component[]{line("gui.sswaystones.server_owned"),
                        line("gui.sswaystones.server_owned.description")}
                : new Component[]{line(access.getMode().descriptionKey()), line(access.getMode().breakingKey())};
    }

    private void addOperatorControls() {
        if (WaystonePermission.MANAGER.isGrantedTo(player) && !waystone.isOwner(player))
            this.setSlot(TAKE, button(Items.GOLDEN_HELMET, "gui.sswaystones.steal_waystone", ChatFormatting.RED,
                    line("gui.sswaystones.steal_waystone.description")).setCallback(editing(waystone, () -> {
                        waystone.setOwner(player);
                        this.saveAndUpdate();
                    })));

        if (WaystonePermission.CREATE_SERVER.isGrantedTo(player)) {
            AccessSettings access = waystone.getAccessSettings();
            this.setSlot(SERVER,
                    Buttons.toggle(Items.COMMAND_BLOCK, access.isServerOwned(), "gui.sswaystones.server_owned.on",
                            "gui.sswaystones.server_owned.off", line("gui.sswaystones.server_owned.description"))
                            .setCallback(editing(waystone, () -> {
                                if (WaystonePermission.CREATE_SERVER.isGrantedTo(player))
                                    access.setServerOwned(!access.isServerOwned());
                                this.saveAndUpdate();
                            })));
        }
    }
}
