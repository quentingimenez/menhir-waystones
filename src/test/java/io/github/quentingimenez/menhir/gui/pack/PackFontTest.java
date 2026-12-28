/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PackFontTest {
    @Test
    void anyDistanceIsMadeOfSpaces() {
        Map<String, Integer> spaces = PackFont.getSpaces();
        for (int distance = -600; distance <= 600; distance++) {
            int moved = PackFont.space(distance).codePoints().map(letter -> spaces.get(Character.toString(letter)))
                    .sum();
            assertEquals(distance, moved);
        }
    }
}
