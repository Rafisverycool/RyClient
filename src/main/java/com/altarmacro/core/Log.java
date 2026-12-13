package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Log {
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter LINE = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static BufferedWriter out;
    private static Path file;
    private static boolean broken;
    private static int tick;
    private static final Map<String, String> seen = new HashMap<>();

    private Log() {
    }

    public static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("hearth").resolve("logs");
    }

    public static Path file() {
        return file;
    }

    private static BufferedWriter out() {
        if (out == null && !broken) {
            try {
                Path var0 = folder();
                Files.createDirectories(var0);

                try (Stream<Path> var1 = Files.list(var0)) {
                    List var2 = var1.filter(var0x -> var0x.getFileName().toString().endsWith(".log")).sorted(Comparator.comparing(Path::toString)).toList();

                    for (int var3 = 0; var3 < var2.size() - 14; var3++) {
                        Files.deleteIfExists((Path)var2.get(var3));
                    }
                }

                file = var0.resolve("hearth-" + LocalDateTime.now().format(FILE) + ".log");
                out = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
            } catch (IOException var61) {
                broken = true;
                AltarMacroClient.LOGGER.warn("Hearth log: {}", var61.toString());
            }

            return out;
        } else {
            return out;
        }
    }

    public static synchronized void log(String var0, String var1) {
        BufferedWriter var2 = out();
        if (var2 != null) {
            try {
                var2.write(LocalDateTime.now().format(LINE) + " #" + tick + " [" + var0 + "] " + var1);
                var2.newLine();
            } catch (IOException var4) {
                broken = true;
            }
        }
    }

    public static void log(String var0, String var1, Object... var2) {
        log(var0, String.format(Locale.ROOT, var1, var2));
    }

    public static String p(BlockPos var0) {
        return var0 == null ? "-" : var0.getX() + "," + var0.getY() + "," + var0.getZ();
    }

    public static String p(Vec3 var0) {
        return var0 == null ? "-" : String.format(Locale.ROOT, "%.2f,%.2f,%.2f", var0.x, var0.y, var0.z);
    }

    private static void watch(String var0, Supplier<String> var1) {
        String var2;
        try {
            var2 = var1.get();
        } catch (Throwable var4) {
            var2 = "?" + var4;
        }

        if (var2 == null) {
            var2 = "";
        }

        if (!var2.equals(seen.put(var0, var2))) {
            log(var0, var2);
        }
    }

    public static void tick(Minecraft var0) {
        tick++;
        LocalPlayer var1 = var0.player;
        boolean var2 = Failsafes.watching();
        watch("running", () -> var2 ? running() : "nothing");
        if (var2) {
            if (Hunter.running()) {
                watch("hunt", () -> Hunter.phaseName() + " | " + Hunter.status());
            }

            if (Forager.running()) {
                watch("forage", () -> Forager.phaseName() + " | " + Forager.status());
            }

            if (Catcher.running()) {
                watch("catch", () -> Catcher.phaseName() + " | " + Catcher.status());
            }

            if (Fighter.running()) {
                watch("fight", Fighter::status);
            }

            if (Routes.running()) {
                watch("routes", () -> Routes.phaseName() + " | " + Routes.status());
            }

            if (Miner.running()) {
                watch("mine", Miner::status);
            }

            if (WarpTo.running()) {
                watch("warpto", WarpTo::status);
            }

            watch("lobbyswap", LobbySwap::status);
            watch(
                "screen",
                () -> var0.gui.screen() == null ? "none" : var0.gui.screen().getClass().getSimpleName() + " " + var0.gui.screen().getTitle().getString()
            );
            if (var1 != null && tick % 20 == 0) {
                log(
                    "pos",
                    "%s yaw %.1f pitch %.1f ground %s sneak %s slot %d '%s' mana %d hit %s",
                    p(var1.position()),
                    var1.getYRot(),
                    var1.getXRot(),
                    var1.onGround(),
                    var1.isShiftKeyDown(),
                    var1.getInventory().getSelectedSlot() + 1,
                    InventoryHelper.name(var1.getMainHandItem()),
                    Hunter.mana(),
                    hit(var0)
                );
            }
        }

        if (tick % 20 == 0 && out != null) {
            try {
                out.flush();
            } catch (IOException var4) {
            }
        }
    }

    public static String hit(Minecraft var0) {
        if (var0.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK) {
            return "block " + p(var1.getBlockPos()) + " " + var0.level.getBlockState(var1.getBlockPos()).getBlock().getName().getString();
        } else {
            return var0.hitResult instanceof EntityHitResult var3 ? "entity " + var3.getEntity().getName().getString() : "none";
        }
    }

    private static String running() {
        StringBuilder var0 = new StringBuilder();
        if (Hunter.running()) {
            var0.append("Hunting ");
        }

        if (Catcher.running()) {
            var0.append("AutoCatch ");
        }

        if (Forager.running()) {
            var0.append("Foraging ");
        }

        if (Fighter.running()) {
            var0.append("Combat ");
        }

        if (Miner.running()) {
            var0.append("Mining ");
        }

        if (Routes.running()) {
            var0.append("Routes ");
        }

        if (Commissions.running()) {
            var0.append("Commissions ");
        }

        if (WarpTo.running()) {
            var0.append("WarpTo ");
        }

        if (GoTo.running()) {
            var0.append("GoTo ");
        }

        if (Scheduler.running()) {
            var0.append("Scheduler ");
        }

        if (Recorder.playing()) {
            var0.append("Recording ");
        }

        return var0.isEmpty() ? "other" : var0.toString().trim();
    }

    public static void flush() {
        if (out != null) {
            try {
                out.flush();
            } catch (IOException var1) {
            }
        }
    }

    public static void tellWhere(Minecraft var0) {
        flush();
        out();
        AltarMacro.say(var0, ChatFormatting.GRAY, "Log: " + (file == null ? "couldn't make one" : file.toAbsolutePath()) + "  (/h log open opens the folder)");
    }

    public static void open() {
        flush();

        try {
            Files.createDirectories(folder());
        } catch (IOException var2) {
        }

        try {
            new ProcessBuilder("explorer.exe", folder().toAbsolutePath().toString()).start();
        } catch (IOException var1) {
        }
    }
}
