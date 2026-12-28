/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

/** How wide the letters of the game are. A server does not have its fonts. */
public final class Letters {
    private Letters() {
    }

    /** Up to where the next letter starts. */
    public static int getWidth(String text) {
        return text.codePoints().map(Letters::getWidth).sum();
    }

    private static int getWidth(int letter) {
        return switch (letter) {
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l' -> 3;
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}', 'Î', 'Ï', 'î', 'ï' -> 4;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> 6;
        };
    }
}
