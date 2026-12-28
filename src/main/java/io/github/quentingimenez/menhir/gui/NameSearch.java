/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import java.text.Normalizer;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.world.inventory.AnvilMenu;

/** Finds waystones by a part of their names. */
public final class NameSearch {
    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");

    private NameSearch() {
    }

    public static List<WaystoneRecord> find(List<WaystoneRecord> waystones, String written) {
        Predicate<String> matches = matching(written);
        return waystones.stream().filter(waystone -> matches.test(waystone.getWaystoneName())).toList();
    }

    /** Capitals, accents and the spaces around do not count. */
    static Predicate<String> matching(String written) {
        // The game lets nobody write more: only a modified one sends it, to keep the server busy
        if (written.length() > AnvilMenu.MAX_NAME_LENGTH)
            return name -> false;
        String wanted = simplify(written.strip());
        return name -> simplify(name).contains(wanted);
    }

    // Letter by letter: some have two small forms, according to their place in the word
    private static String simplify(String text) {
        return ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").codePoints()
                .map(letter -> Character.toLowerCase(Character.toUpperCase(letter)))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString()
                .replace("œ", "oe").replace("æ", "ae");
    }
}
