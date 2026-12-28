/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlayerDataTest {
    private static PlayerData read(String json) {
        return PlayerData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static PlayerData saveAndLoad(PlayerData data) {
        return PlayerData.CODEC
                .parse(JsonOps.INSTANCE, PlayerData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow())
                .getOrThrow();
    }

    @Test
    void readsTheOriginalMod() {
        PlayerData data = read("{\"discovered_waystones\":[\"a\"]}");
        assertEquals(Set.of("a"), data.getDiscoveredWaystones());
        assertEquals(SortOrder.NAME, data.getSortOrder());
        assertFalse(data.isFavorite("a"));
        assertEquals(0, data.getLastUsed("a"));
        data.setFavorite("a", true);
        data.setLastUsed("a", 5);
        assertTrue(data.isFavorite("a"), "Data read from a save must stay writable");
    }

    @Test
    void everythingIsSaved() {
        PlayerData data = new PlayerData();
        data.discover("a");
        data.setFavorite("b", true);
        data.setLastUsed("c", 123_456_789_012L);
        data.setSortOrder(SortOrder.RECENT);

        PlayerData loaded = saveAndLoad(data);
        assertEquals(Set.of("a"), loaded.getDiscoveredWaystones());
        assertTrue(loaded.isFavorite("b"));
        assertEquals(123_456_789_012L, loaded.getLastUsed("c"));
        assertEquals(SortOrder.RECENT, loaded.getSortOrder());
    }

    @Test
    void anUnknownOrderDoesNotLoseTheSave() {
        assertEquals(SortOrder.NAME, read("{\"discovered_waystones\":[],\"sort\":\"by_color\"}").getSortOrder());
    }

    @Test
    void forgettingLeavesNothing() {
        PlayerData data = new PlayerData();
        data.discover("a");
        data.setFavorite("a", true);
        data.setLastUsed("a", 5);
        data.forget("a");
        assertTrue(data.getDiscoveredWaystones().isEmpty());
        assertFalse(data.isFavorite("a"));
        assertEquals(0, data.getLastUsed("a"));
    }

    @Test
    void hidingForgetsUntilItIsFoundAgain() {
        PlayerData data = new PlayerData();
        data.discover("a");
        data.setFavorite("a", true);
        data.hide("a");
        assertTrue(saveAndLoad(data).isHidden("a"));
        assertFalse(data.isFavorite("a"));
        assertTrue(data.discover("a"), "Found again");
        assertFalse(data.isHidden("a"));

        data.hide("a");
        data.forget("a");
        assertFalse(data.isHidden("a"), "Nothing is left of a destroyed waystone");
    }
}
