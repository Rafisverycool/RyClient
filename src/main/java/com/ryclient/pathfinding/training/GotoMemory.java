package com.ryclient.pathfinding.training;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ryclient.core.Log;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * What /h goto has learned from its own failures, kept in ryclient/goto_memory.json:
 * blocks where walking got stuck (the path search avoids them), areas where flying went wrong (fly higher there, or
 * don't fly), areas where ground AOTV teleports went wrong (walk there), and targets nothing could reach.
 */
public final class GotoMemory {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Saved form. Keys are "x,y,z" for blocks and "ax,az" for 16x16 areas. */
    static final class Data {
        Map<String, Integer> stuck = new HashMap<>();
        Map<String, Integer> airFails = new HashMap<>();
        Map<String, Integer> airWins = new HashMap<>();
        Map<String, Integer> aotvFails = new HashMap<>();
        Map<String, Integer> badTargets = new HashMap<>();
        /** Per travel way: {blocks (straight line), seconds} over every trip that made it. */
        Map<String, double[]> speeds = new HashMap<>();
        /** Spots where "a mystical force" blocked abilities: {x, y, z}. */
        java.util.List<double[]> noAbility = new java.util.ArrayList<>();
    }

    private static Data data;
    /** Fast copy of {@code stuck} keyed by BlockPos.asLong(): the path search asks for it on every step it tries. */
    private static it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap stuckFast;
    private static boolean dirty;

    private GotoMemory() {
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("ryclient").resolve("goto_memory.json");
    }

    private static Data data() {
        if (data == null) {
            try {
                Path f = file();
                data = Files.exists(f) ? GSON.fromJson(Files.readString(f), Data.class) : null;
            } catch (Exception e) {
                Log.log("goto-train", "couldn't read goto_memory.json: %s", e);
            }
            if (data == null) {
                data = new Data();
            }
            if (data.speeds == null) {
                data.speeds = new HashMap<>();
            }
            if (data.noAbility == null) {
                data.noAbility = new java.util.ArrayList<>();
            }
        }
        return data;
    }

    public static void save() {
        if (!dirty || data == null) {
            return;
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(data));
            dirty = false;
        } catch (Exception e) {
            Log.log("goto-train", "couldn't save goto_memory.json: %s", e);
        }
    }

    public static void forget() {
        data = new Data();
        stuckFast = null;
        dirty = true;
        save();
    }

    static String block(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    static String area(Vec3 v) {
        return ((int) Math.floor(v.x) >> 4) + "," + ((int) Math.floor(v.z) >> 4);
    }

    private static void bump(Map<String, Integer> m, String k) {
        m.merge(k, 1, Integer::sum);
        dirty = true;
    }

    private static int get(Map<String, Integer> m, String k) {
        return m.getOrDefault(k, 0);
    }

    // ---- learning

    /** Walking got stuck here: the block you stood on and the 8 around it get a path cost from now on. */
    static void stuckAt(BlockPos feet) {
        bump(data().stuck, block(feet));
        stuckFast = null;
    }

    static void airFailed(Vec3 at) {
        bump(data().airFails, area(at));
    }

    static void airWorked(Vec3 from, Vec3 to) {
        bump(data().airWins, area(from));
        bump(data().airWins, area(to));
    }

    static void aotvFailed(Vec3 at) {
        bump(data().aotvFails, area(at));
    }

    static void badTarget(BlockPos target) {
        bump(data().badTargets, block(target));
    }

    // ---- using it

    /** Extra path cost for walking through a block where walking got stuck before (or right next to one). */
    public static double penalty(BlockPos pos) {
        if (stuckFast == null) {
            stuckFast = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
            for (Map.Entry<String, Integer> e : data().stuck.entrySet()) {
                String[] k = e.getKey().split(",");
                stuckFast.put(BlockPos.asLong(Integer.parseInt(k[0]), Integer.parseInt(k[1]), Integer.parseInt(k[2])), e.getValue().intValue());
            }
        }
        if (stuckFast.isEmpty()) {
            return 0.0;
        }
        int worst = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                worst = Math.max(worst, stuckFast.get(BlockPos.asLong(pos.getX() + dx, pos.getY(), pos.getZ() + dz)) * (dx == 0 && dz == 0 ? 2 : 1));
            }
        }
        return Math.min(24.0, worst * 3.0);
    }

    /** Net flying failures in this area (failures minus successes, never below 0). */
    private static int airTrouble(Vec3 at) {
        String k = area(at);
        return Math.max(0, get(data().airFails, k) - get(data().airWins, k));
    }

    /** Fly this many blocks higher than usual around here: 3 per net failure. */
    public static double airExtraHeight(Vec3 from, Vec3 to) {
        return 3.0 * Math.max(airTrouble(from), airTrouble(to));
    }

    /** Flying keeps failing around here even with the extra height: stay on the ground. */
    public static boolean noFly(Vec3 from, Vec3 to) {
        return airTrouble(from) >= 3 || airTrouble(to) >= 3;
    }

    /** Ground AOTV teleports went wrong here twice or more: just walk this area. */
    public static boolean noAotv(Vec3 at) {
        return get(data().aotvFails, area(at)) >= 2;
    }

    /** A trip by {@code way} made it: remember how fast, so the next route plan guesses better. */
    public static void ranTrip(String way, double blocks, double secs) {
        if (blocks < 5.0 || secs <= 0.0) {
            return;
        }
        double[] v = data().speeds.computeIfAbsent(way, k -> new double[2]);
        v[0] += blocks;
        v[1] += secs;
        dirty = true;
        save();
    }

    /**
     * Learned blocks per second for a travel way. Starts at {@code guess} and moves toward what trips actually did
     * (the guess counts like 20 seconds of trips, so a couple of odd runs can't swing it).
     */
    public static double speed(String way, double guess) {
        double[] v = data().speeds.get(way);
        if (v == null) {
            return guess;
        }
        return (v[0] + guess * 20.0) / (v[1] + 20.0);
    }

    /** A way that stopped short: counts the time it wasted (plus 2 s) against its speed, so it drops in the order. */
    public static void failedTrip(String way, double progressBlocks, double secs) {
        double[] v = data().speeds.computeIfAbsent(way, k -> new double[2]);
        v[0] += Math.max(0.0, progressBlocks);
        v[1] += Math.max(0.0, secs) + 2.0;
        dirty = true;
        save();
    }

    /** Remember an ability-blocking room at {@code at}; false when a spot this close is already known. */
    public static boolean noAbilityAt(Vec3 at) {
        for (double[] q : data().noAbility) {
            if (Math.abs(q[0] - at.x) < 3.0 && Math.abs(q[1] - at.y) < 3.0 && Math.abs(q[2] - at.z) < 3.0) {
                return false;
            }
        }
        data().noAbility.add(new double[]{at.x, at.y, at.z});
        dirty = true;
        save();
        return true;
    }

    /** Within 10 blocks across and 6 up/down of a spot where abilities were blocked. */
    public static boolean noAbility(Vec3 at) {
        for (double[] q : data().noAbility) {
            if (Math.hypot(q[0] - at.x, q[2] - at.z) < 10.0 && Math.abs(q[1] - at.y) < 6.0) {
                return true;
            }
        }
        return false;
    }

    static boolean isBadTarget(BlockPos p) {
        return get(data().badTargets, block(p)) > 0;
    }

    static String summary() {
        Data d = data();
        StringBuilder speeds = new StringBuilder();
        d.speeds.forEach((k, v) -> {
            if (!k.endsWith("-fix") && v[1] > 0.0) {
                speeds.append(String.format(java.util.Locale.US, ", %s %.1f b/s", k, v[0] / v[1]));
            }
        });
        return String.format("%d stuck spots, %d no-fly-or-fly-higher areas, %d walk-only areas, %d unreachable targets, %d no-ability rooms%s",
            d.stuck.size(), d.airFails.size(), (int) d.aotvFails.values().stream().filter(v -> v >= 2).count(), d.badTargets.size(), d.noAbility.size(), speeds);
    }
}
