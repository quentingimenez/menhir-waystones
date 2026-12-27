/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import static lol.sylvie.sswaystones.storage.AccessMode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AccessModeTest {
    private static final boolean[] BOTH = {false, true};

    @Test
    void discoverRequiresHavingFoundTheWaystone() {
        assertTrue(DISCOVER.allows(false, false, true));
        assertFalse(DISCOVER.allows(false, false, false));
        assertFalse(DISCOVER.allows(false, true, false), "The guest list only matters in private mode");
    }

    @Test
    void publicIsOpenToEveryone() {
        for (boolean invited : BOTH)
            for (boolean discovered : BOTH)
                assertTrue(PUBLIC.allows(false, invited, discovered));
    }

    @Test
    void privateIsOnlyForGuests() {
        assertFalse(PRIVATE.allows(false, false, false));
        assertFalse(PRIVATE.allows(false, false, true), "Having found it before must not be enough");
        assertTrue(PRIVATE.allows(false, true, false));
        assertTrue(PRIVATE.allows(false, true, true));
    }

    @Test
    void ownerAlwaysHasAccess() {
        for (AccessMode mode : values())
            for (boolean invited : BOTH)
                for (boolean discovered : BOTH)
                    assertTrue(mode.allows(true, invited, discovered));
    }

    @Test
    void cycleGoesThroughEveryMode() {
        assertEquals(PUBLIC, DISCOVER.next(true));
        assertEquals(PRIVATE, PUBLIC.next(true));
        assertEquals(DISCOVER, PRIVATE.next(true));
    }

    @Test
    void cycleSkipsPublicWithoutPermission() {
        assertEquals(PRIVATE, DISCOVER.next(false));
        assertEquals(DISCOVER, PRIVATE.next(false));
        assertEquals(PRIVATE, PUBLIC.next(false), "An already public waystone can still be changed");
    }

    @Test
    void choicesKeepTheCurrentMode() {
        assertEquals(List.of(DISCOVER, PUBLIC, PRIVATE), DISCOVER.choices(true));
        assertEquals(List.of(DISCOVER, PRIVATE), PRIVATE.choices(false));
        assertEquals(List.of(DISCOVER, PUBLIC, PRIVATE), PUBLIC.choices(false));
    }
}
