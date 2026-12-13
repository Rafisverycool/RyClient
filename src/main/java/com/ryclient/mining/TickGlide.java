package com.ryclient.mining;

import com.ryclient.core.Ping;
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

/** Break timing: learns how long each block takes, leaves early by your ping and spots insta-minable blocks. */
public final class TickGlide {
    private TickGlide() {
    }

    public static int reclickAfter(double var0, int var2, int var3) {
        double var4 = var0 > 0.0 ? Math.clamp(var0 * 2.5, 30.0, (double)Math.max(30, var2)) : var2;
        return (int)var4 << Math.min(var3, 5);
    }

    static void broke(BlockPos var0, int var1, int var2, int var3, boolean var4) {
        Miner.mined++;
        Miner.minedKind[var1]++;
        if (var1 == 3) {
            Miner.titaniumMined++;
        }

        Miner.skipOnce.clear();
        if (var2 == 3) {
            Miner.skipOnce.add(var0.immutable());
        }

        if (var3 > 0) {
            int var5 = var1 + (var4 ? 5 : 0);
            double var6 = Math.max(0.2, 1.0 / (Miner.tookN[var5] + 1));
            Miner.took[var5] = Miner.tookN[var5] == 0 ? var3 : Miner.took[var5] + (var3 - Miner.took[var5]) * var6;
            Miner.tookN[var5]++;
        }
    }

    static void checkLeft(Minecraft var0, long var1) {
        if (!Miner.left.isEmpty()) {
            Iterator var3 = Miner.left.entrySet().iterator();

            while (var3.hasNext()) {
                Entry var4 = (Entry)var3.next();
                Miner.Left var5 = (Miner.Left)var4.getValue();
                BlockState var6 = var0.level.getBlockState((BlockPos)var4.getKey());
                int var7 = MinerTargets.kind(var6);
                if (var7 != var5.kind() || var6.getBlock() != var5.block()) {
                    broke((BlockPos)var4.getKey(), var5.kind(), var7, 0, var5.msb());
                    var3.remove();
                } else if (var1 > var5.until()) {
                    int var8 = var5.kind() + (var5.msb() ? 5 : 0);
                    Miner.took[var8]++;
                    if (Miner.again == null) {
                        Miner.again = (BlockPos)var4.getKey();
                    }

                    var3.remove();
                }
            }
        }
    }

    static void checkPending(Minecraft var0, long var1) {
        if (!Miner.pending.isEmpty()) {
            Iterator var3 = Miner.pending.entrySet().iterator();

            while (var3.hasNext()) {
                Entry var4 = (Entry)var3.next();
                Miner.Pending var5 = (Miner.Pending)var4.getValue();
                BlockState var6 = var0.level.getBlockState((BlockPos)var4.getKey());
                if (MinerTargets.kind(var6) == var5.kind() && var6.getBlock() == var5.block()) {
                    if (Miner.again == null) {
                        Miner.again = (BlockPos)var4.getKey();
                    }

                    var3.remove();
                } else if (var1 > var5.until()) {
                    broke((BlockPos)var4.getKey(), var5.kind(), MinerTargets.kind(var6), var5.ticks(), var5.msb());
                    var3.remove();
                }
            }
        }
    }

    public static int glideTicks() {
        return !(Miner.tps < 17.5) && pingMs() <= 350 ? Math.max(0, (int)Math.round(pingMs() * Miner.tps / 1000.0) + Miner.cfg().glideOffset) : 0;
    }

    public static int pingMs() {
        return Ping.ms();
    }

    public static double tps() {
        return Miner.tps;
    }

    public static void onServerTime(long var0) {
        long var2 = System.currentTimeMillis();
        if (Miner.lastTimeMs > 0L && var2 - Miner.lastTimeMs > 400L && var0 > Miner.lastTimeGame) {
            double var4 = Math.clamp((var0 - Miner.lastTimeGame) * 1000.0 / (var2 - Miner.lastTimeMs), 0.0, 20.0);
            Miner.tps = Miner.tps + (var4 - Miner.tps) * 0.3;
        }

        Miner.lastTimeGame = var0;
        Miner.lastTimeMs = var2;
    }

    /** Blocks of this kind break in a tick or two (learned while mining): no pause, attack stays down, fast sweeps. */
    public static boolean insta(int kind) {
        if (!Miner.cfg().instaFast || kind < 0) {
            return false;
        }
        int i = kind + (Miner.msbActive() ? 5 : 0);
        if (i >= Miner.took.length) {
            return false;
        }
        return Miner.tookN[i] >= 2 && Miner.took[i] <= 2.5;
    }
}
