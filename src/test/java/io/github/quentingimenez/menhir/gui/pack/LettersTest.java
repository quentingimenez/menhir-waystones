/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import static org.junit.jupiter.api.Assertions.*;

import io.github.quentingimenez.menhir.datagen.impl.GameLetters;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class LettersTest {
    // A server only has our table
    @Test
    void theTableIsTheFontOfTheGame() {
        GameLetters game = new GameLetters();
        String accents = "ÀÂÇÈÉÊËÎÏÔÙÛàâçèéêëîïôùû";
        Stream.concat(IntStream.rangeClosed('!', '~').mapToObj(Character::toString),
                accents.codePoints().mapToObj(Character::toString))
                .forEach(letter -> assertEquals(game.find(letter.codePointAt(0)).width(), Letters.getWidth(letter),
                        letter));
    }

    @Test
    void everyLetterCounts() {
        assertEquals(6 + 4 + 2, Letters.getWidth("A i"));
        assertEquals(0, Letters.getWidth(""));
    }
}
