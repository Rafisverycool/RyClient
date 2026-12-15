package com.ryclient.pathfinding;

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

/** Turns a block path into a smooth line of corners to walk along. */
public final class PathSmoother {
    private PathSmoother() {
    }

    static int straightAhead(LocalPlayer var0) {
        if (Walker.path != null && Walker.idx < Walker.path.size()) {
            BlockPos var1 = Walker.path.get(Walker.idx);
            int var2 = 1;
            int var3 = 0;
            int var4 = 0;

            for (int var5 = Walker.idx + 1; var5 < Walker.path.size(); var5++) {
                BlockPos var6 = Walker.path.get(var5);
                BlockPos var7 = Walker.path.get(var5 - 1);
                if (var6.getY() != var1.getY()) {
                    break;
                }

                int var8 = var6.getX() - var7.getX();
                int var9 = var6.getZ() - var7.getZ();
                if (var5 > Walker.idx + 1 && (var8 != var3 || var9 != var4)) {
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

    static boolean headroom(BlockGetter var0, LocalPlayer var1) {
        double var2 = Math.max(3.0, Walker.jumpH + 1.8);
        if (!PathSearch.clear(var0, var1.getBlockX(), var1.getBlockZ(), var1.getY(), var1.getY() + var2)) {
            return false;
        } else {
            for (int var4 = Walker.idx; var4 < Walker.path.size() && var4 < Walker.idx + 4; var4++) {
                BlockPos var5 = Walker.path.get(var4);
                double var6 = PathSearch.floorOr(var0, var5);
                if (!PathSearch.clear(var0, var5.getX(), var5.getZ(), var6, var6 + var2)) {
                    return false;
                }
            }

            return true;
        }
    }

    static int nextCorner() {
        if (Walker.corners == null) {
            return -1;
        } else {
            for (int var0 = 0; var0 < Walker.corners.length; var0++) {
                if (Walker.corners[var0] >= Walker.idx) {
                    return var0;
                }
            }

            return -1;
        }
    }

    public static List<Vec3> waypoints(LocalPlayer var0) {
        ArrayList var1 = new ArrayList();
        if (Walker.path != null && Walker.route != null && Walker.route.size() >= 2) {
            var1.add(var0.position());
            var1.add(pointAt(Walker.routeS));

            for (int var2 = segAt(Walker.routeS) + 1; var2 < Walker.route.size(); var2++) {
                var1.add(Walker.route.get(var2));
            }

            return var1;
        } else {
            return var1;
        }
    }

    static void buildRoute(BlockGetter var0, LocalPlayer var1) {
        Walker.route = new ArrayList<>();
        Walker.route.add(new Vec3(var1.getX(), Walker.groundY, var1.getZ()));
        if (Walker.corners != null) {
            for (int var5 : Walker.corners) {
                BlockPos var6 = Walker.path.get(var5);
                Walker.route.add(new Vec3(var6.getX() + 0.5, PathSearch.floorOr(var0, var6), var6.getZ() + 0.5));
            }
        }

        if (!Walker.partial && Walker.goal != null && Walker.within < 1.0) {
            Vec3 var7 = Walker.route.get(Walker.route.size() - 1);
            if (PathSearch.flat(var7, Walker.goal) < 1.0 && PathSearch.flat(var7, Walker.goal) > 0.05 && Math.abs(var7.y - Walker.goal.y) < Walker.STEP && segClear(var0, var7, var7.y, Walker.goal)) {
                Walker.route.add(Walker.goal);
            }
        }

        if (Walker.route.size() < 2) {
            Walker.route.add(Walker.route.get(0));
        }

        Walker.gapSeg = new boolean[Walker.route.size()];
        if (Walker.corners != null) {
            for (int var8 = 0; var8 + 1 < Walker.route.size() && var8 < Walker.corners.length; var8++) {
                int var10 = Walker.corners[var8];
                if (var8 == 0) {
                    Walker.gapSeg[0] = var10 == 0 && PathSearch.flat(Walker.route.get(0), Walker.route.get(1)) >= 1.6 && !segClear(var0, Walker.route.get(0), Walker.groundY, Walker.route.get(1));
                } else {
                    Walker.gapSeg[var8] = var10 == Walker.corners[var8 - 1] + 1
                        && PathSearch.flat(Vec3.atBottomCenterOf(Walker.path.get(var10 - 1)), Vec3.atBottomCenterOf(Walker.path.get(var10))) >= 1.9;
                }
            }
        }

        Walker.cum = new double[Walker.route.size()];

        for (int var9 = 1; var9 < Walker.route.size(); var9++) {
            Walker.cum[var9] = Walker.cum[var9 - 1] + PathSearch.flat(Walker.route.get(var9 - 1), Walker.route.get(var9));
        }

        Walker.routeS = 0.0;
    }

    static int segAt(double var0) {
        int var2 = Walker.route.size() - 1;

        for (int var3 = 0; var3 < var2; var3++) {
            if (var0 <= Walker.cum[var3 + 1]) {
                return var3;
            }
        }

        return Math.max(0, var2 - 1);
    }

    static Vec3 pointAt(double var0) {
        int var2 = segAt(var0);
        Vec3 var3 = Walker.route.get(var2);
        Vec3 var4 = Walker.route.get(Math.min(Walker.route.size() - 1, var2 + 1));
        double var5 = Walker.cum[Math.min(Walker.cum.length - 1, var2 + 1)] - Walker.cum[var2];
        double var7 = var5 < 1.0E-6 ? 1.0 : Math.clamp((var0 - Walker.cum[var2]) / var5, 0.0, 1.0);
        return new Vec3(var3.x + (var4.x - var3.x) * var7, var3.y + (var4.y - var3.y) * var7, var3.z + (var4.z - var3.z) * var7);
    }

    static int[] smooth(BlockGetter var0, Vec3 var1, List<BlockPos> var2) {
        int var3 = var2.size();
        if (var3 == 0) {
            return new int[0];
        } else {
            double[] var4 = new double[var3];

            for (int var5 = 0; var5 < var3; var5++) {
                var4[var5] = PathSearch.floorOr(var0, var2.get(var5));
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

    static int far(BlockGetter var0, List<BlockPos> var1, Vec3 var2, double var3, int var5, double var6) {
        for (int var8 = Math.min(var1.size() - 1, var5 + 40); var8 > var5 + 1; var8--) {
            if (segClear(var0, var2, var3, Vec3.atBottomCenterOf(var1.get(var8)), var6)) {
                return var8;
            }
        }

        return var5 + 1;
    }

    /** You can walk from one spot straight to the other: nothing to go round, jump over or fall into. */
    public static boolean straight(BlockGetter level, Vec3 from, Vec3 to) {
        return Math.abs(to.y - from.y) <= 1.0 + PathSearch.flat(from, to) && segClear(level, from, from.y, to)
            && Math.abs(floorAlong(level, from, to) - to.y) < 1.1;
    }

    /** The height you end up at walking straight from one spot to the other (NaN: you can't). */
    private static double floorAlong(BlockGetter level, Vec3 from, Vec3 to) {
        int n = Math.max(2, (int)Math.ceil(PathSearch.flat(from, to) / 0.25));
        double y = from.y;
        for (int i = 1; i <= n; i++) {
            double f = floorNear(level, from.x + (to.x - from.x) * i / n, from.z + (to.z - from.z) * i / n, y);
            y = Double.isNaN(f) ? y : f;
        }
        return y;
    }

    static boolean segClear(BlockGetter var0, Vec3 var1, double var2, Vec3 var4) {
        return segClear(var0, var1, var2, var4, 0.28);
    }

    static boolean segClear(BlockGetter var0, Vec3 var1, double var2, Vec3 var4, double var5) {
        double var7 = PathSearch.flat(var1, var4);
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
                    if (PathSearch.stairUp(var0, var23, var12, var14)) {
                        var21 = PathSearch.floor(var0, var23);
                    }
                }

                if (Double.isNaN(var21)) {
                    return false;
                }

                BlockPos var31 = BlockPos.containing(var17, var21 + 0.01, var19);
                if (PathSearch.surface(var0, var31, var21) > 1.3) {
                    return false;
                }

                if (PathSearch.lava(var0, var31) || PathSearch.lava(var0, var31.above()) || PathSearch.lava(var0, var31.below())) {
                    return false;
                }

                var10 = var21;
                boolean var24 = var5 > 0.28 && var7 * var16 / var9 > 1.5 && var7 * (var9 - var16) / var9 > 1.5;
                double var25 = Math.max(var5, 0.55);

                for (byte var27 = -1; var27 <= 1; var27 = (byte)(var27 + 2)) {
                    for (byte var28 = -1; var28 <= 1; var28 = (byte)(var28 + 2)) {
                        int var29 = (int)Math.floor(var17 + var27 * var5);
                        int var30 = (int)Math.floor(var19 + var28 * var5);
                        if (!PathSearch.passable(var0, var29, var30, var21, var12, var14)) {
                            return false;
                        }

                        if (var24 && AotvTravel.deep(var0, var17 + var27 * var25, var19 + var28 * var25, var21)) {
                            return false;
                        }
                    }
                }
            }

            return true;
        }
    }

    static double floorNear(BlockGetter var0, double var1, double var3, double var5) {
        int var7 = (int)Math.floor(var1);
        int var8 = (int)Math.floor(var3);
        int var9 = (int)Math.floor(var5 + 0.01);
        double var10 = Double.NaN;

        for (int var12 = 1; var12 >= -1; var12--) {
            double var13 = PathSearch.floor(var0, new BlockPos(var7, var9 + var12, var8));
            if (!Double.isNaN(var13)
                && !(var13 - var5 > Walker.STEP)
                && !(var5 - var13 > 1.0)
                && (Double.isNaN(var10) || Math.abs(var13 - var5) < Math.abs(var10 - var5))) {
                var10 = var13;
            }
        }

        return var10;
    }

    static boolean straightClear(BlockGetter var0, LocalPlayer var1, BlockPos var2) {
        double var3 = PathSearch.floor(var0, var2);
        if (!Double.isNaN(var3) && !(Math.abs(var3 - var1.getY()) > 0.01)) {
            Vec3 var5 = var1.position();
            Vec3 var6 = Vec3.atBottomCenterOf(var2);
            double var7 = PathSearch.flat(var5, var6);
            int var9 = Math.max(2, (int)Math.ceil(var7 / 0.25));

            for (int var10 = 1; var10 <= var9; var10++) {
                double var11 = var5.x + (var6.x - var5.x) * var10 / var9;
                double var13 = var5.z + (var6.z - var5.z) * var10 / var9;

                for (byte var15 = -1; var15 <= 1; var15 = (byte)(var15 + 2)) {
                    for (byte var16 = -1; var16 <= 1; var16 = (byte)(var16 + 2)) {
                        int var17 = (int)Math.floor(var11 + var15 * 0.28);
                        int var18 = (int)Math.floor(var13 + var16 * 0.28);
                        if (!PathSearch.clear(var0, var17, var18, var3, var3 + 1.8)) {
                            return false;
                        }

                        BlockPos var19 = BlockPos.containing(var17, var3 + 0.01, var18);
                        double var20 = PathSearch.floor(var0, var19);
                        if ((Double.isNaN(var20) || Math.abs(var20 - var3) > 0.01) && var15 == 1 && var16 == 1) {
                            BlockPos var22 = BlockPos.containing(var11, var3 + 0.01, var13);
                            double var23 = PathSearch.floor(var0, var22);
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
}
