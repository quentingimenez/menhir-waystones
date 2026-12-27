/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class WaystoneNamesTest {
    @Test
    void keepsNormalNames() {
        for (String name : new String[]{"Base", "Mine de fer n°2", "L'île d'Élo", "鉄の鉱山", "Tour \ud83d\ude80"})
            assertEquals(Optional.of(name), WaystoneNames.clean(name));
    }

    @Test
    void removesWhatCannotBeSeen() {
        assertEquals(Optional.of("cRed"), WaystoneNames.clean("\u00a7cRed\u0000\u0007"));
        assertEquals(Optional.of("abc"), WaystoneNames.clean("a\u202eb\u200bc"));
        assertEquals(Optional.of("a b"), WaystoneNames.clean("  a \n\t\u00a0 b  "));
        assertEquals(Optional.of("x"), WaystoneNames.clean("\ud83dx"));
    }

    @Test
    void nothingLeftIsNoName() {
        for (String name : new String[]{"", "   ", "\u00a7", "\u200b\u202e", "\n"})
            assertEquals(Optional.empty(), WaystoneNames.clean(name));
    }

    @Test
    void cutsLongNamesWithoutBreakingACharacter() {
        assertEquals("a".repeat(32), WaystoneNames.clean("a".repeat(40)).orElseThrow());
        assertEquals("a".repeat(31), WaystoneNames.clean("a".repeat(31) + "\ud83d\ude80").orElseThrow());
        assertEquals("a".repeat(31), WaystoneNames.clean("a".repeat(31) + " b").orElseThrow());
    }

    @Test
    void anyInputGivesACleanName() {
        Random random = new Random(42);
        int[] special = {' ', '\n', 0, 0xa7, 0x200b, 0x202e, 0xd83d, 0xde80, 0x1f680, 0xa0, 'a', 0xe000};
        for (int run = 0; run < 20_000; run++) {
            StringBuilder input = new StringBuilder();
            for (int i = random.nextInt(60); i > 0; i--)
                input.appendCodePoint(random.nextBoolean()
                        ? special[random.nextInt(special.length)]
                        : random.nextInt(Character.MAX_CODE_POINT + 1));
            Optional<String> result = WaystoneNames.clean(input.toString());
            if (result.isEmpty())
                continue;
            String name = result.get();
            assertTrue(!name.isEmpty() && name.length() <= WaystoneNames.MAX_LENGTH, "length of " + name);
            assertEquals(name, name.strip());
            assertFalse(name.contains("\u00a7") || name.contains("  "), name);
            assertTrue(
                    name.codePoints().noneMatch(c -> Character.isISOControl(c)
                            || Character.getType(c) == Character.SURROGATE || Character.getType(c) == Character.FORMAT),
                    name);
            assertEquals(result, WaystoneNames.clean(name), "Cleaning twice changes nothing");
        }
    }
}
