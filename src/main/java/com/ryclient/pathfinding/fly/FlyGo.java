package com.ryclient.pathfinding.fly;

import com.ryclient.core.Log;
import com.ryclient.rotation.Rotator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flying pathfinder, for places you can fly (the Garden, your island): takes off with a double jump, finds a route
 * through the air with 3D A* (26 directions, 2-block-tall clearance for your body), straightens it with line-of-sight
 * shortcuts, then flies it: turns with the humanized rotator toward the next point, W forward, space / shift for
 * height, sprint on long straight legs. Re-plans when it gets stuck or the target moves far.
 */
public final class FlyGo {
    private FlyGo() {
    }

    private static final int MAX_NODES = 60_000;
    private static final int[][] DIRS = new int[26][];

    static {
        int i = 0;
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || y != 0 || z != 0) {
                        DIRS[i++] = new int[]{x, y, z};
                    }
                }
            }
        }
    }

    private static List<Vec3> path = new ArrayList<>();
    private static int at;
    private static Vec3 goal;
    private static double arrive = 1.0;
    private static boolean running;
    private static int ticks;
    private static int stuck;
    private static Vec3 lastPos;
    private static int takeoff;
    private static String status = "Off";

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    private static String areaCache;
    private static long areaAt;

    /** Flying is only ever used on the Garden and your Private Island (tab list "Area:"). */
    public static boolean allowed(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - areaAt > 1000) {
            areaAt = now;
            areaCache = com.ryclient.npc.NpcFinder.area(mc);
        }
        return areaCache != null && (areaCache.equalsIgnoreCase("Garden") || areaCache.equalsIgnoreCase("Private Island"));
    }

    /** Fly to within {@code within} blocks of {@code to}. False when you can't fly here. */
    public static boolean start(Minecraft mc, Vec3 to, double within) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !p.getAbilities().mayfly || !allowed(mc)) {
            return false;
        }
        goal = to;
        arrive = Math.max(0.6, within);
        running = true;
        ticks = 0;
        stuck = 0;
        takeoff = 0;
        lastPos = p.position();
        plan(mc, p);
        return true;
    }

    /** Point the route at a target that moved (a pest flying around); re-plans only when it moved a lot. */
    public static void retarget(Minecraft mc, Vec3 to) {
        if (!running || goal == null) {
            return;
        }
        if (to.distanceTo(goal) > 3.0 && mc.player != null) {
            goal = to;
            plan(mc, mc.player);
        } else {
            goal = to;
        }
    }

    public static void stop(Minecraft mc) {
        if (!running) {
            return;
        }
        running = false;
        path.clear();
        status = "Off";
        keys(mc, false, false, false, false);
    }

    // ---- planning ------------------------------------------------------------------------------------------------

    private static void plan(Minecraft mc, LocalPlayer p) {
        long t0 = System.nanoTime();
        List<BlockPos> raw = astar(mc.level, BlockPos.containing(p.position()), BlockPos.containing(goal));
        path = new ArrayList<>();
        if (raw == null) {
            // no route found in budget: aim straight and let the stuck check climb over things
            path.add(goal);
            status = "No air route, flying straight";
        } else {
            path = smooth(mc.level, p.position(), raw);
            status = "Flying (" + path.size() + " legs)";
        }
        at = 0;
        Log.log("fly", "plan %d nodes -> %d legs in %.1f ms", raw == null ? -1 : raw.size(), path.size(), (System.nanoTime() - t0) / 1e6);
    }

    /** Can the player's body (2 blocks tall) be in this block? */
    static boolean free(Level l, BlockPos b) {
        return l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty();
    }

    private record Node(BlockPos pos, double g, double f) {
    }

    private static List<BlockPos> astar(Level l, BlockPos from, BlockPos to) {
        if (!free(l, to)) {
            // goal inside something (a pest next to a wall): aim for the nearest free block around it
            BlockPos best = null;
            for (BlockPos b : BlockPos.betweenClosed(to.offset(-2, -2, -2), to.offset(2, 2, 2))) {
                if (free(l, b) && (best == null || b.distSqr(to) < best.distSqr(to))) {
                    best = b.immutable();
                }
            }
            if (best == null) {
                return null;
            }
            to = best;
        }
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f(), b.f()));
        Map<BlockPos, Double> g = new HashMap<>();
        Map<BlockPos, BlockPos> came = new HashMap<>();
        open.add(new Node(from, 0, h(from, to)));
        g.put(from, 0.0);
        int seen = 0;
        while (!open.isEmpty() && seen++ < MAX_NODES) {
            Node n = open.poll();
            if (n.g() > g.getOrDefault(n.pos(), Double.MAX_VALUE)) {
                continue;
            }
            if (n.pos().distManhattan(to) <= 1) {
                List<BlockPos> out = new ArrayList<>();
                for (BlockPos c = n.pos(); c != null; c = came.get(c)) {
                    out.add(0, c);
                }
                return out;
            }
            for (int[] d : DIRS) {
                BlockPos nb = n.pos().offset(d[0], d[1], d[2]);
                if (nb.getY() < l.getMinY() + 1 || nb.getY() > l.getMaxY() - 2 || !free(l, nb)) {
                    continue;
                }
                // diagonals may not cut corners through solid blocks
                if ((d[0] != 0 && d[2] != 0) && (!free(l, n.pos().offset(d[0], 0, 0)) || !free(l, n.pos().offset(0, 0, d[2])))) {
                    continue;
                }
                double step = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
                // hugging the ground or walls is slower to fly: small cost so routes keep a little clearance
                double hug = free(l, nb.below()) ? 0 : 0.3;
                double ng = n.g() + step + hug;
                if (ng < g.getOrDefault(nb, Double.MAX_VALUE)) {
                    g.put(nb, ng);
                    came.put(nb, n.pos());
                    open.add(new Node(nb, ng, ng + h(nb, to)));
                }
            }
        }
        return null;
    }

    private static double h(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b)) * 1.05;
    }

    /** Clear straight line for the body between two points (sampled every 0.4 blocks). */
    static boolean clear(Level l, Vec3 a, Vec3 b) {
        double len = a.distanceTo(b);
        int n = Math.max(1, (int) Math.ceil(len / 0.4));
        for (int i = 0; i <= n; i++) {
            Vec3 v = a.lerp(b, i / (double) n);
            for (double ox : new double[]{-0.3, 0.3}) {
                for (double oz : new double[]{-0.3, 0.3}) {
                    if (!free(l, BlockPos.containing(v.x + ox, v.y, v.z + oz))) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Keep only the corners: skip every point you can see past. */
    private static List<Vec3> smooth(Level l, Vec3 start, List<BlockPos> raw) {
        List<Vec3> out = new ArrayList<>();
        Vec3 from = start;
        int i = 0;
        while (i < raw.size()) {
            int far = i;
            for (int j = raw.size() - 1; j > i; j--) {
                if (clear(l, from, Vec3.atBottomCenterOf(raw.get(j)))) {
                    far = j;
                    break;
                }
            }
            Vec3 v = Vec3.atBottomCenterOf(raw.get(far));
            out.add(v);
            from = v;
            i = far + 1;
        }
        return out;
    }

    // ---- flying --------------------------------------------------------------------------------------------------

    public static void tick(Minecraft mc) {
        if (!running) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || !p.getAbilities().mayfly || !allowed(mc)) {
            stop(mc);
            return;
        }
        if (mc.gui.screen() != null) {
            keys(mc, false, false, false, false);
            return;
        }
        ticks++;
        if (p.position().distanceTo(goal) <= arrive) {
            status = "Arrived";
            stop(mc);
            return;
        }
        // take off: double tap jump
        if (!p.getAbilities().flying) {
            takeoff++;
            boolean down = takeoff == 1 || takeoff == 4;
            mc.options.keyJump.setDown(down);
            if (takeoff > 12) {
                takeoff = 0;
            }
            return;
        }
        takeoff = 0;
        if (at >= path.size()) {
            plan(mc, p);
        }
        Vec3 next = at < path.size() ? path.get(at) : goal;
        if (at == path.size() - 1) {
            next = goal;
        }
        Vec3 feet = p.position();
        double flat = Math.hypot(next.x - feet.x, next.z - feet.z);
        double dy = next.y - feet.y;
        if (flat < 0.8 && Math.abs(dy) < 0.9 && at < path.size() - 1) {
            at++;
            return;
        }
        // steer: yaw toward the point, a level-ish pitch (flying ignores pitch; this just looks natural)
        float[] a = Rotator.anglesTo(p.getEyePosition(), next.add(0, 1.2, 0));
        float pitch = Mth.clamp(a[1], -25f, 35f);
        if (Math.abs(Mth.wrapDegrees(a[0] - Rotator.goalYaw())) > 3f || !Rotator.active()) {
            Rotator.lookAt(a[0], pitch);
        }
        float off = Math.abs(Mth.wrapDegrees(a[0] - p.getYRot()));
        boolean fwd = flat > 0.4 && off < 50f;
        boolean up = dy > 0.4;
        boolean downK = dy < -0.4;
        keys(mc, fwd, up, downK, fwd && off < 15f && flat > 6);

        // stuck: barely moved for a second -> climb and re-plan
        if (ticks % 20 == 0) {
            if (lastPos != null && lastPos.distanceTo(feet) < 0.6) {
                stuck++;
                Log.log("fly", "stuck %d at %s", stuck, BlockPos.containing(feet));
                if (stuck >= 2) {
                    plan(mc, p);
                }
                if (stuck >= 6) {
                    status = "Stuck";
                    stop(mc);
                    return;
                }
            } else {
                stuck = 0;
            }
            lastPos = feet;
        }
    }

    private static void keys(Minecraft mc, boolean fwd, boolean up, boolean down, boolean sprint) {
        Options o = mc.options;
        o.keyUp.setDown(fwd);
        o.keyJump.setDown(up);
        o.keyShift.setDown(down);
        o.keySprint.setDown(sprint);
        o.keyLeft.setDown(false);
        o.keyRight.setDown(false);
        o.keyDown.setDown(false);
    }
}
