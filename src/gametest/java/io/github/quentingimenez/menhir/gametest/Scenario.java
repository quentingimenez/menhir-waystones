/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

/** What a client plays, chosen with -Pscenarios. */
enum Scenario {
    MINING,
    LOOK,
    README;

    private static final List<String> CHOSEN = List.of(System.getProperty("menhir.scenarios", "").split(","));

    /** Plays it if it is chosen. Gradle reads the file: a game which stops too early has not passed. */
    void play(Runnable scenario) {
        String name = name().toLowerCase(Locale.ROOT);
        if (!CHOSEN.contains(name))
            return;
        scenario.run();
        try {
            Files.writeString(Path.of("passed.txt"), name + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
