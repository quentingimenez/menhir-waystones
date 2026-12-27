/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.List;
import java.util.Optional;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.util.WaystoneNames;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;

/**
 * Asks for the name of a waystone in a window of the game, with a real text
 * field.
 */
public final class RenameDialog {
    public static final Identifier ACTION = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "rename");
    public static final String WAYSTONE = "waystone";
    public static final String NAME = "name";
    public static final String CANCELLED = "cancelled";

    private static final int FIELD_WIDTH = 220;
    private static final int BUTTON_WIDTH = 108;

    private RenameDialog() {
    }

    public static void open(ServerPlayer player, WaystoneRecord waystone) {
        TextInput field = new TextInput(FIELD_WIDTH, Component.translatable("gui.sswaystones.change_name_title"), false,
                waystone.getWaystoneName(), WaystoneNames.MAX_LENGTH, Optional.empty());
        CommonDialogData window = new CommonDialogData(Component.translatable("gui.sswaystones.change_name_title"),
                Optional.empty(), true, false, DialogAction.CLOSE, List.of(), List.of(new Input(NAME, field)));
        player.openDialog(
                Holder.direct(new ConfirmationDialog(window, button(CommonComponents.GUI_DONE, waystone, false),
                        button(CommonComponents.GUI_CANCEL, waystone, true))));
    }

    private static ActionButton button(Component label, WaystoneRecord waystone, boolean cancelled) {
        CompoundTag answer = new CompoundTag();
        answer.putString(WAYSTONE, waystone.getHash());
        answer.putBoolean(CANCELLED, cancelled);
        return new ActionButton(new CommonButtonData(label, BUTTON_WIDTH),
                Optional.of(new CustomAll(ACTION, Optional.of(answer))));
    }

    /** Any player can send any answer at any time. */
    public static void answer(ServerPlayer player, Optional<Tag> payload) {
        if (!(payload.orElse(null) instanceof CompoundTag answer))
            return;
        WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
        WaystoneRecord waystone = storage.waystones.get(answer.getStringOr(WAYSTONE, ""));
        if (waystone == null || !waystone.canPlayerEdit(player))
            return;

        if (!answer.getBooleanOr(CANCELLED, false)) {
            WaystoneNames.clean(answer.getStringOr(NAME, "")).ifPresent(name -> {
                waystone.setWaystoneName(name);
                storage.setDirty();
            });
        }
        new JavaViewerGui.SettingsGui(waystone, player).open();
    }
}
