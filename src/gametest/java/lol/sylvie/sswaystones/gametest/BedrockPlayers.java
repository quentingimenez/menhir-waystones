/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import org.geysermc.cumulus.form.Form;
import org.geysermc.floodgate.api.FloodgateApi;
import org.geysermc.floodgate.api.InstanceHolder;

/**
 * Stands for Floodgate: it knows who joined from Bedrock, and sends them
 * windows.
 */
public class BedrockPlayers implements ModInitializer {
    private static final Map<UUID, List<Form>> WINDOWS = new HashMap<>();

    /** From now on, this player is on Bedrock. Returns the windows they receive. */
    static List<Form> add(UUID player) {
        return WINDOWS.computeIfAbsent(player, ignored -> new ArrayList<>());
    }

    @Override
    public void onInitialize() {
        FloodgateApi api = (FloodgateApi) Proxy.newProxyInstance(BedrockPlayers.class.getClassLoader(),
                new Class<?>[]{FloodgateApi.class}, (proxy, method, arguments) -> switch (method.getName()) {
                    case "isFloodgatePlayer" -> WINDOWS.containsKey(arguments[0]);
                    case "sendForm" -> WINDOWS.get(arguments[0]).add((Form) arguments[1]);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        InstanceHolder.set(api, null, null, null, null, null, UUID.randomUUID());
    }
}
