/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.item;

import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.core.api.item.SimplePolymerItem;
import io.github.quentingimenez.menhir.Menhir;
import io.github.quentingimenez.menhir.gui.ViewerUtil;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Opens the list of waystones from anywhere. */
public class PortableWaystoneItem extends SimplePolymerItem {
    public static final Identifier ID = Menhir.id("portable_waystone");

    public PortableWaystoneItem(Properties settings) {
        super(settings, Items.ENDER_EYE);
    }

    @Override
    public InteractionResult use(Level level, Player user, InteractionHand hand) {
        if (user instanceof ServerPlayer player)
            ViewerUtil.openGui(player, null);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context,
            HolderLookup.Provider lookup) {
        return ItemModels.areSeen(context) ? ID : null;
    }

    @Override
    public ItemStack getPolymerItemStack(ItemStack stack, TooltipFlag tooltipType, PacketContext context,
            HolderLookup.Provider lookup) {
        ItemStack shown = PolymerItemUtils.createItemStack(stack, tooltipType, context, lookup);
        // Tells it from an ordinary ender eye
        if (!ItemModels.areSeen(context))
            shown.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        ModItems.addModelName(shown, ID);
        return shown;
    }
}
