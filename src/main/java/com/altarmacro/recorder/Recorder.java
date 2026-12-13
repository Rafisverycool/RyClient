package com.altarmacro.recorder;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.Vec3;

public final class Recorder {
    private static final Gson GSON = new GsonBuilder().create();
    private static final Path DIR = FabricLoader.getInstance().getGameDir().resolve("hearth").resolve("recordings");
    private static final Path OLD_DIR = FabricLoader.getInstance().getConfigDir().resolve("hearth").resolve("recordings");
    private static boolean migrated;
    private static Recorder.Recording rec;
    private static final Map<String, Integer> recIndex = new HashMap<>();
    private static final List<Recorder.Ev> pending = new ArrayList<>();
    private static boolean lastWasContainer;
    private static int countdown = -1;
    private static String countdownName;
    private static Recorder.Recording play;
    private static int pos;
    private static int waited;
    private static boolean loop;
    private static float[] track;
    private static float yawShift;
    private static float fromY;
    private static float fromP;
    private static final float BLEND_TICKS = 8.0F;
    private static final Set<String> touched = new HashSet<>();
    private static final Map<KeyMapping, Integer> lastCounts = new HashMap<>();
    private static float[] rot = new float[3072];
    private static int rotLen;
    private static long lastSampleNanos;
    private static final Field CLICK_COUNT;
    private static final Field HOVERED_SLOT;
    private static float[] posBuf;
    private static int posLen;
    private static boolean walking;
    private static String routeName;
    private static Recorder.Recording routeRec;
    private static long routeLoaded;
    private static double playOx;
    private static double playOy;
    private static double playOz;
    private static final Map<String, Recorder.Info> INFO_CACHE;
    private static long listedAt;
    private static final Map<String, Entry<Long, Recorder.Info>> FILE_CACHE;

    private static void migrate() {
        if (!migrated) {
            migrated = true;
            if (Files.isDirectory(OLD_DIR)) {
                try {
                    Files.createDirectories(DIR);

                    try (Stream<Path> var0 = Files.list(OLD_DIR)) {
                        for (Path var2 : var0.filter(var0x -> var0x.toString().endsWith(".json")).toList()) {
                            Path var3 = DIR.resolve(var2.getFileName().toString());
                            if (!Files.exists(var3)) {
                                Files.move(var2, var3);
                            }
                        }
                    }
                } catch (IOException var61) {
                    AltarMacroClient.LOGGER.warn("Couldn't move old recordings to {}: {}", DIR, var61.toString());
                }
            }
        }
    }

    public static Path folder() {
        migrate();
        return DIR;
    }

    private Recorder() {
    }

    private static MacroConfig.RecCfg opts() {
        MacroConfig var0 = AltarMacroClient.config();
        return var0 != null && var0.rec != null ? var0.rec : new MacroConfig.RecCfg();
    }

    public static boolean recording() {
        return rec != null;
    }

    public static boolean playing() {
        return play != null;
    }

    public static boolean countingDown() {
        return countdown >= 0;
    }

    public static int countdownSeconds() {
        return (countdown + 19) / 20;
    }

    public static int recordTicks() {
        return rec == null ? 0 : rec.frames.size();
    }

    public static String playingName() {
        return play == null ? "" : play.name;
    }

    public static int playPos() {
        return pos;
    }

    public static int playLength() {
        return play == null ? 0 : play.frames.size();
    }

    public static boolean looping() {
        return loop;
    }

    public static String clock(int var0) {
        int var1 = var0 / 20;
        return var1 / 60 + ":" + String.format(Locale.ROOT, "%02d", var1 % 60);
    }

    public static String autoName() {
        return "rec-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMdd-HHmmss"));
    }

    public static String clean(String var0) {
        String var1 = var0 == null ? "" : var0.trim().replaceAll("[^A-Za-z0-9_\\-]+", "_");
        return var1.length() > 40 ? var1.substring(0, 40) : var1;
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        if (var0.player != null) {
            var0.player.sendSystemMessage(Component.literal("[Hearth] ").withStyle(ChatFormatting.GOLD).append(Component.literal(var2).withStyle(var1)));
        }
    }

    private static boolean skip(Minecraft var0, KeyMapping var1) {
        if (AltarMacroClient.isOwnMapping(var1)) {
            return true;
        } else if (var1.getName().startsWith("key.debug")) {
            return true;
        } else if (var1 != var0.options.keyChat && var1 != var0.options.keyCommand && var1 != var0.options.keyScreenshot && var1 != var0.options.keyFullscreen) {
            for (KeyMapping var5 : var0.options.keyHotbarSlots) {
                if (var1 == var5) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    private static int clicks(KeyMapping var0) {
        if (CLICK_COUNT == null) {
            return 0;
        } else {
            try {
                return CLICK_COUNT.getInt(var0);
            } catch (IllegalAccessException var2) {
                return 0;
            }
        }
    }

    private static void addClicks(KeyMapping var0, int var1) {
        if (CLICK_COUNT != null && var1 > 0) {
            try {
                CLICK_COUNT.setInt(var0, CLICK_COUNT.getInt(var0) + var1);
            } catch (IllegalAccessException var3) {
            }
        }
    }

    public static void startCountdown(Minecraft var0, String var1) {
        if (recording() || playing()) {
            stopAll(var0);
        }

        countdownName = var1;
        countdown = Math.max(0, Math.min(10, opts().countdown)) * 20;
    }

    public static void startRecording(Minecraft var0, String var1) {
        if (var0.player != null) {
            stopPlayback(var0, false);
            countdown = -1;
            var1 = clean(var1);
            if (var1.isEmpty()) {
                var1 = autoName();
            }

            rec = new Recorder.Recording();
            rec.name = var1;
            rec.created = System.currentTimeMillis();
            rec.noCam = !opts().camera;
            rec.noSlot = !opts().hotbar;
            recIndex.clear();
            pending.clear();
            lastCounts.clear();

            for (KeyMapping var5 : var0.options.keyMappings) {
                lastCounts.put(var5, clicks(var5));
            }

            rotLen = 0;
            lastSampleNanos = 0L;
            posLen = 0;
            rec.hasStart = true;
            rec.sx = var0.player.getX();
            rec.sy = var0.player.getY();
            rec.sz = var0.player.getZ();
            lastWasContainer = var0.gui.screen() instanceof AbstractContainerScreen;
            say(var0, ChatFormatting.RED, "● Recording \"" + var1 + "\". Stop with /hearth record stop or the panic key.");
        }
    }

    public static void stopRecording(Minecraft var0) {
        stopRecording(var0, true);
    }

    public static void stopRecording(Minecraft var0, boolean var1) {
        if (rec != null) {
            Recorder.Recording var2 = rec;
            rec = null;
            if (rotLen > 0 && !var2.noCam) {
                var2.r = Arrays.copyOf(rot, rotLen);
            }

            var2.pos = Arrays.copyOf(posBuf, Math.min(posLen, var2.frames.size() * 3));

            while (var2.frames.size() > 1) {
                Recorder.Frame var3 = var2.frames.get(var2.frames.size() - 1);
                if (var3.d != null && var3.d.length > 0 || var3.c != null || var3.e != null) {
                    break;
                }

                var2.frames.remove(var2.frames.size() - 1);
            }

            if (var2.pos.length > var2.frames.size() * 3) {
                var2.pos = Arrays.copyOf(var2.pos, var2.frames.size() * 3);
            }

            save(var2);
            say(var0, ChatFormatting.GREEN, "Saved \"" + var2.name + "\" (" + clock(var2.frames.size()) + ").");
            if (var1 && var0.player != null) {
                var0.gui.setScreen(new RenameRecordingScreen(var2.name, var0.gui.screen()));
            }
        }
    }

    private static int index(String var0) {
        return recIndex.computeIfAbsent(var0, var0x -> {
            rec.keys.add(var0x);
            return rec.keys.size() - 1;
        });
    }

    private static void capture(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        Recorder.Frame var2 = new Recorder.Frame();
        var2.y = var1.getYRot();
        var2.p = var1.getXRot();
        var2.s = var1.getInventory().getSelectedSlot();
        ArrayList<Integer> var3 = new ArrayList<>();
        ArrayList<Integer> var4 = new ArrayList<>();

        for (KeyMapping var8 : var0.options.keyMappings) {
            if (!skip(var0, var8)) {
                int var9 = clicks(var8);
                Integer var10 = lastCounts.get(var8);
                int var11 = var10 == null ? 0 : Math.max(0, var9 - var10);
                lastCounts.put(var8, var9);
                if (var8.isDown() || var11 != 0) {
                    int var12 = index(var8.getName());
                    if (var8.isDown()) {
                        var3.add(var12);
                    }

                    for (int var13 = 0; var13 < var11; var13++) {
                        var4.add(var12);
                    }
                }
            }
        }

        var2.d = var3.stream().mapToInt(Integer::intValue).toArray();
        if (!var4.isEmpty()) {
            var2.c = var4.stream().mapToInt(Integer::intValue).toArray();
        }

        boolean var14 = var0.gui.screen() instanceof AbstractContainerScreen;
        if (lastWasContainer && var0.gui.screen() == null) {
            pending.add(Recorder.Ev.of("close"));
        }

        lastWasContainer = var14;
        if (!pending.isEmpty()) {
            var2.e = new ArrayList<>(pending);
            pending.clear();
        }

        rec.frames.add(var2);
        if (posLen + 3 > posBuf.length) {
            posBuf = Arrays.copyOf(posBuf, posBuf.length * 2);
        }

        posBuf[posLen++] = (float)(var1.getX() - rec.sx);
        posBuf[posLen++] = (float)(var1.getY() - rec.sy);
        posBuf[posLen++] = (float)(var1.getZ() - rec.sz);
    }

    public static Slot hoveredSlot(AbstractContainerScreen<?> var0) {
        if (HOVERED_SLOT == null) {
            return null;
        } else {
            try {
                return (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var2) {
                return null;
            }
        }
    }

    public static void onSlotClick(AbstractContainerScreen<?> var0, MouseButtonEvent var1) {
        if (rec != null && HOVERED_SLOT != null && opts().menus) {
            Slot var2;
            try {
                var2 = (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var5) {
                return;
            }

            if (var2 != null) {
                Recorder.Ev var3 = Recorder.Ev.of("slot");
                var3.slot = var2.index;
                var3.btn = var1.button();
                ContainerInput var4 = var1.button() == 2 ? ContainerInput.CLONE : (var1.hasShiftDown() ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
                var3.in = var4.name();
                if (var4 == ContainerInput.CLONE) {
                    var3.btn = 2;
                }

                pending.add(var3);
            }
        }
    }

    public static void onSlotKey(AbstractContainerScreen<?> var0, KeyEvent var1) {
        if (rec != null && HOVERED_SLOT != null && opts().menus) {
            Minecraft var2 = Minecraft.getInstance();

            Slot var3;
            try {
                var3 = (Slot)HOVERED_SLOT.get(var0);
            } catch (IllegalAccessException var6) {
                return;
            }

            if (var3 != null) {
                for (int var4 = 0; var4 < 9; var4++) {
                    if (var2.options.keyHotbarSlots[var4].matches(var1)) {
                        Recorder.Ev var5 = Recorder.Ev.of("slot");
                        var5.slot = var3.index;
                        var5.btn = var4;
                        var5.in = ContainerInput.SWAP.name();
                        pending.add(var5);
                        return;
                    }
                }

                if (var2.options.keyDrop.matches(var1)) {
                    Recorder.Ev var7 = Recorder.Ev.of("slot");
                    var7.slot = var3.index;
                    var7.btn = var1.hasControlDown() ? 1 : 0;
                    var7.in = ContainerInput.THROW.name();
                    pending.add(var7);
                }
            }
        }
    }

    public static void onCommand(String var0) {
        if (rec != null && opts().chat) {
            String var1 = var0.toLowerCase(Locale.ROOT);
            if (!var1.startsWith("hearth") && !var1.startsWith("altarmacro")) {
                Recorder.Ev var2 = Recorder.Ev.of("cmd");
                var2.text = var0;
                pending.add(var2);
            }
        }
    }

    public static void onChat(String var0) {
        if (rec != null && opts().chat) {
            Recorder.Ev var1 = Recorder.Ev.of("chat");
            var1.text = var0;
            pending.add(var1);
        }
    }

    public static boolean play(Minecraft var0, String var1, boolean var2) {
        Recorder.Recording var3 = load(var1);
        if (var3 != null && !var3.frames.isEmpty()) {
            if (rec != null) {
                stopRecording(var0, false);
            }

            countdown = -1;
            stopPlayback(var0, false);
            play = var3;
            walking = needsWalk(var0, var3);
            pos = 0;
            waited = 0;
            loop = var2;
            if (var3.r != null && var3.r.length >= 3) {
                track = smooth(var3.r);
            } else {
                track = new float[var3.frames.size() * 3];

                for (int var4 = 0; var4 < var3.frames.size(); var4++) {
                    Recorder.Frame var5 = var3.frames.get(var4);
                    track[var4 * 3] = var4;
                    track[var4 * 3 + 1] = var5.y;
                    track[var4 * 3 + 2] = var5.p;
                }
            }

            if (var0.player != null) {
                beginBlend(var0.player.getYRot(), var0.player.getXRot());
            }

            if (walking) {
                say(var0, ChatFormatting.GRAY, "Walking to the start block first...");
            }

            say(var0, ChatFormatting.AQUA, "▶ Playing \"" + var3.name + "\"" + (var2 ? " on loop" : "") + " (" + clock(var3.frames.size()) + ").");
            return true;
        } else {
            say(var0, ChatFormatting.RED, "No recording called \"" + var1 + "\".");
            return false;
        }
    }

    public static void stopPlayback(Minecraft var0, boolean var1) {
        if (play != null) {
            String var2 = play.name;
            play = null;
            if (walking) {
                walking = false;
                Walker.stop();
                Rotator.release();
            }

            for (String var4 : touched) {
                KeyMapping var5 = KeyMapping.get(var4);
                if (var5 != null && var5.isDown()) {
                    var5.setDown(false);
                }
            }

            touched.clear();
            KeyMapping.setAll();
            if (var1) {
                say(var0, ChatFormatting.GRAY, "Stopped \"" + var2 + "\".");
            }
        }
    }

    public static void stopAll(Minecraft var0) {
        countdown = -1;
        if (rec != null) {
            stopRecording(var0);
        }

        stopPlayback(var0, true);
    }

    public static boolean walkingToStart() {
        return walking;
    }

    private static boolean needsWalk(Minecraft var0, Recorder.Recording var1) {
        if (opts().sameBlock && var1.hasStart && var0.player != null) {
            double var2 = var0.player.getX() - var1.sx;
            double var4 = var0.player.getZ() - var1.sz;
            return Math.sqrt(var2 * var2 + var4 * var4) > 0.3 || Math.abs(var0.player.getY() - var1.sy) > 0.6;
        } else {
            return false;
        }
    }

    private static boolean walkTick(Minecraft var0) {
        Walker.Status var1 = Walker.walkTo(var0, var0.player, new Vec3(play.sx, play.sy, play.sz), 0.22, null);
        if (var1 == Walker.Status.WALKING) {
            return false;
        } else {
            Walker.stop();
            Rotator.release();
            walking = false;
            if (var1 == Walker.Status.FAILED) {
                say(
                    var0,
                    ChatFormatting.RED,
                    String.format(Locale.ROOT, "Can't walk to the start block (%.0f %.0f %.0f). Go there yourself and try again.", play.sx, play.sy, play.sz)
                );
                stopPlayback(var0, false);
                return false;
            } else {
                beginBlend(var0.player.getYRot(), var0.player.getXRot());
                return true;
            }
        }
    }

    private static float[] smooth(float[] var0) {
        int var1 = var0.length / 3;
        if (var1 < 5) {
            return var0;
        } else {
            float[] var2 = (float[])var0.clone();
            int var3 = 0;
            int var4 = 0;

            for (int var5 = 0; var5 < var1; var5++) {
                float var6 = var0[var5 * 3];

                while (var0[var3 * 3] < var6 - 0.75F) {
                    var3++;
                }

                while (var4 + 1 < var1 && var0[(var4 + 1) * 3] <= var6 + 0.75F) {
                    var4++;
                }

                if (var4 - var3 >= 2) {
                    double var7 = 0.0;
                    double var9 = 0.0;
                    double var11 = 0.0;

                    for (int var13 = var3; var13 <= var4; var13++) {
                        float var14 = (var0[var13 * 3] - var6) / 0.3F;
                        double var15 = Math.exp(-0.5 * var14 * var14);
                        var7 += var15 * var0[var13 * 3 + 1];
                        var9 += var15 * var0[var13 * 3 + 2];
                        var11 += var15;
                    }

                    var2[var5 * 3 + 1] = (float)(var7 / var11);
                    var2[var5 * 3 + 2] = (float)(var9 / var11);
                }
            }

            return var2;
        }
    }

    public static void drawRoute(Minecraft var0, String var1) {
        if (var0.player != null && var1 != null && !var1.isBlank()) {
            Recorder.Recording var2 = play != null ? play : null;
            if (var2 == null || !var2.name.equals(var1)) {
                if (!var1.equals(routeName) || System.currentTimeMillis() - routeLoaded > 5000L) {
                    routeName = var1;
                    routeRec = load(var1);
                    routeLoaded = System.currentTimeMillis();
                }

                var2 = routeRec;
            }

            if (var2 != null && var2.hasStart && var2.pos != null && var2.pos.length >= 6) {
                boolean var3 = opts().sameBlock;
                double var4 = var3 ? var2.sx : (!walking && play == null ? var0.player.getX() : var2.sx);
                double var6 = var3 ? var2.sy : (!walking && play == null ? var0.player.getY() : var2.sy);
                double var8 = var3 ? var2.sz : (!walking && play == null ? var0.player.getZ() : var2.sz);
                if (!var3 && play != null && !walking) {
                    var4 = playOx;
                    var6 = playOy;
                    var8 = playOz;
                }

                int var10 = var2.pos.length / 3;
                int var11 = Math.max(1, var10 / 400);
                int var12 = Theme.accent();
                Vec3 var13 = null;

                for (int var14 = 0; var14 < var10; var14 += var11) {
                    Vec3 var15 = new Vec3(var4 + var2.pos[var14 * 3], var6 + var2.pos[var14 * 3 + 1] + 0.05, var8 + var2.pos[var14 * 3 + 2]);
                    if (var13 != null && var13.distanceToSqr(var15) > 1.0E-4) {
                        float var16 = (float)var14 / var10;
                        Gizmos.line(var13, var15, Ui.blend(var12, -1, var16 * 0.6F), 2.5F);
                    }

                    var13 = var15;
                }

                Vec3 var17 = new Vec3(var4 + var2.pos[(var10 - 1) * 3], var6 + var2.pos[(var10 - 1) * 3 + 1], var8 + var2.pos[(var10 - 1) * 3 + 2]);
                BlockPos var18 = BlockPos.containing(var4, var6 - 0.01, var8);
                Gizmos.cuboid(var18, GizmoStyle.strokeAndFill(-9508952, 2.0F, 812574632));
                Gizmos.cuboid(BlockPos.containing(var17.x, var17.y - 0.01, var17.z), GizmoStyle.strokeAndFill(-2075061, 2.0F, 820008523));
                if (play != null && !walking && play.name.equals(var2.name) && pos < var10) {
                    Vec3 var19 = new Vec3(var4 + var2.pos[pos * 3], var6 + var2.pos[pos * 3 + 1] + 0.1, var8 + var2.pos[pos * 3 + 2]);
                    Gizmos.point(var19, -1, 6.0F);
                }
            }
        }
    }

    private static void playTick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (!walking || walkTick(var0)) {
            if (pos == 0) {
                playOx = var1.getX();
                playOy = var1.getY();
                playOz = var1.getZ();
            }

            if (pos >= play.frames.size()) {
                if (!loop) {
                    stopPlayback(var0, false);
                    say(var0, ChatFormatting.GRAY, "Finished playing.");
                    return;
                }

                pos = 0;
                if (needsWalk(var0, play)) {
                    walking = true;
                    return;
                }

                beginBlend(var1.getYRot(), var1.getXRot());
            }

            Recorder.Frame var2 = play.frames.get(pos);
            boolean var3 = false;
            if (var2.e != null) {
                for (Recorder.Ev var5 : var2.e) {
                    if ("slot".equals(var5.t)) {
                        var3 = true;
                    }
                }
            }

            if (var3 && !(var0.gui.screen() instanceof AbstractContainerScreen) && waited < 60) {
                waited++;
            } else {
                waited = 0;
                HashSet var13 = new HashSet();
                if (var2.d != null) {
                    for (int var8 : var2.d) {
                        var13.add(var8);
                    }
                }

                for (int var15 = 0; var15 < play.keys.size(); var15++) {
                    String var19 = play.keys.get(var15);
                    KeyMapping var22 = KeyMapping.get(var19);
                    if (var22 != null) {
                        boolean var25 = var13.contains(var15);
                        if (var25) {
                            touched.add(var19);
                        }

                        if (var22.isDown() != var25 && (var25 || touched.contains(var19))) {
                            var22.setDown(var25);
                        }
                    }
                }

                if (var2.c != null) {
                    for (int var26 : var2.c) {
                        String var9 = play.keys.get(var26);
                        if (!var9.startsWith("key.debug")) {
                            KeyMapping var10 = KeyMapping.get(var9);
                            if (var10 != null) {
                                addClicks(var10, 1);
                            }
                        }
                    }
                }

                if (!play.noCam) {
                    float[] var17 = view(pos);
                    var1.setYRot(var17[0]);
                    var1.setXRot(var17[1]);
                    var1.yRotO = var17[0];
                    var1.xRotO = var17[1];
                }

                if (!play.noSlot && var2.s >= 0 && var2.s < 9) {
                    var1.getInventory().setSelectedSlot(var2.s);
                }

                if (var2.e != null) {
                    for (Recorder.Ev var21 : var2.e) {
                        String var24 = var21.t;
                        switch (var24) {
                            case "slot":
                                if (var0.gui.screen() instanceof AbstractContainerScreen var28 && var0.gameMode != null) {
                                    ContainerInput var30;
                                    try {
                                        var30 = ContainerInput.valueOf(var21.in);
                                    } catch (Exception var13x) {
                                        var30 = ContainerInput.PICKUP;
                                    }

                                    var0.gameMode.handleContainerInput(var28.getMenu().containerId, var21.slot, var21.btn, var30, var1);
                                }
                                break;
                            case "close":
                                if (var0.gui.screen() instanceof AbstractContainerScreen) {
                                    var1.closeContainer();
                                }
                                break;
                            case "cmd":
                                if (var0.getConnection() != null) {
                                    var0.getConnection().sendCommand(var21.text);
                                }
                                break;
                            case "chat":
                                if (var0.getConnection() != null) {
                                    var0.getConnection().sendChat(var21.text);
                                }
                        }
                    }
                }

                pos++;
            }
        }
    }

    public static void frameBefore() {
        Minecraft var0 = Minecraft.getInstance();
        if (var0.player != null && play != null && AltarMacroClient.config().moduleOn("RECORDER")) {
            frame(var0, var0.getDeltaTracker().getGameTimeDeltaPartialTick(true), false);
        }
    }

    public static void frameAfter() {
        Minecraft var0 = Minecraft.getInstance();
        if (var0.player != null && rec != null) {
            frame(var0, var0.getDeltaTracker().getGameTimeDeltaPartialTick(true), true);
        }
    }

    private static void frame(Minecraft var0, float var1, boolean var2) {
        if (var0.player != null) {
            LocalPlayer var3 = var0.player;
            if (var2) {
                if (rec != null) {
                    long var7 = System.nanoTime();
                    if (!rec.noCam && var7 - lastSampleNanos >= 1000000L) {
                        lastSampleNanos = var7;
                        float var6 = Math.max(0, rec.frames.size() - 1) + Math.max(0.0F, Math.min(1.0F, var1));
                        if (rotLen == 0 || var6 > rot[rotLen - 3]) {
                            if (rotLen + 3 > rot.length) {
                                rot = Arrays.copyOf(rot, rot.length * 2);
                            }

                            rot[rotLen++] = var6;
                            rot[rotLen++] = var3.getYRot();
                            rot[rotLen++] = var3.getXRot();
                        }
                    }
                }
            } else if (play != null && track != null && !play.noCam && !walking) {
                float var4 = waited > 0 ? pos : Math.max(0, pos - 1) + Math.max(0.0F, Math.min(1.0F, var1));
                float[] var5 = view(var4);
                var3.setYRot(var5[0]);
                var3.setXRot(var5[1]);
                var3.yRotO = var5[0];
                var3.xRotO = var5[1];
            }
        }
    }

    private static void beginBlend(float var0, float var1) {
        fromY = var0;
        fromP = var1;
        float var2 = track != null && track.length >= 3 ? track[1] : var0;
        yawShift = 360.0F * Math.round((var0 - var2) / 360.0F);
    }

    private static float[] view(float var0) {
        float[] var1 = sample(track, var0);
        var1[0] += yawShift;
        if (var0 < 8.0F) {
            float var2 = var0 / 8.0F;
            var2 = var2 * var2 * var2 * (var2 * (var2 * 6.0F - 15.0F) + 10.0F);
            var1[0] = Mth.lerp(var2, fromY, var1[0]);
            var1[1] = Mth.lerp(var2, fromP, var1[1]);
        }

        return var1;
    }

    private static float[] sample(float[] var0, float var1) {
        int var2 = var0.length / 3;
        if (var1 <= var0[0]) {
            return new float[]{var0[1], var0[2]};
        } else if (var1 >= var0[(var2 - 1) * 3]) {
            return new float[]{var0[(var2 - 1) * 3 + 1], var0[(var2 - 1) * 3 + 2]};
        } else {
            int var3 = 0;
            int var4 = var2 - 1;

            while (var4 - var3 > 1) {
                int var5 = var3 + var4 >>> 1;
                if (var0[var5 * 3] <= var1) {
                    var3 = var5;
                } else {
                    var4 = var5;
                }
            }

            float var10 = var0[var3 * 3];
            float var6 = var0[var4 * 3];
            float var7 = var6 > var10 ? (var1 - var10) / (var6 - var10) : 0.0F;
            int var8 = Math.max(0, var3 - 1);
            int var9 = Math.min(var2 - 1, var4 + 1);
            return new float[]{
                spline(var7, var0[var8 * 3 + 1], var0[var3 * 3 + 1], var0[var4 * 3 + 1], var0[var9 * 3 + 1]),
                Mth.clamp(spline(var7, var0[var8 * 3 + 2], var0[var3 * 3 + 2], var0[var4 * 3 + 2], var0[var9 * 3 + 2]), -90.0F, 90.0F)
            };
        }
    }

    private static float spline(float var0, float var1, float var2, float var3, float var4) {
        float var5 = var0 * var0;
        float var6 = var5 * var0;
        return 0.5F
            * (2.0F * var2 + (var3 - var1) * var0 + (2.0F * var1 - 5.0F * var2 + 4.0F * var3 - var4) * var5 + (3.0F * var2 - var1 - 3.0F * var3 + var4) * var6);
    }

    public static void tick(Minecraft var0) {
        if (var0.player == null) {
            if (rec != null) {
                stopRecording(var0, false);
            }

            play = null;
            touched.clear();
            countdown = -1;
        } else {
            if (countdown >= 0) {
                if (countdown == 0) {
                    startRecording(var0, countdownName);
                } else {
                    countdown--;
                }
            }

            if (rec != null) {
                capture(var0);
            }

            if (play != null) {
                playTick(var0);
            }

            if (opts().showRoute) {
                String var1 = play != null ? play.name : MyomScreen.routeName();
                drawRoute(var0, var1);
            }
        }
    }

    private static Path file(String var0) {
        return folder().resolve(clean(var0) + ".json");
    }

    public static boolean exists(String var0) {
        return Files.exists(file(var0));
    }

    public static String rename(String var0, String var1) {
        var1 = clean(var1);
        if (!var1.isEmpty() && !var1.equals(var0)) {
            String var2 = var1;

            for (int var3 = 2; exists(var1); var3++) {
                var1 = var2 + "-" + var3;
            }

            Recorder.Recording var9 = load(var0);
            if (var9 == null) {
                return null;
            } else {
                var9.name = var1;
                save(var9);

                try {
                    Files.deleteIfExists(file(var0));
                } catch (IOException var7) {
                }

                MacroConfig var4 = AltarMacroClient.config();
                if (var0.equals(var4.rec.quick)) {
                    var4.rec.quick = var1;
                }

                for (MacroConfig.ScheduleItem var6 : var4.schedule.items) {
                    if (Scheduler.type(var6) == Scheduler.Type.RECORDING && var0.equals(var6.arg)) {
                        var6.arg = var1;
                    }
                }

                var4.save();
                listedAt = 0L;
                return var1;
            }
        } else {
            return var1.isEmpty() ? null : var1;
        }
    }

    private static void save(Recorder.Recording var0) {
        try {
            Files.createDirectories(folder());

            try (BufferedWriter var1 = Files.newBufferedWriter(file(var0.name))) {
                GSON.toJson(var0, var1);
            }

            listedAt = 0L;
        } catch (IOException var61) {
            AltarMacroClient.LOGGER.error("Failed to save recording {}", var0.name, var61);
        }
    }

    public static Recorder.Recording load(String var0) {
        Path var1 = file(var0);
        if (!Files.exists(var1)) {
            return null;
        } else {
            try {
                Recorder.Recording var4;
                try (BufferedReader var2 = Files.newBufferedReader(var1)) {
                    Recorder.Recording var3 = (Recorder.Recording)GSON.fromJson(var2, Recorder.Recording.class);
                    if (var3 != null && var3.name == null) {
                        var3.name = clean(var0);
                    }

                    var4 = var3;
                }

                return var4;
            } catch (Exception var8) {
                AltarMacroClient.LOGGER.error("Failed to read recording {}", var0, var8);
                return null;
            }
        }
    }

    public static boolean delete(String var0) {
        try {
            listedAt = 0L;
            return Files.deleteIfExists(file(var0));
        } catch (IOException var2) {
            return false;
        }
    }

    public static List<Recorder.Info> list() {
        if (System.currentTimeMillis() - listedAt > 2000L) {
            listedAt = System.currentTimeMillis();
            ArrayList<Recorder.Info> var0 = new ArrayList<>();
            HashSet var1 = new HashSet();
            if (Files.isDirectory(folder())) {
                try (Stream<Path> var2 = Files.list(folder())) {
                    for (Path var4 : var2.filter(var0x -> var0x.toString().endsWith(".json")).toList()) {
                        String var5 = var4.getFileName().toString();
                        var5 = var5.substring(0, var5.length() - 5);
                        var1.add(var5);
                        long var6 = Files.getLastModifiedTime(var4).toMillis();
                        Entry var8 = FILE_CACHE.get(var5);
                        if (var8 != null && (Long)var8.getKey() == var6) {
                            var0.add((Recorder.Info)var8.getValue());
                        } else {
                            Recorder.Recording var9 = load(var5);
                            if (var9 != null) {
                                int var10 = 0;
                                int var11 = 0;
                                int var12 = 0;

                                for (Recorder.Frame var14 : var9.frames) {
                                    if (var14.c != null) {
                                        var10 += var14.c.length;
                                    }

                                    if (var14.e != null) {
                                        for (Recorder.Ev var16 : var14.e) {
                                            if ("slot".equals(var16.t)) {
                                                var11++;
                                            } else if ("cmd".equals(var16.t) || "chat".equals(var16.t)) {
                                                var12++;
                                            }
                                        }
                                    }
                                }

                                Recorder.Info var21 = new Recorder.Info(var5, var9.frames.size(), var10, var11, var12, var9.created, var9.keys);
                                FILE_CACHE.put(var5, Map.entry(var6, var21));
                                var0.add(var21);
                            }
                        }
                    }
                } catch (IOException var191) {
                    AltarMacroClient.LOGGER.error("Failed to list recordings", var191);
                }
            }

            FILE_CACHE.keySet().retainAll(var1);
            INFO_CACHE.clear();
            var0.stream().sorted((var0x, var1x) -> Long.compare(var1x.created(), var0x.created())).forEach(var0x -> INFO_CACHE.put(var0x.name(), var0x));
        }

        return new ArrayList<>(INFO_CACHE.values());
    }

    public static List<String> names() {
        return list().stream().map(Recorder.Info::name).toList();
    }

    static {
        Field var0 = null;
        Field var1 = null;

        try {
            var0 = KeyMapping.class.getDeclaredField("clickCount");
            var0.setAccessible(true);
        } catch (Exception var4) {
            AltarMacroClient.LOGGER.warn("Recorder: can't read key presses ({}), only held keys are recorded", var4.toString());
        }

        try {
            var1 = AbstractContainerScreen.class.getDeclaredField("hoveredSlot");
            var1.setAccessible(true);
        } catch (Exception var3) {
            AltarMacroClient.LOGGER.warn("Recorder: can't read the hovered slot ({}), menu clicks aren't recorded", var3.toString());
        }

        CLICK_COUNT = var0;
        HOVERED_SLOT = var1;
        posBuf = new float[3072];
        INFO_CACHE = new LinkedHashMap<>();
        FILE_CACHE = new HashMap<>();
    }

    public static class Ev {
        public String t;
        public int slot;
        public int btn;
        public String in;
        public String text;

        static Recorder.Ev of(String var0) {
            Recorder.Ev var1 = new Recorder.Ev();
            var1.t = var0;
            return var1;
        }
    }

    public static class Frame {
        public float y;
        public float p;
        public int s;
        public int[] d;
        public int[] c;
        public List<Recorder.Ev> e;
    }

    public record Info(String name, int ticks, int presses, int menuClicks, int messages, long created, List<String> keys) {
    }

    public static class Recording {
        public String name;
        public long created;
        public List<String> keys = new ArrayList<>();
        public List<Recorder.Frame> frames = new ArrayList<>();
        public float[] r;
        public boolean noCam;
        public boolean noSlot;
        public boolean hasStart;
        public double sx;
        public double sy;
        public double sz;
        public float[] pos;
    }
}
