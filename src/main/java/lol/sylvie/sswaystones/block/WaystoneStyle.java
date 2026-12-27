/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import java.util.Optional;
import lol.sylvie.sswaystones.Waystones;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

public enum WaystoneStyle {
    STONE(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_STONE_BRICK_SLAB,
            Blocks.CHISELED_STONE_BRICKS, "mossy"), DEEPSLATE(Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE,
                    Blocks.DEEPSLATE_BRICK_SLAB, Blocks.CHISELED_DEEPSLATE, "deepslate"), TUFF(Blocks.TUFF_BRICKS,
                            Blocks.TUFF, Blocks.POLISHED_TUFF_SLAB, Blocks.CHISELED_TUFF_BRICKS,
                            "tuff"), MUD(Blocks.MUD_BRICKS, Blocks.PACKED_MUD, Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICKS,
                                    null), RESIN(Blocks.RESIN_BRICKS, Blocks.RESIN_BLOCK, Blocks.RESIN_BRICK_SLAB,
                                            Blocks.CHISELED_RESIN_BRICKS, null), SANDSTONE(Blocks.SANDSTONE,
                                                    Blocks.SANDSTONE, Blocks.CUT_SANDSTONE_SLAB,
                                                    Blocks.CHISELED_SANDSTONE,
                                                    "sand"), RED_SANDSTONE(Blocks.RED_SANDSTONE,
                                                            Blocks.CUT_RED_SANDSTONE, Blocks.CUT_RED_SANDSTONE_SLAB,
                                                            Blocks.CHISELED_RED_SANDSTONE, "red_sand"), PRISMARINE(
                                                                    Blocks.PRISMARINE, Blocks.PRISMARINE_BRICKS,
                                                                    Blocks.PRISMARINE_BRICK_SLAB,
                                                                    Blocks.PRISMARINE_BRICKS,
                                                                    "prismarine"), NETHER_BRICK(Blocks.NETHER_BRICKS,
                                                                            Blocks.NETHER_BRICKS,
                                                                            Blocks.NETHER_BRICK_SLAB,
                                                                            Blocks.CHISELED_NETHER_BRICKS,
                                                                            "nether"), RED_NETHER_BRICK(
                                                                                    Blocks.RED_NETHER_BRICKS,
                                                                                    Blocks.RED_NETHER_BRICKS,
                                                                                    Blocks.RED_NETHER_BRICK_SLAB,
                                                                                    Blocks.RED_NETHER_BRICKS,
                                                                                    null), BLACKSTONE(
                                                                                            Blocks.POLISHED_BLACKSTONE_BRICKS,
                                                                                            Blocks.POLISHED_BLACKSTONE,
                                                                                            Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
                                                                                            Blocks.CHISELED_POLISHED_BLACKSTONE,
                                                                                            null), END_STONE(
                                                                                                    Blocks.END_STONE_BRICKS,
                                                                                                    Blocks.END_STONE,
                                                                                                    Blocks.END_STONE_BRICK_SLAB,
                                                                                                    Blocks.END_STONE_BRICKS,
                                                                                                    null), ANDESITE(
                                                                                                            Blocks.ANDESITE,
                                                                                                            Blocks.ANDESITE,
                                                                                                            Blocks.POLISHED_ANDESITE_SLAB,
                                                                                                            Blocks.LODESTONE,
                                                                                                            "andesite"), COPPER(
                                                                                                                    Blocks.COPPER_BLOCK
                                                                                                                            .weathering()
                                                                                                                            .unaffected(),
                                                                                                                    Blocks.COPPER_BLOCK
                                                                                                                            .weathering()
                                                                                                                            .unaffected(),
                                                                                                                    Blocks.CUT_COPPER_SLAB
                                                                                                                            .weathering()
                                                                                                                            .unaffected(),
                                                                                                                    Blocks.CHISELED_COPPER
                                                                                                                            .weathering()
                                                                                                                            .unaffected(),
                                                                                                                    "copper"), QUARTZ(
                                                                                                                            Blocks.QUARTZ_BLOCK,
                                                                                                                            Blocks.QUARTZ_BLOCK,
                                                                                                                            Blocks.QUARTZ_SLAB,
                                                                                                                            Blocks.CHISELED_QUARTZ_BLOCK,
                                                                                                                            "quartz");

    private final Block base;
    private final Block pillar;
    private final Block slab;
    private final Block centre;
    private final String skin;

    /**
     * @param base
     *            what it is crafted from
     * @param pillar
     *            narrow part below the centre
     * @param slab
     *            foot, collar and cap
     * @param centre
     *            block behind the engraving, or seen as is without one
     * @param skin
     *            engraving in kawamood/waystones.json
     */
    WaystoneStyle(Block base, Block pillar, Block slab, Block centre, @Nullable String skin) {
        this.base = base;
        this.pillar = pillar;
        this.slab = slab;
        this.centre = centre;
        this.skin = skin;
    }

    public Block getPillar() {
        return pillar;
    }

    public Block getSlab() {
        return slab;
    }

    public Block getCentre() {
        return centre;
    }

    public @Nullable String getSkin() {
        return skin;
    }

    public boolean isEngraved() {
        return skin != null;
    }

    public Block getBase() {
        return base;
    }

    public Identifier getBaseId() {
        Optional<ResourceKey<Block>> entry = BuiltInRegistries.BLOCK.wrapAsHolder(this.getBase()).unwrapKey();
        return entry.map(ResourceKey::identifier).orElseGet(() -> Identifier.withDefaultNamespace("stone_brick"));
    }

    public Identifier getId() {
        if (this == STONE) {
            return Waystones.id("waystone");
        }

        return Waystones.id(getBaseId().getPath() + "_waystone");
    }

    public ResourceKey<Block> getBlockRegistryKey() {
        return ResourceKey.create(BuiltInRegistries.BLOCK.key(), getId());
    }

    public ResourceKey<Item> getItemRegistryKey() {
        return ResourceKey.create(BuiltInRegistries.ITEM.key(), getId());
    }
}
