/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import lol.sylvie.sswaystones.item.ModItems;
import lol.sylvie.sswaystones.item.WaystoneBlockItem;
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
        PolymerCommonUtils.setHasResourcePack(player.connection, PolymerResourcePackUtils.getMainUuid(), hasPack);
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
    public void theResourcePackHoldsWhatTheItemsNeed(GameTestHelper helper) throws Exception {
        Path file = Files.createTempFile("sswaystones", ".zip");
        try {
            PolymerResourcePackUtils.getInstance().build(file);
            try (ZipFile pack = new ZipFile(file.toFile())) {
                Set<String> checked = new HashSet<>();
                for (Item item : ITEMS)
                    check(helper, pack, "items", id(item), checked);
                List<String> ours = pack.stream().filter(entry -> !entry.isDirectory()).map(ZipEntry::getName)
                        .filter(path -> path.startsWith("assets/sswaystones/")).toList();
                helper.assertTrue(checked.containsAll(ours), "Useless files among " + ours);
                checkCredits(helper, pack);
            }
        } finally {
            Files.delete(file);
        }
        helper.succeed();
    }

    // The engravings are the work of KawaMood
    private static void checkCredits(GameTestHelper helper, ZipFile pack) throws IOException {
        helper.assertTrue(read(pack, "polymer-credits.txt").contains("(sswaystones)"), "Our name is missing");
        helper.assertTrue(read(pack, "licenses/sswaystones/KawaMood.md").contains("CC BY-NC-SA 4.0"), "Wrong license");
    }

    private static String read(ZipFile pack, String path) throws IOException {
        ZipEntry entry = pack.getEntry(path);
        return entry == null ? "" : new String(pack.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
    }

    // Reads a file of the pack or of the game, then all those it refers to
    private static void check(GameTestHelper helper, ZipFile pack, String folder, Identifier id, Set<String> checked)
            throws IOException {
        boolean isTexture = folder.equals("textures");
        String path = "assets/" + id.getNamespace() + "/" + folder + "/" + id.getPath()
                + (isTexture ? ".png" : ".json");
        if (!checked.add(path))
            return;
        byte[] content;
        try (var stream = pack.getEntry(path) != null
                ? pack.getInputStream(pack.getEntry(path))
                : id.getNamespace().equals("minecraft")
                        ? ItemLookGameTest.class.getResourceAsStream("/" + path)
                        : null) {
            helper.assertTrue(stream != null, "Missing file: " + path);
            content = stream.readAllBytes();
        }
        if (!isTexture)
            checkReferences(helper, pack, JsonParser.parseString(new String(content, StandardCharsets.UTF_8)), checked);
    }

    private static void checkReferences(GameTestHelper helper, ZipFile pack, JsonElement json, Set<String> checked)
            throws IOException {
        if (json.isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray())
                checkReferences(helper, pack, element, checked);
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
                    check(helper, pack, "models", Identifier.parse(value.getAsString()), checked);
            } else if (entry.getKey().equals("textures")) {
                for (JsonElement texture : value.getAsJsonObject().asMap().values()) {
                    if (texture.isJsonPrimitive() && !texture.getAsString().startsWith("#"))
                        check(helper, pack, "textures", Identifier.parse(texture.getAsString()), checked);
                }
            } else {
                checkReferences(helper, pack, value, checked);
            }
        }
    }
}
