/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import static lol.sylvie.sswaystones.gui.CompassPoint.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CompassPointTest {
    // In the game, X goes to the east and Z to the south
    @Test
    void followsTheAxesOfTheGame() {
        assertEquals(Optional.of(NORTH), towards(0, -10));
        assertEquals(Optional.of(EAST), towards(10, 0));
        assertEquals(Optional.of(SOUTH), towards(0, 10));
        assertEquals(Optional.of(WEST), towards(-10, 0));
        assertEquals(Optional.of(NORTH_EAST), towards(10, -10));
        assertEquals(Optional.of(SOUTH_EAST), towards(10, 10));
        assertEquals(Optional.of(SOUTH_WEST), towards(-10, 10));
        assertEquals(Optional.of(NORTH_WEST), towards(-10, -10));
    }

    @Test
    void eachOneCoversTheSameAngle() {
        List<CompassPoint> clockwise = List.of(NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST,
                NORTH_WEST);
        for (int degrees = 0; degrees < 360; degrees++) {
            double angle = Math.toRadians(degrees);
            CompassPoint expected = clockwise.get((int) ((degrees + 22.5) / 45) % 8);
            assertEquals(Optional.of(expected), towards(500 * Math.sin(angle), -500 * Math.cos(angle)),
                    degrees + " degrees");
        }
    }

    @Test
    void aboveOrBelowIsNoDirection() {
        assertEquals(Optional.empty(), towards(0, 0));
        assertEquals(Optional.empty(), towards(0.6, -0.6));
        assertEquals(Optional.of(EAST), towards(1, 0));
    }
}
