/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.*;
import java.util.ArrayList;
import java.util.List;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.PlayerData;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.jetbrains.annotations.Nullable;

public class JavaViewerGui extends SimpleGui {
    private static final int ITEMS_PER_PAGE = 9 * 5;
    private final WaystoneRecord waystone;
    private int pageIndex = 0;

    private final List<WaystoneRecord> accessible;
    private final int maxPages;

    public JavaViewerGui(ServerPlayer player, @Nullable WaystoneRecord waystone) {
        super(MenuType.GENERIC_9x6, player, false);
        this.waystone = waystone;

        WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
        this.accessible = storage.getAccessibleWaystones(player, waystone);
        this.maxPages = Pagination.pageCount(this.accessible.size(), ITEMS_PER_PAGE);

        this.updateMenu();
    }

    public void updateMenu() {
        String title = waystone == null
                ? "Waystones"
                : String.format("%s [%s]", waystone.getWaystoneName(), waystone.getOwnerName());
        this.setTitle(Component.literal(Pagination.title(title, pageIndex, maxPages)));

        int offset = ITEMS_PER_PAGE * pageIndex;

        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            this.clearSlot(i);
        }

        for (int i = offset; i < this.accessible.size(); i++) {
            WaystoneRecord record = this.accessible.get(i);
            int slot = i - offset;
            if (slot >= 45)
                break;

            GuiElementBuilder element = new GuiElementBuilder(record.getIconOrHead(player.level().getServer()))
                    .setName(record.getWaystoneText().copy().withStyle(ChatFormatting.YELLOW)).hideDefaultTooltip();

            if (!record.getAccessSettings().isServerOwned())
                element.setLore(List.of(Component.nullToEmpty(record.getOwnerName())));
            else
                element.glow(true);

            element.setCallback((index, type, action, gui) -> {
                if (type.isRight) {
                    WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
                    if (record.canPlayerForget(player) && storage.waystones.containsKey(record.getHash()))
                        new ConfirmDeleteGui(waystone, record, player).open();
                } else {
                    record.handleTeleport(player);
                    gui.close();
                }
            });

            this.setSlot(slot, element);
        }

        for (int i = 45; i < 54; i++) {
            this.setSlot(i, background());
        }

        // Gui controls
        if (Pagination.isNeeded(maxPages)) {
            this.setSlot(45, pageButton(false).setCallback((index, type, action, gui) -> turnPage(-1)));
            this.setSlot(47, pageButton(true).setCallback((index, type, action, gui) -> turnPage(1)));
        }

        // Waystone settings
        if (waystone == null)
            return;

        if (waystone.canPlayerEdit(player)) {
            if (WaystonePermissions.checkOrLevel(player, WaystonePermissions.MANAGER, PermissionLevel.ADMINS)
                    && !waystone.getOwnerUUID().equals(player.getUUID())) {
                this.setSlot(50, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.CHEST)
                        .setName(Component.translatable("gui.sswaystones.steal_waystone").withStyle(ChatFormatting.RED))
                        .setCallback((index, type, action, gui) -> {
                            waystone.setOwner(player);
                            this.updateMenu();
                        }));
            }

            // Setting menus
            this.setSlot(51, new GuiElementBuilder(waystone.getIconOrHead(player.level().getServer()))
                    .setName(Component.translatable("gui.sswaystones.change_icon").withStyle(ChatFormatting.YELLOW))
                    .hideDefaultTooltip().glow()
                    .setCallback((index, type, action, gui) -> new IconGui(waystone, player).open()));

            this.setSlot(52, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.ANVIL)
                    .setName(Component.translatable("gui.sswaystones.change_name").withStyle(ChatFormatting.YELLOW))
                    .setCallback((index, type, action, gui) -> new NameGui(waystone, player).open()));

            this.addAccessControls(waystone);
        }
    }

    private void addAccessControls(WaystoneRecord waystone) {
        WaystoneRecord.AccessSettings access = waystone.getAccessSettings();
        boolean publicAllowed = WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_GLOBAL,
                PermissionLevel.ALL);

        this.setSlot(53, accessButton(access.getMode(), publicAllowed).setCallback((index, type, action, gui) -> {
            access.setMode(access.getMode().next(publicAllowed));
            this.saveAndUpdate();
        }));

        if (access.getMode() == AccessMode.PRIVATE) {
            this.setSlot(49, new GuiElementBuilder(Items.PLAYER_HEAD)
                    .setName(Component.translatable("gui.sswaystones.players").withStyle(ChatFormatting.YELLOW))
                    .setLore(List
                            .of(line("gui.sswaystones.players.count", ChatFormatting.GRAY, access.getInvited().size())))
                    .hideDefaultTooltip()
                    .setCallback((index, type, action, gui) -> new PlayersGui(waystone, player).open()));
        }

        if (WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_SERVER, PermissionLevel.ADMINS)) {
            boolean serverOwned = access.isServerOwned();
            this.setSlot(48, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.OBSERVER)
                    .setName(Component.translatable(
                            serverOwned ? "gui.sswaystones.server_owned.on" : "gui.sswaystones.server_owned.off")
                            .withStyle(serverOwned ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .setLore(List.of(line("gui.sswaystones.server_owned.description", ChatFormatting.GRAY)))
                    .hideDefaultTooltip().setCallback((index, type, action, gui) -> {
                        access.setServerOwned(!access.isServerOwned());
                        this.saveAndUpdate();
                    }));
        }
    }

    private static GuiElementBuilder accessButton(AccessMode current, boolean publicAllowed) {
        GuiElementBuilder button = switch (current) {
            case DISCOVER -> new GuiElementBuilder(Items.COMPASS);
            case PUBLIC -> new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.GLOBE);
            case PRIVATE -> new GuiElementBuilder(Items.TRIAL_KEY);
        };

        List<Component> lore = new ArrayList<>();
        for (AccessMode mode : current.choices(publicAllowed)) {
            boolean selected = mode == current;
            lore.add(Component.literal(selected ? "» " : "  ").append(Component.translatable(mode.translationKey()))
                    .withStyle(style -> style.withItalic(false)
                            .withColor(selected ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        }
        lore.add(Component.empty());
        lore.add(line(current.descriptionKey(), ChatFormatting.GRAY));
        lore.add(line("gui.sswaystones.access.change", ChatFormatting.DARK_GRAY));

        return button.setName(Component.translatable("gui.sswaystones.access").withStyle(ChatFormatting.LIGHT_PURPLE))
                .setLore(lore).hideDefaultTooltip();
    }

    private static Component line(String key, ChatFormatting color, Object... arguments) {
        return Component.translatable(key, arguments).withStyle(style -> style.withItalic(false).withColor(color));
    }

    // Decoration: no tooltip at all, not even an empty box
    private static GuiElementBuilder background() {
        return new GuiElementBuilder(Items.STAINED_GLASS_PANE.gray()).hideTooltip();
    }

    private static GuiElementBuilder pageButton(boolean next) {
        return new GuiElementBuilder(Items.PLAYER_HEAD)
                .setProfileSkinTexture(next ? IconConstants.ARROW_RIGHT : IconConstants.ARROW_LEFT)
                .setName(Component.translatable(next ? "gui.sswaystones.page_next" : "gui.sswaystones.page_previous"));
    }

    private void turnPage(int by) {
        pageIndex = Pagination.turn(pageIndex, by, maxPages);
        this.updateMenu();
    }

    private void saveAndUpdate() {
        WaystoneStorage.getServerState(player.level().getServer()).setDirty();
        this.updateMenu();
    }

    protected static class NameGui extends AnvilInputGui {
        private final WaystoneRecord waystone;

        public NameGui(WaystoneRecord waystone, ServerPlayer player) {
            super(player, false);
            this.waystone = waystone;

            this.setDefaultInputValue(waystone.getWaystoneName());
            this.setSlot(1,
                    new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.CANCEL)
                            .setName(Component.translatable("gui.back"))
                            .setCallback((index, type, action, gui) -> gui.close()));

            this.setSlot(2, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.CHECKMARK)
                    .setName(CommonComponents.GUI_DONE).setCallback((index, type, action, gui) -> {
                        String input = this.getInput();
                        waystone.setWaystoneName(input);
                        gui.close();
                    }));

            this.setTitle(Component.translatable("gui.sswaystones.change_name_title"));
        }

        @Override
        public void close() {
            super.close();
            ViewerUtil.openJavaGui(player, waystone);
        }
    }

    protected static class IconGui extends SimpleGui {
        private final WaystoneRecord waystone;

        public IconGui(WaystoneRecord waystone, ServerPlayer player) {
            super(MenuType.GENERIC_3x3, player, false);
            this.waystone = waystone;
            this.updateMenu();
            this.setTitle(Component.translatable("gui.sswaystones.change_icon_title"));
        }

        private void updateMenu() {
            for (int i = 0; i < 9; i++) {
                this.setSlot(i, new GuiElementBuilder(Items.STAINED_GLASS_PANE.gray()).setName(Component
                        .translatable("gui.sswaystones.change_icon_instruction").withStyle(ChatFormatting.GRAY)));
            }
            this.setSlot(4, new GuiElementBuilder(waystone.getIconOrHead(player.level().getServer()))
                    .setName(waystone.getWaystoneText().copy().withStyle(ChatFormatting.YELLOW)).hideDefaultTooltip());
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            if (index > 8 && action.equals(ContainerInput.PICKUP)) {
                if (index > 35)
                    index -= 36; // Get hotbar slot
                ItemStack stack = player.getInventory().getItem(index);

                if (!stack.is(Items.AIR)) {
                    waystone.setIcon(stack.getItem());
                    this.close();
                }
            }
            return super.onAnyClick(index, type, action);
        }

        @Override
        public void close() {
            super.close();
            ViewerUtil.openJavaGui(player, waystone);
        }
    }

    protected static class PlayersGui extends SimpleGui {
        private final WaystoneRecord waystone;
        private final List<NameAndId> choices;
        private final int maxPages;
        private int pageIndex = 0;

        public PlayersGui(WaystoneRecord waystone, ServerPlayer player) {
            super(MenuType.GENERIC_9x6, player, false);
            this.waystone = waystone;
            MinecraftServer server = player.level().getServer();
            this.choices = WaystoneStorage.getServerState(server).getInvitablePlayers(server, waystone);
            this.maxPages = Pagination.pageCount(this.choices.size(), ITEMS_PER_PAGE);
            this.updateMenu();
        }

        private void updateMenu() {
            this.setTitle(Component.translatable("gui.sswaystones.players"));
            WaystoneRecord.AccessSettings access = waystone.getAccessSettings();

            for (int slot = 0; slot < ITEMS_PER_PAGE; slot++) {
                int choice = pageIndex * ITEMS_PER_PAGE + slot;
                if (choice >= choices.size()) {
                    this.clearSlot(slot);
                    continue;
                }

                NameAndId target = choices.get(choice);
                boolean invited = access.isInvited(target.id());
                this.setSlot(slot, new GuiElementBuilder(Items.PLAYER_HEAD)
                        .setProfile(ResolvableProfile.createUnresolved(target.id()))
                        .setName(Component.literal(target.name())
                                .withStyle(invited ? ChatFormatting.GREEN : ChatFormatting.GRAY))
                        .setLore(List
                                .of(line(invited ? "gui.sswaystones.players.allowed" : "gui.sswaystones.players.denied",
                                        ChatFormatting.GRAY)))
                        .hideDefaultTooltip().glow(invited).setCallback((index, type, action, gui) -> {
                            access.setInvited(target, !access.isInvited(target.id()));
                            WaystoneStorage.getServerState(player.level().getServer()).setDirty();
                            this.updateMenu();
                        }));
            }

            for (int slot = 45; slot < 54; slot++) {
                this.setSlot(slot, background());
            }
            if (Pagination.isNeeded(maxPages)) {
                this.setSlot(45, pageButton(false).setCallback((index, type, action, gui) -> turnPage(-1)));
                this.setSlot(47, pageButton(true).setCallback((index, type, action, gui) -> turnPage(1)));
            }
            this.setSlot(53, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.CHECKMARK)
                    .setName(CommonComponents.GUI_DONE).setCallback((index, type, action, gui) -> gui.close()));
        }

        private void turnPage(int by) {
            pageIndex = Pagination.turn(pageIndex, by, maxPages);
            this.updateMenu();
        }

        @Override
        public void close() {
            super.close();
            ViewerUtil.openJavaGui(player, waystone);
        }
    }

    protected static class ConfirmDeleteGui extends SimpleGui {
        private final WaystoneRecord waystone;
        private final WaystoneRecord target;

        public ConfirmDeleteGui(WaystoneRecord waystone, WaystoneRecord target, ServerPlayer player) {
            super(MenuType.GENERIC_9x3, player, false);
            this.waystone = waystone;
            this.target = target;

            this.setTitle(Component.translatable("gui.sswaystones.forget_waystone", target.getWaystoneName()));
            this.updateMenu();
        }

        private void updateMenu() {
            for (int i = 0; i < (9 * 3); i++) {
                this.setSlot(i, background());
            }

            this.setSlot(10,
                    new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.TRASH)
                            .setName(Component.translatable("selectWorld.deleteButton").withStyle(ChatFormatting.RED))
                            .setCallback((index, type, action, gui) -> {
                                PlayerData data = WaystoneStorage.getPlayerState(player);
                                data.getDiscoveredWaystones().remove(this.target.getHash());
                                gui.close();
                            }));

            this.setSlot(16,
                    new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.ARROW_LEFT)
                            .setName(CommonComponents.GUI_CANCEL.copy().withStyle(ChatFormatting.GREEN))
                            .setCallback((index, type, action, gui) -> {
                                gui.close();
                            }));
        }

        @Override
        public void close() {
            super.close();
            ViewerUtil.openJavaGui(player, waystone);
        }
    }
}
