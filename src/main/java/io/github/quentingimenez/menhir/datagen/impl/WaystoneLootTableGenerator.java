/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen.impl;

import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public class WaystoneLootTableGenerator extends FabricBlockLootSubProvider {
    public WaystoneLootTableGenerator(FabricPackOutput dataOutput,
            CompletableFuture<HolderLookup.Provider> registryLookup) {
        super(dataOutput, registryLookup);
    }

    @Override
    public void generate() {
        for (Block block : ModBlocks.WAYSTONES) {
            add(block, createSinglePropConditionTable(block, WaystoneBlock.HALF, DoubleBlockHalf.LOWER));
        }
    }
}
