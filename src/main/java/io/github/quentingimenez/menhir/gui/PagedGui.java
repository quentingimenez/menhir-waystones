/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

/** A list on as many pages as it needs, above a row of controls. */
abstract class PagedGui extends WaystoneGui {
    private static final int ITEMS_PER_PAGE = 9 * 5;
    private static final int PREVIOUS = 48;
    private static final int NEXT = 50;

    private int page = 0;
    private int pageCount = 1;

    PagedGui(ServerPlayer player) {
        super(MenuType.GENERIC_9x6, player);
    }

    /**
     * Draws the current page, and arrows only where there is a page to go to.
     *
     * @return what is on this page
     */
    protected <T> List<T> showPage(List<T> items, Function<T, GuiElementBuilder> button) {
        this.pageCount = Pagination.pageCount(items.size(), ITEMS_PER_PAGE);
        this.page = Math.min(page, pageCount - 1);

        for (int slot = 0; slot < ITEMS_PER_PAGE; slot++) {
            int index = page * ITEMS_PER_PAGE + slot;
            if (index < items.size())
                this.setSlot(slot, button.apply(items.get(index)));
            else
                this.clearSlot(slot);
        }

        this.clearButtons(ITEMS_PER_PAGE);
        if (page > 0)
            this.setSlot(this.getPreviousSlot(), this.draw(PackIcon.PREVIOUS, pageButton("gui.menhir.page_previous",
                    page - 1, BannerPatterns.DIAGONAL_LEFT, BannerPatterns.DIAGONAL_LEFT_MIRROR)));
        if (page < pageCount - 1)
            this.setSlot(this.getNextSlot(), this.draw(PackIcon.NEXT, pageButton("gui.menhir.page_next", page + 1,
                    BannerPatterns.DIAGONAL_RIGHT, BannerPatterns.DIAGONAL_RIGHT_MIRROR)));
        int start = page * ITEMS_PER_PAGE;
        return items.subList(start, Math.min(start + ITEMS_PER_PAGE, items.size()));
    }

    /**
     * Once every button is there.
     *
     * @param page
     *            what is on the current page
     * @param framed
     *            which of them have a frame
     */
    protected <T> void showPageTitle(Component title, List<T> page, Predicate<T> framed) {
        this.showTitle(title, ITEMS_PER_PAGE,
                IntStream.range(0, page.size()).filter(slot -> framed.test(page.get(slot))).boxed().toList());
    }

    protected int getPreviousSlot() {
        return PREVIOUS;
    }

    protected int getNextSlot() {
        return NEXT;
    }

    protected String withPageNumber(String title) {
        return Pagination.title(title, page, pageCount);
    }

    protected void goToFirstPage() {
        this.page = 0;
    }

    // Two dark corners leave an arrow as high as the banner
    private GuiElementBuilder pageButton(String key, int target, ResourceKey<BannerPattern> topCorner,
            ResourceKey<BannerPattern> bottomCorner) {
        HolderGetter<BannerPattern> patterns = player.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        ItemStack arrow = Items.BANNER.white().getDefaultInstance();
        arrow.set(DataComponents.BANNER_PATTERNS,
                new BannerPatternLayers.Builder().addIfRegistered(patterns, topCorner, DyeColor.BLACK)
                        .addIfRegistered(patterns, bottomCorner, DyeColor.BLACK).build());

        Component name = Component.translatable(key).append(" (%d/%d)".formatted(target + 1, pageCount))
                .withStyle(ChatFormatting.YELLOW);
        return Buttons.button(arrow, name).setCallback(Buttons.action(() -> {
            this.page = target;
            this.updateMenu();
        }));
    }
}
