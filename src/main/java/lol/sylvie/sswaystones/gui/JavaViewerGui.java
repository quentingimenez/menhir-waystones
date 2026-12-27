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
import lol.sylvie.sswaystones.teleport.Teleporter;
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
import net.minecraft.world.entity.player.Inventory;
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

        String title = waystone == null ? "Waystones" : waystone.getWaystoneName();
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
        PageButtons.add(this, pageIndex, maxPages, this::openPage);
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
                        Teleporter.request(player, record);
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
            case PUBLIC -> new GuiElementBuilder(Items.BEACON);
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

    private static GuiElementBuilder backButton(Runnable open) {
        return new GuiElementBuilder(Items.OAK_DOOR)
                .setName(Component.translatable("gui.sswaystones.back").withStyle(ChatFormatting.YELLOW))
                .setCallback((index, type, action, gui) -> open.run());
    }

    private void openPage(int page) {
        this.pageIndex = page;
        this.updateMenu();
    }

    private void saveAndUpdate() {
        WaystoneStorage.getServerState(player.level().getServer()).setDirty();
        this.updateMenu();
    }

    /** Everything the owner can change, away from the list. */
    protected static class SettingsGui extends SimpleGui {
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

        public SettingsGui(WaystoneRecord waystone, ServerPlayer player) {
            super(MenuType.GENERIC_9x3, player, false);
            this.waystone = waystone;
            this.updateMenu();
        }

        private void updateMenu() {
            this.setTitle(Component.translatable("gui.sswaystones.settings.title", waystone.getWaystoneName()));
            for (int slot = 0; slot < 9 * 3; slot++)
                this.setSlot(slot, background());

            this.setSlot(NAME,
                    new GuiElementBuilder(Items.NAME_TAG).setName(
                            Component.translatable("gui.sswaystones.change_name").withStyle(ChatFormatting.YELLOW))
                            .setCallback((index, type, action, gui) -> {
                                gui.close();
                                RenameDialog.open(player, waystone);
                            }));
            boolean nameShown = waystone.isNameShown();
            this.setSlot(SHOW_NAME, new GuiElementBuilder(Items.OAK_SIGN)
                    .setName(Component
                            .translatable(nameShown ? "gui.sswaystones.show_name.on" : "gui.sswaystones.show_name.off")
                            .withStyle(nameShown ? ChatFormatting.GREEN : ChatFormatting.RED))
                    .setLore(List.of(line("gui.sswaystones.change", ChatFormatting.GRAY))).hideDefaultTooltip()
                    .setCallback((index, type, action, gui) -> {
                        waystone.setNameShown(!waystone.isNameShown());
                        this.saveAndUpdate();
                    }));
            this.setSlot(ICON, new GuiElementBuilder(waystone.getIconOrHead(player.level().getServer()))
                    .setName(Component.translatable("gui.sswaystones.change_icon").withStyle(ChatFormatting.YELLOW))
                    .hideDefaultTooltip()
                    .setCallback((index, type, action, gui) -> new IconGui(waystone, player).open()));
            this.setSlot(BACK, backButton(() -> ViewerUtil.openJavaGui(player, waystone)));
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
                this.setSlot(TAKE,
                        new GuiElementBuilder(Items.GOLDEN_HELMET).hideDefaultTooltip().setName(
                                Component.translatable("gui.sswaystones.steal_waystone").withStyle(ChatFormatting.RED))
                                .setCallback((index, type, action, gui) -> {
                                    waystone.setOwner(player);
                                    this.saveAndUpdate();
                                }));
            }

            if (WaystonePermissions.checkOrLevel(player, WaystonePermissions.CREATE_SERVER, PermissionLevel.ADMINS)) {
                boolean serverOwned = access.isServerOwned();
                this.setSlot(SERVER, new GuiElementBuilder(Items.COMMAND_BLOCK)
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

    /** Icons to choose from, and anything the player carries. */
    protected static class IconGui extends SimpleGui {
        private static final int BACK = 36;
        private static final int CURRENT = 40;
        private static final int OWNER = 44;
        private static final int HOTBAR_START = 27;

        private final WaystoneRecord waystone;

        public IconGui(WaystoneRecord waystone, ServerPlayer player) {
            super(MenuType.GENERIC_9x5, player, false);
            this.waystone = waystone;
            this.setTitle(Component.translatable("gui.sswaystones.change_icon_title"));

            for (int slot = 0; slot < IconChoices.ALL.size(); slot++) {
                Item icon = IconChoices.ALL.get(slot);
                this.setSlot(slot, new GuiElementBuilder(icon).hideDefaultTooltip().glow(icon == waystone.getIcon())
                        .setCallback((index, type, action, gui) -> choose(icon)));
            }
            for (int slot = IconChoices.ALL.size(); slot < this.getSize(); slot++)
                this.setSlot(slot, background());

            this.setSlot(BACK, backButton(this::close));
            this.setSlot(CURRENT, new GuiElementBuilder(waystone.getIconOrHead(player.level().getServer()))
                    .setName(Component.translatable("gui.sswaystones.icon.current").withStyle(ChatFormatting.YELLOW))
                    .setLore(List.of(line("gui.sswaystones.change_icon_instruction", ChatFormatting.GRAY)))
                    .hideDefaultTooltip());
            this.setSlot(OWNER, new GuiElementBuilder(Items.PLAYER_HEAD)
                    .setProfile(ResolvableProfile.createUnresolved(waystone.getOwnerUUID()))
                    .setName(Component.translatable("gui.sswaystones.icon.owner").withStyle(ChatFormatting.YELLOW))
                    .hideDefaultTooltip().setCallback((index, type, action, gui) -> choose(Items.PLAYER_HEAD)));
        }

        private void choose(Item icon) {
            waystone.setIcon(icon);
            WaystoneStorage.getServerState(player.level().getServer()).setDirty();
            this.close();
        }

        @Override
        public boolean onAnyClick(int index, ClickType type, ContainerInput action) {
            int carried = index - this.getSize();
            if (carried >= 0 && action == ContainerInput.PICKUP) {
                // The menu shows the hotbar last, the inventory stores it first
                ItemStack stack = player.getInventory().getItem(
                        carried < HOTBAR_START ? carried + Inventory.getSelectionSize() : carried - HOTBAR_START);
                if (!stack.isEmpty())
                    choose(stack.getItem());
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
            PageButtons.add(this, pageIndex, maxPages, this::openPage);
            this.setSlot(45, backButton(this::close));
        }

        private void openPage(int page) {
            this.pageIndex = page;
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
                    new GuiElementBuilder(Items.LAVA_BUCKET)
                            .setName(Component.translatable("selectWorld.deleteButton").withStyle(ChatFormatting.RED))
                            .setCallback((index, type, action, gui) -> {
                                WaystoneStorage.getPlayerState(player).forget(this.target.getHash());
                                gui.close();
                            }));

            this.setSlot(16,
                    new GuiElementBuilder(Items.OAK_DOOR)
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
