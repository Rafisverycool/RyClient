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
        AABB b = p.getBoundingBox().move(from.subtract(p.position()));
        AABB box = new AABB(b.minX - 0.15, b.minY + 0.05, b.minZ - 0.15, b.maxX + 0.15, b.maxY + 0.15, b.maxZ + 0.15);
        double limit = range;
        Vec3 eye = from.add(0.0, p.getEyeHeight(), 0.0);
        HitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.MISS) {
            limit = Math.min(limit, hit.getLocation().distanceTo(eye) - 0.6);
        }
        Vec3 last = null;
        for (double d = 0.25; d <= limit + 1.0E-6; d += 0.25) {
            Vec3 at = from.add(dir.scale(d));
            if (!level.hasChunk((int) Math.floor(at.x) >> 4, (int) Math.floor(at.z) >> 4) || !level.noCollision(p, box.move(dir.scale(d)))) {
                break;
            }
            last = at;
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
