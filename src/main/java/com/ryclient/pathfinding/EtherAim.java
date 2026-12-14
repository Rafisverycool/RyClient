package com.ryclient.pathfinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Where to aim on a block so the etherwarp lands where planned. */
public final class EtherAim {
    private EtherAim() {
    }

    public static float[] quickAim(BlockGetter world, Entity player, Vec3 eye, BlockPos block, double range) {
        return faceAim(world, player, eye, block, range, true);
    }

    static float[] faceAim(BlockGetter world, Entity player, Vec3 eye, BlockPos block, double range, boolean prediction) {
        Vec3 center = Vec3.atCenterOf(block);
        if (eye.distanceTo(center) > range + 1.0) {
            return null;
        } else {
            for (Direction face : Direction.values()) {
                Vec3 normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
                Vec3 point = center.add(normal.scale(0.49999));
                if (!(eye.subtract(point).dot(normal) <= 0.0)) {
                    float[] direction = EtherRay.angles(eye, point);
                    BlockPos hit = prediction
                        ? EtherRay.predict(world, eye, direction[0], direction[1], range)
                        : EtherRay.cast(world, player, eye, direction[0], direction[1], range);
                    if (block.equals(hit) && (!prediction || EtherRay.clearUseRay(player, eye, direction[0], direction[1]))) {
                        return direction;
                    }
                }
            }

            return prediction ? exposedAim(world, player, eye, block, range, center) : null;
        }
    }

    static float[] exposedAim(BlockGetter world, Entity player, Vec3 eye, BlockPos block, double range, Vec3 center) {
        float[] firstHit = null;

        for (Direction face : Direction.values()) {
            Vec3 normal = Vec3.atLowerCornerOf(face.getUnitVec3i());
            Vec3 middle = center.add(normal.scale(0.49999));
            if (!(eye.subtract(middle).dot(normal) <= 0.0)) {
                Vec3 across = face.getAxis().isVertical() ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
                Vec3 up = normal.cross(across);

                for (double x : EtherPlan.FACE_OFFSETS) {
                    for (double y : EtherPlan.FACE_OFFSETS) {
                        if (x != 0.0 || y != 0.0) {
                            float[] aim = EtherRay.angles(eye, middle.add(across.scale(x)).add(up.scale(y)));
                            if (block.equals(EtherRay.predict(world, eye, aim[0], aim[1], range)) && EtherRay.clearUseRay(player, eye, aim[0], aim[1])) {
                                if (firstHit == null) {
                                    firstHit = aim;
                                }

                                float margin = (float)Math.toDegrees(Math.atan2(0.055, eye.distanceTo(middle)));
                                if (block.equals(EtherRay.predict(world, eye, aim[0] - margin, aim[1], range))
                                    && block.equals(EtherRay.predict(world, eye, aim[0] + margin, aim[1], range))
                                    && block.equals(EtherRay.predict(world, eye, aim[0], aim[1] - margin, range))
                                    && block.equals(EtherRay.predict(world, eye, aim[0], aim[1] + margin, range))) {
                                    return aim;
                                }
                            }
                        }
                    }
                }
            }
        }

        return firstHit;
    }

    static float[] hopAim(BlockGetter world, Vec3 eye, BlockPos target, double range, boolean prediction) {
        return prediction ? faceAim(world, null, eye, target, range, true) : aim(world, null, eye, target, range);
    }

    public static float[] castAim(BlockGetter world, Entity player, Vec3 eye, BlockPos block, double range) {
        return faceAim(world, player, eye, block, range, false);
    }

    public static float[] aim(BlockGetter var0, Entity var1, Vec3 var2, BlockPos var3, double var4) {
        float[] var6 = null;
        double var7 = -1.0;
        double var9 = 0.0;
        Vec3 var11 = Vec3.atCenterOf(var3);
        if (var11.distanceTo(var2) > var4 + 1.0) {
            return null;
        } else {
            for (Direction var15 : Direction.values()) {
                Vec3 var16 = Vec3.atLowerCornerOf(var15.getUnitVec3i());
                Vec3 var17 = var11.add(var16.scale(0.5));
                if (!(var17.subtract(var2).dot(var16) >= 0.0)) {
                    Vec3 var18 = Math.abs(var16.y) > 0.5 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
                    Vec3 var19 = var16.cross(var18);

                    for (double var23 : EtherPlan.AIM_OFFSETS) {
                        for (double var28 : EtherPlan.AIM_OFFSETS) {
                            Vec3 var30 = var17.add(var18.scale(var23)).add(var19.scale(var28));
                            if (!(var30.distanceTo(var2) > var4)) {
                                float[] var31 = EtherRay.angles(var2, var30);
                                if (var3.equals(EtherRay.cast(var0, var1, var2, var31[0], var31[1], var4))) {
                                    double var32 = margin(var0, var1, var2, var31, var3, var4);
                                    double var34 = -(var23 * var23 + var28 * var28);
                                    if (var32 > var7 + 0.001 || Math.abs(var32 - var7) <= 0.001 && var34 > var9) {
                                        var7 = var32;
                                        var9 = var34;
                                        var6 = var31;
                                    }

                                    if (var7 >= 3.0 && var9 == 0.0) {
                                        return var6;
                                    }
                                }
                            }
                        }
                    }
                }
            }

            return var6;
        }
    }

    static double margin(BlockGetter var0, Entity var1, Vec3 var2, float[] var3, BlockPos var4, double var5) {
        double var7 = 0.0;
        double var9 = 3.0;
        if (ring(var0, var1, var2, var3, var4, var5, var9)) {
            return var9;
        } else {
            for (int var11 = 0; var11 < 5; var11++) {
                double var12 = (var7 + var9) / 2.0;
                if (ring(var0, var1, var2, var3, var4, var5, var12)) {
                    var7 = var12;
                } else {
                    var9 = var12;
                }
            }

            return var7;
        }
    }

    static boolean ring(BlockGetter var0, Entity var1, Vec3 var2, float[] var3, BlockPos var4, double var5, double var7) {
        for (int var9 = -1; var9 <= 1; var9++) {
            for (int var10 = -1; var10 <= 1; var10++) {
                if ((var9 != 0 || var10 != 0)
                    && !var4.equals(EtherRay.cast(var0, var1, var2, (float)(var3[0] + var9 * var7), (float)Mth.clamp(var3[1] + var10 * var7, -90.0, 90.0), var5))) {
                    return false;
                }
            }
        }

        return true;
    }
}
