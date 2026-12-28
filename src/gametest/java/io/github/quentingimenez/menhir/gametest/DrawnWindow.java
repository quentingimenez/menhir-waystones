/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.quentingimenez.menhir.datagen.impl.GameLetters;
import io.github.quentingimenez.menhir.gui.pack.PackFont;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/** Reads a title like the game does, from the files of the pack: what is drawn, and where in the window. */
final class DrawnWindow {
    // Where the letters of a title stand
    private static final int LINE = 13;
    private static final int SPACE = 4;

    private final List<Piece> pieces = new ArrayList<>();
    private final GameLetters letters = new GameLetters();
    private int x;
    // Null after a picture
    private @Nullable Identifier lastWords;

    /** A picture or some words, with their upper left corner. */
    record Piece(String content, int x, int y) {
    }

    private DrawnWindow(int start) {
        this.x = start;
    }

    /**
     * @param start
     *            where the game writes the titles of this window
     */
    static List<Piece> read(Component title, int start) {
        DrawnWindow window = new DrawnWindow(start);
        title.visitWithoutResult((style, text) -> {
            window.add(((FontDescription.Resource) style.getFont()).id(), text);
            return Optional.empty();
        }, Style.EMPTY);
        return window.pieces;
    }

    private void add(Identifier font, String text) {
        if (font.equals(PackFont.PICTURES)) {
            JsonArray providers = readFont(font);
            text.chars().forEach(letter -> this.draw(providers, Character.toString(letter)));
            this.lastWords = null;
            return;
        }
        int ascent = font.getNamespace().equals("minecraft")
                ? 7
                : readFont(font).get(1).getAsJsonObject().get("ascent").getAsInt();
        // A name inside a translation comes apart
        Piece start = font.equals(lastWords) ? pieces.removeLast() : new Piece("", x, LINE - ascent);
        pieces.add(new Piece(start.content() + text, start.x(), start.y()));
        this.lastWords = font;
        this.x += text.codePoints().map(letter -> letter == ' ' ? SPACE : letters.find(letter).width()).sum();
    }

    private void draw(JsonArray providers, String letter) {
        for (JsonElement element : providers) {
            JsonObject provider = element.getAsJsonObject();
            if (provider.has("advances") && provider.getAsJsonObject("advances").has(letter)) {
                this.x += provider.getAsJsonObject("advances").get(letter).getAsInt();
                return;
            }
            if (provider.has("chars") && provider.getAsJsonArray("chars").get(0).getAsString().equals(letter)) {
                Identifier file = Identifier.parse(provider.get("file").getAsString());
                pieces.add(new Piece(file.getPath().replace(".png", ""), x, LINE - provider.get("ascent").getAsInt()));
                this.x += getInk(file, provider.get("height").getAsInt()) + 1;
                return;
            }
        }
        throw new AssertionError("Not in the font: " + letter.codePointAt(0));
    }

    private static JsonArray readFont(Identifier font) {
        try (InputStreamReader file = new InputStreamReader(open(font.withPath(path -> "font/" + path + ".json")),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(file).getAsJsonObject().getAsJsonArray("providers");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    // The game counts up to the last column which is not empty
    private static int getInk(Identifier texture, int height) {
        try (InputStream file = open(texture.withPrefix("textures/"))) {
            BufferedImage image = ImageIO.read(file);
            if (image.getHeight() != height)
                throw new AssertionError("Drawn in another size: " + texture);
            for (int column = image.getWidth() - 1; column >= 0; column--)
                for (int row = 0; row < height; row++)
                    if (image.getRGB(column, row) >>> 24 != 0)
                        return column + 1;
            throw new AssertionError("Empty: " + texture);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static InputStream open(Identifier file) {
        return DrawnWindow.class.getResourceAsStream("/assets/" + file.getNamespace() + "/" + file.getPath());
    }
}
