/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.config.Configuration;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Servers already have a file: its options keep their name and their meaning.
 */
public class ConfigGameTest {
    private static final String DEFAULTS = """
            {"xp_cost": 0, "cross_dimension_xp_cost": 1, "combat_cooldown": 0, "pve_combat": false,
             "waystone_limit": 0, "paranoid_teleport": true, "paranoid_teleport_unremovable_blocks": [],
             "remove_invalid_waystones": true, "random_name_language": "en_us", "village_structures": true}""";

    private interface Test {
        void run(Path file, Configuration configuration) throws IOException;
    }

    private static void withFile(GameTestHelper helper, String name, Test test) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(name);
        try {
            Files.deleteIfExists(file);
            test.run(file, new Configuration(name));
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        helper.succeed();
    }

    private static JsonElement json(Configuration configuration, Path file) throws IOException {
        configuration.save();
        return JsonParser.parseString(Files.readString(file));
    }

    @GameTest
    public void theDefaultsNeverMove(GameTestHelper helper) {
        withFile(helper, "defaults.json", (file, configuration) -> {
            configuration.load();
            helper.assertTrue(Files.exists(file), "No file to edit");
            helper.assertValueEqual(JsonParser.parseString(Files.readString(file)), JsonParser.parseString(DEFAULTS),
                    "file");
        });
    }

    @GameTest
    public void readsTheFileOfTheOriginalMod(GameTestHelper helper) {
        withFile(helper, "original.json", (file, configuration) -> {
            try (InputStream original = getClass().getResourceAsStream("/compatibility/original-1.3.2.json")) {
                Files.copy(Objects.requireNonNull(original), file);
            }
            configuration.load();
            helper.assertValueEqual(json(configuration, file), JsonParser.parseString(DEFAULTS), "file");
        });
    }

    @GameTest
    public void readsEveryOption(GameTestHelper helper) {
        withFile(helper, "every-option.json", (file, configuration) -> {
            String options = """
                    {"xp_cost": 1, "cross_dimension_xp_cost": 2, "combat_cooldown": 3, "pve_combat": true,
                     "waystone_limit": 4, "paranoid_teleport": false,
                     "paranoid_teleport_unremovable_blocks": ["minecraft:stone"], "remove_invalid_waystones": false,
                     "random_name_language": "fr_fr", "village_structures": false}""";
            Files.writeString(file, options);
            configuration.load();
            Configuration.Instance config = configuration.getInstance();
            helper.assertTrue(config.xpCost == 1 && config.crossDimensionXpCost == 2 && config.combatCooldown == 3
                    && config.waystoneLimit == 4, "Numbers");
            helper.assertTrue(config.pveCombat && !config.safeTeleport && !config.removeInvalidWaystones
                    && !config.injectVillageStructures, "Choices");
            helper.assertValueEqual(config.safeTeleportUnremovableBlocks, List.of("minecraft:stone"), "blocks");
            helper.assertValueEqual(config.randomGeneratedNameLanguage, "fr_fr", "language");
            helper.assertValueEqual(json(configuration, file), JsonParser.parseString(options), "file");
        });
    }

    @GameTest
    public void missingOptionsTakeTheirDefault(GameTestHelper helper) {
        withFile(helper, "missing.json", (file, configuration) -> {
            Files.writeString(file, "{\"xp_cost\": 3}");
            configuration.load();
            helper.assertValueEqual(configuration.getInstance().xpCost, 3, "price");
            helper.assertValueEqual(configuration.getInstance().crossDimensionXpCost, 1, "other price");
            helper.assertTrue(configuration.getInstance().safeTeleport, "Default lost");
            helper.assertTrue(Files.readString(file).contains("paranoid_teleport"), "The file does not show them");
        });
    }

    @GameTest
    public void anInvalidFileChangesNothing(GameTestHelper helper) {
        withFile(helper, "invalid.json", (file, configuration) -> {
            configuration.getInstance().xpCost = 7;
            for (String text : List.of("{\"xp_cost\": ", "{\"xp_cost\": \"many\"}", "")) {
                Files.writeString(file, text);
                configuration.load();
                helper.assertValueEqual(configuration.getInstance().xpCost, 7, "price after reading " + text);
                helper.assertValueEqual(Files.readString(file), text, "file, which can still be repaired");
            }
        });
    }

    @GameTest
    public void changingAnOptionWritesIt(GameTestHelper helper) {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("sswaystones.json");
        try {
            Fixtures.configured(config -> {
            }, () -> CommandGameTest.run(helper, "config set waystone_limit 12"));
            int written = JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("waystone_limit")
                    .getAsInt();
            helper.assertValueEqual(written, 12, "option in the file");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        } finally {
            Waystones.configuration.save();
        }
        helper.succeed();
    }
}
