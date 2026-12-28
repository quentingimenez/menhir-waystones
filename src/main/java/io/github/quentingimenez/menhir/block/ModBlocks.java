/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.block;

import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import io.github.quentingimenez.menhir.Menhir;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
    /** In the order of the styles. */
    public static final List<WaystoneBlock> WAYSTONES = Arrays.stream(WaystoneStyle.values()).map(ModBlocks::register)
            .toList();

    public static final BlockEntityType<WaystoneBlockEntity> WAYSTONE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Menhir.id("waystone_block_entity"),
            FabricBlockEntityTypeBuilder.create(WaystoneBlockEntity::new).addBlocks(WAYSTONES).build());

    private ModBlocks() {
    }

    private static WaystoneBlock register(WaystoneStyle style) {
        // As solid as obsidian against explosions
        BlockBehaviour.Properties settings = BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, style.getId())).destroyTime(1.5f).explosionResistance(1200)
                .noOcclusion().pushReaction(PushReaction.IMMOVEABLE);
        return Registry.register(BuiltInRegistries.BLOCK, style.getId(), new WaystoneBlock(style, settings));
    }

    public static void initialize() {
        PolymerBlockUtils.registerBlockEntity(WAYSTONE_BLOCK_ENTITY);
    }
}
