/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.datagen.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.WaystoneModel;
import lol.sylvie.sswaystones.block.WaystoneModel.Part;
import lol.sylvie.sswaystones.block.WaystoneModel.Stone;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import lol.sylvie.sswaystones.item.PortableWaystoneItem;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * The items of the resource pack: small copies of the monuments of the world,
 * made of the same blocks.
 */
public class WaystoneItemModelGenerator implements DataProvider {
    // The tallest which stays inside a slot
    private static final double SIZE = 0.58;
    // Half of the height of a monument
    private static final double MIDDLE = 1.09;

    private static final Part FOOT = new Part(0.5f, 1);
    private static final Part CENTRE = new Part(1.5f, 1);

    private static final Identifier EYE = Waystones.id("item/ender_eye_corner");

    private final PackOutput.PathProvider items;
    private final PackOutput.PathProvider models;

    public WaystoneItemModelGenerator(FabricPackOutput output) {
        this.items = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items");
        this.models = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Map<Path, String> files = new LinkedHashMap<>();
        for (WaystoneStyle style : WaystoneStyle.values()) {
            files.put(items.json(style.getId()), item(getMonument(style)));
            if (style.isEngraved())
                files.put(models.json(getEngraving(style)), engraving(getEngraving(style)));
        }
        files.put(items.json(PortableWaystoneItem.ID), portable());
        // Leaning back, it is in the light like the top of the blocks
        files.put(models.json(EYE), """
                {"parent": "minecraft:item/ender_eye", "display": {"gui": {
                  "rotation": [-30, 0, 0], "translation": [4, -4, 8], "scale": [0.5, 0.57, 0.5]}}}""");

        return CompletableFuture.allOf(files.entrySet().stream()
                .map(file -> DataProvider.saveStable(cache, parse(file.getValue()), file.getKey()))
                .toArray(CompletableFuture[]::new));
    }

    private static JsonElement parse(String json) {
        return JsonParser.parseString(json);
    }

    private static Stream<String> getMonument(WaystoneStyle style) {
        Identifier centre = style.isEngraved() ? getEngraving(style) : getModel(style.getCentre());
        List<Stone> stones = WaystoneModel.getStones(style);
        return Stream.concat(Stream.of(part(getModel(style.getSlab()), FOOT), part(centre, CENTRE)),
                stones.stream().map(stone -> part(getModel(stone.block()), stone.part())));
    }

    private static Identifier getModel(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).withPrefix("block/");
    }

    private static Identifier getEngraving(WaystoneStyle style) {
        return Waystones.id("block/engraving/" + style.getSkin());
    }

    private static String engraving(Identifier name) {
        return """
                {"parent": "minecraft:block/cube", "textures": {
                  "north": "%1$s_north", "south": "%1$s_north", "east": "%1$s_east", "west": "%1$s_east",
                  "up": "%1$s_top", "down": "%1$s_top", "particle": "%1$s_north"}}""".formatted(name);
    }

    private static String item(Stream<String> parts) {
        return "{\"model\": {\"type\": \"minecraft:composite\", \"models\": [" + parts.collect(Collectors.joining(","))
                + "]}}";
    }

    // Models are scaled from their lowest corner
    private static String part(Identifier model, Part part) {
        double scale = SIZE * part.scale();
        double side = round(0.5 - scale / 2);
        double bottom = round(0.5 + SIZE * (part.y() - MIDDLE) - scale / 2);
        return """
                {"type": "minecraft:model", "model": "%s", "transformation": {
                  "translation": [%2$s, %3$s, %2$s], "scale": [%4$s, %4$s, %4$s],
                  "left_rotation": [0, 0, 0, 1], "right_rotation": [0, 0, 0, 1]}}""".formatted(model, side, bottom,
                round(scale));
    }

    private static double round(double value) {
        return Math.round(value * 10_000) / 10_000.0;
    }

    // A waystone, with an ender eye in the corner of the slot
    private static String portable() {
        String eye = """
                {"type": "minecraft:select", "property": "minecraft:display_context",
                  "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": "%s"}}],
                  "fallback": {"type": "minecraft:empty"}}""".formatted(EYE);
        return item(Stream.concat(getMonument(WaystoneStyle.STONE), Stream.of(eye)));
    }

    @Override
    public String getName() {
        return "Item models";
    }
}
