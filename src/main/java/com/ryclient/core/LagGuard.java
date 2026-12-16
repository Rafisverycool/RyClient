package com.ryclient.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * Notices when the server is lagging, so the nuker can stop sending block packets until it recovers.
 *
 * Why: while the server is frozen the client keeps sending a break packet every tick. When the server catches up it
 * handles that whole backlog in one go, which looks like dozens of blocks broken in a single tick (or blocks broken
 * faster than possible) and gets flagged by the anticheat. Pausing during lag means nothing piles up.
 *
 * Three signs of lag, any one is enough:
 *  - no world-time packet for a while (the server sends one every second while it ticks normally)
 *  - measured TPS low (from how fast the server's game time advances against real time)
 *  - block actions we sent not confirmed by the server for much longer than our ping
 * After lag ends it waits until everything has been calm for RESUME_MS before letting the nuker go again.
 */
public final class LagGuard {
    /** No world-time packet for this long = the server stopped ticking (normal gap is ~1000 ms). */
    private static final long FREEZE_MS = 1600L;
    /** TPS under this starts a pause, and it must climb back to RECOVER_TPS to end it. */
    private static final double LOW_TPS = 15.0;
    private static final double RECOVER_TPS = 17.5;
    /** Calm needed after lag before nuking again. */
    private static final long RESUME_MS = 1500L;
    /** Pause right after joining or switching worlds (servers are often laggy right after a warp). */
    private static final long JOIN_GRACE_MS = 2000L;
    /** Unconfirmed block actions older than this are leftovers (e.g. from another world), not lag. */
    private static final long STALE_MS = 10000L;

    private static volatile long lastTimeMs;
    private static volatile long lastGame;
    private static volatile double tps = 20.0;

    private static ClientLevel lastLevel;
    private static long joinedMs;
    private static long lastLagMs;
    private static boolean lowTps;
    public static String reason = "";

    private LagGuard() {
    }

    /** Called from the world-time packet (network thread). */
    public static void onServerTime(long game) {
        long now = System.currentTimeMillis();
        long last = lastTimeMs;
        if (last > 0L && now - last > 400L && game > lastGame) {
            double t = Math.clamp((game - lastGame) * 1000.0 / (now - last), 0.0, 20.0);
            tps = tps + (t - tps) * 0.4;
        }
        lastGame = game;
        lastTimeMs = now;
    }

    public static double tps() {
        return tps;
    }

    /** True while the server is lagging or hasn't been calm for long enough yet. Call once per client tick. */
    public static boolean lagging(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            joinedMs = now;
            lastTimeMs = 0L;
            tps = 20.0;
            lowTps = false;
            Ping.reset();
        }
        Ping.dropOlderThan(STALE_MS);

        String why = check(now);
        if (why != null) {
            lastLagMs = now;
            reason = why;
            return true;
        }
        if (now - lastLagMs < RESUME_MS) {
            reason = "waiting for the server to settle";
            return true;
        }
        reason = "";
        return false;
    }

    private static String check(long now) {
        if (now - joinedMs < JOIN_GRACE_MS) {
            return "just joined";
        }
        long last = lastTimeMs;
        if (last > 0L && now - last > FREEZE_MS) {
            return "server not ticking (" + (now - last) + " ms)";
        }
        lowTps = lowTps ? tps < RECOVER_TPS : tps < LOW_TPS;
        if (lowTps) {
            return String.format("low TPS (%.1f)", tps);
        }
        int ping = Ping.ms();
        long limit = Math.max(600L, ping * 3L + 200L);
        long oldest = Ping.oldestPendingMs();
        if (oldest > limit) {
            return "breaks not confirmed (" + oldest + " ms)";
        }
        return null;
    }
}
