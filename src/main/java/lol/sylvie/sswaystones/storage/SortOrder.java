/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import java.util.Comparator;
import java.util.Locale;
import java.util.OptionalDouble;

/** How a player wants their list of waystones. Favorites always come first. */
public enum SortOrder {
    NAME,
    DISTANCE,
    RECENT;

    // An unknown value must not make the whole save unreadable
    public static final Codec<SortOrder> CODEC = Codec.STRING.xmap(SortOrder::fromId, SortOrder::id);

    /**
     * What the order depends on.
     *
     * @param distance
     *            empty in another dimension
     * @param lastUsed
     *            0 when never used
     */
    public record Entry(String name, boolean server, boolean favorite, OptionalDouble distance, long lastUsed) {
    }

    public Comparator<Entry> comparator() {
        Comparator<Entry> byName = Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER);
        Comparator<Entry> chosen = switch (this) {
            case NAME -> Comparator.comparing(entry -> !entry.server());
            case DISTANCE -> Comparator.comparingDouble(entry -> entry.distance().orElse(Double.MAX_VALUE));
            case RECENT -> Comparator.comparingLong(entry -> -entry.lastUsed());
        };
        return Comparator.<Entry, Boolean>comparing(entry -> !entry.favorite()).thenComparing(chosen)
                .thenComparing(byName);
    }

    public SortOrder next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    public String translationKey() {
        return switch (this) {
            case NAME -> "gui.sswaystones.sort.name";
            case DISTANCE -> "gui.sswaystones.sort.distance";
            case RECENT -> "gui.sswaystones.sort.recent";
        };
    }

    private String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    private static SortOrder fromId(String id) {
        for (SortOrder order : values())
            if (order.id().equals(id))
                return order;
        return NAME;
    }
}
