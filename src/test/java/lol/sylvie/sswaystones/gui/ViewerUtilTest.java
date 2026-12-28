/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gui;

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
