/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntBinaryOperator;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PackIconTest {
    private static final int SIZE = 16;
    private static final int OUTLINE = 0xFF2A2A2A;

    private static BufferedImage read(PackIcon icon) throws IOException {
        String path = icon.getId().withPath(name -> "textures/item/" + name + ".png").getPath();
        try (InputStream file = PackIconTest.class.getResourceAsStream("/assets/menhir/" + path)) {
            assertNotNull(file, path);
            return ImageIO.read(file);
        }
    }

    // Nothing touches the edge of the slot
    @Test
    void everyIconHasRoomAround() throws IOException {
        for (PackIcon icon : PackIcon.values()) {
            BufferedImage image = read(icon);
            assertEquals(SIZE, image.getWidth(), icon.name());
            assertEquals(SIZE, image.getHeight(), icon.name());
            for (int i = 0; i < SIZE; i++)
                for (int pixel : new int[]{image.getRGB(i, 0), image.getRGB(i, SIZE - 1), image.getRGB(0, i),
                        image.getRGB(SIZE - 1, i)})
                    assertEquals(0, pixel >>> 24, icon.name());
        }
    }

    // They stand side by side: another colour is seen at once
    @Test
    void everyIconHasTheSameOutline() throws IOException {
        for (PackIcon icon : PackIcon.values()) {
            BufferedImage image = read(icon);
            IntBinaryOperator alpha = (x, y) -> image.getRGB(x, y) >>> 24;
            for (int y = 1; y < SIZE - 1; y++)
                for (int x = 1; x < SIZE - 1; x++) {
                    boolean outline = alpha.applyAsInt(x - 1, y) == 0 || alpha.applyAsInt(x + 1, y) == 0
                            || alpha.applyAsInt(x, y - 1) == 0 || alpha.applyAsInt(x, y + 1) == 0;
                    if (alpha.applyAsInt(x, y) != 0 && outline)
                        assertEquals(OUTLINE, image.getRGB(x, y), icon + " at " + x + ", " + y);
                }
        }
    }
}
