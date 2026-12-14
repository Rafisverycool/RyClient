package com.ryclient.pathfinding.aotv;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Picks the cruising height for air travel: a few blocks over the tallest thing along the straight line to the target. */
final class AirPlan {
    /** Set by the last {@link #cruiseHeight} call when part of the line was in chunks that aren't loaded. */
    static boolean unknownChunks;

    private AirPlan() {
    }

    /**
     * Lowest height with an open flying lane to the target: 3 blocks wide and 3 tall along the straight line,
     * leaving out the first 3 and last 6 blocks (the climb and the dive/etherwarp/walk at the end deal with those).
     * NaN when there isn't one within 40 blocks up, which means a tight space (tunnels, rooms, under a low roof).
     * Works under a ceiling too, so a big Dwarven Mines cavern counts as open.
     */
    static double openLane(Level level, Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.max(1.0, Math.hypot(dx, dz));
        double sx = -dz / len;
        double sz = dx / len;
        int base = (int) Math.floor(Math.max(from.y, to.y)) + 3;
        // the lane's columns, each with its height-map top worked out once (not once per height tried)
        int steps = Math.max(0, (int) Math.floor(len - 6.0 - 3.0) + 1);
        int[] xs = new int[steps * 3];
        int[] zs = new int[steps * 3];
        int[] tops = new int[steps * 3];
        int n = 0;
        for (double d = 3.0; d <= len - 6.0; d += 1.0) {
            for (int side = -1; side <= 1; side++) {
                if (n >= xs.length) {
                    break;
                }
                xs[n] = (int) Math.floor(from.x + dx * d / len + sx * side);
                zs[n] = (int) Math.floor(from.z + dz * d / len + sz * side);
                tops[n] = FlightCheck.top(level, xs[n], zs[n]);
                n++;
            }
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int h = base; h <= base + 40 && h < level.getMaxY() - 3; h++) {
            boolean clear = true;
            for (int i = 0; i < n && clear; i++) {
                if (tops[i] <= h) {
                    continue; // nothing in this column at the lane's height or above
                }
                for (int y = h; y <= h + 2 && y < tops[i] && clear; y++) {
                    m.set(xs[i], y, zs[i]);
                    clear = level.getBlockState(m).getCollisionShape(level, m).isEmpty();
                }
            }
            if (clear) {
                return h;
            }
        }
        return Double.NaN;
    }

    /** Rough length of the flight: straight up to the lane, then the straight line from there down to the target. */
    static double flightLength(Vec3 from, Vec3 to, double laneY) {
        return Math.max(0.0, laneY - from.y) + Math.hypot(Math.hypot(to.x - from.x, to.z - from.z), laneY - to.y);
    }

    static double cruiseHeight(Level level, Vec3 from, Vec3 to) {
        unknownChunks = false;
        double top = Math.max(from.y, to.y);
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.max(1.0, Math.hypot(dx, dz));
        double sx = -dz / len;
        double sz = dx / len;
        for (double d = 0.0; d <= len; d += 2.0) {
            for (int side = -2; side <= 2; side += 2) {
                int x = (int) Math.floor(from.x + dx * d / len + sx * side);
                int z = (int) Math.floor(from.z + dz * d / len + sz * side);
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    unknownChunks = true;
                    continue;
                }
                top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z));
            }
        }
        double y = top + (unknownChunks ? 15.0 : AirGo.TERRAIN_GAP);
        y = Math.max(y, from.y + 8.0);
        return Math.min(y, level.getMaxY() - 3.0);
    }
}
