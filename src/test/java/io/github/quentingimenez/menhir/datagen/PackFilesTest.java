/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.client.ClientBootstrap;
import net.minecraft.client.gui.font.providers.GlyphProviderDefinition;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The game of the player reads these files, and only tells its log about the ones it refuses. */
class PackFilesTest {
    private static final Path ASSETS = Path.of("src/main/generated/assets");
    private static final Codec<List<GlyphProviderDefinition.Conditional>> FONT = GlyphProviderDefinition.Conditional.CODEC
            .listOf().fieldOf("providers").codec();

    @BeforeAll
    static void startTheGame() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ClientBootstrap.bootstrap();
    }

    private static List<Path> list(String folder) throws IOException {
        try (Stream<Path> files = Files.walk(ASSETS)) {
            List<Path> found = files.filter(Files::isRegularFile)
                    .filter(file -> ASSETS.relativize(file).getName(1).toString().equals(folder)).toList();
            assertFalse(found.isEmpty(), folder);
            return found;
        }
    }

    private static void check(String folder, Codec<?> reader) throws IOException {
        for (Path file : list(folder))
            reader.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                    .getOrThrow(problem -> new AssertionError(file + ": " + problem));
    }

    @Test
    void theGameReadsTheFonts() throws IOException {
        check("font", FONT);
    }

    @Test
    void theGameReadsTheItems() throws IOException {
        check("items", ClientItem.CODEC);
    }

    @Test
    void theGameReadsTheCutPictures() throws IOException {
        check("atlases", SpriteSources.FILE_CODEC);
    }

    @Test
    void theGameReadsTheModels() throws IOException {
        for (Path file : list("models"))
            assertDoesNotThrow(() -> CuboidModel.fromStream(new StringReader(Files.readString(file))), file::toString);
    }
}
