package com.ryclient.mining;

import com.ryclient.fish.player.PlayerActions;
import com.ryclient.mining.Miner.*;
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

/** Using Mining Speed Boost and tracking when it runs out. */
public final class MiningSpeedBoost {
    private MiningSpeedBoost() {
    }

    static void msb(Minecraft var0, LocalPlayer var1, long var2) {
        Miner.attack(var0, false);
        Miner.status = "Using Mining Speed Boost";
        Miner.msbTicks++;
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        if (Miner.msbStep == 0 && Miner.msbTicks >= 4 + var4.nextInt(3)) {
            PlayerActions.useHeldItem(var0, var1);
            Miner.msbReadyAt = var2 + 60000L;
            Miner.msbStep = 1;
            Miner.msbTicks = 0;
        } else if (Miner.msbStep == 1 && Miner.msbTicks >= 4 + var4.nextInt(3)) {
            Miner.phase = Miner.target != null && MinerTargets.kind(var0.level.getBlockState(Miner.target)) == Miner.targetKind ? Miner.Phase.MINE : Miner.Phase.PICK;
            Miner.heldTicks = 0;
            if (Miner.phase == Miner.Phase.MINE) {
                Miner.status = "Mining " + Miner.name(Miner.targetKind);
            }
        }
    }

    public static void onParticle(ParticleOptions var0, double var1, double var3, double var5) {
        if (Miner.running && Miner.cfg().precision && Miner.phase == Miner.Phase.MINE && Miner.target != null && Miner.heldTicks > 0 && var0.getType() == ParticleTypes.CRIT) {
            Vec3 var7 = new Vec3(var1, var3, var5);
            AABB var8 = new AABB(Miner.target);
            if (var8.inflate(0.35).contains(var7)) {
                Direction var9 = Miner.aimFace;
                double var10 = Double.MAX_VALUE;
                Vec3 var12 = Vec3.atCenterOf(Miner.target);

                for (Direction var16 : Direction.values()) {
                    double var17 = Math.abs(var7.subtract(var12).dot(Vec3.atLowerCornerOf(var16.getUnitVec3i())) - 0.5);
                    if (var7.subtract(var12).dot(Vec3.atLowerCornerOf(var16.getUnitVec3i())) > 0.0 && var17 < var10) {
                        var10 = var17;
                        var9 = var16;
                    }
                }

                Vec3 var19 = Vec3.atLowerCornerOf(var9.getUnitVec3i());
                double var20 = 0.08;
                Vec3 var21 = new Vec3(
                    Math.clamp(var7.x, var8.minX + var20, var8.maxX - var20),
                    Math.clamp(var7.y, var8.minY + var20, var8.maxY - var20),
                    Math.clamp(var7.z, var8.minZ + var20, var8.maxZ - var20)
                );
                Vec3 var23 = var12.add(var19.scale(0.499));
                var21 = var21.add(var19.scale(var23.subtract(var21).dot(var19)));
                LocalPlayer var18 = Minecraft.getInstance().player;
                if (var18 != null && MinerTargets.seen(Minecraft.getInstance(), var18, Miner.target, var21)) {
                    Miner.aim = var21;
                    Miner.aimFace = var9;
                    Miner.precisionAim = true;
                }
            }
        }
    }
}
