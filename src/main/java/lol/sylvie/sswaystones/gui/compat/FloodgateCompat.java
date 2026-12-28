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

    /** Whether the player is on Bedrock, and now sees the waystones. */
    public static boolean openGuiOrFalse(ServerPlayer player, @Nullable WaystoneRecord record) {
        FloodgateApi api = FloodgateApi.getInstance();
        UUID uuid = player.getUUID();
        if (!api.isFloodgatePlayer(uuid))
            return false;
        BedrockViewerGui.openGui(player, record, form -> api.sendForm(uuid, form));
        return true;
    }
}
