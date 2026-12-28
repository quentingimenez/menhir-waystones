/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.item;

import eu.pb4.polymer.core.api.item.PolymerCreativeModeTabUtils;
import java.util.List;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.block.WaystoneModel;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.SwingAnimation;

public final class ModItems {
    /** In the order of the styles. */
    public static final List<WaystoneBlockItem> WAYSTONES = ModBlocks.WAYSTONES.stream().map(ModItems::register)
            .toList();
    public static final Item PORTABLE_WAYSTONE = registerPortableWaystone();

    private ModItems() {
    }

    private static Item.Properties properties(Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
    }

    private static WaystoneBlockItem register(WaystoneBlock block) {
        Identifier id = block.getStyle().getId();
        return Registry.register(BuiltInRegistries.ITEM, id,
                new WaystoneBlockItem(block, properties(id).useBlockDescriptionPrefix().rarity(Rarity.RARE)));
    }

    private static Item registerPortableWaystone() {
        Item.Properties settings = properties(PortableWaystoneItem.ID).rarity(Rarity.EPIC).stacksTo(1)
                .component(DataComponents.INTERACT_ANIMATION, new SwingAnimation(SwingAnimationType.NONE, 6));
        return Registry.register(BuiltInRegistries.ITEM, PortableWaystoneItem.ID, new PortableWaystoneItem(settings));
    }

    // Players see an item of the game: this is how a resource pack recognizes ours
    static void addModelName(ItemStack shown, Identifier id) {
        shown.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.of(), List.of(), List.of(id.toString()), List.of()));
    }

    public static void initialize() {
        CreativeModeTab tab = PolymerCreativeModeTabUtils.builder()
                .title(Component.translatable("itemGroup.sswaystones.item_group"))
                .icon(() -> WaystoneModel.getItem(WaystoneStyle.STONE)).displayItems((context, entries) -> {
                    WAYSTONES.forEach(entries::accept);
                    entries.accept(PORTABLE_WAYSTONE);
                }).build();
        PolymerCreativeModeTabUtils.registerPolymerCreativeModeTab(Waystones.id("item_group"), tab);
    }
}
