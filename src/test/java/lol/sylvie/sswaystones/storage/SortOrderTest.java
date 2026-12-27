/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import lol.sylvie.sswaystones.storage.SortOrder.Entry;
import org.junit.jupiter.api.Test;

class SortOrderTest {
    private static Entry entry(String name, double distance, long lastUsed) {
        return new Entry(name, false, false, OptionalDouble.of(distance), lastUsed);
    }

    private static Entry elsewhere(String name) {
        return new Entry(name, false, false, OptionalDouble.empty(), 0);
    }

    private static List<String> sorted(SortOrder order, Entry... entries) {
        return Arrays.stream(entries).sorted(order.comparator()).map(Entry::name).toList();
    }

    @Test
    void namesIgnoreCaseAndFollowTheServerOnes() {
        Entry server = new Entry("zoo", true, false, OptionalDouble.empty(), 0);
        assertEquals(List.of("zoo", "Alpha", "beta", "Gamma"),
                sorted(SortOrder.NAME, entry("Gamma", 1, 9), entry("beta", 2, 0), server, entry("Alpha", 3, 0)));
    }

    @Test
    void nearestFirstThenOtherDimensionsByName() {
        assertEquals(List.of("near", "far", "End", "nether"), sorted(SortOrder.DISTANCE, elsewhere("nether"),
                entry("far", 900, 0), elsewhere("End"), entry("near", 12.5, 0)));
    }

    @Test
    void lastUsedFirstThenTheUnusedByName() {
        assertEquals(List.of("today", "yesterday", "a", "b"), sorted(SortOrder.RECENT, entry("b", 1, 0),
                entry("yesterday", 1, 1000), entry("a", 2, 0), entry("today", 1, 2000)));
    }

    @Test
    void favoritesComeFirstInEveryOrder() {
        Entry favorite = new Entry("z", false, true, OptionalDouble.empty(), 0);
        Entry server = new Entry("a", true, false, OptionalDouble.of(1), 5);
        for (SortOrder order : SortOrder.values())
            assertEquals(List.of("z", "a"), sorted(order, server, favorite), order.name());
    }

    @Test
    void theButtonGoesThroughEveryOrder() {
        assertEquals(SortOrder.DISTANCE, SortOrder.NAME.next());
        assertEquals(SortOrder.RECENT, SortOrder.DISTANCE.next());
        assertEquals(SortOrder.NAME, SortOrder.RECENT.next());
    }
}
