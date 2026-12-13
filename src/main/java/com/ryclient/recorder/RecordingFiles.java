package com.ryclient.recorder;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.recorder.Recorder.*;
import com.ryclient.scheduler.Scheduler;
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

/** Recording files on disk. */
public final class RecordingFiles {
    private RecordingFiles() {
    }

    static void migrate() {
        if (!Recorder.migrated) {
            Recorder.migrated = true;
            if (Files.isDirectory(Recorder.OLD_DIR)) {
                try {
                    Files.createDirectories(Recorder.DIR);

                    try (Stream<Path> var0 = Files.list(Recorder.OLD_DIR)) {
                        for (Path var2 : var0.filter(var0x -> var0x.toString().endsWith(".json")).toList()) {
                            Path var3 = Recorder.DIR.resolve(var2.getFileName().toString());
                            if (!Files.exists(var3)) {
                                Files.move(var2, var3);
                            }
                        }
                    }
                } catch (IOException var61) {
                    RyClient.LOGGER.warn("Couldn't move old recordings to {}: {}", Recorder.DIR, var61.toString());
                }
            }
        }
    }

    public static Path folder() {
        migrate();
        return Recorder.DIR;
    }

    public static String autoName() {
        return "rec-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMdd-HHmmss"));
    }

    public static String clean(String var0) {
        String var1 = var0 == null ? "" : var0.trim().replaceAll("[^A-Za-z0-9_\\-]+", "_");
        return var1.length() > 40 ? var1.substring(0, 40) : var1;
    }

    static Path file(String var0) {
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

                MacroConfig var4 = RyClient.config();
                if (var0.equals(var4.rec.quick)) {
                    var4.rec.quick = var1;
                }

                for (MacroConfig.ScheduleItem var6 : var4.schedule.items) {
                    if (Scheduler.type(var6) == Scheduler.Type.RECORDING && var0.equals(var6.arg)) {
                        var6.arg = var1;
                    }
                }

                var4.save();
                Recorder.listedAt = 0L;
                return var1;
            }
        } else {
            return var1.isEmpty() ? null : var1;
        }
    }

    static void save(Recorder.Recording var0) {
        try {
            Files.createDirectories(folder());

            try (BufferedWriter var1 = Files.newBufferedWriter(file(var0.name))) {
                Recorder.GSON.toJson(var0, var1);
            }

            Recorder.listedAt = 0L;
        } catch (IOException var61) {
            RyClient.LOGGER.error("Failed to save recording {}", var0.name, var61);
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
                    Recorder.Recording var3 = (Recorder.Recording)Recorder.GSON.fromJson(var2, Recorder.Recording.class);
                    if (var3 != null && var3.name == null) {
                        var3.name = clean(var0);
                    }

                    var4 = var3;
                }

                return var4;
            } catch (Exception var8) {
                RyClient.LOGGER.error("Failed to read recording {}", var0, var8);
                return null;
            }
        }
    }

    public static boolean delete(String var0) {
        try {
            Recorder.listedAt = 0L;
            return Files.deleteIfExists(file(var0));
        } catch (IOException var2) {
            return false;
        }
    }

    public static List<Recorder.Info> list() {
        if (System.currentTimeMillis() - Recorder.listedAt > 2000L) {
            Recorder.listedAt = System.currentTimeMillis();
            ArrayList<Recorder.Info> var0 = new ArrayList<>();
            HashSet var1 = new HashSet();
            if (Files.isDirectory(folder())) {
                try (Stream<Path> var2 = Files.list(folder())) {
                    for (Path var4 : var2.filter(var0x -> var0x.toString().endsWith(".json")).toList()) {
                        String var5 = var4.getFileName().toString();
                        var5 = var5.substring(0, var5.length() - 5);
                        var1.add(var5);
                        long var6 = Files.getLastModifiedTime(var4).toMillis();
                        Entry var8 = Recorder.FILE_CACHE.get(var5);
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
                                Recorder.FILE_CACHE.put(var5, Map.entry(var6, var21));
                                var0.add(var21);
                            }
                        }
                    }
                } catch (IOException var191) {
                    RyClient.LOGGER.error("Failed to list recordings", var191);
                }
            }

            Recorder.FILE_CACHE.keySet().retainAll(var1);
            Recorder.INFO_CACHE.clear();
            var0.stream().sorted((var0x, var1x) -> Long.compare(var1x.created(), var0x.created())).forEach(var0x -> Recorder.INFO_CACHE.put(var0x.name(), var0x));
        }

        return new ArrayList<>(Recorder.INFO_CACHE.values());
    }

    public static List<String> names() {
        return list().stream().map(Recorder.Info::name).toList();
    }
}
