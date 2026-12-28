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
    // Where the game writes the titles
    private static final int TITLE = 8;

    private static final int WHITE = 0xFFFFFF;
    private static final int SHADOW = 0xFF3F3F3F;

    private PackWindows() {
    }

    /**
     * A window whose last rows only have buttons.
     *
     * @param firstRow
     *            the first slot of these rows
     * @param framed
     *            the slots with a frame, above them
     * @param buttons
     *            the slots with a button, in them
     */
    public static Component slots(Component title, int size, int firstRow, Collection<Integer> framed,
            Collection<Integer> buttons) {
        return drawSlots(size, firstRow, framed, buttons).build(title, TITLE);
    }

    /** The list of the waystones: the same, with a search bar if its first slot has a button. */
    public static Component list(ServerPlayer player, Component title, int size, int firstRow,
            Collection<Integer> framed, Collection<Integer> buttons) {
        DrawnTitle window = drawSlots(size, firstRow, framed,
                buttons.stream().filter(slot -> slot < SEARCH_BAR || slot > SEARCH_BAR_END).toList());
        if (buttons.contains(SEARCH_BAR))
            window.draw(Picture.LIST_SEARCH_BAR, getLeft(SEARCH_BAR)).write(
                    ViewerUtil.translate(player, "gui.menhir.search"), getLeft(SEARCH_BAR) + SLOT,
                    lower(PackFont.SEARCH_BAR).andThen(style -> style.withColor(WHITE).withShadowColor(SHADOW))::apply);
        return window.build(title, TITLE);
    }

    private static DrawnTitle drawSlots(int size, int firstRow, Collection<Integer> framed,
            Collection<Integer> buttons) {
        DrawnTitle window = new DrawnTitle(TITLE);
        for (int slot = firstRow; slot < size; slot += ROW)
            window.draw(Picture.emptyRow(slot / ROW), LEFT);
        for (int slot : framed)
            window.draw(Picture.frame(slot / ROW), getLeft(slot));
        for (int slot : buttons)
            window.draw(Picture.button(slot / ROW), getLeft(slot));
        return window;
    }

    /** The search, in the window of an anvil. {@link ResultsOverlay} draws the rest. */
    public static Component search(ServerPlayer player) {
        return new DrawnTitle(60).draw(Picture.SEARCH_WINDOW, LEFT).draw(Picture.SEARCH_BUTTON, 26)
                .draw(Picture.SEARCH_BUTTON, 133).draw(Picture.SEARCH_MAGNIFIER, 38).draw(Picture.SEARCH_BACK, 134)
                .write(ViewerUtil.translate(player, "gui.menhir.search.clear"), 47, lower(PackFont.SEARCH_BUTTONS))
                .write(ViewerUtil.translate(player, "gui.menhir.search"), TITLE, UnaryOperator.identity()).build();
    }

    private static int getLeft(int slot) {
        return LEFT + slot % ROW * SLOT;
    }

    private static UnaryOperator<Style> lower(PackFont.Lower font) {
        return style -> style.withFont(new FontDescription.Resource(font.id()));
    }
}
