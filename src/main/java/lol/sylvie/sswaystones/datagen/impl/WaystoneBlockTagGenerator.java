/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.datagen.impl;

import java.util.concurrent.CompletableFuture;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;

/** The bosses would take the waystones from their owners. */
public class WaystoneBlockTagGenerator extends FabricTagsProvider.BlockTagsProvider {
    public WaystoneBlockTagGenerator(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        for (WaystoneStyle style : WaystoneStyle.values()) {
            ResourceKey<Block> waystone = ResourceKey.create(Registries.BLOCK, style.getId());
            builder(BlockTags.DRAGON_IMMUNE).add(waystone);
            builder(BlockTags.WITHER_IMMUNE).add(waystone);
        }
    }
}
