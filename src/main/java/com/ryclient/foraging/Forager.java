package com.ryclient.foraging;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.Ui;
import com.ryclient.hunting.HuntEther;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.npc.NpcFinder;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.RouteCommands;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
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
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Foraging macro: state, start/stop and the main tick. The work is in TreeScanner, TreePicker, Chopper, AxeThrow, ForagerWalk, ForagerJumps and ForagerRoute; turning comes from rotation/Rotator. */
public final class Forager {
    public static final String[] TREES = TreeKinds.MODES;
    public static final LinkedHashMap<String, List<String>> KINDS = new LinkedHashMap<>();
    public static final String[] ORDERS;
    public static final String[] TREE_MODES;
    static final List<String> FIG;
    static final List<String> MANGROVE;
    static final int MAX_LOGS = 1500;
    static final int TREE_RADIUS = 12;
    static final int FAR = 48;
    static boolean running;
    static Forager.Phase phase;
    static String status;
    static Level level;
    static Set<Block> logs;
    static final Set<BlockPos> tree;
    static int present;
    static Forager.Shot shot;
    static BlockPos spot;
    static final Map<BlockPos, Long> skip;

    /** Leave this log alone for a while (it came straight back after breaking it). */
    public static void avoid(BlockPos pos, long ms) {
        skip.put(pos.immutable(), System.currentTimeMillis() + ms);
    }
    static final Set<BlockPos> unreachable;
    static final Set<BlockPos> tried;
    static int ticks;
    static int off;
    static boolean wasGround;
    static boolean attackHeld;
    static boolean jumpHeld;
    static double groundY;
    static boolean hopping;
    static double roof;
    static Set<BlockPos> part;
    static boolean nearest;
    static boolean gift;
    static int passes;
    static final int MAX_PASSES = 4;
    static BlockPos hitPos;
    static int hitTicks;
    static double breakTicks;
    static double slowest;
    static Vec3 nextAim;
    static boolean nextKnown;
    static Vec3 lastPos;
    static int logsCut;
    static int treesDone;
    static long startedAt;
    static long throwReady;
    static long thrownAt;
    static final Map<BlockPos, Integer> misses;
    static final Map<BlockPos, Integer> fails;
    static final Map<BlockPos, Integer> throwWalks;
    static final Map<BlockPos, Integer> walks;
    static final Set<BlockPos> failed;
    static final Set<Vec3> badAims;
    static BlockPos throwNext;
    static boolean toThrow;
    static boolean wholeHop;
    static final Set<BlockPos> lowHead;
    static final Set<BlockPos> trunk;
    static int bottom;
    static BlockPos walkLog;
    static Forager.Shot onWay;
    static boolean keyDown;
    static boolean onRoute;
    static boolean goingBack;
    static boolean onFoot;
    static long progressAt;
    static int step;
    static int quiet;
    static float lookYaw;
    static final long REGEN_WAIT_MS = 8000L;
    static long restUntil;

    /** Standing still on purpose: looking around for trees or waiting for them to grow back (not stuck). */
    public static boolean waiting() {
        return running && (phase == Forager.Phase.LOOK || restUntil > 0L);
    }
    static boolean noTrees;
    static final Map<ModConfig.TreeMark, List<Vec3[]>> shapes;
    static long shapesAt;
    static final float LEVEL = 5.0F;
    static boolean footOnly;
    static long footAt;
    static final Set<BlockPos> started;
    static Level startedIn;
    static final Set<BlockPos> foot;
    static boolean footFirst;
    static int scanTicks;
    static final int SCAN = 50;
    static final int STALL_MS = 6000;
    static final int MAX_RETURNS = 3;
    static final List<Forager.Owed> owed;
    static BlockPos goBack;
    static boolean revisit;
    static int treeSize;
    /** A log of the current tree has been broken: the "start from the ground" rule is over for it. */
    static boolean treeBegun;
    /** What's remembered about the current tree. */
    static TreeMemory.Tree mem;
    /** Its logs were counted again up close, before the first hit. */
    static boolean arrived;
    static final int RAMP = 15;
    static final int CIRCLE = 117;
    static Vec3 walkFrom;
    static int walkStill;
    static int softTicks;
    static int resting;
    static int rests;
    static Vec3 drift;
    static int keys;
    static float keysYaw;
    static boolean keysDone;
    static boolean logsHere;
    static final Set<BlockPos> guarded;
    static volatile boolean fined;
    public static final String[] SIZES;
    static final Set<BlockPos> perchTried;
    /** Already etherwarped up onto this tree's branches once: no more warps around it. */
    static boolean perched;
    /** Ticks to keep left click up before pressing it again (set for every new tree). */
    static int freshClick;
    /** The log broken last: the next one is picked from a different branch, not the one right next to it. */
    static BlockPos lastBroke;
    private static boolean sneakHeld;

    static void branchSneak(Minecraft mc, boolean on) {
        if (on ? !mc.options.keyShift.isDown() : sneakHeld) {
            mc.options.keyShift.setDown(on);
        }
        sneakHeld = on;
    }

    /** When the failed spots and logs were last forgotten (retried every second). */
    static long retryAt;
    static long spotsRetryAt;
    /** Walks that failed per log: after 2 that log is left alone a while (it can't be got at from here). */
    static final Map<BlockPos, Integer> walkFails = new HashMap<>();
    /** Trees growing back: where their trunk stands and until when to stay away (any log within 9 blocks). */
    static final java.util.Map<BlockPos, Long> regrowing = new java.util.HashMap<>();

    static boolean nearRegrowing(BlockPos pos) {
        long now = System.currentTimeMillis();
        regrowing.values().removeIf(t -> t < now);
        for (BlockPos c : regrowing.keySet()) {
            int dx = c.getX() - pos.getX();
            int dz = c.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= 9 * 9) { // the tree's own trunk and branches, not its neighbours
                return true;
            }
        }
        return false;
    }
    static BlockPos perchAt;
    static int perchTicks;
    static final double AIR = 25.0;
    static final double HARD = 70.0;
    static final double[][] POINTS;
    static int dwell;
    static int unseen;

    private Forager() {
    }

    public static boolean running() {
        return running;
    }

    /** The log being aimed at and the point on it, for the rotation log. */
    public static String shotInfo() {
        return shot == null ? "" : String.format(java.util.Locale.ROOT, "%d %d %d|%.2f %.2f %.2f", shot.pos().getX(), shot.pos().getY(), shot.pos().getZ(), shot.aim().x, shot.aim().y, shot.aim().z);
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

    static ModConfig.Foraging cfg() {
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
                    .then(TreeWhitelist.addCommand("add")))
                .then(RouteCommands.routeCommand("route", Routes.FORAGING, Forager::start, var0x -> stop(var0x, "Stopped."))))
            .then(
                ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)TreeWhitelist.treeCommand()
                                .then(ClientCommands.literal("list").executes(var0x -> {
                                    TreeWhitelist.listMarks(Minecraft.getInstance());
                                    return 1;
                                })))
                            .then(ClientCommands.literal("outline").executes(var0x -> {
                                cfg().treeOutline = !cfg().treeOutline;
                                ModConfig.get().save();
                                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Tree outlines " + (cfg().treeOutline ? "on." : "off."));
                                return 1;
                            })))
                        .then(ClientCommands.literal("remove").executes(var0x -> {
                            TreeWhitelist.mark(Minecraft.getInstance(), -1);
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

    public static void start(Minecraft var0) {
        if (!running && var0.player != null && var0.level != null) {
            noTrees = false;
            if (!RyClient.config().moduleOn("FORAGING")) {
                AltarMacro.say(var0, ChatFormatting.RED, "The Foraging module is off (Modules page).");
            } else {
                logs = TreeWhitelist.wanted();
                if (cfg().nuke==com.ryclient.core.Nuker.NUKER && cfg().meteor!=null && cfg().meteor.listMode!=0) {
                    logs=new java.util.HashSet<>(logs);
                    logs.removeIf(block -> !com.ryclient.core.Nuker.permitted(cfg().meteor,
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString()));
                }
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
                    Safety.reset();
                    restUntil = 0L;
                    thrownAt = 0L;
                    throwReady = 0L;
                    throwNext = null;
                    walkLog = null;
                    onWay = null;
                    footOnly = false;
                    logsHere = false;
                    gift = false;
                    if (startedIn == null) {
                        TreeMemory.load(treesFile(var0));
                    }
                    if (startedIn != var0.level) {
                        started.clear();
                        owed.clear();
                        TreeMemory.newWorld();
                    }
                    mem = null;
                    arrived = false;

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
                    Rotator.plain(!Forager.cfg().humanTurn);
                    status = "Looking for a tree";
                    onFoot = false;
                    goingBack = false;
                    onRoute = var1 != null;
                    quiet = 0;
                    if (onRoute) {
                        step = 0;
                        double var2 = Double.MAX_VALUE;

                        for (int var4 = 0; var4 < var1.steps.size(); var4++) {
                            double var5 = var0.player.position().distanceTo(Vec3.atBottomCenterOf(ForagerRoute.at(var1.steps.get(var4)).above()));
                            if (var5 < var2) {
                                var2 = var5;
                                step = var4;
                            }
                        }

                        onFoot = true;
                        ForagerRoute.travel();
                    }

                    int var7 = ModConfig.get().forageKey;
                    AxeThrow.takeAxe(var0.player);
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
            HuntEther.end(var0);
        }

        perchTried.clear();
        perched = false;
        branchSneak(var0, false);
        if (running) {
            TreeMemory.save(treesFile(var0));
            onRoute = false;
            running = false;
            Walker.level(Float.NaN);
            Chopper.letGo(var0);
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

    public static void onChat(String var0) {
        if (running) {
            String var1 = var0.replaceAll("§.", "").trim();
            if (var1.contains("protected Tree") || var1.contains("Tree Protection Agency")) {
                fined = true;
            }

            if (phase != Forager.Phase.ROUTE && phase != Forager.Phase.LOOK) {
                if (var1.startsWith("You cannot damage a tree while it is regenerating")) {
                    restUntil = System.currentTimeMillis() + 8000L;
                } else if (TreeScanner.isGift(var1) && logsHere) {
                    gift = true;
                }
            }
        }
    }

    private static java.nio.file.Path treesFile(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("ryclient").resolve("trees.json");
    }

    /** Lets this tree go without marking its logs: {@link TreeMemory} says when it's worth coming back. */
    static void drop(Minecraft mc) {
        started.removeAll(tree);
        tree.clear();
        Chopper.letGo(mc);
        Walker.stop();
        shot = null;
        spot = null;
        onWay = null;
        throwNext = null;
        set(Forager.Phase.PICK);
    }

    static void leave(Minecraft var0, long var1) {
        Walker.level(5.0F);
        Chopper.owe(var1);
        footOnly = false;
        logsHere = false;
        gift = false;
        started.removeAll(tree);

        for (BlockPos var4 : tree) {
            if (TreeScanner.isLog(var4)) {
                skip.put(var4, var1 + 60000L);
            }
        }

        tree.clear();
        Chopper.letGo(var0);
        Walker.stop();
        shot = null;
        spot = null;
        onWay = null;
        throwNext = null;
        set(Forager.Phase.PICK);
    }

    private static boolean nuking;

    /** Nuker on: it breaks the logs in reach and the macro does nothing else that tick (see core.Nuker). */
    private static boolean nukeTick(Minecraft mc, LocalPlayer p) {
        boolean wasOn = nuking;
        nuking = com.ryclient.core.Nuker.tick(
            mc,
            (pos, s) -> logs.contains(s.getBlock()) && !guarded.contains(pos) && !skip.containsKey(pos) && !TreeKinds.byPad(pos),
            s -> false,
            cfg().nukeMove
        );
        if (nuking && !wasOn) {
            Chopper.letGo(mc);
            if (!cfg().nukeMove) {
                Walker.halt();
                Rotator.release();
            }
        }
        if (nuking) {
            status = com.ryclient.core.Nuker.status;
            // moving allowed: keep the walk going (keys stay held) instead of stopping and pressing them again
            if (!cfg().nukeMove || com.ryclient.core.Nuker.looking() || !Walker.keepWalking(mc, p)) {
                Walker.halt();
            }
        }
        return nuking;
    }

    public static void tick(Minecraft var0) {
        int var1 = ModConfig.get().forageKey;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null && (running || RyClient.config().moduleOn("FORAGING"))) {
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
                // its own etherwarps/AOTV flights (through the travel code) move you too: those aren't a teleport
                boolean ownMove = ForagerRoute.warping() || phase == Forager.Phase.PERCH || com.ryclient.pathfinding.WarpTo.running()
                    || com.ryclient.pathfinding.aotv.AirGo.running()
                    || com.ryclient.core.Failsafes.expecting(); // the walker's own AOTV hops (announced on use)
                if (ownMove) {
                    ownMoveAt = System.currentTimeMillis();
                } else if (System.currentTimeMillis() - ownMoveAt < 1500L) {
                    ownMove = true; // its last teleport can land just after it finished
                }
                if (lastPos != null && !ownMove && ModConfig.get().failsafe.teleport && var3.position().distanceTo(lastPos) > 6.0) {
                    stop(var0, "you were teleported.");
                } else {
                    lastPos = var3.position();
                    if (Safety.tick(var0, var3)) {
                        progressAt = System.currentTimeMillis();
                        return; // rescuing from a fall: nothing else this tick
                    }
                    if (var0.gui.screen() != null) {
                        Chopper.letGo(var0);
                        Routes.Travel.end(var0);
                        status = "Paused while a menu is open";
                        progressAt = System.currentTimeMillis();
                    } else {
                        long var4 = System.currentTimeMillis();
                        if (cfg().stopAfterMin > 0 && var4 - startedAt > cfg().stopAfterMin * 60000L) {
                            stop(var0, "time's up.");
                        } else {
                            skip.values().removeIf(var2x -> var2x < var4);
                            // up on the branches after the warp: walk crouched so it can't step off and fall down
                            // (not while walking somewhere: crouching can't step down off a ledge, so it got stuck)
                            branchSneak(var0, perched && phase != Forager.Phase.PERCH && phase != Forager.Phase.WALK && var3.getY() > bottom + 2.5);
                            if (var4 - retryAt >= 1000L) {
                                // every second: forget which stand spots couldn't be reached and which logs failed, so
                                // it tries walking there and chopping them again instead of giving up on them for good
                                retryAt = var4;
                                failed.clear();
                                fails.clear();
                                // stand spots it couldn't walk to: only every 8 s (each second it flipped between the
                                // same two spots it can't get to, forever)
                                if (var4 - spotsRetryAt >= 8000L) {
                                    spotsRetryAt = var4;
                                    unreachable.clear();
                                    walks.clear();
                                }
                            }
                            if (nukeTick(var0, var3)) {
                                progressAt = var4;
                                return;
                            }

                            if (footOnly && !tree.isEmpty() && (restUntil > 0L || var4 - footAt > 180000L)) {
                                if (restUntil > 0L) {
                                    Chopper.dropFoot();
                                }

                                restUntil = 0L;
                                TreeScanner.treeDown(var0, var4);
                            }

                            if (restUntil > 0L && !tree.isEmpty() && tree.size() < TreeKinds.minLogs()) {
                                Chopper.dropFoot();
                                restUntil = 0L;
                                leave(var0, var4);
                            }

                            if (restUntil > 0L && cfg().leaveRegrowing && !tree.isEmpty()) {
                                // the tree is growing back: don't stand around waiting, go chop a different one (this
                                // one's logs are skipped for a minute, it's done growing by then)
                                restUntil = 0L;
                                // stay away from this whole tree (branches included) for a minute, it's growing back
                                // centred on the trunk (the bottom logs), not on whatever branch was being hit
                                BlockPos at = shot != null ? shot.pos() : var3.blockPosition();
                                if (!foot.isEmpty()) {
                                    long sx = 0L, sy = 0L, sz = 0L;
                                    for (BlockPos f : foot) {
                                        sx += f.getX();
                                        sy += f.getY();
                                        sz += f.getZ();
                                    }
                                    at = new BlockPos((int)(sx / foot.size()), (int)(sy / foot.size()), (int)(sz / foot.size()));
                                }
                                if (mem != null) {
                                    TreeMemory.growing(mem, var4); // back once it's whole again
                                } else {
                                    regrowing.put(at.immutable(), var4 + 60000L);
                                }
                                leave(var0, var4);
                                progressAt = var4;
                                status = "Tree is growing back, going to another one";
                                com.ryclient.core.Log.log("forager", "tree regenerating: moving on to another tree");
                                return;
                            }

                            if (restUntil > 0L) {
                                if (var4 < restUntil) {
                                    Chopper.letGo(var0);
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
                                if (!footOnly && !Chopper.finishFoot(var0, var4)) {
                                    TreeScanner.treeDown(var0, var4);
                                }
                            }

                            if (!tree.isEmpty()
                                && phase != Forager.Phase.ROUTE
                                && phase != Forager.Phase.LOOK
                                && var3.onGround()
                                && var4 - progressAt > (logsHere ? 15000 : (onRoute ? 15000 : 20000))) {
                                boolean var6 = logsHere && Chopper.finishFoot(var0, var4);
                                AltarMacro.say(
                                    var0,
                                    ChatFormatting.GRAY,
                                    "Foraging: can't get to "
                                        + (logsHere ? "the rest of this tree" : "this tree")
                                        + ", "
                                        + (var6 ? "doing the bottom." : "moving on.")
                                );
                                if (!var6) {
                                    com.ryclient.core.Log.log("forager", "no progress for a while: leaving this tree");
                                    leave(var0, var4);
                                    progressAt = var4;
                                }
                            }

                            if (++scanTicks >= 50) {
                                scanTicks = 0;
                                TreeScanner.scan(var0, var3, var4);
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

                            // about to hit a new tree: count it again first, now that it's close
                            if (!arrived && !treeBegun && !tree.isEmpty() && (phase == Forager.Phase.CHOP || phase == Forager.Phase.THROW || phase == Forager.Phase.WALK && onWay != null)) {
                                arrived = true;
                                BlockPos log = phase == Forager.Phase.WALK ? onWay.pos() : shot != null ? shot.pos() : null;
                                if (log != null && !TreeScanner.stillWhole(log, var4)) {
                                    drop(var0);
                                    status = "Tree is growing back, going to another one";
                                    progressAt = var4;
                                    return;
                                }
                            }

                            ForagerUnstick.tick(var0, var3);
                            ticks++;
                            switch (phase) {
                                case PICK:
                                    TreePicker.pick(var0, var3, var4);
                                    break;
                                case WALK:
                                    ForagerWalk.walk(var0, var3);
                                    break;
                                case CHOP:
                                    Chopper.chop(var0, var3, var4);
                                    ApproachPlanner.precompute(var0, var3);
                                    break;
                                case THROW:
                                    AxeThrow.throwAxe(var0, var3, var4);
                                    break;
                                case ROUTE:
                                    ForagerRoute.route(var0, var3);
                                    break;
                                case LOOK:
                                    ForagerWalk.lookAround(var0, var3);
                                    break;
                                case PERCH:
                                    ForagerWalk.perch(var0, var3, var4);
                            }
                        }
                    }
                }
            } else {
                stop(var0, var3 == null ? null : "you changed worlds.");
            }
        }
    }

    private static long ownMoveAt;

    static void set(Forager.Phase var0) {
        if (var0 != phase) {
            Log.log("forager", "phase %s -> %s", phase, var0);
            Safety.phaseChanged();
        }

        phase = var0;
        ticks = 0;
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

    static final class Owed {
        final Set<BlockPos> feet;
        int size;
        int returns;
        long at;
        /** Logs it still had when it was left. */
        int left;
        TreeMemory.Tree mem;

        Owed(Set<BlockPos> var1) {
            this.feet = var1;
        }
    }

    static enum Phase {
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

    record Shot(BlockPos pos, Vec3 aim, double lo, double rise) {
        Shot(BlockPos var1, Vec3 var2) {
            this(var1, var2, 0.0, 0.0);
        }
    }

    record Spot(BlockPos feet, double score) {
    }

    record Steady(Vec3 aim, double lo, double hi, int ticks) {
    }
}
