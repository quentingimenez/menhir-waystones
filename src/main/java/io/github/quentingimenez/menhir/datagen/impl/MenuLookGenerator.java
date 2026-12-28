/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.quentingimenez.menhir.gui.pack.PackFont;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.gui.pack.Picture;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;

/** The menus of the players who have the resource pack: fonts for the windows, and icons for the buttons. */
public class MenuLookGenerator implements DataProvider {
    private static final Identifier PLAIN_LETTERS = Identifier.withDefaultNamespace("font/ascii");
    // The space is not in their file
    private static final int SPACE = 4;
    // Letters stand on their line, and capitals are that high
    private static final int CAPITALS = 7;

    private final PackOutput.PathProvider fonts;
    private final PackOutput.PathProvider items;
    private final PackOutput.PathProvider models;
    private final PackOutput.PathProvider atlases;

    public MenuLookGenerator(FabricPackOutput output) {
        this.fonts = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "font");
        this.items = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items");
        this.models = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models");
        this.atlases = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "atlases");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        GameLetters letters = new GameLetters();
        Map<Path, JsonElement> files = new LinkedHashMap<>();
        files.put(fonts.json(PackFont.PICTURES), pictures());
        for (PackFont.Lower font : new PackFont.Lower[]{PackFont.SEARCH_BAR, PackFont.SEARCH_BUTTONS})
            files.put(fonts.json(font.id()), lowered(letters.getGrid(PLAIN_LETTERS), font.line()));

        files.put(items.json(PackIcon.NOTHING), parse("{\"model\": {\"type\": \"minecraft:empty\"}}"));
        for (PackIcon icon : PackIcon.values()) {
            Identifier model = icon.getId().withPrefix("item/");
            files.put(items.json(icon.getId()), parse("""
                    {"model": {"type": "minecraft:model", "model": "%s"}}""".formatted(model)));
            files.put(models.json(model), parse("""
                    {"parent": "minecraft:item/generated", "textures": {"layer0": "%s"}}""".formatted(model)));
        }

        ResultsModel results = new ResultsModel(letters);
        results.getItems().forEach((id, json) -> files.put(items.json(id), parse(json)));
        results.getModels().forEach((id, json) -> files.put(models.json(id), parse(json)));
        // The game adds these to its own
        files.put(atlases.json(Identifier.withDefaultNamespace("items")), parse(results.getAtlas()));

        return CompletableFuture.allOf(
                files.entrySet().stream().map(file -> DataProvider.saveStable(cache, file.getValue(), file.getKey()))
                        .toArray(CompletableFuture[]::new));
    }

    private static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    private static JsonElement pictures() {
        String spaces = PackFont.getSpaces().entrySet().stream()
                .map(space -> "\"%s\": %d".formatted(space.getKey(), space.getValue()))
                .collect(Collectors.joining(","));
        Stream<String> pictures = Stream.of(Picture.values()).map(picture -> """
                {"type": "bitmap", "file": "%s.png", "height": %d, "ascent": %d, "chars": ["%s"]}""".formatted(
                picture.getTexture(), picture.getHeight(), getAscent(picture.getTop()), picture.getLetter()));
        return parse("{\"providers\": [{\"type\": \"space\", \"advances\": {" + spaces + "}},"
                + pictures.collect(Collectors.joining(",")) + "]}");
    }

    private static JsonElement lowered(JsonObject letters, int line) {
        letters.addProperty("ascent", getAscent(line));
        JsonObject font = parse("""
                {"providers": [{"type": "space", "advances": {" ": %d}}]}""".formatted(SPACE)).getAsJsonObject();
        font.getAsJsonArray("providers").add(letters);
        return font;
    }

    // Counted from the line of the title
    private static int getAscent(int top) {
        return PackFont.TITLE_LINE + CAPITALS - top;
    }

    @Override
    public String getName() {
        return "Look of the menus";
    }
}
