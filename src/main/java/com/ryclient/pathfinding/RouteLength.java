package com.ryclient.pathfinding;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Runs the walking path search without walking, so routes can be measured and planned ahead. */
public final class RouteLength {
    /** A searched walking route: the cells (feet blocks), whether it stops partway, and its length in blocks. */
    public record Route(List<BlockPos> cells, boolean partial, double length) {
    }

    private static BlockPos cachedFrom;
    private static Vec3 cachedGoal;
    private static Route cached;
    private static long cachedAt;

    private RouteLength() {
    }

    /** The walking route from you to {@code goal}, or null when there's none. */
    public static Route search(Minecraft mc, LocalPlayer p, Vec3 goal) {
        if (mc.level == null) {
            return null;
        }
        // the same search asked again within 3 s from the same block (air check, trip options, mixed plan): reuse it
        BlockPos here = p.blockPosition();
        if (cached != null && here.equals(cachedFrom) && goal.distanceTo(cachedGoal) < 0.5 && System.currentTimeMillis() - cachedAt < 3000L) {
            return cached;
        }
        Route r = run(mc, p, goal);
        cachedFrom = here;
        cachedGoal = goal;
        cached = r;
        cachedAt = System.currentTimeMillis();
        return r;
    }

    private static Route run(Minecraft mc, LocalPlayer p, Vec3 goal) {
        boolean wasPartial = Walker.partial;
        int wasNodes = Walker.lastSearchNodes;
        try {
            Walker.tune(p);
            List<BlockPos> path = PathSearch.find(mc.level, p.position(), goal, 0.6);
            if (path == null || path.isEmpty()) {
                return null;
            }
            double len = 0.0;
            Vec3 at = p.position();
            for (BlockPos c : path) {
                Vec3 next = Vec3.atBottomCenterOf(c);
                len += at.distanceTo(next);
                at = next;
            }
            boolean partial = Walker.partial;
            if (partial) {
                len += at.distanceTo(goal);
            }
            return new Route(path, partial, len);
        } finally {
            Walker.partial = wasPartial;
            Walker.lastSearchNodes = wasNodes;
        }
    }

    /** Blocks of walking from you to {@code goal}, or infinity when there's no walking route. */
    public static double walking(Minecraft mc, LocalPlayer p, Vec3 goal) {
        Route r = search(mc, p, goal);
        return r == null ? Double.POSITIVE_INFINITY : r.length();
    }
}
