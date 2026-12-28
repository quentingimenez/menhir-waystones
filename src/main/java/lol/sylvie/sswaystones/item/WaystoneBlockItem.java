/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.item;

import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.block.WaystoneModel;
import lol.sylvie.sswaystones.block.WaystoneStyle;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class WaystoneBlockItem extends BlockItem implements PolymerItem {
    private final WaystoneStyle style;

    public WaystoneBlockItem(WaystoneBlock block, Properties settings) {
        super(block, settings);
        this.style = block.getStyle();
    }

    public WaystoneStyle getStyle() {
        return style;
    }

    @Override
    public Item getPolymerItem(ItemStack stack, PacketContext context) {
        return WaystoneModel.getItem(style).getItem();
    }

    @Override
    public ItemStack getPolymerItemStack(ItemStack stack, TooltipFlag tooltipType, PacketContext context,
            HolderLookup.Provider lookup) {
        ItemStack shown = PolymerItemUtils.createItemStack(stack, tooltipType, context, lookup);
        ItemStack model = WaystoneModel.getItem(style);
        shown.set(DataComponents.ITEM_MODEL, model.get(DataComponents.ITEM_MODEL));
        shown.set(DataComponents.PROFILE, model.get(DataComponents.PROFILE));
        // Heads can be worn
        shown.remove(DataComponents.EQUIPPABLE);
        ModItems.addModelName(shown, style.getId());
        return shown;
    }
}
