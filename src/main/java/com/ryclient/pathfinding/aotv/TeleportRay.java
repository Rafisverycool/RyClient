package com.ryclient.pathfinding.aotv;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Guesses where a teleport puts you: straight along your look, full range, stopping before anything your body hits. */
public final class TeleportRay {
    private TeleportRay() {
    }

    public static Vec3 dir(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    /**
     * Feet position after a teleport from {@code from} along {@code dir}, or null if you can't move at all.
     * Careful on purpose, so hops stop short of things rather than into them: your body plus a 0.15 block margin
     * (sides and head; not under your feet, so standing on the ground doesn't count as hitting it), the line from your
     * eyes has to be clear too, and chunks that aren't loaded count as solid.
     */
    public static Vec3 end(Level level, LocalPlayer p, Vec3 from, Vec3 dir, double range) {
        long t = AirPerf.start();
        try {
            return endImpl(level, p, from, dir, range);
        } finally {
            AirPerf.end(AirPerf.RAY, t);
        }
    }

    private static Vec3 endImpl(Level level, LocalPlayer p, Vec3 from, Vec3 dir, double range) {
        AABB b = p.getBoundingBox().move(from.subtract(p.position()));
        AABB box = new AABB(b.minX - 0.15, b.minY + 0.05, b.minZ - 0.15, b.maxX + 0.15, b.maxY + 0.15, b.maxZ + 0.15);
        double limit = range;
        Vec3 eye = from.add(0.0, p.getEyeHeight(), 0.0);
        HitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, hit.getLocation().distanceTo(eye) - 0.6);
        }
        // same answer as stepping the body along a quarter block at a time, without doing that: the whole sweep at
        // once first (in the open air that's one look at the map's column heights), then a block at a time, and
        // quarter steps only inside the block where something is
        int steps = (int) Math.floor(limit / STEP + 1.0E-6);
        if (steps <= 0) {
            return null;
        }
        double far = steps * STEP;
        if (loaded(level, from, dir, 0.0, far) && clear(level, p, box, dir, 0.0, far, true)) {
            return from.add(dir.scale(far));
        }
        Vec3 last = null;
        double d0 = 0.0;
        while (d0 < far - 1.0E-6) {
            double d1 = Math.min(far, d0 + 1.0);
            if (loaded(level, from, dir, d0, d1) && clear(level, p, box, dir, d0, d1, false)) {
                last = from.add(dir.scale(d1));
                d0 = d1;
                continue;
            }
            for (double d = d0 + STEP; d <= d1 + 1.0E-6; d += STEP) {
                Vec3 at = from.add(dir.scale(d));
                if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4) || !level.noBlockCollision(p, box.move(dir.scale(d)))) {
                    return last;
                }
                last = at;
            }
            d0 = d1;
        }
        return last;
    }

    private static final double STEP = 0.25;

    /** Chunks along the stretch are loaded (checked every 8 blocks and at the end; chunks are 16 wide). */
    private static boolean loaded(Level level, Vec3 from, Vec3 dir, double d0, double d1) {
        for (double d = d0; ; d = Math.min(d1, d + 8.0)) {
            Vec3 at = from.add(dir.scale(d));
            if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4)) {
                return false;
            }
            if (d >= d1) {
                return true;
            }
        }
    }

    /**
     * Your body fits everywhere between {@code d0} and {@code d1} along the ray: the box swept over that stretch is
     * free of blocks (a little bigger than the real path on slants, so it only ever errs toward stopping short).
     * Columns whose highest block is under the sweep are skipped using the map's column heights. With
     * {@code heightOnly} it gives up (false) as soon as a column reaches into the sweep instead of reading blocks.
     */
    private static boolean clear(Level level, LocalPlayer p, AABB box, Vec3 dir, double d0, double d1, boolean heightOnly) {
        AABB s = box.move(dir.scale(d0)).expandTowards(dir.scale(d1 - d0));
        int minY = (int) Math.floor(s.minY);
        boolean above = true;
        for (int x = (int) Math.floor(s.minX); x <= (int) Math.floor(s.maxX) && above; x++) {
            for (int z = (int) Math.floor(s.minZ); z <= (int) Math.floor(s.maxZ); z++) {
                if (FlightCheck.top(level, x, z) > minY) {
                    above = false;
                    break;
                }
            }
        }
        if (above) {
            return true;
        }
        return !heightOnly && level.noBlockCollision(p, s);
    }

    /**
     * How far a teleport really gets, the way the server checks it: points along your look, each needing its feet
     * block and the block above free. No body-width margin, so walls right beside you don't count, only what the line
     * itself runs into. Used for getting out from under things at takeoff, where the careful {@link #end} is too
     * strict (it rejected tilts that work fine by hand).
     */
    public static double reachLoose(Level level, Vec3 from, Vec3 dir, double range) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        double last = 0.0;
        for (double d = 0.25; d <= range + 1.0E-6; d += 0.25) {
            Vec3 at = from.add(dir.scale(d));
            int x = (int) Math.floor(at.x);
            int y = (int) Math.floor(at.y);
            int z = (int) Math.floor(at.z);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                break;
            }
            m.set(x, y, z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                break;
            }
            m.set(x, y + 1, z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                break;
            }
            last = d;
        }
        return last;
    }

    /** How far {@link #end} got, 0 when blocked straight away. */
    public static double reach(Level level, LocalPlayer p, Vec3 from, Vec3 dir, double range) {
        Vec3 e = end(level, p, from, dir, range);
        return e == null ? 0.0 : e.distanceTo(from);
    }

    /** Solid ground within {@code maxDrop} blocks under {@code at}, and no lava on the way. */
    public static boolean groundUnder(Level level, Vec3 at, int maxDrop) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int x = (int) Math.floor(at.x);
        int z = (int) Math.floor(at.z);
        int y0 = (int) Math.floor(at.y + 0.01);
        for (int y = y0; y >= y0 - maxDrop; y--) {
            m.set(x, y, z);
            if (level.getFluidState(m).is(FluidTags.LAVA)) {
                return false;
            }
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Nothing solid on the straight line between two points, checked at feet and head height. */
    public static boolean lineClear(Level level, LocalPlayer p, Vec3 from, Vec3 to) {
        // chunks that aren't loaded look like air: never call a line through them clear
        for (double t = 0.0; t <= 1.0; t += 0.1) {
            Vec3 at = from.lerp(to, t);
            if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4)) {
                return false;
            }
        }
        for (double h : new double[]{0.2, 1.6}) {
            Vec3 a = from.add(0.0, h, 0.0);
            Vec3 b = to.add(0.0, h, 0.0);
            if (level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
                return false;
            }
        }
        return true;
    }
}
