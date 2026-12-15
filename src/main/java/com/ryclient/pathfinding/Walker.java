package com.ryclient.pathfinding;

import com.ryclient.core.UserInput;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.Jump;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.rotation.Rotator;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Walking: follows a path from PathSearch/PathSmoother, pressing the movement keys. */
public final class Walker {
    static final int MAX_NODES = 14000;
    static final int MAX_RANGE = 160;
    static List<BlockPos> path;
    static int idx;
    static Vec3 goal;
    static double within;
    static Vec3 lastPos;
    static int stuck;
    static int repaths;
    static int sinceRepath;
    static boolean pressing;
    static boolean fwd;
    static boolean back;
    static boolean left;
    static boolean right;
    static boolean jump;
    static boolean sprint;
    public static boolean partial;
    static double lastSearchMs;
    static int lastSearchNodes;
    static int searches;
    static int[] corners;
    static List<Vec3> route;
    static double[] cum;
    static double routeS;
    static boolean[] gapSeg;
    static double groundY;
    static final Set<BlockPos> avoid = new HashSet<>();
    static int progIdx = -1;
    static int progTicks;
    static int retries;
    static int wallTicks;
    static double progBest;
    static float lookYaw = Float.NaN;
    static float lookPitch;
    static float mvYaw = Float.NaN;
    static boolean tight;
    static double STEP = 0.6;
    static double maxUp = 1.25;
    static double maxDrop = 3.05;
    static double jumpH = 1.25;
    static Vec3 airTo;
    static boolean watching;
    static boolean steep;
    static boolean farWatch;
    static float levelTo = Float.NaN;
    static Vec3 failGoal;
    static Vec3 failFrom;
    static long failAt;
    static BlockPos bank;
    static int bankTicks;
    static int aotvCool;
    static int aotvBack = -1;
    static int aotvHeld;
    static int resync;
    static final double JUMP_COST = 2.5;
    static final int[][] STRAIGHT = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    static final double BODY = 1.8;
    static final double HALF_W = 0.28;
    static final double MARGIN = 0.6;
    static final double SQUEEZE = 0.281;

    private Walker() {
    }

    public static List<BlockPos> path() {
        return path == null ? null : Collections.unmodifiableList(path);
    }

    public static int pathIndex() {
        return idx;
    }

    public static boolean partialPath() {
        return partial;
    }

    public static double lastSearchMs() {
        return lastSearchMs;
    }

    public static int lastSearchNodes() {
        return lastSearchNodes;
    }

    public static int searches() {
        return searches;
    }

    public static int retries() {
        return retries;
    }

    static boolean high() {
        return jumpH > 1.6;
    }

    static void tune(LocalPlayer var0) {
        tune(Jump.height(var0), var0.maxUpStep());
        // (the speed attribute has the 30% for sprinting in it while sprinting)
        double speed = var0.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) / (var0.isSprinting() ? 1.3 : 1.0);
        PathSearch.pace(Jump.speed(var0), Jump.gravity(var0), Math.clamp(speed * 1.3 * 2.16, 0.1, 1.5));
        maxDrop = Math.max(maxDrop, Math.clamp((long)ModConfig.get().rotation.fallHeight, 3, 20) + 0.05);
    }

    static void tune(double var0, double var2) {
        jumpH = var0;
        STEP = Math.clamp(var2, 0.5, 1.2);
        maxUp = var0 < 1.45 ? Math.min(1.25, var0 - 0.002) : Math.min(10.0, var0 - 0.15);
        maxDrop = Math.max(3.05, Math.min(10.0, var0));
    }

    public static Walker.Status walkTo(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Entity var5) {
        remember(var2, var3, var5, null);
        return walk(var0, var1, var2, var3, var5, null);
    }

    public static Walker.Status walkLooking(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Vec3 var5) {
        remember(var2, var3, null, var5);
        return walk(var0, var1, var2, var3, null, var5);
    }

    // the last walk a macro asked for, so it can carry on smoothly while something else (the nuker) owns the tick
    private static Vec3 lastGoal;
    private static double lastRange;
    private static Entity lastTrack;
    private static Vec3 lastLook;
    private static long lastAsked;

    private static void remember(Vec3 goal, double range, Entity track, Vec3 look) {
        lastGoal = goal;
        lastRange = range;
        lastTrack = track;
        lastLook = look;
        lastAsked = System.currentTimeMillis();
    }

    /**
     * Keep going on the walk last asked for (within the last 2 s) without the macro asking again: keys stay held
     * instead of being let go and pressed again. False if there's no such walk or it has arrived.
     */
    public static boolean keepWalking(Minecraft mc, LocalPlayer p) {
        if (lastGoal == null || System.currentTimeMillis() - lastAsked > 2000L) {
            return false;
        }
        Walker.Status st = walk(mc, p, lastGoal, lastRange, lastTrack, lastLook);
        if (st == Walker.Status.WALKING) {
            return true;
        }
        lastGoal = null;
        return false;
    }

    public static boolean watching() {
        return watching;
    }

    public static void level(float var0) {
        levelTo = var0;
    }

    /**
     * Letting go of the keys now, would the player's slide end on the spot? Ground slide keeps about 0.546 of the
     * speed each tick, so it carries on for about speed / 0.454 blocks along the way it's moving.
     */
    static boolean coastsInto(LocalPlayer p, Vec3 goal, double range) {
        Vec3 v = p.getDeltaMovement();
        double sp = Math.hypot(v.x, v.z);
        if (sp < 0.05) {
            return false;
        }
        double slide = sp / 0.454;
        double gx = goal.x - p.getX();
        double gz = goal.z - p.getZ();
        double along = (gx * v.x + gz * v.z) / sp;
        double side = Math.abs(gx * v.z - gz * v.x) / sp;
        // heading at it (off to the side by no more than the range) and the slide reaches it: let go now
        return along > 0.0 && side <= range + 0.2 && slide >= along - range;
    }

    // --- standing still while there's a path to walk -------------------------------------------------------------
    /** Where it has been standing, and for how many ticks (whatever the reason, keys held or not). */
    private static Vec3 stillFrom;
    private static int still;
    private static long stillAt;
    /** A step aside to get off whatever it's caught on: where to, and for how many more ticks. */
    private static Vec3 asideTo;
    private static int asideTicks;
    private static int asideTurn;

    /** Counts the ticks spent on one spot. Half a block away, or up or down, starts over. */
    private static void countStill(LocalPlayer p) {
        long now = System.currentTimeMillis();
        Vec3 at = p.position();
        boolean moved = stillFrom != null && (PathSearch.flat(at, stillFrom) > 0.5 || Math.abs(at.y - stillFrom.y) > 0.5);
        if (stillFrom == null || moved || now - stillAt > 500L) {
            if (moved && still >= 12) {
                com.ryclient.core.Log.log("walker", "unstuck after %d ticks", still);
            }
            stillFrom = at;
            still = 0;
        } else if ((p.onGround() || p.isInWater()) && aotvBack < 0) {
            still++;
        }
        stillAt = now;
    }

    private static void forgetStill() {
        stillFrom = null;
        still = 0;
        asideTo = null;
        asideTicks = 0;
    }

    /** A free spot to step to next to the player with ground under it, rather sideways than back. Null: none. */
    private static Vec3 aside(ClientLevel level, LocalPlayer p, float ahead) {
        double y = p.getY();
        int first = ++asideTurn % 2 == 0 ? 1 : -1; // the other side first next time
        for (int turn : new int[]{60, -60, 100, -100, 140, -140, 180}) {
            double a = Math.toRadians(ahead + turn * first);
            Vec3 to = new Vec3(p.getX() - Math.sin(a) * 1.1, y, p.getZ() + Math.cos(a) * 1.1);
            double floor = PathSmoother.floorNear(level, to.x, to.z, y);
            if (!Double.isNaN(floor) && Math.abs(floor - y) <= 0.6 && !AotvTravel.deep(level, to.x, to.z, y) && PathSmoother.segClear(level, p.position(), y, to)) {
                return to;
            }
        }
        return null;
    }

    /** Plans the path again from here, round the spot it's caught on. */
    private static void replan() {
        if (path != null && idx < path.size()) {
            avoid.add(path.get(idx));
        }
        stuck = 0;
        wallTicks = 0;
        progTicks = 0;
        progIdx = -1;
        path = null;
        retries++;
    }

    // --- camera while walking -------------------------------------------------------------------------------------
    // It looks at the target the whole way and the keys do the steering, whichever way that is. Only with a wall in
    // between (or the path leading well away from the target) it looks at a spot further along the path instead.
    private static int strafeTicks;
    private static float camYaw;
    private static float camPitch;
    private static long camAt;
    /** Looking along the path instead of at the target, and for how many ticks the other one would have been right. */
    private static boolean alongPath;
    private static int otherWay;
    private static Vec3 ahead;
    private static int aheadTicks;

    /** Set while a gap to jump over comes up: look that way, whatever the target. */
    private static Vec3 facing;

    static void camera(LocalPlayer p, Vec3 look) {
        long now = System.currentTimeMillis();
        boolean fresh = now - camAt > 300L || Float.isNaN(lookYaw);
        if (fresh) {
            lookYaw = p.getYRot();
            lookPitch = p.getXRot();
            camYaw = 0.0F;
            camPitch = 0.0F;
            ahead = null;
        }
        camAt = now;
        Vec3 eye = p.getEyePosition();
        Vec3 target = look != null ? look : goal == null ? null : goal.add(0.0, 1.3, 0.0);
        if (target != null) {
            boolean hidden = wallBetween(p, eye, target) || leadsAway(p.position(), target);
            if (fresh) {
                alongPath = hidden;
                otherWay = 0;
            } else if (hidden == alongPath) {
                otherWay = 0;
            } else if (++otherWay >= 15) { // for real, not just a post or a branch going past
                alongPath = hidden;
                otherWay = 0;
                ahead = null;
            }
        }
        watching = look != null && !alongPath && facing == null;
        float wantYaw = lookYaw;
        float wantPitch = lookPitch;
        if (facing != null) {
            if (PathSearch.flat(eye, facing) > 0.6) {
                wantYaw = Rotator.anglesTo(eye, facing)[0];
            }
            wantPitch = 12.0F;
        } else if (alongPath && route != null && route.size() >= 2) {
            if (ahead == null || PathSearch.flat(p.position(), ahead) < 3.0 || ++aheadTicks > 60) {
                ahead = spotAhead(p, eye);
                aheadTicks = 0;
            }
            if (PathSearch.flat(eye, ahead) > 1.5) {
                wantYaw = Rotator.anglesTo(eye, ahead)[0];
            }
            wantPitch = 8.0F;
        } else if (target != null && PathSearch.flat(eye, target) > 1.5) {
            float[] to = Rotator.anglesTo(eye, target);
            wantYaw = to[0];
            wantPitch = look != null ? Math.clamp(to[1], -60.0F, 60.0F) : Math.clamp(to[1], -20.0F, 22.0F);
        }
        levelTo = Float.NaN;
        camYaw = glide(camYaw, Rotator.wrap(wantYaw - lookYaw), 12.0F);
        camPitch = glide(camPitch, wantPitch - lookPitch, 6.0F);
        lookYaw += camYaw;
        lookPitch = Math.clamp(lookPitch + camPitch, -90.0F, 90.0F);
        Rotator.steer(lookYaw, lookPitch);
    }

    /** Next camera speed (degrees a tick) to cover what's left: picks up and slows down gently, never swings past. */
    static float glide(float speed, float left, float max) {
        if (Math.abs(left) < 1.5F && Math.abs(speed) < 0.4F) {
            return 0.0F;
        }
        return 0.6F * speed + 0.4F * Math.clamp(left * 0.127F, -max, max);
    }

    /** A wall between the eyes and the target (leaves don't count, nor what's right at the target). */
    private static boolean wallBetween(LocalPlayer p, Vec3 eye, Vec3 target) {
        net.minecraft.world.phys.BlockHitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, target,
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getLocation().distanceTo(target) > 2.5
            && !(p.level().getBlockState(hit.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock);
    }

    /** The next 6 blocks of the path go more than 100 degrees away from where the target is. */
    private static boolean leadsAway(Vec3 at, Vec3 target) {
        if (route == null || route.size() < 2 || PathSearch.flat(at, target) < 3.0) {
            return false;
        }
        Vec3 next = PathSmoother.pointAt(Math.min(cum[cum.length - 1], routeS + 6.0));
        return PathSearch.flat(at, next) > 2.0
            && Math.abs(Rotator.wrap(Rotator.anglesTo(at, next)[0] - Rotator.anglesTo(at, target)[0])) > 100.0F;
    }

    /** The furthest spot along the path, up to 14 blocks, that can be seen from here. */
    private static Vec3 spotAhead(LocalPlayer p, Vec3 eye) {
        double end = cum[cum.length - 1];
        Vec3 spot = null;
        for (double d : new double[]{14.0, 10.0, 7.0, 4.0}) {
            spot = PathSmoother.pointAt(Math.min(end, routeS + d)).add(0.0, 1.3, 0.0);
            if (!wallBetween(p, eye, spot)) {
                break;
            }
        }
        return spot;
    }

    static double levelTol(double var0) {
        return var0 < 1.0 ? 1.01 : 2.5;
    }

    static Walker.Status walk(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Entity var5, Vec3 var6) {
        watching = false;
        if (var0.level == null) {
            return Walker.Status.FAILED;
        } else {
            tune(var1);
            if (PathSearch.flat(var1.position(), var2) <= var3 && Math.abs(var1.getY() - var2.y) < levelTol(var3)) {
                halt();
                return Walker.Status.ARRIVED;
            } else if (var1.onGround() && var3 < 1.0 && Math.abs(var1.getY() - var2.y) < levelTol(var3) && coastsInto(var1, var2, var3)) {
                // close and already heading there fast enough to slide in: let go of the keys and coast to a stop on
                // the spot. Holding them until inside it carried us past (overshoot) and back
                halt();
                return Walker.Status.WALKING;
            } else if (path == null
                && failGoal != null
                && failGoal.distanceTo(var2) < 1.0
                && failFrom.distanceTo(var1.position()) < 1.0
                && System.currentTimeMillis() - failAt < 1000L) {
                halt();
                return Walker.Status.FAILED;
            } else {
                int before = still;
                countStill(var1);
                boolean tick = still > before; // each step below once, not again every tick while in the air
                if (asideTicks > 0 && asideTo != null) {
                    asideTicks--;
                    float turn = Rotator.wrap(Rotator.anglesTo(var1.position(), asideTo)[0] - var1.getYRot());
                    boolean there = PathSearch.flat(var1.position(), asideTo) < 0.25;
                    sprintKey(var0, false);
                    press(var0, !there && Math.abs(turn) < 67.5F, !there && Math.abs(turn) > 112.5F, !there && turn < -22.5F && turn > -157.5F, !there && turn > 22.5F && turn < 157.5F,
                        !there && var1.horizontalCollision && var1.onGround() && PathSmoother.headroom(var0.level, var1));
                    if (there || asideTicks == 0) {
                        asideTicks = 0;
                        asideTo = null;
                        replan();
                    }
                    return Walker.Status.WALKING;
                }
                if (tick && path != null && (still == 12 || still == 34)) {
                    com.ryclient.core.Log.log("walker", "not moving at %s (keys %s%s%s%s%s, touching a wall %s): planning again", com.ryclient.core.Log.p(var1.blockPosition()),
                        fwd ? "W" : "", left ? "A" : "", back ? "S" : "", right ? "D" : "", jump ? " jump" : "", var1.horizontalCollision);
                    replan();
                    return Walker.Status.WALKING;
                }
                if (tick && (still == 20 || still == 42)) {
                    Vec3 next = path != null && idx < path.size() ? Vec3.atBottomCenterOf(path.get(idx)) : var2;
                    asideTo = aside(var0.level, var1, Rotator.anglesTo(var1.position(), next)[0]);
                    if (asideTo != null) {
                        com.ryclient.core.Log.log("walker", "still not moving: stepping aside");
                        asideTicks = 8;
                        still++;
                        return Walker.Status.WALKING;
                    }
                }
                if (still > 70) {
                    forgetStill();
                    halt();
                    return Walker.Status.FAILED;
                }
                sinceRepath++;
                boolean var7 = goal == null || goal.distanceTo(var2) > Math.clamp(PathSearch.flat(var1.position(), var2) * 0.15, 1.5, 5.0);
                if (path == null || var7 || idx >= path.size() && sinceRepath > (partial ? 1 : 20)) {
                    if (var7) {
                        avoid.clear();
                    }

                    goal = var2;
                    within = var3;
                    long var8 = System.nanoTime();
                    path = PathSearch.find(var0.level, var1.position(), var2, var3);
                    corners = path == null ? null : PathSmoother.smooth(var0.level, var1.position(), path);
                    route = null;
                    routeS = 0.0;
                    lastSearchMs = (System.nanoTime() - var8) / 1000000.0;
                    searches++;
                    if (path != null && path.isEmpty() && partial) {
                        path = null;
                    }

                    idx = 0;
                    sinceRepath = 0;
                    if (path == null) {
                        failGoal = var2;
                        failFrom = var1.position();
                        failAt = System.currentTimeMillis();
                        halt();
                        return Walker.Status.FAILED;
                    }
                }

                if (sinceRepath > 0 && sinceRepath % 10 == 0) {
                    for (int var62 = idx; var62 < path.size() && var62 < idx + 12; var62++) {
                        if (Double.isNaN(PathSearch.floor(var0.level, path.get(var62)))
                            || var62 > idx && PathSearch.floor(var0.level, path.get(var62)) - PathSearch.floorOr(var0.level, path.get(var62 - 1)) > Math.max(maxUp, STEP) + 0.01) {
                            path = null;
                            return Walker.Status.WALKING;
                        }
                    }
                }

                if (lastPos != null && var1.position().distanceTo(lastPos) < 0.03 && pressing) {
                    stuck++;
                } else {
                    stuck = Math.max(0, stuck - 1);
                }

                lastPos = var1.position();
                if (idx < path.size()) {
                    double var63 = var1.position().distanceTo(Vec3.atBottomCenterOf(path.get(idx)));
                    if (idx == progIdx && !(var63 < progBest - 0.15)) {
                        progTicks++;
                    } else {
                        if (idx != progIdx) {
                            repaths = Math.max(0, repaths - 1);
                        }

                        progIdx = idx;
                        progBest = var63;
                        progTicks = 0;
                    }
                }

                if (var1.horizontalCollision && pressing && var1.onGround()) {
                    wallTicks++;
                } else {
                    wallTicks = Math.max(0, wallTicks - 1);
                }

                if (stuck <= 25 && progTicks <= 60 && wallTicks <= 60) {
                    ClientLevel var64 = var0.level;
                    if (AotvTravel.climbOut(var0, var1, var64)) {
                        return Walker.Status.WALKING;
                    } else if (airTo != null && !var1.onGround() && !var1.isInWater() && !var1.isInLava() && !var1.onClimbable()) {
                        AotvTravel.airborne(var0, var1, var5, var6);
                        return Walker.Status.WALKING;
                    } else {
                        airTo = null;
                        if (var1.onGround() || var1.isInWater()) {
                            groundY = var1.getY();
                        }

                        if (route == null || route.size() < 2) {
                            PathSmoother.buildRoute(var64, var1);
                        }

                        Vec3 var9 = var1.position();
                        int var10 = route.size() - 1;
                        double var11 = Double.MAX_VALUE;
                        double var13 = routeS;
                        int var15 = PathSmoother.segAt(routeS);

                        for (int var16 = var15; var16 < var10 && var16 <= var15 + (resync > 0 ? 60 : (high() ? 8 : 3)); var16++) {
                            Vec3 var17 = route.get(var16);
                            Vec3 var18 = route.get(var16 + 1);
                            double var19 = cum[var16 + 1] - cum[var16];
                            double var21 = var19 < 1.0E-6
                                ? 0.0
                                : Math.clamp(((var9.x - var17.x) * (var18.x - var17.x) + (var9.z - var17.z) * (var18.z - var17.z)) / (var19 * var19), 0.0, 1.0);
                            double var23 = var17.x + (var18.x - var17.x) * var21;
                            double var25 = var17.z + (var18.z - var17.z) * var21;
                            double var27 = var17.y + (var18.y - var17.y) * var21;
                            if (!(Math.abs(groundY - var27) > 2.0)) {
                                double var29 = Math.hypot(var9.x - var23, var9.z - var25);
                                if (var29 < var11 - 1.0E-6) {
                                    var11 = var29;
                                    var13 = cum[var16] + var21 * var19;
                                }
                            }
                        }

                        if (var11 > 3.5 && var1.onGround() && sinceRepath > 20) {
                            path = null;
                            return Walker.Status.WALKING;
                        } else {
                            routeS = Math.max(routeS, var13);
                            double var65 = cum[var10];
                            // look further along the path the faster it goes: at high speed a point 3 blocks ahead is
                            // passed in a few ticks and the steering went left and right after it
                            double pace = Math.hypot(var1.getDeltaMovement().x, var1.getDeltaMovement().z);
                            double var66 = Math.clamp(1.0 + pace * 9.0, var1.isSprinting() ? 3.5 : 2.6, 8.0);
                            Vec3 var20 = PathSmoother.pointAt(Math.min(var65, routeS + var66));
                            double var67 = var66;

                            for (double var26 : new double[]{var66, Math.max(2.0, var66 * 0.7), Math.max(2.0, var66 * 0.5), 2.0, 1.6, 1.3, 1.0, 0.7, 0.3}) {
                                Vec3 var28 = PathSmoother.pointAt(Math.min(var65, routeS + var26));
                                var67 = var26;
                                if (PathSmoother.segClear(var64, var9, groundY, var28, 0.42) || var26 <= 1.3 && PathSmoother.segClear(var64, var9, groundY, var28)) {
                                    var20 = var28;
                                    break;
                                }

                                var20 = var28;
                            }

                            tight = var67 <= 1.3;
                            int var69 = PathSmoother.segAt(routeS);
                            int var70 = -1;
                            if (var69 < gapSeg.length && gapSeg[var69] && routeS > cum[var69] + 0.05) {
                                var70 = var69;
                            } else {
                                for (int var72 = var69; var72 < var10 && cum[var72] - routeS < 5.0; var72++) {
                                    if (gapSeg[var72]) {
                                        var70 = var72;
                                        break;
                                    }
                                }
                            }

                            boolean var73 = false;
                            boolean var74 = false;
                            double var75 = 0.0;
                            if (var70 >= 0) {
                                Vec3 var76 = route.get(var70);
                                Vec3 var30 = route.get(var70 + 1);
                                var75 = PathSearch.flat(var76, var30);
                                double var31 = (var30.x - var76.x) / var75;
                                double var33 = (var30.z - var76.z) / var75;
                                double var35 = PathSearch.flat(var9, var76);
                                boolean var37 = var70 == var69 && routeS > cum[var69] + 0.05;
                                var73 = true;
                                if (!var37 && !(var35 < 1.0)) {
                                    Vec3 var38 = new Vec3(var76.x - var31 * 1.2, var76.y, var76.z - var33 * 1.2);
                                    var20 = var35 > 1.6 && PathSearch.flat(var9, var38) > 0.5 && PathSmoother.segClear(var64, var9, groundY, var38) ? var38 : var76;
                                } else {
                                    var20 = var30;
                                }

                                if (var1.onGround() && (var37 || var35 < 1.0)) {
                                    double var82 = var9.x + var31 * 0.45;
                                    double var40 = var9.z + var33 * 0.45;
                                    double var42 = PathSmoother.floorNear(var64, var82, var40, groundY);
                                    BlockPos var44 = BlockPos.containing(var82, groundY - 0.5, var40);
                                    var74 = Double.isNaN(var42) || PathSearch.lava(var64, var44) || PathSearch.water(var64, var44) || var42 < groundY - 0.6;
                                }
                            }

                            float var77 = Rotator.anglesTo(var9, var20)[0];
                            double var78 = PathSearch.flat(var9, var20);
                            double var79 = var65 - routeS;
                            double var80 = Math.hypot(var1.getDeltaMovement().x, var1.getDeltaMovement().z);
                            double var81 = 0.0;
                            double var39 = 99.0;

                            for (int var41 = var69 + 1; var41 < var10 && cum[var41] - routeS < 2.0 + var80 * 12.0; var41++) {
                                if (!gapSeg[var41] && !gapSeg[var41 - 1]) {
                                    float var84 = Rotator.anglesTo(route.get(var41 - 1), route.get(var41))[0];
                                    float var43 = Rotator.anglesTo(route.get(var41), route.get(var41 + 1))[0];
                                    double var89 = Math.abs(Rotator.wrap(var43 - var84));
                                    if (var89 > var81) {
                                        var81 = var89;
                                        var39 = cum[var41] - routeS;
                                    }
                                }
                            }

                            int var83 = path.size() - 1;
                            if (idx < path.size()) {
                                int var85 = idx;
                                double var87 = PathSearch.flat(var9, Vec3.atBottomCenterOf(path.get(idx)));

                                for (int var45 = idx + 1; var45 < path.size() && var45 <= idx + (resync > 0 ? 60 : 10); var45++) {
                                    BlockPos var46 = path.get(var45);
                                    double var47 = PathSearch.flat(var9, Vec3.atBottomCenterOf(var46));
                                    if (var47 < var87 && Math.abs(groundY - PathSearch.floorOr(var64, var46)) < 0.9) {
                                        var87 = var47;
                                        var85 = var45;
                                    }
                                }

                                idx = var85;
                                if (var87 < 0.5) {
                                    idx++;
                                }
                            }

                            if (var79 < 0.3 && var78 < 0.5) {
                                idx = path.size();
                            }

                            Vec3 var86 = var1.getDeltaMovement();
                            boolean var88 = !var73
                                && var1.onGround()
                                && var80 > 0.1
                                && !AotvTravel.deep(var64, var9.x, var9.z, groundY)
                                && (
                                    AotvTravel.deep(var64, var9.x + var86.x * 1.5, var9.z + var86.z * 1.5, groundY)
                                        || AotvTravel.deep(var64, var9.x + var86.x * 3.0, var9.z + var86.z * 3.0, groundY)
                                );
                            boolean var91 = ModConfig.get().rotation.lookAround
                                && var5 == null
                                && !var73
                                && System.currentTimeMillis() - UserInput.lastTurn() < 1500L;
                            if (var5 != null) {
                                Rotator.track(var5);
                            } else if (var91) {
                                Rotator.release();
                                lookYaw = var1.getYRot();
                                lookPitch = var1.getXRot();
                            } else {
                                // (a gap to jump is the one thing it has to face)
                                facing = var73 ? var20 : null;
                                camera(var1, var6);
                                facing = null;
                            }

                            float var94 = Rotator.wrap(var77 - var1.getYRot());
                            boolean var96 = Math.abs(var94) < 70.0F;
                            boolean var97 = Math.abs(var94) > 112.5F;
                            boolean var98 = var94 < (left ? -18.0F : -32.0F) && var94 > -157.5F;
                            boolean var50 = var94 > (right ? 18.0F : 32.0F) && var94 < 157.5F;
                            if (var74 && var5 == null && var1.onGround() && Math.abs(var94) > 30.0F) {
                                // at the edge of a gap and not facing it yet: turn first, then jump
                                var50 = false;
                                var98 = false;
                                var97 = false;
                                var96 = false;
                                var74 = false;
                            }

                            // hold a side key a few ticks once pressed, instead of tapping it
                            strafeTicks = left || right ? strafeTicks + 1 : 0;
                            if (strafeTicks > 0 && strafeTicks < 4 && !var98 && !var50 && var96 && !tight && !var73 && !var88 && Math.abs(var94) > 8.0F) {
                                var98 = left && var94 < 0.0F;
                                var50 = right && var94 > 0.0F;
                            }

                            boolean var51 = false;
                            int var52 = var1.onGround() ? AotvTravel.nextRise(var64) : -1;
                            boolean var53 = var52 >= 0 && high() && PathSearch.flat(var9, Vec3.atBottomCenterOf(path.get(var52))) < 3.5;
                            if (var52 >= 0 && (!high() || !var1.isSprinting())) {
                                double var54 = AotvTravel.obstacleAhead(var64, var9, var77, groundY, path.get(var52));
                                boolean var56 = PathSearch.floorOr(var64, path.get(var52)) - groundY > 1.25;
                                double var57 = var56 ? 0.3 : Math.max(0.25, var80 * 3.6);
                                var51 = var54 >= 0.0
                                    && var54 - 0.3 <= var57
                                    && (!var56 || stuck > 4 || AotvTravel.roomUp(var64, var9, groundY, PathSearch.floorOr(var64, path.get(var52)) + 1.8));
                            }

                            boolean var99 = (var1.isInWater() || var1.isInLava())
                                && (idx < path.size() ? path.get(idx).getY() >= Math.floor(var1.getY()) : goal != null && goal.y > var1.getY() - 0.3);
                            boolean var55 = (stuck > 8 && stuck < 12 || still > 13 && still < 18) && var1.onGround() && var1.horizontalCollision;
                            ModConfig.Rotation var100 = ModConfig.get().rotation;
                            int var101 = PathSmoother.straightAhead(var1);
                            // corners: slow down only when at this speed it would swing wide (about 1.2 x speed
                            // sideways), and as late as still works. At normal speed it runs through them
                            double wide = var80 * 1.2 * Math.sin(Math.toRadians(Math.min(90.0, var81)));
                            boolean var58 = wide > 0.35 && var39 < 0.5 + var80 * 3.5 || var81 > 120.0 && var39 < 0.5 + var80 * 3.0 || var53;
                            boolean var59 = wide > 0.35 && var81 > 60.0 && var39 < var80 * 2.5 + 0.2 || var79 < var80 * 2.0;
                            boolean var60 = var100.walkSprint
                                && var96
                                && !var97
                                && Math.abs(var94) < 67.0F
                                && !var1.isInWater()
                                && !var58
                                && !(tight && var80 > 0.45) // squeezing through something at high speed: no sprint
                                && (var79 >= Math.max(3.5, var80 * 6.0) || var5 != null);
                            if (var73) {
                                var60 = var96 && !var1.isInWater() && Math.abs(var94) < 30.0F && (var100.walkSprint || var75 > 2.6) && !high();
                            }

                            boolean var61 = var60
                                && var100.sprintJump
                                && !high() // a high jump just hangs in the air
                                && var80 < 0.45 // and when fast, running is faster than hopping
                                && var5 == null
                                && var1.onGround()
                                && Math.abs(var94) < 25.0F
                                && var79 > 4.0
                                && !var73
                                && !var58
                                && PathSmoother.headroom(var64, var1)
                                && AotvTravel.runway(var64, var9, var77, groundY, Math.max(4.5, var80 * 15.0));
                            if (var74) {
                                var61 = true;
                            }

                            if (var59 && !var73 && var1.onGround() && var5 == null && still < 6) {
                                var96 = false;
                            }

                            if ((var58 && !var73 || var73 && high()) && var1.isSprinting() && var1.onGround() && still < 6) {
                                var96 = false;
                            }

                            if (high() && var1.onGround() && (var51 || var74)) {
                                airTo = var51 ? AotvTravel.landing(var64, var1, var52) : route.get(var70 + 1);
                                if (Math.abs(var94) < 70.0F) {
                                    var96 = true;
                                }
                            }

                            if (!var1.onGround() && !var1.isInWater() && !var1.onClimbable() && pressing) {
                                sprintKey(var0, sprint);
                                press(var0, fwd, back, left, right, false);
                                return Walker.Status.WALKING;
                            } else {
                                AotvTravel.aotv(var0, var1, var64, var9, var65, var77, var5, var73 || var88);
                                if (var88) {
                                    sprintKey(var0, false);
                                    press(var0, false, false, false, false, false);
                                    pressing = true;
                                    return Walker.Status.WALKING;
                                } else {
                                    sprintKey(var0, var60);
                                    press(var0, var96, var97, var98, var50, var61 || var55 || var51 && (var1.onGround() || var1.isInWater()) || var99);
                                    return Walker.Status.WALKING;
                                }
                            }
                        }
                    }
                } else {
                    wallTicks = 0;
                    if (idx < path.size()) {
                        avoid.add(path.get(idx));
                    }

                    stuck = 0;
                    progTicks = 0;
                    progIdx = -1;
                    if (++repaths > 6) {
                        halt();
                        return Walker.Status.FAILED;
                    } else {
                        path = null;
                        retries++;
                        return Walker.Status.WALKING;
                    }
                }
            }
        }
    }

    public static void halt() {
        if (pressing) {
            press(Minecraft.getInstance(), false, false, false, false, false);
        }

        sprintKey(Minecraft.getInstance(), false);
        pressing = false;
    }

    static void sprintKey(Minecraft var0, boolean var1) {
        if (var1 != sprint || var1 && !var0.options.keySprint.isDown()) {
            var0.options.keySprint.setDown(var1);
        }

        sprint = var1;
    }

    public static void stop() {
        halt();
        LocalPlayer var0 = Minecraft.getInstance().player;
        if (aotvBack >= 0 && var0 != null) {
            PlayerActions.selectSlot(var0, aotvBack);
        }

        aotvBack = -1;
        resync = 0;
        path = null;
        airTo = null;
        goal = null;
        lastPos = null;
        partial = false;
        bank = null;
        bankTicks = 0;
        forgetStill();
        mvYaw = Float.NaN;
        corners = null;
        route = null;
        routeS = 0.0;
        avoid.clear();
        retries = 0;
        progIdx = -1;
        wallTicks = 0;
        progTicks = 0;
        repaths = 0;
        stuck = 0;
    }

    static void press(Minecraft var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
        set(var0.options.keyUp, var1, fwd);
        set(var0.options.keyDown, var2, back);
        set(var0.options.keyLeft, var3, left);
        set(var0.options.keyRight, var4, right);
        set(var0.options.keyJump, var5, jump);
        fwd = var1;
        back = var2;
        left = var3;
        right = var4;
        jump = var5;
        pressing = var1 || var2 || var3 || var4 || var5;
    }

    static void set(KeyMapping var0, boolean var1, boolean var2) {
        // (also when something else let go of a key it still needs: it stood there thinking it was walking)
        if (var1 != var2 || var1 && !var0.isDown()) {
            var0.setDown(var1);
        }
    }

    static double stopWithin(double var0) {
        return Math.max(var0, 0.71);
    }

    static final class Cell {
        final BlockPos pos;
        final double floor;
        double extra = Double.NaN;
        double g = Double.MAX_VALUE;
        boolean done;
        Walker.Cell from;
        int dx;
        int dz;

        Cell(BlockPos var1, double var2) {
            this.pos = var1;
            this.floor = var2;
        }
    }

    record Node(Walker.Cell c, double g, double f) {
    }

    public static enum Status {
        WALKING,
        ARRIVED,
        FAILED;
    }
}
