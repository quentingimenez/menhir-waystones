/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.text.Normalizer;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class NameSearchTest {
    private static List<String> find(String written, String... names) {
        return Stream.of(names).filter(NameSearch.matching(written)).toList();
    }

    @Test
    void findsAPartOfTheName() {
        assertEquals(List.of("Port du nord", "Aéroport"), find("port", "Port du nord", "Mine", "Aéroport"));
        assertEquals(List.of(), find("ports", "Port du nord"));
    }

    @Test
    void capitalsAndAccentsDoNotCount() {
        assertEquals(List.of("Forêt"), find("FORET", "Forêt", "Ferme"));
        assertEquals(List.of("Foret"), find("forêt", "Foret"));
        assertEquals(List.of("Nœud", "NŒUD", "Noeud"), find("noeud", "Nœud", "NŒUD", "Noeud"));
        assertEquals(List.of("Lætitia"), find("LAE", "Lætitia"));
    }

    // The last letter is written in another way at the end of a word
    @Test
    void greekWordsAreFoundWhileTheyAreWritten() {
        assertEquals(List.of("ΟΔΟΣ ΝΟΤΟΣ", "οδος"), find("οδοσ", "ΟΔΟΣ ΝΟΤΟΣ", "οδος"));
        assertEquals(List.of("ΟΔΟΣ ΝΟΤΟΣ", "οδος"), find("ΟΔΟΣ", "ΟΔΟΣ ΝΟΤΟΣ", "οδος"));
    }

    // The same letter exists in one piece or in two
    @Test
    void bothWaysToWriteAnAccentAreTheSame() {
        String split = Normalizer.normalize("Étang", Normalizer.Form.NFD);
        assertEquals(List.of("Étang", split), find("étang", "Étang", split));
        assertEquals(List.of("Étang", split), find(split, "Étang", split));
    }

    @Test
    void theSpacesAroundDoNotCount() {
        assertEquals(List.of("Port du nord"), find("  du nord ", "Port du nord", "Nord"));
    }

    @Test
    void everythingIsFoundAtFirst() {
        assertEquals(List.of("A", "B"), find("", "A", "B"));
        assertEquals(List.of("A", "B"), find("   ", "A", "B"));
    }

    // The signs of a regular expression are only signs here
    @Test
    void signsHaveNoMeaning() {
        assertEquals(List.of("W-001 (nord)"), find("(", "W-001 (nord)", "Mine"));
        assertEquals(List.of(), find(".*", "Mine"));
    }

    @Test
    void aLongTextFindsNothing() {
        String longest = "a".repeat(50);
        assertEquals(List.of(longest), find(longest, longest));
        assertEquals(List.of(), find(longest + "a", longest + "a"));
    }

    // Sorting that many accents takes minutes
    @Test
    void aHugeTextIsRefusedAtOnce() {
        String accents = "\u0301\u0316".repeat(100_000);
        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> assertEquals(List.of(), find(accents, "Mine")));
    }

    @Test
    void anyPartOfAnyNameFindsIt() {
        Random random = new Random(26);
        for (int i = 0; i < 20_000; i++) {
            String name = random.ints(1 + random.nextInt(32), 32, 0x2000).filter(Character::isDefined)
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
            int start = random.nextInt(name.length() + 1);
            String part = name.substring(start, start + random.nextInt(name.length() - start + 1));
            assertEquals(List.of(name), find(part, name), () -> "'" + part + "' in '" + name + "'");
            assertEquals(List.of(name), find(Normalizer.normalize(name, Normalizer.Form.NFC), name));
            String capitals = part.toUpperCase(Locale.ROOT);
            if (capitals.toLowerCase(Locale.ROOT).equals(part))
                assertEquals(List.of(name), find(capitals, name), () -> "'" + capitals + "' in '" + name + "'");
        }
    }
}
