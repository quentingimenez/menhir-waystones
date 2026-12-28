/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import io.github.quentingimenez.menhir.Menhir;
import net.minecraft.resources.Identifier;

/**
 * What the pack adds to the windows of the game. Each one is a letter of our own font: only a title can draw
 * anywhere in a window.
 */
public enum Picture {
    EMPTY_ROW_1("font/menu/controls", 162, 18, 17), //
    EMPTY_ROW_2("font/menu/controls", 162, 18, 35), //
    EMPTY_ROW_3("font/menu/controls", 162, 18, 53), //
    EMPTY_ROW_4("font/menu/controls", 162, 18, 71), //
    EMPTY_ROW_5("font/menu/controls", 162, 18, 89), //
    EMPTY_ROW_6("font/menu/controls", 162, 18, 107), //
    BUTTON_1("font/menu/button", 18, 18, 17), //
    BUTTON_2("font/menu/button", 18, 18, 35), //
    BUTTON_3("font/menu/button", 18, 18, 53), //
    BUTTON_4("font/menu/button", 18, 18, 71), //
    BUTTON_5("font/menu/button", 18, 18, 89), //
    BUTTON_6("font/menu/button", 18, 18, 107), //
    FRAME_1("item/menu/favorite", 18, 18, 17), //
    FRAME_2("item/menu/favorite", 18, 18, 35), //
    FRAME_3("item/menu/favorite", 18, 18, 53), //
    FRAME_4("item/menu/favorite", 18, 18, 71), //
    FRAME_5("item/menu/favorite", 18, 18, 89), //
    LIST_SEARCH_BAR("font/menu/search_bar", 72, 18, 107), //
    SEARCH_WINDOW("font/menu/search_window", 162, 75, 7), //
    SEARCH_BUTTON("font/menu/button", 18, 18, 46), //
    SEARCH_MAGNIFIER("font/menu/magnifier", 15, 16, 20), //
    SEARCH_BACK("item/menu/back", 14, 16, 47);

    private static final char FIRST_LETTER = '\uE000';

    private final Identifier texture;
    private final int width;
    private final int height;
    private final int top;

    /**
     * @param width
     *            up to the last column which is not empty, like the game counts it
     * @param height
     *            of the whole file
     * @param top
     *            from the top of the window
     */
    Picture(String texture, int width, int height, int top) {
        this.texture = Menhir.id(texture);
        this.width = width;
        this.height = height;
        this.top = top;
    }

    /** Hides the slots of a row. */
    static Picture emptyRow(int row) {
        return values()[EMPTY_ROW_1.ordinal() + row];
    }

    /** The place of a button, on a row without slots. */
    static Picture button(int row) {
        return values()[BUTTON_1.ordinal() + row];
    }

    /** Around what is chosen, on a row of slots. */
    static Picture frame(int row) {
        return values()[FRAME_1.ordinal() + row];
    }

    public String getLetter() {
        return String.valueOf((char) (FIRST_LETTER + this.ordinal()));
    }

    public Identifier getTexture() {
        return texture;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getTop() {
        return top;
    }
}
