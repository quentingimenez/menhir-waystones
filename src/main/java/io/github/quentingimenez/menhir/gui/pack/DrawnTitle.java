/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * A title which puts pictures and words anywhere in its window. The places are counted from the left of the window.
 */
final class DrawnTitle {
    private static final int WHITE = 0xFFFFFF;

    private final MutableComponent title = Component.empty();
    // Where the game would write the next letter
    private int cursor;

    /**
     * @param start
     *            where the game writes the titles of this window
     */
    DrawnTitle(int start) {
        this.cursor = start;
    }

    DrawnTitle draw(Picture picture, int x) {
        this.append(picture.getLetter(), x, inFont(PackFont.PICTURES));
        // The game leaves one pixel after each letter
        this.cursor += picture.getWidth() + 1;
        return this;
    }

    DrawnTitle write(String words, int x, UnaryOperator<Style> style) {
        this.append(words, x, style);
        this.cursor += Letters.getWidth(words);
        return this;
    }

    Component build() {
        return title;
    }

    /** Ends with words whose width is unknown: they are only translated on their way to the player. */
    Component build(Component words, int x) {
        this.moveTo(x);
        return title.append(words);
    }

    // White leaves the pictures as they are
    private static UnaryOperator<Style> inFont(Identifier font) {
        return style -> style.withFont(new FontDescription.Resource(font)).withColor(WHITE);
    }

    private void append(String letters, int x, UnaryOperator<Style> style) {
        this.moveTo(x);
        title.append(Component.literal(letters).withStyle(style));
    }

    private void moveTo(int x) {
        if (x != cursor)
            title.append(Component.literal(PackFont.space(x - cursor)).withStyle(inFont(PackFont.PICTURES)));
        this.cursor = x;
    }
}
