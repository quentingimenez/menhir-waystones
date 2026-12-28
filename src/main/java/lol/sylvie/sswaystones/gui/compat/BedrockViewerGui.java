/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lol.sylvie.sswaystones.gui.Places;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.AccessSettings;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Teleporter;
import lol.sylvie.sswaystones.util.WaystoneNames;
import lol.sylvie.sswaystones.util.WaystonePermission;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.response.CustomFormResponse;
import org.geysermc.cumulus.util.FormImage;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.server.translations.api.Localization;

/** The waystones in the windows of the Bedrock version, for the players who come through Geyser. */
public final class BedrockViewerGui {
    private static final String AVATARS = "https://headshot.skin/portrait/";

    private final ServerPlayer player;
    private final MinecraftServer server;
    private final @Nullable WaystoneRecord waystone;
    private final Consumer<Form> sendForm;

    private BedrockViewerGui(ServerPlayer player, @Nullable WaystoneRecord waystone, Consumer<Form> sendForm) {
        this.player = player;
        this.server = player.level().getServer();
        this.waystone = waystone;
        this.sendForm = sendForm;
    }

    /**
     * @param waystone
     *            the one in front of the player, if any
     */
    public static void openGui(ServerPlayer player, @Nullable WaystoneRecord waystone, Consumer<Form> sendForm) {
        new BedrockViewerGui(player, waystone, sendForm).openList();
    }

    /** Buttons with their actions: the answer of the player is only a position. */
    private final class ButtonList {
        private final SimpleForm.Builder form;
        private final List<Runnable> actions = new ArrayList<>();

        ButtonList(String title) {
            this.form = SimpleForm.builder().title(title);
        }

        void add(String label, FormImage.Type imageType, String image, Runnable action) {
            form.button(label, imageType, image);
            actions.add(action);
        }

        void addWaystone(WaystoneRecord record, Runnable action) {
            boolean favorite = WaystoneStorage.getPlayerState(player).isFavorite(record.getHash());
            String label = (favorite ? "★ " : "") + record.getWaystoneName() + "\n"
                    + Localization.component(Places.describe(player, record), player).getString();
            if (record.getAccessSettings().isServerOwned())
                this.add(label, FormImage.Type.PATH, "textures/ui/filledStar.png", action);
            else
                this.add(label, FormImage.Type.URL, AVATARS + record.getOwnerUUID(), action);
        }

        void explain(String text) {
            form.content(text);
        }

        // The answers come from the threads of Geyser
        void send() {
            form.validResultHandler(response -> server.execute(actions.get(response.clickedButtonId())));
            sendForm.accept(form.build());
        }
    }

    private void openList() {
        ButtonList buttons = new ButtonList(waystone == null ? "Waystones" : waystone.getWaystoneName());
        for (WaystoneRecord record : this.getAccessibleWaystones())
            buttons.addWaystone(record, () -> Teleporter.travel(player, record));
        if (waystone != null && waystone.canPlayerEdit(player))
            buttons.add(text("gui.sswaystones.settings"), FormImage.Type.PATH, "textures/gui/newgui/anvil-hammer.png",
                    () -> this.openSettings(waystone));
        buttons.add(text("gui.sswaystones.forget_waystones"), FormImage.Type.PATH, "textures/ui/icon_trash.png",
                this::openForgetList);
        buttons.send();
    }

    private void openForgetList() {
        ButtonList buttons = new ButtonList(text("gui.sswaystones.forget_waystones"));
        List<WaystoneRecord> choices = this.getAccessibleWaystones().stream()
                .filter(record -> record.canPlayerForget(player)).toList();
        if (!choices.isEmpty())
            buttons.explain(text("gui.sswaystones.forget.description"));
        for (WaystoneRecord record : choices)
            buttons.addWaystone(record, () -> {
                record.forget(player);
                this.openList();
            });
        buttons.add(text("gui.sswaystones.back"), FormImage.Type.PATH, "textures/ui/cancel.png", this::openList);
        buttons.send();
    }

    private List<WaystoneRecord> getAccessibleWaystones() {
        return WaystoneStorage.getServerState(server).getAccessibleWaystones(player, waystone);
    }

    // The answers come in the order of the fields: change it here and in the next method
    private void openSettings(WaystoneRecord record) {
        if (!ViewerUtil.checkEdit(player, record))
            return;
        AccessSettings access = record.getAccessSettings();
        List<AccessMode> modes = access.getMode().choices(WaystonePermission.CREATE_GLOBAL.isGrantedTo(player));
        boolean serverAllowed = WaystonePermission.CREATE_SERVER.isGrantedTo(player);
        List<NameAndId> guests = WaystoneStorage.getServerState(server).getInvitablePlayers(server, record);

        CustomForm.Builder form = CustomForm.builder()
                .title("%s - %s".formatted(record.getWaystoneName(), text("gui.sswaystones.settings")))
                .input(text("gui.sswaystones.change_name_title"), record.getWaystoneName(), record.getWaystoneName())
                .dropdown(this.explainAccess(access, modes),
                        modes.stream().map(mode -> text(mode.translationKey())).toList(),
                        modes.indexOf(access.getMode()))
                .toggle(text("gui.sswaystones.show_name"), record.isNameShown());
        if (serverAllowed)
            form.toggle(text("gui.sswaystones.server_owned"), access.isServerOwned());
        for (NameAndId guest : guests)
            form.toggle(text("gui.sswaystones.players.allow").formatted(guest.name()), access.isInvited(guest.id()));

        Shown shown = new Shown(record.getWaystoneName(), modes, record.isNameShown(), serverAllowed, guests,
                new AccessSettings(access.getMode(), access.isServerOwned(), access.getInvited()));
        form.validResultHandler(response -> server.execute(() -> this.applySettings(record, response, shown)));
        sendForm.accept(form.build());
    }

    // There is no room for it in the choices
    private String explainAccess(AccessSettings access, List<AccessMode> modes) {
        Stream<String> lines = access.isServerOwned()
                ? Stream.of(text("gui.sswaystones.server_owned.description"))
                : modes.stream().map(mode -> text(mode.translationKey()) + " - " + text(mode.breakingKey()));
        return text("gui.sswaystones.access") + "\n" + lines.collect(Collectors.joining("\n"));
    }

    /** What the window showed when it was sent. */
    private record Shown(String name, List<AccessMode> modes, boolean nameShown, boolean serverAllowed,
            List<NameAndId> guests, AccessSettings access) {
    }

    // The answer holds every field: what the player left alone may have been changed by somebody else meanwhile
    private static <T> void applyChange(T shown, T answer, Consumer<T> setter) {
        if (!answer.equals(shown))
            setter.accept(answer);
    }

    private void applySettings(WaystoneRecord record, CustomFormResponse response, Shown shown) {
        String name = response.asInput();
        if (name == null || !ViewerUtil.checkEdit(player, record))
            return;

        AccessSettings access = record.getAccessSettings();
        applyChange(shown.access.getMode(), shown.modes.get(response.asDropdown()), access::setMode);
        applyChange(shown.nameShown, response.asToggle(), record::setNameShown);
        if (shown.serverAllowed)
            applyChange(shown.access.isServerOwned(), response.asToggle(), this.giveToServer(access));
        for (NameAndId guest : shown.guests)
            applyChange(shown.access.isInvited(guest.id()), response.asToggle(),
                    invited -> record.setInvited(WaystoneStorage.getServerState(server), guest, invited));
        applyChange(shown.name, name, answer -> WaystoneNames.clean(answer).ifPresent(record::setWaystoneName));
        WaystoneStorage.getServerState(server).setDirty();
    }

    private Consumer<Boolean> giveToServer(AccessSettings access) {
        return given -> {
            if (WaystonePermission.CREATE_SERVER.isGrantedTo(player))
                access.setServerOwned(given);
        };
    }

    // Forms are plain text, they have to be translated here
    private String text(String key) {
        String translated = Localization.raw(key, player);
        return translated == null ? key : translated;
    }
}
