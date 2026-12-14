package com.ryclient.pathfinding.aotv;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicLongArray;

/**
 * Timing for the air flight's costly parts, so optimizing goes by real numbers: how often each ran, average and
 * worst time. Cheap enough to leave on (two clock reads per measured call). Shown and reset by /h airgo perf.
 */
public final class AirPerf {
    public static final int HOP = 0;
    public static final int RAY = 1;
    public static final int AHEAD = 2;
    public static final int CHECK = 3;
    public static final int ROUTE = 4;
    private static final String[] NAMES = {"hop search", "teleport ray", "look-ahead", "flight check", "route plan (background)"};

    // count, total ns, worst ns per part (atomic: the route plan runs on its own thread)
    private static final AtomicLongArray COUNT = new AtomicLongArray(NAMES.length);
    private static final AtomicLongArray TOTAL = new AtomicLongArray(NAMES.length);
    private static final AtomicLongArray WORST = new AtomicLongArray(NAMES.length);

    private AirPerf() {
    }

    public static long start() {
        return System.nanoTime();
    }

    public static void end(int part, long startedAt) {
        long ns = System.nanoTime() - startedAt;
        COUNT.incrementAndGet(part);
        TOTAL.addAndGet(part, ns);
        WORST.accumulateAndGet(part, ns, Math::max);
    }

    /** One line per part that ran since the last reset. */
    public static String report() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NAMES.length; i++) {
            long n = COUNT.get(i);
            if (n == 0) {
                continue;
            }
            sb.append(String.format(Locale.US, "%s: %d runs, avg %.3f ms, worst %.2f ms%n", NAMES[i], n,
                TOTAL.get(i) / (double) n / 1.0E6, WORST.get(i) / 1.0E6));
        }
        return sb.isEmpty() ? "Nothing timed yet: fly somewhere with /h airgo first." : sb.toString().trim();
    }

    public static void reset() {
        for (int i = 0; i < NAMES.length; i++) {
            COUNT.set(i, 0);
            TOTAL.set(i, 0);
            WORST.set(i, 0);
        }
    }
}
