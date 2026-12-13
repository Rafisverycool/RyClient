package com.altarmacro.foraging;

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


import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class Forager {
    public static final String[] TREES = new String[]{"Fig + Mangrove", "Fig", "Mangrove", "Your own list", "Whitelist"};
    public static final LinkedHashMap<String, List<String>> KINDS = new LinkedHashMap<>();
    public static final String[] ORDERS;
    public static final String[] TREE_MODES;
    private static final List<String> FIG;
    private static final List<String> MANGROVE;
    private static final int MAX_LOGS = 1500;
    private static final int TREE_RADIUS = 12;
    private static final int FAR = 48;
    private static boolean running;
    private static Forager.Phase phase;
    private static String status;
    private static Level level;
    private static Set<Block> logs;
    private static final Set<BlockPos> tree;
    private static int present;
    private static Forager.Shot shot;
    private static BlockPos spot;
    private static final Map<BlockPos, Long> skip;
    private static final Set<BlockPos> unreachable;
    private static final Set<BlockPos> tried;
    private static int ticks;
    private static int off;
    private static boolean wasGround;
    private static boolean attackHeld;
    private static boolean jumpHeld;
    private static double groundY;
    private static boolean hopping;
    private static double roof;
    private static Set<BlockPos> part;
    private static boolean nearest;
    private static boolean gift;
    private static int passes;
    private static final int MAX_PASSES = 4;
    private static BlockPos hitPos;
    private static int hitTicks;
    private static double breakTicks;
    private static double slowest;
    private static Vec3 nextAim;
    private static boolean nextKnown;
    private static Vec3 lastPos;
    private static int logsCut;
    private static int treesDone;
    private static long startedAt;
    private static long throwReady;
    private static long thrownAt;
    private static final Map<BlockPos, Integer> misses;
    private static final Map<BlockPos, Integer> fails;
    private static final Map<BlockPos, Integer> throwWalks;
    private static final Map<BlockPos, Integer> walks;
    private static final Set<BlockPos> failed;
    private static final Set<Vec3> badAims;
    private static BlockPos throwNext;
    private static boolean toThrow;
    private static boolean wholeHop;
    private static final Set<BlockPos> lowHead;
    private static final Set<BlockPos> trunk;
    private static int bottom;
    private static BlockPos walkLog;
    private static Forager.Shot onWay;
    private static boolean keyDown;
    private static boolean onRoute;
    private static boolean goingBack;
    private static boolean onFoot;
    private static long progressAt;
    private static int step;
    private static int quiet;
    private static float lookYaw;
    private static final long REGEN_WAIT_MS = 8000L;
    private static long restUntil;
    private static boolean noTrees;
    private static final Map<ModConfig.TreeMark, List<Vec3[]>> shapes;
    private static long shapesAt;
    private static final float LEVEL = 5.0F;
    private static boolean footOnly;
    private static long footAt;
    private static final Set<BlockPos> started;
    private static Level startedIn;
    private static final Set<BlockPos> foot;
    private static boolean footFirst;
    private static int scanTicks;
    private static final int SCAN = 50;
    private static final int STALL_MS = 6000;
    private static final int MAX_RETURNS = 3;
    private static final List<Forager.Owed> owed;
    private static BlockPos goBack;
    private static boolean revisit;
    private static int treeSize;
    private static final int RAMP = 15;
    private static final int CIRCLE = 117;
    private static Vec3 walkFrom;
    private static int walkStill;
    private static int softTicks;
    private static int resting;
    private static int rests;
    private static Vec3 drift;
    private static int keys;
    private static float keysYaw;
    private static boolean keysDone;
    private static boolean logsHere;
    private static final Set<BlockPos> guarded;
    private static volatile boolean fined;
    public static final String[] SIZES;
    private static final Set<BlockPos> perchTried;
    private static BlockPos perchAt;
    private static int perchTicks;
    private static final double AIR = 25.0;
    private static final double HARD = 70.0;
    private static final double[][] POINTS;
    private static int dwell;
    private static int unseen;

    private Forager() {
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

    public static int logsCut() {
        return logsCut;
    }

    public static int treesDone() {
        return treesDone;
    }

    public static boolean outOfTrees() {
        return !running && noTrees;
    }

    private static ModConfig.Foraging cfg() {
        return ModConfig.get().forage;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                    var0
                                )
                                .executes(var0x -> {
                                    Minecraft var1 = Minecraft.getInstance();
                                    if (running) {
                                        stop(var1, "Stopped.");
                                    } else {
                                        start(var1);
                                    }

                                    return 1;
                                }))
                            .then(ClientCommands.literal("start").executes(var0x -> {
                                start(Minecraft.getInstance());
                                return 1;
                            })))
                        .then(ClientCommands.literal("stop").executes(var0x -> {
                            stop(Minecraft.getInstance(), "Stopped.");
                            return 1;
                        })))
                    .then(addCommand("add")))
                .then(Routes.routeCommand("route", Routes.FORAGING, Forager::start, var0x -> stop(var0x, "Stopped."))))
            .then(
                ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)treeCommand()
                                .then(ClientCommands.literal("list").executes(var0x -> {
                                    listMarks(Minecraft.getInstance());
                                    return 1;
                                })))
                            .then(ClientCommands.literal("outline").executes(var0x -> {
                                cfg().treeOutline = !cfg().treeOutline;
                                ModConfig.get().save();
                                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Tree outlines " + (cfg().treeOutline ? "on." : "off."));
                                return 1;
                            })))
                        .then(ClientCommands.literal("remove").executes(var0x -> {
                            mark(Minecraft.getInstance(), -1);
                            return 1;
                        })))
                    .then(ClientCommands.literal("clear").executes(var0x -> {
                        cfg().treeMarks.clear();
                        ModConfig.get().save();
                        AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "No trees selected any more.");
                        return 1;
                    }))
            );
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addCommand(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .then(Routes.addStep(Routes.FORAGING, "walk")))
                .then(Routes.addStep(Routes.FORAGING, "warp")))
            .then(treeCommand());
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> treeCommand() {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                            "tree"
                        )
                        .executes(var0 -> {
                            mark(Minecraft.getInstance(), 0);
                            return 1;
                        }))
                    .then(ClientCommands.literal("size").executes(var0 -> {
                        sizeInfo(Minecraft.getInstance());
                        return 1;
                    })))
                .then(ClientCommands.literal("whitelist").executes(var0 -> {
                    mark(Minecraft.getInstance(), 1);
                    return 1;
                })))
            .then(ClientCommands.literal("blacklist").executes(var0 -> {
                mark(Minecraft.getInstance(), 2);
                return 1;
            }));
    }

    private static void mark(Minecraft var0, int var1) {
        if (var0.player != null && var0.level != null) {
            if (!running) {
                logs = wanted();
                level = var0.level;
            }

            BlockHitResult var2 = Routes.lookedAt(var0, var0.player, 60.0);
            Set<BlockPos> var3 = var2 == null ? Set.of() : treeAt(var2.getBlockPos());
            if (var3.isEmpty()) {
                AltarMacro.say(var0, ChatFormatting.RED, "No tree there. Look at its trunk, branches or leaves (set to chop: " + TREES[cfg().trees] + ").");
            } else {
                boolean var4 = cfg().treeMarks.removeIf(var1x -> matches(var1x, var3));
                if (var1 < 0) {
                    AltarMacro.say(var0, var4 ? ChatFormatting.GRAY : ChatFormatting.RED, var4 ? "Tree unselected." : "That tree isn't selected.");
                } else {
                    int var5 = Integer.MAX_VALUE;
                    int var6 = 0;

                    for (BlockPos var8 : var3) {
                        var5 = Math.min(var5, var8.getY());
                    }

                    double var13 = 0.0;
                    double var9 = 0.0;

                    for (BlockPos var12 : var3) {
                        if (var12.getY() <= var5 + 3) {
                            var13 += var12.getX();
                            var9 += var12.getZ();
                            var6++;
                        }
                    }

                    ModConfig.TreeMark var14 = new ModConfig.TreeMark();
                    var14.x = (int)Math.round(var13 / var6);
                    var14.y = var5;
                    var14.z = (int)Math.round(var9 / var6);
                    cfg().treeMarks.add(var14);
                    learn(var14, var3);
                    if (var1 > 0) {
                        cfg().treeMode = var1;
                    }

                    int var15 = cfg().treeMarks.size();

                    AltarMacro.say(
                        var0,
                        ChatFormatting.GREEN,
                        "Tree selected ("
                            + var3.size()
                            + " logs, "
                            + SIZES[size(var3.size())].toLowerCase(Locale.ROOT)
                            + "), "
                            + var15
                            + " in total. "
                            + switch (cfg().treeMode) {
                                case 1 -> "Whitelist: only selected trees are chopped.";
                                case 2 -> "Blacklist: selected trees are never chopped.";
                                default -> "Set \"Selected trees\" to whitelist or blacklist in the Foraging tab to use them.";
                            }
                    );
                }

                ModConfig.get().save();
                shapesAt = 0L;
            }
        }
    }

    private static Set<BlockPos> treeAt(BlockPos var0) {
        if (isLog(var0)) {
            Set<BlockPos> var1 = connected(var0);
            if (var1.size() >= cfg().minLogs) {
                return var1;
            }
        }

        ArrayList<BlockPos> var7 = new ArrayList<>();

        for (BlockPos var3 : BlockPos.betweenClosed(var0.offset(-6, -6, -6), var0.offset(6, 6, 6))) {
            if (isLog(var3)) {
                var7.add(var3.immutable());
            }
        }

        var7.sort(Comparator.comparingDouble(var1x -> var1x.distSqr(var0)));
        HashSet var8 = new HashSet();
        Set var9 = Set.of();

        for (BlockPos var5 : var7) {
            if (!var8.contains(var5)) {
                Set var6 = connected(var5);
                if (var6.size() >= cfg().minLogs) {
                    return var6;
                }

                var8.addAll(var6);
                if (var6.size() > var9.size()) {
                    var9 = var6;
                }
            }
        }

        return var9;
    }

    private static void learn(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        if (var1.size() >= Math.max(10, cfg().minLogs)) {
            Set<BlockPos> var2 = bottomOf(var0, var1);
            Set<BlockPos> var3 = feet(var0);
            if (!var3.containsAll(var2)) {
                var3.addAll(var2);
                var0.feet = var3.stream().mapToLong(BlockPos::asLong).toArray();
                ModConfig.get().save();
            }
        }
    }

    static Set<BlockPos> bottomOf(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        HashSet<BlockPos> var2 = new HashSet<>();
        int var3 = Integer.MAX_VALUE;

        for (BlockPos var5 : var1) {
            if (Math.abs(var5.getX() - var0.x) <= 8 && Math.abs(var5.getZ() - var0.z) <= 8) {
                var2.add(var5);
                var3 = Math.min(var3, var5.getY());
            }
        }

        int var6 = var3;
        if (var6 > var0.y + 1) {
            return Set.of();
        } else {
            var2.removeIf(var1x -> !isFoot(var1x, var6));
            return var2;
        }
    }

    static Set<BlockPos> feet(ModConfig.TreeMark var0) {
        HashSet var1 = new HashSet();
        if (var0.feet != null) {
            for (long var5 : var0.feet) {
                var1.add(BlockPos.of(var5));
            }
        }

        return var1;
    }

    private static void drawTrees(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            long var1 = System.currentTimeMillis();
            if (var1 - shapesAt > 2000L) {
                shapesAt = var1;
                shapes.clear();
                if (!running) {
                    logs = wanted();
                    level = var0.level;
                }

                for (ModConfig.TreeMark var4 : cfg().treeMarks) {
                    if (!(Math.hypot(var4.x - var0.player.getX(), var4.z - var0.player.getZ()) > 64.0)) {
                        HashSet var5 = new HashSet();

                        for (BlockPos var7 : BlockPos.betweenClosed(var4.x - 2, var4.y - 2, var4.z - 2, var4.x + 2, var4.y + 40, var4.z + 2)) {
                            if (!var5.contains(var7) && isLog(var7)) {
                                var5.addAll(connected(var7.immutable()));
                            }
                        }

                        learn(var4, var5);
                        if (var5.isEmpty()) {
                            var5.add(new BlockPos(var4.x, var4.y, var4.z));
                        }

                        shapes.put(var4, outline(var5));
                    }
                }
            }

            shapes.forEach((var0x, var1x) -> {
                int var2 = treeColor();

                for (Vec3[] var4x : var1x) {
                    Gizmos.line(var4x[0], var4x[1], var2, 1.5F);
                }
            });
        }
    }

    public static int treeColor() {
        return cfg().treeMode == 1 ? -9508952 : (cfg().treeMode == 2 ? -495247 : -5197640);
    }

    static List<Vec3[]> outline(Set<BlockPos> var0) {
        ArrayList var1 = new ArrayList();

        for (Axis var5 : Axis.values()) {
            Direction var6 = Direction.fromAxisAndDirection(var5, AxisDirection.POSITIVE);
            Direction var7 = var5 == Axis.X ? Direction.UP : Direction.EAST;
            Direction var8 = var5 == Axis.Z ? Direction.UP : Direction.SOUTH;
            HashSet<BlockPos> var9 = new HashSet<>();

            for (BlockPos var11 : var0) {
                for (int var12 = 0; var12 < 4; var12++) {
                    BlockPos var13 = var11.relative(var7, var12 & 1).relative(var8, var12 >> 1);
                    boolean var14 = var0.contains(var13);
                    boolean var15 = var0.contains(var13.relative(var7, -1));
                    boolean var16 = var0.contains(var13.relative(var8, -1));
                    boolean var17 = var0.contains(var13.relative(var7, -1).relative(var8, -1));
                    int var18 = (var14 ? 1 : 0) + (var15 ? 1 : 0) + (var16 ? 1 : 0) + (var17 ? 1 : 0);
                    if (var18 == 1 || var18 == 3 || var18 == 2 && var14 == var17) {
                        var9.add(var13);
                    }
                }
            }

            for (BlockPos var20 : var9) {
                if (!var9.contains(var20.relative(var6, -1))) {
                    BlockPos var21 = var20;

                    while (var9.contains(var21)) {
                        var21 = var21.relative(var6);
                    }

                    var1.add(new Vec3[]{Vec3.atLowerCornerOf(var20), Vec3.atLowerCornerOf(var21)});
                }
            }
        }

        return var1;
    }

    private static void listMarks(Minecraft var0) {
        if (cfg().treeMarks.isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No trees selected. Look at one and use /h foraging add tree.");
        } else {
            AltarMacro.say(var0, ChatFormatting.AQUA, "Selected trees (" + TREE_MODES[cfg().treeMode].toLowerCase(Locale.ROOT) + "):");

            for (ModConfig.TreeMark var2 : cfg().treeMarks) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Tree, " + away(var0, var2));
            }
        }
    }

    public static String away(Minecraft var0, ModConfig.TreeMark var1) {
        return var0.player == null ? "" : Math.round(Math.hypot(var1.x - var0.player.getX(), var1.z - var0.player.getZ())) + " blocks away";
    }

    static boolean matches(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        for (BlockPos var3 : var1) {
            if (Math.abs(var3.getX() - var0.x) <= 2 && Math.abs(var3.getZ() - var0.z) <= 2 && var3.getY() >= var0.y - 2 && var3.getY() <= var0.y + 40) {
                return true;
            }
        }

        return false;
    }

    static boolean allowed(int var0, List<ModConfig.TreeMark> var1, Set<BlockPos> var2) {
        if (var0 != 0 && !var1.isEmpty()) {
            for (ModConfig.TreeMark var4 : var1) {
                if (matches(var4, var2)) {
                    return var0 == 1;
                }
            }

            return var0 == 2;
        } else {
            return true;
        }
    }

    private static Set<Block> wanted() {
        ArrayList var0 = new ArrayList();
        int var1 = cfg().trees;
        if (var1 == 0 || var1 == 1) {
            var0.addAll(FIG);
        }

        if (var1 == 0 || var1 == 2) {
            var0.addAll(MANGROVE);
        }

        if (var1 == 3) {
            var0.addAll(cfg().blocks);
        }

        if (var1 == 4) {
            for (String var3 : cfg().kinds) {
                var0.addAll(KINDS.getOrDefault(var3, List.of()));
            }
        }

        return new HashSet<>(Miner.blocks(var0));
    }

    public static void start(Minecraft var0) {
        if (!running && var0.player != null && var0.level != null) {
            noTrees = false;
            if (!AltarMacroClient.config().moduleOn("FORAGING")) {
                AltarMacro.say(var0, ChatFormatting.RED, "The Foraging module is off (Modules page).");
            } else {
                logs = wanted();
                if (logs.isEmpty()) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Foraging is set to your own list, and it's empty (Foraging tab, Trees).");
                } else {
                    ModConfig.Route var1 = Routes.FORAGING.current();
                    if (var1 != null && var1.steps.isEmpty()) {
                        var1 = null;
                    }

                    Commissions.stop(var0, null);
                    Routes.stop(var0, null);
                    Miner.stop(var0, null);
                    GoTo.stop(var0, null);
                    NpcFinder.stop(var0, null);
                    LookAt.stop(var0, null);
                    Walker.stop();
                    running = true;
                    level = var0.level;
                    phase = Forager.Phase.PICK;
                    shot = null;
                    spot = null;
                    lastPos = null;
                    treesDone = 0;
                    logsCut = 0;
                    startedAt = System.currentTimeMillis();
                    restUntil = 0L;
                    thrownAt = 0L;
                    throwReady = 0L;
                    throwNext = null;
                    walkLog = null;
                    onWay = null;
                    footOnly = false;
                    logsHere = false;
                    gift = false;
                    if (startedIn != var0.level) {
                        started.clear();
                        owed.clear();
                    }

                    goBack = null;
                    footFirst = false;
                    revisit = false;
                    scanTicks = 0;
                    startedIn = var0.level;
                    passes = 0;
                    hitPos = null;
                    slowest = 0.0;
                    breakTicks = 0.0;
                    misses.clear();
                    trunk.clear();
                    tree.clear();
                    skip.clear();
                    unreachable.clear();
                    tried.clear();
                    Rotator.release();
                    Rotator.plain(true);
                    status = "Looking for a tree";
                    onFoot = false;
                    goingBack = false;
                    onRoute = var1 != null;
                    quiet = 0;
                    if (onRoute) {
                        step = 0;
                        double var2 = Double.MAX_VALUE;

                        for (int var4 = 0; var4 < var1.steps.size(); var4++) {
                            double var5 = var0.player.position().distanceTo(Vec3.atBottomCenterOf(at(var1.steps.get(var4)).above()));
                            if (var5 < var2) {
                                var2 = var5;
                                step = var4;
                            }
                        }

                        onFoot = true;
                        travel();
                    }

                    int var7 = ModConfig.get().forageKey;
                    takeAxe(var0.player);
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        "Foraging on: "
                            + TREES[cfg().trees]
                            + ", "
                            + ORDERS[cfg().order].toLowerCase(Locale.ROOT)
                            + (onRoute ? ", route \"" + cfg().route + "\" from step " + (step + 1) : "")
                            + ". "
                            + (var7 >= 0 ? "Press " + Ui.keyName(var7) : "/h forage")
                            + " to stop."
                    );
                    if (!var0.player.getMainHandItem().is(ItemTags.AXES)) {
                        AltarMacro.say(var0, ChatFormatting.YELLOW, "You don't seem to be holding an axe.");
                    }
                }
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running && phase == Forager.Phase.PERCH) {
            Hunter.Ether.end(var0);
        }

        perchTried.clear();
        if (running) {
            onRoute = false;
            running = false;
            Walker.level(Float.NaN);
            letGo(var0);
            Routes.Travel.end(var0);
            Walker.stop();
            Rotator.release();
            Rotator.plain(false);
            tree.clear();
            shot = null;
            spot = null;
            level = null;
            status = "Ready when you are";
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Foraging: " + var1 + " (" + logsCut + " logs, " + treesDone + " trees)");
            }
        }
    }

    private static void takeAxe(LocalPlayer var0) {
        takeAxe(var0, cfg().autoAxe);
    }

    private static void takeAxe(LocalPlayer var0, boolean var1) {
        if (var1 && !var0.getMainHandItem().is(ItemTags.AXES)) {
            for (int var2 = 0; var2 < 9; var2++) {
                if (var0.getInventory().getItem(var2).is(ItemTags.AXES)) {
                    var0.getInventory().setSelectedSlot(var2);
                    return;
                }
            }
        }
    }

    public static void onChat(String var0) {
        if (running) {
            String var1 = var0.replaceAll("§.", "").trim();
            if (var1.contains("protected Tree") || var1.contains("Tree Protection Agency")) {
                fined = true;
            }

            if (phase != Forager.Phase.ROUTE && phase != Forager.Phase.LOOK) {
                if (var1.startsWith("You cannot damage a tree while it is regenerating")) {
                    restUntil = System.currentTimeMillis() + 8000L;
                } else if (isGift(var1) && logsHere) {
                    gift = true;
                }
            }
        }
    }

    static boolean isGift(String var0) {
        return var0.startsWith("You helped cut ") && var0.contains("% of the ");
    }

    private static boolean footLog(BlockPos var0) {
        return !foot.isEmpty() && isFoot(var0, bottom);
    }

    private static void owe(long var0) {
        if (logsHere && !foot.isEmpty()) {
            Forager.Owed var2 = null;

            for (Forager.Owed var4 : owed) {
                if (!Collections.disjoint(var4.feet, foot)) {
                    var2 = var4;
                }
            }

            if (var2 == null) {
                owed.add(var2 = new Forager.Owed(new HashSet<>()));
                var2.size = treeSize;
            }

            var2.feet.addAll(foot);
            var2.at = var0;
        }
    }

    private static void dropFoot() {
        owed.removeIf(var0 -> !Collections.disjoint(var0.feet, foot));
        foot.clear();
    }

    private static void scan(Minecraft var0, LocalPlayer var1, long var2) {
        if (logsHere && !tree.isEmpty()) {
            ArrayList var9 = new ArrayList();

            for (BlockPos var11 : foot) {
                if (isLog(var11)) {
                    var9.add(var11);
                }
            }

            tree.addAll(var9);
            trunk.addAll(var9);
            if (var9.isEmpty()) {
                footFirst = false;
            } else if (!footFirst && var2 - progressAt > 6000L && var1.onGround()) {
                footFirst = true;
                skip.keySet().removeAll(var9);
                failed.removeAll(var9);
                walks.clear();
                tried.clear();
                throwNext = null;
                if (shot == null || phase != Forager.Phase.CHOP || !footLog(shot.pos)) {
                    letGo(var0);
                    Walker.stop();
                    onWay = null;
                    set(Forager.Phase.PICK);
                }
            }
        } else if (phase == Forager.Phase.PICK || phase == Forager.Phase.WALK || phase == Forager.Phase.LOOK) {
            Iterator var4 = owed.iterator();

            while (var4.hasNext()) {
                Forager.Owed var5 = (Forager.Owed)var4.next();
                ArrayList var6 = new ArrayList();

                for (BlockPos var8 : var5.feet) {
                    if (isLog(var8)) {
                        var6.add(var8);
                    }
                }

                if (var6.isEmpty()
                    ? var2 - var5.at <= 20000L
                    : var5.returns < 3 && connected((BlockPos)var6.get(0)).size() <= Math.max(cfg().minLogs, var5.size / 2)) {
                    if (!var6.isEmpty() && var2 - var5.at >= 3000L && ((BlockPos)var6.get(0)).closerThan(var1.blockPosition(), 48.0)) {
                        var5.returns++;
                        var5.at = var2;
                        skip.keySet().removeAll(var6);
                        started.addAll(var6);
                        goBack = (BlockPos)var6.get(0);
                        tree.clear();
                        letGo(var0);
                        Walker.stop();
                        onWay = null;
                        spot = null;
                        throwNext = null;
                        set(Forager.Phase.PICK);
                        status = "Going back for " + var6.size() + " logs at the bottom";
                        return;
                    }
                } else {
                    var4.remove();
                }
            }
        }
    }

    static boolean isFoot(BlockPos var0, int var1) {
        return var0.getY() <= var1 + 3;
    }

    private static boolean finishFoot(Minecraft var0, long var1) {
        if (!footOnly && !tree.isEmpty()) {
            addLoose();
            boolean var3 = false;

            for (BlockPos var5 : tree) {
                var3 = var3 || footLog(var5) && isLog(var5);
            }

            if (!var3) {
                return false;
            } else {
                for (BlockPos var7 : tree) {
                    if (!isFoot(var7, bottom) && isLog(var7)) {
                        skip.put(var7, var1 + 60000L);
                    }
                }

                started.removeIf(var0x -> tree.contains(var0x) && !isFoot(var0x, bottom));
                tree.removeIf(var0x -> !isFoot(var0x, bottom));
                skip.keySet().removeAll(tree);
                forget();
                letGo(var0);
                Walker.stop();
                shot = null;
                spot = null;
                onWay = null;
                gift = false;
                footOnly = true;
                logsHere = true;
                passes = 0;
                progressAt = var1;
                footAt = var1;
                set(Forager.Phase.PICK);
                status = "Clearing the bottom of the tree";
                return true;
            }
        } else {
            return false;
        }
    }

    private static void treeDown(Minecraft var0, long var1) {
        treesDone++;
        leave(var0, var1);
    }

    private static void leave(Minecraft var0, long var1) {
        Walker.level(5.0F);
        owe(var1);
        footOnly = false;
        logsHere = false;
        gift = false;
        started.removeAll(tree);

        for (BlockPos var4 : tree) {
            if (isLog(var4)) {
                skip.put(var4, var1 + 60000L);
            }
        }

        tree.clear();
        letGo(var0);
        Walker.stop();
        shot = null;
        spot = null;
        onWay = null;
        throwNext = null;
        set(Forager.Phase.PICK);
    }

    public static void tick(Minecraft var0) {
        int var1 = ModConfig.get().forageKey;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null && (running || AltarMacroClient.config().moduleOn("FORAGING"))) {
            if (running) {
                stop(var0, "Stopped.");
            } else {
                start(var0);
            }
        }

        keyDown = var2;
        if (running) {
            LocalPlayer var3 = var0.player;
            if (fined && var3 != null) {
                fined = false;
                guarded.addAll(tree);
                started.removeAll(tree);
                AltarMacro.say(var0, ChatFormatting.RED, "Foraging: that's a protected tree (fined). Leaving it and never chopping it again.");
                leave(var0, System.currentTimeMillis());
            } else if (var3 != null && var0.level != null && var0.level == level) {
                if (lastPos != null && !warping() && var3.position().distanceTo(lastPos) > 6.0) {
                    stop(var0, "you were teleported.");
                } else {
                    lastPos = var3.position();
                    if (var0.gui.screen() != null) {
                        letGo(var0);
                        Routes.Travel.end(var0);
                        status = "Paused while a menu is open";
                        progressAt = System.currentTimeMillis();
                    } else {
                        long var4 = System.currentTimeMillis();
                        if (cfg().stopAfterMin > 0 && var4 - startedAt > cfg().stopAfterMin * 60000L) {
                            stop(var0, "time's up.");
                        } else {
                            skip.values().removeIf(var2x -> var2x < var4);
                            if (footOnly && !tree.isEmpty() && (restUntil > 0L || var4 - footAt > 180000L)) {
                                if (restUntil > 0L) {
                                    dropFoot();
                                }

                                restUntil = 0L;
                                treeDown(var0, var4);
                            }

                            if (restUntil > 0L && !tree.isEmpty() && tree.size() < cfg().minLogs) {
                                dropFoot();
                                restUntil = 0L;
                                leave(var0, var4);
                            }

                            if (restUntil > 0L) {
                                if (var4 < restUntil) {
                                    letGo(var0);
                                    Walker.halt();
                                    Rotator.release();
                                    progressAt = var4;
                                    status = "Tree is growing back, waiting " + ((restUntil - var4) / 1000L + 1L) + "s";
                                    return;
                                }

                                restUntil = 0L;
                                skip.keySet().removeAll(tree);
                                tree.clear();
                                Walker.stop();
                                shot = null;
                                spot = null;
                                onWay = null;
                                set(Forager.Phase.PICK);
                            }

                            if (gift) {
                                gift = false;
                                if (!footOnly && !finishFoot(var0, var4)) {
                                    treeDown(var0, var4);
                                }
                            }

                            if (!tree.isEmpty()
                                && phase != Forager.Phase.ROUTE
                                && phase != Forager.Phase.LOOK
                                && var3.onGround()
                                && var4 - progressAt > (logsHere ? 30000 : (onRoute ? 15000 : '鱀'))) {
                                boolean var6 = logsHere && finishFoot(var0, var4);
                                AltarMacro.say(
                                    var0,
                                    ChatFormatting.GRAY,
                                    "Foraging: can't get to "
                                        + (logsHere ? "the rest of this tree" : "this tree")
                                        + ", "
                                        + (var6 ? "doing the bottom." : "moving on.")
                                );
                                if (!var6) {
                                    leave(var0, var4);
                                }
                            }

                            if (++scanTicks >= 50) {
                                scanTicks = 0;
                                scan(var0, var3, var4);
                            }

                            if (phase != Forager.Phase.THROW && phase != Forager.Phase.LOOK) {
                                if (softTicks > 0 && (--softTicks == 0 || softTicks < cfg().throwTurnMs / 50 && Rotator.near(2.0F))) {
                                    softTicks = 0;
                                    Rotator.soft(0);
                                }
                            } else {
                                Rotator.soft(phase == Forager.Phase.LOOK ? 700 : cfg().throwTurnMs);
                                softTicks = cfg().throwTurnMs / 50 + 5;
                            }

                            ticks++;
                            switch (phase) {
                                case PICK:
                                    pick(var0, var3, var4);
                                    break;
                                case WALK:
                                    walk(var0, var3);
                                    break;
                                case CHOP:
                                    chop(var0, var3, var4);
                                    break;
                                case THROW:
                                    throwAxe(var0, var3, var4);
                                    break;
                                case ROUTE:
                                    route(var0, var3);
                                    break;
                                case LOOK:
                                    lookAround(var0, var3);
                                    break;
                                case PERCH:
                                    perch(var0, var3, var4);
                            }
                        }
                    }
                }
            } else {
                stop(var0, var3 == null ? null : "you changed worlds.");
            }
        }
    }

    private static void set(Forager.Phase var0) {
        if (var0 != phase) {
            Log.log("forager", "phase %s -> %s", phase, var0);
        }

        phase = var0;
        ticks = 0;
    }

    private static void pick(Minecraft var0, LocalPlayer var1, long var2) {
        if (hopping && !var1.onGround() && !var1.isInWater()) {
            Forager.Shot var4 = airPick(var0, var1);
            if (var4 != null) {
                shot = var4;
                wholeHop = false;
                off = 0;
                set(Forager.Phase.CHOP);
                status = "Jumping for high logs";
                return;
            }

            if ((phase != Forager.Phase.PICK || ticks % 3 == 0) && nextJump(var0, var1)) {
                return;
            }
        }

        letGo(var0);
        if (!var1.onGround() && !var1.isInWater()) {
            if (phase != Forager.Phase.PICK) {
                set(Forager.Phase.PICK);
            }
        } else {
            List<BlockPos> var14 = remaining(var1);
            if (var14.isEmpty() && logsHere && !cfg().untilGift && finishFoot(var0, var2)) {
                var14 = remaining(var1);
            }

            if (var14.isEmpty() && logsHere && (cfg().untilGift || footOnly) && again(var0)) {
                var14 = remaining(var1);
            }

            if (var14.isEmpty()) {
                if (!tree.isEmpty() && logsHere) {
                    owe(var2);
                    if (!revisit) {
                        treesDone++;
                    }

                    Walker.level(5.0F);
                }

                started.removeAll(tree);

                for (BlockPos var6 : tree) {
                    if (isLog(var6)) {
                        skip.putIfAbsent(var6, var2 + 60000L);
                    }
                }

                ModConfig.Route var15 = onRoute ? Routes.FORAGING.current() : null;
                if (var15 != null ? !findTree(at(var15.steps.get(step)).above(), cfg().routeRange, 8, 10) : !findTree(var1.blockPosition(), cfg().range, 8, 10)
                    )
                 {
                    if (var15 != null) {
                        stepDone(var0, var1, var15);
                    } else {
                        startLooking(var1);
                    }

                    return;
                }

                var14 = remaining(var1);
                progressAt = var2;
                if (var15 != null) {
                    takeAxe(var1, true);
                }
            }

            takeAxe(var1);
            hopping = false;
            if (throwNext != null) {
                BlockPos var16 = throwNext;
                if (isLog(var16) && !skip.containsKey(var16) && throwAt(var0, var1, var16, var2)) {
                    return;
                }

                throwNext = null;
            }

            Vec3 var17 = var1.position();
            double var18 = canJump(var1) && !lowHead.contains(var1.blockPosition()) ? room(var0, var1, var17) : 0.0;
            int var8 = 0;
            Iterator var9 = var14.iterator();

            while (true) {
                if (var9.hasNext()) {
                    BlockPos var10 = (BlockPos)var9.next();
                    if (skip.containsKey(var10)) {
                        continue;
                    }

                    if (failed.contains(var10)) {
                        if (throwAt(var0, var1, var10, var2)) {
                            return;
                        }
                        continue;
                    }

                    Forager.Shot var11 = fromHere(var1, var17, var14, var10.getY(), 0.0);
                    if (var11 == null && throwFirst()) {
                        ArrayList<BlockPos> var12 = new ArrayList<>(var14);
                        var12.removeIf(Forager::footLog);
                        Forager.Shot var13 = throwShot(var1, var12, var10.getY());
                        if (var13 != null) {
                            beginThrow(var13);
                            return;
                        }
                    }

                    if (var11 == null && var18 > 0.0) {
                        var11 = fromHere(var1, var17, var14, var10.getY(), var18);
                    }

                    if (var11 != null) {
                        shot = var11.rise > 0.0 ? steady(var1, var17, var18, var11) : var11;
                        off = 0;
                        wholeHop = true;
                        wasGround = true;
                        groundY = var1.getY();
                        roof = var18;
                        set(Forager.Phase.CHOP);
                        status = var11.rise > 0.0 ? "Jumping for high logs" : "Chopping";
                        return;
                    }

                    if (var10.getY() - var1.getY() > 5.0 && perchFor(var0, var1, var10)) {
                        return;
                    }

                    spot = walks.getOrDefault(var10, 0) < 4 ? findSpot(var0, var1, var10) : null;
                    if (spot != null) {
                        walks.merge(var10, 1, Integer::sum);
                        Walker.stop();
                        walkLog = var10;
                        toThrow = false;
                        onWay = null;
                        set(Forager.Phase.WALK);
                        status = "Moving to the next log";
                        return;
                    }

                    if (throwAt(var0, var1, var10, var2)) {
                        return;
                    }

                    if (perchFor(var0, var1, var10)) {
                        return;
                    }

                    if (++var8 < 3) {
                        continue;
                    }
                }

                if (phase != Forager.Phase.PICK) {
                    set(Forager.Phase.PICK);
                }
                break;
            }
        }
    }

    private static void addLoose() {
        int var0 = Integer.MAX_VALUE;
        int var1 = var0;
        int var2 = var0;
        int var3 = Integer.MIN_VALUE;
        int var4 = var3;
        int var5 = var3;

        for (BlockPos var7 : tree) {
            var0 = Math.min(var0, var7.getX());
            var3 = Math.max(var3, var7.getX());
            var1 = Math.min(var1, var7.getY());
            var4 = Math.max(var4, var7.getY());
            var2 = Math.min(var2, var7.getZ());
            var5 = Math.max(var5, var7.getZ());
        }

        if (var3 >= var0) {
            HashSet var10 = new HashSet<>(tree);

            for (BlockPos var8 : BlockPos.betweenClosed(var0 - 2, var1 - 1, var2 - 2, var3 + 2, var4 + 3, var5 + 2)) {
                if (!var10.contains(var8) && isLog(var8)) {
                    Set var9 = connected(var8.immutable());
                    var10.addAll(var9);
                    if (var9.size() < cfg().minLogs) {
                        tree.addAll(var9);
                    }
                }
            }

            if (footOnly) {
                tree.removeIf(var0x -> !isFoot(var0x, bottom));
            }
        }
    }

    private static boolean again(Minecraft var0) {
        addLoose();
        int var1 = 0;

        for (BlockPos var3 : tree) {
            if (isLog(var3)) {
                var1++;
            }
        }

        if (var1 == 0) {
            return false;
        } else if (++passes > 4) {
            AltarMacro.say(
                var0, ChatFormatting.YELLOW, "Foraging: can't get to the last " + var1 + " log" + (var1 == 1 ? "" : "s") + " of this tree, moving on."
            );
            return false;
        } else {
            skip.keySet().removeAll(tree);
            forget();
            status = "Going over the last " + var1 + " logs";
            return true;
        }
    }

    private static void forget() {
        unreachable.clear();
        tried.clear();
        misses.clear();
        fails.clear();
        throwWalks.clear();
        walks.clear();
        failed.clear();
        badAims.clear();
        throwNext = null;
        lowHead.clear();
    }

    private static BlockPos at(ModConfig.RouteStep var0) {
        return new BlockPos(var0.x, var0.y, var0.z);
    }

    public static int routeIndex() {
        return running && onRoute ? step : -1;
    }

    private static boolean warping() {
        ModConfig.Route var0 = Routes.FORAGING.current();
        return phase == Forager.Phase.ROUTE && !onFoot && var0 != null && step < var0.steps.size() && var0.steps.get(step).type.equals("warp");
    }

    private static void travel() {
        Rotator.release();
        Rotator.plain(false);
        Walker.stop();
        Routes.Travel.begin();
        set(Forager.Phase.ROUTE);
    }

    private static void chopHere(Minecraft var0) {
        Routes.Travel.end(var0);
        Walker.stop();
        Rotator.release();
        Rotator.plain(true);
        tree.clear();
        set(Forager.Phase.PICK);
    }

    private static void route(Minecraft var0, LocalPlayer var1) {
        ModConfig.Route var2 = Routes.FORAGING.current();
        if (var2 != null && step < var2.steps.size()) {
            ModConfig.RouteStep var3 = var2.steps.get(step);
            Routes.Travel.Result var4 = Routes.Travel.go(var0, var1, onFoot ? new ModConfig.RouteStep("walk", var3.x, var3.y, var3.z) : var3, step + 1);
            status = Routes.Travel.status;
            if (var4 == Routes.Travel.Result.FAILED) {
                if (goingBack) {
                    nextStep(var0, var1, var2);
                } else if (onFoot && var3.type.equals("warp")) {
                    onFoot = false;
                    travel();
                } else {
                    stop(var0, Routes.Travel.status);
                }
            } else if (var4 == Routes.Travel.Result.DONE) {
                Routes.Travel.end(var0);
                boolean var5 = goingBack;
                onFoot = false;
                if (var5) {
                    nextStep(var0, var1, var2);
                } else {
                    chopHere(var0);
                }
            }
        } else {
            stop(var0, "the route is gone.");
        }
    }

    private static void stepDone(Minecraft var0, LocalPlayer var1, ModConfig.Route var2) {
        ModConfig.RouteStep var3 = var2.steps.get((step + 1) % var2.steps.size());
        if (var3.type.equals("warp") && var1.position().distanceTo(Vec3.atBottomCenterOf(at(var2.steps.get(step)).above())) > 1.0) {
            onFoot = true;
            goingBack = true;
            travel();
        } else {
            nextStep(var0, var1, var2);
        }
    }

    private static void nextStep(Minecraft var0, LocalPlayer var1, ModConfig.Route var2) {
        onFoot = false;
        goingBack = false;
        if (++quiet > var2.steps.size()) {
            if (!cfg().ignoreRoute) {
                noTrees = true;
                stop(var0, "no trees left on the route." + listHint());
            } else {
                onRoute = false;
                AltarMacro.say(var0, ChatFormatting.AQUA, "No trees left on the route, looking for others nearby.");
                chopHere(var0);
            }
        } else {
            step = (step + 1) % var2.steps.size();
            travel();
        }
    }

    private static String listHint() {
        return cfg().treeMode == 1 && !cfg().treeMarks.isEmpty() ? " Only your selected trees count (whitelist)." : "";
    }

    private static void startLooking(LocalPlayer var0) {
        lookYaw = var0.getYRot();
        status = "Looking around for trees";
        set(Forager.Phase.LOOK);
    }

    static double circle(double var0) {
        double var2 = 3.5294117647058822;
        if (var0 <= 0.0) {
            return 0.0;
        } else if (var0 >= 117.0) {
            return 360.0;
        } else if (var0 < 15.0) {
            return var2 * var0 * var0 / 30.0;
        } else {
            return var0 > 102.0 ? 360.0 - var2 * (117.0 - var0) * (117.0 - var0) / 30.0 : var2 * (var0 - 7.5);
        }
    }

    private static void lookAround(Minecraft var0, LocalPlayer var1) {
        if (ticks % 40 == 1 && findTree(var1.blockPosition(), 48, 16, 16)) {
            status = "Found a tree further away";
            progressAt = System.currentTimeMillis();
            set(Forager.Phase.PICK);
        } else if (ticks > 127) {
            noTrees = true;
            stop(var0, "no trees left around here." + listHint());
        } else {
            Rotator.lookAt(Mth.wrapDegrees(lookYaw + (float)circle(ticks)), 5.0F);
        }
    }

    private static void walk(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = null;
        if (cfg().chopMoving) {
            if (onWay != null && !isLog(onWay.pos)) {
                broke(var1);
                onWay = null;
            }

            if (!isLog(walkLog)) {
                endWalk(var0);
                return;
            }

            Vec3 var3 = var1.getEyePosition();
            if (var1.onGround()
                && (
                    toThrow || ticks % 5 == 0 && throwFirst() && !footLog(walkLog)
                        ? throwShot(var1, List.of(walkLog), walkLog.getY()) != null
                        : aimAt(var1, var3, walkLog) != null
                )) {
                endWalk(var0);
                return;
            }

            if (onWay != null) {
                Vec3 var4 = sees(var1, var3, onWay.aim, onWay.pos) ? onWay.aim : aimNear(var1, var3, onWay.pos);
                onWay = var4 == null ? null : new Forager.Shot(onWay.pos, var4);
            }

            if (onWay == null && ticks % 4 == 0) {
                onWay = fromHere(var1, var1.position(), remaining(var1), walkLog.getY(), 0.0);
            }

            if (onWay != null) {
                var2 = onWay.aim;
            } else if (Vec3.atCenterOf(walkLog).distanceTo(var3) < 8.0) {
                var2 = Vec3.atCenterOf(walkLog);
            }
        }

        if (!logsHere && !toThrow && onWay == null) {
            Vec3 var5 = foot(trunk, walkLog);
            if (var5.distanceTo(var1.getEyePosition()) > 4.0) {
                var2 = var5;
            }
        }

        Walker.Status var6 = Walker.walkLooking(var0, var1, Vec3.atBottomCenterOf(spot), 0.35, var2);
        attack(var0, onWay != null && Walker.watching() && on(var0, onWay.pos));
        if (walkFrom != null && !(var1.position().distanceTo(walkFrom) > 0.4)) {
            walkStill++;
        } else {
            walkFrom = var1.position();
            walkStill = 0;
        }

        if (var6 == Walker.Status.WALKING && walkStill > 40) {
            Log.log("forager", "walking to %s for log %s: not moving, giving that spot up", Log.p(spot), Log.p(walkLog));
            var6 = Walker.Status.FAILED;
        }

        if (var6 != Walker.Status.WALKING || ticks >= 400) {
            walkFrom = null;
            if (var6 == Walker.Status.ARRIVED) {
                tried.add(spot);
            } else {
                unreachable.add(spot);
            }

            Walker.stop();
            spot = null;
            set(Forager.Phase.PICK);
        }
    }

    static Vec3 foot(Set<BlockPos> var0, BlockPos var1) {
        double var2 = 0.0;
        double var4 = 0.0;
        int var6 = 0;

        for (BlockPos var8 : var0) {
            if (var8.getY() == var1.getY() && Math.abs(var8.getX() - var1.getX()) <= 4 && Math.abs(var8.getZ() - var1.getZ()) <= 4) {
                var2 += var8.getX() + 0.5;
                var4 += var8.getZ() + 0.5;
                var6++;
            }
        }

        return var6 == 0 ? Vec3.atCenterOf(var1) : new Vec3(var2 / var6, var1.getY() + 0.5, var4 / var6);
    }

    private static void endWalk(Minecraft var0) {
        attack(var0, false);
        Walker.stop();
        spot = null;
        set(Forager.Phase.PICK);
    }

    private static void broke(LocalPlayer var0) {
        int var1 = present;
        remaining(var0);
        logsCut = logsCut + Math.max(1, var1 - present);
        if (!logsHere) {
            started.addAll(tree);
        }

        logsHere = true;
        progressAt = System.currentTimeMillis();
        passes = 0;
        quiet = 0;
        tried.clear();
        walks.clear();
        lowHead.clear();
        badAims.clear();
    }

    private static Forager.Shot throwShot(LocalPlayer var0, List<BlockPos> var1, int var2) {
        if (!var0.getMainHandItem().is(ItemTags.AXES)) {
            return null;
        } else {
            Vec3 var3 = var0.getEyePosition();
            int var4 = 0;

            for (BlockPos var6 : var1) {
                if (!nearest && var6.getY() > var2 + 1 || ++var4 > 60) {
                    break;
                }

                if (!leaves(var6) && misses.getOrDefault(var6, 0) < cfg().throwTries) {
                    Vec3 var7 = aimAt(var0, var3, var6, cfg().throwRange);
                    if (var7 != null && var7.distanceTo(var3) > var0.blockInteractionRange() + 0.1) {
                        return new Forager.Shot(var6, var7);
                    }
                }
            }

            return null;
        }
    }

    private static boolean throwFirst() {
        return throwFirst(cfg(), present);
    }

    static boolean throwFirst(ModConfig.Foraging var0, int var1) {
        return var0.throwAxe && (var0.throwEarly || var1 < var0.throwLeft);
    }

    private static boolean throwAt(Minecraft var0, LocalPlayer var1, BlockPos var2, long var3) {
        if (cfg().throwAxe && misses.getOrDefault(var2, 0) < cfg().throwTries) {
            Forager.Shot var5 = throwShot(var1, List.of(var2), var2.getY());
            if (var5 != null) {
                throwNext = var2;
                beginThrow(var5);
                return true;
            }

            spot = var1.getMainHandItem().is(ItemTags.AXES) && throwWalks.merge(var2, 1, Integer::sum) <= 3 ? throwSpot(var0, var1, var2) : null;
            if (spot != null) {
                Walker.stop();
                walkLog = var2;
                throwNext = var2;
                toThrow = true;
                onWay = null;
                set(Forager.Phase.WALK);
                status = "Stepping back to throw the axe";
                return true;
            }
        }

        skip.put(var2, var3 + 60000L);
        return false;
    }

    private static BlockPos throwSpot(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        ArrayList<Forager.Spot> var3 = new ArrayList<>();
        BlockPos var4 = var1.blockPosition();
        int var5 = Math.min(15, 7 + 4 * passes);
        int var6 = 0;

        for (int var7 = -var5; var7 <= var5; var7++) {
            for (int var8 = -var5; var8 <= var5; var8++) {
                for (int var9 = -3; var9 <= 3; var9++) {
                    BlockPos var10 = var4.offset(var7, var9, var8);
                    if (!unreachable.contains(var10) && !tried.contains(var10)) {
                        double var11 = Vec3.atBottomCenterOf(var10).add(0.0, var1.getEyeHeight(), 0.0).distanceTo(Vec3.atCenterOf(var2));
                        if (!(var11 < var1.blockInteractionRange() + 1.2) && !(var11 > cfg().throwRange)) {
                            var3.add(new Forager.Spot(var10, Math.hypot(var7, var8) + Math.abs(var9) * 1.5));
                        }
                    }
                }
            }
        }

        var3.sort(Comparator.comparingDouble(Forager.Spot::score));

        for (Forager.Spot var14 : var3) {
            Vec3 var15 = Vec3.atBottomCenterOf(var14.feet);
            if (standable(var0, var1, var15)) {
                if (++var6 > 300) {
                    break;
                }

                if (aimAt(var1, var15.add(0.0, var1.getEyeHeight(), 0.0), var2, cfg().throwRange) != null) {
                    return var14.feet;
                }
            }
        }

        return null;
    }

    private static void beginThrow(Forager.Shot var0) {
        shot = var0;
        thrownAt = 0L;
        set(Forager.Phase.THROW);
        status = "Throwing the axe";
    }

    private static void throwAxe(Minecraft var0, LocalPlayer var1, long var2) {
        if (!isLog(shot.pos)) {
            if (thrownAt > 0L) {
                broke(var1);
            }

            pick(var0, var1, var2);
        } else {
            look(var1.getEyePosition(), shot.aim);
            if (thrownAt > 0L ? var2 - thrownAt <= 1200L : ticks <= 60 + cfg().throwCooldownMs / 50) {
                if (thrownAt == 0L && var2 >= throwReady && Rotator.aimed(1.5F) && var0.hitResult != null && var0.hitResult.getType() == Type.MISS) {
                    PlayerActions.useHeldItem(var0, var1);
                    thrownAt = var2;
                    throwReady = var2 + cfg().throwCooldownMs;
                }
            } else {
                misses.merge(shot.pos, 1, Integer::sum);
                pick(var0, var1, var2);
            }
        }
    }

    private static void chop(Minecraft var0, LocalPlayer var1, long var2) {
        Walker.level(Float.NaN);
        if (!isLog(shot.pos)) {
            if (shot.pos.equals(hitPos) && hitTicks > 2) {
                breakTicks = breakTicks == 0.0 ? hitTicks : breakTicks * 0.7 + hitTicks * 0.3;
                slowest = Math.max((double)hitTicks, slowest * 0.95);
            }

            hitPos = null;
            broke(var1);
            pick(var0, var1, var2);
            if (phase != Forager.Phase.CHOP || shot.rise > 0.0) {
                return;
            }
        }

        if (!shot.pos.equals(hitPos)) {
            hitPos = shot.pos;
            rests = 0;
            resting = 0;
            hitTicks = 0;
            nextAim = null;
            nextKnown = false;
        }

        if (attackHeld && on(var0, shot.pos)) {
            hitTicks++;
        }

        boolean var4 = shot.rise > 0.0;
        if (resting > 0 && !var4) {
            if (--resting == 0) {
                status = "Chopping";
            }

            ticks = 0;
            attack(var0, false);
        } else {
            boolean var5 = cfg().reclick && !var4 && hitTicks >= Miner.reclickAfter(slowest, cfg().giveUpSec * 20, rests);
            if (var5 || ticks > (var4 ? 120 : cfg().giveUpSec * 20)) {
                if (fail()) {
                    pick(var0, var1, var2);
                    return;
                }

                if (cfg().reclick && !var4) {
                    release(var0);
                    return;
                }
            }

            Vec3 var6 = var1.getEyePosition();
            if (!var4) {
                wrongAim(var0, true);
                if (!sees(var1, var6, shot.aim, shot.pos)) {
                    Vec3 var13 = on(var0, shot.pos) ? var0.hitResult.getLocation() : aimNear(var1, var6, shot.pos);
                    if (var13 == null) {
                        if (aimAt(var1, var6, shot.pos, var1.blockInteractionRange() - 0.2, false, true) != null) {
                            giveUp();
                        }

                        pick(var0, var1, var2);
                        return;
                    }

                    shot = new Forager.Shot(shot.pos, var13);
                }

                lean(var1, var6);
                look(var6, shot.aim);
                attack(var0, onLog(var0));
            } else {
                boolean var7 = var1.onGround();
                if (var7 && !wasGround) {
                    if (wholeHop && fail()) {
                        pick(var0, var1, var2);
                        return;
                    }

                    wholeHop = true;
                    ticks = 0;
                }

                if (var7 && (ticks <= 1 || !wasGround)) {
                    roof = room(var0, var1, var1.position());
                    shot = steady(var1, var1.position(), roof, shot);
                    drift = fails.getOrDefault(shot.pos, 0) <= 0 && !(dwell < Math.max(8.0, breakTicks)) ? null : driftTo(var0, var1);
                    unseen = 0;
                }

                if (!var7) {
                    hopping = true;
                }

                wasGround = var7;
                if (!var7 && var1.verticalCollision && !var1.verticalCollisionBelow && var1.getY() - groundY < shot.lo) {
                    hopping = false;
                    lowHead.add(var1.blockPosition().atY((int)Math.floor(groundY + 0.01)));
                    pick(var0, var1, var2);
                    status = "Hit its head, moving to a clearer spot";
                } else {
                    double var8 = var1.getY() - groundY;
                    boolean var10 = var8 > shot.lo + 0.1 && var8 < shot.rise - 0.1;
                    wrongAim(var0, var10);
                    Vec3 var11 = ahead(var1, Rotator.plainLag()).add(0.0, var1.getEyeHeight(), 0.0);
                    unseen = var10 && !on(var0, shot.pos) && !sees(var1, var11, shot.aim, shot.pos) ? unseen + 1 : 0;
                    if (unseen >= 3) {
                        unseen = 0;
                        Vec3 var12 = aimNear(var1, var11, shot.pos);
                        if (var12 != null) {
                            shot = new Forager.Shot(shot.pos, var12, shot.lo, shot.rise);
                        }
                    }

                    if (var7 && ticks > 10 && hop(var1, var1.position(), roof, shot.pos) == null) {
                        pick(var0, var1, var2);
                    } else {
                        look(var11, shot.aim);
                        move(var0, var1, var7 ? null : drift);
                        if (var7 && !jumpHeld && (Rotator.near(12.0F) || ticks >= 8)) {
                            jump(var0, true);
                        }

                        attack(var0, onLog(var0) || var0.hitResult != null && var0.hitResult.getType() == Type.MISS);
                    }
                }
            }
        }
    }

    private static void lean(LocalPlayer var0, Vec3 var1) {
        if (cfg().lean && breakTicks != 0.0 && !(hitTicks < breakTicks * 0.7) && !nextKnown) {
            nextKnown = true;
            Forager.Plan var2 = plan(var0, shot.pos);
            List var3 = var2.logs;
            Forager.Shot var4 = var3.isEmpty() ? null : fromHere(var0, var0.position(), var3, ((BlockPos)var3.get(0)).getY(), 0.0, var2.nearest);
            nextAim = var4 != null ? var4.aim : (var3.isEmpty() ? null : Vec3.atCenterOf((Vec3i)var3.get(0)));
            if (nextAim == null) {
                return;
            }

            Vec3 var5 = null;
            double var6 = angle(var1, shot.aim, nextAim) - 1.0;

            for (Vec3 var9 : points(var1, shot.pos)) {
                double var10 = angle(var1, var9, nextAim);
                if (!(var10 >= var6) && sees(var0, var1, var9, shot.pos)) {
                    var6 = var10;
                    var5 = var9;
                }
            }

            if (var5 != null) {
                shot = new Forager.Shot(shot.pos, var5);
            }
        }
    }

    static List<Vec3> points(Vec3 var0, BlockPos var1) {
        ArrayList var2 = new ArrayList();
        Vec3 var3 = Vec3.atCenterOf(var1);

        for (Direction var7 : Direction.values()) {
            Vec3 var8 = Vec3.atLowerCornerOf(var7.getUnitVec3i());
            if (!(var0.subtract(var3).dot(var8) <= 0.55)) {
                Vec3 var9 = var3.add(var8.scale(0.5));

                for (double var10 = -0.32; var10 < 0.33; var10 += 0.16) {
                    for (double var12 = -0.32; var12 < 0.33; var12 += 0.16) {
                        var2.add(switch (var7.getAxis()) {
                            case X -> var9.add(0.0, var10, var12);
                            case Y -> var9.add(var10, 0.0, var12);
                            case Z -> var9.add(var10, var12, 0.0);
                        });
                    }
                }
            }
        }

        return var2;
    }

    static double angle(Vec3 var0, Vec3 var1, Vec3 var2) {
        return Math.toDegrees(Math.acos(Math.clamp(var1.subtract(var0).normalize().dot(var2.subtract(var0).normalize()), -1.0, 1.0)));
    }

    private static boolean fail() {
        ticks = 0;
        if (fails.merge(shot.pos, 1, Integer::sum) < cfg().tries) {
            return false;
        } else {
            giveUp();
            return true;
        }
    }

    private static void release(Minecraft var0) {
        rests++;
        resting = 20;
        hitTicks = 0;
        attack(var0, false);
        status = "Log won't break, clicking again";
    }

    private static void giveUp() {
        if (footLog(shot.pos)) {
            skip.put(shot.pos, System.currentTimeMillis() + 4000L);
            fails.remove(shot.pos);
            badAims.add(shot.aim);
        } else {
            failed.add(shot.pos);
            throwNext = shot.pos;
        }
    }

    private static void wrongAim(Minecraft var0, boolean var1) {
        if (var1 && Rotator.aimed(2.0F)) {
            off = onLog(var0) ? 0 : off + 1;
            if (off >= 5) {
                badAims.add(shot.aim);
                off = 0;
            }
        }
    }

    private static Vec3 ahead(LocalPlayer var0, double var1) {
        Vec3 var3 = var0.getDeltaMovement();
        double var4 = var0.onGround() ? groundY : fall(var0.getY() - groundY, var3.y, var0.getAttributeValue(Attributes.GRAVITY), var1, roof) + groundY;
        return new Vec3(var0.getX() + var3.x * var1 * 0.8, var4, var0.getZ() + var3.z * var1 * 0.8);
    }

    static double fall(double var0, double var2, double var4, double var6, double var8) {
        for (double var10 = var6; var10 > 0.0; var10--) {
            var0 += var2 * Math.min(1.0, var10);
            if (var0 >= var8) {
                var0 = var8;
                var2 = Math.min(var2, 0.0);
            }

            if (var0 <= 0.0) {
                return 0.0;
            }

            var2 = (var2 - var4) * 0.98;
        }

        return var0;
    }

    private static Forager.Shot airPick(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = new Vec3(var1.getX(), groundY, var1.getZ());
        double var3 = Rotator.plainLag();
        Vec3 var5 = ahead(var1, var3 + 1.0).add(0.0, var1.getEyeHeight(), 0.0);
        Vec3 var6 = ahead(var1, var3 + 4.0).add(0.0, var1.getEyeHeight(), 0.0);
        ArrayList<BlockPos> var7 = new ArrayList<>(remaining(var1));
        double var8 = var1.blockInteractionRange() + 0.7;
        var7.removeIf(var4 -> failed.contains(var4) || Vec3.atCenterOf(var4).distanceTo(var5) > var8 || Vec3.atCenterOf(var4).distanceTo(var6) > var8);
        HashMap<BlockPos, Double> var10 = new HashMap<>();

        for (BlockPos var12 : var7) {
            var10.put(var12, turn(var1, var5, Vec3.atCenterOf(var12)) - 25.0 * airAround(var12, null) + hardCost(var1, var5, var12));
        }

        var7.sort(Comparator.comparingDouble(var10::get));
        int var15 = 0;

        for (BlockPos var13 : var7) {
            if (++var15 > 12) {
                break;
            }

            if (aimNear(var1, var5, var13) != null && aimNear(var1, var6, var13) != null) {
                Forager.Shot var14 = hop(var1, var2, roof, var13);
                if (var14 != null) {
                    return steady(var1, var2, roof, var14);
                }
            }
        }

        return null;
    }

    private static boolean nextJump(Minecraft var0, LocalPlayer var1) {
        if (throwNext != null) {
            return false;
        } else {
            List var2 = remaining(var1);
            if (var2.isEmpty()) {
                return false;
            } else {
                Vec3 var3 = new Vec3(var1.getX(), groundY, var1.getZ());
                int var4 = ((BlockPos)var2.get(0)).getY();
                Forager.Shot var5 = fromHere(var1, var3, var2, var4, 0.0);
                if (var5 != null) {
                    look(var3.add(0.0, var1.getEyeHeight(), 0.0), var5.aim);
                    return false;
                } else if (!throwFirst() && canJump(var1) && !lowHead.contains(BlockPos.containing(var3.add(0.0, 0.01, 0.0)))) {
                    var5 = fromHere(var1, var3, var2, var4, roof);
                    if (var5 == null) {
                        return false;
                    } else {
                        shot = steady(var1, var3, roof, var5);
                        wasGround = false;
                        wholeHop = false;
                        drift = null;
                        off = 0;
                        set(Forager.Phase.CHOP);
                        status = "Jumping for high logs";
                        look(var1.getEyePosition(), shot.aim);
                        return true;
                    }
                } else {
                    return false;
                }
            }
        }
    }

    private static Vec3 driftTo(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = new Vec3(var1.getX(), groundY, var1.getZ());
        Vec3 var3 = Vec3.atCenterOf(shot.pos);
        Vec3 var4 = null;

        for (BlockPos var6 : remaining(var1)) {
            if (!var6.equals(shot.pos) && Math.abs(var6.getY() - shot.pos.getY()) <= 2) {
                Vec3 var7 = Vec3.atCenterOf(var6);
                if (var4 == null || var7.distanceToSqr(var3) < var4.distanceToSqr(var3)) {
                    var4 = var7;
                }
            }
        }

        Vec3 var21 = null;
        double var22 = spotScore(var2, var3, var4) - 0.15 + 0.4 * fails.getOrDefault(shot.pos, 0).intValue();

        for (int var8 = 0; var8 < 8; var8++) {
            Vec3 var9 = new Vec3(Math.cos(var8 * Math.PI / 4.0), 0.0, Math.sin(var8 * Math.PI / 4.0));

            for (double var13 : new double[]{0.6, 1.2}) {
                Vec3 var15 = var2.add(var9.scale(var13));
                double var16 = spotScore(var15, var3, var4);
                if (!(var16 >= var22) && !lowHead.contains(BlockPos.containing(var15.add(0.0, 0.01, 0.0)))) {
                    boolean var18 = standable(var0, var1, var2.add(var9.scale(var13 + 0.4)));

                    for (double var19 = 0.3; var18 && var19 <= var13 + 0.01; var19 += 0.3) {
                        var18 = standable(var0, var1, var2.add(var9.scale(var19))) && room(var0, var1, var2.add(var9.scale(var19))) > shot.lo;
                    }

                    if (var18 && hop(var1, var15, room(var0, var1, var15), shot.pos) != null) {
                        var21 = var15;
                        var22 = var16;
                    }
                }
            }
        }

        return var21;
    }

    private static double spotScore(Vec3 var0, Vec3 var1, Vec3 var2) {
        return Math.abs(Math.hypot(var0.x - var1.x, var0.z - var1.z) - 1.3) + (var2 == null ? 0.0 : 0.35 * Math.hypot(var0.x - var2.x, var0.z - var2.z));
    }

    private static void move(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        if (var2 == null) {
            if (keys != 0) {
                hold(var0, 0);
            }

            keysDone = false;
        } else if (!keysDone) {
            Vec3 var3 = var1.getDeltaMovement();
            double var4 = var2.x - var1.getX();
            double var6 = var2.z - var1.getZ();
            float var8 = var1.getYRot();
            if (keys == 0) {
                if (Math.hypot(var4, var6) > 0.25) {
                    hold(var0, keysFor(Mth.wrapDegrees(Math.toDegrees(Math.atan2(var6, var4)) - 90.0 - var8)));
                    keysYaw = var8;
                } else {
                    keysDone = true;
                }
            } else if (arriving(var4, var6, var3.x, var3.z) || Math.abs(Mth.wrapDegrees(var8 - keysYaw)) > 50.0F) {
                hold(var0, 0);
                keysDone = true;
            }
        }
    }

    static boolean arriving(double var0, double var2, double var4, double var6) {
        double var8 = Math.hypot(var0, var2);
        return var8 < 0.15 || Math.hypot(var4, var6) > 0.02 && (var4 * var0 + var6 * var2) / var8 * 5.0 >= var8 - 0.1;
    }

    static int keysFor(double var0) {
        return (Math.abs(var0) < 67.5 ? 1 : 0)
            | (Math.abs(var0) > 112.5 ? 2 : 0)
            | (var0 < -22.5 && var0 > -157.5 ? 4 : 0)
            | (var0 > 22.5 && var0 < 157.5 ? 8 : 0);
    }

    private static void hold(Minecraft var0, int var1) {
        var0.options.keyUp.setDown((var1 & 1) != 0);
        var0.options.keyDown.setDown((var1 & 2) != 0);
        var0.options.keyLeft.setDown((var1 & 4) != 0);
        var0.options.keyRight.setDown((var1 & 8) != 0);
        keys = var1;
    }

    private static boolean isLog(BlockPos var0) {
        return logs.contains(level.getBlockState(var0).getBlock());
    }

    private static boolean leaves(BlockPos var0) {
        return level.getBlockState(var0).getBlock() instanceof LeavesBlock;
    }

    private static List<BlockPos> remaining(LocalPlayer var0) {
        Forager.Plan var1 = plan(var0, null);
        present = 0;

        for (BlockPos var3 : tree) {
            if (isLog(var3) && !leaves(var3)) {
                present++;
            }
        }

        part = var1.allowed;
        nearest = var1.nearest;
        return var1.logs;
    }

    private static Forager.Plan plan(LocalPlayer var0, BlockPos var1) {
        HashSet var2 = new HashSet();

        for (BlockPos var4 : tree) {
            if (!var4.equals(var1) && isLog(var4)) {
                var2.add(var4);
            }
        }

        if (footFirst) {
            HashSet<BlockPos> var5 = new HashSet<>(var2);
            var5.removeIf(var0x -> !footLog(var0x) || skip.containsKey(var0x));
            if (!var5.isEmpty()) {
                var2 = var5;
            }
        }

        ModConfig.Foraging var6 = cfg();
        return plan(
            tree,
            trunk,
            var2,
            skip.keySet(),
            bottom,
            var6.order,
            var6.easyWay,
            var6.maxHeight,
            var6.untilGift,
            var0.getEyePosition(),
            var1xx -> airAround(var1xx, var1)
        );
    }

    static Forager.Plan plan(
        Set<BlockPos> var0,
        Set<BlockPos> var1,
        Set<BlockPos> var2,
        Set<BlockPos> var3,
        int var4,
        int var5,
        boolean var6,
        int var7,
        boolean var8,
        Vec3 var9,
        ToDoubleFunction<BlockPos> var10
    ) {
        ArrayList<BlockPos> var11 = new ArrayList<>();
        ArrayList<BlockPos> var12 = new ArrayList<>();

        for (BlockPos var14 : var2) {
            if (!var3.contains(var14)) {
                if (var7 == 0 || var14.getY() - var4 <= var7) {
                    var11.add(var14);
                } else if (var8) {
                    var12.add(var14);
                }
            }
        }

        Comparator<BlockPos> var29 = Comparator.comparingDouble(var1x -> Vec3.atCenterOf(var1x).distanceToSqr(var9));
        Comparator<BlockPos> var30 = Comparator.<BlockPos>comparingInt(Vec3i::getY).thenComparing(var29);
        if (!var6) {
            ArrayList var31 = var11.isEmpty() ? var12 : var11;
            if (var5 != 0) {
                ArrayList var33 = new ArrayList(var31);
                var33.removeIf(var2x -> var1.contains(var2x) != (var5 == 1));
                if (!var33.isEmpty()) {
                    var31 = var33;
                }
            }

            var31.sort(var30);
            return new Forager.Plan(var31, false, new HashSet<>(var31), var2.size());
        } else {
            HashSet var15 = new HashSet();

            for (BlockPos var17 : var1) {
                if (var0.contains(var17) && !var2.contains(var17)) {
                    var15.add(var17.getY());
                }
            }

            ArrayList<BlockPos> var32 = new ArrayList<>();
            ArrayList<BlockPos> var34 = new ArrayList<>();
            ArrayList<BlockPos> var18 = new ArrayList<>();
            ArrayList<BlockPos> var19 = new ArrayList<>();
            ArrayList var20 = new ArrayList();

            for (BlockPos var22 : var11) {
                if (!var1.contains(var22)) {
                    var34.add(var22);
                } else {
                    var20.add(var22);
                    if (var22.getY() > var4 && !var15.contains(var22.getY())) {
                        var32.add(var22);
                    }

                    (var22.getY() <= var4 + 3 ? var19 : var18).add(var22);
                }
            }

            if (var5 == 2 && !var34.isEmpty()) {
                var32.clear();
            }

            if (!var32.isEmpty()) {
                HashMap<BlockPos, Double> var36 = new HashMap<>();

                for (BlockPos var39 : var32) {
                    var36.put(var39, Vec3.atCenterOf(var39).distanceTo(var9) - 2.0 * var10.applyAsDouble(var39));
                }

                var32.sort(Comparator.comparingInt(Vec3i::getY).thenComparingDouble(var36::get));
                return new Forager.Plan(var32, false, new HashSet<>(var20), var2.size());
            } else {
                if (var5 == 0) {
                    var34.addAll(var18);
                    var18.clear();
                }

                ArrayList<BlockPos> var35 = !var34.isEmpty() ? var34 : (!var18.isEmpty() ? var18 : (!var19.isEmpty() ? var19 : var12));
                HashSet var37 = new HashSet<>(var35);
                HashMap<BlockPos, Double> var23 = new HashMap<>();

                for (BlockPos var25 : var35) {
                    int var26 = 0;

                    for (BlockPos var28 : BlockPos.betweenClosed(var25.offset(-1, -1, -1), var25.offset(1, 1, 1))) {
                        if (var37.contains(var28)) {
                            var26++;
                        }
                    }

                    var23.put(var25, Vec3.atCenterOf(var25).distanceTo(var9) - 0.1 * Math.min(10, var26) - 2.0 * var10.applyAsDouble(var25));
                }

                var35.sort(Comparator.comparingDouble(var23::get));
                return new Forager.Plan(var35, true, var37, var2.size());
            }
        }
    }

    private static boolean findTree(BlockPos var0, int var1, int var2, int var3) {
        tree.clear();
        perchTried.clear();
        forget();
        trunk.clear();
        revisit = false;
        footFirst = false;
        footOnly = false;
        logsHere = false;
        foot.clear();
        passes = 0;
        ArrayList<BlockPos> var4 = new ArrayList<>();
        MutableBlockPos var5 = new MutableBlockPos();

        for (int var6 = -var1; var6 <= var1; var6++) {
            for (int var7 = -var1; var7 <= var1; var7++) {
                if (var6 * var6 + var7 * var7 <= var1 * var1) {
                    for (int var8 = -var2; var8 <= var3; var8++) {
                        var5.set(var0.getX() + var6, var0.getY() + var8, var0.getZ() + var7);
                        if (isLog(var5) && !skip.containsKey(var5)) {
                            var4.add(var5.immutable());
                        }
                    }
                }
            }
        }

        var4.sort(Comparator.comparingDouble(var1x -> var1x.distSqr(var0)));
        BlockPos var21 = goBack;
        goBack = null;
        if (var21 != null && isLog(var21)) {
            var4.add(0, var21);
        }

        HashSet var22 = new HashSet();
        if (cfg().treeMode == 1) {
            for (ModConfig.TreeMark var9 : cfg().treeMarks) {
                var22.addAll(feet(var9));
            }
        }

        HashSet var24 = new HashSet();

        for (BlockPos var10 : var4) {
            if (!var24.contains(var10)) {
                Set<BlockPos> var11 = connected(var10);
                var24.addAll(var11);
                boolean var12 = !Collections.disjoint(started, var11);
                boolean var13 = !Collections.disjoint(var22, var11);
                boolean var14 = var12 || var13;
                if (counts(var11.size(), cfg().minLogs, var14)) {
                    if (!Collections.disjoint(guarded, var11) || honey(var11)) {
                        guarded.addAll(var11);
                        started.removeAll(var11);
                    } else if ((var14 || sizeOk(var11.size())) && (var14 && cfg().treeMode == 1 || allowed(cfg().treeMode, cfg().treeMarks, var11))) {
                        int var15 = Integer.MAX_VALUE;

                        for (BlockPos var17 : var11) {
                            var15 = Math.min(var15, var17.getY());
                        }

                        boolean var27 = false;

                        for (BlockPos var18 : var11) {
                            var27 = var27 || !skip.containsKey(var18) && (cfg().maxHeight == 0 || var18.getY() - var15 <= cfg().maxHeight);
                        }

                        if (var27) {
                            tree.addAll(var11);
                            logsHere = var12 || var11.size() < cfg().minLogs;
                            if (logsHere) {
                                started.addAll(var11);
                            }

                            revisit = var21 != null && var11.contains(var21);
                            treeSize = var11.size();
                            bottom = var15;
                            findFoot(var11);
                            HashSet<BlockPos> var26 = new HashSet<>(tree);

                            for (BlockPos var31 : var26) {
                                int var19 = 1;

                                for (BlockPos var20 = var31.below(); var19 < 5 && var26.contains(var20); var20 = var20.below()) {
                                    var19++;
                                }

                                for (BlockPos var33 = var31.above(); var19 < 5 && var26.contains(var33); var33 = var33.above()) {
                                    var19++;
                                }

                                if (var19 >= 5) {
                                    trunk.add(var31);
                                }
                            }

                            for (BlockPos var32 : var26) {
                                if (var32.getY() <= bottom + 3) {
                                    trunk.add(var32);
                                }
                            }

                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    private static void findFoot(Set<BlockPos> var0) {
        for (Forager.Owed var2 : owed) {
            if (!Collections.disjoint(var2.feet, var0)) {
                foot.addAll(var2.feet);
            }
        }

        for (ModConfig.TreeMark var7 : cfg().treeMarks) {
            Set var3 = feet(var7);
            if (matches(var7, var0)) {
                learn(var7, var0);
            }

            if (matches(var7, var0) || !Collections.disjoint(var3, var0)) {
                foot.addAll(feet(var7));
            }
        }

        for (BlockPos var8 : foot) {
            bottom = Math.min(bottom, var8.getY());
        }

        boolean var6 = !foot.isEmpty();

        for (BlockPos var12 : var0) {
            var6 = var6 || var12.getY() == bottom && !level.getBlockState(var12.below()).getCollisionShape(level, var12.below()).isEmpty();
        }

        if (var6) {
            for (BlockPos var13 : var0) {
                if (isFoot(var13, bottom)) {
                    foot.add(var13);
                }
            }

            for (BlockPos var14 : foot) {
                if (isLog(var14)) {
                    tree.add(var14);
                }
            }
        }
    }

    static int size(int var0, int var1, int var2) {
        return var0 <= var1 ? 0 : (var0 >= var2 ? 2 : 1);
    }

    private static int size(int var0) {
        return size(var0, cfg().smallMax, cfg().largeMin);
    }

    private static boolean sizeOk(int var0) {
        return switch (size(var0)) {
            case 0 -> cfg().chopSmall;
            case 1 -> cfg().chopMedium;
            default -> cfg().chopLarge;
        };
    }

    private static boolean honeyBlock(Block var0) {
        return var0 == Blocks.HONEYCOMB_BLOCK || var0 == Blocks.HONEY_BLOCK || var0 == Blocks.BEE_NEST || var0 == Blocks.BEEHIVE;
    }

    static boolean honey(Set<BlockPos> var0) {
        return honey(level, var0);
    }

    static boolean honey(BlockGetter var0, Set<BlockPos> var1) {
        if (var1.isEmpty()) {
            return false;
        } else {
            int var2 = Integer.MAX_VALUE;
            int var3 = var2;
            int var4 = var2;
            int var5 = Integer.MIN_VALUE;
            int var6 = var5;
            int var7 = var5;

            for (BlockPos var9 : var1) {
                var2 = Math.min(var2, var9.getX());
                var3 = Math.min(var3, var9.getY());
                var4 = Math.min(var4, var9.getZ());
                var5 = Math.max(var5, var9.getX());
                var6 = Math.max(var6, var9.getY());
                var7 = Math.max(var7, var9.getZ());
            }

            MutableBlockPos var12 = new MutableBlockPos();

            for (int var13 = var2 - 3; var13 <= var5 + 3; var13++) {
                for (int var10 = var4 - 3; var10 <= var7 + 3; var10++) {
                    for (int var11 = var3 - 1; var11 <= var6 + 4; var11++) {
                        if (honeyBlock(var0.getBlockState(var12.set(var13, var11, var10)).getBlock())) {
                            return true;
                        }
                    }
                }
            }

            return false;
        }
    }

    private static void sizeInfo(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            if (!running) {
                logs = wanted();
                level = var0.level;
            }

            BlockHitResult var1 = Routes.lookedAt(var0, var0.player, 60.0);
            Set var2 = var1 == null ? Set.of() : treeAt(var1.getBlockPos());
            if (var2.isEmpty()) {
                AltarMacro.say(var0, ChatFormatting.RED, "No tree there (set to chop: " + TREES[cfg().trees] + ").");
            } else {
                boolean var3 = honey(var2) || !Collections.disjoint(guarded, var2);
                AltarMacro.say(
                    var0,
                    var3 ? ChatFormatting.RED : ChatFormatting.GREEN,
                    "That tree: "
                        + var2.size()
                        + " logs, "
                        + SIZES[size(var2.size())].toLowerCase(Locale.ROOT)
                        + (var3 ? ". Protected honey tree: never chopped." : (sizeOk(var2.size()) ? ", chopped." : ", that size is switched off."))
                );
            }
        }
    }

    private static boolean perchFor(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        if (cfg().branchWarp && Hunter.etherSlot(var1) >= 0 && !LobbySwap.lowMana()) {
            BlockPos var3 = null;
            double var4 = Double.MAX_VALUE;
            Vec3 var6 = Vec3.atCenterOf(var2);

            for (int var7 = -4; var7 <= 4; var7++) {
                for (int var8 = -4; var8 <= 4; var8++) {
                    for (int var9 = -4; var9 <= 1; var9++) {
                        BlockPos var10 = var2.offset(var7, var9, var8);
                        if (!perchTried.contains(var10) && !var10.equals(var2) && EtherPlan.landing(level, var10)) {
                            double var11 = new Vec3(var10.getX() + 0.5, var10.getY() + 1 + 1.62, var10.getZ() + 0.5).distanceTo(var6);
                            if (!(var11 > 4.2)) {
                                double var13 = var11 + (tree.contains(var10) ? 0.3 : 0.0) + (var10.getY() < var2.getY() - 2 ? 0.5 : 0.0);
                                if (var13 < var4) {
                                    var4 = var13;
                                    var3 = var10;
                                }
                            }
                        }
                    }
                }
            }

            if (var3 == null) {
                return false;
            } else {
                perchTried.add(var3);
                perchAt = var3;
                perchTicks = 0;
                letGo(var0);
                Walker.stop();
                Hunter.Ether.begin(var3);
                set(Forager.Phase.PERCH);
                status = "Etherwarping onto a branch";
                return true;
            }
        } else {
            return false;
        }
    }

    private static void perch(Minecraft var0, LocalPlayer var1, long var2) {
        progressAt = var2;
        if (++perchTicks > 300) {
            Hunter.Ether.end(var0);
            set(Forager.Phase.PICK);
        } else {
            Hunter.Ether.Result var4 = Hunter.Ether.tick(var0, var1, Hunter.etherSlot(var1));
            if (var4 != Hunter.Ether.Result.GOING) {
                Hunter.Ether.end(var0);
                takeAxe(var1, true);
                progressAt = var2;
                status = var4 == Hunter.Ether.Result.DONE ? "On the branch: chopping" : "Couldn't get onto the branch";
                set(Forager.Phase.PICK);
            }
        }
    }

    static boolean counts(int var0, int var1, boolean var2) {
        return var2 || var0 >= var1;
    }

    private static Set<BlockPos> connected(BlockPos var0) {
        HashSet var1 = new HashSet();
        ArrayDeque var2 = new ArrayDeque();
        var1.add(var0);
        var2.add(var0);

        while (!var2.isEmpty() && var1.size() < 1500) {
            BlockPos var3 = (BlockPos)var2.poll();

            for (BlockPos var5 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
                if (Math.abs(var5.getX() - var0.getX()) <= 12 && Math.abs(var5.getZ() - var0.getZ()) <= 12 && !var1.contains(var5) && isLog(var5)) {
                    BlockPos var6 = var5.immutable();
                    var1.add(var6);
                    var2.add(var6);
                }
            }
        }

        return var1;
    }

    private static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4) {
        return fromHere(var0, var1, var2, var3, var4, nearest);
    }

    private static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4, boolean var6) {
        Vec3 var7 = var1.add(0.0, var0.getEyeHeight(), 0.0);
        if (var6) {
            double var17 = var0.blockInteractionRange() + 0.7;
            HashMap<BlockPos, Double> var10 = new HashMap<>();

            for (BlockPos var20 : var2) {
                if (!failed.contains(var20)) {
                    Vec3 var22 = Vec3.atCenterOf(var20);
                    Vec3 var24 = var7.add(0.0, Math.clamp(var22.y - var7.y, 0.0, var4), 0.0);
                    double var26 = var22.distanceTo(var24);
                    if (var26 <= var17) {
                        var10.put(var20, turn(var0, var24, var22) + 6.0 * var26 - 25.0 * airAround(var20, null) + hardCost(var0, var24, var20));
                    }
                }
            }

            ArrayList<BlockPos> var19 = new ArrayList<>(var10.keySet());
            var19.sort(Comparator.comparingDouble(var10::get));

            for (int var21 = 0; var21 < Math.min(var19.size(), var4 > 0.0 ? 20 : 40); var21++) {
                Vec3 var23 = var4 > 0.0 ? null : aimNear(var0, var7, var19.get(var21));
                Forager.Shot var25 = var4 > 0.0 ? hop(var0, var1, var4, var19.get(var21)) : (var23 == null ? null : new Forager.Shot(var19.get(var21), var23));
                if (var25 != null) {
                    return var25;
                }
            }

            return null;
        } else {
            Forager.Shot var8 = null;
            double var9 = Double.MAX_VALUE;

            for (BlockPos var12 : var2) {
                if (var12.getY() > var3 + 1) {
                    break;
                }

                if (!failed.contains(var12)) {
                    Vec3 var13 = var4 > 0.0 ? null : aimNear(var0, var7, var12);
                    Forager.Shot var14 = var4 > 0.0 ? hop(var0, var1, var4, var12) : (var13 == null ? null : new Forager.Shot(var12, var13));
                    if (var14 != null) {
                        double var15 = turn(var0, var7.add(0.0, var14.lo, 0.0), var14.aim)
                            - 25.0 * airAround(var12, null)
                            + hardCost(var0, var7.add(0.0, var14.lo, 0.0), var12);
                        if (var15 < var9) {
                            var9 = var15;
                            var8 = var14;
                        }
                    }
                }
            }

            return var8;
        }
    }

    private static double hardCost(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        int var3 = cfg().preferOpen;
        return var3 <= 0 ? 0.0 : 70.0 * var3 / 100.0 * hard(level, var0, var1, var2);
    }

    static double hard(BlockGetter var0, Entity var1, Vec3 var2, BlockPos var3) {
        int var4 = 0;

        for (BlockPos var6 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
            if (!var6.equals(var3) && var0.getBlockState(var6).getBlock() instanceof LeavesBlock) {
                var4 += var6.distManhattan(var3) == 1 ? 2 : 1;
            }
        }

        Vec3 var25 = Vec3.atCenterOf(var3);
        Vec3 var26 = var25.subtract(var2);
        double var7 = var26.length();
        HashSet var9 = new HashSet();

        for (double var10 = 0.3; var10 < var7 - 0.7; var10 += 0.25) {
            Vec3 var12 = var2.add(var26.scale(var10 / var7));
            BlockPos var13 = BlockPos.containing(var12);
            if (!var13.equals(var3) && var0.getBlockState(var13).getBlock() instanceof LeavesBlock) {
                var9.add(var13.immutable());
            }
        }

        int var27 = 0;
        int var11 = 0;

        for (Direction var15 : Direction.values()) {
            Vec3 var16 = Vec3.atLowerCornerOf(var15.getUnitVec3i());
            if (!(var2.subtract(var25).dot(var16) <= 0.55)) {
                Vec3 var17 = var25.add(var16.scale(0.5));

                for (double[] var21 : new double[][]{{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}}) {
                    Vec3 var22 = switch (var15.getAxis()) {
                        case X -> var17.add(0.0, var21[0], var21[1]);
                        case Y -> var17.add(var21[0], 0.0, var21[1]);
                        case Z -> var17.add(var21[0], var21[1], 0.0);
                    };
                    var11++;
                    ClipContext var23 = var1 == null
                        ? new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            CollisionContext.empty()
                        )
                        : new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            var1
                        );
                    BlockHitResult var24 = var0.clip(var23);
                    if (var24.getType() == Type.BLOCK && var24.getBlockPos().equals(var3)) {
                        var27++;
                    }
                }
            }
        }

        double var29 = var11 == 0 ? 0.0 : (double)var27 / var11;
        return Math.clamp(0.4 * Math.min(1.0, var4 / 24.0) + 0.35 * Math.min(1.0, var9.size() / 3.0) + 0.25 * (1.0 - var29), 0.0, 1.0);
    }

    private static double airAround(BlockPos var0, BlockPos var1) {
        return air(var0, var1xx -> var1xx.equals(var1) || level.getBlockState(var1xx).getShape(level, var1xx).isEmpty());
    }

    static double air(BlockPos var0, Predicate<BlockPos> var1) {
        int var2 = 0;

        for (BlockPos var4 : BlockPos.betweenClosed(var0.offset(-1, -1, -1), var0.offset(1, 1, 1))) {
            if (!var4.equals(var0) && var1.test(var4)) {
                var2 += var4.distManhattan(var0) == 1 ? 2 : 1;
            }
        }

        return var2 / 32.0;
    }

    private static double turn(LocalPlayer var0, Vec3 var1, Vec3 var2) {
        float[] var3 = Rotator.anglesTo(var1, var2);
        return Math.hypot(Mth.wrapDegrees(var3[0] - var0.getYRot()), var3[1] - var0.getXRot());
    }

    private static boolean sees(LocalPlayer var0, Vec3 var1, Vec3 var2, BlockPos var3) {
        if (!(var2.distanceTo(var1) > var0.blockInteractionRange() - 0.2) && !badAims.contains(var2)) {
            BlockHitResult var4 = level.clip(
                new ClipContext(var1, var2.lerp(Vec3.atCenterOf(var3), 0.04), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0)
            );
            return var4.getType() == Type.BLOCK && var4.getBlockPos().equals(var3);
        } else {
            return false;
        }
    }

    private static Vec3 aimNear(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        return aimAt(var0, var1, var2, var0.blockInteractionRange() - 0.2, true, false);
    }

    private static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        return aimAt(var0, var1, var2, var0.blockInteractionRange() - 0.2);
    }

    private static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2, double var3) {
        return aimAt(var0, var1, var2, var3, false, var3 > var0.blockInteractionRange());
    }

    private static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2, double var3, boolean var5, boolean var6) {
        Vec3 var7 = null;
        double var8 = Double.MAX_VALUE;
        Vec3 var10 = Vec3.atCenterOf(var2);
        if (var10.distanceTo(var1) > var3 + 0.9) {
            return null;
        } else {
            for (int var11 = 0; var11 < (var5 ? POINTS.length : 5); var11++) {
                double var12 = POINTS[var11][0];
                double var14 = POINTS[var11][1];

                for (Direction var19 : Direction.values()) {
                    Vec3 var20 = Vec3.atLowerCornerOf(var19.getUnitVec3i());
                    if (!(var1.subtract(var10).dot(var20) <= 0.55)) {
                        Vec3 var21 = var10.add(var20.scale(0.5));

                        Vec3 var22 = switch (var19.getAxis()) {
                            case X -> var21.add(0.0, var12, var14);
                            case Y -> var21.add(var12, 0.0, var14);
                            case Z -> var21.add(var12, var14, 0.0);
                        };
                        if (!(var22.distanceTo(var1) > var3) && (var6 || !badAims.contains(var22))) {
                            double var23 = var5 ? turn(var0, var1, var22) + 60.0 * Math.hypot(var12, var14) : 0.0;
                            if (!(var23 >= var8)) {
                                BlockHitResult var25 = level.clip(
                                    new ClipContext(
                                        var1, var22.subtract(var20.scale(0.02)), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0
                                    )
                                );
                                if (var25.getType() == Type.BLOCK && var25.getBlockPos().equals(var2)) {
                                    if (!var5) {
                                        return var22;
                                    }

                                    var7 = var22;
                                    var8 = var23;
                                }
                            }
                        }
                    }
                }
            }

            return var7;
        }
    }

    private static boolean canJump(LocalPlayer var0) {
        return cfg().jump && !var0.isInWater();
    }

    private static double jumpSpeed(LocalPlayer var0) {
        MobEffectInstance var1 = var0.getEffect(MobEffects.JUMP_BOOST);
        return var0.getAttributeValue(Attributes.JUMP_STRENGTH) + (var1 == null ? 0.0 : 0.1 * (var1.getAmplifier() + 1));
    }

    private static double jumpHeight(LocalPlayer var0) {
        double var1 = jumpSpeed(var0);
        double var3 = var0.getAttributeValue(Attributes.GRAVITY);
        double var5 = 0.0;

        for (int var7 = 0; var7 < 200 && var1 > 0.0; var7++) {
            var5 += var1;
            var1 = (var1 - var3) * 0.98;
        }

        return var5;
    }

    private static double room(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        double var3 = jumpHeight(var1);
        double var5 = 0.0;
        AABB var7 = var1.getDimensions(var1.getPose()).makeBoundingBox(var2).deflate(0.01);
        if (!(var3 < 0.4) && !var0.level.noCollision(var1, var7.expandTowards(0.0, var3, 0.0))) {
            while (var3 - var5 > 0.05) {
                double var8 = (var5 + var3) / 2.0;
                if (var0.level.noCollision(var1, var7.expandTowards(0.0, var8, 0.0))) {
                    var5 = var8;
                } else {
                    var3 = var8;
                }
            }

            return var5 < 0.4 ? 0.0 : var5;
        } else {
            return var3 < 0.4 ? 0.0 : var3;
        }
    }

    private static Forager.Shot hop(LocalPlayer var0, Vec3 var1, double var2, BlockPos var4) {
        if (var2 <= 0.0) {
            return null;
        } else {
            double var5 = -1.0;
            double var7 = -1.0;
            Vec3 var9 = null;
            double var10 = 0.25;

            while (true) {
                double var12 = Math.min(var10, var2);
                Vec3 var14 = aimAt(var0, var1.add(0.0, var0.getEyeHeight() + var12, 0.0), var4);
                if (var14 != null) {
                    if (var5 < 0.0) {
                        var5 = var12;
                        var9 = var14;
                    }

                    var7 = var12;
                } else if (var5 >= 0.0) {
                    break;
                }

                if (var10 >= var2) {
                    break;
                }

                var10 += 0.25;
            }

            if (var5 < 0.0) {
                return null;
            } else {
                boolean var15 = var2 < jumpHeight(var0) - 0.1;
                return airTicks(jumpSpeed(var0), var0.getAttributeValue(Attributes.GRAVITY), var2, var5, var7) >= (var15 ? 6 : 4)
                    ? new Forager.Shot(var4, var9, var5, var7)
                    : null;
            }
        }
    }

    private static Forager.Shot steady(LocalPlayer var0, Vec3 var1, double var2, Forager.Shot var4) {
        double[] var5 = jumpPath(jumpSpeed(var0), var0.getAttributeValue(Attributes.GRAVITY), var2);
        double var6 = var0.blockInteractionRange() - 0.2;
        Forager.Steady var8 = steadyPoint(
            var1.add(0.0, var0.getEyeHeight(), 0.0),
            var5,
            var4.pos,
            var6,
            (var2x, var3) -> {
                BlockHitResult var4x = level.clip(
                    new ClipContext(var2x, var3.lerp(Vec3.atCenterOf(var4.pos), 0.04), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0)
                );
                return var4x.getType() == Type.BLOCK && var4x.getBlockPos().equals(var4.pos);
            },
            badAims
        );
        dwell = var8 == null ? 0 : var8.ticks;
        return var8 == null ? var4 : new Forager.Shot(var4.pos, var8.aim, var8.lo, Math.max(var8.hi, var8.lo + 0.01));
    }

    static Forager.Steady steadyPoint(Vec3 var0, double[] var1, BlockPos var2, double var3, BiPredicate<Vec3, Vec3> var5, Set<Vec3> var6) {
        Forager.Steady var7 = null;
        double var8 = 0.0;
        Vec3 var10 = Vec3.atCenterOf(var2);

        for (Direction var14 : Direction.values()) {
            Vec3 var15 = Vec3.atLowerCornerOf(var14.getUnitVec3i());
            Vec3 var16 = var10.add(var15.scale(0.5));

            for (int var17 = 0; var17 < 9; var17++) {
                double var18 = POINTS[var17][0];
                double var20 = POINTS[var17][1];
                double var22 = 0.0;
                double var24 = 0.0;

                Vec3 var26 = switch (var14.getAxis()) {
                    case X -> var16.add(0.0, var18, var20);
                    case Y -> var16.add(var18, 0.0, var20);
                    case Z -> var16.add(var18, var20, 0.0);
                };
                if (!var6.contains(var26)) {
                    int var27 = 0;

                    for (double var31 : var1) {
                        Vec3 var33 = var0.add(0.0, var31, 0.0);
                        if (!(var33.subtract(var16).dot(var15) < 0.05) && !(var33.distanceTo(var26) > var3) && var5.test(var33, var26)) {
                            if (var27 == 0 || var31 < var22) {
                                var22 = var31;
                            }

                            if (var27 == 0 || var31 > var24) {
                                var24 = var31;
                            }

                            var27++;
                        }
                    }

                    double var34 = var27 - 6.0 * Math.hypot(var18, var20);
                    if (var27 != 0 && (var7 == null || !(var34 <= var8))) {
                        var8 = var34;
                        var7 = new Forager.Steady(var26, var22, var24, var27);
                    }
                }
            }
        }

        return var7;
    }

    static double[] jumpPath(double var0, double var2, double var4) {
        ArrayList<Double> var6 = new ArrayList<>();
        double var7 = 0.0;

        for (int var9 = 0; var9 < 200; var9++) {
            var7 += var0;
            if (var7 >= var4) {
                var7 = var4;
                var0 = Math.min(var0, 0.0);
            }

            if (var7 <= 0.0) {
                break;
            }

            var6.add(var7);
            var0 = (var0 - var2) * 0.98;
        }

        return var6.stream().mapToDouble(Double::doubleValue).toArray();
    }

    static int airTicks(double var0, double var2, double var4, double var6, double var8) {
        int var10 = 0;
        double var11 = 0.0;

        for (int var13 = 0; var13 < 200; var13++) {
            var11 += var0;
            if (var11 >= var4) {
                var11 = var4;
                var0 = Math.min(var0, 0.0);
            }

            if (var11 <= 0.0) {
                break;
            }

            if (var11 >= var6 - 0.05 && var11 <= var8 + 0.05) {
                var10++;
            }

            var0 = (var0 - var2) * 0.98;
        }

        return var10;
    }

    private static BlockPos findSpot(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        ArrayList<Forager.Spot> var3 = new ArrayList<>();
        Vec3 var4 = var1.position();
        double var5 = var1.blockInteractionRange() + 0.9;
        double var7 = cfg().jump ? jumpHeight(var1) : 0.0;

        for (int var9 = -4; var9 <= 4; var9++) {
            for (int var10 = -4; var10 <= 4; var10++) {
                for (int var11 = -((int)Math.ceil(Math.min(12.0, var7) + var5 + var1.getEyeHeight())); var11 <= 2; var11++) {
                    BlockPos var12 = var2.offset(var9, var11, var10);
                    if (!unreachable.contains(var12) && !tried.contains(var12)) {
                        Vec3 var13 = Vec3.atBottomCenterOf(var12);
                        double var14 = Vec3.atCenterOf(var2).y - var13.y - var1.getEyeHeight();
                        double var16 = Math.max(0.0, var14 - var7);
                        if (!(var9 * var9 + var10 * var10 + var16 * var16 > var5 * var5) && standable(var0, var1, var13)) {
                            double var18 = Math.hypot(var13.x - var4.x, var13.z - var4.z) + Math.abs(var13.y - var4.y) * 1.5;
                            var3.add(new Forager.Spot(var12, var18));
                        }
                    }
                }
            }
        }

        var3.sort(Comparator.comparingDouble(Forager.Spot::score));
        BlockPos var20 = null;
        double var21 = 0.0;

        for (Forager.Spot var23 : var3) {
            if (var20 != null && var23.score > var21 + 4.0) {
                break;
            }

            Vec3 var24 = Vec3.atBottomCenterOf(var23.feet);
            if (aimAt(var1, var24.add(0.0, var1.getEyeHeight(), 0.0), var2) != null) {
                return var23.feet;
            }

            if (var20 == null
                && cfg().jump
                && !lowHead.contains(var23.feet)
                && level.getFluidState(var23.feet).isEmpty()
                && hop(var1, var24, room(var0, var1, var24), var2) != null) {
                var20 = var23.feet;
                var21 = var23.score;
            }
        }

        return var20;
    }

    private static boolean standable(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        AABB var3 = var1.getDimensions(var1.getPose()).makeBoundingBox(var2).deflate(0.01);
        return var0.level.noCollision(var1, var3) && !var0.level.noCollision(var1, var3.move(0.0, -0.1, 0.0));
    }

    private static void look(Vec3 var0, Vec3 var1) {
        float[] var2 = Rotator.anglesTo(var0, var1);
        Rotator.lookAt(var2[0], var2[1]);
    }

    private static boolean onLog(Minecraft var0) {
        return var0.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && part.contains(var1.getBlockPos()) && isLog(var1.getBlockPos());
    }

    private static boolean on(Minecraft var0, BlockPos var1) {
        return var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && var2.getBlockPos().equals(var1);
    }

    private static void attack(Minecraft var0, boolean var1) {
        if (var1 || attackHeld) {
            var0.options.keyAttack.setDown(var1);
            attackHeld = var1;
        }
    }

    private static void jump(Minecraft var0, boolean var1) {
        if (var1 || jumpHeld) {
            var0.options.keyJump.setDown(var1);
            jumpHeld = var1;
        }
    }

    private static void letGo(Minecraft var0) {
        attack(var0, false);
        jump(var0, false);
        move(var0, null, null);
    }

    public static void draw() {
        if (cfg().treeOutline && AltarMacroClient.config().moduleOn("FORAGING")) {
            drawTrees(Minecraft.getInstance());
        }

        if (running) {
            if ((phase == Forager.Phase.CHOP || phase == Forager.Phase.THROW) && shot != null) {
                Gizmos.cuboid(shot.pos, GizmoStyle.strokeAndFill(-9508952, 2.0F, 544139176));
            } else if (phase == Forager.Phase.WALK && spot != null) {
                Gizmos.cuboid(spot, GizmoStyle.stroke(-340971, 2.0F));
            }
        }
    }

    static {
        KINDS.put("Fig", List.of("minecraft:stripped_spruce_wood", "minecraft:stripped_spruce_log"));
        KINDS.put("Mangrove", List.of("minecraft:mangrove_wood", "minecraft:mangrove_log"));

        for (String var3 : new String[]{"oak", "birch", "spruce", "dark_oak", "acacia", "jungle", "cherry", "pale_oak"}) {
            String var4 = Character.toUpperCase(var3.charAt(0)) + var3.substring(1).replace("_o", " O");
            KINDS.put(var4, List.of("minecraft:" + var3 + "_log", "minecraft:" + var3 + "_wood"));
        }

        KINDS.put("Crimson", List.of("minecraft:crimson_stem", "minecraft:crimson_hyphae"));
        KINDS.put("Warped", List.of("minecraft:warped_stem", "minecraft:warped_hyphae"));
        ORDERS = new String[]{"Bottom to top", "Trunk first, then branches", "Branches first, then trunk"};
        TREE_MODES = new String[]{"Off", "Whitelist", "Blacklist"};
        FIG = List.of("minecraft:stripped_spruce_wood", "minecraft:stripped_spruce_log");
        MANGROVE = List.of("minecraft:mangrove_wood", "minecraft:mangrove_log");
        phase = Forager.Phase.PICK;
        status = "Ready when you are";
        logs = Set.of();
        tree = new HashSet<>();
        skip = new HashMap<>();
        unreachable = new HashSet<>();
        tried = new HashSet<>();
        part = Set.of();
        misses = new HashMap<>();
        fails = new HashMap<>();
        throwWalks = new HashMap<>();
        walks = new HashMap<>();
        failed = new HashSet<>();
        badAims = new HashSet<>();
        lowHead = new HashSet<>();
        trunk = new HashSet<>();
        shapes = new HashMap<>();
        started = new HashSet<>();
        foot = new HashSet<>();
        owed = new ArrayList<>();
        guarded = new HashSet<>();
        SIZES = new String[]{"Small", "Medium", "Large"};
        perchTried = new HashSet<>();
        POINTS = new double[][]{
            {0.0, 0.0},
            {0.3, 0.3},
            {-0.3, 0.3},
            {0.3, -0.3},
            {-0.3, -0.3},
            {0.22, 0.0},
            {-0.22, 0.0},
            {0.0, 0.22},
            {0.0, -0.22},
            {0.42, 0.0},
            {-0.42, 0.0},
            {0.0, 0.42},
            {0.0, -0.42},
            {0.42, 0.42},
            {-0.42, 0.42},
            {0.42, -0.42},
            {-0.42, -0.42}
        };
    }

    private static final class Owed {
        final Set<BlockPos> feet;
        int size;
        int returns;
        long at;

        Owed(Set<BlockPos> var1) {
            this.feet = var1;
        }
    }

    private static enum Phase {
        PICK,
        WALK,
        CHOP,
        THROW,
        ROUTE,
        LOOK,
        PERCH;
    }

    record Plan(List<BlockPos> logs, boolean nearest, Set<BlockPos> allowed, int present) {
    }

    private record Shot(BlockPos pos, Vec3 aim, double lo, double rise) {
        Shot(BlockPos var1, Vec3 var2) {
            this(var1, var2, 0.0, 0.0);
        }
    }

    private record Spot(BlockPos feet, double score) {
    }

    record Steady(Vec3 aim, double lo, double hi, int ticks) {
    }
}
