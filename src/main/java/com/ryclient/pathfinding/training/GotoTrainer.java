package com.ryclient.pathfinding.training;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.pathfinding.aotv.AirGo;
import com.ryclient.pathfinding.aotv.AotvGo;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * /h goto random: keeps sending /h goto (auto) to random spots up to 200 blocks from where you started it, writes
 * every trial to one log file per run (ryclient/goto_training/), and learns from what went wrong (see GotoMemory).
 */
public final class GotoTrainer {
    static final int RADIUS = 200;
    private static final int TRIAL_TICKS = 3600;

    private static boolean running;
    private static int limit;
    private static Vec3 center;
    private static BlockPos target;
    private static Vec3 trialFrom;
    private static int trial;
    private static int ok;
    private static int trialTicks;
    private static int gap;
    private static int seenRetries;
    private static boolean sawAir;
    private static boolean sawAotv;
    private static boolean active;
    private static String lastWhy;
    private static long runStart;
    private static long trialStart;
    private static final List<String> events = new ArrayList<>();
    private static final Map<String, Integer> failures = new LinkedHashMap<>();
    private static BufferedWriter out;
    private static Path file;

    private GotoTrainer() {
    }

    public static boolean running() {
        return running;
    }

    public static void start(Minecraft mc, int count) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        stop(mc, null);
        GoTo.stop(mc, null);
        running = true;
        limit = count;
        center = p.position();
        trial = 0;
        ok = 0;
        gap = 0;
        active = false;
        failures.clear();
        runStart = System.currentTimeMillis();
        openFile();
        write(String.format(Locale.US, "goto training started at %s, random targets up to %d blocks from %.1f %.1f %.1f",
            LocalDateTime.now(), RADIUS, center.x, center.y, center.z));
        write("memory so far: " + GotoMemory.summary());
        write("");
        AltarMacro.say(mc, ChatFormatting.AQUA, "Goto training: random targets up to " + RADIUS + " blocks out"
            + (count > 0 ? ", " + count + " trials" : ", until you stop it") + ". /h goto stop (or press a key) to end. Log: " + file.getFileName());
    }

    public static void stop(Minecraft mc, String why) {
        if (!running) {
            return;
        }
        running = false;
        if (active) {
            active = false;
            com.ryclient.pathfinding.route.Trip.stop(mc, null);
            com.ryclient.pathfinding.route.HybridGo.stop(mc, null);
            GoTo.stop(mc, null);
            AotvGo.stop(mc, null);
            AirGo.stop(mc, null);
            write(String.format(Locale.US, "#%d cut short: %s", trial, why == null ? "stopped" : why));
        }
        String sum = summaryLine();
        write("");
        write("=== " + sum);
        write("ended because: " + (why == null ? "stopped" : why));
        write("memory now: " + GotoMemory.summary());
        closeFile();
        GotoMemory.save();
        AltarMacro.say(mc, ChatFormatting.GREEN, "Goto training done: " + sum + ". Full log: ryclient/goto_training/" + file.getFileName());
    }

    // ---- reports from the movers

    static void noteStop(String why) {
        if (running && why != null) {
            lastWhy = why;
        }
    }

    static void noteEvent(String what) {
        if (running && active) {
            events.add(String.format(Locale.US, "%.1fs %s at %s", (System.currentTimeMillis() - trialStart) / 1000.0, what, Log.p(BlockPos.containing(TravelReport.here()))));
        }
    }

    // ---- the loop

    public static void tick(Minecraft mc) {
        if (!running) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            stop(mc, "left the world");
            return;
        }
        if (!active) {
            if (gap > 0) {
                gap--;
                return;
            }
            if (limit > 0 && trial >= limit) {
                stop(mc, "did all " + limit + " trials");
                return;
            }
            nextTrial(mc, p);
            return;
        }

        trialTicks++;
        if (AirGo.running()) {
            sawAir = true;
        }
        if (AotvGo.running()) {
            sawAotv = true;
        }
        int retries = Walker.retries();
        if (retries > seenRetries) {
            GotoMemory.stuckAt(p.blockPosition());
            noteEvent("walking got stuck, new route");
        }
        seenRetries = retries;

        boolean moving = com.ryclient.pathfinding.route.Trip.running() || com.ryclient.pathfinding.route.HybridGo.running()
            || GoTo.running() || AotvGo.running() || AirGo.running() || WarpTo.running();
        if (moving && trialTicks > TRIAL_TICKS) {
            GotoMemory.stuckAt(p.blockPosition());
            lastWhy = "took over 3 minutes";
            com.ryclient.pathfinding.route.Trip.stop(mc, null);
            com.ryclient.pathfinding.route.HybridGo.stop(mc, null);
            GoTo.stop(mc, null);
            AotvGo.stop(mc, null);
            AirGo.stop(mc, null);
            WarpTo.stop(mc, null);
            moving = false;
        }
        if (!moving) {
            finishTrial(mc, p);
        }
    }

    private static void nextTrial(Minecraft mc, LocalPlayer p) {
        BlockPos t = RandomTarget.pick(mc.level, center, RADIUS, p.position());
        if (t == null) {
            stop(mc, "couldn't find a loaded spot with a block under it (go closer to the start?)");
            return;
        }
        trial++;
        target = t;
        trialFrom = p.position();
        trialTicks = 0;
        trialStart = System.currentTimeMillis();
        sawAir = false;
        sawAotv = false;
        lastWhy = null;
        events.clear();
        seenRetries = 0;
        active = true;
        Log.log("goto-train", "trial %d: %s -> %s", trial, Log.p(p.blockPosition()), Log.p(t));
        GoTo.travel(mc, t, "auto");
        if (AirGo.running()) {
            sawAir = true;
        }
        if (AotvGo.running()) {
            sawAotv = true;
        }
        events.add("options, fastest first: " + com.ryclient.pathfinding.route.Trip.plan()
            + (AirGo.lastChoice.isEmpty() ? "" : "  [air: " + AirGo.lastChoice + "]"));
    }

    private static void finishTrial(Minecraft mc, LocalPlayer p) {
        active = false;
        double secs = (System.currentTimeMillis() - trialStart) / 1000.0;
        Vec3 goal = Vec3.atBottomCenterOf(target);
        double left = p.position().distanceTo(goal);
        boolean made = left < 3.0;
        String how = com.ryclient.pathfinding.route.Trip.history().isEmpty() ? (sawAir ? "air" : sawAotv ? "ground aotv" : "walk/ether")
            : com.ryclient.pathfinding.route.Trip.history();
        if (lastWhy != null && lastWhy.contains("took over")) {
            write(String.format(Locale.US, "#%d %s -> %s (%s): you took over", trial, Log.p(BlockPos.containing(trialFrom)), Log.p(target), how));
            stop(mc, "you took over");
            return;
        }
        if (made) {
            ok++;
            if (sawAir) {
                GotoMemory.airWorked(trialFrom, goal);
            }
        } else {
            String why = lastWhy == null ? "stopped " + Math.round(left) + " blocks short" : lastWhy;
            failures.merge(kind(why), 1, Integer::sum);
            if (why.contains("No path") || why.contains("no walking path")) {
                GotoMemory.badTarget(target);
            } else if (sawAir) {
                GotoMemory.airFailed(p.position());
            } else {
                GotoMemory.stuckAt(p.blockPosition());
            }
            lastWhy = why;
        }
        write(String.format(Locale.US, "#%d %s -> %s (%.0f blocks) by %s: %s in %.1fs%s",
            trial, Log.p(BlockPos.containing(trialFrom)), Log.p(target), trialFrom.distanceTo(goal), how,
            made ? "OK" : "FAILED (" + lastWhy + ")", secs, made ? "" : String.format(Locale.US, ", ended %.1f blocks away at %s", left, Log.p(p.blockPosition()))));
        for (String e : events) {
            write("    " + e);
        }
        GotoMemory.save();
        gap = 20;
    }

    private static String kind(String why) {
        String w = why.toLowerCase(Locale.ROOT);
        if (w.contains("no path") || w.contains("no walking path")) {
            return "no path";
        }
        if (w.contains("3 minutes") || w.contains("gave up")) {
            return "too slow / stuck";
        }
        if (w.contains("teleport")) {
            return "teleports not happening";
        }
        if (w.contains("short")) {
            return "stopped short";
        }
        return why.length() > 40 ? why.substring(0, 40) : why;
    }

    private static String summaryLine() {
        long mins = (System.currentTimeMillis() - runStart) / 60000L;
        StringBuilder b = new StringBuilder(String.format(Locale.US, "%d/%d trials made it in %d min", ok, trial, mins));
        if (!failures.isEmpty()) {
            b.append(" (fails: ");
            failures.forEach((k, v) -> b.append(k).append(" x").append(v).append(", "));
            b.setLength(b.length() - 2);
            b.append(")");
        }
        return b.toString();
    }

    // ---- the run's log file

    private static void openFile() {
        try {
            Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("ryclient").resolve("goto_training");
            Files.createDirectories(dir);
            file = dir.resolve("training_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".log");
            out = Files.newBufferedWriter(file);
        } catch (Exception e) {
            out = null;
            Log.log("goto-train", "couldn't open training log: %s", e);
        }
    }

    private static void write(String line) {
        Log.log("goto-train", "%s", line);
        if (out != null) {
            try {
                out.write(line);
                out.newLine();
                out.flush();
            } catch (Exception e) {
                out = null;
            }
        }
    }

    private static void closeFile() {
        if (out != null) {
            try {
                out.close();
            } catch (Exception ignored) {
            }
            out = null;
        }
    }
}
