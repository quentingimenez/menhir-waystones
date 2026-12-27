/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

class HashUtilTest {
    private static String hash(int x, int y, int z, String dimension) {
        return HashUtil.getHash(new BlockPos(x, y, z),
                ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension)));
    }

    // Every save refers to the waystones by this text
    @Test
    void theHashOfAPlaceNeverChanges() {
        assertEquals("643B0AD103C2C92705FE2B0AB8FD5638735DE939CA82CB3393E05F360417814C",
                hash(1, -2, 3, "minecraft:the_nether"));
        assertEquals("180985A5C0E94A8AF531D26B2E3FFF2E5D789091FCBFDBE7614A6617D411C3AB",
                hash(0, 64, 0, "minecraft:overworld"));
    }
}
