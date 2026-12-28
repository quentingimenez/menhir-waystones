/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lol.sylvie.sswaystones.Waystones;
import net.fabricmc.loader.api.FabricLoader;

/** The options of the server, in a file and in the commands. */
public class Configuration {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Field> OPTIONS = findOptions();

    private final File file;
    private Instance instance = new Instance();

    public Configuration(String name) {
        this.file = FabricLoader.getInstance().getConfigDir().resolve(name).toFile();
    }

    public Instance getInstance() {
        return instance;
    }

    public void save() {
        try (FileWriter writer = new FileWriter(file)) {
            GSON.toJson(instance, writer);
        } catch (IOException exception) {
            Waystones.LOGGER.error("Could not save the configuration in {}", file, exception);
        }
    }

    /**
     * Also writes the options missing from the file, but never touches a file with a mistake in it: its owner can
     * still repair it.
     */
    public void load() {
        if (!file.exists() || this.read())
            this.save();
    }

    private boolean read() {
        try (FileReader reader = new FileReader(file)) {
            Instance loaded = GSON.fromJson(reader, Instance.class);
            if (loaded == null)
                return false;
            this.instance = loaded;
            return true;
        } catch (IOException | JsonParseException exception) {
            Waystones.LOGGER.warn("Could not read {}, its options are ignored", file, exception);
            return false;
        }
    }

    private static Map<String, Field> findOptions() {
        Map<String, Field> options = new LinkedHashMap<>();
        for (Field field : Instance.class.getFields())
            options.put(field.getAnnotation(SerializedName.class).value(), field);
        return Collections.unmodifiableMap(options);
    }

    /** The names of the options, as in the file. */
    public static Set<String> getOptions() {
        return OPTIONS.keySet();
    }

    /** The key of the text which explains an option. */
    public static String getDescriptionKey(String option) {
        return "config.sswaystones." + option;
    }

    public Object get(String option) {
        try {
            return OPTIONS.get(option).get(instance);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * Changes an option until the next start, unless it is saved.
     *
     * @throws NumberFormatException
     *             when the option is a number and the text is not
     */
    public void set(String option, String text) {
        Field field = OPTIONS.get(option);
        try {
            field.set(instance, parse(field.getType(), text));
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Object parse(Class<?> type, String text) {
        if (type == int.class)
            return Integer.parseInt(text);
        if (type == boolean.class)
            return Boolean.parseBoolean(text);
        if (type == List.class)
            return Arrays.stream(text.replaceAll("[\\[\\]\"]", "").split(",")).map(String::strip)
                    .filter(value -> !value.isEmpty()).toList();
        return text;
    }

    /** The options and their default values. */
    public static class Instance {
        @SerializedName("xp_cost")
        public int xpCost = 0;

        @SerializedName("cross_dimension_xp_cost")
        public int crossDimensionXpCost = 1;

        @SerializedName("combat_cooldown")
        public int combatCooldown = 0;

        @SerializedName("pve_combat")
        public boolean pveCombat = false;

        @SerializedName("waystone_limit")
        public int waystoneLimit = 0;

        @SerializedName("paranoid_teleport")
        public boolean safeTeleport = true;

        @SerializedName("paranoid_teleport_unremovable_blocks")
        public List<String> safeTeleportUnremovableBlocks = List.of();

        @SerializedName("remove_invalid_waystones")
        public boolean removeInvalidWaystones = true;

        @SerializedName("random_name_language")
        public String randomGeneratedNameLanguage = "en_us";

        @SerializedName("village_structures")
        public boolean injectVillageStructures = true;
    }
}
