package com.ryclient.recorder;

import com.ryclient.RyClient;
import com.ryclient.pathfinding.Walker;
import com.ryclient.recorder.Recorder.*;
import com.ryclient.rotation.Rotator;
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
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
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

/** Playing a recording back smoothly, walking to its start first. */
public final class Playback {
    private Playback() {
    }

    public static boolean play(Minecraft var0, String var1, boolean var2) {
        Recorder.Recording var3 = RecordingFiles.load(var1);
        if (var3 != null && !var3.frames.isEmpty()) {
            if (Recorder.rec != null) {
                Recorder.stopRecording(var0, false);
            }

            Recorder.countdown = -1;
            stopPlayback(var0, false);
            Recorder.play = var3;
            Recorder.walking = needsWalk(var0, var3);
            Recorder.pos = 0;
            Recorder.waited = 0;
            Recorder.loop = var2;
            if (var3.r != null && var3.r.length >= 3) {
                Recorder.track = smooth(var3.r);
            } else {
                Recorder.track = new float[var3.frames.size() * 3];

                for (int var4 = 0; var4 < var3.frames.size(); var4++) {
                    Recorder.Frame var5 = var3.frames.get(var4);
                    Recorder.track[var4 * 3] = var4;
                    Recorder.track[var4 * 3 + 1] = var5.y;
                    Recorder.track[var4 * 3 + 2] = var5.p;
                }
            }

            if (var0.player != null) {
                beginBlend(var0.player.getYRot(), var0.player.getXRot());
            }

            if (Recorder.walking) {
                Recorder.say(var0, ChatFormatting.GRAY, "Walking to the start block first...");
            }

            Recorder.say(var0, ChatFormatting.AQUA, "▶ Playing \"" + var3.name + "\"" + (var2 ? " on loop" : "") + " (" + Recorder.clock(var3.frames.size()) + ").");
            return true;
        } else {
            Recorder.say(var0, ChatFormatting.RED, "No recording called \"" + var1 + "\".");
            return false;
        }
    }

    public static void stopPlayback(Minecraft var0, boolean var1) {
        if (Recorder.play != null) {
            String var2 = Recorder.play.name;
            Recorder.play = null;
            if (Recorder.walking) {
                Recorder.walking = false;
                Walker.stop();
                Rotator.release();
            }

            for (String var4 : Recorder.touched) {
                KeyMapping var5 = KeyMapping.get(var4);
                if (var5 != null && var5.isDown()) {
                    var5.setDown(false);
                }
            }

            Recorder.touched.clear();
            KeyMapping.setAll();
            if (var1) {
                Recorder.say(var0, ChatFormatting.GRAY, "Stopped \"" + var2 + "\".");
            }
        }
    }

    public static boolean walkingToStart() {
        return Recorder.walking;
    }

    static boolean needsWalk(Minecraft var0, Recorder.Recording var1) {
        if (Recorder.opts().sameBlock && var1.hasStart && var0.player != null) {
            double var2 = var0.player.getX() - var1.sx;
            double var4 = var0.player.getZ() - var1.sz;
            return Math.sqrt(var2 * var2 + var4 * var4) > 0.3 || Math.abs(var0.player.getY() - var1.sy) > 0.6;
        } else {
            return false;
        }
    }

    static boolean walkTick(Minecraft var0) {
        Walker.Status var1 = com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.RECORDINGS, var0, var0.player, new Vec3(Recorder.play.sx, Recorder.play.sy, Recorder.play.sz), 0.22, null);
        if (var1 == Walker.Status.WALKING) {
            return false;
        } else {
            Walker.stop();
            Rotator.release();
            Recorder.walking = false;
            if (var1 == Walker.Status.FAILED) {
                Recorder.say(
                    var0,
                    ChatFormatting.RED,
                    String.format(Locale.ROOT, "Can't walk to the start block (%.0f %.0f %.0f). Go there yourself and try again.", Recorder.play.sx, Recorder.play.sy, Recorder.play.sz)
                );
                stopPlayback(var0, false);
                return false;
            } else {
                beginBlend(var0.player.getYRot(), var0.player.getXRot());
                return true;
            }
        }
    }

    static float[] smooth(float[] var0) {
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

    static void playTick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (!Recorder.walking || walkTick(var0)) {
            if (Recorder.pos == 0) {
                Recorder.playOx = var1.getX();
                Recorder.playOy = var1.getY();
                Recorder.playOz = var1.getZ();
            }

            if (Recorder.pos >= Recorder.play.frames.size()) {
                if (!Recorder.loop) {
                    stopPlayback(var0, false);
                    Recorder.say(var0, ChatFormatting.GRAY, "Finished playing.");
                    return;
                }

                Recorder.pos = 0;
                if (needsWalk(var0, Recorder.play)) {
                    Recorder.walking = true;
                    return;
                }

                beginBlend(var1.getYRot(), var1.getXRot());
            }

            Recorder.Frame var2 = Recorder.play.frames.get(Recorder.pos);
            boolean var3 = false;
            if (var2.e != null) {
                for (Recorder.Ev var5 : var2.e) {
                    if ("slot".equals(var5.t)) {
                        var3 = true;
                    }
                }
            }

            if (var3 && !(var0.gui.screen() instanceof AbstractContainerScreen) && Recorder.waited < 60) {
                Recorder.waited++;
            } else {
                Recorder.waited = 0;
                HashSet var13 = new HashSet();
                if (var2.d != null) {
                    for (int var8 : var2.d) {
                        var13.add(var8);
                    }
                }

                for (int var15 = 0; var15 < Recorder.play.keys.size(); var15++) {
                    String var19 = Recorder.play.keys.get(var15);
                    KeyMapping var22 = KeyMapping.get(var19);
                    if (var22 != null) {
                        boolean var25 = var13.contains(var15);
                        if (var25) {
                            Recorder.touched.add(var19);
                        }

                        if (var22.isDown() != var25 && (var25 || Recorder.touched.contains(var19))) {
                            var22.setDown(var25);
                        }
                    }
                }

                if (var2.c != null) {
                    for (int var26 : var2.c) {
                        String var9 = Recorder.play.keys.get(var26);
                        if (!var9.startsWith("key.debug")) {
                            KeyMapping var10 = KeyMapping.get(var9);
                            if (var10 != null) {
                                Recorder.addClicks(var10, 1);
                            }
                        }
                    }
                }

                if (!Recorder.play.noCam) {
                    float[] var17 = view(Recorder.pos);
                    var1.setYRot(var17[0]);
                    var1.setXRot(var17[1]);
                    var1.yRotO = var17[0];
                    var1.xRotO = var17[1];
                }

                if (!Recorder.play.noSlot && var2.s >= 0 && var2.s < 9) {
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

                Recorder.pos++;
            }
        }
    }

    public static void frameBefore() {
        Minecraft var0 = Minecraft.getInstance();
        if (var0.player != null && Recorder.play != null && RyClient.config().moduleOn("RECORDER")) {
            frame(var0, var0.getDeltaTracker().getGameTimeDeltaPartialTick(true), false);
        }
    }

    public static void frameAfter() {
        Minecraft var0 = Minecraft.getInstance();
        if (var0.player != null && Recorder.rec != null) {
            frame(var0, var0.getDeltaTracker().getGameTimeDeltaPartialTick(true), true);
        }
    }

    static void frame(Minecraft var0, float var1, boolean var2) {
        if (var0.player != null) {
            LocalPlayer var3 = var0.player;
            if (var2) {
                if (Recorder.rec != null) {
                    long var7 = System.nanoTime();
                    if (!Recorder.rec.noCam && var7 - Recorder.lastSampleNanos >= 1000000L) {
                        Recorder.lastSampleNanos = var7;
                        float var6 = Math.max(0, Recorder.rec.frames.size() - 1) + Math.max(0.0F, Math.min(1.0F, var1));
                        if (Recorder.rotLen == 0 || var6 > Recorder.rot[Recorder.rotLen - 3]) {
                            if (Recorder.rotLen + 3 > Recorder.rot.length) {
                                Recorder.rot = Arrays.copyOf(Recorder.rot, Recorder.rot.length * 2);
                            }

                            Recorder.rot[Recorder.rotLen++] = var6;
                            Recorder.rot[Recorder.rotLen++] = var3.getYRot();
                            Recorder.rot[Recorder.rotLen++] = var3.getXRot();
                        }
                    }
                }
            } else if (Recorder.play != null && Recorder.track != null && !Recorder.play.noCam && !Recorder.walking) {
                float var4 = Recorder.waited > 0 ? Recorder.pos : Math.max(0, Recorder.pos - 1) + Math.max(0.0F, Math.min(1.0F, var1));
                float[] var5 = view(var4);
                var3.setYRot(var5[0]);
                var3.setXRot(var5[1]);
                var3.yRotO = var5[0];
                var3.xRotO = var5[1];
            }
        }
    }

    static void beginBlend(float var0, float var1) {
        Recorder.fromY = var0;
        Recorder.fromP = var1;
        float var2 = Recorder.track != null && Recorder.track.length >= 3 ? Recorder.track[1] : var0;
        Recorder.yawShift = 360.0F * Math.round((var0 - var2) / 360.0F);
    }

    static float[] view(float var0) {
        float[] var1 = sample(Recorder.track, var0);
        var1[0] += Recorder.yawShift;
        if (var0 < 8.0F) {
            float var2 = var0 / 8.0F;
            var2 = var2 * var2 * var2 * (var2 * (var2 * 6.0F - 15.0F) + 10.0F);
            var1[0] = Mth.lerp(var2, Recorder.fromY, var1[0]);
            var1[1] = Mth.lerp(var2, Recorder.fromP, var1[1]);
        }

        return var1;
    }

    static float[] sample(float[] var0, float var1) {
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

    static float spline(float var0, float var1, float var2, float var3, float var4) {
        float var5 = var0 * var0;
        float var6 = var5 * var0;
        return 0.5F
            * (2.0F * var2 + (var3 - var1) * var0 + (2.0F * var1 - 5.0F * var2 + 4.0F * var3 - var4) * var5 + (3.0F * var2 - var1 - 3.0F * var3 + var4) * var6);
    }
}
