package com.ryclient.mining;

import com.ryclient.fish.config.ModConfig;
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

/** Learns your own mining pace and turn speed. */
public final class MinerLearning {
    private MinerLearning() {
    }

    public static float turnSpeed() {
        ModConfig.MineProfile var0 = learned();
        if (var0 == null) {
            return 1.0F;
        } else {
            ModConfig.Profile var1 = Rotator.learned();
            double var2 = var1 != null ? var1.b : 115.0;
            return (float)Math.clamp(var2 / Math.max(20.0, var0.b), 0.5, 2.0);
        }
    }

    public static ModConfig.MineProfile learned() {
        if (!Miner.cfg().learn) {
            return null;
        } else {
            ModConfig.MineProfile var0 = profile(false);
            return var0 != null && var0.samples >= 10 ? var0 : null;
        }
    }

    public static ModConfig.MineProfile profile(boolean var0) {
        String var1 = Rotator.profileName();
        ModConfig.MineProfile var2 = Miner.cfg().profiles.get(var1);
        if (var2 == null && var0) {
            var2 = new ModConfig.MineProfile();
            Miner.cfg().profiles.put(var1, var2);
        }

        return var2;
    }

    static void learnTick(Minecraft var0, LocalPlayer var1) {
        long var2 = System.currentTimeMillis();
        float var4 = var1.getYRot();
        float var5 = var1.getXRot();
        float var6 = (float)Math.hypot(Miner.wrap(var4 - Miner.lYaw), var5 - Miner.lPitch);
        Miner.lYaw = var4;
        Miner.lPitch = var5;
        if (var0.gui.screen() != null) {
            Miner.lMining = null;
            Miner.lBrokeAt = 0L;
        } else {
            if (Miner.lMining != null && MinerTargets.kind(var0.level.getBlockState(Miner.lMining)) != Miner.lKind) {
                if (Miner.lHoldTicks >= 3) {
                    Miner.lBrokeAt = var2;
                    Miner.lTurnAt = 0L;
                    Miner.lBrokeYaw = var4;
                    Miner.lBrokePitch = var5;
                }

                Miner.lMining = null;
            }

            if (Miner.lBrokeAt > 0L && Miner.lTurnAt == 0L && var6 > 0.3F) {
                Miner.lTurnAt = var2 - 25L;
            }

            if (Miner.lBrokeAt > 0L && var2 - Miner.lBrokeAt > 3000L) {
                Miner.lBrokeAt = 0L;
            }

            boolean var7 = var0.options.keyAttack.isDown();
            BlockPos var8 = var0.hitResult instanceof BlockHitResult var9 && var9.getType() == Type.BLOCK ? var9.getBlockPos() : null;
            int var21 = var8 == null ? -1 : MinerTargets.kind(var0.level.getBlockState(var8));
            if (var7 && var21 >= 0) {
                if (!var8.equals(Miner.lMining)) {
                    if (Miner.lBrokeAt > 0L && Miner.lTurnAt > 0L) {
                        double var22 = Math.hypot(Miner.wrap(var4 - Miner.lBrokeYaw), var5 - Miner.lBrokePitch);
                        double var12 = Miner.lTurnAt - Miner.lBrokeAt;
                        double var14 = var2 - Miner.lTurnAt;
                        BlockHitResult var16 = (BlockHitResult)var0.hitResult;
                        Vec3 var17 = Vec3.atLowerCornerOf(var16.getDirection().getUnitVec3i());
                        Vec3 var18 = Vec3.atCenterOf(var8).add(var17.scale(0.5));
                        double var19 = var16.getLocation().distanceTo(var18);
                        learnSwitch(var12, var22, var14, var19);
                    }

                    Miner.lBrokeAt = 0L;
                    Miner.lMining = var8.immutable();
                    Miner.lKind = var21;
                    Miner.lHoldTicks = 0;
                } else {
                    Miner.lHoldTicks++;
                    if (var6 < 3.0F) {
                        Miner.lDriftSum += var6;
                        Miner.lDriftN++;
                    }
                }
            } else if (Miner.lMining != null && !var7) {
                Miner.lMining = null;
            }
        }
    }

    static void learnSwitch(double var0, double var2, double var4, double var6) {
        if (!(var0 < 0.0) && !(var0 > 1500.0) && !(var4 < 30.0) && !(var4 > 1200.0)) {
            ModConfig.MineProfile var8 = profile(true);
            double var9 = Math.max(0.05, 1.0 / (var8.samples + 1));
            double var11 = Math.abs(var0 - var8.switchMs);
            var8.switchMs = var8.switchMs + (var0 - var8.switchMs) * var9;
            var8.switchSd = var8.switchSd + (Math.clamp(var11, 10.0, 400.0) - var8.switchSd) * var9;
            if (var2 > 2.0 && var2 < 90.0) {
                double var13 = Math.clamp((var4 - 70.0) / (Math.log(1.0 + var2 / 4.0) / Math.log(2.0)), 25.0, 400.0);
                var8.b = var8.b + (var13 - var8.b) * var9;
            }

            var8.spread = var8.spread + (Math.clamp(var6 * 0.8, 0.02, 0.38) - var8.spread) * var9;
            if (Miner.lDriftN > 10) {
                var8.drift = var8.drift + (Math.clamp(Miner.lDriftSum / Miner.lDriftN, 0.0, 1.0) - var8.drift) * var9;
                Miner.lDriftSum = 0.0;
                Miner.lDriftN = 0;
            }

            var8.samples++;
            if (var8.samples % 10 == 0) {
                ModConfig.get().save();
            }
        }
    }
}
