/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.util.List;
import java.util.function.Function;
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

    /** Draws the current page, and arrows only where there is a page to go to. */
    protected <T> void showPage(List<T> items, Function<T, GuiElementBuilder> button) {
        this.pageCount = Pagination.pageCount(items.size(), ITEMS_PER_PAGE);
        this.page = Math.min(page, pageCount - 1);

        for (int slot = 0; slot < ITEMS_PER_PAGE; slot++) {
            int index = page * ITEMS_PER_PAGE + slot;
            if (index < items.size())
                this.setSlot(slot, button.apply(items.get(index)));
            else
                this.clearSlot(slot);
        }

        this.fillBackground(ITEMS_PER_PAGE);
        if (page > 0)
            this.setSlot(PREVIOUS, pageButton("gui.sswaystones.page_previous", page - 1, BannerPatterns.DIAGONAL_LEFT,
                    BannerPatterns.DIAGONAL_LEFT_MIRROR));
        if (page < pageCount - 1)
            this.setSlot(NEXT, pageButton("gui.sswaystones.page_next", page + 1, BannerPatterns.DIAGONAL_RIGHT,
                    BannerPatterns.DIAGONAL_RIGHT_MIRROR));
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
