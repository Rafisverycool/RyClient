package com.ryclient.pathfinding.training;

import com.ryclient.core.Log;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.pathfinding.aotv.AirGo;
import com.ryclient.pathfinding.aotv.AotvGo;
import com.ryclient.pathfinding.route.HybridGo;
import com.ryclient.pathfinding.route.Trip;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * One log file per /h goto (ryclient/goto_logs/): the route options, every attempt, every hop (where it aimed,
 * where it should land, where it actually landed), stuck spots, and how it ended. During /h goto random the same
 * lines go into the training log instead.
 */
public final class GotoRunLog {
    private static boolean active;
    private static BufferedWriter out;
    private static Path file;
    private static BlockPos goal;
    private static Vec3 from;
    private static String mode;
    private static long startedAt;
    private static int quiet;
    private static int seenRetries;

    private GotoRunLog() {
    }

    /** A /h goto started. Nested starts (a trip switching ways) just carry on in the same file. */
    public static void begin(String how, Vec3 start, BlockPos to) {
        if (active) {
            return;
        }
        active = true;
        mode = how;
        from = start;
        goal = to;
        startedAt = System.currentTimeMillis();
        quiet = 0;
        seenRetries = 0;
        if (GotoTrainer.running()) {
            return; // training has its own file
        }
        try {
            Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("ryclient").resolve("goto_logs");
            Files.createDirectories(dir);
            file = dir.resolve("goto_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + "_" + how + ".log");
            out = Files.newBufferedWriter(file);
            write(String.format(Locale.US, "/h goto %s: %s -> %s (%.0f blocks) at %s", how, Log.p(BlockPos.containing(start)), Log.p(to),
                start.distanceTo(Vec3.atBottomCenterOf(to)), LocalDateTime.now()));
            write("memory: " + GotoMemory.summary());
        } catch (Exception e) {
            out = null;
        }
    }

    /** Something worth knowing happened on the way. */
    public static void note(String line) {
        if (!active) {
            return;
        }
        String at = String.format(Locale.US, "+%.1fs %s", (System.currentTimeMillis() - startedAt) / 1000.0, line);
        Log.log("goto-run", "%s", line);
        if (GotoTrainer.running()) {
            GotoTrainer.noteEvent(line);
        }
        write("  " + at);
    }

    public static void tick(Minecraft mc) {
        if (!active) {
            return;
        }
        LocalPlayer p = mc.player;
        int r = Walker.retries();
        if (r > seenRetries && p != null) {
            note("walking got stuck at " + Log.p(p.blockPosition()) + ", new route");
        }
        seenRetries = r;
        boolean moving = Trip.running() || HybridGo.running() || GoTo.running() || AotvGo.running() || AirGo.running() || WarpTo.running();
        if (moving) {
            quiet = 0;
            return;
        }
        if (++quiet < 3) {
            return; // give a hand-off between ways a moment
        }
        active = false;
        double secs = (System.currentTimeMillis() - startedAt) / 1000.0;
        double left = p == null ? -1.0 : p.position().distanceTo(Vec3.atBottomCenterOf(goal));
        String why = TravelReport.lastStop;
        write(String.format(Locale.US, "result: %s in %.1f s, ended %.1f blocks from the target%s%s",
            left >= 0.0 && left < 3.0 ? "OK" : "FAILED", secs, left,
            Trip.history().isEmpty() || !mode.equals("auto") ? "" : ", tried: " + Trip.history(),
            why == null || left < 3.0 ? "" : ", last reason: " + why));
        if (out != null) {
            try {
                out.close();
            } catch (Exception ignored) {
            }
            out = null;
        }
    }

    private static void write(String line) {
        if (out == null) {
            return;
        }
        try {
            out.write(line);
            out.newLine();
            out.flush();
        } catch (Exception e) {
            out = null;
        }
    }
}
