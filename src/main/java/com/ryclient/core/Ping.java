package com.ryclient.core;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Ping {
    private static final Map<Integer, Long> sent = new ConcurrentHashMap<>();
    private static final ArrayDeque<Double> samples = new ArrayDeque<>();
    private static volatile double rtt = -1.0;

    private Ping() {
    }

    public static void sent(int var0) {
        if (sent.size() > 256) {
            sent.clear();
        }

        sent.put(var0, System.nanoTime());
    }

    public static void arrived(int var0) {
        long var1 = System.nanoTime();
        Long var3 = sent.remove(var0);
        sent.keySet().removeIf(var1x -> var1x <= var0);
        if (var3 != null) {
            double var4 = (var1 - var3) / 1000000.0;
            if (!(var4 < 2.0) && !(var4 > 3000.0)) {
                synchronized (samples) {
                    samples.addLast(var4);

                    while (samples.size() > 40) {
                        samples.removeFirst();
                    }

                    double[] var7 = samples.stream().mapToDouble(Double::doubleValue).toArray();
                    Arrays.sort(var7);
                    double var8 = var7[(int)Math.floor((var7.length - 1) * 0.2)];
                    rtt = rtt < 0.0 ? var8 : rtt + (var8 - rtt) * 0.3;
                }
            }
        }
    }

    /** Age of the oldest block action the server hasn't confirmed yet, in ms (0 if none). */
    public static long oldestPendingMs() {
        long oldest = Long.MAX_VALUE;
        for (Long t : sent.values()) {
            if (t < oldest) {
                oldest = t;
            }
        }
        return oldest == Long.MAX_VALUE ? 0L : (System.nanoTime() - oldest) / 1000000L;
    }

    /** Block actions sent that the server hasn't confirmed yet. */
    public static int pending() {
        return sent.size();
    }

    /** Forget unconfirmed actions older than this (leftovers from another world never get confirmed). */
    public static void dropOlderThan(long ms) {
        long cut = System.nanoTime() - ms * 1000000L;
        sent.values().removeIf(t -> t < cut);
    }

    public static boolean measured() {
        return rtt > 0.0;
    }

    public static int ms() {
        if (rtt > 0.0) {
            return (int)Math.round(rtt);
        } else {
            Minecraft var0 = Minecraft.getInstance();
            if (var0.getConnection() != null && var0.player != null) {
                PlayerInfo var1 = var0.getConnection().getPlayerInfo(var0.player.getUUID());
                int var2 = var1 == null ? 0 : var1.getLatency();
                return var2 > 5 ? var2 : 0;
            } else {
                return 0;
            }
        }
    }

    public static void reset() {
        rtt = -1.0;
        sent.clear();
        synchronized (samples) {
            samples.clear();
        }
    }
}
