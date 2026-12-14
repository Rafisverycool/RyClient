package com.ryclient.pathfinding.aotv;

import com.ryclient.rotation.Rotator;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Looks along the walking path for a straight, flat run at least one teleport long. A teleport always goes the full
 * distance, so a run shorter than that would overshoot a corner: those are walked.
 */
final class StraightStretch {
    /** One teleport: face {@code yaw} (pitch 0) and you should land at {@code end}. */
    record Hop(float yaw, Vec3 end) {
    }

    private StraightStretch() {
    }

    static Hop find(Level level, LocalPlayer p, List<BlockPos> path, int idx, double range) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        Vec3 from = p.position();
        int feetY = (int) Math.floor(from.y + 0.01);
        int start = Math.max(0, idx);
        for (int k = start; k < path.size(); k++) {
            BlockPos c = path.get(k);
            if (c.getY() != feetY) {
                return null; // path climbs or drops before the run is long enough
            }
            Vec3 to = Vec3.atBottomCenterOf(c);
            double dist = flat(from, to);
            if (dist < range + 0.5) {
                continue;
            }
            // the run [start..k] has to hug the line from you to cell k, so landing short of k is still on the path
            if (!straight(path, start, k, from, to)) {
                return null;
            }
            float yaw = Rotator.anglesTo(from, to)[0];
            Vec3 dir = TeleportRay.dir(yaw, 0.0F);
            Vec3 end = TeleportRay.end(level, p, from, dir, range);
            if (end == null || flat(from, end) < range - 0.75 || !TeleportRay.groundUnder(level, end, 1)) {
                return null;
            }
            return onPath(path, start, k, end) ? new Hop(yaw, end) : null;
        }
        return null;
    }

    private static boolean straight(List<BlockPos> path, int a, int b, Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double len = Math.hypot(dx, dz);
        for (int i = a; i <= b; i++) {
            Vec3 c = Vec3.atBottomCenterOf(path.get(i));
            double off = Math.abs((c.x - from.x) * dz - (c.z - from.z) * dx) / len;
            if (off > 0.75) {
                return false;
            }
        }
        return true;
    }

    private static boolean onPath(List<BlockPos> path, int a, int b, Vec3 at) {
        for (int i = a; i <= b; i++) {
            if (flat(Vec3.atBottomCenterOf(path.get(i)), at) < 1.25) {
                return true;
            }
        }
        return false;
    }

    static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }
}
