package com.ryclient.foraging;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.mining.MinerTargets;
import com.ryclient.pathfinding.RouteLoader;
import com.ryclient.pathfinding.Routes;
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

/** Which trees to chop: the marked-tree list, /h forage tree commands and the type whitelist. */
public final class TreeWhitelist {
    private TreeWhitelist() {
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addCommand(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .then(RouteLoader.addStep(Routes.FORAGING, "walk")))
                .then(RouteLoader.addStep(Routes.FORAGING, "warp")))
            .then(treeCommand());
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> treeCommand() {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                            "tree"
                        )
                        .executes(var0 -> {
                            mark(Minecraft.getInstance(), 0);
                            return 1;
                        }))
                    .then(ClientCommands.literal("size").executes(var0 -> {
                        TreeScanner.sizeInfo(Minecraft.getInstance());
                        return 1;
                    })))
                .then(ClientCommands.literal("whitelist").executes(var0 -> {
                    mark(Minecraft.getInstance(), 1);
                    return 1;
                })))
            .then(ClientCommands.literal("blacklist").executes(var0 -> {
                mark(Minecraft.getInstance(), 2);
                return 1;
            }));
    }

    static void mark(Minecraft var0, int var1) {
        if (var0.player != null && var0.level != null) {
            if (!Forager.running) {
                Forager.logs = wanted();
                Forager.level = var0.level;
            }

            BlockHitResult var2 = RouteLoader.lookedAt(var0, var0.player, 60.0);
            Set<BlockPos> var3 = var2 == null ? Set.of() : treeAt(var2.getBlockPos());
            if (var3.isEmpty()) {
                AltarMacro.say(var0, ChatFormatting.RED, "No Forager.tree there. Look at its trunk, branches or TreeScanner.leaves(set to chop: " + Forager.TREES[Forager.cfg().trees] + ").");
            } else {
                boolean var4 = Forager.cfg().treeMarks.removeIf(var1x -> matches(var1x, var3));
                if (var1 < 0) {
                    AltarMacro.say(var0, var4 ? ChatFormatting.GRAY : ChatFormatting.RED, var4 ? "Tree unselected." : "That Forager.tree isn't selected.");
                } else {
                    int var5 = Integer.MAX_VALUE;
                    int var6 = 0;

                    for (BlockPos var8 : var3) {
                        var5 = Math.min(var5, var8.getY());
                    }

                    double var13 = 0.0;
                    double var9 = 0.0;

                    for (BlockPos var12 : var3) {
                        if (var12.getY() <= var5 + 3) {
                            var13 += var12.getX();
                            var9 += var12.getZ();
                            var6++;
                        }
                    }

                    ModConfig.TreeMark var14 = new ModConfig.TreeMark();
                    var14.x = (int)Math.round(var13 / var6);
                    var14.y = var5;
                    var14.z = (int)Math.round(var9 / var6);
                    Forager.cfg().treeMarks.add(var14);
                    learn(var14, var3);
                    if (var1 > 0) {
                        Forager.cfg().treeMode = var1;
                    }

                    int var15 = Forager.cfg().treeMarks.size();

                    AltarMacro.say(
                        var0,
                        ChatFormatting.GREEN,
                        "Tree selected ("
                            + var3.size()
                            + " Forager.logs, "
                            + Forager.SIZES[TreeScanner.size(var3.size())].toLowerCase(Locale.ROOT)
                            + "), "
                            + var15
                            + " in total. "
                            + switch (Forager.cfg().treeMode) {
                                case 1 -> "Whitelist: only selected trees are chopped.";
                                case 2 -> "Blacklist: selected trees are never chopped.";
                                default -> "Set \"Selected trees\" to whitelist or blacklist in the Foraging tab to use them.";
                            }
                    );
                }

                ModConfig.get().save();
                Forager.shapesAt = 0L;
            }
        }
    }

    static Set<BlockPos> treeAt(BlockPos var0) {
        if (TreeScanner.isLog(var0)) {
            Set<BlockPos> var1 = TreeScanner.connected(var0);
            if (var1.size() >= Forager.cfg().minLogs) {
                return var1;
            }
        }

        ArrayList<BlockPos> var7 = new ArrayList<>();

        for (BlockPos var3 : BlockPos.betweenClosed(var0.offset(-6, -6, -6), var0.offset(6, 6, 6))) {
            if (TreeScanner.isLog(var3)) {
                var7.add(var3.immutable());
            }
        }

        var7.sort(Comparator.comparingDouble(var1x -> var1x.distSqr(var0)));
        HashSet var8 = new HashSet();
        Set var9 = Set.of();

        for (BlockPos var5 : var7) {
            if (!var8.contains(var5)) {
                Set var6 = TreeScanner.connected(var5);
                if (var6.size() >= Forager.cfg().minLogs) {
                    return var6;
                }

                var8.addAll(var6);
                if (var6.size() > var9.size()) {
                    var9 = var6;
                }
            }
        }

        return var9;
    }

    static void learn(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        if (var1.size() >= Math.max(10, Forager.cfg().minLogs)) {
            Set<BlockPos> var2 = TreeScanner.bottomOf(var0, var1);
            Set<BlockPos> var3 = TreeScanner.feet(var0);
            if (!var3.containsAll(var2)) {
                var3.addAll(var2);
                var0.feet = var3.stream().mapToLong(BlockPos::asLong).toArray();
                ModConfig.get().save();
            }
        }
    }

    static void listMarks(Minecraft var0) {
        if (Forager.cfg().treeMarks.isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No trees selected. Look at one and use /h foraging add Forager.tree.");
        } else {
            AltarMacro.say(var0, ChatFormatting.AQUA, "Selected trees (" + Forager.TREE_MODES[Forager.cfg().treeMode].toLowerCase(Locale.ROOT) + "):");

            for (ModConfig.TreeMark var2 : Forager.cfg().treeMarks) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Tree, " + away(var0, var2));
            }
        }
    }

    public static String away(Minecraft var0, ModConfig.TreeMark var1) {
        return var0.player == null ? "" : Math.round(Math.hypot(var1.x - var0.player.getX(), var1.z - var0.player.getZ())) + " blocks away";
    }

    static boolean matches(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        for (BlockPos var3 : var1) {
            if (Math.abs(var3.getX() - var0.x) <= 2 && Math.abs(var3.getZ() - var0.z) <= 2 && var3.getY() >= var0.y - 2 && var3.getY() <= var0.y + 40) {
                return true;
            }
        }

        return false;
    }

    static boolean allowed(int var0, List<ModConfig.TreeMark> var1, Set<BlockPos> var2) {
        if (var0 != 0 && !var1.isEmpty()) {
            for (ModConfig.TreeMark var4 : var1) {
                if (matches(var4, var2)) {
                    return var0 == 1;
                }
            }

            return var0 == 2;
        } else {
            return true;
        }
    }

    static Set<Block> wanted() {
        ArrayList var0 = new ArrayList();
        int var1 = Forager.cfg().trees;
        if (var1 == 0 || var1 == 1) {
            var0.addAll(Forager.FIG);
        }

        if (var1 == 0 || var1 == 2) {
            var0.addAll(Forager.MANGROVE);
        }

        if (var1 == 3) {
            var0.addAll(Forager.cfg().blocks);
        }

        if (var1 == 4) {
            for (String var3 : Forager.cfg().kinds) {
                var0.addAll(Forager.KINDS.getOrDefault(var3, List.of()));
            }
        }

        return new HashSet<>(MinerTargets.blocks(var0));
    }

    static void forget() {
        Forager.unreachable.clear();
        Forager.tried.clear();
        Forager.misses.clear();
        Forager.fails.clear();
        Forager.throwWalks.clear();
        Forager.walks.clear();
        Forager.failed.clear();
        Forager.badAims.clear();
        Forager.throwNext = null;
        Forager.lowHead.clear();
    }

    static String listHint() {
        return Forager.cfg().treeMode == 1 && !Forager.cfg().treeMarks.isEmpty() ? " Only your selected trees count (whitelist)." : "";
    }
}
