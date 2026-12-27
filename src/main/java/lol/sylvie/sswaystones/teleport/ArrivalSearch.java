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
public final class ArrivalSearch {
    // The ground may go up or down by one block
    private static final int[] HEIGHTS = {0, 1, -1};

    private ArrivalSearch() {
    }

    /**
     * @param yaw
     *            turns the back to the waystone
     */
    public record Arrival(Vec3 position, float yaw) {
    }

    /** The eight directions, from the front to the back. */
    public static List<Vec3i> directions(Direction front) {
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

    public static float yaw(Vec3i direction) {
        return (float) (Mth.atan2(direction.getZ(), direction.getX()) * Mth.RAD_TO_DEG) - 90;
    }

    /**
     * @param reach
     *            how far to look: bigger entities do not fit against the waystone
     */
    public static @Nullable Arrival find(EntityType<?> type, ServerLevel level, BlockPos waystone, Direction front,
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

    // Nobody should end up behind a wall
    private static boolean isPathOpen(ServerLevel level, BlockPos waystone, Vec3i direction, int distance) {
        for (int step = 1; step < distance; step++) {
            BlockPos head = waystone.offset(direction.multiply(step)).above();
            if (!level.getBlockState(head).getCollisionShape(level, head).isEmpty())
                return false;
        }
        return true;
    }
}
