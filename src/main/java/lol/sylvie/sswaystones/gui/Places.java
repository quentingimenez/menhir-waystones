/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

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

    /** Never translated: players use the names of the game. */
    public static MutableComponent name(ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD))
            return Component.literal("Overworld");
        if (dimension.equals(Level.NETHER))
            return Component.literal("Nether");
        if (dimension.equals(Level.END))
            return Component.literal("The End");
        return Component.literal(dimension.identifier().getPath().replace('_', ' '));
    }

    public static Item icon(ResourceKey<Level> dimension) {
        if (dimension.equals(Level.OVERWORLD))
            return Items.GRASS_BLOCK;
        if (dimension.equals(Level.NETHER))
            return Items.NETHERRACK;
        return dimension.equals(Level.END) ? Items.END_STONE : Items.ENDER_PEARL;
    }

    /** The dimension and the way, on one line. */
    public static MutableComponent describe(ServerPlayer player, WaystoneRecord waystone) {
        MutableComponent dimension = name(waystone.getWorldKey());
        return way(player, waystone).map(way -> Component.translatable("gui.sswaystones.place", dimension, way))
                .orElse(dimension);
    }

    /** How far and which way to go. Nothing in another dimension. */
    static Optional<MutableComponent> way(ServerPlayer player, WaystoneRecord waystone) {
        OptionalDouble distance = waystone.getDistance(player);
        if (distance.isEmpty())
            return Optional.empty();
        Vec3 way = Vec3.atBottomCenterOf(waystone.getPos()).subtract(player.position());
        String key = CompassPoint.towards(way.x, way.z).map(CompassPoint::translationKey)
                .orElse("gui.sswaystones.distance");
        return Optional.of(Component.translatable(key, Math.round(distance.getAsDouble())));
    }

    public static MutableComponent coordinates(WaystoneRecord waystone) {
        BlockPos pos = waystone.getPos();
        return Component.translatable("gui.sswaystones.coordinates", pos.getX(), pos.getY(), pos.getZ());
    }

    /** Named by the game. Nothing when the dimension is gone. The chunk does not have to be loaded. */
    public static Optional<MutableComponent> biome(MinecraftServer server, WaystoneRecord waystone) {
        return Optional.ofNullable(waystone.getWorld(server))
                .flatMap(level -> level.getBiome(waystone.getPos()).unwrapKey()).map(ResourceKey::identifier)
                .map(biome -> Component.translatable("gui.sswaystones.biome", Component
                        .translatableWithFallback(biome.toLanguageKey("biome"), biome.getPath().replace('_', ' '))));
    }
}
