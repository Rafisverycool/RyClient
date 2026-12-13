package com.altarmacro.hunting;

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
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Catcher {
    public static final String[] METHODS = new String[]{"Kill", "Lasso"};
    private static boolean running;
    private static boolean keyDown;
    private static Catcher.Phase phase = Catcher.Phase.FIND;
    private static int ticks;
    private static int cool;
    private static int caught;
    private static int tries;
    private static long startedAt;
    private static String status = "Off";
    private static LivingEntity target;
    private static ModConfig.CatchTarget rule;
    private static final Map<Integer, Long> skip = new HashMap<>();
    private static final Pattern LEVEL = Pattern.compile("\\[Lv\\s*\\d+]\\s*");
    private static final Pattern HEALTH = Pattern.compile("\\s+[\\d.,]+[kKmM]?/[\\d.,]+[kKmM]?❤.*$");
    private static final Pattern JUNK = Pattern.compile("[^\\p{L}\\p{N} '\\-]");

    private Catcher() {
    }

    private static ModConfig.Catching cfg() {
        return ModConfig.get().katch;
    }

    public static boolean running() {
        return running;
    }

    public static String phaseName() {
        return phase.name();
    }

    public static String status() {
        return status;
    }

    public static int caught() {
        return caught;
    }

    public static int progress() {
        return caught * 7 + tries;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        toggle(Minecraft.getInstance());
                        return 1;
                    }))
                .then(ClientCommands.literal("start").executes(var0x -> {
                    start(Minecraft.getInstance());
                    return 1;
                })))
            .then(ClientCommands.literal("stop").executes(var0x -> {
                stop(Minecraft.getInstance(), "Stopped.");
                return 1;
            }));
    }

    public static void toggle(Minecraft var0) {
        if (running) {
            stop(var0, "Stopped.");
        } else {
            start(var0);
        }
    }

    public static void start(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            if (!AltarMacroClient.config().moduleOn("HUNTING")) {
                say(var0, ChatFormatting.RED, "the Hunting module is off (Modules page).");
            } else if (cfg().targets.stream().noneMatch(var0x -> var0x.on)) {
                say(var0, ChatFormatting.RED, "no mobs on your list are switched on (Auto Catch tab, Mobs).");
            } else {
                running = true;
                startedAt = System.currentTimeMillis();
                tries = 0;
                caught = 0;
                skip.clear();
                go(Catcher.Phase.FIND);
                say(var0, ChatFormatting.GREEN, "started.");
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            status = "Off";
            target = null;
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                say(var0, ChatFormatting.GRAY, var1 + " (" + caught + " caught)");
            }
        }
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        AltarMacro.say(var0, var1, "Auto Catch: " + var2);
    }

    private static void go(Catcher.Phase var0) {
        if (var0 != phase) {
            Log.log("catcher", "phase %s -> %s", phase, var0);
        }

        phase = var0;
        ticks = 0;
    }

    static String clean(String var0) {
        String var1 = ChatFormatting.stripFormatting(var0);
        if (var1 == null) {
            return "";
        } else {
            var1 = LEVEL.matcher(var1).replaceAll("");
            var1 = HEALTH.matcher(var1).replaceAll("");
            return JUNK.matcher(var1).replaceAll("").trim().replaceAll("\\s+", " ");
        }
    }

    public static String nameOf(Minecraft var0, LivingEntity var1) {
        if (var1.hasCustomName() && var1.getCustomName() != null) {
            return clean(var1.getCustomName().getString());
        } else {
            AABB var2 = var1.getBoundingBox().inflate(0.4, 0.0, 0.4).expandTowards(0.0, 2.2, 0.0);
            String var3 = "";

            for (ArmorStand var5 : var0.level.getEntitiesOfClass(ArmorStand.class, var2, var0x -> var0x.hasCustomName() && var0x.isCustomNameVisible())) {
                String var6 = clean(var5.getCustomName().getString());
                if (!var6.isEmpty() && !var6.equalsIgnoreCase("REEL")) {
                    var3 = var6;
                }
            }

            return var3;
        }
    }

    public static List<String> nearby(Minecraft var0) {
        LinkedHashMap<String, Double> var1 = new LinkedHashMap<>();
        LocalPlayer var2 = var0.player;
        if (var2 != null && var0.level != null) {
            for (Entity var4 : var0.level.entitiesForRendering()) {
                if (var4 instanceof LivingEntity var5
                    && !(var4 instanceof Player)
                    && !(var4 instanceof ArmorStand)
                    && var4.isAlive()
                    && !(var4.distanceTo(var2) > 48.0F)) {
                    String var6 = nameOf(var0, var5);
                    if (!var6.isEmpty()) {
                        var1.merge(var6, (double)var4.distanceTo(var2), Math::min);
                    }
                }
            }

            ArrayList<String> var7 = new ArrayList<>(var1.keySet());
            var7.sort(Comparator.comparingDouble(var1::get));
            return (List<String>)(var7.size() > 12 ? var7.subList(0, 12) : var7);
        } else {
            return List.of();
        }
    }

    private static ModConfig.CatchTarget ruleFor(String var0) {
        String var1 = var0.toLowerCase(Locale.ROOT);

        for (ModConfig.CatchTarget var3 : cfg().targets) {
            if (var3.on && !var3.name.isBlank() && var1.contains(var3.name.toLowerCase(Locale.ROOT))) {
                return var3;
            }
        }

        return null;
    }

    static ArmorStand reelSign(Minecraft var0, Vec3 var1, double var2) {
        for (ArmorStand var5 : var0.level.getEntitiesOfClass(ArmorStand.class, new AABB(var1, var1).inflate(var2), var0x -> var0x.hasCustomName())) {
            String var6 = ChatFormatting.stripFormatting(var5.getCustomName().getString());
            if (var6 != null && var6.trim().equalsIgnoreCase("REEL")) {
                return var5;
            }
        }

        return null;
    }

    public static void tick(Minecraft var0) {
        int var1 = cfg().key;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        boolean var3 = var1 == ModConfig.get().hunt.key && !running && cfg().targets.stream().noneMatch(var0x -> var0x.on);
        if (var2 && !keyDown && !var3 && var0.gui.screen() == null && var0.player != null && (running || AltarMacroClient.config().moduleOn("HUNTING"))) {
            toggle(var0);
        }

        keyDown = var2;
        if (running) {
            LocalPlayer var4 = var0.player;
            if (var4 == null || var0.level == null) {
                stop(var0, null);
            } else if (var0.gui.screen() != null) {
                Walker.halt();
                status = "Paused while a menu is open";
            } else {
                ticks++;
                if (cool > 0) {
                    cool--;
                }

                long var5 = System.currentTimeMillis();
                skip.values().removeIf(var2x -> var2x < var5);
                if (phase != Catcher.Phase.FIND && (target == null || !target.isAlive() || target.isRemoved())) {
                    if (target != null
                        && (phase == Catcher.Phase.KILL || phase == Catcher.Phase.REEL || phase == Catcher.Phase.LASSO)
                        && target.distanceTo(var4) < 12.0F) {
                        caught++;
                    }

                    target = null;
                    Walker.stop();
                    go(Catcher.Phase.FIND);
                }

                switch (phase) {
                    case FIND:
                        find(var0, var4);
                        break;
                    case GO:
                        approach(var0, var4);
                        break;
                    case KILL:
                        kill(var0, var4);
                        break;
                    case LASSO:
                        lasso(var0, var4);
                        break;
                    case REEL:
                        reel(var0, var4);
                }
            }
        }
    }

    private static void find(Minecraft var0, LocalPlayer var1) {
        LivingEntity var2 = null;
        ModConfig.CatchTarget var3 = null;
        double var4 = Double.MAX_VALUE;

        for (Entity var7 : var0.level.entitiesForRendering()) {
            if (var7 instanceof LivingEntity var8
                && !(var7 instanceof Player)
                && !(var7 instanceof ArmorStand)
                && var7.isAlive()
                && !skip.containsKey(var7.getId())) {
                double var9 = var7.distanceTo(var1);
                if (!(var9 > cfg().range) && !(var9 >= var4)) {
                    ModConfig.CatchTarget var11 = ruleFor(nameOf(var0, var8));
                    if (var11 != null) {
                        var4 = var9;
                        var2 = var8;
                        var3 = var11;
                    }
                }
            }
        }

        if (var2 == null) {
            status = "Looking for mobs on your list";
            Walker.halt();
        } else {
            target = var2;
            rule = var3;
            tries++;
            go(Catcher.Phase.GO);
            status = "Going to " + var3.name + " (" + Math.round(var4) + " blocks)";
        }
    }

    private static double reachTo(LocalPlayer var0, Entity var1) {
        Vec3 var2 = var0.getEyePosition();
        AABB var3 = var1.getBoundingBox();
        return var2.distanceTo(
            new Vec3(Math.clamp(var2.x, var3.minX, var3.maxX), Math.clamp(var2.y, var3.minY, var3.maxY), Math.clamp(var2.z, var3.minZ, var3.maxZ))
        );
    }

    private static boolean holdSlot(Minecraft var0, LocalPlayer var1) {
        int var2 = -1;
        if (rule.method == 1) {
            for (int var3 = 0; var3 < 9; var3++) {
                if (InventoryHelper.name(var1.getInventory().getItem(var3)).contains("Lasso")) {
                    var2 = var3;
                }
            }

            if (var2 < 0) {
                stop(var0, "no Lasso in your hotbar.");
                return false;
            }
        } else if (cfg().weaponSlot > 0) {
            var2 = cfg().weaponSlot - 1;
        }

        if (var2 >= 0 && var1.getInventory().getSelectedSlot() != var2) {
            PlayerActions.selectSlot(var1, var2);
            cool = Math.max(cool, 3);
        }

        return true;
    }

    private static void approach(Minecraft var0, LocalPlayer var1) {
        if (holdSlot(var0, var1)) {
            double var2 = rule.method == 1 ? cfg().lassoRange : cfg().reach;
            double var4 = reachTo(var1, target);
            if (var4 <= var2) {
                Walker.halt();
                go(rule.method == 1 ? Catcher.Phase.LASSO : Catcher.Phase.KILL);
            } else {
                Walker.Status var6 = Walker.walkTo(var0, var1, target.position(), Math.max(1.0, var2 - 0.8), target);
                if (var6 == Walker.Status.FAILED || ticks > 600) {
                    giveUp(var0, "can't get to it");
                }

                status = "Going to " + rule.name + " (" + Math.round(var4) + " blocks)";
            }
        }
    }

    private static void giveUp(Minecraft var0, String var1) {
        if (target != null) {
            skip.put(target.getId(), System.currentTimeMillis() + 20000L);
        }

        status = "Left " + (rule == null ? "it" : rule.name) + ": " + var1;
        target = null;
        Walker.stop();
        go(Catcher.Phase.FIND);
    }

    private static void kill(Minecraft var0, LocalPlayer var1) {
        if (holdSlot(var0, var1)) {
            if (reachTo(var1, target) > cfg().reach + 0.6) {
                go(Catcher.Phase.GO);
            } else {
                Walker.halt();
                Rotator.track(target);
                status = "Hitting " + rule.name;
                boolean var2 = var0.hitResult instanceof EntityHitResult var3 && var3.getEntity() == target;
                if (var2 && cool == 0) {
                    PlayerActions.attack(var0);
                    cool = Math.max(1, 20 / Math.max(1, cfg().cps));
                }

                if (ticks > 600) {
                    giveUp(var0, "still alive after 30 s");
                }
            }
        }
    }

    private static void lasso(Minecraft var0, LocalPlayer var1) {
        if (holdSlot(var0, var1)) {
            if (reachTo(var1, target) > cfg().lassoRange + 1.0) {
                go(Catcher.Phase.GO);
            } else {
                Walker.halt();
                Rotator.track(target);
                status = "Throwing the Lasso at " + rule.name;
                boolean var2 = var0.hitResult instanceof EntityHitResult var3 && var3.getEntity() == target;
                if (cool == 0 && ticks > 3 && (var2 || Rotator.near(3.0F))) {
                    PlayerActions.useHeldItem(var0, var1);
                    cool = 10;
                    go(Catcher.Phase.REEL);
                }

                if (ticks > 200) {
                    giveUp(var0, "couldn't hook it");
                }
            }
        }
    }

    private static void reel(Minecraft var0, LocalPlayer var1) {
        Rotator.track(target);
        status = "Waiting for REEL";
        if (cool == 0 && reelSign(var0, var1.position(), 12.0) != null) {
            PlayerActions.useHeldItem(var0, var1);
            cool = 10;
            status = "Reeling in " + rule.name;
            ticks = 0;
        }

        if (ticks > 20 * cfg().reelWait) {
            go(Catcher.Phase.LASSO);
        }
    }

    public static void draw() {
        if (running && target != null) {
            Gizmos.cuboid(target.getBoundingBox(), GizmoStyle.strokeAndFill(-11870592, 2.0F, 541777536));
        }
    }

    private static enum Phase {
        FIND,
        GO,
        KILL,
        LASSO,
        REEL;
    }
}
