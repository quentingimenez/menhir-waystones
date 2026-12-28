/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import eu.pb4.polymer.core.api.block.PolymerBlockUtils;
import java.util.Arrays;
import java.util.List;
import lol.sylvie.sswaystones.Waystones;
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
    /** The one from before the styles. */
    public static final WaystoneBlock WAYSTONE = WAYSTONES.getFirst();

    public static final BlockEntityType<WaystoneBlockEntity> WAYSTONE_BLOCK_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, Waystones.id("waystone_block_entity"),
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
