/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import lol.sylvie.sswaystones.gui.compat.FloodgateCompat;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.util.CombatTimer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

public final class ViewerUtil {
    private ViewerUtil() {
    }

    /**
     * Shows the waystones in the way which suits the game of the player.
     *
     * @param record
     *            the one in front of the player, if any
     */
    public static void openGui(ServerPlayer player, @Nullable WaystoneRecord record) {
        if (CombatTimer.isInCombat(player)) {
            player.sendOverlayMessage(
                    Component.translatable("error.sswaystones.combat_cooldown").withStyle(ChatFormatting.RED));
            return;
        }

        boolean isBedrock = FabricLoader.getInstance().isModLoaded(FloodgateCompat.MOD_ID)
                && FloodgateCompat.openGuiOrFalse(player, record);
        if (!isBedrock)
            new JavaViewerGui(player, record).open();
    }
}
