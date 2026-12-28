/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Rectangle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The picture over the window of the search: where the game of the player draws each of its parts. */
class ResultsLookTest {
    private static final Path FILE = Path.of("src/main/generated/assets/menhir/items/menu/results.json");
    // The second slot of an anvil
    private static final int SLOT_X = 76;
    private static final int SLOT_Y = 47;
    private static final int SLOT = 16;
    // Horizon draws it over the title: no test sees it, because the game itself draws it under
    private static final Rectangle CROSS = new Rectangle(99, 45, 28, 21);
    private static final int LETTER = 8;

    private static List<JsonObject> parts;

    @BeforeAll
    static void readTheParts() throws IOException {
        JsonObject file = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
        parts = getParts(file.getAsJsonObject("model"));
    }

    private static List<JsonObject> getParts(JsonObject composite) {
        return list(composite.getAsJsonArray("models"));
    }

    private static List<JsonObject> list(JsonArray array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonElement::getAsJsonObject).toList();
    }

    private static float get(JsonObject part, String change, int axis) {
        return part.getAsJsonObject("transformation").getAsJsonArray(change).get(axis).getAsFloat();
    }

    private static Rectangle getPlace(JsonObject part) {
        float width = get(part, "scale", 0) * SLOT;
        float height = get(part, "scale", 1) * SLOT;
        return new Rectangle(Math.round(SLOT_X + get(part, "translation", 0) * SLOT),
                Math.round(SLOT_Y + SLOT - get(part, "translation", 1) * SLOT - height), Math.round(width),
                Math.round(height));
    }

    private static JsonObject getCoverOfTheCross() {
        return parts.stream().filter(part -> part.has("model") && part.get("model").getAsString().endsWith("/cover"))
                .filter(part -> getPlace(part).contains(CROSS)).findFirst()
                .orElseThrow(() -> new AssertionError("The cross of the anvil shows"));
    }

    @Test
    void theCrossOfTheAnvilIsHidden() {
        assertEquals(CROSS, getPlace(getCoverOfTheCross()));
    }

    @Test
    void theWayBackIsWrittenOverIt() {
        checkWayBack("Back", 108);
        checkWayBack("Retour", 97);
    }

    private static void checkWayBack(String word, int start) {
        JsonObject texts = parts.stream().filter(part -> part.has("cases") && part.get("index").getAsInt() == 0)
                .findFirst().orElseThrow();
        JsonObject written = list(texts.getAsJsonArray("cases")).stream()
                .filter(choice -> choice.get("when").getAsString().equals(word)).findFirst()
                .orElseThrow(() -> new AssertionError("Not written: " + word)).getAsJsonObject("model");

        List<JsonObject> letters = getParts(written);
        assertEquals(
                word.codePoints().mapToObj(letter -> "menhir:item/menu/letter/" + Integer.toHexString(letter)).toList(),
                letters.stream().map(letter -> letter.get("model").getAsString()).toList());
        assertEquals(new Rectangle(start, 51, LETTER, LETTER), getPlace(letters.getFirst()));
        for (JsonObject letter : letters) {
            assertEquals(51, getPlace(letter).y);
            assertTrue(get(letter, "translation", 2) > get(getCoverOfTheCross(), "translation", 2),
                    "Both at the same depth");
        }
    }
}
