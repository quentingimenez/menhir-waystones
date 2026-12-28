/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.lang;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.SortOrder;
import org.junit.jupiter.api.Test;

class TranslationsTest {
    private static final Path LANG = Path.of("src/main/resources/data/sswaystones/lang");
    private static final Path NAMES = Path.of("src/main/resources/assets/sswaystones/lang");
    private static final Pattern KEY = Pattern
            .compile("\"((?:gui|error|message|command|config)\\.sswaystones\\.[a-z_.]+[a-z])\"");

    private static Map<String, String> read(String language) throws IOException {
        return new Gson().fromJson(Files.readString(LANG.resolve(language + ".json")), new TypeToken<>() {
        });
    }

    private static long arguments(String text) {
        return Pattern.compile("%s").matcher(text).results().count();
    }

    @Test
    void frenchIsComplete() throws IOException {
        Map<String, String> english = read("en_us");
        Map<String, String> french = read("fr_fr");
        assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(french.keySet()));
        english.forEach((key, text) -> assertEquals(arguments(text), arguments(french.get(key)), key));
    }

    @Test
    void everyKeyUsedByTheCodeExists() throws IOException {
        Set<String> english = read("en_us").keySet();
        Set<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher matcher = KEY.matcher(Files.readString(file));
                while (matcher.find())
                    if (!english.contains(matcher.group(1)))
                        missing.add(matcher.group(1));
            }
        }
        assertEquals(Set.of(), missing);
    }

    // Built from names, so not found by the test above
    @Test
    void everyChoiceOptionBlockAndItemHasAText() throws IOException {
        Set<String> english = read("en_us").keySet();
        List<String> keys = new ArrayList<>(List.of("itemGroup.sswaystones.item_group",
                "item.sswaystones.portable_waystone", "block.sswaystones.waystone"));
        for (AccessMode mode : AccessMode.values())
            keys.addAll(List.of(mode.translationKey(), mode.descriptionKey(), mode.breakingKey()));
        for (SortOrder order : SortOrder.values())
            keys.add(order.translationKey());
        for (String option : Configuration.getOptions())
            keys.add(Configuration.getDescriptionKey(option));
        for (String style : List.of("deepslate_bricks", "tuff_bricks", "mud_bricks", "resin_bricks", "sandstone",
                "red_sandstone", "prismarine", "nether_bricks", "red_nether_bricks", "polished_blackstone_bricks",
                "end_stone_bricks", "andesite", "copper_block", "quartz_block"))
            keys.add("block.sswaystones." + style + "_waystone");
        keys.removeAll(english);
        assertEquals(List.of(), keys);
    }

    @Test
    void generatedNamesFitTheLimit() throws IOException {
        List<String> first = Files.readAllLines(NAMES.resolve("fr_fr/name_first.txt"), StandardCharsets.UTF_8);
        List<String> last = Files.readAllLines(NAMES.resolve("fr_fr/name_last.txt"), StandardCharsets.UTF_8);
        assertTrue(first.size() >= 15 && last.size() >= 15);
        for (String start : first)
            for (String end : last) {
                assertTrue(end.startsWith(" "), end);
                assertTrue((start + end).length() <= 32, start + end);
            }
    }
}
