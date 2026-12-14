package com.ryclient.pathfinding.route;

import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.aotv.TeleportRay;
import com.ryclient.rotation.Rotator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Plans a mixed route along the walking path, ahead of time: for every node it works out whether walking to the
 * next node, an AOTV teleport down a straight run, or an etherwarp to a node further on gets you to the end soonest,
 * and keeps the fastest mix (shortest time over the whole stretch, not just the next jump).
 */
final class HybridPlan {
    enum Kind { WALK, AOTV, ETHER }

    /** Do {@code kind} until you're at path node {@code to}. AOTV steps face {@code yaw}/{@code pitch}. */
    record Step(Kind kind, int to, float yaw, float pitch) {
    }

    /** Etherwarps have to be worth it: anything closer than this gets walked. */
    static final double ETHER_MIN_DIST = 15.0;

    /** Nodes planned in one go; the rest is planned when you get there. */
    static final int HORIZON = 160;
    static final double WALK_BPS = 5.6; // sprinting, measured from a recording
    static final double AOTV_SECS = 0.45;
    static final double ETHER_SECS = 1.4; // turn, sneak, aim, land: what the logs show

    final List<Step> steps;
    final double secs;
    /** Last path node the plan covers. */
    final int end;

    private HybridPlan(List<Step> steps, double secs, int end) {
        this.steps = steps;
        this.secs = secs;
        this.end = end;
    }

    /**
     * @param aotvRange teleport distance, or 0 with no AOTV/AOTE
     * @param etherRange etherwarp reach, or 0 with no etherwarp item
     * @param eyeHeight sneaking eye height for etherwarp sight lines
     */
    static HybridPlan plan(Level level, LocalPlayer p, List<BlockPos> path, int from, double aotvRange, double etherRange, double eyeHeight) {
        int h = Math.min(path.size(), from + HORIZON);
        int n = h - from;
        double[] best = new double[n];
        int[] prev = new int[n];
        Kind[] how = new Kind[n];
        float[] yaw = new float[n];
        float[] pitch = new float[n];
        boolean[] noAbility = new boolean[n];
        boolean[] stair = new boolean[n];
        for (int i = 0; i < n; i++) {
            noAbility[i] = NoAbilityZones.blocked(path.get(from + i));
            stair[i] = stairOrSlab(level, path.get(from + i));
        }
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        Arrays.fill(prev, -1);
        best[0] = 0.0;
        double[] walked = new double[n];
        for (int i = 1; i < n; i++) {
            walked[i] = walked[i - 1] + pos(path, from + i - 1).distanceTo(pos(path, from + i));
        }

        for (int j = 0; j < n; j++) {
            if (Double.isInfinite(best[j])) {
                continue;
            }
            // walk one node
            if (j + 1 < n) {
                relax(best, prev, how, yaw, pitch, j, j + 1, (walked[j + 1] - walked[j]) / WALK_BPS, Kind.WALK, 0.0F, 0.0F);
            }
            if (noAbility[j]) {
                continue; // abilities are blocked in this room: walk only
            }
            // AOTV down a straight, flat run at least one teleport long
            if (aotvRange > 0.0) {
                int[] hop = new int[1];
                float[] aim = aotvHop(level, p, path, from, j, n, aotvRange, hop);
                if (aim != null) {
                    relax(best, prev, how, yaw, pitch, j, hop[0], AOTV_SECS, Kind.AOTV, aim[0], aim[1]);
                }
            }
            // etherwarp to a node further on that you can see from here
            if (etherRange > 0.0 && !stair[j]) {
                Vec3 eye = pos(path, from + j).add(0.0, eyeHeight, 0.0);
                int tried = 0;
                for (int k = n - 1; k > j + 6 && tried < 24; k--) {
                    if (k != n - 1 && (k - j) % 2 != 0) {
                        continue;
                    }
                    if (walked[k] - walked[j] < ETHER_MIN_DIST || (walked[k] - walked[j]) / WALK_BPS < ETHER_SECS + 1.0) {
                        break; // walking there is about as quick
                    }
                    BlockPos land = path.get(from + k).below();
                    Vec3 top = new Vec3(land.getX() + 0.5, land.getY() + 0.99, land.getZ() + 0.5);
                    if (top.distanceTo(eye) > etherRange - 1.0 || stair[k]) {
                        continue; // out of reach, or a stair/slab (walk those)
                    }
                    Vec3 feet = pos(path, from + j);
                    if (top.distanceTo(feet) < ETHER_MIN_DIST) {
                        continue; // too short to be worth an etherwarp
                    }
                    tried++;
                    if (!EtherRay.landing(level, land)) {
                        continue;
                    }
                    float[] a = EtherRay.angles(eye, top);
                    if (land.equals(EtherRay.cast(level, p, eye, a[0], a[1], etherRange))) {
                        relax(best, prev, how, yaw, pitch, j, k, ETHER_SECS, Kind.ETHER, 0.0F, 0.0F);
                    }
                }
            }
        }

        // walk back from the end, folding walk-walk-walk into one walk step
        List<Step> steps = new ArrayList<>();
        int at = n - 1;
        while (at > 0 && prev[at] >= 0) {
            Kind k = how[at];
            if (k == Kind.WALK && !steps.isEmpty() && steps.get(0).kind() == Kind.WALK) {
                // the later walk step already covers this one's end
            } else {
                steps.add(0, new Step(k, from + at, yaw[at], pitch[at]));
            }
            at = prev[at];
        }
        return new HybridPlan(steps, best[n - 1], from + n - 1);
    }

    private static void relax(double[] best, int[] prev, Kind[] how, float[] yaw, float[] pitch, int j, int k, double cost, Kind kind, float y, float pt) {
        if (best[j] + cost < best[k] - 1.0E-6) {
            best[k] = best[j] + cost;
            prev[k] = j;
            how[k] = kind;
            yaw[k] = y;
            pitch[k] = pt;
        }
    }

    /** Standing on (or in) a stair or a slab: part of a staircase. */
    static boolean stairOrSlab(Level level, BlockPos feet) {
        return step(level.getBlockState(feet).getBlock()) || step(level.getBlockState(feet.below()).getBlock());
    }

    private static boolean step(net.minecraft.world.level.block.Block b) {
        return b instanceof net.minecraft.world.level.block.StairBlock || b instanceof net.minecraft.world.level.block.SlabBlock;
    }

    /**
     * Aim {yaw, pitch} for an AOTV teleport from node j that lands back on the path (node index in {@code out}), or
     * null. Flat runs aim level; long straight staircases (steady climb or drop, stairs or slabs) aim a block above
     * the slope so the teleport clears the steps and you drop onto them.
     */
    private static float[] aotvHop(Level level, LocalPlayer p, List<BlockPos> path, int from, int j, int n, double range, int[] out) {
        BlockPos start = path.get(from + j);
        Vec3 a = pos(path, from + j);
        int dirY = 0;
        int lastY = start.getY();
        for (int k = j + 1; k < n; k++) {
            BlockPos c = path.get(from + k);
            int dy = c.getY() - lastY;
            if (stairOrSlab(level, c) || Math.abs(dy) > 1 || dy != 0 && dirY != 0 && Integer.signum(dy) != dirY) {
                return null; // stairs and slabs get walked; hills only when they go one way (all up or all down)
            }
            if (dy != 0) {
                dirY = Integer.signum(dy);
            }
            lastY = c.getY();
            Vec3 b = pos(path, from + k);
            if (a.distanceTo(b) < range + 0.5) {
                continue;
            }
            if (!straight(path, from, j, k, a, b) || Math.abs(b.y - a.y) > flat(a, b)) {
                return null; // bends, or steeper than a staircase
            }
            boolean slope = c.getY() != start.getY();
            // on a hill, aim at the spot you'll land on (like a player does: down or up the slope), not above it
            float[] aim = slope ? Rotator.anglesTo(a.add(0.0, 1.6, 0.0), b.add(0.0, 0.3, 0.0)) : new float[]{Rotator.anglesTo(a, b)[0], 0.0F};
            Vec3 end = TeleportRay.end(level, p, a, TeleportRay.dir(aim[0], aim[1]), range);
            if (end == null || end.distanceTo(a) < range - 2.5 || !TeleportRay.groundUnder(level, end, slope ? 2 : 1)) {
                return null;
            }
            for (int m = j + 1; m <= Math.min(n - 1, k + 2); m++) {
                Vec3 node = pos(path, from + m);
                if (flat(node, end) < 1.25 && end.y - node.y > -0.5 && end.y - node.y < 1.0) { // never lands above the path
                    out[0] = m;
                    return aim;
                }
            }
            return null;
        }
        return null;
    }

    private static boolean straight(List<BlockPos> path, int from, int j, int k, Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double len = Math.hypot(dx, dz);
        for (int i = j; i <= k; i++) {
            Vec3 c = pos(path, from + i);
            if (Math.abs((c.x - a.x) * dz - (c.z - a.z) * dx) / len > 0.75) {
                return false;
            }
        }
        return true;
    }

    static Vec3 pos(List<BlockPos> path, int i) {
        return Vec3.atBottomCenterOf(path.get(i));
    }

    static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** "walk 12 > aotv > ether 40 > walk 3" style summary for the log. */
    String describe() {
        StringBuilder b = new StringBuilder();
        for (Step s : this.steps) {
            if (b.length() > 0) {
                b.append(" > ");
            }
            b.append(s.kind().name().toLowerCase()).append(' ').append(s.to());
        }
        return b.toString();
    }
}
