package com.ryclient.recorder;

import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import com.ryclient.recorder.Recorder.*;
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

/** Draws a recording path. */
public final class RecorderRender {
    private RecorderRender() {
    }

    public static void drawRoute(Minecraft var0, String var1) {
        if (var0.player != null && var1 != null && !var1.isBlank()) {
            Recorder.Recording var2 = Recorder.play != null ? Recorder.play : null;
            if (var2 == null || !var2.name.equals(var1)) {
                if (!var1.equals(Recorder.routeName) || System.currentTimeMillis() - Recorder.routeLoaded > 5000L) {
                    Recorder.routeName = var1;
                    Recorder.routeRec = RecordingFiles.load(var1);
                    Recorder.routeLoaded = System.currentTimeMillis();
                }

                var2 = Recorder.routeRec;
            }

            if (var2 != null && var2.hasStart && var2.pos != null && var2.pos.length >= 6) {
                boolean var3 = Recorder.opts().sameBlock;
                double var4 = var3 ? var2.sx : (!Recorder.walking && Recorder.play == null ? var0.player.getX() : var2.sx);
                double var6 = var3 ? var2.sy : (!Recorder.walking && Recorder.play == null ? var0.player.getY() : var2.sy);
                double var8 = var3 ? var2.sz : (!Recorder.walking && Recorder.play == null ? var0.player.getZ() : var2.sz);
                if (!var3 && Recorder.play != null && !Recorder.walking) {
                    var4 = Recorder.playOx;
                    var6 = Recorder.playOy;
                    var8 = Recorder.playOz;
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
                if (Recorder.play != null && !Recorder.walking && Recorder.play.name.equals(var2.name) && Recorder.pos < var10) {
                    Vec3 var19 = new Vec3(var4 + var2.pos[Recorder.pos * 3], var6 + var2.pos[Recorder.pos * 3 + 1] + 0.1, var8 + var2.pos[Recorder.pos * 3 + 2]);
                    Gizmos.point(var19, -1, 6.0F);
                }
            }
        }
    }
}
