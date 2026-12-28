/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import eu.pb4.polymer.core.api.item.PolymerItem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/**
 * Worlds, data packs and resource packs refer to these names: they can never
 * change, so they are written here in full.
 */
public class RegistryGameTest {
    private static final List<String> WAYSTONES = List.of("waystone", "deepslate_bricks_waystone",
            "tuff_bricks_waystone", "mud_bricks_waystone", "resin_bricks_waystone", "sandstone_waystone",
            "red_sandstone_waystone", "prismarine_waystone", "nether_bricks_waystone", "red_nether_bricks_waystone",
            "polished_blackstone_bricks_waystone", "end_stone_bricks_waystone", "andesite_waystone",
            "copper_block_waystone", "quartz_block_waystone");
    private static final String PORTABLE = "portable_waystone";
    // Saved with what each player knows: after a change, they lose them until their next Eye of Ender
    private static final Set<String> RECIPES = Stream
            .concat(WAYSTONES.stream().map("_waystone/style/"::concat), Stream.of("_waystone/portable"))
            .collect(Collectors.toCollection(TreeSet::new));

    private static Set<String> with(String... others) {
        return Stream.concat(WAYSTONES.stream(), Stream.of(others)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> ours(Stream<Identifier> ids) {
        return ids.filter(id -> id.getNamespace().equals("sswaystones")).map(Identifier::getPath)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> ours(Registry<?> registry) {
        return ours(registry.keySet().stream());
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Waystones.id(name));
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.getValue(Waystones.id(name));
    }

    @GameTest
    public void everythingKeepsItsName(GameTestHelper helper) {
        helper.assertValueEqual(ours(BuiltInRegistries.BLOCK), with(), "blocks");
        helper.assertValueEqual(ours(BuiltInRegistries.ITEM), with(PORTABLE), "items");
        helper.assertValueEqual(ours(BuiltInRegistries.BLOCK_ENTITY_TYPE), Set.of("waystone_block_entity"),
                "block entities");
        helper.assertValueEqual(ours(helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                .map(recipe -> recipe.id().identifier())), RECIPES, "recipes");
        helper.succeed();
    }

    @GameTest
    public void anEnderEyeShowsEveryRecipe(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertValueEqual(knownRecipes(player), Set.of(), "recipes at first");
        player.getInventory().add(new ItemStack(Items.ENDER_EYE));
        player.inventoryMenu.broadcastChanges();
        helper.assertValueEqual(knownRecipes(player), RECIPES, "recipes with an Eye of Ender");
        helper.succeed();
    }

    // The recipe book follows these numbers: with others, new players would often see them apart
    @GameTest
    public void theRecipesHaveTheFirstPlacesOfTheBook(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getServer().getRecipeManager();
        Map<Boolean, List<Integer>> places = recipes.getRecipes().stream().map(RecipeHolder::id)
                .filter(recipe -> recipe.identifier().getNamespace().equals(Waystones.MOD_ID))
                .collect(Collectors.partitioningBy(recipe -> recipe.identifier().getPath().contains("portable"),
                        Collectors.flatMapping(recipe -> places(recipes, recipe), Collectors.toList())));
        helper.assertValueEqual(places.get(true), List.of(0), "place of the portable one");
        helper.assertValueEqual(places.get(false).stream().sorted().toList(),
                IntStream.rangeClosed(1, WAYSTONES.size()).boxed().toList(), "places of the others");
        helper.succeed();
    }

    private static Stream<Integer> places(RecipeManager recipes, ResourceKey<Recipe<?>> recipe) {
        List<Integer> places = new ArrayList<>();
        recipes.listDisplaysForRecipe(recipe, entry -> places.add(entry.id().index()));
        return places.stream();
    }

    private static Set<String> knownRecipes(ServerPlayer player) {
        return ours(player.level().getServer().getRecipeManager().getRecipes().stream().map(RecipeHolder::id)
                .filter(player.getRecipeBook()::contains).map(ResourceKey::identifier));
    }

    // What is read from a world where the property does not exist yet
    @GameTest
    public void blocksKeepTheirDefaults(GameTestHelper helper) {
        for (String name : WAYSTONES) {
            BlockState state = block(name).defaultBlockState();
            helper.assertValueEqual(state.getValue(WaystoneBlock.HALF), DoubleBlockHalf.LOWER, "half of " + name);
            helper.assertValueEqual(state.getValue(WaystoneBlock.FACING), Direction.NORTH, "front of " + name);
            helper.assertValueEqual(block(name).getExplosionResistance(), 1200f, "resistance of " + name);
        }
        helper.succeed();
    }

    @GameTest
    public void everyLowerHalfDropsItsItem(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        for (String name : WAYSTONES) {
            BlockState lower = block(name).defaultBlockState();
            List<ItemStack> drops = Block.getDrops(lower, helper.getLevel(), pos, null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item(name)), name + " drops " + drops);
            BlockState upper = lower.setValue(WaystoneBlock.HALF, DoubleBlockHalf.UPPER);
            helper.assertTrue(Block.getDrops(upper, helper.getLevel(), pos, null, null, ItemStack.EMPTY).isEmpty(),
                    "Upper half of " + name);
        }
        helper.succeed();
    }

    // Resource packs recognize the items by this text
    @GameTest
    public void itemsTellTheirNameToThePlayers(GameTestHelper helper) {
        for (String name : with(PORTABLE)) {
            ItemStack shown = ((PolymerItem) item(name)).getPolymerItemStack(new ItemStack(item(name)),
                    TooltipFlag.NORMAL, PacketContext.get(), helper.getLevel().registryAccess());
            helper.assertValueEqual(shown.get(DataComponents.CUSTOM_MODEL_DATA).strings(),
                    List.of("sswaystones:" + name), "model of " + name);
            helper.assertFalse(shown.has(DataComponents.EQUIPPABLE), "A waystone is not a hat: " + name);
        }
        helper.succeed();
    }

    @GameTest
    public void villagesMayHaveAWaystone(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Registry<StructureTemplatePool> pools = server.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        for (String biome : List.of("desert", "plains", "savanna", "snowy", "taiga")) {
            Identifier structure = Waystones.id("village/" + biome + "/waystone");
            StructureTemplatePool pool = pools
                    .getValue(Identifier.withDefaultNamespace("village/" + biome + "/terminators"));
            long chances = pool.getShuffledTemplates(helper.getLevel().getRandom()).stream()
                    .filter(piece -> piece instanceof SinglePoolElement single
                            && single.getTemplateLocation().equals(structure))
                    .count();
            helper.assertValueEqual(chances, 4L, "chances in " + biome);

            var template = server.getStructureTemplateManager().get(structure).orElseThrow();
            Set<Block> built = new HashSet<>();
            for (String name : WAYSTONES)
                if (!template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block(name)).isEmpty())
                    built.add(block(name));
            helper.assertValueEqual(built.size(), 1, "waystones in the structure of " + biome);
        }
        helper.succeed();
    }
}
