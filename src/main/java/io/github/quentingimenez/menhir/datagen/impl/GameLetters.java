/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;

/** Where the letters of the game are in its files. We point at them: they are not ours to copy. */
public final class GameLetters {
    private static final String FONT = "/assets/minecraft/font/include/default.json";
    private static final int USUAL_HEIGHT = 8;

    private final JsonArray grids;
    private final Map<Identifier, BufferedImage> images = new HashMap<>();

    public GameLetters() {
        try (InputStream font = GameLetters.class.getResourceAsStream(FONT)) {
            this.grids = JsonParser.parseReader(new InputStreamReader(font, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("providers");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * One letter of a file which holds a grid of them.
     *
     * @param cellWidth
     *            the room of the letter in the file, in pixels
     * @param ascent
     *            the room above the line where the letters stand
     * @param width
     *            up to where the next letter starts
     */
    public record Letter(Identifier texture, int column, int row, int columns, int rows, int cellWidth, int cellHeight,
            int ascent, int width) {
    }

    public Letter find(int letter) {
        for (JsonElement element : grids) {
            JsonObject grid = element.getAsJsonObject();
            JsonArray lines = grid.getAsJsonArray("chars");
            for (int row = 0; row < lines.size(); row++) {
                int[] line = lines.get(row).getAsString().codePoints().toArray();
                for (int column = 0; column < line.length; column++)
                    if (line[column] == letter)
                        return this.read(grid, column, row, line.length, lines.size());
            }
        }
        throw new IllegalArgumentException("Not in the font of the game: " + Character.toString(letter));
    }

    /** The grid which holds the plain letters, as the game describes it. */
    public JsonObject getGrid(Identifier texture) {
        for (JsonElement grid : grids)
            if (getTexture(grid.getAsJsonObject()).equals(texture))
                return grid.getAsJsonObject().deepCopy();
        throw new IllegalArgumentException("Not in the font of the game: " + texture);
    }

    private static Identifier getTexture(JsonObject grid) {
        return Identifier.parse(grid.get("file").getAsString()).withPath(path -> path.replace(".png", ""));
    }

    private Letter read(JsonObject grid, int column, int row, int columns, int rows) {
        Identifier texture = getTexture(grid);
        BufferedImage image = images.computeIfAbsent(texture, GameLetters::readImage);
        int cellWidth = image.getWidth() / columns;
        int cellHeight = image.getHeight() / rows;
        int height = grid.has("height") ? grid.get("height").getAsInt() : USUAL_HEIGHT;
        if (height != cellHeight)
            throw new IllegalStateException("Letters drawn in another size: " + texture);
        return new Letter(texture, column, row, columns, rows, cellWidth, cellHeight, grid.get("ascent").getAsInt(),
                getInk(image.getSubimage(column * cellWidth, row * cellHeight, cellWidth, cellHeight)) + 1);
    }

    private static BufferedImage readImage(Identifier texture) {
        try (InputStream file = GameLetters.class
                .getResourceAsStream("/assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png")) {
            return ImageIO.read(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    // Up to the last column which is not empty
    private static int getInk(BufferedImage letter) {
        for (int x = letter.getWidth() - 1; x >= 0; x--)
            for (int y = 0; y < letter.getHeight(); y++)
                if (letter.getRGB(x, y) >>> 24 != 0)
                    return x + 1;
        return 0;
    }
}
