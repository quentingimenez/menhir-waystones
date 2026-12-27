/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import java.util.Optional;

/** Names come from the players: nothing in them can be trusted. */
public final class WaystoneNames {
    public static final int MAX_LENGTH = 32;
    private static final int FORMATTING_CODE = '\u00a7';

    private WaystoneNames() {
    }

    /** The name without invisible characters, or nothing when none is left. */
    public static Optional<String> clean(String input) {
        StringBuilder name = new StringBuilder();
        boolean spaceBefore = false;
        for (int character : input.codePoints().toArray()) {
            if (Character.isWhitespace(character) || Character.isSpaceChar(character)) {
                spaceBefore = !name.isEmpty();
                continue;
            }
            if (!isVisible(character))
                continue;
            if (name.length() + (spaceBefore ? 1 : 0) + Character.charCount(character) > MAX_LENGTH)
                break;
            if (spaceBefore)
                name.append(' ');
            spaceBefore = false;
            name.appendCodePoint(character);
        }
        return name.isEmpty() ? Optional.empty() : Optional.of(name.toString());
    }

    private static boolean isVisible(int character) {
        return character != FORMATTING_CODE && switch (Character.getType(character)) {
            case Character.CONTROL, Character.FORMAT, Character.SURROGATE, Character.PRIVATE_USE,
                    Character.UNASSIGNED ->
                false;
            default -> true;
        };
    }
}
