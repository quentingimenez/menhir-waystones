/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.worldgen;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.mixin.StructureTemplatePoolAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

/**
 * Gives a waystone to some of the villages. Inspired by
 * https://github.com/finallion/VillagersPlus/blob/1.20_multiloader/common/src/main/java/com/lion/villagersplus/util/StructurePoolAddition.java
 */
public final class VillageInjector {
    private static final ResourceKey<StructureProcessorList> NO_PROCESSOR = ResourceKey
            .create(Registries.PROCESSOR_LIST, Identifier.withDefaultNamespace("empty"));
    private static final List<String> BIOMES = List.of("desert", "plains", "savanna", "snowy", "taiga");
    // How often a street ends with a waystone, compared to the other ends
    private static final int WEIGHT = 4;

    private VillageInjector() {
    }

    public static void inject(MinecraftServer server) {
        if (!Waystones.config().injectVillageStructures)
            return;

        Waystones.LOGGER.info("Injecting waystone village structures");
        RegistryAccess registries = server.registryAccess();
        Registry<StructureTemplatePool> pools = registries.lookupOrThrow(Registries.TEMPLATE_POOL);
        Holder<StructureProcessorList> processors = registries.lookupOrThrow(Registries.PROCESSOR_LIST)
                .getOrThrow(NO_PROCESSOR);
        for (String biome : BIOMES) {
            StructureTemplatePool pool = pools
                    .getValue(Identifier.withDefaultNamespace("village/" + biome + "/terminators"));
            if (pool != null)
                add(pool,
                        StructurePoolElement
                                .single(Waystones.id("village/" + biome + "/waystone").toString(), processors)
                                .apply(StructureTemplatePool.Projection.RIGID));
        }
    }

    // The game keeps every pool twice: to pick from, and to save
    private static void add(StructureTemplatePool pool, StructurePoolElement waystone) {
        StructureTemplatePoolAccessor access = (StructureTemplatePoolAccessor) pool;
        access.getTemplates().addAll(Collections.nCopies(WEIGHT, waystone));
        List<Pair<StructurePoolElement, Integer>> weights = new ArrayList<>(access.getRawTemplates());
        weights.add(Pair.of(waystone, WEIGHT));
        access.setRawTemplates(weights);
    }
}
