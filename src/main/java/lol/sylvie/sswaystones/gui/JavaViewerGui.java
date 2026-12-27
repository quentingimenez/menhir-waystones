/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.PlayerData;
import lol.sylvie.sswaystones.storage.SortOrder;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Departures;
import lol.sylvie.sswaystones.util.WaystonePermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class JavaViewerGui extends SimpleGui {
    private static final int ITEMS_PER_PAGE = 9 * 5;
    private static final int EMPTY = 22;
    private static final int SORT = 45;
    private static final int FILTER = 46;
    private static final int PREVIOUS = 48;
    private static final int NEXT = 50;
    private static final int SETTINGS = 53;

    private final @Nullable WaystoneRecord waystone;
    private final PlayerData data;

    private int pageIndex = 0;
    private int maxPages = 1;
    private @Nullable ResourceKey<Level> dimension = null;

    public JavaViewerGui(ServerPlayer player, @Nullable WaystoneRecord waystone) {
        super(MenuType.GENERIC_9x6, player, false);
        this.waystone = waystone;
        this.data = WaystoneStorage.getPlayerState(player);
        this.updateMenu();
    }

    public void updateMenu() {
        List<WaystoneRecord> accessible = WaystoneStorage.getServerState(player.level().getServer())
                .getAccessibleWaystones(player, waystone);
        List<ResourceKey<Level>> dimensions = Places.dimensions(accessible);
        if (!dimensions.contains(dimension))
            this.dimension = null;

        List<WaystoneRecord> shown = accessible.stream()
                .filter(record -> dimension == null || record.getWorldKey().equals(dimension)).toList();
        this.maxPages = Pagination.pageCount(shown.size(), ITEMS_PER_PAGE);
        this.pageIndex = Math.min(pageIndex, maxPages - 1);

        String title = waystone == null
                ? "Waystones"
                : String.format("%s [%s]", waystone.getWaystoneName(), waystone.getOwnerName());
        this.setTitle(Component.literal(Pagination.title(title, pageIndex, maxPages)));

        for (int slot = 0; slot < ITEMS_PER_PAGE; slot++) {
            int index = pageIndex * ITEMS_PER_PAGE + slot;
            if (index < shown.size())
                this.setSlot(slot, waystoneButton(shown.get(index)));
            else
                this.clearSlot(slot);
        }
        if (shown.isEmpty())
            this.setSlot(EMPTY,
                    new GuiElementBuilder(Items.COMPASS)
                            .setName(Component.translatable("gui.sswaystones.empty").withStyle(ChatFormatting.YELLOW))
                            .setLore(List.of(line("gui.sswaystones.empty.description", ChatFormatting.GRAY)))
                            .hideDefaultTooltip());

        for (int slot = ITEMS_PER_PAGE; slot < 54; slot++)
            this.setSlot(slot, background());

        // Controls are only there when they have something to do
        if (accessible.size() > 1)
            this.setSlot(SORT, sortButton());
        if (dimensions.size() > 1)
            this.setSlot(FILTER, filterButton(dimensions));
        if (Pagination.isNeeded(maxPages)) {
            this.setSlot(PREVIOUS, pageButton(false).setCallback((index, type, action, gui) -> turnPage(-1)));
            this.setSlot(NEXT, pageButton(true).setCallback((index, type, action, gui) -> turnPage(1)));
        }
        if (waystone != null && waystone.canPlayerEdit(player))
            this.setSlot(SETTINGS, new GuiElementBuilder(Items.COMPARATOR)
                    .setName(Component.translatable("gui.sswaystones.settings").withStyle(ChatFormatting.YELLOW))
                    .setLore(List.of(line("gui.sswaystones.settings.description", ChatFormatting.GRAY)))
                    .hideDefaultTooltip()
                    .setCallback((index, type, action, gui) -> new SettingsGui(waystone, player).open()));
    }

    private GuiElementBuilder waystoneButton(WaystoneRecord record) {
        boolean favorite = data.isFavorite(record.getHash());
        boolean serverOwned = record.getAccessSettings().isServerOwned();
        boolean forgettable = record.canPlayerForget(player);

        List<Component> lore = new ArrayList<>();
        lore.add(serverOwned
                ? line("gui.sswaystones.server_owned", ChatFormatting.WHITE)
                : plain(Component.literal(record.getOwnerName()), ChatFormatting.WHITE));
        lore.add(plain(Places.describe(player, record), ChatFormatting.AQUA));
        lore.add(Component.empty());
        lore.add(line("gui.sswaystones.travel", ChatFormatting.GRAY));
        lore.add(line(favorite ? "gui.sswaystones.favorite.remove" : "gui.sswaystones.favorite.add",
                ChatFormatting.GRAY));
        if (forgettable)
            lore.add(line("gui.sswaystones.forget", ChatFormatting.GRAY));

        return new GuiElementBuilder(record.getIconOrHead(player.level().getServer()))
                .setName(Component.literal(favorite ? "★ " : "").append(record.getWaystoneText())
                        .withStyle(favorite ? ChatFormatting.GOLD : ChatFormatting.YELLOW))
                .setLore(lore).hideDefaultTooltip().glow(serverOwned).setCallback((index, type, action, gui) -> {
                    if (type.isLeft) {
                        gui.close();
                        Departures.request(player, record);
                    } else if (type.isRight && !type.shift) {
                        data.setFavorite(record.getHash(), !favorite);
                        this.saveAndUpdate();
                    } else if (type.isRight && record.canPlayerForget(player)) {
                        new ConfirmDeleteGui(waystone, record, player).open();
                    }
                });
    }

    private GuiElementBuilder sortButton() {
        SortOrder current = data.getSortOrder();
        List<Component> choices = Arrays.stream(SortOrder.values())
                .<Component>map(order -> Component.translatable(order.translationKey())).toList();
        return choiceButton(Items.HOPPER, "gui.sswaystones.sort", choices, current.ordinal())
                .setCallback((index, type, action, gui) -> {
                    data.setSortOrder(current.next());
                    this.pageIndex = 0;
                    this.saveAndUpdate();
                });
    }

    private GuiElementBuilder filterButton(List<ResourceKey<Level>> dimensions) {
        List<Component> choices = new ArrayList<>();
        choices.add(Component.translatable("gui.sswaystones.dimension.all"));
        dimensions.forEach(key -> choices.add(Places.name(key)));
        int current = dimensions.indexOf(dimension) + 1;

        return choiceButton(dimension == null ? Items.MAP : Places.icon(dimension), "gui.sswaystones.dimension",
                choices, current).setCallback((index, type, action, gui) -> {
                    this.dimension = current < dimensions.size() ? dimensions.get(current) : null;
                    this.pageIndex = 0;
                    this.updateMenu();
                });
    }

    // Lists every choice and shows which one is active
    private static GuiElementBuilder choiceButton(Item icon, String key, List<Component> choices, int current) {
        List<Component> lore = choiceLines(choices, current);
        lore.add(Component.empty());
        lore.add(line("gui.sswaystones.change", ChatFormatting.GRAY));
        return new GuiElementBuilder(icon).setName(Component.translatable(key).withStyle(ChatFormatting.LIGHT_PURPLE))
                .setLore(lore).hideDefaultTooltip();
    }

    private static List<Component> choiceLines(List<Component> choices, int current) {
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++)
            lines.add(plain(Component.literal(i == current ? "» " : "  ").append(choices.get(i)),
                    i == current ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        return lines;
    }

    private static Component plain(MutableComponent text, ChatFormatting color) {
        return text.withStyle(style -> style.withItalic(false).withColor(color));
    }

    private static Component line(String key, ChatFormatting color, Object... arguments) {
        return plain(Component.translatable(key, arguments), color);
    }

    private static GuiElementBuilder accessButton(AccessMode current, boolean publicAllowed) {
        GuiElementBuilder button = switch (current) {
            case DISCOVER -> new GuiElementBuilder(Items.COMPASS);
            case PUBLIC -> new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.GLOBE);
            case PRIVATE -> new GuiElementBuilder(Items.TRIAL_KEY);
        };

        List<AccessMode> modes = current.choices(publicAllowed);
        List<Component> lore = choiceLines(
                modes.stream().<Component>map(mode -> Component.translatable(mode.translationKey())).toList(),
                modes.indexOf(current));
        lore.add(Component.empty());
        lore.add(line(current.descriptionKey(), ChatFormatting.GRAY));
        lore.add(line("gui.sswaystones.change", ChatFormatting.GRAY));

        return button.setName(Component.translatable("gui.sswaystones.access").withStyle(ChatFormatting.LIGHT_PURPLE))
                .setLore(lore).hideDefaultTooltip();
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

    /** Everything the owner can change, away from the list. */
    protected static class SettingsGui extends SimpleGui {
        private static final int NAME = 10;
        private static final int ICON = 11;
        private static final int ACCESS = 13;
        private static final int PLAYERS = 14;
        private static final int TAKE = 15;
        private static final int SERVER = 16;
        private static final int BACK = 22;

        private final WaystoneRecord waystone;

        public SettingsGui(WaystoneRecord waystone, ServerPlayer player) {
            super(MenuType.GENERIC_9x3, player, false);
            this.waystone = waystone;
            this.updateMenu();
        }

        private void updateMenu() {
            this.setTitle(Component.translatable("gui.sswaystones.settings.title", waystone.getWaystoneName()));
            for (int slot = 0; slot < 9 * 3; slot++)
                this.setSlot(slot, background());

            this.setSlot(NAME, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.ANVIL)
                    .setName(Component.translatable("gui.sswaystones.change_name").withStyle(ChatFormatting.YELLOW))
                    .setCallback((index, type, action, gui) -> new NameGui(waystone, player).open()));
            this.setSlot(ICON, new GuiElementBuilder(waystone.getIconOrHead(player.level().getServer()))
                    .setName(Component.translatable("gui.sswaystones.change_icon").withStyle(ChatFormatting.YELLOW))
                    .hideDefaultTooltip()
                    .setCallback((index, type, action, gui) -> new IconGui(waystone, player).open()));
            this.setSlot(BACK,
                    new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.ARROW_LEFT)
                            .setName(Component.translatable("gui.sswaystones.back"))
                            .setCallback((index, type, action, gui) -> ViewerUtil.openJavaGui(player, waystone)));
            this.addAccessControls();
        }

        private void addAccessControls() {
            WaystoneRecord.AccessSettings access = waystone.getAccessSettings();
            boolean publicAllowed = WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_GLOBAL,
                    PermissionLevel.ALL);

            this.setSlot(ACCESS,
                    accessButton(access.getMode(), publicAllowed).setCallback((index, type, action, gui) -> {
                        access.setMode(access.getMode().next(publicAllowed));
                        this.saveAndUpdate();
                    }));

            if (access.getMode() == AccessMode.PRIVATE) {
                this.setSlot(PLAYERS, new GuiElementBuilder(Items.PLAYER_HEAD)
                        .setName(Component.translatable("gui.sswaystones.players").withStyle(ChatFormatting.YELLOW))
                        .setLore(List.of(
                                line("gui.sswaystones.players.count", ChatFormatting.GRAY, access.getInvited().size())))
                        .hideDefaultTooltip()
                        .setCallback((index, type, action, gui) -> new PlayersGui(waystone, player).open()));
            }

            if (WaystonePermissions.checkOrLevel(player, WaystonePermissions.MANAGER, PermissionLevel.ADMINS)
                    && !waystone.getOwnerUUID().equals(player.getUUID())) {
                this.setSlot(TAKE, new GuiElementBuilder(Items.PLAYER_HEAD).setProfileSkinTexture(IconConstants.CHEST)
                        .setName(Component.translatable("gui.sswaystones.steal_waystone").withStyle(ChatFormatting.RED))
                        .setCallback((index, type, action, gui) -> {
                            waystone.setOwner(player);
                            this.saveAndUpdate();
                        }));
            }

            if (WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_SERVER, PermissionLevel.ADMINS)) {
                boolean serverOwned = access.isServerOwned();
                this.setSlot(SERVER, new GuiElementBuilder(Items.PLAYER_HEAD)
                        .setProfileSkinTexture(IconConstants.OBSERVER)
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

        private void saveAndUpdate() {
            WaystoneStorage.getServerState(player.level().getServer()).setDirty();
            this.updateMenu();
        }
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
            new SettingsGui(waystone, player).open();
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
            new SettingsGui(waystone, player).open();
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
            new SettingsGui(waystone, player).open();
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
                                WaystoneStorage.getPlayerState(player).forget(this.target.getHash());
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
