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
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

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
        // Bedrock draws the head of a player, whatever its texture
        return ItemModels.isBedrock(context) ? style.getCentre().asItem() : Items.PLAYER_HEAD;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context,
            HolderLookup.Provider lookup) {
        return ItemModels.areSeen(context) ? style.getId() : null;
    }

    @Override
    public ItemStack getPolymerItemStack(ItemStack stack, TooltipFlag tooltipType, PacketContext context,
            HolderLookup.Provider lookup) {
        ItemStack shown = PolymerItemUtils.createItemStack(stack, tooltipType, context, lookup);
        if (shown.is(Items.PLAYER_HEAD) && !ItemModels.areSeen(context))
            shown.set(DataComponents.PROFILE, WaystoneModel.getIcon(style));
        // Heads can be worn
        shown.remove(DataComponents.EQUIPPABLE);
        ModItems.addModelName(shown, style.getId());
        return shown;
    }
}
