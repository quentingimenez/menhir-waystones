/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import io.github.quentingimenez.menhir.gui.ViewerUtil;
import java.util.Collection;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

/**
 * The windows of the game with our buttons. The game always draws its own window, so what must go is painted over in
 * the same grey.
 */
public final class PackWindows {
    /** The first slot of the search bar, which takes the place of several. */
    public static final int SEARCH_BAR = 47;
    public static final int SEARCH_BAR_END = 50;

    private static final int ROW = 9;
    private static final int SLOT = 18;
    // The edge of the first slot
    private static final int LEFT = 7;

    private static final int WHITE = 0xFFFFFF;
    private static final int SHADOW = 0xFF3F3F3F;

    private PackWindows() {
    }

    /**
     * The list of the waystones.
     *
     * @param favorites
     *            the slots with a frame
     * @param controls
     *            the slots with a button
     */
    public static Component list(ServerPlayer player, String title, Collection<Integer> favorites,
            Collection<Integer> controls) {
        DrawnTitle window = new DrawnTitle(8).draw(Picture.LIST_CONTROLS, LEFT);
        for (int slot : favorites)
            window.draw(Picture.favorite(slot / ROW), getLeft(slot));
        for (int slot : controls)
            if (slot < SEARCH_BAR || slot > SEARCH_BAR_END)
                window.draw(Picture.LIST_BUTTON, getLeft(slot));
        if (controls.contains(SEARCH_BAR))
            window.draw(Picture.LIST_SEARCH_BAR, getLeft(SEARCH_BAR)).write(
                    ViewerUtil.translate(player, "gui.menhir.search"), getLeft(SEARCH_BAR) + SLOT,
                    lower(PackFont.SEARCH_BAR).andThen(style -> style.withColor(WHITE).withShadowColor(SHADOW))::apply);
        return window.write(title, 8, UnaryOperator.identity()).build();
    }

    /** The search, in the window of an anvil. {@link ResultsOverlay} draws the rest. */
    public static Component search(ServerPlayer player) {
        return new DrawnTitle(60).draw(Picture.SEARCH_WINDOW, LEFT).draw(Picture.SEARCH_BUTTON, 26)
                .draw(Picture.SEARCH_BUTTON, 133).draw(Picture.SEARCH_MAGNIFIER, 38).draw(Picture.SEARCH_BACK, 134)
                .write(ViewerUtil.translate(player, "gui.menhir.search.clear"), 47, lower(PackFont.SEARCH_BUTTONS))
                .write(ViewerUtil.translate(player, "gui.menhir.search"), 8, UnaryOperator.identity()).build();
    }

    private static int getLeft(int slot) {
        return LEFT + slot % ROW * SLOT;
    }

    private static UnaryOperator<Style> lower(PackFont.Lower font) {
        return style -> style.withFont(new FontDescription.Resource(font.id()));
    }
}
