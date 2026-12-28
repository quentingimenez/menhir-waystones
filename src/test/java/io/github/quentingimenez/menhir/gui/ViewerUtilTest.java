/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ViewerUtilTest {
    // Unlike the tests in a server, these ones have no Floodgate: its classes are missing
    @Test
    void serversWithoutFloodgateHaveNoBedrockPlayers() {
        assertFalse(ViewerUtil.isBedrock(UUID.randomUUID()));
    }
}
