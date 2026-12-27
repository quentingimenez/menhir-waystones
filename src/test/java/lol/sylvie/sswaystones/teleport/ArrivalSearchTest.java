/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.teleport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import org.junit.jupiter.api.Test;

class ArrivalSearchTest {
    private static int ahead(Vec3i direction, Direction front) {
        return direction.getX() * front.getStepX() + direction.getZ() * front.getStepZ();
    }

    @Test
    void goesFromTheFrontToTheBack() {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            List<Vec3i> directions = ArrivalSearch.directions(front);
            assertEquals(8, new HashSet<>(directions).size());
            assertEquals(front.getUnitVec3i(), directions.getFirst());
            assertEquals(front.getOpposite().getUnitVec3i(), directions.getLast());
            for (int i = 1; i < 8; i++)
                assertEquals(true, ahead(directions.get(i), front) <= ahead(directions.get(i - 1), front));
        }
    }

    @Test
    void turnsTheBackToTheWaystone() {
        for (Direction front : Direction.Plane.HORIZONTAL)
            assertEquals(front, Direction.fromYRot(ArrivalSearch.yaw(front.getUnitVec3i())));
        assertEquals(-45, ArrivalSearch.yaw(new Vec3i(1, 0, 1)), 0.01);
    }
}
