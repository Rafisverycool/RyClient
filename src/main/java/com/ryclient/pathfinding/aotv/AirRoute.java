package com.ryclient.pathfinding.aotv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The whole cruise planned up front as one smooth curve, in the background while you climb. A search over 4-block
 * columns of the map (using each column's height, never single blocks) weighs going round a mountain against going
 * over it, then the line is rounded off and the height eased in early, so the flight makes long, steady arcs instead
 * of deciding hop by hop. The hop search still checks every teleport; this only says where to head.
 */
final class AirRoute {
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RyClient air route");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    /** Biggest grid searched; longer flights use bigger cells instead. */
    private static final int MAX_CELLS = 180;

    private static Future<List<Vec3>> job;
    /** What the current (or running) plan is for, so a takeoff right after the fly-or-walk check reuses it. */
    private static Vec3 planned;
    private static Vec3 plannedFrom;
    private static List<Vec3> route;
    /** Where on the curve you were last time: you only ever move along it, so the next look starts here. */
    private static int hint;

    private AirRoute() {
    }

    /** Starts planning from {@code from} to {@code to}, flying {@code gap} blocks over the ground, never above maxY. */
    static void begin(Level level, Vec3 from, Vec3 to, double gap, double maxY) {
        clear();
        job = EXEC.submit(() -> {
            long t = AirPerf.start();
            try {
                return compute(level, from, to, gap, maxY);
            } finally {
                AirPerf.end(AirPerf.ROUTE, t);
            }
        });
        planned = to;
        plannedFrom = from;
    }

    /** Already planned (or planning) a flight to {@code to} from within a few blocks of {@code from}. */
    static boolean has(Vec3 from, Vec3 to) {
        return (job != null || route != null) && planned != null && planned.distanceTo(to) < 1.0
            && plannedFrom != null && plannedFrom.distanceTo(from) < 6.0;
    }

    static void clear() {
        planned = null;
        plannedFrom = null;
        if (job != null) {
            job.cancel(true);
        }
        job = null;
        route = null;
        hint = 0;
    }

    /** The planned curve once it's ready, else null (the hop search then heads straight for the target). */
    static List<Vec3> route() {
        if (route == null && job != null && job.isDone()) {
            try {
                route = job.get();
            } catch (Exception e) {
                route = List.of();
            }
            job = null;
        }
        return route == null || route.size() < 2 ? null : route;
    }

    /**
     * The point {@code ahead} blocks further along the curve than the part of it you're nearest to: what to steer at.
     * Null when there's no curve yet.
     */
    static Vec3 aim(Vec3 pos, double ahead) {
        List<Vec3> r = route();
        if (r == null) {
            return null;
        }
        int near = Math.min(hint, r.size() - 1);
        double best = Double.MAX_VALUE;
        // look a little back and well ahead of last time instead of along the whole curve
        for (int i = Math.max(0, hint - 8); i < Math.min(r.size(), hint + 64); i++) {
            double d = StraightStretch.flat(pos, r.get(i));
            if (d < best) {
                best = d;
                near = i;
            }
        }
        hint = near;
        double left = ahead;
        for (int i = near; i < r.size() - 1; i++) {
            Vec3 a = r.get(i);
            Vec3 b = r.get(i + 1);
            double seg = StraightStretch.flat(a, b);
            if (seg >= left) {
                return a.lerp(b, seg < 1.0E-6 ? 1.0 : left / seg);
            }
            left -= seg;
        }
        return r.get(r.size() - 1);
    }

    private static List<Vec3> compute(Level level, Vec3 from, Vec3 to, double gap, double maxY) {
        double len = StraightStretch.flat(from, to);
        double margin = Math.max(48.0, len * 0.35);
        double minX = Math.min(from.x, to.x) - margin;
        double minZ = Math.min(from.z, to.z) - margin;
        double spanX = Math.abs(to.x - from.x) + margin * 2.0;
        double spanZ = Math.abs(to.z - from.z) + margin * 2.0;
        double cell = Math.max(4.0, Math.ceil(Math.max(spanX, spanZ) / MAX_CELLS));
        int w = (int) Math.ceil(spanX / cell) + 1;
        int h = (int) Math.ceil(spanZ / cell) + 1;

        // height you'd fly at over each cell: its highest column (5 samples) plus the gap
        double[] need = new double[w * h];
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                if (Thread.currentThread().isInterrupted()) {
                    return List.of();
                }
                double cx = minX + (i + 0.5) * cell;
                double cz = minZ + (j + 0.5) * cell;
                int hi = Integer.MIN_VALUE;
                double q = cell * 0.45;
                double[][] pts = {{cx, cz}, {cx - q, cz - q}, {cx + q, cz - q}, {cx - q, cz + q}, {cx + q, cz + q}};
                boolean unknown = false;
                for (double[] pt : pts) {
                    int x = (int) Math.floor(pt[0]);
                    int z = (int) Math.floor(pt[1]);
                    if (!level.hasChunk(x >> 4, z >> 4)) {
                        unknown = true;
                        continue;
                    }
                    hi = Math.max(hi, FlightCheck.top(level, x, z));
                }
                // not loaded: assume it's no lower than the higher end (the in-flight checks see it once it loads)
                double floor = Math.max(from.y, to.y) + gap;
                need[i + j * w] = Math.min(maxY, hi == Integer.MIN_VALUE || unknown ? Math.max(floor, hi + gap) : hi + gap);
            }
        }

        int sx = clamp((int) ((from.x - minX) / cell), w);
        int sz = clamp((int) ((from.z - minZ) / cell), h);
        int gx = clamp((int) ((to.x - minX) / cell), w);
        int gz = clamp((int) ((to.z - minZ) / cell), h);
        int start = sx + sz * w;
        int goal = gx + gz * w;

        // A*: flat distance, plus climbing (costly) and dropping (a little), so a big detour only wins over a big climb
        double[] g = new double[w * h];
        Arrays.fill(g, Double.MAX_VALUE);
        int[] prev = new int[w * h];
        Arrays.fill(prev, -1);
        boolean[] shut = new boolean[w * h];
        PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        g[start] = 0.0;
        open.add(new double[]{dist(sx, sz, gx, gz) * cell, start});
        int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        while (!open.isEmpty()) {
            int cur = (int) open.poll()[1];
            if (shut[cur]) {
                continue;
            }
            if (cur == goal) {
                break;
            }
            shut[cur] = true;
            int ci = cur % w;
            int cj = cur / w;
            for (int[] d : nb) {
                int ni = ci + d[0];
                int nj = cj + d[1];
                if (ni < 0 || nj < 0 || ni >= w || nj >= h) {
                    continue;
                }
                int nx = ni + nj * w;
                if (shut[nx]) {
                    continue;
                }
                double up = need[nx] - need[cur];
                double cost = (d[0] != 0 && d[1] != 0 ? 1.4142 : 1.0) * cell + Math.max(0.0, up) * 1.6 + Math.max(0.0, -up) * 0.3;
                double ng = g[cur] + cost;
                if (ng < g[nx]) {
                    g[nx] = ng;
                    prev[nx] = cur;
                    open.add(new double[]{ng + dist(ni, nj, gx, gz) * cell, nx});
                }
            }
        }
        if (prev[goal] < 0 && goal != start) {
            return List.of();
        }

        List<Integer> cells = new ArrayList<>();
        for (int c = goal; c >= 0; c = c == start ? -1 : prev[c]) {
            cells.add(c);
        }
        Collections.reverse(cells);
        int n = cells.size();
        double[] xs = new double[n];
        double[] zs = new double[n];
        double[] ys = new double[n];
        for (int k = 0; k < n; k++) {
            int c = cells.get(k);
            xs[k] = minX + (c % w + 0.5) * cell;
            zs[k] = minZ + (c / w + 0.5) * cell;
            ys[k] = need[c];
        }
        xs[0] = from.x;
        zs[0] = from.z;
        xs[n - 1] = to.x;
        zs[n - 1] = to.z;

        // height: ease in early (look a few cells ahead for the highest point), then smooth, never below what's needed
        double[] eased = new double[n];
        for (int k = 0; k < n; k++) {
            double m = ys[k];
            for (int t = Math.max(0, k - 3); t <= Math.min(n - 1, k + 3); t++) {
                m = Math.max(m, ys[t]);
            }
            eased[k] = m;
        }
        double[] alt = new double[n];
        for (int k = 0; k < n; k++) {
            double sum = 0.0;
            int cnt = 0;
            for (int t = Math.max(0, k - 3); t <= Math.min(n - 1, k + 3); t++) {
                sum += eased[t];
                cnt++;
            }
            alt[k] = Math.min(maxY, Math.max(ys[k], sum / cnt));
        }

        // round off the grid's corners (two passes of corner cutting), ends kept where they are
        List<Vec3> pts = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            pts.add(new Vec3(xs[k], alt[k], zs[k]));
        }
        for (int pass = 0; pass < 2 && pts.size() > 2; pass++) {
            List<Vec3> out = new ArrayList<>();
            out.add(pts.get(0));
            for (int k = 0; k < pts.size() - 1; k++) {
                Vec3 a = pts.get(k);
                Vec3 b = pts.get(k + 1);
                Vec3 q = a.lerp(b, 0.25);
                Vec3 r = a.lerp(b, 0.75);
                // corner cutting can dip the height between two cells: keep the higher of the two ends
                double y = Math.max(a.y, b.y);
                out.add(new Vec3(q.x, y, q.z));
                out.add(new Vec3(r.x, y, r.z));
            }
            out.add(pts.get(pts.size() - 1));
            pts = out;
        }
        return List.copyOf(pts);
    }

    private static int clamp(int v, int n) {
        return Math.max(0, Math.min(n - 1, v));
    }

    private static double dist(int ax, int az, int bx, int bz) {
        return Math.hypot(ax - bx, az - bz);
    }
}
