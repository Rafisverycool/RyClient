package com.ryclient.pathfinding;

import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcWiki;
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

/** Ray casting for etherwarp: where a warp from here would land. */
public final class EtherRay {
    private EtherRay() {
    }

    public static double eyeHeight(Minecraft var0) {
        String var1 = NpcFinder.area(var0);
        if (var1 == null) {
            return 1.27;
        } else {
            String var2 = var1.toLowerCase(Locale.ROOT);
            if (EtherPlan.MODERN.contains(var2)) {
                return 1.27;
            } else {
                String var3 = NpcWiki.zoneIsland().get(var1);
                return var3 != null && EtherPlan.MODERN.contains(var3.toLowerCase(Locale.ROOT)) ? 1.27 : 1.54;
            }
        }
    }

    public static Vec3 eyeOn(BlockPos var0, double var1) {
        return new Vec3(var0.getX() + 0.5, var0.getY() + 1 + var1, var0.getZ() + 0.5);
    }

    public static boolean landing(BlockGetter var0, BlockPos var1) {
        BlockState var2 = var0.getBlockState(var1);
        if (var2.getBlock() instanceof LeavesBlock || var2.is(net.minecraft.tags.BlockTags.LOGS) && !com.ryclient.hunting.Hunter.running()) {
            return false; // never warp onto leaves or tree branches (logs): they're hollow underneath and you get stuck in the canopy
        }
        return !var2.getCollisionShape(var0, var1).isEmpty() && var2.getFluidState().isEmpty()
            ? var0.getBlockState(var1.above()).getCollisionShape(var0, var1.above()).isEmpty()
                && var0.getBlockState(var1.above(2)).getCollisionShape(var0, var1.above(2)).isEmpty()
                && var0.getFluidState(var1.above()).isEmpty()
            : false;
    }

    public static void dead(BlockPos var0) {
        EtherPlan.DEAD.put(var0.immutable(), System.currentTimeMillis() + 60000L);
    }

    static boolean isDead(BlockPos var0) {
        Long var1 = EtherPlan.DEAD.get(var0);
        if (var1 == null) {
            return false;
        } else if (var1 > System.currentTimeMillis()) {
            return true;
        } else {
            EtherPlan.DEAD.remove(var0, var1);
            return false;
        }
    }

    public static BlockPos cast(BlockGetter var0, Entity var1, Vec3 var2, float var3, float var4, double var5) {
        Vec3 var7 = var2.add(dir(var3, var4).scale(var5));
        BlockHitResult var8 = var0.clip(
            var1 == null
                ? new ClipContext(var2, var7, Block.OUTLINE, Fluid.NONE, CollisionContext.empty())
                : new ClipContext(var2, var7, Block.OUTLINE, Fluid.NONE, var1)
        );
        return var8.getType() == Type.BLOCK ? var8.getBlockPos().immutable() : null;
    }

    static Vec3 dir(float var0, float var1) {
        float var2 = var0 * (float) (Math.PI / 180.0);
        float var3 = var1 * (float) (Math.PI / 180.0);
        return new Vec3(-Mth.sin(var2) * Mth.cos(var3), -Mth.sin(var3), Mth.cos(var2) * Mth.cos(var3));
    }

    public static float[] angles(Vec3 var0, Vec3 var1) {
        double var2 = var1.x - var0.x;
        double var4 = var1.y - var0.y;
        double var6 = var1.z - var0.z;
        return new float[]{
            (float)(Mth.atan2(var6, var2) * 180.0 / (float) Math.PI) - 90.0F, (float)(-(Mth.atan2(var4, Math.hypot(var2, var6)) * 180.0 / (float) Math.PI))
        };
    }

    public static double crouchedEyeHeight(LocalPlayer player) {
        return player.getEyeHeight(Pose.CROUCHING);
    }

    public static boolean hasCrouchedPose(LocalPlayer player) {
        return player.isShiftKeyDown() && player.getPose() == Pose.CROUCHING;
    }

    public static BlockPos predict(BlockGetter world, Vec3 eye, float yaw, float pitch, double range) {
        return EtherwarpPrediction.predict(world, eye, dir(yaw, pitch).scale(range));
    }

    public static boolean clearUseRay(Entity player, Vec3 eye, float yaw, float pitch) {
        if (player instanceof LocalPlayer local) {
            Vec3 ray = dir(yaw, pitch).scale(local.entityInteractionRange());
            Vec3 end = eye.add(ray);
            AABB area = new AABB(eye, end).inflate(1.0);
            return ProjectileUtil.getEntityHitResult(player, eye, end, area, entity -> !entity.isSpectator() && entity.isPickable(), ray.lengthSqr()) == null;
        } else {
            return true;
        }
    }
}
