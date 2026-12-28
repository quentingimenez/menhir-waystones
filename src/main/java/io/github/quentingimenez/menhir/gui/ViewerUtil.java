/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import io.github.quentingimenez.menhir.gui.compat.FloodgateCompat;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.util.CombatTimer;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.server.translations.api.Localization;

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
                    Component.translatable("error.menhir.combat_cooldown").withStyle(ChatFormatting.RED));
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
                Component.translatable(exists ? "error.menhir.not_owner" : "error.menhir.invalid_waystone")
                        .withStyle(ChatFormatting.RED));
        return false;
    }

    /** For what the game cannot translate alone: our own drawings and the windows of Bedrock. */
    public static String translate(ServerPlayer player, String key) {
        String translated = Localization.raw(key, player);
        return translated == null ? key : translated;
    }

    /** Whether this player joined from the Bedrock version of the game. */
    public static boolean isBedrock(UUID player) {
        return FabricLoader.getInstance().isModLoaded(FloodgateCompat.MOD_ID) && FloodgateCompat.isBedrock(player);
    }
}
