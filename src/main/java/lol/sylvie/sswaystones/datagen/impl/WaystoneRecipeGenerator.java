/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.datagen.impl;

import java.util.concurrent.CompletableFuture;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import lol.sylvie.sswaystones.item.ModItems;
import lol.sylvie.sswaystones.item.WaystoneBlockItem;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

/** The recipe book shows them to the players who got an Eye of Ender. */
public class WaystoneRecipeGenerator extends FabricRecipeProvider {
    public WaystoneRecipeGenerator(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    public RecipeProvider createRecipeProvider(HolderLookup.Provider registries, BootstrapContext<Recipe<?>> recipes,
            BootstrapContext<Advancement> advancements) {
        return new RecipeProvider(recipes, advancements) {
            @Override
            public void buildRecipes() {
                for (WaystoneBlockItem item : ModItems.WAYSTONES) {
                    WaystoneStyle style = item.getStyle();
                    shaped(RecipeCategory.TRANSPORTATION, item, 1).pattern(" E ").pattern("RWR").pattern("BBB")
                            .define('E', Items.ENDER_EYE).define('R', Items.REDSTONE).define('W', style.getSlab())
                            .define('B', style.getBase()).group("waystone")
                            .unlockedBy(getHasName(Items.ENDER_EYE), has(Items.ENDER_EYE))
                            .save(output, key("style/" + style.getId().getPath()));
                }
                shaped(RecipeCategory.TRANSPORTATION, ModItems.PORTABLE_WAYSTONE, 1).pattern("IEI").pattern("RSR")
                        .pattern("IQI").define('E', Items.ENDER_EYE).define('R', Items.REDSTONE)
                        .define('S', Items.NETHER_STAR).define('Q', Items.QUARTZ).define('I', Items.IRON_INGOT)
                        .unlockedBy(getHasName(Items.ENDER_EYE), has(Items.ENDER_EYE)).save(output, key("portable"));
            }
        };
    }

    // The book places each recipe by its rank among all the names, modulo a number which grows with what the player
    // knows. The underscore gives ours the first ranks: others could be split between the start and the end.
    // Another recipe may still come in between when the player knows few of them.
    private static ResourceKey<Recipe<?>> key(String name) {
        return ResourceKey.create(Registries.RECIPE, Waystones.id("_waystone/" + name));
    }

    @Override
    public String getName() {
        return "WaystoneRecipeGenerator";
    }
}
