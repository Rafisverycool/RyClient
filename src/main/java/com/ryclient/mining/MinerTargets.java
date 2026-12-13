package com.ryclient.mining;

import com.ryclient.core.Nuker;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.mining.Miner.*;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/** Which block to mine next: kinds, priority and whether it can be seen and reached. */
public final class MinerTargets {
    private MinerTargets() {
    }

    public static int kind(BlockState var0) {
        if (Miner.mode == Miner.Mode.CUSTOM) {
            return Miner.customList.contains(var0.getBlock()) ? 4 : -1;
        } else if (var0.is(Blocks.WOOL.pick(DyeColor.LIGHT_BLUE))) {
            return 0;
        } else if (var0.is(Blocks.PRISMARINE) || var0.is(Blocks.PRISMARINE_BRICKS)) {
            return 1;
        } else if (!var0.is(Blocks.WOOL.pick(DyeColor.GRAY)) && !var0.is(Blocks.DYED_TERRACOTTA.pick(DyeColor.CYAN))) {
            return var0.is(Blocks.POLISHED_DIORITE) ? 3 : -1;
        } else {
            return 2;
        }
    }

    static int rank(int var0, BlockState var1) {
        if (var0 == 4) {
            return Math.max(0, Miner.customList.indexOf(var1.getBlock()));
        } else {
            ModConfig.Mining var2 = Miner.cfg();
            if (var0 == 3) {
                return var2.titanium ? 0 : 5;
            } else {
                int var3 = Miner.msbActive() ? var2.msbPriority : var2.priority;
                return var0 == var3 ? 1 : 2 + var0;
            }
        }
    }

    public static List<Block> blocks(List<String> var0) {
        ArrayList var1 = new ArrayList();

        for (String var3 : var0) {
            Identifier var4 = Identifier.tryParse(var3);
            if (var4 != null) {
                BuiltInRegistries.BLOCK.getOptional(var4).ifPresent(var1xx -> {
                    if (var1xx != Blocks.AIR) {
                        var1.add(var1xx);
                    }
                });
            }
        }

        return var1;
    }

    static Miner.Target bestInReach(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = var1.getEyePosition();
        double var3 = Miner.mineReach(var1);
        int var5 = (int)Math.ceil(var3) + 1;
        BlockPos var6 = BlockPos.containing(var2);
        ArrayList<Object[]> var7 = new ArrayList<>();
        MutableBlockPos var8 = new MutableBlockPos();

        for (int var9 = -var5; var9 <= var5; var9++) {
            for (int var10 = -var5; var10 <= var5; var10++) {
                for (int var11 = -var5; var11 <= var5; var11++) {
                    var8.set(var6.getX() + var9, var6.getY() + var10, var6.getZ() + var11);
                    int var12 = kind(var0.level.getBlockState(var8));
                    if (var12 >= 0
                        && Miner.allow.test(var12)
                        && !Miner.skip.containsKey(var8)
                        && !Miner.left.containsKey(var8)
                        && !Miner.skipOnce.contains(var8)
                        && !(Vec3.atCenterOf(var8).distanceTo(var2) > var3 + 0.8)) {
                        float[] var13 = Rotator.anglesTo(var2, Vec3.atCenterOf(var8));
                        double var14 = Math.hypot(Miner.wrap(var13[0] - var1.getYRot()), var13[1] - var1.getXRot());
                        var7.add(new Object[]{var8.immutable(), var12, (double)rank(var12, var0.level.getBlockState(var8)) * Miner.cfg().priorityTurn + var14});
                    }
                }
            }
        }

        var7.sort((var0x, var1x) -> Double.compare((Double)var0x[2], (Double)var1x[2]));
        int var16 = 0;

        for (Object[] var18 : var7) {
            Miner.Target var19 = visible(var0, var1, (BlockPos)var18[0], (Integer)var18[1]);
            if (var19 != null) {
                return var19;
            }

            if (++var16 > 25) {
                break;
            }
        }

        return null;
    }

    static Miner.Target visible(Minecraft var0, LocalPlayer var1, BlockPos var2, int var3) {
        if (Nuker.mode() == Nuker.NUKER) {
            // RDBT style: only reach matters, not whether it can be seen
            Vec3 eye = var1.getEyePosition();
            Vec3 c = Vec3.atCenterOf(var2);
            if (c.distanceTo(eye) > Miner.mineReach(var1) + 0.8) {
                return null;
            }
            Direction f = Nuker.nearestFace(eye, var2);
            float[] a = Rotator.anglesTo(eye, c);
            return new Miner.Target(var2, var3, c, f, a[0], a[1]);
        }
        Vec3 var4 = var1.getEyePosition();
        double var5 = Miner.mineReach(var1);
        ModConfig.MineProfile var7 = MinerLearning.learned();
        double var8 = var7 != null ? var7.spread : 0.18;
        Vec3 var10 = Vec3.atCenterOf(var2);
        ArrayList<Direction> var11 = new ArrayList<>(List.of(Direction.values()));
        var11.sort((var2x, var3x) -> Double.compare(faceDist(var4, var10, var3x), faceDist(var4, var10, var2x)));

        for (Direction var13 : var11) {
            Vec3 var14 = Vec3.atLowerCornerOf(var13.getUnitVec3i());
            Vec3 var15 = var10.add(var14.scale(0.5));
            if (!(var4.subtract(var15).dot(var14) <= 0.05)) {
                BlockPos var16 = var2.relative(var13);
                if (!var0.level.getBlockState(var16).isCollisionShapeFullBlock(var0.level, var16)) {
                    for (int var17 = 0; var17 < 4; var17++) {
                        Vec3 var18 = nudge(var15, var13, var17 == 0 ? var8 : var8 * 0.5);
                        if (!(var18.distanceTo(var4) > var5)) {
                            BlockHitResult var19 = var0.level
                                .clip(
                                    new ClipContext(
                                        var4, var18.subtract(var14.scale(0.02)), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1
                                    )
                                );
                            if (var19.getType() == Type.BLOCK && var19.getBlockPos().equals(var2)) {
                                float[] var20 = Rotator.anglesTo(var4, var18);
                                return new Miner.Target(var2, var3, var18, var13, var20[0], var20[1]);
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    static boolean seen(Minecraft var0, LocalPlayer var1, BlockPos var2, Vec3 var3) {
        Vec3 var4 = var1.getEyePosition();
        if (var3.distanceTo(var4) > var1.blockInteractionRange()) {
            return false;
        } else {
            Vec3 var5 = var3.add(var3.subtract(var4).normalize().scale(0.05));
            BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
            return var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2);
        }
    }

    static double faceDist(Vec3 var0, Vec3 var1, Direction var2) {
        return var0.subtract(var1).dot(Vec3.atLowerCornerOf(var2.getUnitVec3i()));
    }

    static Vec3 nudge(Vec3 var0, Direction var1, double var2) {
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        Vec3 var5 = Vec3.atLowerCornerOf(var1.getUnitVec3i());
        Vec3 var6 = Vec3.atCenterOf(BlockPos.containing(var0.subtract(var5.scale(0.25))));
        double var7 = var0.x;
        double var9 = var0.y;
        double var11 = var0.z;
        if (var1.getAxis() != Axis.X) {
            var7 = Math.clamp(var7 + var4.nextGaussian() * var2, var6.x - 0.38, var6.x + 0.38);
        }

        if (var1.getAxis() != Axis.Y) {
            var9 = Math.clamp(var9 + var4.nextGaussian() * var2, var6.y - 0.38, var6.y + 0.38);
        }

        if (var1.getAxis() != Axis.Z) {
            var11 = Math.clamp(var11 + var4.nextGaussian() * var2, var6.z - 0.38, var6.z + 0.38);
        }

        return new Vec3(var7, var9, var11);
    }

    static BlockPos findFar(Minecraft var0, LocalPlayer var1) {
        int var2 = Miner.cfg().scanRange;
        BlockPos var3 = var1.blockPosition();
        BlockPos var4 = null;
        double var5 = Double.MAX_VALUE;
        MutableBlockPos var7 = new MutableBlockPos();

        for (int var8 = -var2; var8 <= var2; var8++) {
            for (int var9 = -var2; var9 <= var2; var9++) {
                if (var8 * var8 + var9 * var9 <= var2 * var2) {
                    for (int var10 = -12; var10 <= 12; var10++) {
                        var7.set(var3.getX() + var8, var3.getY() + var10, var3.getZ() + var9);
                        int var11 = kind(var0.level.getBlockState(var7));
                        if (var11 >= 0
                            && Miner.allow.test(var11)
                            && !Miner.skip.containsKey(var7)
                            && exposed(var0, var7)
                            && (Miner.anchor == null || !(var7.distSqr(Miner.anchor) > Miner.anchorR * Miner.anchorR))) {
                            double var12 = Math.sqrt(var8 * var8 + var10 * var10 * 2 + var9 * var9) + rank(var11, var0.level.getBlockState(var7)) * 3;
                            if (var12 < var5) {
                                var5 = var12;
                                var4 = var7.immutable();
                            }
                        }
                    }
                }
            }
        }

        return var4;
    }

    static BlockPos findBetter(Minecraft var0, LocalPlayer var1, int var2) {
        if (var2 <= 0) {
            return null;
        } else {
            Vec3 var3 = var1.getEyePosition();
            BlockPos var4 = var1.blockPosition();
            BlockPos var5 = null;
            double var6 = Double.MAX_VALUE;
            MutableBlockPos var8 = new MutableBlockPos();

            for (int var9 = -8; var9 <= 8; var9++) {
                for (int var10 = -8; var10 <= 8; var10++) {
                    for (int var11 = -3; var11 <= 5; var11++) {
                        var8.set(var4.getX() + var9, var4.getY() + var11, var4.getZ() + var10);
                        BlockState var12 = var0.level.getBlockState(var8);
                        int var13 = kind(var12);
                        int var14 = var13 < 0 ? 99 : rank(var13, var12);
                        if (var13 >= 0
                            && Miner.allow.test(var13)
                            && var14 < var2
                            && var14 <= (Miner.mode == Miner.Mode.CUSTOM ? 0 : 1)
                            && !Miner.skip.containsKey(var8)
                            && !Miner.left.containsKey(var8)
                            && !Miner.pending.containsKey(var8)
                            && !Miner.skipOnce.contains(var8)
                            && (Miner.anchor == null || !(var8.distSqr(Miner.anchor) > Miner.anchorR * Miner.anchorR))) {
                            double var15 = Vec3.atCenterOf(var8).distanceTo(var3);
                            if (!(var15 > 9.0) && exposed(var0, var8)) {
                                var15 += rank(var13, var12) * 1.5;
                                if (var15 < var6) {
                                    var6 = var15;
                                    var5 = var8.immutable();
                                }
                            }
                        }
                    }
                }
            }

            return var5;
        }
    }

    static boolean exposed(Minecraft var0, BlockPos var1) {
        for (Direction var5 : Direction.values()) {
            BlockPos var6 = var1.relative(var5);
            if (var0.level.getBlockState(var6).getCollisionShape(var0.level, var6).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    static boolean onTarget(Minecraft var0) {
        if (Nuker.on()) {
            return Nuker.on(var0, Miner.target);
        }
        return var0.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && var1.getBlockPos().equals(Miner.target);
    }
}
