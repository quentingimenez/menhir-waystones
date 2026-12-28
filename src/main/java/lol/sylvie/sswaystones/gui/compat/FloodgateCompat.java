/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui.compat;

import java.util.UUID;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.server.level.ServerPlayer;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.Nullable;

/** The way to the Bedrock windows. This package needs Floodgate: never use it when the mod is missing. */
public final class FloodgateCompat {
    public static final String MOD_ID = "floodgate";

    private FloodgateCompat() {
    }

    public static boolean isBedrock(UUID player) {
        return FloodgateApi.getInstance().isFloodgatePlayer(player);
    }

    public static void openGui(ServerPlayer player, @Nullable WaystoneRecord record) {
        BedrockViewerGui.openGui(player, record, form -> FloodgateApi.getInstance().sendForm(player.getUUID(), form));
    }
}
