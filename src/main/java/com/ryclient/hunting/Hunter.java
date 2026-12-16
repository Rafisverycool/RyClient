package com.ryclient.hunting;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.pathfinding.RouteCommands;
import com.ryclient.pathfinding.RouteLoader;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.SilentAim;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Hunting macro: state, start/stop and the main tick. Mudworm and Lushlilac logic are in their own files. */
public final class Hunter {
    public static final String[] MODES = new String[]{"Mudworm", "Lushlilac"};
    public static final String[] REWARP = new String[]{"Disabled", "Warp Galatea", "Warp Torrhus"};
    static final BlockPos FALLBACK_GALATEA = new BlockPos(-648, 123, 5);
    static final BlockPos FALLBACK_TORRHUS = new BlockPos(-608, 103, 248);
    static final int LX0 = -760;
    static final int LX1 = -535;
    static final int LY0 = 80;
    static final int LY1 = 150;
    static final int LZ0 = -90;
    static final int LZ1 = 110;
    static boolean running;
    static boolean keyDown;
    static Hunter.Phase phase = Hunter.Phase.FIND;
    static int ticks;
    static int idle;
    static long startedAt;
    static long targetAt;
    static long lastWarpAt;
    static Level level;
    static String status = "Off";
    static final HuntLandingMemory landingMemory = new HuntLandingMemory();
    static int attemptedWarps;
    static int confirmedWarps;
    static int failedWarps;
    static long huntTick;
    static long lastActionTick = -1L;
    static boolean hitThisTick;
    static final Map<BlockPos, Long> attackedBushes = new HashMap<>();
    static final long BREAK_GRACE_MS = 1500L;
    static long stoppedAt;
    static int clicks;
    static int shards;
    static int bushes;
    static int routeAt;
    static final Set<Long> done = new HashSet<>();
    static final Map<Long, Long> skip = new HashMap<>();
    static BlockPos land;
    static BlockPos bush;
    static Vec3 goal;
    static int mana = -1;
    static boolean wide;
    static int rescans;
    static int noWay;
    static long noManaAt;
    static boolean noMana;
    static int rewarpStep;
    static boolean attackHeld;
    static boolean holdsCrouch;
    /** "1,234/2,000✎ Mana", "✎ 1234/2000", "Mana: 1234/2000" (servers write it differently). */
    static final Pattern MANA = Pattern.compile("([\\d,]+)\\s*/\\s*([\\d,]+)[^\\d/]{0,4}?(?:✎|Mana)|(?:✎|Mana:?)[^\\d/]{0,4}?([\\d,]+)\\s*/\\s*([\\d,]+)", Pattern.CASE_INSENSITIVE);
    private static boolean manaMissLogged;
    static final Pattern TIMES = Pattern.compile("\\bx(\\d+)\\b", 2);
    static Entity worm;
    static Vec3 clickAt;
    static List<BlockPos> bushesSeen = List.of();
    static int scanAt = -100;
    static int tickNo;
    static boolean reeled;
    static final int MUDWORM_GROUND_DEPTH = 5;
    static final double[] FACE_SAMPLES = new double[]{0.0, -0.42, 0.42};
    static final int PICK_CANDIDATES = 8;
    static final double ONE_HOP_DISTANCE_SQ_FACTOR = 4.0;
    static final int PATH_COLOR = -11347457;
    static final int NEXT_HOP_COLOR = -12461;

    static void look(LocalPlayer player, float yaw, float pitch) {
        if (SilentAim.enabled()) {
            SilentAim.look(player, yaw, pitch);
        } else {
            Rotator.lookAt(yaw, pitch);
        }
    }

    public static void lookNow(LocalPlayer player, float yaw, float pitch) {
        if (SilentAim.enabled()) {
            SilentAim.look(player, yaw, pitch);
        } else {
            Rotator.lookAtNow(yaw, pitch);
        }
    }

    public static boolean takeActionTick() {
        if (lastActionTick == huntTick) {
            return false;
        } else {
            lastActionTick = huntTick;
            return true;
        }
    }

    private Hunter() {
    }

    public static int mana() {
        return mana;
    }

    public static long noManaAt() {
        return noManaAt;
    }

    static ModConfig.Hunting cfg() {
        return ModConfig.get().hunt;
    }

    public static boolean keepCrouched(Minecraft client) {
        return running
            && cfg().alwaysCrouched
            && phase != Hunter.Phase.REWARP
            && client.player != null
            && client.level == level
            && level != null
            && client.gui.screen() == null;
    }

    static void updateCrouch(Minecraft client) {
        if (keepCrouched(client)) {
            if (!client.options.keyShift.isDown()) {
                PlayerActions.sneak(client, true);
                holdsCrouch = true;
            }
        } else if (holdsCrouch) {
            PlayerActions.sneak(client, false);
            holdsCrouch = false;
        }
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

    public static int clicks() {
        return clicks;
    }

    public static int shards() {
        return shards;
    }

    public static int bushes() {
        return bushes;
    }

    public static int progress() {
        return clicks + bushes;
    }

    public static long since() {
        return startedAt;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                var0
                            )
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
                    })))
                .then(ClientCommands.literal("add").then(RouteLoader.addStep(Routes.HUNTING, "warp"))))
            .then(RouteCommands.routeCommand("route", Routes.HUNTING, Hunter::start, var0x -> stop(var0x, "Stopped.")));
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
            if (!RyClient.config().moduleOn("HUNTING")) {
                say(var0, ChatFormatting.RED, "the Hunting module is off (Modules page).");
            } else if (HuntWarps.etherSlot(var0.player) < 0) {
                say(var0, ChatFormatting.RED, "put an Aspect of the Void (or End) with etherwarp in your hotbar.");
            } else if (cfg().mode == 1 && cfg().useRoute && (Routes.HUNTING.current() == null || Routes.HUNTING.current().steps.isEmpty())) {
                say(var0, ChatFormatting.RED, "Custom Lushlilac route is on, but no route with steps is loaded (/h hunting add warp).");
            } else {
                running = true;
                level = var0.level;
                startedAt = System.currentTimeMillis();
                bushes = 0;
                attackedBushes.clear();
                bush = null;
                shards = 0;
                clicks = 0;
                failedWarps = 0;
                confirmedWarps = 0;
                attemptedWarps = 0;
                routeAt = 0;
                done.clear();
                wide = false;
                noWay = 0;
                rescans = 0;
                HuntEther.surfaceOnly = true;
                skip.clear();
                noMana = false;
                mana = -1;
                go(Hunter.Phase.FIND);
                say(var0, ChatFormatting.GREEN, MODES[cfg().mode] + " started.");
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            LushlilacHunt.updateBushCount(var0);
            running = false;
            stoppedAt = System.currentTimeMillis();
            status = "Off";
            Routes.Travel.end(var0);
            HuntEther.end(var0);
            HuntEther.surfaceOnly = false;
            updateCrouch(var0);
            attack(var0, false);
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                say(var0, ChatFormatting.GRAY, var1 + " (" + (cfg().mode == 0 ? clicks + " clicks, " + shards + " shards" : HuntWarps.forestWhisperStats()) + ")");
            }
        }
    }

    static void say(Minecraft var0, ChatFormatting var1, String var2) {
        AltarMacro.say(var0, var1, "Hunting: " + var2);
    }

    static void go(Hunter.Phase var0) {
        if (var0 != phase) {
            Log.log("hunt", "phase %s -> %s", phase, var0);
        }

        phase = var0;
        ticks = 0;
    }

    public static void onOverlay(String var0) {
        String var1 = ChatFormatting.stripFormatting(var0);
        if (var1 != null) {
            Matcher var2 = MANA.matcher(var1);
            if (var2.find()) {
                String n = var2.group(1) != null ? var2.group(1) : var2.group(3);
                mana = Integer.parseInt(n.replace(",", ""));
            } else if (!manaMissLogged && (var1.contains("✎") || var1.toLowerCase(java.util.Locale.ROOT).contains("mana"))) {
                // say once what the action bar looked like, so the pattern can be fixed if it still doesn't match
                manaMissLogged = true;
                com.ryclient.core.Log.log("mana", "couldn't read mana from the action bar: '%s'", var1);
            }

            if (var1.contains("NOT ENOUGH MANA")) {
                noMana = true;
                noManaAt = System.currentTimeMillis();
            }
        }
    }

    public static void onChat(String var0) {
        if (running) {
            String var1 = ChatFormatting.stripFormatting(var0);
            if (var1 != null && var1.contains("Mudworm Shard")) {
                Matcher var2 = TIMES.matcher(var1);
                shards = shards + (var2.find() ? Integer.parseInt(var2.group(1)) : 1);
            }
        }
    }

    public static void tick(Minecraft var0) {
        int var1 = cfg().key;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null && (running || RyClient.config().moduleOn("HUNTING"))) {
            toggle(var0);
        }

        keyDown = var2;
        MudwormHunt.autoReel(var0);
        if (running) {
            LocalPlayer var3 = var0.player;
            if (var0.getConnection() != null && var3 != null) {
                if (var0.level != null) {
                    if (var0.level != level && phase != Hunter.Phase.REWARP) {
                        stop(var0, "you changed worlds.");
                    } else if (var0.gui.screen() != null) {
                        attack(var0, false);
                        HuntEther.pause(var0);
                        if (phase == Hunter.Phase.ROUTE || cfg().useRoute) {
                            Routes.Travel.end(var0);
                        }

                        status = "Paused while a menu is open";
                    } else {
                        ticks++;
                        long var4 = System.currentTimeMillis();
                        skip.values().removeIf(var2x -> var2x < var4);
                        if (phase != Hunter.Phase.REWARP && cfg().rewarp != 0 && (noMana || cfg().mode == 1 && mana >= 0 && mana < 100)) {
                            noMana = false;
                            mana = -1;
                            attack(var0, false);
                            Routes.Travel.end(var0);
                            HuntEther.end(var0);
                            rewarpStep = 0;
                            go(Hunter.Phase.REWARP);
                        }

                        noMana = false;
                        updateCrouch(var0);
                        huntTick++;
                        LushlilacHunt.updateBushCount(var0);
                        int startingStep = routeAt;
                        boolean advancedRoute = false;
                        EnumSet<Hunter.Phase> visited = EnumSet.noneOf(Hunter.Phase.class);
                        hitThisTick = false;
                        boolean reranBreak = false;

                        while (running && (lastActionTick != huntTick || hitThisTick) && visited.add(phase)) {
                            switch (phase) {
                                case FIND:
                                    if (cfg().mode == 0) {
                                        MudwormHunt.findWorm(var0, var3);
                                    } else {
                                        LushlilacHunt.findBush(var0, var3);
                                    }
                                    break;
                                case WARP:
                                    HuntWarps.warp(var0, var3);
                                    break;
                                case CLICK:
                                    MudwormHunt.click(var0, var3);
                                    break;
                                case BREAK:
                                    LushlilacHunt.breakBushes(var0, var3);
                                    if (hitThisTick && !reranBreak && phase == Hunter.Phase.BREAK) {
                                        reranBreak = true;
                                        visited.remove(Hunter.Phase.BREAK);
                                    }
                                    break;
                                case ROUTE:
                                    HuntWarps.route(var0, var3);
                                    if (!advancedRoute && phase == Hunter.Phase.BREAK && routeAt != startingStep) {
                                        advancedRoute = true;
                                        visited.remove(Hunter.Phase.ROUTE);
                                        visited.remove(Hunter.Phase.BREAK);
                                    }
                                    break;
                                case REWARP:
                                    HuntWarps.rewarp(var0, var3);
                            }
                        }
                    }
                }
            } else {
                stop(var0, null);
            }

            updateCrouch(var0);
        }
    }

    static net.minecraft.world.level.Level hubFrom;
    static int hubTries;

    static void attack(Minecraft var0, boolean var1) {
        if (var1 != attackHeld) {
            var0.options.keyAttack.setDown(var1);
            attackHeld = var1;
        }
    }

    record BushPick(BlockPos bush, double distanceSq, BlockPos land, List<BlockPos> spots, boolean oneHop) {
    }

    static enum Phase {
        FIND,
        WARP,
        CLICK,
        BREAK,
        ROUTE,
        REWARP;
    }
}
