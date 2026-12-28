/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The servers have these names in the files of their permission mod. */
class WaystonePermissionTest {
    @Test
    void theNamesAndTheLevelsNeverChange() {
        assertEquals(
                List.of("menhir:command ADMINS", "menhir:showall ADMINS", "menhir:manager ADMINS",
                        "menhir:manager/bypass_limit ADMINS", "menhir:create/place ALL", "menhir:create/server ADMINS",
                        "menhir:create/global ALL"),
                Arrays.stream(WaystonePermission.values()).map(WaystonePermission::toString).toList());
    }
}
