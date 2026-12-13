package com.ryclient.foraging;

import com.ryclient.RyClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager.*;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Draws marked trees and the current target in the world. */
public final class ForagerRender {
    private ForagerRender() {
    }

    static void drawTrees(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            long var1 = System.currentTimeMillis();
            if (var1 - Forager.shapesAt > 2000L) {
                Forager.shapesAt = var1;
                Forager.shapes.clear();
                if (!Forager.running) {
                    Forager.logs = TreeWhitelist.wanted();
                    Forager.level = var0.level;
                }

                for (ModConfig.TreeMark var4 : Forager.cfg().treeMarks) {
                    if (!(Math.hypot(var4.x - var0.player.getX(), var4.z - var0.player.getZ()) > 64.0)) {
                        HashSet var5 = new HashSet();

                        for (BlockPos var7 : BlockPos.betweenClosed(var4.x - 2, var4.y - 2, var4.z - 2, var4.x + 2, var4.y + 40, var4.z + 2)) {
                            if (!var5.contains(var7) && TreeScanner.isLog(var7)) {
                                var5.addAll(TreeScanner.connected(var7.immutable()));
                            }
                        }

                        TreeWhitelist.learn(var4, var5);
                        if (var5.isEmpty()) {
                            var5.add(new BlockPos(var4.x, var4.y, var4.z));
                        }

                        Forager.shapes.put(var4, outline(var5));
                    }
                }
            }

            Forager.shapes.forEach((var0x, var1x) -> {
                int var2 = treeColor();

                for (Vec3[] var4x : var1x) {
                    Gizmos.line(var4x[0], var4x[1], var2, 1.5F);
                }
            });
        }
    }

    public static int treeColor() {
        return Forager.cfg().treeMode == 1 ? -9508952 : (Forager.cfg().treeMode == 2 ? -495247 : -5197640);
    }

    static List<Vec3[]> outline(Set<BlockPos> var0) {
        ArrayList var1 = new ArrayList();

        for (Axis var5 : Axis.values()) {
            Direction var6 = Direction.fromAxisAndDirection(var5, AxisDirection.POSITIVE);
            Direction var7 = var5 == Axis.X ? Direction.UP : Direction.EAST;
            Direction var8 = var5 == Axis.Z ? Direction.UP : Direction.SOUTH;
            HashSet<BlockPos> var9 = new HashSet<>();

            for (BlockPos var11 : var0) {
                for (int var12 = 0; var12 < 4; var12++) {
                    BlockPos var13 = var11.relative(var7, var12 & 1).relative(var8, var12 >> 1);
                    boolean var14 = var0.contains(var13);
                    boolean var15 = var0.contains(var13.relative(var7, -1));
                    boolean var16 = var0.contains(var13.relative(var8, -1));
                    boolean var17 = var0.contains(var13.relative(var7, -1).relative(var8, -1));
                    int var18 = (var14 ? 1 : 0) + (var15 ? 1 : 0) + (var16 ? 1 : 0) + (var17 ? 1 : 0);
                    if (var18 == 1 || var18 == 3 || var18 == 2 && var14 == var17) {
                        var9.add(var13);
                    }
                }
            }

            for (BlockPos var20 : var9) {
                if (!var9.contains(var20.relative(var6, -1))) {
                    BlockPos var21 = var20;

                    while (var9.contains(var21)) {
                        var21 = var21.relative(var6);
                    }

                    var1.add(new Vec3[]{Vec3.atLowerCornerOf(var20), Vec3.atLowerCornerOf(var21)});
                }
            }
        }

        return var1;
    }

    public static void draw() {
        if (Forager.cfg().treeOutline && RyClient.config().moduleOn("FORAGING")) {
            drawTrees(Minecraft.getInstance());
        }

        if (Forager.running) {
            if ((Forager.phase == Forager.Phase.CHOP || Forager.phase == Forager.Phase.THROW) && Forager.shot != null) {
                Gizmos.cuboid(Forager.shot.pos(), GizmoStyle.strokeAndFill(-9508952, 2.0F, 544139176));
            } else if (Forager.phase == Forager.Phase.WALK && Forager.spot != null) {
                Gizmos.cuboid(Forager.spot, GizmoStyle.stroke(-340971, 2.0F));
            }
        }
    }
}
