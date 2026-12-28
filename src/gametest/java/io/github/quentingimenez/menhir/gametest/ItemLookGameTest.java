/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import io.github.quentingimenez.menhir.gui.pack.PackFont;
import io.github.quentingimenez.menhir.gui.pack.PackIcon;
import io.github.quentingimenez.menhir.gui.pack.ResultsOverlay;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.item.WaystoneBlockItem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the players see in their inventories, with and without the resource pack
 * of the server.
 */
public class ItemLookGameTest {
    private static final List<Item> ITEMS = Stream
            .concat(ModItems.WAYSTONES.stream(), Stream.of(ModItems.PORTABLE_WAYSTONE)).toList();

    private static PacketContext player(GameTestHelper helper, boolean hasPack) {
        return player(Fixtures.survivor(helper), hasPack);
    }

    private static PacketContext player(ServerPlayer player, boolean hasPack) {
        Fixtures.setPack(player, hasPack);
        return player.connection.getPacketContext();
    }

    private static ItemStack shown(GameTestHelper helper, Item item, PacketContext context) {
        return PolymerItemUtils.getPolymerItemStack(new ItemStack(item), context, helper.getLevel().registryAccess());
    }

    private static Identifier id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    // The game names a head after its player
    @GameTest
    public void everyItemHasItsOwnName(GameTestHelper helper) {
        for (boolean hasPack : new boolean[]{false, true}) {
            PacketContext context = player(helper, hasPack);
            for (Item item : ITEMS)
                helper.assertValueEqual(shown(helper, item, context).getHoverName().getString(),
                        new ItemStack(item).getHoverName().getString(), "name of " + id(item) + ", pack " + hasPack);
        }
        helper.succeed();
    }

    @GameTest
    public void theResourcePackShowsTheRealShape(GameTestHelper helper) {
        PacketContext context = player(helper, true);
        for (Item item : ITEMS) {
            ItemStack shown = shown(helper, item, context);
            helper.assertValueEqual(shown.get(DataComponents.ITEM_MODEL), id(item), "model of " + id(item));
            helper.assertFalse(shown.has(DataComponents.PROFILE), "Useless texture: " + id(item));
            helper.assertFalse(shown.hasFoil(), "Shimmer over the shape: " + id(item));
        }
        helper.succeed();
    }

    // The model of a pack that the player does not have is a black and purple cube
    @GameTest
    public void withoutTheResourcePackEveryItemHasALookOfTheGame(GameTestHelper helper) {
        PacketContext context = player(helper, false);
        Set<Object> icons = new HashSet<>();
        for (Item item : ITEMS) {
            ItemStack shown = shown(helper, item, context);
            Item look = item == ModItems.PORTABLE_WAYSTONE ? Items.ENDER_EYE : Items.PLAYER_HEAD;
            helper.assertTrue(shown.is(look), "Look of " + id(item) + ": " + shown);
            helper.assertValueEqual(shown.get(DataComponents.ITEM_MODEL), id(look), "model of " + id(item));
            icons.add(shown.get(DataComponents.PROFILE));
        }
        helper.assertValueEqual(icons.size(), ITEMS.size(), "different icons");
        helper.assertTrue(shown(helper, ModItems.PORTABLE_WAYSTONE, context).hasFoil(), "Looks like an ender eye");
        helper.succeed();
    }

    // Geyser accepts a required pack for them, and draws every head like the one of a player
    @GameTest
    public void bedrockPlayersSeeTheCentreOfTheWaystone(GameTestHelper helper) {
        ServerPlayer player = Fixtures.survivor(helper);
        BedrockPlayers.add(player.getUUID());
        PacketContext context = player(player, true);
        for (WaystoneBlockItem item : ModItems.WAYSTONES) {
            ItemStack shown = shown(helper, item, context);
            helper.assertTrue(shown.is(item.getStyle().getCentre().asItem()), "Look of " + id(item) + ": " + shown);
            helper.assertValueEqual(shown.get(DataComponents.ITEM_MODEL), id(shown.getItem()), "model of " + id(item));
            helper.assertFalse(shown.has(DataComponents.PROFILE), "Useless texture: " + id(item));
            helper.assertValueEqual(shown.getHoverName().getString(), new ItemStack(item).getHoverName().getString(),
                    "name of " + id(item));
        }
        helper.assertTrue(shown(helper, ModItems.PORTABLE_WAYSTONE, context).is(Items.ENDER_EYE), "Portable waystone");
        helper.succeed();
    }

    @GameTest
    public void theResourcePackHoldsWhatIsShown(GameTestHelper helper) throws Exception {
        Path file = Files.createTempFile("menhir", ".zip");
        try {
            PolymerResourcePackUtils.getInstance().build(file);
            try (ZipFile zip = new ZipFile(file.toFile())) {
                Pack pack = new Pack(helper, zip);
                for (Item item : ITEMS)
                    pack.check("items", id(item));
                for (PackIcon icon : PackIcon.values())
                    pack.check("items", icon.getId());
                pack.check("items", PackIcon.NOTHING);
                pack.check("items", ResultsOverlay.ID);
                for (Identifier font : List.of(PackFont.PICTURES, PackFont.SEARCH_BAR.id(),
                        PackFont.SEARCH_BUTTONS.id()))
                    pack.check("font", font);
                pack.checkNothingIsUseless();
                checkCredits(helper, pack);
            }
        } finally {
            Files.delete(file);
        }
        helper.succeed();
    }

    // The engravings are the work of KawaMood
    private static void checkCredits(GameTestHelper helper, Pack pack) throws IOException {
        helper.assertTrue(pack.read("polymer-credits.txt").contains("(menhir)"), "Our name is missing");
        helper.assertTrue(pack.read("licenses/menhir/KawaMood.md").contains("CC BY-NC-SA 4.0"), "Wrong license");
    }

    /** Follows what each file refers to. */
    private static final class Pack {
        private final GameTestHelper helper;
        private final ZipFile zip;
        private final Set<String> checked = new HashSet<>();
        // The pictures cut out of a larger one, with this one
        private final Map<Identifier, Identifier> cut = new HashMap<>();
        private final Set<Identifier> cutUsed = new HashSet<>();

        Pack(GameTestHelper helper, ZipFile zip) throws IOException {
            this.helper = helper;
            this.zip = zip;
            for (JsonElement element : JsonParser.parseString(this.read("assets/minecraft/atlases/items.json"))
                    .getAsJsonObject().getAsJsonArray("sources")) {
                JsonObject source = element.getAsJsonObject();
                if (source.has("regions"))
                    for (JsonElement region : source.getAsJsonArray("regions"))
                        cut.put(Identifier.parse(region.getAsJsonObject().get("sprite").getAsString()),
                                Identifier.parse(source.get("resource").getAsString()));
            }
        }

        String read(String path) throws IOException {
            ZipEntry entry = zip.getEntry(path);
            return entry == null ? "" : new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
        }

        void checkNothingIsUseless() {
            List<String> ours = zip.stream().filter(entry -> !entry.isDirectory()).map(ZipEntry::getName)
                    .filter(path -> path.startsWith("assets/menhir/") && !checked.contains(path)).toList();
            helper.assertValueEqual(ours, List.of(), "useless files");
            helper.assertValueEqual(cutUsed, cut.keySet(), "pictures cut out of others");
        }

        // Reads a file of the pack or of the game, then all those it refers to
        void check(String folder, Identifier id) throws IOException {
            boolean isTexture = folder.equals("textures");
            if (isTexture && cut.containsKey(id)) {
                cutUsed.add(id);
                this.check(folder, cut.get(id));
                return;
            }
            String path = "assets/" + id.getNamespace() + "/" + folder + "/" + id.getPath()
                    + (isTexture ? ".png" : ".json");
            if (!checked.add(path))
                return;
            byte[] content;
            try (var stream = zip.getEntry(path) != null
                    ? zip.getInputStream(zip.getEntry(path))
                    : id.getNamespace().equals("minecraft")
                            ? ItemLookGameTest.class.getResourceAsStream("/" + path)
                            : null) {
                helper.assertTrue(stream != null, "Missing file: " + path);
                content = stream.readAllBytes();
            }
            if (!isTexture)
                this.checkReferences(JsonParser.parseString(new String(content, StandardCharsets.UTF_8)));
        }

        private void checkReferences(JsonElement json) throws IOException {
            if (json.isJsonArray()) {
                for (JsonElement element : json.getAsJsonArray())
                    this.checkReferences(element);
                return;
            }
            if (!json.isJsonObject())
                return;
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                JsonElement value = entry.getValue();
                boolean isText = value.isJsonPrimitive();
                if (isText && (entry.getKey().equals("model") || entry.getKey().equals("parent"))) {
                    // Drawn by the game itself
                    if (!value.getAsString().contains("builtin/"))
                        this.check("models", Identifier.parse(value.getAsString()));
                } else if (isText && entry.getKey().equals("file")) {
                    this.check("textures", Identifier.parse(value.getAsString().replace(".png", "")));
                } else if (entry.getKey().equals("textures")) {
                    for (JsonElement texture : value.getAsJsonObject().asMap().values()) {
                        if (texture.isJsonPrimitive() && !texture.getAsString().startsWith("#"))
                            this.check("textures", Identifier.parse(texture.getAsString()));
                    }
                } else {
                    this.checkReferences(value);
                }
            }
        }
    }
}
