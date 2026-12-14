package com.ryclient.rotation;

import com.ryclient.foraging.Forager;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Frame-by-frame rotation log while the foraging macro runs: one CSV per run in ryclient/rotlogs, so the camera's
 * movement can be read back exactly (what it aimed at, how far it turned each frame, and why a new turn started).
 *
 * Columns: ms since start, frame ms, yaw, pitch, turned this frame (yaw, pitch), goal yaw/pitch, curve end yaw/pitch,
 * move progress (0..1, <0 = reaction pause), flags (A active, D drifting, C correcting, S steering, G glide, P plain,
 * B blatant), forager phase, eye y, on ground, log being aimed at|point on it, event (why the goal changed this frame).
 */
public final class RotLog {
    private RotLog() {
    }

    private static BufferedWriter out;
    private static long t0;
    private static float lastYaw;
    private static float lastPitch;
    private static String event = "";
    private static int lines;

    /** Something happened to the goal this frame (a new turn, a bend of the current one, a correction...). */
    static void event(String e) {
        if (out != null) {
            event = event.isEmpty() ? e : event + "+" + e;
        }
    }

    static void frame(LocalPlayer p, long now, long dt) {
        if (!Forager.running() || p == null) {
            close();
            return;
        }
        try {
            if (out == null) {
                open();
                t0 = now;
                lastYaw = p.getYRot();
                lastPitch = p.getXRot();
            }
            if (out == null || lines > 200000) {
                return;
            }
            float yaw = p.getYRot();
            float pitch = p.getXRot();
            float prog = Rotator.moveDur <= 0 ? 1.0F : (float)(now - Rotator.moveStart) / (float)Rotator.moveDur;
            String flags = (Rotator.active ? "A" : "") + (Rotator.drifting ? "D" : "") + (Rotator.correcting ? "C" : "")
                + (Rotator.steering ? "S" : "") + (Rotator.glide ? "G" : "") + (PlainRotation.plain ? "P" : "")
                + (BlatantRotation.blatant() ? "B" : "");
            out.write(String.format(Locale.ROOT, "%d,%d,%.2f,%.2f,%.3f,%.3f,%.2f,%.2f,%.2f,%.2f,%.2f,%s,%s,%.2f,%s,%s,%s%n",
                now - t0, dt, yaw, pitch, yaw - lastYaw, pitch - lastPitch, Rotator.goalYaw, Rotator.goalPitch,
                Rotator.toYaw, Rotator.toPitch, Math.min(prog, 9.99F), flags, Forager.phaseName(), p.getEyeY(),
                p.onGround() ? "1" : "0", Forager.shotInfo(), event));
            lines++;
            lastYaw = yaw;
            lastPitch = pitch;
            event = "";
        } catch (Exception e) {
            close();
        }
    }

    private static void open() throws Exception {
        Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("ryclient").resolve("rotlogs");
        Files.createDirectories(dir);
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> old = s.filter(f -> f.getFileName().toString().endsWith(".csv")).sorted(Comparator.comparing(Path::toString)).toList();
            for (int i = 0; i < old.size() - 9; i++) {
                Files.deleteIfExists(old.get(i)); // keep the last 10 runs
            }
        }
        Path f = dir.resolve("rot-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMdd-HHmmss")) + ".csv");
        out = Files.newBufferedWriter(f, StandardCharsets.UTF_8);
        out.write("ms,dt,yaw,pitch,dyaw,dpitch,goalYaw,goalPitch,endYaw,endPitch,progress,flags,phase,eyeY,ground,log|aim,event\n");
        lines = 0;
        event = "";
    }

    private static void close() {
        if (out != null) {
            try {
                out.close();
            } catch (Exception ignored) {
            }
            out = null;
        }
    }
}
