/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import eu.pb4.sgui.api.elements.GuiElement.ClickCallback;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

/** What the menus are made of. */
final class Buttons {
    private Buttons() {
    }

    /** Only tells what is asked here, not what the item is for. */
    static GuiElementBuilder button(ItemStack icon, Component name, Component... lines) {
        return new GuiElementBuilder(icon).setName(name).setLore(List.of(lines)).hideDefaultTooltip();
    }

    static GuiElementBuilder button(ItemStack icon, String key, ChatFormatting color, Component... lines) {
        return button(icon, Component.translatable(key).withStyle(color), lines);
    }

    static GuiElementBuilder button(Item icon, String key, ChatFormatting color, Component... lines) {
        return button(icon.getDefaultInstance(), key, color, lines);
    }

    /** Named after what is active now. */
    static GuiElementBuilder toggle(Item icon, boolean on, String onKey, String offKey, Component... lines) {
        return button(icon, on ? onKey : offKey, on ? ChatFormatting.GREEN : ChatFormatting.RED, lines);
    }

    /** Lists every choice and shows which one is active. */
    static GuiElementBuilder choice(Item icon, String key, List<Component> choices, int current,
            Component... explanations) {
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++)
            lines.add(line(Component.literal(i == current ? "» " : "  ").append(choices.get(i)),
                    i == current ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lines.add(Component.empty());
        lines.addAll(List.of(explanations));
        lines.add(line("gui.sswaystones.change"));
        return button(icon, key, ChatFormatting.LIGHT_PURPLE, lines.toArray(Component[]::new));
    }

    static GuiElementBuilder back(Runnable action) {
        return button(Items.OAK_DOOR, "gui.sswaystones.back", ChatFormatting.YELLOW).setCallback(action(action));
    }

    /** Decoration: no tooltip at all, not even an empty box. */
    static GuiElementBuilder background() {
        return new GuiElementBuilder(Items.STAINED_GLASS_PANE.gray()).hideTooltip();
    }

    /** For the buttons which do the same with every click. */
    static ClickCallback action(Runnable action) {
        return (index, type, click, gui) -> action.run();
    }

    static Component line(MutableComponent text, ChatFormatting color) {
        return text.withStyle(style -> style.withItalic(false).withColor(color));
    }

    static Component line(String key, Object... arguments) {
        return line(Component.translatable(key, arguments), ChatFormatting.GRAY);
    }

    static ItemStack head(UUID player) {
        ItemStack head = Items.PLAYER_HEAD.getDefaultInstance();
        head.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(player));
        return head;
    }

    static ItemStack icon(WaystoneRecord waystone) {
        return waystone.getIcon() == Items.PLAYER_HEAD
                ? head(waystone.getOwnerUUID())
                : waystone.getIcon().getDefaultInstance();
    }
}
