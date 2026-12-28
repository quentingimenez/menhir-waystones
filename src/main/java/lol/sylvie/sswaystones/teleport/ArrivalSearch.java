/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.teleport;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Looks for a safe place around a waystone, in front of it if possible. */
final class ArrivalSearch {
    // The ground may go up or down by one block
    private static final int[] HEIGHTS = {0, 1, -1};

    private ArrivalSearch() {
    }

    /**
     * @param yaw
     *            turns the back to the waystone
     */
    record Arrival(Vec3 position, float yaw) {
    }

    /** The eight directions, from the front to the back. */
    static List<Vec3i> directions(Direction front) {
        Vec3i ahead = front.getUnitVec3i();
        Vec3i side = front.getClockWise().getUnitVec3i();
        List<Vec3i> directions = new ArrayList<>();
        directions.add(ahead);
        directions.add(ahead.offset(side));
        directions.add(ahead.subtract(side));
        directions.add(side);
        directions.add(side.multiply(-1));
        directions.add(side.subtract(ahead));
        directions.add(side.multiply(-1).subtract(ahead));
        directions.add(ahead.multiply(-1));
        return directions;
    }

    static float yaw(Vec3i direction) {
        return (float) (Mth.atan2(direction.getZ(), direction.getX()) * Mth.RAD_TO_DEG) - 90;
    }

    /**
     * @param reach
     *            how far to look: bigger entities do not fit against the waystone
     */
    static @Nullable Arrival find(EntityType<?> type, ServerLevel level, BlockPos waystone, Direction front,
            int reach) {
        List<Vec3i> directions = directions(front);
        for (int distance = 1; distance <= reach; distance++) {
            for (Vec3i direction : directions) {
                if (!isPathOpen(level, waystone, direction, distance))
                    continue;
                for (int height : HEIGHTS) {
                    BlockPos pos = waystone.offset(direction.multiply(distance)).above(height);
                    Vec3 position = DismountHelper.findSafeDismountLocation(type, level, pos, true);
                    if (position != null)
                        return new Arrival(position, yaw(direction));
                }
            }
        }
        return null;
    }

    // Nobody should end up behind a wall, nor go through a corner
    private static boolean isPathOpen(ServerLevel level, BlockPos waystone, Vec3i direction, int distance) {
        BlockPos head = waystone.above();
        for (int step = 1; step <= distance; step++) {
            BlockPos next = head.offset(direction);
            boolean diagonal = direction.getX() != 0 && direction.getZ() != 0;
            if (diagonal && isWall(level, head.east(direction.getX())) && isWall(level, head.south(direction.getZ())))
                return false;
            if (step < distance && isWall(level, next))
                return false;
            head = next;
        }
        return true;
    }

    private static boolean isWall(ServerLevel level, BlockPos pos) {
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }
}
