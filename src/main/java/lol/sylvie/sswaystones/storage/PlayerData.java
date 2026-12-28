/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What a player knows about the waystones, and how they like to see them. */
public class PlayerData {
    // Everything but the first field is missing from the saves of the original mod
    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("discovered_waystones")
                    .forGetter(data -> List.copyOf(data.discoveredWaystones)),
            Codec.STRING.listOf().optionalFieldOf("favorites", List.of())
                    .forGetter(data -> List.copyOf(data.favorites)),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("last_used", Map.of())
                    .forGetter(data -> data.lastUsed),
            SortOrder.CODEC.optionalFieldOf("sort", SortOrder.NAME).forGetter(PlayerData::getSortOrder),
            Codec.STRING.listOf().optionalFieldOf("hidden", List.of()).forGetter(data -> List.copyOf(data.hidden)))
            .apply(instance, PlayerData::new));

    private final Set<String> discoveredWaystones;
    private final Set<String> favorites;
    private final Map<String, Long> lastUsed;
    private final Set<String> hidden;
    private SortOrder sortOrder;

    public PlayerData() {
        this(List.of(), List.of(), Map.of(), SortOrder.NAME, List.of());
    }

    public PlayerData(List<String> discoveredWaystones, List<String> favorites, Map<String, Long> lastUsed,
            SortOrder sortOrder, List<String> hidden) {
        // The original mod wrote the same waystone several times
        this.discoveredWaystones = new LinkedHashSet<>(discoveredWaystones);
        this.favorites = new HashSet<>(favorites);
        this.lastUsed = new HashMap<>(lastUsed);
        this.sortOrder = sortOrder;
        this.hidden = new HashSet<>(hidden);
    }

    public Set<String> getDiscoveredWaystones() {
        return Collections.unmodifiableSet(discoveredWaystones);
    }

    public boolean hasDiscovered(String hash) {
        return discoveredWaystones.contains(hash);
    }

    /** Whether it was new for the player. */
    public boolean discover(String hash) {
        hidden.remove(hash);
        return discoveredWaystones.add(hash);
    }

    public boolean isFavorite(String hash) {
        return favorites.contains(hash);
    }

    public void setFavorite(String hash, boolean favorite) {
        if (favorite)
            favorites.add(hash);
        else
            favorites.remove(hash);
    }

    /** Milliseconds since 1970, or 0. */
    public long getLastUsed(String hash) {
        return lastUsed.getOrDefault(hash, 0L);
    }

    public void setLastUsed(String hash, long time) {
        lastUsed.put(hash, time);
    }

    public SortOrder getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(SortOrder sortOrder) {
        this.sortOrder = sortOrder;
    }

    public void forget(String hash) {
        discoveredWaystones.remove(hash);
        favorites.remove(hash);
        lastUsed.remove(hash);
        hidden.remove(hash);
    }

    /** For their own waystones, which stay in the list even without having been found. */
    public void hide(String hash) {
        this.forget(hash);
        hidden.add(hash);
    }

    public boolean isHidden(String hash) {
        return hidden.contains(hash);
    }
}
