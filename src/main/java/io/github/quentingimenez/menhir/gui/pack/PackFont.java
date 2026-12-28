/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import io.github.quentingimenez.menhir.Menhir;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** The fonts of the pack: our pictures, spaces of any size, and the letters of the game on lower lines. */
public final class PackFont {
    public static final Identifier PICTURES = Menhir.id("menu/pictures");
    /** The words of the search bar, in the list. */
    public static final Lower SEARCH_BAR = new Lower(Menhir.id("menu/search_bar"), 112);
    /** The words beside the buttons of the search. */
    public static final Lower SEARCH_BUTTONS = new Lower(Menhir.id("menu/search_buttons"), 51);

    /** Where the game writes a title, from the top of the window. */
    public static final int TITLE_LINE = 6;

    // Every size is made of these ones
    private static final int LARGEST_SPACE = 256;
    private static final char FIRST_FORWARD = '\uE100';
    private static final char FIRST_BACKWARD = '\uE110';

    private PackFont() {
    }

    /**
     * The letters of the game, lower than the title.
     *
     * @param line
     *            the top of the capitals, from the top of the window
     */
    public record Lower(Identifier id, int line) {
    }

    /** The width of each letter which is only a space. */
    public static Map<String, Integer> getSpaces() {
        Map<String, Integer> spaces = new LinkedHashMap<>();
        for (int size = 1; size <= LARGEST_SPACE; size *= 2) {
            spaces.put(letter(FIRST_FORWARD, size), size);
            spaces.put(letter(FIRST_BACKWARD, size), -size);
        }
        return spaces;
    }

    /** Moves what comes next, to the left when it is negative. */
    static String space(int size) {
        StringBuilder letters = new StringBuilder();
        int left = Math.abs(size);
        for (int step = LARGEST_SPACE; step > 0; step /= 2)
            for (; left >= step; left -= step)
                letters.append(letter(size > 0 ? FIRST_FORWARD : FIRST_BACKWARD, step));
        return letters.toString();
    }

    private static String letter(char first, int size) {
        return String.valueOf((char) (first + Integer.numberOfTrailingZeros(size)));
    }
}
