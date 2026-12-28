/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import lol.sylvie.sswaystones.Waystones;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

/** Makes up a name for the new waystones, in the language of the configuration. */
public final class NameGenerator {
    private static final String MISSING_FILE = "MISSINGNO";
    private static final String UPSIDE_DOWN = "en_ud";

    // Read again when the language changes
    private static @Nullable Words words = null;

    private NameGenerator() {
    }

    private record Words(String language, List<String> first, List<String> last) {
        static Words read(String language) {
            return new Words(language, readLines(language, "name_first.txt"), readLines(language, "name_last.txt"));
        }
    }

    public static String generateName() {
        String language = Waystones.config().randomGeneratedNameLanguage;
        if (words == null || !words.language.equals(language))
            words = Words.read(language);

        String name = pick(words.first) + pick(words.last);
        return language.equals(UPSIDE_DOWN) ? name : StringUtils.capitalize(name);
    }

    private static String pick(List<String> choices) {
        return choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
    }

    private static List<String> readLines(String language, String file) {
        String path = "/assets/sswaystones/lang/" + language + "/" + file;
        try (InputStream stream = NameGenerator.class.getResourceAsStream(path)) {
            if (stream != null)
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException exception) {
            Waystones.LOGGER.warn("Could not read {}", path, exception);
        }
        return List.of(MISSING_FILE);
    }
}
