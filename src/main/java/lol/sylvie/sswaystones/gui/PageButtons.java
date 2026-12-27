/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

/** Arrows to go through the pages, only where there is one to go to. */
public final class PageButtons {
    public static final int PREVIOUS = 48;
    public static final int NEXT = 50;

    private PageButtons() {
    }

    public static void add(SimpleGui gui, int page, int pageCount, IntConsumer open) {
        if (page > 0)
            gui.setSlot(PREVIOUS, button(gui.getPlayer(), false, page - 1, pageCount, open));
        if (page < pageCount - 1)
            gui.setSlot(NEXT, button(gui.getPlayer(), true, page + 1, pageCount, open));
    }

    private static GuiElementBuilder button(ServerPlayer player, boolean next, int target, int pageCount,
            IntConsumer open) {
        return new GuiElementBuilder(arrow(player, next))
                .setName(Component.translatable(next ? "gui.sswaystones.page_next" : "gui.sswaystones.page_previous")
                        .append(" (%d/%d)".formatted(target + 1, pageCount)).withStyle(ChatFormatting.YELLOW))
                .hideDefaultTooltip().setCallback((index, type, action, gui) -> open.accept(target));
    }

    // Two dark corners leave an arrow as high as the banner
    private static ItemStack arrow(ServerPlayer player, boolean right) {
        HolderGetter<BannerPattern> patterns = player.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        ItemStack banner = Items.BANNER.white().getDefaultInstance();
        banner.set(DataComponents.BANNER_PATTERNS,
                new BannerPatternLayers.Builder()
                        .addIfRegistered(patterns, right ? BannerPatterns.DIAGONAL_RIGHT : BannerPatterns.DIAGONAL_LEFT,
                                DyeColor.BLACK)
                        .addIfRegistered(patterns,
                                right ? BannerPatterns.DIAGONAL_RIGHT_MIRROR : BannerPatterns.DIAGONAL_LEFT_MIRROR,
                                DyeColor.BLACK)
                        .build());
        return banner;
    }
}
