/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The servers have these names in the files of their permission mod. */
class WaystonePermissionTest {
    @Test
    void theNamesAndTheLevelsNeverChange() {
        assertEquals(
                List.of("sswaystones:command ADMINS", "sswaystones:showall ADMINS", "sswaystones:manager ADMINS",
                        "sswaystones:manager/bypass_limit ADMINS", "sswaystones:create/place ALL",
                        "sswaystones:create/server ADMINS", "sswaystones:create/global ALL"),
                Arrays.stream(WaystonePermission.values()).map(WaystonePermission::toString).toList());
    }
}
