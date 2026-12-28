/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir;

import io.github.quentingimenez.menhir.block.BreakProtection;
import io.github.quentingimenez.menhir.block.MiningFeedback;
import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.command.WaystonesCommand;
import io.github.quentingimenez.menhir.config.Configuration;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.storage.WaystoneFile;
import io.github.quentingimenez.menhir.worldgen.VillageInjector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Menhir implements ModInitializer {
    public static final String MOD_ID = "menhir";
    public static final Logger LOGGER = LoggerFactory.getLogger("Menhir Waystones");
    public static final Configuration CONFIGURATION = new Configuration(MOD_ID + ".json");

    @Override
    public void onInitialize() {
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
