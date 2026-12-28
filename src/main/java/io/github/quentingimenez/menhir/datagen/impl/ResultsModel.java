/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen.impl;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import io.github.quentingimenez.menhir.Menhir;
import io.github.quentingimenez.menhir.datagen.impl.GameLetters.Letter;
import io.github.quentingimenez.menhir.gui.pack.PackFont;
import io.github.quentingimenez.menhir.gui.pack.ResultsOverlay;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;

/**
 * The model of {@link ResultsOverlay}: flat pictures all around its slot, which hide or show themselves according to
 * the data of the item. The places are counted from the corner of the window.
 */
final class ResultsModel {
    private static final List<String> LANGUAGES = List.of("en_us", "fr_fr");
    private static final String NOTHING = "{\"type\": \"minecraft:empty\"}";
    private static final int TEXT_COLOR = 0x404040;
    private static final int CAPITALS = 7;
    private static final int SPACE = 4;
    private static final int PIXELS = 16;

    // The slot of the item
    private static final int SLOT_X = 76;
    private static final int SLOT_Y = 47;
    // Where the number of results ends, and the word beside the button which goes back
    private static final int RESULTS_END = 168;
    private static final int BACK_END = 131;
    // A pixel, for the words to be in front of what they are written on
    private static final int FRONT = 1;
    // The rows of the inventory, then the one of the hotbar
    private static final int[] ROWS = {83, 101, 119, 141};
    private static final int COLUMNS = 9;

    private static final Identifier FLAT = model("flat");
    private static final Identifier FAVORITE = model("favorite");
    private static final Identifier COVER = model("cover");

    private final GameLetters letters;
    // In order, for the files to always be the same
    private final Map<Integer, Letter> used = new TreeMap<>();
    private final Map<Identifier, String> items = new LinkedHashMap<>();

    ResultsModel(GameLetters letters) {
        this.letters = letters;
        List<String> parts = new ArrayList<>();
        // The game writes "Inventory" there, after the title
        parts.add(flat(COVER, 7, 70, 162, 12));
        // Horizon empties the last slot of an anvil, then draws a cross over the title. The game draws it under
        parts.add(flat(COVER, 99, 45, 28, 21));
        for (int i = 0; i < ROWS.length * COLUMNS; i++)
            parts.add("""
                    {"type": "minecraft:condition", "property": "minecraft:custom_model_data", "index": %d,
                      "on_true": %s, "on_false": %s}""".formatted(i,
                    flat(FAVORITE, 7 + i % COLUMNS * 18, ROWS[i / COLUMNS], 18, 18), NOTHING));
        parts.add(select(0, readWords(List.of(ResultsOverlay.BACK)).map(
                word -> choice(word, composite(this.write(word, BACK_END, PackFont.SEARCH_BUTTONS.line()).stream()))),
                ""));
        parts.add(select(1, readWords(ResultsOverlay.WORDS).map(word -> choice(word, this.count(word))), ""));
        items.put(ResultsOverlay.ID,
                "{\"oversized_in_gui\": true, \"model\": %s}".formatted(composite(parts.stream())));
    }

    Map<Identifier, String> getItems() {
        return items;
    }

    Map<Identifier, String> getModels() {
        Map<Identifier, String> models = new LinkedHashMap<>();
        models.put(FLAT, """
                {"gui_light": "front", "textures": {"particle": "#face"}, "elements": [{
                  "from": [0, 0, 8], "to": [16, 16, 8],
                  "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#face", "tintindex": 0}}}]}""");
        for (Identifier picture : List.of(FAVORITE, COVER))
            models.put(picture, face(picture));
        used.keySet().forEach(letter -> models.put(getModel(letter), face(getSprite(letter))));
        return models;
    }

    /** Cuts the letters out of the files of the game. */
    String getAtlas() {
        Map<Identifier, List<String>> regions = new TreeMap<>();
        Map<Identifier, Letter> grids = new TreeMap<>();
        used.forEach((code, letter) -> {
            grids.put(letter.texture(), letter);
            regions.computeIfAbsent(letter.texture(), texture -> new ArrayList<>()).add("""
                    {"sprite": "%s", "x": %d, "y": %d, "width": 1, "height": 1}""".formatted(getSprite(code),
                    letter.column(), letter.row()));
        });
        return "{\"sources\": ["
                + grids.values().stream()
                        .map(grid -> """
                                {"type": "minecraft:unstitch", "resource": "%s", "divisor_x": %d, "divisor_y": %d, "regions": [%s]}"""
                                .formatted(grid.texture(), grid.columns(), grid.rows(),
                                        String.join(",", regions.get(grid.texture()))))
                        .collect(Collectors.joining(","))
                + "]}";
    }

    // The word at the right of the window, and up to three digits before
    private String count(String word) {
        List<String> parts = this.write(word, RESULTS_END, PackFont.TITLE_LINE);
        int end = RESULTS_END - this.getWidth(word) - SPACE;
        for (int i = 1; i <= ResultsOverlay.MOST_DIGITS; i++)
            parts.add(select(1 + i,
                    IntStream.rangeClosed('0', '9')
                            .mapToObj(digit -> choice(Character.toString(digit), this.letter(digit, ""))),
                    this.at('0', end - i * this.use('0').width(), PackFont.TITLE_LINE)));
        return composite(parts.stream());
    }

    private List<String> write(String word, int end, int line) {
        List<String> parts = new ArrayList<>();
        int x = end - this.getWidth(word);
        for (int letter : word.codePoints().toArray()) {
            parts.add(this.letter(letter, this.at(letter, x, line)));
            x += this.use(letter).width();
        }
        return parts;
    }

    private int getWidth(String word) {
        return word.codePoints().map(letter -> this.use(letter).width()).sum();
    }

    private Letter use(int letter) {
        return used.computeIfAbsent(letter, letters::find);
    }

    private String letter(int letter, String place) {
        this.use(letter);
        return """
                {"type": "minecraft:model", "model": "%s",
                  "tints": [{"type": "minecraft:constant", "value": %d}]%s}""".formatted(getModel(letter), TEXT_COLOR,
                place);
    }

    private String at(int letter, int x, int line) {
        Letter used = this.use(letter);
        return ", \"transformation\": "
                + place(x, line + CAPITALS - used.ascent(), FRONT, used.cellWidth(), used.cellHeight());
    }

    private static String composite(Stream<String> parts) {
        return "{\"type\": \"minecraft:composite\", \"models\": [" + parts.collect(Collectors.joining(",")) + "]}";
    }

    private static String select(int text, Stream<String> choices, String place) {
        return """
                {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": %d, "cases": [%s],
                  "fallback": %s%s}""".formatted(text, choices.collect(Collectors.joining(",")), NOTHING, place);
    }

    private static String choice(String when, String model) {
        return "{\"when\": \"%s\", \"model\": %s}".formatted(when, model);
    }

    private static String flat(Identifier model, int x, int y, int width, int height) {
        return "{\"type\": \"minecraft:model\", \"model\": \"%s\", \"transformation\": %s}".formatted(model,
                place(x, y, 0, width, height));
    }

    // A flat picture is as large as a slot, and scaled from its lower left corner
    private static String place(int x, int y, int front, int width, int height) {
        return """
                {"translation": [%s, %s, %s], "scale": [%s, %s, 1],
                  "left_rotation": [0, 0, 0, 1], "right_rotation": [0, 0, 0, 1]}""".formatted(inSlots(x - SLOT_X),
                inSlots(SLOT_Y + PIXELS - y - height), inSlots(front), inSlots(width), inSlots(height));
    }

    private static double inSlots(int pixels) {
        return pixels / (double) PIXELS;
    }

    private static String face(Identifier texture) {
        return "{\"parent\": \"%s\", \"textures\": {\"face\": \"%s\"}}".formatted(FLAT, texture);
    }

    private static Identifier model(String name) {
        return Menhir.id("item/menu/" + name);
    }

    private static Identifier getModel(int letter) {
        return model("letter/" + Integer.toHexString(letter));
    }

    private static Identifier getSprite(int letter) {
        return Menhir.id("letter/" + Integer.toHexString(letter));
    }

    // Some are the same in both languages
    private static Stream<String> readWords(List<String> keys) {
        return LANGUAGES.stream().map(ResultsModel::readTexts)
                .flatMap(texts -> keys.stream().map(key -> texts.get(key).getAsString())).distinct();
    }

    private static JsonObject readTexts(String language) {
        try (var file = new InputStreamReader(
                Objects.requireNonNull(
                        ResultsModel.class.getResourceAsStream("/data/menhir/lang/" + language + ".json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(file, JsonObject.class);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
