/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Tells players where a waystone is. */
public final class Places {
    private static final List<ResourceKey<Level>> KNOWN = List.of(Level.OVERWORLD, Level.NETHER, Level.END);

    private Places() {
    }

    /** The dimensions to choose from, without duplicates. */
    public static List<ResourceKey<Level>> dimensions(Collection<WaystoneRecord> waystones) {
        return waystones.stream().map(WaystoneRecord::getWorldKey).distinct()
                .sorted(Comparator
                        .<ResourceKey<Level>>comparingInt(
                                key -> KNOWN.contains(key) ? KNOWN.indexOf(key) : KNOWN.size())
                        .thenComparing(key -> key.identifier().toString()))
                .toList();
    }

    public static MutableComponent name(ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD))
            return Component.translatable("gui.sswaystones.dimension.overworld");
        if (dimension.equals(Level.NETHER))
            return Component.translatable("gui.sswaystones.dimension.nether");
        if (dimension.equals(Level.END))
            return Component.translatable("gui.sswaystones.dimension.end");
        return Component.literal(dimension.identifier().getPath().replace('_', ' '));
    }

    public static Item icon(ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD))
            return Items.GRASS_BLOCK;
        if (dimension.equals(Level.NETHER))
            return Items.NETHERRACK;
        return dimension.equals(Level.END) ? Items.END_STONE : Items.ENDER_PEARL;
    }

    /** The dimension, and the distance when it means something. */
    public static MutableComponent describe(ServerPlayer player, WaystoneRecord waystone) {
        MutableComponent dimension = name(waystone.getWorldKey());
        OptionalDouble distance = waystone.getDistance(player);
        return distance.isEmpty()
                ? dimension
                : Component.translatable("gui.sswaystones.place", dimension, Math.round(distance.getAsDouble()));
    }
}
