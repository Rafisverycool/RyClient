package com.ryclient.pathfinding.aotv;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Checks the whole flight before taking off: a clear column to climb, a cruising corridor with room around you
 * (a block of space on every side and above, every block of the way), and a clear way down onto the target.
 * Tries cruising heights from low to high and keeps the lowest one that works. Unloaded chunks can't be checked:
 * they're counted, and the in-flight checks deal with them once they load.
 */
public final class FlightCheck {
    /** Space kept around your body (sides and above) while cruising. */
    static final double ROOM = 1.0;

    public record Plan(boolean ok, double cruiseY, double length, int unknown, String why) {
        public String describe() {
            return ok
                ? String.format(Locale.US, "airspace ok at y %.0f, %.0f blocks of flying%s", cruiseY, length,
                    unknown > 0 ? ", " + unknown + " blocks not loaded yet (checked on the way)" : "")
                : "not enough airspace: " + why;
        }
    }

    private FlightCheck() {
    }

    public static Plan plan(Level level, Vec3 from, Vec3 to, double startY, double extra) {
        long t = AirPerf.start();
        try {
            return planImpl(level, from, to, startY, extra);
        } finally {
            AirPerf.end(AirPerf.CHECK, t);
        }
    }

    private static Plan planImpl(Level level, Vec3 from, Vec3 to, double startY, double extra) {
        double top = level.getMaxY() - 3.0;
        String why = "no clear way up";
        if (!climb(level, from, to, from.y + 0.1, Math.min(top, startY + 2.0))) {
            // can't go straight up here: the in-flight code will try an angle, but a route that starts under a roof
            // isn't one to commit to
            return new Plan(false, startY, 0.0, 0, "roof over the start");
        }
        // highest block under each step of the corridor's footprint, worked out once for every height tried
        int[] tops = new int[(int) Math.hypot(to.x - from.x, to.z - from.z) + 2];
        java.util.Arrays.fill(tops, Integer.MIN_VALUE);
        for (double y = startY + extra; y <= Math.min(top, startY + extra + 45.0); y += 3.0) {
            if (!climb(level, from, to, from.y + 0.1, y + 0.5)) {
                why = "roof over the start below y " + (int) y;
                break;
            }
            int[] unknown = new int[1];
            double divestart = corridor(level, from, to, y, unknown, tops);
            if (Double.isNaN(divestart)) {
                why = "blocked at every height up to y " + (int) y;
                continue;
            }
            double flat = Math.hypot(to.x - from.x, to.z - from.z);
            double len = (y - from.y) + divestart + Math.hypot(flat - divestart, y - to.y);
            return new Plan(true, y, len, unknown[0], "");
        }
        return new Plan(false, startY, 0.0, 0, why);
    }

    /**
     * Flies the corridor at height y toward the target block by block. Returns how far along (flat) the descent can
     * start (a clear line from there down onto the target), or NaN if the corridor is blocked before that.
     */
    private static double corridor(Level level, Vec3 from, Vec3 to, double y, int[] unknown, int[] tops) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.hypot(dx, dz);
        if (len < 1.0) {
            return descent(level, new Vec3(from.x, y, from.z), to) ? 0.0 : Double.NaN;
        }
        for (double d = 0.0; d <= len; d += 1.0) {
            Vec3 at = new Vec3(from.x + dx * d / len, y, from.z + dz * d / len);
            if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4)) {
                unknown[0]++;
                continue;
            }
            // from here, is there a clear way down onto the target? (only worth checking in the last 60 blocks)
            if (len - d < 60.0 && ((int) d % 3 == 0 || len - d < 4.0) && descent(level, at, to)) {
                return d;
            }
            int i = (int) d;
            if (i < tops.length && tops[i] == Integer.MIN_VALUE) {
                tops[i] = footprintTop(level, at);
            }
            // everything under the body's footprint is below you: nothing to read block by block
            if ((i >= tops.length || tops[i] > Math.floor(at.y)) && !roomy(level, at)) {
                return Double.NaN;
            }
        }
        // over the target: straight down has to be clear
        return descent(level, new Vec3(to.x, y, to.z), to) ? len : Double.NaN;
    }

    /**
     * First y above the highest solid block of a column (the game keeps this per column). Everything at or above it
     * is air, so a column whose top is below what you're checking needs no block-by-block look at all.
     */
    static int top(Level level, int x, int z) {
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** Highest column top under the roomy footprint around {@code feet}. */
    private static int footprintTop(Level level, Vec3 feet) {
        double half = 0.3 + ROOM;
        int t = Integer.MIN_VALUE;
        for (int x = (int) Math.floor(feet.x - half); x <= (int) Math.floor(feet.x + half); x++) {
            for (int z = (int) Math.floor(feet.z - half); z <= (int) Math.floor(feet.z + half); z++) {
                t = Math.max(t, top(level, x, z));
            }
        }
        return t;
    }

    /** Body plus {@link #ROOM} on every side and above is free of blocks. */
    static boolean roomy(Level level, Vec3 feet) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        double half = 0.3 + ROOM;
        for (int x = (int) Math.floor(feet.x - half); x <= (int) Math.floor(feet.x + half); x++) {
            for (int z = (int) Math.floor(feet.z - half); z <= (int) Math.floor(feet.z + half); z++) {
                int hi = Math.min((int) Math.floor(feet.y + 1.8 + ROOM), top(level, x, z) - 1);
                for (int yy = (int) Math.floor(feet.y); yy <= hi; yy++) {
                    m.set(x, yy, z);
                    if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Your body fits all the way along a straight line from {@code a} down to the target (half a block of room). */
    static boolean descent(Level level, Vec3 a, Vec3 to) {
        Vec3 end = to.add(0.0, 0.05, 0.0);
        double len = a.distanceTo(end);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (double d = 0.0; d <= len - 1.5; d += 0.5) {
            Vec3 at = a.lerp(end, d / len);
            if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4)) {
                return false;
            }
            for (int x = (int) Math.floor(at.x - 0.8); x <= (int) Math.floor(at.x + 0.8); x++) {
                for (int z = (int) Math.floor(at.z - 0.8); z <= (int) Math.floor(at.z + 0.8); z++) {
                    int hi = Math.min((int) Math.floor(at.y + 1.8), top(level, x, z) - 1);
                    for (int yy = (int) Math.floor(at.y); yy <= hi; yy++) {
                        m.set(x, yy, z);
                        if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** A way up to {@code y1}: at an angle toward the target (50-80°, like the flight does) or straight up. */
    private static boolean climb(Level level, Vec3 from, Vec3 to, double y0, double y1) {
        double yaw = Math.atan2(to.z - from.z, to.x - from.x);
        for (double deg : new double[]{50.0, 60.0, 70.0, 80.0}) {
            double up = Math.toRadians(deg);
            double rise = y1 - y0;
            double run = rise / Math.tan(up);
            if (run > Math.hypot(to.x - from.x, to.z - from.z) * 0.5) {
                continue; // would pass the target on the way up
            }
            boolean ok = true;
            for (double t = 0.5; t <= rise && ok; t += 0.5) {
                double r = t / Math.tan(up);
                Vec3 at = new Vec3(from.x + Math.cos(yaw) * r, y0 + t, from.z + Math.sin(yaw) * r);
                ok = level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4) && body(level, at);
            }
            if (ok) {
                return true;
            }
        }
        return column(level, from, y0, y1);
    }

    private static boolean body(Level level, Vec3 feet) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(feet.x - 0.29); x <= (int) Math.floor(feet.x + 0.29); x++) {
            for (int z = (int) Math.floor(feet.z - 0.29); z <= (int) Math.floor(feet.z + 0.29); z++) {
                int hi = Math.min((int) Math.floor(feet.y + 1.8), top(level, x, z) - 1);
                for (int yy = (int) Math.floor(feet.y + 0.05); yy <= hi; yy++) {
                    m.set(x, yy, z);
                    if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Straight up from {@code at} between two heights: just your body (0.3 of room each side). */
    private static boolean column(Level level, Vec3 at, double y0, double y1) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        // just the blocks your body is in (the teleport goes straight up through the middle of them)
        for (int x = (int) Math.floor(at.x - 0.29); x <= (int) Math.floor(at.x + 0.29); x++) {
            for (int z = (int) Math.floor(at.z - 0.29); z <= (int) Math.floor(at.z + 0.29); z++) {
                int hi = Math.min((int) Math.floor(y1 + 1.8), top(level, x, z) - 1);
                for (int yy = (int) Math.floor(y0 + 2.0); yy <= hi; yy++) {
                    m.set(x, yy, z);
                    if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
