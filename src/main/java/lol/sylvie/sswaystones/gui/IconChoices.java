/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Icons offered for a waystone, one theme per line. */
public final class IconChoices {
    public static final List<Item> ALL = List.of(
            // Home and village
            Items.CAMPFIRE, Items.CRAFTING_TABLE, Items.FURNACE, Items.CHEST, Items.BOOKSHELF, Items.BELL,
            Items.OAK_DOOR, Items.OAK_BOAT, Items.EMERALD,
            // Work
            Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SWORD, Items.ANVIL, Items.ENCHANTING_TABLE,
            Items.BREWING_STAND, Items.REDSTONE, Items.MINECART, Items.DIAMOND,
            // Nature
            Items.WHEAT, Items.CARROT, Items.OAK_SAPLING, Items.SUNFLOWER, Items.CACTUS, Items.BAMBOO, Items.HONEYCOMB,
            Items.COD, Items.SNOWBALL,
            // Adventure
            Items.NETHERRACK, Items.BLAZE_ROD, Items.OBSIDIAN, Items.END_STONE, Items.ENDER_EYE, Items.ELYTRA,
            Items.SKELETON_SKULL, Items.TNT, Items.TOTEM_OF_UNDYING);

    private IconChoices() {
    }
}
