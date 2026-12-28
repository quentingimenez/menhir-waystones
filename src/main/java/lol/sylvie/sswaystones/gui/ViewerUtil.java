/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.UUID;
import lol.sylvie.sswaystones.gui.compat.FloodgateCompat;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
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

        if (isBedrock(player.getUUID()))
            FloodgateCompat.openGui(player, record);
        else
            new JavaViewerGui(player, record).open();
    }

    /** Whether the player may still change the waystone: their window may be old. Tells them why when they may not. */
    public static boolean checkEdit(ServerPlayer player, WaystoneRecord waystone) {
        boolean exists = WaystoneStorage.getServerState(player).contains(waystone);
        if (exists && waystone.canPlayerEdit(player))
            return true;
        player.sendOverlayMessage(
                Component.translatable(exists ? "error.sswaystones.not_owner" : "error.sswaystones.invalid_waystone")
                        .withStyle(ChatFormatting.RED));
        return false;
    }

    /** Whether this player joined from the Bedrock version of the game. */
    public static boolean isBedrock(UUID player) {
        return FabricLoader.getInstance().isModLoaded(FloodgateCompat.MOD_ID) && FloodgateCompat.isBedrock(player);
    }
}
