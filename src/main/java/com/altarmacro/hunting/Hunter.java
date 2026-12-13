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
import com.altarmacro.fish.player.Jump;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class Hunter {
    public static final String[] MODES = new String[]{"Mudworm", "Lushlilac"};
    public static final String[] REWARP = new String[]{"Disabled", "Warp Galatea", "Warp Torrhus"};
    private static final BlockPos FALLBACK_GALATEA = new BlockPos(-648, 123, 5);
    private static final BlockPos FALLBACK_TORRHUS = new BlockPos(-608, 103, 248);
    private static final int LX0 = -760;
    private static final int LX1 = -535;
    private static final int LY0 = 80;
    private static final int LY1 = 150;
    private static final int LZ0 = -90;
    private static final int LZ1 = 110;
    private static boolean running;
    private static boolean keyDown;
    private static Hunter.Phase phase = Hunter.Phase.FIND;
    private static int ticks;
    private static int idle;
    private static long startedAt;
    private static long targetAt;
    private static long lastWarpAt;
    private static Level level;
    private static String status = "Off";
    private static final HuntLandingMemory landingMemory = new HuntLandingMemory();
    private static int attemptedWarps;
    private static int confirmedWarps;
    private static int failedWarps;
    private static long huntTick;
    private static long lastActionTick = -1L;
    private static boolean hitThisTick;
    private static final Map<BlockPos, Long> attackedBushes = new HashMap<>();
    private static final long BREAK_GRACE_MS = 1500L;
    private static long stoppedAt;
    private static int clicks;
    private static int shards;
    private static int bushes;
    private static int routeAt;
    private static final Set<Long> done = new HashSet<>();
    private static final Map<Long, Long> skip = new HashMap<>();
    private static BlockPos land;
    private static BlockPos bush;
    private static Vec3 goal;
    private static int mana = -1;
    private static boolean wide;
    private static int rescans;
    private static int noWay;
    private static long noManaAt;
    private static boolean noMana;
    private static int rewarpStep;
    private static boolean attackHeld;
    private static boolean holdsCrouch;
    private static final Pattern MANA = Pattern.compile("([\\d,]+)/([\\d,]+)✎");
    private static final Pattern TIMES = Pattern.compile("\\bx(\\d+)\\b", 2);
    private static Entity worm;
    private static Vec3 clickAt;
    private static List<BlockPos> bushesSeen = List.of();
    private static int scanAt = -100;
    private static int tickNo;
    private static boolean reeled;
    private static final int MUDWORM_GROUND_DEPTH = 5;
    private static final double[] FACE_SAMPLES = new double[]{0.0, -0.42, 0.42};
    private static final int PICK_CANDIDATES = 8;
    private static final double ONE_HOP_DISTANCE_SQ_FACTOR = 4.0;
    private static final int PATH_COLOR = -11347457;
    private static final int NEXT_HOP_COLOR = -12461;

    public static String warpStats() {
        return attemptedWarps + " attempted, " + confirmedWarps + " landed, " + failedWarps + " failed";
    }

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

    public static String forestWhisperStats() {
        long estimate = 100L * bushes;
        long elapsed = (running ? System.currentTimeMillis() : stoppedAt) - startedAt;
        String rate = elapsed >= 10000L ? String.format(Locale.ROOT, " | ~%,d/hr", estimate * 3600000L / elapsed) : "";
        return String.format(Locale.ROOT, "~%,d Forest Whispers (%d bushes)", estimate, bushes) + rate;
    }

    private Hunter() {
    }

    public static int mana() {
        return mana;
    }

    public static long noManaAt() {
        return noManaAt;
    }

    private static ModConfig.Hunting cfg() {
        return ModConfig.get().hunt;
    }

    public static HuntLandingMemory.Tips warpTips(Minecraft client, Vec3 origin, BlockPos goal, double range) {
        landingMemory.scope(client.level, NpcFinder.area(client), range);
        return landingMemory.tips(origin, goal, client.level.getGameTime());
    }

    public static void rememberWarp(Minecraft client, Vec3 origin, BlockPos landing, double range, boolean success) {
        landingMemory.scope(client.level, NpcFinder.area(client), range);
        landingMemory.record(origin, landing, success, client.level.getGameTime());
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

    private static void updateCrouch(Minecraft client) {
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
                .then(ClientCommands.literal("add").then(Routes.addStep(Routes.HUNTING, "warp"))))
            .then(Routes.routeCommand("route", Routes.HUNTING, Hunter::start, var0x -> stop(var0x, "Stopped.")));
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
            } else if (etherSlot(var0.player) < 0) {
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
                Hunter.Ether.surfaceOnly = true;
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
            updateBushCount(var0);
            running = false;
            stoppedAt = System.currentTimeMillis();
            status = "Off";
            Routes.Travel.end(var0);
            Hunter.Ether.end(var0);
            Hunter.Ether.surfaceOnly = false;
            updateCrouch(var0);
            attack(var0, false);
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                say(var0, ChatFormatting.GRAY, var1 + " (" + (cfg().mode == 0 ? clicks + " clicks, " + shards + " shards" : forestWhisperStats()) + ")");
            }
        }
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        AltarMacro.say(var0, var1, "Hunting: " + var2);
    }

    private static void go(Hunter.Phase var0) {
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
                mana = Integer.parseInt(var2.group(1).replace(",", ""));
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
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null && (running || AltarMacroClient.config().moduleOn("HUNTING"))) {
            toggle(var0);
        }

        keyDown = var2;
        autoReel(var0);
        if (running) {
            LocalPlayer var3 = var0.player;
            if (var0.getConnection() != null && var3 != null) {
                if (var0.level != null) {
                    if (var0.level != level && phase != Hunter.Phase.REWARP) {
                        stop(var0, "you changed worlds.");
                    } else if (var0.gui.screen() != null) {
                        attack(var0, false);
                        Hunter.Ether.pause(var0);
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
                            Hunter.Ether.end(var0);
                            rewarpStep = 0;
                            go(Hunter.Phase.REWARP);
                        }

                        noMana = false;
                        updateCrouch(var0);
                        huntTick++;
                        updateBushCount(var0);
                        int startingStep = routeAt;
                        boolean advancedRoute = false;
                        EnumSet<Hunter.Phase> visited = EnumSet.noneOf(Hunter.Phase.class);
                        hitThisTick = false;
                        boolean reranBreak = false;

                        while (running && (lastActionTick != huntTick || hitThisTick) && visited.add(phase)) {
                            switch (phase) {
                                case FIND:
                                    if (cfg().mode == 0) {
                                        findWorm(var0, var3);
                                    } else {
                                        findBush(var0, var3);
                                    }
                                    break;
                                case WARP:
                                    warp(var0, var3);
                                    break;
                                case CLICK:
                                    click(var0, var3);
                                    break;
                                case BREAK:
                                    breakBushes(var0, var3);
                                    if (hitThisTick && !reranBreak && phase == Hunter.Phase.BREAK) {
                                        reranBreak = true;
                                        visited.remove(Hunter.Phase.BREAK);
                                    }
                                    break;
                                case ROUTE:
                                    route(var0, var3);
                                    if (!advancedRoute && phase == Hunter.Phase.BREAK && routeAt != startingStep) {
                                        advancedRoute = true;
                                        visited.remove(Hunter.Phase.ROUTE);
                                        visited.remove(Hunter.Phase.BREAK);
                                    }
                                    break;
                                case REWARP:
                                    rewarp(var0, var3);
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

    private static void findWorm(Minecraft var0, LocalPlayer var1) {
        ArrayList<Entity> var2 = new ArrayList<>();
        HashSet var3 = new HashSet();

        for (Entity var5 : var0.level.entitiesForRendering()) {
            if (var5 instanceof ItemDisplay && !(var5.getY() < 80.0)) {
                long var6 = BlockPos.containing(var5.position()).asLong();
                var3.add(var6);
                if (!done.contains(var6) && !skip.containsKey(var6) && (wide || !(var5.distanceTo(var1) > cfg().range))) {
                    var2.add(var5);
                }
            }
        }

        done.retainAll(var3);
        var2.sort(Comparator.comparingDouble(var1xx -> var1xx.distanceToSqr(var1)));
        Entity nearest = null;
        BlockPos nearestGround = null;

        for (Entity candidate : var2) {
            if (nearest == null || nearWormMarker(var1, candidate.position())) {
                BlockPos marker = BlockPos.containing(candidate.position());
                BlockPos ground = mudwormLanding(var0, marker);
                if (ground == null) {
                    skip.put(marker.asLong(), System.currentTimeMillis() + 10000L);
                } else {
                    Vec3 hit = interactionPoint(var0, var1, ground);
                    if (hit != null) {
                        selectWorm(candidate, ground, hit);
                        return;
                    }

                    if (nearest == null) {
                        nearest = candidate;
                        nearestGround = ground;
                    }
                }
            }
        }

        if (nearest != null) {
            selectWorm(nearest, nearestGround, null);
        } else {
            worm = null;
            BlockPos var9 = cfg().rewarp == 2 ? FALLBACK_TORRHUS : FALLBACK_GALATEA;
            if (idle == 0 && var1.position().distanceTo(Vec3.atBottomCenterOf(var9.above())) > 6.0) {
                idle = 1;
                land = var9;
                goal = null;
                targetAt = System.currentTimeMillis();
                Hunter.Ether.begin(var9);
                go(Hunter.Phase.WARP);
                status = "No mudworms in sight: going to the usual spot";
            } else {
                idle++;
                if (idle % 40 == 0) {
                    wide = true;
                    skip.clear();
                    done.clear();
                    rescans++;
                    status = "Rescanning for mudworms (" + rescans + ")";
                    if (rescans % 3 == 0) {
                        idle = 0;
                    }

                    if (rescans >= 4 && cfg().rewarp != 0) {
                        rescans = 0;
                        idle = 0;
                        rewarpStep = 0;
                        go(Hunter.Phase.REWARP);
                    }
                } else {
                    status = wide ? "Rescanning for mudworms (" + rescans + ")" : "No mudworms in sight";
                }
            }
        }
    }

    private static BlockPos mudwormLanding(Minecraft client, BlockPos marker) {
        for (int depth = 0; depth <= 5; depth++) {
            BlockPos block = marker.below(depth);
            if (EtherwarpPrediction.canLand(client.level, block)) {
                return block;
            }
        }

        return null;
    }

    private static boolean nearWormMarker(LocalPlayer player, Vec3 marker) {
        double radius = player.blockInteractionRange() + 5.0 + Math.sqrt(3.0);
        return player.getEyePosition().distanceToSqr(marker) <= radius * radius;
    }

    private static boolean onWormLanding(LocalPlayer player, BlockPos landing) {
        return Hunter.Ether.onWarpLanding(player.position(), landing);
    }

    private static void selectWorm(Entity target, BlockPos ground, Vec3 hit) {
        worm = target;
        land = ground;
        goal = target.position();
        clickAt = hit;
        targetAt = System.currentTimeMillis();
        idle = 0;
        wide = false;
        rescans = 0;
        if (hit == null) {
            Hunter.Ether.begin(ground);
            go(Hunter.Phase.WARP);
            status = "Etherwarping to a mudworm";
        } else {
            go(Hunter.Phase.CLICK);
            status = "Clicking the mudworm";
        }
    }

    private static boolean crosshairCanHit(Minecraft client, LocalPlayer player, BlockPos block) {
        return SilentAim.blockHit(client, player) instanceof BlockHitResult hit
            && hit.getType() == Type.BLOCK
            && hit.getBlockPos().equals(block)
            && hit.getLocation().distanceToSqr(player.getEyePosition()) <= Math.pow(player.blockInteractionRange(), 2.0);
    }

    private static Vec3 interactionPoint(Minecraft client, LocalPlayer player, BlockPos block) {
        if (!player.isWithinBlockInteractionRange(block, 0.0)) {
            return null;
        } else if (crosshairCanHit(client, player, block)) {
            return SilentAim.blockHit(client, player).getLocation();
        } else {
            Vec3 eye = player.getEyePosition();
            double range = player.blockInteractionRange();

            for (AABB local : client.level.getBlockState(block).getShape(client.level, block, CollisionContext.of(player)).toAabbs()) {
                AABB box = local.move(block);
                Vec3 center = box.getCenter();
                Vec3 closest = new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
                Vec3 hit = reachableHit(client, player, block, eye, closest.lerp(center, 1.0E-6), range);
                if (hit != null) {
                    return hit;
                }

                for (Direction face : Direction.values()) {
                    Vec3 normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
                    Vec3 middle = center.add(normal.x * box.getXsize() / 2.0, normal.y * box.getYsize() / 2.0, normal.z * box.getZsize() / 2.0);
                    if (!(eye.subtract(middle).dot(normal) <= 0.0)) {
                        for (double u : FACE_SAMPLES) {
                            for (double v : FACE_SAMPLES) {
                                Vec3 sample = switch (face.getAxis()) {
                                    case X -> middle.add(0.0, u * box.getYsize(), v * box.getZsize());
                                    case Y -> middle.add(u * box.getXsize(), 0.0, v * box.getZsize());
                                    case Z -> middle.add(u * box.getXsize(), v * box.getYsize(), 0.0);
                                };
                                hit = reachableHit(client, player, block, eye, sample, range);
                                if (hit != null) {
                                    return hit;
                                }
                            }
                        }
                    }
                }
            }

            return null;
        }
    }

    private static Vec3 reachableHit(Minecraft client, LocalPlayer player, BlockPos block, Vec3 eye, Vec3 point, double range) {
        Vec3 direction = point.subtract(eye).normalize();
        Vec3 end = eye.add(direction.scale(range));
        BlockHitResult hit = client.level.clip(new ClipContext(eye, end, Block.OUTLINE, Fluid.NONE, player));
        if (hit.getType() == Type.BLOCK && block.equals(hit.getBlockPos())) {
            Vec3 position = hit.getLocation();
            double distance = position.distanceToSqr(eye);
            if (distance > range * range) {
                return null;
            } else {
                EntityHitResult entity = ProjectileUtil.getEntityHitResult(
                    player, eye, position, new AABB(eye, position).inflate(1.0), target -> !target.isSpectator() && target.isPickable(), distance
                );
                return entity == null ? position : null;
            }
        } else {
            return null;
        }
    }

    private static void click(Minecraft client, LocalPlayer player) {
        if (worm != null && !worm.isRemoved() && land != null) {
            clickAt = interactionPoint(client, player, land);
            if (clickAt == null) {
                if (onWormLanding(player, land)) {
                    skip.put(BlockPos.containing(worm.position()).asLong(), System.currentTimeMillis() + 10000L);
                    worm = null;
                    go(Hunter.Phase.FIND);
                } else {
                    Hunter.Ether.begin(land);
                    targetAt = System.currentTimeMillis();
                    go(Hunter.Phase.WARP);
                }
            } else {
                status = "Clicking the mudworm";
                if (onWormLanding(player, land)) {
                    Vec3 eye = player.getEyePosition();
                    Vec3 below = eye.add(0.0, -player.blockInteractionRange(), 0.0);
                    BlockHitResult down = client.level.clip(new ClipContext(eye, below, Block.OUTLINE, Fluid.NONE, player));
                    if (down.getType() == Type.BLOCK && land.equals(down.getBlockPos())) {
                        clickAt = down.getLocation();
                    }
                }

                float[] angles = Rotator.anglesTo(player.getEyePosition(), clickAt);
                look(player, angles[0], angles[1]);
                if (crosshairCanHit(client, player, land) && takeActionTick()) {
                    if (SilentAim.using()) {
                        hitNow(client, player);
                    } else {
                        PlayerActions.attack(client);
                    }

                    clicks++;
                    done.add(BlockPos.containing(worm.position()).asLong());
                } else {
                    if (ticks <= 30) {
                        return;
                    }

                    skip.put(BlockPos.containing(worm.position()).asLong(), System.currentTimeMillis() + 10000L);
                }

                worm = null;
                clickAt = null;
                go(Hunter.Phase.FIND);
            }
        } else {
            go(Hunter.Phase.FIND);
        }
    }

    private static void findBush(Minecraft var0, LocalPlayer var1) {
        if (cfg().useRoute) {
            go(Hunter.Phase.BREAK);
        } else {
            scan(var0, var1, false);
            if (!inReach(var0, var1).isEmpty()) {
                go(Hunter.Phase.BREAK);
            } else {
                Hunter.BushPick pick = pickBush(var0, var1);
                BlockPos var2 = pick == null ? null : pick.bush();
                double var3 = pick == null ? 0.0 : pick.distanceSq();
                if (var2 == null) {
                    status = "No Lushlilac bushes in sight";
                    if (++idle > 200 && cfg().rewarp != 0) {
                        idle = 0;
                        rewarpStep = 0;
                        go(Hunter.Phase.REWARP);
                    }
                } else {
                    idle = 0;
                    BlockPos var9 = pick.land();
                    if (var9 == null) {
                        skip.put(var2.asLong(), System.currentTimeMillis() + 5000L);
                    } else {
                        bush = var2;
                        land = var9;
                        goal = Vec3.atCenterOf(var2);
                        targetAt = System.currentTimeMillis();
                        Hunter.Ether.begin(var9, 0.0, pick.oneHop() ? null : pick.spots());
                        go(Hunter.Phase.WARP);
                        status = "Etherwarping to a bush (" + Math.round(Math.sqrt(var3)) + " blocks)";
                    }
                }
            }
        }
    }

    private static void scan(Minecraft var0, LocalPlayer var1, boolean var2) {
        if (++tickNo - scanAt >= 10) {
            scanAt = tickNo;
            ArrayList var3 = new ArrayList();
            int var4;
            int var5;
            int var6;
            int var7;
            int var8;
            int var9;
            if (var2) {
                BlockPos var10 = var1.blockPosition();
                int var11 = cfg().routeRange;
                var4 = var10.getX() - var11;
                var5 = var10.getX() + var11;
                var6 = var10.getY() - var11;
                var7 = var10.getY() + var11;
                var8 = var10.getZ() - var11;
                var9 = var10.getZ() + var11;
            } else {
                var4 = -760;
                var5 = -535;
                var6 = 80;
                var7 = 150;
                var8 = -90;
                var9 = 110;
            }

            MutableBlockPos var23 = new MutableBlockPos();

            for (int var24 = var4 >> 4; var24 <= var5 >> 4; var24++) {
                for (int var12 = var8 >> 4; var12 <= var9 >> 4; var12++) {
                    if (var0.level.hasChunk(var24, var12)) {
                        LevelChunk var13 = var0.level.getChunk(var24, var12);
                        LevelChunkSection[] var14 = var13.getSections();

                        for (int var15 = 0; var15 < var14.length; var15++) {
                            LevelChunkSection var16 = var14[var15];
                            int var17 = var0.level.getSectionYFromSectionIndex(var15) << 4;
                            if (var16 != null
                                && !var16.hasOnlyAir()
                                && var17 + 15 >= var6
                                && var17 <= var7
                                && var16.maybeHas(var0x -> var0x.is(Blocks.FLOWERING_AZALEA))) {
                                for (int var18 = Math.max(0, var6 - var17); var18 <= Math.min(15, var7 - var17); var18++) {
                                    for (int var19 = 0; var19 < 16; var19++) {
                                        for (int var20 = 0; var20 < 16; var20++) {
                                            if (var16.getBlockState(var20, var18, var19).is(Blocks.FLOWERING_AZALEA)) {
                                                int var21 = (var24 << 4) + var20;
                                                int var22 = (var12 << 4) + var19;
                                                if (var21 >= var4 && var21 <= var5 && var22 >= var8 && var22 <= var9) {
                                                    var3.add(var23.set(var21, var17 + var18, var22).immutable());
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            bushesSeen = var3;
        }
    }

    private static Hunter.BushPick pickBush(Minecraft client, LocalPlayer player) {
        Vec3 feet = player.position();
        List<BlockPos> nearest = bushesSeen.stream()
            .filter(candidate -> !skip.containsKey(candidate.asLong()))
            .sorted(Comparator.comparingDouble(candidate -> Vec3.atCenterOf(candidate).distanceToSqr(feet)))
            .limit(8L)
            .toList();
        if (nearest.isEmpty()) {
            return null;
        } else {
            double eyeHeight = EtherPlan.crouchedEyeHeight(player);
            Vec3 eye = feet.add(0.0, eyeHeight, 0.0);
            double range = Hunter.Ether.range();
            Set<BlockPos> blocked = warpTips(client, feet, nearest.get(0), range).blocked();
            List<Hunter.BushPick> picks = nearest.parallelStream()
                .map(
                    candidate -> {
                        List<BlockPos> spots = breakSpots(client, player, candidate, eyeHeight);
                        double distanceSq = Vec3.atCenterOf(candidate).distanceToSqr(feet);
                        if (spots.isEmpty()) {
                            return new Hunter.BushPick(candidate, distanceSq, null, spots, false);
                        } else {
                            for (BlockPos spot : spots) {
                                if (!(EtherPlan.eyeOn(spot, eyeHeight).distanceToSqr(eye) < 1.0)
                                    && EtherPlan.quickAim(client.level, player, eye, spot, range) != null
                                    && !blocked.contains(spot)) {
                                    return new Hunter.BushPick(candidate, distanceSq, spot, spots, true);
                                }
                            }

                            return new Hunter.BushPick(candidate, distanceSq, spots.get(0), spots, false);
                        }
                    }
                )
                .toList();
            Hunter.BushPick closest = picks.get(0);

            for (Hunter.BushPick pick : picks) {
                if (pick.oneHop() && pick.distanceSq() <= Math.max(closest.distanceSq() * 4.0, 100.0)) {
                    if (pick != closest) {
                        Log.log("hunt", "picked %s (one hop) over the closer %s", Log.p(pick.bush()), Log.p(closest.bush()));
                    }

                    return pick;
                }
            }

            return closest;
        }
    }

    private static List<BlockPos> breakSpots(Minecraft client, LocalPlayer player, BlockPos bush, double eyeHeight) {
        List<BlockPos> spots = new ArrayList<>();
        if (EtherwarpPrediction.canLand(client.level, bush) && canBreakFrom(client, player, bush, bush, eyeHeight)) {
            spots.add(bush);
        }

        List<BlockPos> around = new ArrayList<>();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -4; dy <= 2; dy++) {
                    BlockPos stand = bush.offset(dx, dy, dz);
                    if (!stand.equals(bush) && EtherwarpPrediction.canLand(client.level, stand) && canBreakFrom(client, player, stand, bush, eyeHeight)) {
                        around.add(stand);
                    }
                }
            }
        }

        Vec3 center = Vec3.atCenterOf(bush);
        around.sort(Comparator.comparingDouble(standx -> EtherPlan.eyeOn(standx, eyeHeight).distanceToSqr(center)));
        spots.addAll(around);
        return spots;
    }

    private static boolean canBreakFrom(Minecraft client, LocalPlayer player, BlockPos stand, BlockPos bush, double eyeHeight) {
        Vec3 eye = EtherPlan.eyeOn(stand, eyeHeight);
        double range = player.blockInteractionRange() - 0.1;
        Vec3 center = Vec3.atCenterOf(bush);
        Vec3 closest = new Vec3(
            Mth.clamp(eye.x, (double)bush.getX(), bush.getX() + 1.0),
            Mth.clamp(eye.y, (double)bush.getY(), bush.getY() + 1.0),
            Mth.clamp(eye.z, (double)bush.getZ(), bush.getZ() + 1.0)
        );
        if (eye.distanceTo(closest) > range) {
            return false;
        } else {
            for (Vec3 point : new Vec3[]{closest.lerp(center, 0.1), center}) {
                if (!(eye.distanceTo(point) > range)) {
                    BlockHitResult hit = client.level
                        .clip(new ClipContext(eye, point.add(point.subtract(eye).normalize().scale(0.5)), Block.OUTLINE, Fluid.NONE, CollisionContext.empty()));
                    if (hit.getType() == Type.BLOCK && bush.equals(hit.getBlockPos())) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    private static double reach(LocalPlayer var0) {
        return var0.blockInteractionRange();
    }

    private static Map<BlockPos, Vec3> inReach(Minecraft client, LocalPlayer player) {
        Map<BlockPos, Vec3> visible = new LinkedHashMap<>();

        for (BlockPos candidate : bushesSeen) {
            if (!skip.containsKey(candidate.asLong())
                && player.isWithinBlockInteractionRange(candidate, 0.0)
                && client.level.getBlockState(candidate).is(Blocks.FLOWERING_AZALEA)) {
                Vec3 hit = interactionPoint(client, player, candidate);
                if (hit != null) {
                    visible.put(candidate, hit);
                }
            }
        }

        return visible;
    }

    private static void updateBushCount(Minecraft client) {
        if (!attackedBushes.isEmpty()) {
            if (client.level != null && level == client.level) {
                long now = System.currentTimeMillis();
                attackedBushes.entrySet().removeIf(entry -> {
                    BlockPos hit = entry.getKey();
                    if (!client.level.hasChunk(hit.getX() >> 4, hit.getZ() >> 4)) {
                        return true;
                    } else if (!client.level.getBlockState(hit).is(Blocks.FLOWERING_AZALEA)) {
                        bushes++;
                        skip.put(hit.asLong(), now + 5000L);
                        return true;
                    } else {
                        return now - entry.getValue() > 1500L;
                    }
                });
            } else {
                attackedBushes.clear();
            }
        }
    }

    private static void breakBushes(Minecraft var0, LocalPlayer var1) {
        scan(var0, var1, cfg().useRoute);
        Map<BlockPos, Vec3> var2 = inReach(var0, var1);
        if (bush != null && !var0.level.getBlockState(bush).is(Blocks.FLOWERING_AZALEA)) {
            bush = null;
        }

        if (bush == null || !var2.containsKey(bush)) {
            bush = null;
            float var3 = Float.MAX_VALUE;

            for (BlockPos var5 : var2.keySet()) {
                Vec3 var6 = var2.get(var5);
                float[] var7 = Rotator.anglesTo(var1.getEyePosition(), var6);
                float var8 = Math.abs(Mth.wrapDegrees(var7[0] - SilentAim.yaw(var1))) + Math.abs(var7[1] - SilentAim.pitch(var1));
                if (var8 < var3) {
                    var3 = var8;
                    bush = var5;
                }
            }

            targetAt = System.currentTimeMillis();
        }

        if (bush == null) {
            attack(var0, false);
            if (cfg().useRoute) {
                Routes.Travel.begin();
                go(Hunter.Phase.ROUTE);
            } else {
                go(Hunter.Phase.FIND);
            }
        } else if (System.currentTimeMillis() - targetAt > 1500L) {
            attack(var0, false);
            skip.put(bush.asLong(), System.currentTimeMillis() + 5000L);
            bush = null;
        } else {
            Vec3 var9 = var2.get(bush);
            if (var9 == null) {
                bush = null;
            } else {
                float[] var10 = Rotator.anglesTo(var1.getEyePosition(), var9);
                look(var1, var10[0], var10[1]);
                boolean var11 = crosshairCanHit(var0, var1, bush);
                attack(var0, false);
                status = "Breaking bushes (" + var2.size() + " in reach)";
                if (var11 && takeActionTick()) {
                    hitNow(var0, var1);
                    long now = System.currentTimeMillis();
                    attackedBushes.put(bush, now);
                    skip.put(bush.asLong(), now + 1500L);
                    attack(var0, false);
                    bush = null;
                    hitThisTick = true;
                }
            }
        }
    }

    private static void hitNow(Minecraft client, LocalPlayer player) {
        if (client.gameMode != null && SilentAim.blockHit(client, player) instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
            Log.log("hunt", "HIT %s", Log.p(hit.getBlockPos()));
            client.gameMode.startDestroyBlock(hit.getBlockPos(), hit.getDirection());
            player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        } else {
            PlayerActions.attack(client);
        }
    }

    private static void route(Minecraft var0, LocalPlayer var1) {
        ModConfig.Route var2 = Routes.HUNTING.current();
        if (var2 != null && !var2.steps.isEmpty()) {
            routeAt = routeAt % var2.steps.size();
            ModConfig.RouteStep var3 = var2.steps.get(routeAt);
            if (var3.type.equals("warp") && Routes.Travel.canPauseForHarvest()) {
                scan(var0, var1, true);
                if (!inReach(var0, var1).isEmpty()) {
                    Routes.Travel.end(var0);
                    go(Hunter.Phase.BREAK);
                    return;
                }
            }

            Routes.Travel.Result var4 = Routes.Travel.go(var0, var1, var3, routeAt + 1, true);
            status = Routes.Travel.status;
            if (var4 != Routes.Travel.Result.GOING) {
                if (var4 != Routes.Travel.Result.DONE || !var3.type.equals("warp")) {
                    Routes.Travel.end(var0);
                }

                if (var4 == Routes.Travel.Result.FAILED) {
                    say(var0, ChatFormatting.YELLOW, Routes.Travel.status + " Skipping it.");
                }

                routeAt = (routeAt + 1) % var2.steps.size();
                scanAt = -100;
                go(Hunter.Phase.BREAK);
            }
        } else {
            stop(var0, "The route is gone.");
        }
    }

    private static boolean pickLocalWorm(Minecraft client, LocalPlayer player) {
        double radius = player.blockInteractionRange() + 5.0 + Math.sqrt(3.0);
        ArrayList<Entity> nearby = new ArrayList<>(
            client.level
                .getEntities(
                    player,
                    player.getBoundingBox().inflate(radius),
                    mob -> mob instanceof ItemDisplay && mob.getY() >= 80.0 && (wide || mob.distanceTo(player) <= cfg().range)
                )
        );
        nearby.sort(Comparator.comparingDouble(player::distanceToSqr));

        for (Entity candidate : nearby) {
            BlockPos marker = BlockPos.containing(candidate.position());
            if (!done.contains(marker.asLong()) && !skip.containsKey(marker.asLong())) {
                BlockPos ground = mudwormLanding(client, marker);
                if (ground != null) {
                    Vec3 hit = interactionPoint(client, player, ground);
                    if (hit != null) {
                        Hunter.Ether.end(client, true);
                        selectWorm(candidate, ground, hit);
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static void warp(Minecraft var0, LocalPlayer var1) {
        if (!Hunter.Ether.inFlight()) {
            if (cfg().mode == 1 && !inReach(var0, var1).isEmpty()) {
                Hunter.Ether.end(var0);
                go(Hunter.Phase.BREAK);
                return;
            }

            if (cfg().mode == 0 && worm == null && pickLocalWorm(var0, var1)) {
                return;
            }
        }

        if (cfg().mode == 0 && worm != null && worm.isRemoved()) {
            Hunter.Ether.end(var0);
            go(Hunter.Phase.FIND);
        } else {
            Hunter.Ether.Result var2 = Hunter.Ether.tick(var0, var1, etherSlot(var1), true);
            if (var2 == Hunter.Ether.Result.GOING) {
                if (System.currentTimeMillis() - targetAt <= cfg().timeoutSec * 1000L) {
                    return;
                }

                var2 = Hunter.Ether.Result.FAILED;
            }

            Hunter.Ether.end(var0, var2 == Hunter.Ether.Result.DONE && cfg().mode == 0 && worm != null);
            if (var2 == Hunter.Ether.Result.NO_MANA) {
                go(Hunter.Phase.FIND);
            } else if (var2 == Hunter.Ether.Result.FAILED) {
                if (goal != null) {
                    skip.put(BlockPos.containing(goal).asLong(), System.currentTimeMillis() + 10000L);
                }

                if (++noWay >= 3) {
                    noWay = 0;
                    Log.log("hunt", "stuck at %s: no route to anything 3 times running", Log.p(var1.position()));
                    if (cfg().rewarp != 0) {
                        say(var0, ChatFormatting.YELLOW, "Stuck somewhere it can't warp out of: rewarping.");
                        rewarpStep = 0;
                        go(Hunter.Phase.REWARP);
                    } else {
                        stop(var0, "Stuck somewhere it can't warp out of (turn on Rewarp in the Hunting tab to get out automatically).");
                    }
                } else {
                    go(Hunter.Phase.FIND);
                }
            } else {
                noWay = 0;
                lastWarpAt = System.currentTimeMillis();
                if (cfg().mode == 0) {
                    go(worm != null ? Hunter.Phase.CLICK : Hunter.Phase.FIND);
                } else {
                    go(Hunter.Phase.BREAK);
                }
            }
        }
    }

    private static net.minecraft.world.level.Level hubFrom;
    private static int hubTries;

    private static void rewarp(Minecraft var0, LocalPlayer var1) {
        String var2 = cfg().rewarp == 2 ? "torrhus" : "galatea";
        switch (rewarpStep) {
            case 0:
                status = "Out of mana: going to the hub";
                Failsafes.expectMove(15000L);
                var0.getConnection().sendCommand("warp hub");
                hubFrom = var0.level;
                hubTries = 1;
                rewarpStep = 1;
                ticks = 0;
                break;
            case 1:
                if (var0.level == hubFrom) {
                    status = "Out of mana: going to the hub";
                    if (ticks >= 60 && hubTries < 5) { // warp cooldown ate it: send it again
                        Failsafes.expectMove(15000L);
                        var0.getConnection().sendCommand("warp hub");
                        hubTries++;
                        ticks = 0;
                    } else if (hubTries >= 5 && ticks >= 60) {
                        stop(var0, "/warp hub didn't move you.");
                    }
                    return;
                }
                if (hubFrom != null) {
                    hubFrom = null;
                    ticks = 0;
                }
                status = "Waiting at the hub";
                if (ticks < 100) {
                    return;
                }

                Failsafes.expectMove(15000L);
                var0.getConnection().sendCommand("warp " + var2);
                lastWarpAt = System.currentTimeMillis();
                rewarpStep = 2;
                ticks = 0;
                break;
            default:
                status = "Warping back to " + var2;
                if (var0.level != level) {
                    level = var0.level;
                    ticks = 0;
                }

                if (ticks < 60) {
                    return;
                }

                if (ticks > 600) {
                    stop(var0, "the warp back didn't work.");
                    return;
                }

                done.clear();
                skip.clear();
                idle = 0;
                go(Hunter.Phase.FIND);
        }
    }

    public static int etherSlot(LocalPlayer var0) {
        int var1 = -1;

        for (int var2 = 0; var2 < 9; var2++) {
            String var3 = InventoryHelper.name(var0.getInventory().getItem(var2));
            if (var3.contains("Aspect of the Void")) {
                return var2;
            }

            if (var3.contains("Aspect of the End") && var1 < 0) {
                var1 = var2;
            }
        }

        return var1;
    }

    private static void attack(Minecraft var0, boolean var1) {
        if (var1 != attackHeld) {
            var0.options.keyAttack.setDown(var1);
            attackHeld = var1;
        }
    }

    private static void autoReel(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (ModConfig.get().katch.autoReel
            && var1 != null
            && var0.level != null
            && var0.gui.screen() == null
            && !Catcher.running()
            && AltarMacroClient.config().moduleOn("HUNTING")) {
            boolean var2 = InventoryHelper.name(var1.getMainHandItem()).contains("Lasso");
            boolean var3 = var2 && Catcher.reelSign(var0, var1.position(), 12.0) != null;
            if (var3 && !reeled) {
                PlayerActions.useHeldItem(var0, var1);
            }

            reeled = var3;
        }
    }

    public static void draw() {
        Minecraft client = Minecraft.getInstance();
        if (running && client.player != null && client.level != null && client.level == level) {
            if (phase == Hunter.Phase.WARP && Hunter.Ether.to != null) {
                drawWarpPlan(client.player.position(), Hunter.Ether.plan, Hunter.Ether.hop);
                if (Hunter.Ether.plan == null || Hunter.Ether.plan.isEmpty()) {
                    Gizmos.cuboid(Hunter.Ether.to, GizmoStyle.stroke(-11347457, 1.5F)).setAlwaysOnTop();
                }
            } else if (phase == Hunter.Phase.ROUTE) {
                Routes.Travel.drawHuntingPlan(client.player.position());
            }

            if (cfg().mode == 0
                && (phase == Hunter.Phase.WARP || phase == Hunter.Phase.CLICK)
                && worm != null
                && !worm.isRemoved()
                && worm.level() == client.level) {
                Vec3 spot = worm.position();
                drawTarget("Mudworm", new AABB(spot.x - 0.35, spot.y - 0.15, spot.z - 0.35, spot.x + 0.35, spot.y + 0.55, spot.z + 0.35), -26542);
            } else if (cfg().mode == 1
                && (phase == Hunter.Phase.WARP || phase == Hunter.Phase.BREAK)
                && bush != null
                && client.level.getBlockState(bush).is(Blocks.FLOWERING_AZALEA)) {
                drawTarget("Lushlilac", new AABB(bush).inflate(0.025), -1210118);
            }
        }
    }

    private static void drawTarget(String name, AABB box, int color) {
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, 2.5F, color & 16777215 | 805306368)).setAlwaysOnTop();
        Vec3 center = box.getCenter();
        Gizmos.billboardText(name, new Vec3(center.x, box.maxY + 0.25, center.z), Style.forColorAndCentered(color).withScale(0.65F)).setAlwaysOnTop();
    }

    public static void drawWarpPlan(Vec3 feet, List<BlockPos> hops, BlockPos activeHop) {
        if (hops != null && !hops.isEmpty() || activeHop != null) {
            List<BlockPos> path = hops != null && !hops.isEmpty() ? hops : List.of(activeHop);
            Vec3 previous = feet.add(0.0, 0.2, 0.0);

            for (int i = 0; i < path.size(); i++) {
                BlockPos block = path.get(i);
                Vec3 landing = Vec3.atBottomCenterOf(block.above()).add(0.0, 0.08, 0.0);
                Gizmos.line(previous, landing, -11347457, 2.0F).setAlwaysOnTop();
                Gizmos.point(landing, i == 0 ? -12461 : -11347457, i == 0 ? 6.0F : 4.0F).setAlwaysOnTop();
                if (i == 0) {
                    Gizmos.cuboid(block, GizmoStyle.stroke(-12461, 2.0F)).setAlwaysOnTop();
                }

                previous = landing;
            }
        }
    }

    private record BushPick(BlockPos bush, double distanceSq, BlockPos land, List<BlockPos> spots, boolean oneHop) {
    }

    public static final class Ether {
        private static BlockPos to;
        private static double radius;
        private static List<BlockPos> finishOn;
        private static List<BlockPos> plan;
        private static Map<BlockPos, float[]> planAims = Map.of();
        private static EtherPlan.Search search;
        static boolean surfaceOnly;
        private static BlockPos hop;
        private static float[] aimAt;
        private static Vec3 aimedFrom;
        private static EtherPlan.NextAim nextAim;
        private static Hunter.Ether.Flight inFlight;
        private static boolean jumpHop;
        private static boolean lifted;
        private static boolean sneaking;
        private static int t;
        private static int tries;
        private static int wait;
        private static int airT;
        private static int crouchT;
        private static int onT;
        private static int offT;
        private static final int LANDING_TIMEOUT = 16;
        private static final int MAX_TRIES = 4;

        private Ether() {
        }

        static boolean inFlight() {
            return inFlight != null;
        }

        private static void dropSearch() {
            if (search != null) {
                search.cancel();
            }

            search = null;
        }

        private static void clearAim() {
            hop = null;
            aimAt = null;
            aimedFrom = null;
            offT = 0;
            onT = 0;
            crouchT = 0;
        }

        public static void begin(BlockPos target) {
            begin(target, 0.0);
        }

        public static void begin(BlockPos target, double closeEnough) {
            begin(target, closeEnough, null);
        }

        public static void begin(BlockPos target, double closeEnough, List<BlockPos> ends) {
            Log.log("ether", "begin to %s radius %.1f%s", Log.p(target), closeEnough, ends == null ? "" : " (" + ends.size() + " spots in reach)");
            to = target;
            finishOn = ends;
            radius = closeEnough;
            plan = null;
            planAims = Map.of();
            dropSearch();
            clearAim();
            nextAim = null;
            inFlight = null;
            jumpHop = false;
            lifted = false;
            wait = 0;
            tries = 0;
            t = 0;
        }

        public static void pause(Minecraft client) {
            sneak(client, false);
            if (inFlight == null) {
                dropSearch();
                plan = null;
                clearAim();
            }
        }

        public static void end(Minecraft client) {
            end(client, false);
        }

        public static void end(Minecraft client, boolean stayCrouched) {
            if (!stayCrouched) {
                sneak(client, false);
            }

            if (jumpHop) {
                client.options.keyJump.setDown(false);
            }

            to = null;
            plan = null;
            planAims = Map.of();
            dropSearch();
            clearAim();
            nextAim = null;
            inFlight = null;
            jumpHop = false;
            lifted = false;
        }

        public static double range() {
            return Math.clamp((long)ModConfig.get().hunt.etherRange, 8, 61);
        }

        public static int hopsLeft() {
            return plan == null ? -1 : plan.size();
        }

        public static Hunter.Ether.Result tick(Minecraft client, LocalPlayer player, int slot) {
            return tick(client, player, slot, false);
        }

        private static Hunter.Ether.Result tick(Minecraft client, LocalPlayer player, int slot, boolean hunting) {
            if (to == null) {
                return Hunter.Ether.Result.FAILED;
            } else {
                boolean wormLanding = hunting && Hunter.cfg().mode == 0 && Hunter.worm != null;
                boolean arrived = wormLanding ? Hunter.onWormLanding(player, to) : landedOn(player, to, hunting);
                boolean closeEnough = radius > 0.0
                    && inFlight == null
                    && player.onGround()
                    && Vec3.atBottomCenterOf(to.above()).distanceTo(player.position()) <= radius + 0.6;
                if (arrived || closeEnough) {
                    return arrive(client, player, hunting);
                } else if (slot < 0) {
                    return Hunter.Ether.Result.FAILED;
                } else if (inFlight != null) {
                    return waitForLanding(client, player, slot, hunting);
                } else {
                    boolean changedSlot = player.getInventory().getSelectedSlot() != slot;
                    if (changedSlot) {
                        PlayerActions.selectSlot(player, slot);
                    }

                    Walker.halt();
                    sneak(client, true);
                    double eyeHeight = hunting ? EtherPlan.crouchedEyeHeight(player) : EtherPlan.eyeHeight(client);
                    boolean crouched = hunting ? EtherPlan.hasCrouchedPose(player) : player.isShiftKeyDown();
                    Vec3 eye = crouched ? player.getEyePosition() : player.position().add(0.0, eyeHeight, 0.0);
                    if (hunting && search != null && !search.startsNear(player.position(), eyeHeight)) {
                        dropSearch();
                    }

                    if (hunting
                        && hop != null
                        && (aimedFrom == null || aimedFrom.distanceToSqr(eye) > 4.0E-4 || !EtherPlan.clearUseRay(player, eye, aimAt[0], aimAt[1]))) {
                        clearAim();
                    }

                    float[] directAim = null;
                    if (hunting
                        && (plan == null || plan.isEmpty())
                        && search == null
                        && EtherwarpPrediction.canLand(client.level, to)
                        && !Hunter.warpTips(client, player.position(), to, range()).blocked().contains(to)) {
                        directAim = EtherPlan.quickAim(client.level, player, eye, to, range());
                        if (directAim != null) {
                            plan = new ArrayList<>(List.of(to));
                        }
                    }

                    if (plan == null || plan.isEmpty()) {
                        Hunter.Ether.Result planned = planRoute(client, player, hunting, eyeHeight);
                        if (planned != null) {
                            return planned;
                        }
                    }

                    if (hop == null) {
                        Hunter.Ether.Result aimed = aimNextHop(client, player, hunting, eye, directAim);
                        if (aimed != null) {
                            return aimed;
                        }
                    }

                    Hunter.lookNow(player, aimAt[0], aimAt[1]);
                    crouchT = crouched ? crouchT + 1 : 0;
                    float yaw = SilentAim.yaw(player);
                    float pitch = SilentAim.pitch(player);
                    boolean onTarget = hunting
                        ? hop.equals(EtherPlan.predict(client.level, eye, yaw, pitch, range())) && EtherPlan.clearUseRay(player, eye, yaw, pitch)
                        : crosshairOn(client, player, hop);
                    onT = onTarget ? onT + 1 : 0;
                    if (jumpHop) {
                        return jumpClick(client, player, hunting, onTarget);
                    } else {
                        offT = !onTarget && !Rotator.busy() ? offT + 1 : 0;
                        if (offT > 8) {
                            Log.log("ether", "aim missed hop %s (crosshair: %s), re-aiming", Log.p(hop), Log.hit(client));
                            if (hunting) {
                                Hunter.rememberWarp(client, player.position(), hop, range(), false);
                            }

                            if (++tries >= 4) {
                                Log.log("ether", "gave up on %s: the crosshair keeps landing on something else", Log.p(hop));
                                return Hunter.Ether.Result.FAILED;
                            } else {
                                plan = null;
                                clearAim();
                                return Hunter.Ether.Result.GOING;
                            }
                        } else {
                            boolean ready = hunting
                                ? !changedSlot && crouchT >= 1 && onT >= 1 && Hunter.takeActionTick()
                                : crouchT >= sneakWait() && onT >= (!Rotator.blatant() && Rotator.busy() ? 2 : 1);
                            if (ready) {
                                click(client, player, hunting, "");
                            }

                            return Hunter.Ether.Result.GOING;
                        }
                    }
                }
            }
        }

        private static Hunter.Ether.Result planRoute(Minecraft client, LocalPlayer player, boolean hunting, double eyeHeight) {
            if (search == null) {
                search = new EtherPlan.Search(
                    client.level,
                    player,
                    player.position().add(0.0, lifted ? lift(player) : 0.0, 0.0),
                    to,
                    range(),
                    !hunting && player.isShiftKeyDown() ? player.getEyeHeight() : eyeHeight,
                    radius
                );
                if (hunting) {
                    search.withEtherwarpPrediction();
                    if (finishOn != null) {
                        search.withEnds(finishOn);
                    }

                    search.landingTips = Hunter.warpTips(client, player.position(), to, range());
                }

                if (surfaceOnly) {
                    search.surface();
                }
            }

            if (!search.poll()) {
                if (hunting) {
                    Hunter.status = "Planning etherwarp route";
                }

                return Hunter.Ether.Result.GOING;
            } else {
                plan = search.result();
                planAims = search.aims();
                String planStats = search.stats();
                if (!hunting && plan == null && !lifted && player.onGround()) {
                    lifted = true;
                    search = null;
                    return Hunter.Ether.Result.GOING;
                } else {
                    if (plan == null) {
                        List<BlockPos> partial = search.partial();
                        Vec3 target = Vec3.atCenterOf(to);
                        if (partial != null
                            && !partial.isEmpty()
                            && Vec3.atCenterOf(partial.get(partial.size() - 1)).distanceTo(target) < player.position().distanceTo(target) - 8.0) {
                            plan = partial;
                        }
                    }

                    search = null;
                    lifted = false;
                    if (plan != null && !plan.isEmpty()) {
                        if (hunting) {
                            Hunter.status = "Etherwarping (" + plan.size() + " planned hops)";
                        }

                        Log.log(
                            "ether",
                            "plan from %s to %s: %s (%s)",
                            Log.p(player.position()),
                            Log.p(to),
                            plan.size() + " hops " + plan.stream().map(Log::p).toList(),
                            planStats
                        );
                        return null;
                    } else {
                        Log.log("ether", "no way to %s from %s: giving up on it", Log.p(to), Log.p(player.position()));
                        return Hunter.Ether.Result.FAILED;
                    }
                }
            }
        }

        private static Hunter.Ether.Result aimNextHop(Minecraft client, LocalPlayer player, boolean hunting, Vec3 eye, float[] directAim) {
            hop = plan.get(0);
            aimedFrom = eye;
            jumpHop = false;
            airT = 0;
            boolean reuse = nextAim != null
                && nextAim.block().equals(hop)
                && (
                    hunting
                        ? nextAim.valid(client.level, player, eye, hop, range())
                        : hop.equals(EtherPlan.cast(client.level, player, eye, nextAim.angles()[0], nextAim.angles()[1], range()))
                );
            float[] planned = planAims == null ? null : planAims.get(hop);
            if (reuse) {
                aimAt = nextAim.angles();
            } else if (!hunting && planned != null && hop.equals(EtherPlan.cast(client.level, player, eye, planned[0], planned[1], range()))) {
                aimAt = planned;
            } else if (!hunting) {
                aimAt = EtherPlan.aim(client.level, player, eye, hop, range());
            } else if (!EtherwarpPrediction.canLand(client.level, hop)) {
                aimAt = null;
            } else if (directAim != null) {
                aimAt = directAim;
            } else {
                aimAt = EtherPlan.quickAim(client.level, player, eye, hop, range());
            }

            nextAim = null;
            if (!hunting && aimAt == null && player.onGround()) {
                aimAt = EtherPlan.aim(client.level, player, eye.add(0.0, lift(player), 0.0), hop, range());
                jumpHop = aimAt != null;
            }

            Log.log(
                "ether",
                "hop %s aim %s%s",
                Log.p(hop),
                aimAt == null ? "NONE" : String.format(Locale.ROOT, "%.1f/%.1f", aimAt[0], aimAt[1]),
                jumpHop ? " (jump)" : ""
            );
            if (aimAt != null) {
                return null;
            } else {
                if (hunting) {
                    Hunter.rememberWarp(client, player.position(), hop, range(), false);
                }

                plan = null;
                hop = null;
                return ++tries >= 4 ? Hunter.Ether.Result.FAILED : Hunter.Ether.Result.GOING;
            }
        }

        private static Hunter.Ether.Result jumpClick(Minecraft client, LocalPlayer player, boolean hunting, boolean onTarget) {
            if (!player.onGround()) {
                client.options.keyJump.setDown(false);
                airT++;
                if (onTarget && player.getDeltaMovement().y < 0.12 && (!hunting || Hunter.takeActionTick())) {
                    click(client, player, hunting, " (jump)");
                }

                return Hunter.Ether.Result.GOING;
            } else if (airT > 3) {
                client.options.keyJump.setDown(false);
                jumpHop = false;
                clearAim();
                return ++tries >= 4 ? Hunter.Ether.Result.FAILED : Hunter.Ether.Result.GOING;
            } else {
                client.options.keyJump.setDown(crouchT >= sneakWait() && (Rotator.blatant() || Rotator.near(2.0F)));
                airT = 0;
                return Hunter.Ether.Result.GOING;
            }
        }

        private static void click(Minecraft client, LocalPlayer player, boolean hunting, String how) {
            Log.log("ether", "CLICK%s to %s from %s crosshair %s", how, Log.p(hop), Log.p(player.position()), Log.hit(client));
            SilentAim.useItem(client, player);
            if (hunting) {
                Hunter.attemptedWarps++;
            }

            inFlight = new Hunter.Ether.Flight(hop, player.position());
            t = 0;
            if (plan != null && !plan.isEmpty() && plan.get(0).equals(hop)) {
                plan.remove(0);
            } else {
                plan = null;
            }

            nextAim = plan != null && !plan.isEmpty()
                ? EtherPlan.NextAim.from(
                    client.level, EtherPlan.eyeOn(hop, landingEyeHeight(client, player, hunting)), plan.get(0), range(), planAims.get(plan.get(0)), hunting
                )
                : null;
        }

        private static Hunter.Ether.Result waitForLanding(Minecraft client, LocalPlayer player, int slot, boolean hunting) {
            Vec3 feet = player.position();
            if (landedOn(player, inFlight.hop(), hunting)) {
                Log.log("ether", "landed %s after %d ticks", Log.p(feet), t);
                settle(client, true, true, hunting);
                if (hunting) {
                    if (Hunter.cfg().mode == 0 && Hunter.worm == null && Hunter.pickLocalWorm(client, player)) {
                        return Hunter.Ether.Result.GOING;
                    }

                    if (Hunter.cfg().mode == 1 && !Hunter.inReach(client, player).isEmpty()) {
                        return Hunter.Ether.Result.DONE;
                    }
                }

                return tick(client, player, slot, hunting);
            } else if (feet.distanceTo(inFlight.from()) > 3.0 && player.onGround()) {
                Log.log("ether", "landed %s, not on hop %s: replanning", Log.p(feet), Log.p(inFlight.hop()));
                settle(client, false, true, hunting);
                plan = null;
                return tick(client, player, slot, hunting);
            } else if (System.currentTimeMillis() - Hunter.noManaAt < 2000L) {
                Log.log("ether", "NO MANA");
                settle(client, false, false, hunting);
                plan = null;
                return Hunter.Ether.Result.NO_MANA;
            } else if (++t > 16) {
                BlockPos dud = inFlight.hop();
                Log.log(
                    "ether",
                    "click did nothing (still at %s, try %d, %.1f blocks away): %s / above %s / %s; not using that spot again",
                    Log.p(feet),
                    tries + 1,
                    Vec3.atCenterOf(dud).distanceTo(player.getEyePosition()),
                    client.level.getBlockState(dud).getBlock().getName().getString(),
                    client.level.getBlockState(dud.above()).getBlock().getName().getString(),
                    client.level.getBlockState(dud.above(2)).getBlock().getName().getString()
                );
                settle(client, false, true, hunting);
                plan = null;
                return ++tries >= 4 ? Hunter.Ether.Result.FAILED : Hunter.Ether.Result.GOING;
            } else {
                return Hunter.Ether.Result.GOING;
            }
        }

        private static Hunter.Ether.Result arrive(Minecraft client, LocalPlayer player, boolean hunting) {
            if (inFlight != null) {
                settle(client, landedOn(player, inFlight.hop(), hunting), hunting, hunting);
            }

            if (wait == 0) {
                Log.log("ether", "arrived at %s (target %s)", Log.p(player.position()), Log.p(to));
            }

            return !hunting && ++wait <= 1 ? Hunter.Ether.Result.GOING : Hunter.Ether.Result.DONE;
        }

        private static void settle(Minecraft client, boolean landed, boolean learn, boolean hunting) {
            Hunter.Ether.Flight flight = inFlight;
            inFlight = null;
            clearAim();
            t = 0;
            if (!landed) {
                nextAim = null;
            }

            if (flight != null) {
                if (!hunting) {
                    if (!landed && learn) {
                        EtherPlan.dead(flight.hop());
                    }
                } else {
                    if (landed) {
                        Hunter.confirmedWarps++;
                    } else {
                        Hunter.failedWarps++;
                    }

                    if (learn) {
                        Hunter.rememberWarp(client, flight.from(), flight.hop(), range(), landed);
                    }
                }
            }
        }

        private static boolean landedOn(LocalPlayer player, BlockPos block, boolean hunting) {
            return hunting ? onWarpLanding(player.position(), block) : standingOn(player, block);
        }

        private static double landingEyeHeight(Minecraft client, LocalPlayer player, boolean hunting) {
            if (hunting) {
                return EtherPlan.crouchedEyeHeight(player);
            } else {
                return player.isShiftKeyDown() ? player.getEyeHeight() : EtherPlan.eyeHeight(client);
            }
        }

        public static int sneakWait() {
            return Math.clamp((long)ModConfig.get().rotation.sneakTicks, 1, 20);
        }

        static double lift(LocalPlayer player) {
            return Math.clamp(Jump.height(player) - 0.15, 0.5, 1.6);
        }

        private static void sneak(Minecraft client, boolean down) {
            if (!down && Hunter.keepCrouched(client)) {
                if (sneaking) {
                    Hunter.holdsCrouch = true;
                }

                sneaking = false;
            } else {
                if (down || sneaking) {
                    PlayerActions.sneak(client, down);
                    sneaking = down;
                }
            }
        }

        public static boolean onWarpLanding(Vec3 feet, BlockPos block) {
            if (block != null && Mth.floor(feet.x) == block.getX() && Mth.floor(feet.z) == block.getZ()) {
                double height = feet.y - block.getY();
                return height >= 0.45 && height <= 2.2;
            } else {
                return false;
            }
        }

        static boolean standingOn(LocalPlayer player, BlockPos block) {
            Vec3 top = Vec3.atBottomCenterOf(block.above());
            return Math.hypot(player.getX() - top.x, player.getZ() - top.z) < 0.7 && Math.abs(player.getY() - top.y) < 1.2;
        }

        private static boolean crosshairOn(Minecraft client, LocalPlayer player, BlockPos block) {
            if (client.hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.getBlockPos().equals(block)) {
                return false;
            } else {
                Vec3 eye = player.isShiftKeyDown() ? player.getEyePosition() : player.position().add(0.0, EtherPlan.eyeHeight(client), 0.0);
                return block.equals(EtherPlan.cast(client.level, player, eye, player.getYRot(), player.getXRot(), range()));
            }
        }

        public static boolean landing(Minecraft client, BlockPos block) {
            BlockState state = client.level.getBlockState(block);
            return !state.getCollisionShape(client.level, block).isEmpty()
                && state.getFluidState().isEmpty()
                && client.level.getBlockState(block.above()).getCollisionShape(client.level, block.above()).isEmpty()
                && client.level.getBlockState(block.above(2)).getCollisionShape(client.level, block.above(2)).isEmpty();
        }

        public static BlockPos ground(Minecraft client, BlockPos start, int reach) {
            for (int dy = 0; dy >= -5; dy--) {
                if (landing(client, start.offset(0, dy, 0))) {
                    return start.offset(0, dy, 0);
                }
            }

            return near(client, start, reach, 99.0);
        }

        static BlockPos near(Minecraft client, BlockPos around, int reach, double maxDistance) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            Vec3 center = Vec3.atCenterOf(around);

            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    for (int dy = -reach; dy <= 2; dy++) {
                        BlockPos stand = around.offset(dx, dy, dz);
                        if (landing(client, stand)) {
                            double distance = Vec3.atBottomCenterOf(stand.above()).add(0.0, 1.6, 0.0).distanceTo(center);
                            if (distance <= maxDistance && distance < bestDistance) {
                                bestDistance = distance;
                                best = stand;
                            }
                        }
                    }
                }
            }

            return best;
        }

        private record Flight(BlockPos hop, Vec3 from) {
        }

        public static enum Result {
            GOING,
            DONE,
            FAILED,
            NO_MANA;
        }
    }

    private static enum Phase {
        FIND,
        WARP,
        CLICK,
        BREAK,
        ROUTE,
        REWARP;
    }
}
