/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones;

import lol.sylvie.sswaystones.block.BreakProtection;
import lol.sylvie.sswaystones.block.MiningFeedback;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.command.WaystonesCommand;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.item.ModItems;
import lol.sylvie.sswaystones.storage.WaystoneFile;
import lol.sylvie.sswaystones.worldgen.VillageInjector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Waystones implements ModInitializer {
    public static final String MOD_ID = "sswaystones";
    public static final Logger LOGGER = LoggerFactory.getLogger("Server-Side Waystones");
    public static final Configuration CONFIGURATION = new Configuration(MOD_ID + ".json");

    @Override
    public void onInitialize() {
        LOGGER.info("{} is made with <3 by sylvie", MOD_ID);
        CONFIGURATION.load();

        ModBlocks.initialize();
        ModItems.initialize();
        MiningFeedback.initialize();
        BreakProtection.initialize();
        WaystoneFile.initialize();

        CommandRegistrationCallback.EVENT
                .register((dispatcher, registryAccess, environment) -> WaystonesCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(VillageInjector::inject);
    }

    public static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(MOD_ID, name);
    }

    /** The current value of the options. */
    public static Configuration.Instance config() {
        return CONFIGURATION.getInstance();
    }
}
