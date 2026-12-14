package com.ryclient.foraging;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager.*;
import com.ryclient.pathfinding.RouteLoader;
import com.ryclient.pathfinding.Walker;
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

/** Finds trees around you and measures them (logs, foot block, size, honey). */
public final class TreeScanner {
    private TreeScanner() {
    }

    static Set<BlockPos> bottomOf(ModConfig.TreeMark var0, Set<BlockPos> var1) {
        HashSet<BlockPos> var2 = new HashSet<>();
        int var3 = Integer.MAX_VALUE;

        for (BlockPos var5 : var1) {
            if (Math.abs(var5.getX() - var0.x) <= 8 && Math.abs(var5.getZ() - var0.z) <= 8) {
                var2.add(var5);
                var3 = Math.min(var3, var5.getY());
            }
        }

        int var6 = var3;
        if (var6 > var0.y + 1) {
            return Set.of();
        } else {
            var2.removeIf(var1x -> !isFoot(var1x, var6));
            return var2;
        }
    }

    static Set<BlockPos> feet(ModConfig.TreeMark var0) {
        HashSet var1 = new HashSet();
        if (var0.feet != null) {
            for (long var5 : var0.feet) {
                var1.add(BlockPos.of(var5));
            }
        }

        return var1;
    }

    static boolean isGift(String var0) {
        return var0.startsWith("You helped cut ") && var0.contains("% of the ");
    }

    /** Starting on a tree (nothing of it broken yet) at its base: that has to be done from the ground. */
    static boolean startingTree(BlockPos pos) {
        return !Forager.treeBegun && footLog(pos);
    }

    static boolean footLog(BlockPos var0) {
        return !Forager.foot.isEmpty() && isFoot(var0, Forager.bottom);
    }

    /** When the bottom of the tree was last checked for logs that are still standing. */
    static long footCheckAt;

    static void scan(Minecraft var0, LocalPlayer var1, long var2) {
        if (Forager.logsHere && !Forager.tree.isEmpty()) {
            ArrayList var9 = new ArrayList();

            for (BlockPos var11 : Forager.foot) {
                if (isLog(var11)) {
                    var9.add(var11);
                }
            }

            Forager.tree.addAll(var9);
            Forager.trunk.addAll(var9);
            if (var9.isEmpty()) {
                Forager.footFirst = false;
            } else if (!Forager.footFirst && var2 - footCheckAt >= 3000L && var1.onGround()) {
                // every 3 s: the bottom of the tree still has logs, go back and finish those first
                footCheckAt = var2;
                Forager.footFirst = true;
                // un-skip the bottom logs, but not one that's just been given up on as stuck (5 s skip): that sent it
                // straight back to the same log that won't break
                for (Object o : var9) {
                    Long until = Forager.skip.get(o);
                    if (until != null && until > var2 + 6000L) {
                        Forager.skip.remove(o);
                    }
                }
                Forager.failed.removeAll(var9);
                Forager.walks.clear();
                Forager.tried.clear();
                Forager.throwNext = null;
                if (Forager.shot == null || Forager.phase != Forager.Phase.CHOP || !footLog(Forager.shot.pos())) {
                    Chopper.letGo(var0);
                    Walker.stop();
                    Forager.onWay = null;
                    Forager.set(Forager.Phase.PICK);
                }
            }
        } else if (Forager.phase == Forager.Phase.PICK || Forager.phase == Forager.Phase.WALK || Forager.phase == Forager.Phase.LOOK) {
            Iterator var4 = Forager.owed.iterator();

            while (var4.hasNext()) {
                Forager.Owed var5 = (Forager.Owed)var4.next();
                ArrayList var6 = new ArrayList();

                for (BlockPos var8 : var5.feet) {
                    if (isLog(var8)) {
                        var6.add(var8);
                    }
                }

                if (var6.isEmpty()
                    ? var2 - var5.at <= 20000L
                    : var5.returns < 3 && connected((BlockPos)var6.get(0)).size() <= Math.max(Forager.cfg().minLogs, var5.size / 2)) {
                    if (!var6.isEmpty() && var2 - var5.at >= 3000L && ((BlockPos)var6.get(0)).closerThan(var1.blockPosition(), 48.0)) {
                        var5.returns++;
                        var5.at = var2;
                        Forager.skip.keySet().removeAll(var6);
                        Forager.started.addAll(var6);
                        Forager.goBack = (BlockPos)var6.get(0);
                        Forager.tree.clear();
                        Chopper.letGo(var0);
                        Walker.stop();
                        Forager.onWay = null;
                        Forager.spot = null;
                        Forager.throwNext = null;
                        Forager.set(Forager.Phase.PICK);
                        Forager.status = "Going back for " + var6.size() + " logs at the bottom";
                        return;
                    }
                } else {
                    var4.remove();
                }
            }
        }
    }

    static boolean isFoot(BlockPos var0, int var1) {
        return var0.getY() <= var1 + 3;
    }

    static void treeDown(Minecraft var0, long var1) {
        Forager.treesDone++;
        Forager.leave(var0, var1);
    }

    static boolean isLog(BlockPos var0) {
        return Forager.logs.contains(Forager.level.getBlockState(var0).getBlock());
    }

    static boolean leaves(BlockPos var0) {
        return Forager.level.getBlockState(var0).getBlock() instanceof LeavesBlock;
    }

    static List<BlockPos> remaining(LocalPlayer var0) {
        Forager.Plan var1 = TreePicker.plan(var0, null);
        Forager.present = 0;

        for (BlockPos var3 : Forager.tree) {
            if (isLog(var3) && !leaves(var3)) {
                Forager.present++;
            }
        }

        Forager.part = var1.allowed();
        Forager.nearest = var1.nearest();
        return var1.logs();
    }

    static boolean findTree(BlockPos var0, int var1, int var2, int var3) {
        Forager.tree.clear();
        Forager.perchTried.clear();
        TreeWhitelist.forget();
        Forager.trunk.clear();
        Forager.revisit = false;
        Forager.footFirst = false;
        Forager.footOnly = false;
        Forager.logsHere = false;
        Forager.foot.clear();
        Forager.passes = 0;
        ArrayList<BlockPos> var4 = new ArrayList<>();
        MutableBlockPos var5 = new MutableBlockPos();

        for (int var6 = -var1; var6 <= var1; var6++) {
            for (int var7 = -var1; var7 <= var1; var7++) {
                if (var6 * var6 + var7 * var7 <= var1 * var1) {
                    for (int var8 = -var2; var8 <= var3; var8++) {
                        var5.set(var0.getX() + var6, var0.getY() + var8, var0.getZ() + var7);
                        if (isLog(var5) && !Forager.skip.containsKey(var5)) {
                            var4.add(var5.immutable());
                        }
                    }
                }
            }
        }

        // whitelist: the marked trees are what you want, wherever they are (not just within the scan radius around
        // you), so look for logs at each marked tree too; the walk there flies or etherwarps when it's far
        if (Forager.cfg().treeMode == 1) {
            for (ModConfig.TreeMark mark : Forager.cfg().treeMarks) {
                if (!Forager.level.hasChunk(mark.x >> 4, mark.z >> 4)) {
                    continue;
                }
                for (BlockPos foot : feet(mark)) {
                    if (isLog(foot) && !Forager.skip.containsKey(foot)) {
                        var4.add(foot);
                    }
                }
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        for (int dy = -2; dy <= 6; dy++) {
                            var5.set(mark.x + dx, mark.y + dy, mark.z + dz);
                            if (isLog(var5) && !Forager.skip.containsKey(var5)) {
                                var4.add(var5.immutable());
                            }
                        }
                    }
                }
            }
        }

        var4.sort(Comparator.comparingDouble(var1x -> var1x.distSqr(var0)));
        BlockPos var21 = Forager.goBack;
        Forager.goBack = null;
        if (var21 != null && isLog(var21)) {
            var4.add(0, var21);
        }

        HashSet var22 = new HashSet();
        if (Forager.cfg().treeMode == 1) {
            for (ModConfig.TreeMark var9 : Forager.cfg().treeMarks) {
                var22.addAll(feet(var9));
            }
        }

        HashSet var24 = new HashSet();

        for (BlockPos var10 : var4) {
            if (!var24.contains(var10)) {
                Set<BlockPos> var11 = connected(var10);
                var24.addAll(var11);
                boolean var12 = !Collections.disjoint(Forager.started, var11);
                boolean var13 = !Collections.disjoint(var22, var11);
                boolean var14 = var12 || var13;
                if (counts(var11.size(), Forager.cfg().minLogs, var14)) {
                    if (!Collections.disjoint(Forager.guarded, var11) || honey(var11)) {
                        Forager.guarded.addAll(var11);
                        Forager.started.removeAll(var11);
                    } else if ((var12 || sizeOk(var11)) && (var14 && Forager.cfg().treeMode == 1 || TreeWhitelist.allowed(Forager.cfg().treeMode, Forager.cfg().treeMarks, var11))) {
                        int var15 = Integer.MAX_VALUE;

                        for (BlockPos var17 : var11) {
                            var15 = Math.min(var15, var17.getY());
                        }

                        boolean var27 = false;

                        for (BlockPos var18 : var11) {
                            var27 = var27 || !Forager.skip.containsKey(var18) && (Forager.cfg().maxHeight == 0 || var18.getY() - var15 <= Forager.cfg().maxHeight);
                        }

                        if (var27) {
                            Forager.tree.addAll(var11);
                            Forager.treeBegun = var12; // a tree you've already cut into isn't a fresh start
                            com.ryclient.core.Log.log("forager", "tree at %s: %d logs, %d tall, %s", com.ryclient.core.Log.p(var10), var11.size(), height(var11), Forager.SIZES[sizeOf(var11)]);
                            Forager.logsHere = var12 || var11.size() < Forager.cfg().minLogs;
                            if (Forager.logsHere) {
                                Forager.started.addAll(var11);
                            }

                            Forager.revisit = var21 != null && var11.contains(var21);
                            Forager.treeSize = var11.size();
                            Forager.bottom = var15;
                            findFoot(var11);
                            HashSet<BlockPos> var26 = new HashSet<>(Forager.tree);

                            for (BlockPos var31 : var26) {
                                int var19 = 1;

                                for (BlockPos var20 = var31.below(); var19 < 5 && var26.contains(var20); var20 = var20.below()) {
                                    var19++;
                                }

                                for (BlockPos var33 = var31.above(); var19 < 5 && var26.contains(var33); var33 = var33.above()) {
                                    var19++;
                                }

                                if (var19 >= 5) {
                                    Forager.trunk.add(var31);
                                }
                            }

                            for (BlockPos var32 : var26) {
                                if (var32.getY() <= Forager.bottom + 3) {
                                    Forager.trunk.add(var32);
                                }
                            }

                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }

    static void findFoot(Set<BlockPos> var0) {
        for (Forager.Owed var2 : Forager.owed) {
            if (!Collections.disjoint(var2.feet, var0)) {
                Forager.foot.addAll(var2.feet);
            }
        }

        for (ModConfig.TreeMark var7 : Forager.cfg().treeMarks) {
            Set var3 = feet(var7);
            if (TreeWhitelist.matches(var7, var0)) {
                TreeWhitelist.learn(var7, var0);
            }

            if (TreeWhitelist.matches(var7, var0) || !Collections.disjoint(var3, var0)) {
                Forager.foot.addAll(feet(var7));
            }
        }

        for (BlockPos var8 : Forager.foot) {
            Forager.bottom = Math.min(Forager.bottom, var8.getY());
        }

        boolean var6 = !Forager.foot.isEmpty();

        for (BlockPos var12 : var0) {
            var6 = var6 || var12.getY() == Forager.bottom && !Forager.level.getBlockState(var12.below()).getCollisionShape(Forager.level, var12.below()).isEmpty();
        }

        if (var6) {
            for (BlockPos var13 : var0) {
                if (isFoot(var13, Forager.bottom)) {
                    Forager.foot.add(var13);
                }
            }

            for (BlockPos var14 : Forager.foot) {
                if (isLog(var14)) {
                    Forager.tree.add(var14);
                }
            }
        }
    }

    static int size(int var0, int var1, int var2) {
        return var0 <= var1 ? 0 : (var0 >= var2 ? 2 : 1);
    }

    static int size(int var0) {
        return size(var0, Forager.cfg().smallMax, Forager.cfg().largeMin);
    }

    /** How tall a tree is: lowest to highest log. */
    /**
     * How tall the tree is, measured off its own trunk: the column with the most logs is the trunk; the bottom is the
     * lowest log on or right next to it, the top the highest log within 7 blocks of it sideways. Logs of a neighbouring
     * tree whose branches touch this one (further out) don't count, so two small trees don't read as one big one.
     */
    static int height(Set<BlockPos> logs) {
        if (logs.isEmpty()) {
            return 0;
        }
        java.util.HashMap<Long, Integer> cols = new java.util.HashMap<>();
        for (BlockPos b : logs) {
            cols.merge(((long)b.getX() << 32) ^ (b.getZ() & 0xffffffffL), 1, Integer::sum);
        }
        long trunk = 0L;
        int best = -1;
        for (java.util.Map.Entry<Long, Integer> e : cols.entrySet()) {
            if (e.getValue() > best) {
                best = e.getValue();
                trunk = e.getKey();
            }
        }
        int tx = (int)(trunk >> 32);
        int tz = (int)trunk;
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (BlockPos b : logs) {
            int dx = b.getX() - tx;
            int dz = b.getZ() - tz;
            int d2 = dx * dx + dz * dz;
            if (d2 <= 4) {
                lo = Math.min(lo, b.getY());
            }
            if (d2 <= 49) {
                hi = Math.max(hi, b.getY());
            }
        }
        return lo == Integer.MAX_VALUE || hi < lo ? 0 : hi - lo + 1;
    }

    /** Small / medium / large by height: up to 12 blocks, 18 and up, or in between (about 10 / 15 / 20). */
    static int sizeOf(Set<BlockPos> logs) {
        int h = height(logs);
        return h <= 12 ? 0 : h >= 18 ? 2 : 1; // about 10 / 15 / 20 tall
    }

    static boolean sizeOk(Set<BlockPos> logs) {
        return sizeOk0(sizeOf(logs));
    }

    static boolean sizeOk0(int var0) {
        return switch (var0) {
            case 0 -> Forager.cfg().chopSmall;
            case 1 -> Forager.cfg().chopMedium;
            default -> Forager.cfg().chopLarge;
        };
    }

    static boolean honeyBlock(Block var0) {
        return var0 == Blocks.HONEYCOMB_BLOCK || var0 == Blocks.HONEY_BLOCK || var0 == Blocks.BEE_NEST || var0 == Blocks.BEEHIVE;
    }

    static boolean honey(Set<BlockPos> var0) {
        return honey(Forager.level, var0);
    }

    static boolean honey(BlockGetter var0, Set<BlockPos> var1) {
        if (var1.isEmpty()) {
            return false;
        } else {
            int var2 = Integer.MAX_VALUE;
            int var3 = var2;
            int var4 = var2;
            int var5 = Integer.MIN_VALUE;
            int var6 = var5;
            int var7 = var5;

            for (BlockPos var9 : var1) {
                var2 = Math.min(var2, var9.getX());
                var3 = Math.min(var3, var9.getY());
                var4 = Math.min(var4, var9.getZ());
                var5 = Math.max(var5, var9.getX());
                var6 = Math.max(var6, var9.getY());
                var7 = Math.max(var7, var9.getZ());
            }

            MutableBlockPos var12 = new MutableBlockPos();

            for (int var13 = var2 - 3; var13 <= var5 + 3; var13++) {
                for (int var10 = var4 - 3; var10 <= var7 + 3; var10++) {
                    for (int var11 = var3 - 1; var11 <= var6 + 4; var11++) {
                        if (honeyBlock(var0.getBlockState(var12.set(var13, var11, var10)).getBlock())) {
                            return true;
                        }
                    }
                }
            }

            return false;
        }
    }

    static void sizeInfo(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            if (!Forager.running) {
                Forager.logs = TreeWhitelist.wanted();
                Forager.level = var0.level;
            }

            BlockHitResult var1 = RouteLoader.lookedAt(var0, var0.player, 60.0);
            Set var2 = var1 == null ? Set.of() : TreeWhitelist.treeAt(var1.getBlockPos());
            if (var2.isEmpty()) {
                AltarMacro.say(var0, ChatFormatting.RED, "No tree there (set to chop: " + Forager.TREES[Forager.cfg().trees] + ").");
            } else {
                boolean var3 = honey(var2) || !Collections.disjoint(Forager.guarded, var2);
                AltarMacro.say(
                    var0,
                    var3 ? ChatFormatting.RED : ChatFormatting.GREEN,
                    "That tree: "
                        + var2.size()
                        + " logs, "
                        + height(var2)
                        + " blocks tall, "
                        + Forager.SIZES[sizeOf(var2)].toLowerCase(Locale.ROOT)
                        + (var3 ? ". Protected honey tree: never chopped." : (sizeOk(var2) ? ", chopped." : ", that size is switched off."))
                );
            }
        }
    }

    static boolean counts(int var0, int var1, boolean var2) {
        return var2 || var0 >= var1;
    }

    static Set<BlockPos> connected(BlockPos var0) {
        HashSet var1 = new HashSet();
        ArrayDeque var2 = new ArrayDeque();
        var1.add(var0);
        var2.add(var0);

        while (!var2.isEmpty() && var1.size() < 1500) {
            BlockPos var3 = (BlockPos)var2.poll();

            for (BlockPos var5 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
                if (Math.abs(var5.getX() - var0.getX()) <= 12 && Math.abs(var5.getZ() - var0.getZ()) <= 12 && !var1.contains(var5) && isLog(var5)) {
                    BlockPos var6 = var5.immutable();
                    var1.add(var6);
                    var2.add(var6);
                }
            }
        }

        return var1;
    }
}
