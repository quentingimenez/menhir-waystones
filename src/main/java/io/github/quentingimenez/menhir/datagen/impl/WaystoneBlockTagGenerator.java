/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen.impl;

import io.github.quentingimenez.menhir.block.WaystoneStyle;
import java.util.concurrent.CompletableFuture;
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
