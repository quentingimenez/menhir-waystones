/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui.compat;

import java.util.List;
import java.util.function.Consumer;
import lol.sylvie.sswaystones.gui.Places;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.PlayerData;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Teleporter;
import lol.sylvie.sswaystones.util.NameGenerator;
import lol.sylvie.sswaystones.util.WaystoneNames;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import org.geysermc.cumulus.component.ButtonComponent;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.util.FormImage;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.server.translations.api.Localization;

public class BedrockViewerGui {
    private static final String AVATAR_API = "https://headshot.skin/portrait/%s";

    public static void openGui(ServerPlayer player, @Nullable WaystoneRecord waystone, Consumer<Form> sendForm) {
        SimpleForm form = BedrockViewerGui.getViewerForm(player, waystone, sendForm);
        sendForm.accept(form);
    }

    private static void addRecordButton(ServerPlayer player, SimpleForm.Builder builder, WaystoneRecord record) {
        boolean server = record.getAccessSettings().isServerOwned();
        FormImage.Type type = server ? FormImage.Type.PATH : FormImage.Type.URL;
        String image = server
                ? "textures/ui/filledStar.png"
                : AVATAR_API.replace("%s", record.getOwnerUUID().toString());

        boolean favorite = WaystoneStorage.getPlayerState(player).isFavorite(record.getHash());
        String label = (favorite ? "★ " : "") + record.getWaystoneName() + "\n"
                + Localization.component(Places.describe(player, record), player).getString();
        ButtonComponent component = ButtonComponent.of(label, type, image);
        builder.button(component);
    }

    public static SimpleForm getViewerForm(ServerPlayer player, @Nullable WaystoneRecord waystone,
            Consumer<Form> sendForm) {
        String title = "Waystones";
        if (waystone != null) {
            title = waystone.getWaystoneName();
        }

        SimpleForm.Builder builder = SimpleForm.builder().title(title);

        WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
        List<WaystoneRecord> accessible = storage.getAccessibleWaystones(player, waystone);

        for (WaystoneRecord record : accessible) {
            addRecordButton(player, builder, record);
        }

        boolean showSettingsButton = waystone != null && waystone.canPlayerEdit(player);
        if (showSettingsButton)
            builder.button(text(player, "gui.sswaystones.settings"), FormImage.Type.PATH,
                    "textures/gui/newgui/anvil-hammer.png");

        builder.button(text(player, "gui.sswaystones.forget_waystones"), FormImage.Type.PATH,
                "textures/ui/icon_trash.png");

        builder.validResultHandler(response -> {
            int selectedIndex = response.clickedButtonId();
            if (selectedIndex < accessible.size()) {
                WaystoneRecord selectedWaystone = accessible.get(selectedIndex);
                Teleporter.request(player, selectedWaystone);
                return;
            }

            if (selectedIndex == accessible.size() && showSettingsButton) {
                CustomForm form = getSettingsForm(player, waystone);
                sendForm.accept(form);
            }

            if (selectedIndex == accessible.size() + (showSettingsButton ? 1 : 0)) {
                SimpleForm form = getDeleteForm(player, waystone, sendForm);
                sendForm.accept(form);
            }
        });

        return builder.build();
    }

    public static SimpleForm getDeleteForm(ServerPlayer player, @Nullable WaystoneRecord waystone,
            Consumer<Form> sendForm) {
        SimpleForm.Builder builder = SimpleForm.builder().title(text(player, "gui.sswaystones.forget_waystones"));
        WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
        PlayerData data = WaystoneStorage.getPlayerState(player);
        List<WaystoneRecord> forgettable = storage.getAccessibleWaystones(player, waystone).stream()
                .filter(record -> record.canPlayerForget(player)).toList();

        for (WaystoneRecord record : forgettable) {
            addRecordButton(player, builder, record);
        }

        builder.button(text(player, "gui.sswaystones.back"), FormImage.Type.PATH, "textures/ui/cancel.png");

        builder.validResultHandler(response -> {
            int selectedIndex = response.clickedButtonId();
            if (selectedIndex < forgettable.size()) {
                WaystoneRecord selectedWaystone = forgettable.get(selectedIndex);
                data.forget(selectedWaystone.getHash());
            }

            openGui(player, waystone, sendForm);
        });

        return builder.build();
    }

    public static CustomForm getSettingsForm(ServerPlayer player, WaystoneRecord waystone) {
        CustomForm.Builder builder = CustomForm.builder()
                .title(String.format("%s - %s", waystone.getWaystoneName(), text(player, "gui.sswaystones.settings")));
        MinecraftServer server = player.level().getServer();

        WaystoneRecord.AccessSettings access = waystone.getAccessSettings();
        builder.input(text(player, "gui.sswaystones.change_name_title"), NameGenerator.generateName(),
                waystone.getWaystoneName());

        List<AccessMode> modes = access.getMode().choices(
                WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_GLOBAL, PermissionLevel.ALL));
        builder.dropdown(text(player, "gui.sswaystones.access"),
                modes.stream().map(mode -> text(player, mode.translationKey())).toList(),
                modes.indexOf(access.getMode()));
        builder.toggle(text(player, "gui.sswaystones.show_name"), waystone.isNameShown());

        boolean serverAvailable = WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_SERVER,
                PermissionLevel.ADMINS);
        if (serverAvailable) {
            builder.toggle(text(player, "gui.sswaystones.server_owned"), access.isServerOwned());
        }

        List<NameAndId> players = WaystoneStorage.getServerState(server).getInvitablePlayers(server, waystone);
        for (NameAndId target : players) {
            builder.toggle(String.format(text(player, "gui.sswaystones.players.allow"), target.name()),
                    access.isInvited(target.id()));
        }

        builder.validResultHandler(response -> {
            String name = response.asInput(0);
            if (name == null)
                return;

            access.setMode(modes.get(response.asDropdown(1)));

            waystone.setNameShown(response.asToggle(2));

            int index = 3;
            if (serverAvailable) {
                access.setServerOwned(response.asToggle(index));
                index += 1;
            }

            for (NameAndId target : players) {
                access.setInvited(target, response.asToggle(index));
                index += 1;
            }

            WaystoneNames.clean(name).ifPresent(waystone::setWaystoneName);
            WaystoneStorage.getServerState(server).setDirty();
        });

        return builder.build();
    }

    // Forms are plain text, they have to be translated here
    private static String text(ServerPlayer player, String key) {
        String translated = Localization.raw(key, player);
        return translated == null ? key : translated;
    }
}
