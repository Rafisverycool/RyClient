package com.altarmacro.fish.player;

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
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.hunting.Hunter;
import com.altarmacro.core.inventory.InventoryHelper;
import com.altarmacro.core.travel.LobbySwap;
import com.altarmacro.core.UserInput;
import com.altarmacro.fish.config.ModConfig;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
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

public final class Walker {
    private static final int MAX_NODES = 14000;
    private static final int MAX_RANGE = 160;
    private static List<BlockPos> path;
    private static int idx;
    private static Vec3 goal;
    private static double within;
    private static Vec3 lastPos;
    private static int stuck;
    private static int repaths;
    private static int sinceRepath;
    private static boolean pressing;
    private static boolean fwd;
    private static boolean back;
    private static boolean left;
    private static boolean right;
    private static boolean jump;
    private static boolean sprint;
    private static boolean partial;
    private static double lastSearchMs;
    private static int lastSearchNodes;
    private static int searches;
    private static int[] corners;
    private static List<Vec3> route;
    private static double[] cum;
    private static double routeS;
    private static boolean[] gapSeg;
    private static double groundY;
    private static final Set<BlockPos> avoid = new HashSet<>();
    private static int progIdx = -1;
    private static int progTicks;
    private static int retries;
    private static int wallTicks;
    private static double progBest;
    private static float lookYaw = Float.NaN;
    private static float lookPitch;
    private static float mvYaw = Float.NaN;
    private static boolean tight;
    private static double STEP = 0.6;
    private static double maxUp = 1.25;
    private static double maxDrop = 3.05;
    private static double jumpH = 1.25;
    private static Vec3 airTo;
    private static boolean watching;
    private static boolean steep;
    private static boolean farWatch;
    private static float levelTo = Float.NaN;
    private static Vec3 failGoal;
    private static Vec3 failFrom;
    private static long failAt;
    private static BlockPos bank;
    private static int bankTicks;
    private static int aotvCool;
    private static int aotvBack = -1;
    private static int aotvHeld;
    private static int resync;
    private static final double JUMP_COST = 2.5;
    private static final int[][] STRAIGHT = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final double BODY = 1.8;
    private static final double HALF_W = 0.28;
    private static final double MARGIN = 0.6;
    private static final double SQUEEZE = 0.281;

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

    private static boolean high() {
        return jumpH > 1.6;
    }

    private static void tune(LocalPlayer var0) {
        tune(Jump.height(var0), var0.maxUpStep());
        maxDrop = Math.max(maxDrop, Math.clamp((long)ModConfig.get().rotation.fallHeight, 3, 20) + 0.05);
    }

    static void tune(double var0, double var2) {
        jumpH = var0;
        STEP = Math.clamp(var2, 0.5, 1.2);
        maxUp = var0 < 1.45 ? Math.min(1.25, var0 - 0.002) : Math.min(10.0, var0 - 0.15);
        maxDrop = Math.max(3.05, Math.min(10.0, var0));
    }

    public static Walker.Status walkTo(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Entity var5) {
        return walk(var0, var1, var2, var3, var5, null);
    }

    public static Walker.Status walkLooking(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Vec3 var5) {
        return walk(var0, var1, var2, var3, null, var5);
    }

    public static boolean watching() {
        return watching;
    }

    public static void level(float var0) {
        levelTo = var0;
    }

    private static double levelTol(double var0) {
        return var0 < 1.0 ? 1.01 : 2.5;
    }

    private static boolean climbOut(Minecraft var0, LocalPlayer var1, BlockGetter var2) {
        boolean var3 = var1.isInWater();
        if (var3) {
            BlockPos var4 = bankNear(var2, path, idx, var1.position());
            if (var4 == null || !var4.equals(bank)) {
                bankTicks = 0;
            }

            bank = var4;
        } else if (var1.onGround() || bankTicks == 0) {
            bank = null;
        }

        if (bank == null) {
            bankTicks = 0;
            return false;
        } else if (++bankTicks > 70) {
            avoid.add(bank);
            bank = null;
            bankTicks = 0;
            path = null;
            return true;
        } else {
            progTicks = 0;
            Vec3 var6 = Vec3.atBottomCenterOf(bank);
            float var5 = flat(var1.position(), var6) < 0.3 ? var1.getYRot() : Rotator.anglesTo(var1.position(), var6)[0];
            if (Float.isNaN(lookYaw)) {
                lookYaw = var1.getYRot();
                lookPitch = var1.getXRot();
            }

            lookYaw = lookYaw + Math.clamp(Rotator.wrap(var5 - lookYaw), -24.0F, 24.0F);
            Rotator.steer(lookYaw, lookPitch);
            sprintKey(var0, false);
            press(var0, Math.abs(Rotator.wrap(var5 - var1.getYRot())) < 60.0F, false, false, false, var3 || var1.getY() < floorOr(var2, bank));
            pressing = true;
            return true;
        }
    }

    static BlockPos bankNear(BlockGetter var0, List<BlockPos> var1, int var2, Vec3 var3) {
        if (var1 == null) {
            return null;
        } else {
            for (int var4 = Math.max(0, var2 - 1); var4 < var1.size() && var4 <= var2 + 3; var4++) {
                BlockPos var5 = var1.get(var4);
                if (!water(var0, var5) && !lava(var0, var5)) {
                    double var6 = floor(var0, var5);
                    return !Double.isNaN(var6) && flat(var3, Vec3.atBottomCenterOf(var5)) < 1.9 && var6 > var3.y - 0.3 && var6 < var3.y + 1.8 ? var5 : null;
                }
            }

            return null;
        }
    }

    private static Walker.Status walk(Minecraft var0, LocalPlayer var1, Vec3 var2, double var3, Entity var5, Vec3 var6) {
        watching = false;
        if (var0.level == null) {
            return Walker.Status.FAILED;
        } else {
            tune(var1);
            if (flat(var1.position(), var2) <= var3 && Math.abs(var1.getY() - var2.y) < levelTol(var3)) {
                halt();
                return Walker.Status.ARRIVED;
            } else if (path == null
                && failGoal != null
                && failGoal.distanceTo(var2) < 1.0
                && failFrom.distanceTo(var1.position()) < 1.0
                && System.currentTimeMillis() - failAt < 1000L) {
                halt();
                return Walker.Status.FAILED;
            } else {
                sinceRepath++;
                boolean var7 = goal == null || goal.distanceTo(var2) > Math.clamp(flat(var1.position(), var2) * 0.15, 1.5, 5.0);
                if (path == null || var7 || idx >= path.size() && sinceRepath > (partial ? 1 : 20)) {
                    if (var7) {
                        avoid.clear();
                    }

                    goal = var2;
                    within = var3;
                    long var8 = System.nanoTime();
                    path = find(var0.level, var1.position(), var2, var3);
                    corners = path == null ? null : smooth(var0.level, var1.position(), path);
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
                        if (Double.isNaN(floor(var0.level, path.get(var62)))
                            || var62 > idx && floor(var0.level, path.get(var62)) - floorOr(var0.level, path.get(var62 - 1)) > Math.max(maxUp, STEP) + 0.01) {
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
                    if (climbOut(var0, var1, var64)) {
                        return Walker.Status.WALKING;
                    } else if (airTo != null && !var1.onGround() && !var1.isInWater() && !var1.isInLava() && !var1.onClimbable()) {
                        airborne(var0, var1, var5, var6);
                        return Walker.Status.WALKING;
                    } else {
                        airTo = null;
                        if (var1.onGround() || var1.isInWater()) {
                            groundY = var1.getY();
                        }

                        if (route == null || route.size() < 2) {
                            buildRoute(var64, var1);
                        }

                        Vec3 var9 = var1.position();
                        int var10 = route.size() - 1;
                        double var11 = Double.MAX_VALUE;
                        double var13 = routeS;
                        int var15 = segAt(routeS);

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
                            double var66 = var1.isSprinting() ? 3.5 : 2.6;
                            Vec3 var20 = pointAt(Math.min(var65, routeS + var66));
                            double var67 = var66;

                            for (double var26 : new double[]{var66, 2.0, 1.6, 1.3, 1.0, 0.7, 0.3}) {
                                Vec3 var28 = pointAt(Math.min(var65, routeS + var26));
                                var67 = var26;
                                if (segClear(var64, var9, groundY, var28, 0.42) || var26 <= 1.3 && segClear(var64, var9, groundY, var28)) {
                                    var20 = var28;
                                    break;
                                }

                                var20 = var28;
                            }

                            tight = var67 <= 1.3;
                            int var69 = segAt(routeS);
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
                                var75 = flat(var76, var30);
                                double var31 = (var30.x - var76.x) / var75;
                                double var33 = (var30.z - var76.z) / var75;
                                double var35 = flat(var9, var76);
                                boolean var37 = var70 == var69 && routeS > cum[var69] + 0.05;
                                var73 = true;
                                if (!var37 && !(var35 < 1.0)) {
                                    Vec3 var38 = new Vec3(var76.x - var31 * 1.2, var76.y, var76.z - var33 * 1.2);
                                    var20 = var35 > 1.6 && flat(var9, var38) > 0.5 && segClear(var64, var9, groundY, var38) ? var38 : var76;
                                } else {
                                    var20 = var30;
                                }

                                if (var1.onGround() && (var37 || var35 < 1.0)) {
                                    double var82 = var9.x + var31 * 0.45;
                                    double var40 = var9.z + var33 * 0.45;
                                    double var42 = floorNear(var64, var82, var40, groundY);
                                    BlockPos var44 = BlockPos.containing(var82, groundY - 0.5, var40);
                                    var74 = Double.isNaN(var42) || lava(var64, var44) || water(var64, var44) || var42 < groundY - 0.6;
                                }
                            }

                            float var77 = Rotator.anglesTo(var9, var20)[0];
                            double var78 = flat(var9, var20);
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
                                double var87 = flat(var9, Vec3.atBottomCenterOf(path.get(idx)));

                                for (int var45 = idx + 1; var45 < path.size() && var45 <= idx + (resync > 0 ? 60 : 10); var45++) {
                                    BlockPos var46 = path.get(var45);
                                    double var47 = flat(var9, Vec3.atBottomCenterOf(var46));
                                    if (var47 < var87 && Math.abs(groundY - floorOr(var64, var46)) < 0.9) {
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
                                && !deep(var64, var9.x, var9.z, groundY)
                                && (
                                    deep(var64, var9.x + var86.x * 1.5, var9.z + var86.z * 1.5, groundY)
                                        || deep(var64, var9.x + var86.x * 3.0, var9.z + var86.z * 3.0, groundY)
                                );
                            steep = var6 != null && flat(var9, var6) < (steep ? 2.0 : 1.4);
                            boolean var90 = var6 != null
                                && flat(var9, var6) > 8.0
                                && Math.abs(Rotator.wrap(Rotator.anglesTo(var9, var6)[0] - var77)) > (farWatch ? 55 : 35);
                            watching = var6 != null && !steep && !var90 && !var73 && !tight && !var88;
                            farWatch = watching;
                            boolean var91 = ModConfig.get().rotation.lookAround
                                && var5 == null
                                && !watching
                                && !var73
                                && System.currentTimeMillis() - UserInput.lastTurn() < 1500L;
                            if (var5 != null) {
                                Rotator.track(var5);
                            } else if (watching) {
                                float[] var92 = Rotator.anglesTo(var1.getEyePosition(), var6);
                                Rotator.lookAt(var92[0], var92[1]);
                                lookYaw = var1.getYRot();
                                lookPitch = var1.getXRot();
                            } else if (var91) {
                                Rotator.release();
                                lookYaw = var1.getYRot();
                                lookPitch = var1.getXRot();
                            } else {
                                Vec3 var93 = pointAt(Math.min(var65, routeS + var66 + 2.5));
                                float var95 = var77;
                                if (flat(var9, var93) > 1.5) {
                                    var95 = var77 + 0.35F * Rotator.wrap(Rotator.anglesTo(var9, var93)[0] - var77);
                                }

                                if (var78 < 0.6 && !Float.isNaN(lookYaw)) {
                                    var95 = lookYaw;
                                }

                                if (Float.isNaN(lookYaw)) {
                                    lookYaw = var95;
                                    lookPitch = var1.getXRot();
                                } else {
                                    float var48 = Rotator.wrap(var95 - lookYaw) * 0.25F;
                                    float var49 = Math.abs(Rotator.wrap(var95 - lookYaw)) > 45.0F ? 24.0F : 12.0F;
                                    lookYaw = lookYaw + Math.clamp(var48, -var49, var49);
                                }

                                if (!Float.isNaN(levelTo)) {
                                    lookPitch = var1.getXRot() + Math.clamp((levelTo - var1.getXRot()) * 0.5F, -20.0F, 20.0F);
                                    if (Math.abs(levelTo - var1.getXRot()) < 2.0F) {
                                        levelTo = Float.NaN;
                                    }
                                }

                                Rotator.steer(lookYaw, lookPitch);
                            }

                            float var94 = Rotator.wrap(var77 - var1.getYRot());
                            boolean var96 = Math.abs(var94) < 70.0F;
                            boolean var97 = Math.abs(var94) > 112.5F;
                            boolean var98 = var94 < (left ? -18.0F : -32.0F) && var94 > -157.5F;
                            boolean var50 = var94 > (right ? 18.0F : 32.0F) && var94 < 157.5F;
                            if (var5 == null && !watching && !var91 && Math.abs(var94) > (var78 < 0.6 ? 135.0F : 50.0F)) {
                                var50 = false;
                                var98 = false;
                                var97 = false;
                                var96 = false;
                            }

                            boolean var51 = false;
                            int var52 = var1.onGround() ? nextRise(var64) : -1;
                            boolean var53 = var52 >= 0 && high() && flat(var9, Vec3.atBottomCenterOf(path.get(var52))) < 3.5;
                            if (var52 >= 0 && (!high() || !var1.isSprinting())) {
                                double var54 = obstacleAhead(var64, var9, var77, groundY, path.get(var52));
                                boolean var56 = floorOr(var64, path.get(var52)) - groundY > 1.25;
                                double var57 = var56 ? 0.3 : Math.max(0.25, var80 * 3.6);
                                var51 = var54 >= 0.0
                                    && var54 - 0.3 <= var57
                                    && (!var56 || stuck > 4 || roomUp(var64, var9, groundY, floorOr(var64, path.get(var52)) + 1.8));
                            }

                            boolean var99 = (var1.isInWater() || var1.isInLava())
                                && (idx < path.size() ? path.get(idx).getY() >= Math.floor(var1.getY()) : goal != null && goal.y > var1.getY() - 0.3);
                            boolean var55 = stuck > 8 && stuck < 12 && var1.onGround() && var1.horizontalCollision;
                            ModConfig.Rotation var100 = ModConfig.get().rotation;
                            int var101 = straightAhead(var1);
                            boolean var58 = var81 > 45.0 && var39 < 0.6 + var80 * 8.0 || var81 > 100.0 && var39 < 1.0 + var80 * 10.0 || var53;
                            boolean var59 = var81 > 80.0 && var39 < var80 * 2.5 + 0.2 || var79 < var80 * 1.6;
                            boolean var60 = var100.walkSprint
                                && var96
                                && !var97
                                && Math.abs(var94) < 40.0F
                                && !var1.isInWater()
                                && !var58
                                && (var79 >= 3.5 || var5 != null);
                            if (var73) {
                                var60 = var96 && !var1.isInWater() && Math.abs(var94) < 30.0F && (var100.walkSprint || var75 > 2.6) && !high();
                            }

                            boolean var61 = var60
                                && var100.sprintJump
                                && var5 == null
                                && var1.onGround()
                                && Math.abs(var94) < 25.0F
                                && var79 > 4.0
                                && !var73
                                && !var58
                                && headroom(var64, var1)
                                && runway(var64, var9, var77, groundY, Math.max(4.5, var80 * 15.0));
                            if (var74) {
                                var61 = true;
                            }

                            if (var59 && !var73 && var1.onGround() && var5 == null) {
                                var96 = false;
                            }

                            if ((var58 && !var73 || var73 && high()) && var1.isSprinting() && var1.onGround()) {
                                var96 = false;
                            }

                            if (high() && var1.onGround() && (var51 || var74)) {
                                airTo = var51 ? landing(var64, var1, var52) : route.get(var70 + 1);
                                if (Math.abs(var94) < 70.0F) {
                                    var96 = true;
                                }
                            }

                            if (!var1.onGround() && !var1.isInWater() && !var1.onClimbable() && pressing) {
                                sprintKey(var0, sprint);
                                press(var0, fwd, back, left, right, false);
                                return Walker.Status.WALKING;
                            } else {
                                aotv(var0, var1, var64, var9, var65, var77, var5, var73 || var88);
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

    private static void aotv(Minecraft var0, LocalPlayer var1, BlockGetter var2, Vec3 var3, double var4, float var6, Entity var7, boolean var8) {
        if (resync > 0) {
            resync--;
        }

        if (aotvCool > 0) {
            aotvCool--;
        }

        if (aotvBack >= 0 && (aotvCool > 0 && aotvCool <= 6 || aotvCool == 0 && ++aotvHeld > 6)) {
            PlayerActions.selectSlot(var1, aotvBack);
            aotvBack = -1;
            aotvHeld = 0;
        }

        if (ModConfig.get().rotation.walkAotv
            && aotvCool <= 0
            && !var8
            && var7 == null
            && !watching
            && !var0.options.keyShift.isDown()
            && !(var4 - routeS < 40.0)
            && var1.onGround()
            && !var1.isInWater()
            && !var1.isInLava()
            && !(Math.abs(var1.getDeltaMovement().y) > 0.25)
            && Hunter.mana() >= 100
            && !LobbySwap.lowMana()) {
            int var9 = -1;
            byte var10 = 0;

            for (int var11 = 0; var11 < 9 && var9 < 0; var11++) {
                String var12 = InventoryHelper.name(var1.getInventory().getItem(var11));
                if (var12.contains("Aspect of the Void")) {
                    var9 = var11;
                    var10 = 12;
                }
            }

            for (int var20 = 0; var20 < 9 && var9 < 0; var20++) {
                if (InventoryHelper.name(var1.getInventory().getItem(var20)).contains("Aspect of the End")) {
                    var9 = var20;
                    var10 = 8;
                }
            }

            if (var9 >= 0) {
                for (double var21 = 4.0; var21 <= 16.0; var21 += 4.0) {
                    Vec3 var13 = pointAt(Math.min(var4, routeS + var21));
                    if (Math.abs(Rotator.wrap(Rotator.anglesTo(var3, var13)[0] - var6)) > 25.0F || Math.abs(var13.y - groundY) > 1.5) {
                        return;
                    }
                }

                if (Math.abs(var1.getXRot()) > 25.0F) {
                    level(0.0F);
                } else if (!(Math.abs(Rotator.wrap(var1.getYRot() - var6)) > 15.0F)) {
                    Vec3 var22 = teleportEnd(var2, var1, var10);
                    if (var22 != null) {
                        double var23 = flat(var3, var22);
                        if (!(var23 < var10 - 2.5) && !(flat(var22, pointAt(Math.min(var4, routeS + var23))) > 1.5)) {
                            int var14 = (int)Math.floor(var22.x);
                            int var15 = (int)Math.floor(var22.z);
                            int var16 = (int)Math.floor(var22.y + 0.01);
                            boolean var17 = false;

                            for (int var18 = var16; var18 >= var16 - 3 && !var17; var18--) {
                                BlockPos var19 = new BlockPos(var14, var18, var15);
                                if (lava(var2, var19)) {
                                    return;
                                }

                                var17 = !Double.isNaN(floor(var2, var19));
                            }

                            if (var17) {
                                if (var1.getInventory().getSelectedSlot() != var9) {
                                    if (aotvBack < 0) {
                                        aotvBack = var1.getInventory().getSelectedSlot();
                                    }

                                    aotvHeld = 0;
                                    PlayerActions.selectSlot(var1, var9);
                                } else {
                                    PlayerActions.useHeldItem(var0, var1);
                                    aotvCool = 10;
                                    resync = 12;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static Vec3 teleportEnd(BlockGetter var0, LocalPlayer var1, int var2) {
        double var3 = Math.toRadians(var1.getYRot());
        Vec3 var5 = new Vec3(-Math.sin(var3), 0.0, Math.cos(var3));
        Vec3 var6 = var1.position();
        Vec3 var7 = null;
        double var8 = var6.y;

        for (double var10 = 0.5; var10 <= var2; var10 += 0.5) {
            Vec3 var12 = var6.add(var5.scale(var10));
            if (!fits(var0, var12.x, var8, var12.z)) {
                if (!fits(var0, var12.x, var8 + 1.0, var12.z)) {
                    break;
                }

                var8++;
            }

            var7 = new Vec3(var12.x, var8, var12.z);
        }

        return var7;
    }

    private static boolean runway(BlockGetter var0, Vec3 var1, float var2, double var3, double var5) {
        double var7 = -Math.sin(Math.toRadians(var2));
        double var9 = Math.cos(Math.toRadians(var2));

        for (double var11 = 0.5; var11 <= var5; var11 += 0.5) {
            if (deep(var0, var1.x + var7 * var11, var1.z + var9 * var11, var3)) {
                return false;
            }
        }

        return true;
    }

    private static boolean deep(BlockGetter var0, double var1, double var3, double var5) {
        MutableBlockPos var7 = new MutableBlockPos();
        int var8 = (int)Math.floor(var1);
        int var9 = (int)Math.floor(var3);

        for (int var10 = (int)Math.floor(var5 + 0.5); var10 >= (int)Math.floor(var5 - maxDrop); var10--) {
            var7.set(var8, var10, var9);
            if (lava(var0, var7)) {
                return true;
            }

            if (water(var0, var7) || !var0.getBlockState(var7).getCollisionShape(var0, var7).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    private static int nextRise(BlockGetter var0) {
        for (int var1 = Math.max(0, idx - 1); var1 < path.size() && var1 <= idx + 3; var1++) {
            BlockPos var2 = path.get(var1);
            if (!(floorOr(var0, var2) <= groundY + STEP + 0.01)) {
                if (var1 > 0) {
                    BlockPos var3 = path.get(var1 - 1);
                    if (stairUp(var0, var2, var2.getX() - var3.getX(), var2.getZ() - var3.getZ())) {
                        return -1;
                    }
                }

                return var1;
            }
        }

        return -1;
    }

    private static boolean roomUp(BlockGetter var0, Vec3 var1, double var2, double var4) {
        for (int var6 = 0; var6 < 4; var6++) {
            if (!clear(var0, (int)Math.floor(var1.x + (var6 % 2 == 0 ? 0.28 : -0.28)), (int)Math.floor(var1.z + (var6 < 2 ? 0.28 : -0.28)), var2 + STEP, var4)) {
                return false;
            }
        }

        return true;
    }

    private static Vec3 landing(BlockGetter var0, LocalPlayer var1, int var2) {
        Vec3 var3 = var1.getDeltaMovement();

        for (int var4 = Math.min(path.size() - 1, var2 + 5); var4 > var2; var4--) {
            BlockPos var5 = path.get(var4);
            double var6 = floorOr(var0, var5);
            if (!(var6 - groundY > maxUp) && !(var6 < groundY + STEP) && !water(var0, var5) && !lava(var0, var5)) {
                Vec3 var8 = new Vec3(var5.getX() + 0.5, var6, var5.getZ() + 0.5);
                if (lands(var0, new Vec3(var1.getX(), groundY, var1.getZ()), var3.x, var3.z, var8, Jump.speed(var1), Jump.gravity(var1))) {
                    return var8;
                }
            }
        }

        BlockPos var9 = path.get(var2);
        return new Vec3(var9.getX() + 0.5, floorOr(var0, var9), var9.getZ() + 0.5);
    }

    static boolean lands(BlockGetter var0, Vec3 var1, double var2, double var4, Vec3 var6, double var7, double var9) {
        double var11 = var1.x;
        double var13 = var1.y;
        double var15 = var1.z;
        float var17 = Rotator.anglesTo(var1, var6)[0];
        double var18 = Math.sin(Math.toRadians(var17));
        double var20 = Math.cos(Math.toRadians(var17));

        for (int var22 = 0; var22 < 100; var22++) {
            int var23 = airKeys(var11, var13, var15, var2, var7, var4, var6, var17, var9);
            double var24 = (var23 & 1) - (var23 >> 1 & 1);
            double var26 = (var23 >> 3 & 1) - (var23 >> 2 & 1);
            double var28 = var24 != 0.0 && var26 != 0.0 ? 0.0141 : 0.0196;
            var2 += (-var18 * var24 - var20 * var26) * var28;
            var4 += (var20 * var24 - var18 * var26) * var28;
            double var30 = var13 + var7;
            if (var7 > 0.0 && !fits(var0, var11, var30, var15)) {
                return false;
            }

            if (var7 <= 0.0 && !fits(var0, var11, var30, var15)) {
                return Math.hypot(var11 - var6.x, var15 - var6.z) < 0.5 && var30 <= var6.y + 0.01 && var13 >= var6.y - 0.01;
            }

            var13 = var30;
            if (fits(var0, var11 + var2, var30, var15 + var4)) {
                var11 += var2;
                var15 += var4;
            } else {
                var4 = 0.0;
                var2 = 0.0;
            }

            if (var30 < var6.y - 0.01 && var7 <= 0.0) {
                return false;
            }

            var2 *= 0.91;
            var4 *= 0.91;
            var7 = (var7 - var9) * 0.98;
        }

        return false;
    }

    private static boolean fits(BlockGetter var0, double var1, double var3, double var5) {
        for (int var7 = 0; var7 < 4; var7++) {
            if (!clear(var0, (int)Math.floor(var1 + (var7 % 2 == 0 ? 0.3 : -0.3)), (int)Math.floor(var5 + (var7 < 2 ? 0.3 : -0.3)), var3, var3 + 1.8)) {
                return false;
            }
        }

        return true;
    }

    static int airKeys(double var0, double var2, double var4, double var6, double var8, double var10, Vec3 var12, float var13, double var14) {
        int var16 = 0;
        double var17 = var2;

        for (double var19 = var8; var16 < 100 && (var19 > 0.0 || var17 > var12.y); var16++) {
            var17 += var19;
            var19 = (var19 - var14) * 0.98;
        }

        double var21 = (1.0 - Math.pow(0.91, var16)) / 0.09;
        boolean var23 = var8 > 0.0 && var2 < var12.y - 0.05;
        double var24 = var12.x - var0 - (var23 ? 0.0 : var6 * var21);
        double var26 = var12.z - var4 - (var23 ? 0.0 : var10 * var21);
        double var28 = Math.sin(Math.toRadians(var13));
        double var30 = Math.cos(Math.toRadians(var13));
        double var32 = -var28 * var24 + var30 * var26;
        double var34 = -var30 * var24 - var28 * var26;
        return (var32 > 0.15 ? 1 : 0) | (var32 < -0.35 ? 2 : 0) | (var34 < -0.25 ? 4 : 0) | (var34 > 0.25 ? 8 : 0);
    }

    private static void airborne(Minecraft var0, LocalPlayer var1, Entity var2, Vec3 var3) {
        if (var2 != null) {
            Rotator.track(var2);
        } else if (var3 != null && farWatch) {
            float[] var6 = Rotator.anglesTo(var1.getEyePosition(), var3);
            Rotator.lookAt(var6[0], var6[1]);
            watching = true;
        } else if (!Float.isNaN(lookYaw)
            && flat(var1.position(), airTo) > 0.8
            && (!ModConfig.get().rotation.lookAround || System.currentTimeMillis() - UserInput.lastTurn() >= 1500L)) {
            float var4 = Rotator.wrap(Rotator.anglesTo(var1.position(), airTo)[0] - lookYaw);
            if (Math.abs(var4) < 90.0F) {
                lookYaw = lookYaw + Math.clamp(var4 * 0.25F, -12.0F, 12.0F);
            }

            Rotator.steer(lookYaw, lookPitch);
        }

        Vec3 var7 = var1.getDeltaMovement();
        int var5 = airKeys(var1.getX(), var1.getY(), var1.getZ(), var7.x, var7.y, var7.z, airTo, var1.getYRot(), Jump.gravity(var1));
        sprintKey(var0, false);
        press(var0, (var5 & 1) != 0, (var5 & 2) != 0, (var5 & 4) != 0, (var5 & 8) != 0, false);
        pressing = true;
    }

    public static void halt() {
        if (pressing) {
            press(Minecraft.getInstance(), false, false, false, false, false);
        }

        sprintKey(Minecraft.getInstance(), false);
        pressing = false;
    }

    private static void sprintKey(Minecraft var0, boolean var1) {
        if (var1 != sprint) {
            var0.options.keySprint.setDown(var1);
        }

        sprint = var1;
    }

    private static int straightAhead(LocalPlayer var0) {
        if (path != null && idx < path.size()) {
            BlockPos var1 = path.get(idx);
            int var2 = 1;
            int var3 = 0;
            int var4 = 0;

            for (int var5 = idx + 1; var5 < path.size(); var5++) {
                BlockPos var6 = path.get(var5);
                BlockPos var7 = path.get(var5 - 1);
                if (var6.getY() != var1.getY()) {
                    break;
                }

                int var8 = var6.getX() - var7.getX();
                int var9 = var6.getZ() - var7.getZ();
                if (var5 > idx + 1 && (var8 != var3 || var9 != var4)) {
                    break;
                }

                var3 = var8;
                var4 = var9;
                var2++;
            }

            return var2;
        } else {
            return 0;
        }
    }

    private static boolean headroom(BlockGetter var0, LocalPlayer var1) {
        double var2 = Math.max(3.0, jumpH + 1.8);
        if (!clear(var0, var1.getBlockX(), var1.getBlockZ(), var1.getY(), var1.getY() + var2)) {
            return false;
        } else {
            for (int var4 = idx; var4 < path.size() && var4 < idx + 4; var4++) {
                BlockPos var5 = path.get(var4);
                double var6 = floorOr(var0, var5);
                if (!clear(var0, var5.getX(), var5.getZ(), var6, var6 + var2)) {
                    return false;
                }
            }

            return true;
        }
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
        lookYaw = Float.NaN;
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

    private static void press(Minecraft var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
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

    private static void set(KeyMapping var0, boolean var1, boolean var2) {
        if (var1 != var2) {
            var0.setDown(var1);
        }
    }

    private static double flat(Vec3 var0, Vec3 var1) {
        double var2 = var0.x - var1.x;
        double var4 = var0.z - var1.z;
        return Math.sqrt(var2 * var2 + var4 * var4);
    }

    private static Walker.Cell cell(BlockGetter var0, Long2ObjectOpenHashMap<Walker.Cell> var1, int var2, int var3, int var4) {
        long var5 = BlockPos.asLong(var2, var3, var4);
        Walker.Cell var7 = (Walker.Cell)var1.get(var5);
        if (var7 == null) {
            BlockPos var8 = new BlockPos(var2, var3, var4);
            var1.put(var5, var7 = new Walker.Cell(var8, floor(var0, var8)));
        }

        return var7;
    }

    private static double extra(BlockGetter var0, Walker.Cell var1) {
        if (Double.isNaN(var1.extra)) {
            var1.extra = wallCost(var0, var1.pos, var1.floor)
                + (water(var0, var1.pos) ? 1.5 : 0.0)
                + (!lava(var0, var1.pos) && !lava(var0, var1.pos.above()) ? 0 : 60)
                + surface(var0, var1.pos, var1.floor)
                - 1.0;
        }

        return var1.extra;
    }

    private static List<BlockPos> find(BlockGetter var0, Vec3 var1, Vec3 var2, double var3) {
        BlockPos var5 = BlockPos.containing(var1.x, var1.y + 0.01, var1.z);
        PriorityQueue<Walker.Node> var6 = new PriorityQueue<>((var0x, var1x) -> Double.compare(var0x.f, var1x.f));
        Long2ObjectOpenHashMap var7 = new Long2ObjectOpenHashMap(4096);
        double var8 = floor(var0, var5);
        Walker.Cell var10 = new Walker.Cell(var5, Double.isNaN(var8) ? var1.y : var8);
        var7.put(var5.asLong(), var10);
        var10.g = 0.0;
        double var11 = h(var5, var2, var3);
        double var13 = var11;
        var6.add(new Walker.Node(var10, 0.0, var11));
        partial = false;
        Walker.Cell var15 = var10;
        int var16 = 0;

        while (!var6.isEmpty() && var16 < 14000) {
            Walker.Node var17 = var6.poll();
            Walker.Cell var18 = var17.c;
            if (!var18.done && !(var17.g > var18.g)) {
                var18.done = true;
                lastSearchNodes = ++var16;
                if (flat(Vec3.atBottomCenterOf(var18.pos), var2) <= stopWithin(var3) && Math.abs(var18.floor - var2.y) < levelTol(var3)) {
                    return rebuild(var18);
                }

                double var19 = h(var18.pos, var2, var3);
                if (var19 < var13) {
                    var13 = var19;
                    var15 = var18;
                }

                int var21 = var18.pos.getX();
                int var22 = var18.pos.getY();
                int var23 = var18.pos.getZ();

                for (int var24 = -1; var24 <= 1; var24++) {
                    for (int var25 = -1; var25 <= 1; var25++) {
                        if ((var24 != 0 || var25 != 0) && Math.abs(var21 + var24 - var5.getX()) <= 160 && Math.abs(var23 + var25 - var5.getZ()) <= 160) {
                            for (int var26 = 1; var26 >= -((int)maxDrop); var26--) {
                                Walker.Cell var27 = cell(var0, var7, var21 + var24, var22 + var26, var23 + var25);
                                if (!Double.isNaN(var27.floor)) {
                                    if (!var27.done && canStep(var0, var18.pos, var18.floor, var27.pos, var27.floor, var24, var25)) {
                                        double var28 = var27.floor - var18.floor;
                                        boolean var30 = var28 > STEP && !stairUp(var0, var27.pos, var24, var25);
                                        offer(
                                            var6,
                                            var18,
                                            var27,
                                            var24,
                                            var25,
                                            (var24 != 0 && var25 != 0 ? 1.414 : 1.0)
                                                + extra(var0, var27)
                                                + (
                                                    var30
                                                        ? 2.5
                                                        : (var28 > 0.0 ? 0.1 : -var28 * 0.25 + (var28 < -3.05 ? (-var28 - 3.0) * (-var28 - 3.0) * 0.5 : 0.0))
                                                )
                                                + (avoid.contains(var27.pos) ? 12 : 0)
                                                + (var18.dx == 0 && var18.dz == 0 || var18.dx == var24 && var18.dz == var25 ? 0.0 : 0.35),
                                            var2,
                                            var3
                                        );
                                    }
                                    break;
                                }
                            }
                        }
                    }
                }

                if (maxUp > 1.25 && !water(var0, var18.pos) && !lava(var0, var18.pos)) {
                    for (int[] var37 : STRAIGHT) {
                        Walker.Cell var39 = wallTop(var0, var18, var37[0], var37[1], var7);
                        if (var39 != null && !var39.done && Math.abs(var39.pos.getX() - var5.getX()) <= 160 && Math.abs(var39.pos.getZ() - var5.getZ()) <= 160) {
                            offer(
                                var6,
                                var18,
                                var39,
                                var37[0],
                                var37[1],
                                1.0 + extra(var0, var39) + 2.5 + (var39.floor - var18.floor) * 0.5 + (avoid.contains(var39.pos) ? 12 : 0),
                                var2,
                                var3
                            );
                        }
                    }
                }

                if (!water(var0, var18.pos) && !lava(var0, var18.pos)) {
                    for (int[] var38 : STRAIGHT) {
                        for (int var40 = 1; var40 <= 2; var40++) {
                            Walker.Cell var29 = gapJump(var0, var18, var38[0], var38[1], var40, var7);
                            if (var29 != null && Math.abs(var29.pos.getX() - var5.getX()) <= 160 && Math.abs(var29.pos.getZ() - var5.getZ()) <= 160) {
                                if (!var29.done) {
                                    offer(var6, var18, var29, var38[0], var38[1], var40 + 1 + 4 + var40 + (avoid.contains(var29.pos) ? 12 : 0), var2, var3);
                                }
                                break;
                            }
                        }
                    }
                }
            }
        }

        if ((var16 >= 14000 || flat(var1, var2) > 64.0) && var11 - var13 > 4.0) {
            partial = true;
            return rebuild(var15);
        } else {
            return null;
        }
    }

    private static Walker.Cell wallTop(BlockGetter var0, Walker.Cell var1, int var2, int var3, Long2ObjectOpenHashMap<Walker.Cell> var4) {
        int var5 = var1.pos.getX() + var2;
        int var6 = var1.pos.getZ() + var3;
        int var7 = 0;

        for (int var8 = var1.pos.getY(); var8 <= var1.floor + maxUp; var8++) {
            Walker.Cell var9 = cell(var0, var4, var5, var8, var6);
            if (!Double.isNaN(var9.floor)) {
                double var10 = var9.floor - var1.floor;
                return var10 > 1.25
                        && var10 <= maxUp
                        && !water(var0, var9.pos)
                        && !lava(var0, var9.pos)
                        && clear(var0, var1.pos.getX(), var1.pos.getZ(), var1.floor, var9.floor + 1.8)
                    ? var9
                    : null;
            }

            var7 = var0.getBlockState(var9.pos).getCollisionShape(var0, var9.pos).isEmpty() ? var7 + 1 : 0;
            if (var7 >= 2) {
                return null;
            }
        }

        return null;
    }

    private static double stopWithin(double var0) {
        return Math.max(var0, 0.71);
    }

    private static void offer(PriorityQueue<Walker.Node> var0, Walker.Cell var1, Walker.Cell var2, int var3, int var4, double var5, Vec3 var7, double var8) {
        double var10 = var1.g + var5;
        if (!(var10 >= var2.g)) {
            var2.g = var10;
            var2.from = var1;
            var2.dx = var3;
            var2.dz = var4;
            var0.add(new Walker.Node(var2, var10, var10 + h(var2.pos, var7, var8)));
        }
    }

    private static double h(BlockPos var0, Vec3 var1, double var2) {
        double var4 = Math.abs(var0.getX() + 0.5 - var1.x);
        double var6 = Math.abs(var0.getZ() + 0.5 - var1.z);
        return Math.max(0.0, Math.max(var4, var6) + 0.414 * Math.min(var4, var6) - var2 * 1.083) + Math.abs(var0.getY() - var1.y) * 0.5;
    }

    private static List<BlockPos> rebuild(Walker.Cell var0) {
        ArrayList var1 = new ArrayList();

        for (Walker.Cell var2 = var0; var2 != null; var2 = var2.from) {
            var1.add(var2.pos);
        }

        Collections.reverse(var1);
        var1.remove(0);
        return var1;
    }

    private static boolean canStep(BlockGetter var0, BlockPos var1, double var2, BlockPos var4, double var5, int var7, int var8) {
        if (Double.isNaN(var2)) {
            return false;
        } else {
            double var9 = var5 - var2;
            if ((!(var9 > Math.max(Math.min(maxUp, 1.25), STEP) + 1.0E-6) || stairUp(var0, var4, var7, var8)) && !(var9 > 1.25) && !(var9 < -maxDrop)) {
                double var11 = Math.max(var2, var5);
                if (var9 > 0.6 && !stairUp(var0, var4, var7, var8) && !clear(var0, var1.getX(), var1.getZ(), var2, var5 + 1.8)) {
                    return false;
                } else if (!clear(var0, var4.getX(), var4.getZ(), var11, var11 + 1.8)) {
                    return false;
                } else if (var9 < 0.0 && !clear(var0, var4.getX(), var4.getZ(), var5, var11 + 1.8)) {
                    return false;
                } else {
                    return var7 != 0 && var8 != 0 && var9 > STEP && water(var0, var1) && !water(var0, var4)
                        ? false
                        : var7 == 0
                            || var8 == 0
                            || clear(var0, var1.getX() + var7, var1.getZ(), var11, var11 + 1.8)
                            || clear(var0, var1.getX(), var1.getZ() + var8, var11, var11 + 1.8);
                }
            } else {
                return false;
            }
        }
    }

    private static double floor(BlockGetter var0, BlockPos var1) {
        if (!water(var0, var1) && !lava(var0, var1)) {
            BlockState var2 = var0.getBlockState(var1);
            if (bad(var0, var1, var2)) {
                return Double.NaN;
            } else {
                VoxelShape var3 = var2.getCollisionShape(var0, var1);
                double var4;
                if (!var3.isEmpty()) {
                    double var6 = var3.max(Axis.Y);
                    if (var6 >= 0.999) {
                        return Double.NaN;
                    }

                    if (var3.min(Axis.Y) > 0.01) {
                        return Double.NaN;
                    }

                    var4 = var1.getY() + var6;
                } else {
                    BlockPos var11 = var1.below();
                    BlockState var7 = var0.getBlockState(var11);
                    if (bad(var0, var11, var7) || var7.is(Blocks.MAGMA_BLOCK) || var7.is(Blocks.CAMPFIRE) || var7.is(Blocks.SOUL_CAMPFIRE)) {
                        return Double.NaN;
                    }

                    VoxelShape var8 = var7.getCollisionShape(var0, var11);
                    if (var8.isEmpty()) {
                        return Double.NaN;
                    }

                    double var9 = var8.max(Axis.Y);
                    if (var9 < 0.999 || var9 > 1.001) {
                        return Double.NaN;
                    }

                    var4 = var1.getY();
                }

                return clear(var0, var1.getX(), var1.getZ(), var4, var4 + 1.8) ? var4 : Double.NaN;
            }
        } else {
            return var1.getY();
        }
    }

    private static double floorOr(BlockGetter var0, BlockPos var1) {
        double var2 = floor(var0, var1);
        return Double.isNaN(var2) ? var1.getY() : var2;
    }

    private static boolean clear(BlockGetter var0, int var1, int var2, double var3, double var5) {
        MutableBlockPos var7 = new MutableBlockPos();

        for (int var8 = (int)Math.floor(var3); var8 <= (int)Math.floor(var5 - 1.0E-4); var8++) {
            var7.set(var1, var8, var2);
            BlockState var9 = var0.getBlockState(var7);
            if (bad(var0, var7, var9)) {
                return false;
            }

            VoxelShape var10 = var9.getCollisionShape(var0, var7);
            if (!var10.isEmpty()) {
                double var11 = var8 + var10.min(Axis.Y);
                double var13 = var8 + var10.max(Axis.Y);
                if (!(var13 <= var3 + 0.001) && !(var11 >= var5 - 0.001)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static double surface(BlockGetter var0, BlockPos var1, double var2) {
        if (Double.isNaN(var2)) {
            return 1.0;
        } else {
            BlockPos var4 = var2 - var1.getY() > 0.01 ? var1 : var1.below();
            BlockState var5 = var0.getBlockState(var4);
            if (var5.is(Blocks.HONEY_BLOCK)) {
                return 4.0;
            } else if (var5.is(Blocks.SOUL_SAND)) {
                return 2.5;
            } else if (var5.is(Blocks.SLIME_BLOCK)) {
                return 1.8;
            } else if (var5.is(Blocks.MUD)) {
                return 1.15;
            } else if (var5.is(Blocks.SOUL_SOIL)) {
                return 1.0;
            } else if (var5.is(Blocks.BLUE_ICE)) {
                return 0.9259259259259258;
            } else if (!var5.is(Blocks.ICE) && !var5.is(Blocks.PACKED_ICE) && !var5.is(Blocks.FROSTED_ICE)) {
                BlockState var6 = var0.getBlockState(var1);
                return !var6.is(Blocks.SNOW) && !var6.is(Blocks.POWDER_SNOW) ? 1.0 : 1.1;
            } else {
                return 0.9523809523809523;
            }
        }
    }

    private static double obstacleAhead(BlockGetter var0, Vec3 var1, float var2, double var3, BlockPos var5) {
        double var6 = -Math.sin(Math.toRadians(var2));
        double var8 = Math.cos(Math.toRadians(var2));
        double var10 = floorOr(var0, var5);

        for (double var12 = 0.35; var12 <= 2.0; var12 += 0.1) {
            int var14 = (int)Math.floor(var1.x + var6 * var12);
            int var15 = (int)Math.floor(var1.z + var8 * var12);
            if (!passable(var0, var14, var15, var3, var6, var8)) {
                if (Math.max(Math.abs(var14 - var5.getX()), Math.abs(var15 - var5.getZ())) > 1) {
                    return -1.0;
                }

                double var16 = var10;
                if (var14 != var5.getX() || var15 != var5.getZ()) {
                    var16 = var3;

                    for (int var18 = (int)Math.floor(var3); var18 <= (int)Math.floor(var3 + 2.0); var18++) {
                        BlockPos var19 = new BlockPos(var14, var18, var15);
                        VoxelShape var20 = var0.getBlockState(var19).getCollisionShape(var0, var19);
                        if (!var20.isEmpty() && var18 + var20.min(Axis.Y) < var3 + 1.8) {
                            var16 = Math.max(var16, var18 + var20.max(Axis.Y));
                        }
                    }

                    if (var16 > var10 + 0.01) {
                        return -1.0;
                    }
                }

                double var21 = var16 - var3;
                if (!(var21 <= STEP) && !(var21 > maxUp + 0.01)) {
                    if (!clear(var0, var14, var15, var16, var16 + 1.8)) {
                        return -1.0;
                    }

                    if (!clear(var0, (int)Math.floor(var1.x), (int)Math.floor(var1.z), var3, var16 + 1.8)) {
                        return -1.0;
                    }

                    return var12;
                }

                return -1.0;
            }
        }

        return -1.0;
    }

    private static boolean passable(BlockGetter var0, int var1, int var2, double var3, double var5, double var7) {
        if (clear(var0, var1, var2, var3 + STEP, var3 + 1.8)) {
            return true;
        } else {
            BlockPos var9 = new BlockPos(var1, (int)Math.floor(var3 + 0.01) + 1, var2);
            return stairUp(var0, var9, var5, var7) && clear(var0, var1, var2, var9.getY(), var9.getY() + 1.8);
        }
    }

    private static Walker.Cell gapJump(BlockGetter var0, Walker.Cell var1, int var2, int var3, int var4, Long2ObjectOpenHashMap<Walker.Cell> var5) {
        BlockPos var6 = var1.pos;
        double var7 = var1.floor;
        double var9 = var7 + 1.8 + (high() ? jumpH : 1.1);

        for (int var11 = 1; var11 <= var4; var11++) {
            int var12 = var6.getX() + var2 * var11;
            int var13 = var6.getZ() + var3 * var11;

            for (int var14 = 0; var14 >= -1; var14--) {
                Walker.Cell var15 = cell(var0, var5, var12, var6.getY() + var14, var13);
                if (!Double.isNaN(var15.floor) && !water(var0, var15.pos) && !lava(var0, var15.pos)) {
                    return null;
                }
            }

            if (!clear(var0, var12, var13, var7 - 0.01, var9)) {
                return null;
            }
        }

        if (!clear(var0, var6.getX(), var6.getZ(), var7, var9)) {
            return null;
        } else {
            int var18 = var6.getX() + var2 * (var4 + 1);
            int var19 = var6.getZ() + var3 * (var4 + 1);

            for (int var20 = 0; var20 >= -2; var20--) {
                Walker.Cell var21 = cell(var0, var5, var18, var6.getY() + var20, var19);
                BlockPos var22 = var21.pos;
                double var16 = var21.floor;
                if (!Double.isNaN(var16)) {
                    if (!water(var0, var22) && !lava(var0, var22)) {
                        if (!(var16 > var7 + 0.05) && !(var16 < var7 - 1.5)) {
                            if (!clear(var0, var18, var19, var16, var9)) {
                                return null;
                            }

                            return var21;
                        }

                        return null;
                    }

                    return null;
                }
            }

            return null;
        }
    }

    private static boolean bad(BlockGetter var0, BlockPos var1, BlockState var2) {
        return var2.is(Blocks.COBWEB)
            || var2.is(Blocks.FIRE)
            || var2.is(Blocks.SOUL_FIRE)
            || var2.is(Blocks.SWEET_BERRY_BUSH)
            || var2.is(Blocks.POWDER_SNOW)
            || var2.is(Blocks.WITHER_ROSE)
            || var2.is(Blocks.CACTUS);
    }

    private static boolean stairUp(BlockGetter var0, BlockPos var1, double var2, double var4) {
        BlockState var6 = var0.getBlockState(var1.below());
        return var6.getBlock() instanceof StairBlock
            && var6.getValue(StairBlock.HALF) == Half.BOTTOM
            && var6.getValue(StairBlock.FACING).getStepX() * var2 + var6.getValue(StairBlock.FACING).getStepZ() * var4 > 0.5 * Math.hypot(var2, var4);
    }

    private static int nextCorner() {
        if (corners == null) {
            return -1;
        } else {
            for (int var0 = 0; var0 < corners.length; var0++) {
                if (corners[var0] >= idx) {
                    return var0;
                }
            }

            return -1;
        }
    }

    public static List<Vec3> waypoints(LocalPlayer var0) {
        ArrayList var1 = new ArrayList();
        if (path != null && route != null && route.size() >= 2) {
            var1.add(var0.position());
            var1.add(pointAt(routeS));

            for (int var2 = segAt(routeS) + 1; var2 < route.size(); var2++) {
                var1.add(route.get(var2));
            }

            return var1;
        } else {
            return var1;
        }
    }

    private static void buildRoute(BlockGetter var0, LocalPlayer var1) {
        route = new ArrayList<>();
        route.add(new Vec3(var1.getX(), groundY, var1.getZ()));
        if (corners != null) {
            for (int var5 : corners) {
                BlockPos var6 = path.get(var5);
                route.add(new Vec3(var6.getX() + 0.5, floorOr(var0, var6), var6.getZ() + 0.5));
            }
        }

        if (!partial && goal != null && within < 1.0) {
            Vec3 var7 = route.get(route.size() - 1);
            if (flat(var7, goal) < 1.0 && flat(var7, goal) > 0.05 && Math.abs(var7.y - goal.y) < STEP && segClear(var0, var7, var7.y, goal)) {
                route.add(goal);
            }
        }

        if (route.size() < 2) {
            route.add(route.get(0));
        }

        gapSeg = new boolean[route.size()];
        if (corners != null) {
            for (int var8 = 0; var8 + 1 < route.size() && var8 < corners.length; var8++) {
                int var10 = corners[var8];
                if (var8 == 0) {
                    gapSeg[0] = var10 == 0 && flat(route.get(0), route.get(1)) >= 1.6 && !segClear(var0, route.get(0), groundY, route.get(1));
                } else {
                    gapSeg[var8] = var10 == corners[var8 - 1] + 1
                        && flat(Vec3.atBottomCenterOf(path.get(var10 - 1)), Vec3.atBottomCenterOf(path.get(var10))) >= 1.9;
                }
            }
        }

        cum = new double[route.size()];

        for (int var9 = 1; var9 < route.size(); var9++) {
            cum[var9] = cum[var9 - 1] + flat(route.get(var9 - 1), route.get(var9));
        }

        routeS = 0.0;
    }

    private static int segAt(double var0) {
        int var2 = route.size() - 1;

        for (int var3 = 0; var3 < var2; var3++) {
            if (var0 <= cum[var3 + 1]) {
                return var3;
            }
        }

        return Math.max(0, var2 - 1);
    }

    private static Vec3 pointAt(double var0) {
        int var2 = segAt(var0);
        Vec3 var3 = route.get(var2);
        Vec3 var4 = route.get(Math.min(route.size() - 1, var2 + 1));
        double var5 = cum[Math.min(cum.length - 1, var2 + 1)] - cum[var2];
        double var7 = var5 < 1.0E-6 ? 1.0 : Math.clamp((var0 - cum[var2]) / var5, 0.0, 1.0);
        return new Vec3(var3.x + (var4.x - var3.x) * var7, var3.y + (var4.y - var3.y) * var7, var3.z + (var4.z - var3.z) * var7);
    }

    private static int[] smooth(BlockGetter var0, Vec3 var1, List<BlockPos> var2) {
        int var3 = var2.size();
        if (var3 == 0) {
            return new int[0];
        } else {
            double[] var4 = new double[var3];

            for (int var5 = 0; var5 < var3; var5++) {
                var4[var5] = floorOr(var0, var2.get(var5));
            }

            ArrayList<Integer> var18 = new ArrayList<>();
            Vec3 var6 = var1;
            double var7 = var1.y;
            int var9 = -1;

            while (var9 < var3 - 1) {
                int var10 = far(var0, var2, var6, var7, var9, 0.6);
                int var11 = far(var0, var2, var6, var7, var9, 0.281);
                int var12 = var10 > var9 + 1 && var11 <= var10 + 3 ? var10 : var11;
                if (var12 <= var9 + 1) {
                    var12 = far(var0, var2, var6, var7, var9, 0.28);
                }

                var18.add(var12);
                var9 = var12;
                var6 = Vec3.atBottomCenterOf(var2.get(var12));
                var7 = var4[var12];
            }

            boolean var19 = true;

            while (var19 && var18.size() > 1) {
                var19 = false;

                for (int var20 = 0; var20 < var18.size() - 1; var20++) {
                    Vec3 var21 = var20 == 0 ? var1 : Vec3.atBottomCenterOf(var2.get(var18.get(var20 - 1)));
                    double var13 = var20 == 0 ? var1.y : var4[var18.get(var20 - 1)];
                    Vec3 var15 = Vec3.atBottomCenterOf(var2.get(var18.get(var20)));
                    Vec3 var16 = Vec3.atBottomCenterOf(var2.get(var18.get(var20 + 1)));
                    float var17 = Math.abs(Rotator.wrap(Rotator.anglesTo(var15, var16)[0] - Rotator.anglesTo(var21, var15)[0]));
                    if (segClear(var0, var21, var13, var16, 0.6) || var17 < 15.0F && segClear(var0, var21, var13, var16, 0.281)) {
                        var18.remove(var20);
                        var19 = true;
                        break;
                    }
                }
            }

            return var18.stream().mapToInt(Integer::intValue).toArray();
        }
    }

    private static int far(BlockGetter var0, List<BlockPos> var1, Vec3 var2, double var3, int var5, double var6) {
        for (int var8 = Math.min(var1.size() - 1, var5 + 40); var8 > var5 + 1; var8--) {
            if (segClear(var0, var2, var3, Vec3.atBottomCenterOf(var1.get(var8)), var6)) {
                return var8;
            }
        }

        return var5 + 1;
    }

    private static double wallCost(BlockGetter var0, BlockPos var1, double var2) {
        if (Double.isNaN(var2)) {
            return 0.0;
        } else {
            double var4 = 0.0;

            for (int var6 = -1; var6 <= 1; var6++) {
                for (int var7 = -1; var7 <= 1; var7++) {
                    if (var6 != 0 || var7 != 0) {
                        if (!clear(var0, var1.getX() + var6, var1.getZ() + var7, var2 + STEP, var2 + 1.8)) {
                            var4 += var6 != 0 && var7 != 0 ? 0.12 : 0.25;
                        } else if (deep(var0, var1.getX() + var6 + 0.5, var1.getZ() + var7 + 0.5, var2)) {
                            var4 += var6 != 0 && var7 != 0 ? 0.3 : 0.6;
                        }
                    }
                }
            }

            return var4;
        }
    }

    private static boolean segClear(BlockGetter var0, Vec3 var1, double var2, Vec3 var4) {
        return segClear(var0, var1, var2, var4, 0.28);
    }

    private static boolean segClear(BlockGetter var0, Vec3 var1, double var2, Vec3 var4, double var5) {
        double var7 = flat(var1, var4);
        if (var7 < 0.001) {
            return true;
        } else {
            int var9 = Math.max(2, (int)Math.ceil(var7 / 0.25));
            double var10 = var2;
            double var12 = (var4.x - var1.x) / var7;
            double var14 = (var4.z - var1.z) / var7;

            for (int var16 = 1; var16 <= var9; var16++) {
                double var17 = var1.x + (var4.x - var1.x) * var16 / var9;
                double var19 = var1.z + (var4.z - var1.z) * var16 / var9;
                double var21 = floorNear(var0, var17, var19, var10);
                if (Double.isNaN(var21)) {
                    BlockPos var23 = BlockPos.containing(var17, Math.floor(var10 + 0.01) + 1.0, var19);
                    if (stairUp(var0, var23, var12, var14)) {
                        var21 = floor(var0, var23);
                    }
                }

                if (Double.isNaN(var21)) {
                    return false;
                }

                BlockPos var31 = BlockPos.containing(var17, var21 + 0.01, var19);
                if (surface(var0, var31, var21) > 1.3) {
                    return false;
                }

                if (lava(var0, var31) || lava(var0, var31.above()) || lava(var0, var31.below())) {
                    return false;
                }

                var10 = var21;
                boolean var24 = var5 > 0.28 && var7 * var16 / var9 > 1.5 && var7 * (var9 - var16) / var9 > 1.5;
                double var25 = Math.max(var5, 0.55);

                for (byte var27 = -1; var27 <= 1; var27 = (byte)(var27 + 2)) {
                    for (byte var28 = -1; var28 <= 1; var28 = (byte)(var28 + 2)) {
                        int var29 = (int)Math.floor(var17 + var27 * var5);
                        int var30 = (int)Math.floor(var19 + var28 * var5);
                        if (!passable(var0, var29, var30, var21, var12, var14)) {
                            return false;
                        }

                        if (var24 && deep(var0, var17 + var27 * var25, var19 + var28 * var25, var21)) {
                            return false;
                        }
                    }
                }
            }

            return true;
        }
    }

    private static double floorNear(BlockGetter var0, double var1, double var3, double var5) {
        int var7 = (int)Math.floor(var1);
        int var8 = (int)Math.floor(var3);
        int var9 = (int)Math.floor(var5 + 0.01);
        double var10 = Double.NaN;

        for (int var12 = 1; var12 >= -1; var12--) {
            double var13 = floor(var0, new BlockPos(var7, var9 + var12, var8));
            if (!Double.isNaN(var13)
                && !(var13 - var5 > STEP)
                && !(var5 - var13 > 1.0)
                && (Double.isNaN(var10) || Math.abs(var13 - var5) < Math.abs(var10 - var5))) {
                var10 = var13;
            }
        }

        return var10;
    }

    private static boolean straightClear(BlockGetter var0, LocalPlayer var1, BlockPos var2) {
        double var3 = floor(var0, var2);
        if (!Double.isNaN(var3) && !(Math.abs(var3 - var1.getY()) > 0.01)) {
            Vec3 var5 = var1.position();
            Vec3 var6 = Vec3.atBottomCenterOf(var2);
            double var7 = flat(var5, var6);
            int var9 = Math.max(2, (int)Math.ceil(var7 / 0.25));

            for (int var10 = 1; var10 <= var9; var10++) {
                double var11 = var5.x + (var6.x - var5.x) * var10 / var9;
                double var13 = var5.z + (var6.z - var5.z) * var10 / var9;

                for (byte var15 = -1; var15 <= 1; var15 = (byte)(var15 + 2)) {
                    for (byte var16 = -1; var16 <= 1; var16 = (byte)(var16 + 2)) {
                        int var17 = (int)Math.floor(var11 + var15 * 0.28);
                        int var18 = (int)Math.floor(var13 + var16 * 0.28);
                        if (!clear(var0, var17, var18, var3, var3 + 1.8)) {
                            return false;
                        }

                        BlockPos var19 = BlockPos.containing(var17, var3 + 0.01, var18);
                        double var20 = floor(var0, var19);
                        if ((Double.isNaN(var20) || Math.abs(var20 - var3) > 0.01) && var15 == 1 && var16 == 1) {
                            BlockPos var22 = BlockPos.containing(var11, var3 + 0.01, var13);
                            double var23 = floor(var0, var22);
                            if (Double.isNaN(var23) || Math.abs(var23 - var3) > 0.01) {
                                return false;
                            }
                        }
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    private static boolean lava(BlockGetter var0, BlockPos var1) {
        return var0.getFluidState(var1).is(FluidTags.LAVA);
    }

    private static boolean water(BlockGetter var0, BlockPos var1) {
        return var0.getFluidState(var1).is(FluidTags.WATER);
    }

    private static final class Cell {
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

    private record Node(Walker.Cell c, double g, double f) {
    }

    public static enum Status {
        WALKING,
        ARRIVED,
        FAILED;
    }
}
