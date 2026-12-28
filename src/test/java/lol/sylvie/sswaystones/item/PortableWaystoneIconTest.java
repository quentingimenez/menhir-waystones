/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PortableWaystoneIconTest {
    private static final Path ICON = Path
            .of("src/main/resources/assets/sswaystones/textures/item/portable_waystone.png");

    // Like most items of the game: a full icon touches the edges of the slot
    @Test
    void leavesTwoPixelsAround() throws IOException {
        BufferedImage icon = ImageIO.read(ICON.toFile());
        assertEquals(List.of(16, 16), List.of(icon.getWidth(), icon.getHeight()));
        List<String> outside = new ArrayList<>();
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                if (icon.getRGB(x, y) >>> 24 != 0 && (Math.min(x, y) < 2 || Math.max(x, y) > 13))
                    outside.add(x + "," + y);
        assertEquals(List.of(), outside);
    }
}
