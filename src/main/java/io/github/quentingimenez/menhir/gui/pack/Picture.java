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
    LIST_CONTROLS("font/menu/controls", 162, 18, 107), //
    LIST_BUTTON("font/menu/button", 18, 18, 107), //
    LIST_SEARCH_BAR("font/menu/search_bar", 72, 18, 107), //
    FAVORITE_1("item/menu/favorite", 18, 18, 17), //
    FAVORITE_2("item/menu/favorite", 18, 18, 35), //
    FAVORITE_3("item/menu/favorite", 18, 18, 53), //
    FAVORITE_4("item/menu/favorite", 18, 18, 71), //
    FAVORITE_5("item/menu/favorite", 18, 18, 89), //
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

    /** The frame of a favorite, for each row of the list. */
    static Picture favorite(int row) {
        return values()[FAVORITE_1.ordinal() + row];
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
