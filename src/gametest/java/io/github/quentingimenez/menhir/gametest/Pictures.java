/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.IntPredicate;
import javax.imageio.ImageIO;

/** Finds the purple squares a game draws in place of what it does not have. */
final class Pictures {
    // The purple in the color of the texts of a menu
    private static final int LETTER = 0x3E003E;

    private Pictures() {
    }

    // More or less bright with the light and the mouse
    static boolean missesTexture(Path picture) {
        return hasPixel(picture, color -> {
            int red = color >> 16;
            int green = color >> 8 & 0xFF;
            int blue = color & 0xFF;
            return red > 100 && green < 12 && Math.abs(red - blue) < 12;
        });
    }

    static boolean missesLetter(Path picture) {
        return hasPixel(picture, color -> color == LETTER);
    }

    private static boolean hasPixel(Path picture, IntPredicate wanted) {
        try {
            BufferedImage image = ImageIO.read(picture.toFile());
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                    if (wanted.test(image.getRGB(x, y) & 0xFFFFFF))
                        return true;
            return false;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
