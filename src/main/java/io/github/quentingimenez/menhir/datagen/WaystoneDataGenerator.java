/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.datagen;

import io.github.quentingimenez.menhir.datagen.impl.MenuLookGenerator;
import io.github.quentingimenez.menhir.datagen.impl.WaystoneBlockTagGenerator;
import io.github.quentingimenez.menhir.datagen.impl.WaystoneItemModelGenerator;
import io.github.quentingimenez.menhir.datagen.impl.WaystoneLootTableGenerator;
import io.github.quentingimenez.menhir.datagen.impl.WaystoneRecipeGenerator;
import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

public class WaystoneDataGenerator implements DataGeneratorEntrypoint {
    @Override
    public void onInitializeDataGenerator(FabricDataGenerator dataGenerator) {
        FabricDataGenerator.Pack pack = dataGenerator.createPack();
        pack.addProvider(WaystoneRecipeGenerator::new);
        pack.addProvider(WaystoneLootTableGenerator::new);
        pack.addProvider(WaystoneItemModelGenerator::new);
        pack.addProvider(MenuLookGenerator::new);
        pack.addProvider(WaystoneBlockTagGenerator::new);
    }
}
