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
        } else if (Forager.phase == Forager.Phase.LOOK && goBackDue(var1.blockPosition(), var2)) {
            // (only with no tree picked: this used to pull it off the tree it was already warping to)
            Forager.tree.clear();
            Chopper.letGo(var0);
            Walker.stop();
            Forager.onWay = null;
            Forager.spot = null;
            Forager.throwNext = null;
            Forager.set(Forager.Phase.PICK);
            Forager.status = "Going back for the logs at the bottom";
        }
    }

    /**
     * A tree near here whose bottom logs were left standing and are worth going back for: sets {@link Forager#goBack}.
     * Not one that came down (the game grows those back whole, and they can't be hit until then) and not one that has
     * more logs now than when it was left: that's growing back too.
     */
    private static boolean goBackDue(BlockPos from, long now) {
        Iterator<Forager.Owed> it = Forager.owed.iterator();
        while (it.hasNext()) {
            Forager.Owed o = it.next();
            ArrayList<BlockPos> standing = new ArrayList<>();
            for (BlockPos b : o.feet) {
                if (isLog(b)) {
                    standing.add(b);
                }
            }
            if (o.mem != null && o.mem.regrown) {
                it.remove();
            } else if (standing.isEmpty()) {
                if (now - o.at > 20000L) {
                    it.remove();
                }
            } else {
                int n = connected(standing.get(0)).size();
                if (o.returns >= 3 || n > Math.max(TreeKinds.minLogs(), o.size / 2) || n > o.left + 2) {
                    it.remove();
                } else if (now - o.at >= 3000L && standing.get(0).closerThan(from, 48.0)) {
                    o.returns++;
                    o.at = now;
                    Forager.skip.keySet().removeAll(standing);
                    Forager.started.addAll(standing);
                    Forager.goBack = standing.get(0);
                    com.ryclient.core.Log.log("forager", "going back for %d logs at the bottom of the tree at %s", standing.size(), com.ryclient.core.Log.p(Forager.goBack));
                    return true;
                }
            }
        }
        return false;
    }

    static boolean isFoot(BlockPos var0, int var1) {
        return var0.getY() <= var1 + 3;
    }

    /** How many logs of the current tree are still there. */
    static int standing() {
        int n = 0;
        for (BlockPos b : Forager.tree) {
            n += isLog(b) ? 1 : 0;
        }
        return n;
    }

    static void treeDown(Minecraft var0, long var1) {
        Forager.treesDone++;
        TreeMemory.down(Forager.mem, standing(), var1);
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

    private static final java.util.Random RNG = new java.util.Random();

    /** A tree it could take next. */
    private record Found(BlockPos seed, Set<BlockPos> logs, boolean started, int lowest, TreeMemory.Tree mem) {
    }

    /** Trees in range left alone by the last search because they're still growing back. */
    static int growing;

    /**
     * Finds the next tree: one of the 3 nearest that are whole, at random, so it doesn't follow the same path every
     * time (the ones that are easy to walk to come up more often). The tree it's already on, one it has cut into or
     * one it goes back to for its bottom logs comes first.
     */
    static boolean findTree(BlockPos var0, int var1, int var2, int var3) {
        HashSet<BlockPos> prev = new HashSet<>(Forager.tree);
        if (Forager.goBack == null) {
            goBackDue(var0, System.currentTimeMillis());
        }
        BlockPos back = Forager.goBack;
        ArrayList<Found> l;
        known = new HashMap<>();
        try {
            l = lookForTrees(var0, var1, var2, var3);
        } finally {
            known = null;
        }
        if (l.isEmpty()) {
            if (Forager.cfg().leaveRegrowing) {
                growing = Math.max(growing, TreeMemory.growingNear(var0, var1)); // the ones with no logs at all yet too
            }
            return false;
        }
        Found take = null;
        for (Found f : l) {
            if (take == null && prev.contains(f.seed())) {
                take = f; // keep the tree we're on
            }
        }
        take(take != null ? take : choose(l), back);
        return true;
    }

    /**
     * The closest of these to get to (the real walk there for near ones, distance for far ones), among the ones that
     * are mostly whole. It used to pick at random weighted by that, so it sometimes went for a further tree.
     */
    private static Found choose(ArrayList<Found> l) {
        if (l.size() == 1) {
            return l.get(0);
        }
        LocalPlayer p = Minecraft.getInstance().player;
        Found best = null;
        double bestScore = -1.0;
        for (Found f : l) {
            double full = Math.min(1.0, (double) f.logs().size() / Math.max(1, f.mem().full));
            // nearly-empty trees (mostly cut by others) lose to a full one a bit further away
            double score = (p == null ? 1.0 : easy(p, f)) * (full < 0.5 ? 0.5 : 1.0);
            if (score > bestScore) {
                bestScore = score;
                best = f;
            }
        }
        return best;
    }

    /** How easy a tree is to get to, up to 1. Near ones by the real walk there, far ones (it warps) by distance. */
    private static double easy(LocalPlayer p, Found f) {
        BlockPos b = TreeSplit.base(f.logs(), TreeScanner::grounded);
        double d = Math.hypot(b.getX() + 0.5 - p.getX(), b.getZ() + 0.5 - p.getZ());
        double up = Math.abs(b.getY() - p.getY());
        if (d > 15.0) {
            return 1.0 / (1.0 + d / 15.0 + up / 10.0);
        }
        List<BlockPos> path = com.ryclient.pathfinding.PathSearch.find(Forager.level, p.position(), Vec3.atBottomCenterOf(b), 3.0);
        boolean gets = path != null && !Walker.partial;
        Walker.partial = false;
        return gets ? 1.0 / (1.0 + path.size() / 15.0) : 0.1;
    }

    private static ArrayList<Found> lookForTrees(BlockPos var0, int var1, int var2, int var3) {
        ArrayList<Found> found = new ArrayList<>();
        growing = 0;
        long now = System.currentTimeMillis();
        Forager.tree.clear();
        Forager.perchTried.clear();
        Forager.perched = false;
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

        // chunk by chunk, 16-block section by section: a section with no log block in it at all is skipped whole
        // (the game keeps a palette per section), so a radius of 200+ costs about what 24 did block by block
        int yLo = var0.getY() - var2;
        int yHi = var0.getY() + var3;
        long r2 = (long) var1 * var1;
        for (int cx = (var0.getX() - var1) >> 4; cx <= (var0.getX() + var1) >> 4; cx++) {
            for (int cz = (var0.getZ() - var1) >> 4; cz <= (var0.getZ() + var1) >> 4; cz++) {
                if (!Forager.level.hasChunk(cx, cz)) {
                    continue;
                }
                net.minecraft.world.level.chunk.LevelChunk chunk = Forager.level.getChunk(cx, cz);
                net.minecraft.world.level.chunk.LevelChunkSection[] sections = chunk.getSections();
                for (int band = yLo & ~15; band <= yHi; band += 16) {
                    int idx = chunk.getSectionIndex(band);
                    if (idx < 0 || idx >= sections.length) {
                        continue;
                    }
                    net.minecraft.world.level.chunk.LevelChunkSection sec = sections[idx];
                    if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(st -> Forager.logs.contains(st.getBlock()))) {
                        continue;
                    }
                    for (int x = cx << 4; x < (cx << 4) + 16; x++) {
                        for (int z = cz << 4; z < (cz << 4) + 16; z++) {
                            long dx = x - var0.getX();
                            long dz = z - var0.getZ();
                            if (dx * dx + dz * dz > r2) {
                                continue;
                            }
                            for (int y = Math.max(band, yLo); y <= Math.min(band + 15, yHi); y++) {
                                var5.set(x, y, z);
                                if (isLog(var5) && !Forager.skip.containsKey(var5) && !Forager.nearRegrowing(var5)) {
                                    var4.add(var5.immutable());
                                }
                            }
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
                    if (isLog(foot) && !Forager.skip.containsKey(foot) && !Forager.nearRegrowing(foot)) {
                        var4.add(foot);
                    }
                }
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        for (int dy = -2; dy <= 6; dy++) {
                            var5.set(mark.x + dx, mark.y + dy, mark.z + dz);
                            if (isLog(var5) && !Forager.skip.containsKey(var5) && !Forager.nearRegrowing(var5)) {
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
        HashMap<TreeMemory.Tree, Integer> seen = new HashMap<>();

        for (BlockPos var10 : var4) {
            if (!var24.contains(var10)) {
                Set<BlockPos> var11 = connected(var10);
                var24.addAll(var11);
                boolean var12 = !Collections.disjoint(Forager.started, var11);
                boolean isBack = var21 != null && var11.contains(var21);
                // (ordinary trees stand close together: only the very same spot is the same tree)
                TreeMemory.Tree mem = TreeMemory.at(TreeSplit.base(var11, TreeScanner::grounded), TreeKinds.plain(var11) ? 1.5 : 5.0);
                // (a few loose logs, or a smaller piece of a tree already looked at, say nothing about that tree)
                boolean counted = var11.size() >= TreeKinds.minLogs() && var11.size() > seen.getOrDefault(mem, 0);
                boolean whole = !mem.regrown && var11.size() < TreeKinds.minLogs();
                if (counted) {
                    seen.put(mem, var11.size());
                    whole = TreeMemory.see(mem, var11.size(), guess(var11), now);
                }
                whole |= !Forager.cfg().leaveRegrowing;
                if (var12 && mem.regrown && Forager.cfg().leaveRegrowing) {
                    // one it had cut into, but it has come down since: these are new logs
                    Forager.started.removeAll(var11);
                    var12 = false;
                }
                boolean var13 = !Collections.disjoint(var22, var11);
                boolean var14 = var12 || var13;
                if (counts(var11.size(), TreeKinds.minLogs(), var14)) {
                    if (!Collections.disjoint(Forager.guarded, var11) || honey(var11) || TreeKinds.pad(var11)) {
                        Forager.guarded.addAll(var11);
                        Forager.started.removeAll(var11);
                    } else if ((var12 || TreeKinds.plain(var11) || sizeOk0(sizeOf(var11, mem))) && (var12 || isBack || TreeKinds.real(var11)) && (var14 && Forager.cfg().treeMode == 1 || TreeWhitelist.allowed(Forager.cfg().treeMode, Forager.cfg().treeMarks, var11))) {
                        int var15 = Integer.MAX_VALUE;

                        for (BlockPos var17 : var11) {
                            var15 = Math.min(var15, var17.getY());
                        }

                        boolean var27 = false;

                        for (BlockPos var18 : var11) {
                            var27 = var27 || !Forager.skip.containsKey(var18) && (Forager.cfg().maxHeight == 0 || var18.getY() - var15 <= Forager.cfg().maxHeight);
                        }

                        if (var27 && !whole && !var12 && !isBack) {
                            growing++;
                        } else if (var27) {
                            Found f = new Found(var10, var11, var12, var15, mem);
                            if (var12 || isBack) {
                                // already cut into, or the one we came back for: that one, no choosing
                                found.clear();
                                found.add(f);
                                return found;
                            }
                            found.add(f);
                            if (found.size() >= 5) {
                                return found;
                            }
                        }
                    }
                }
            }
        }

        return found;
    }

    /** Takes this tree as the one to chop. */
    private static void take(Found f, BlockPos back) {
        Set<BlockPos> var11 = f.logs();
        boolean var12 = f.started();
        Forager.mem = f.mem();
        Forager.arrived = false;
        if (f.mem().regrown) {
            Forager.skip.keySet().removeAll(var11); // whole again: the logs left over from last time are fine now
        }
        Forager.tree.addAll(var11);
        Forager.treeBegun = var12; // a tree you've already cut into isn't a fresh start
        Forager.freshClick = 2; // re-press left click fresh for this tree
        com.ryclient.core.Log.log("forager", "tree at %s: %d logs, %d tall, %s", com.ryclient.core.Log.p(f.seed()), var11.size(), height(var11), Forager.SIZES[sizeOf(var11, f.mem())]);
        Forager.logsHere = var12 || var11.size() < TreeKinds.minLogs();
        if (Forager.logsHere) {
            Forager.started.addAll(var11);
        }

        Forager.revisit = back != null && var11.contains(back);
        Forager.treeSize = var11.size();
        Forager.bottom = f.lowest();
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

    /** Small up to 150 logs, medium up to 225, else large (fig trees have about 100, 195 and 250 or more). */
    static int sizeOf(int logs) {
        return logs <= 150 ? 0 : logs <= 225 ? 1 : 2;
    }

    static int sizeOf(Set<BlockPos> logs) {
        return sizeOf(logs, logs.isEmpty() ? null : TreeMemory.known(TreeSplit.base(logs, TreeScanner::grounded)));
    }

    /** By the logs it has when it's whole, so a tree that's partly cut keeps its size. */
    static int sizeOf(Set<BlockPos> logs, TreeMemory.Tree mem) {
        return sizeOf(Math.max(logs.size(), mem != null && mem.sure ? mem.full : 0));
    }

    /** About how many logs a tree like this has when it's whole, 0 if there's nothing to go by (not a fig tree). */
    static int guess(Set<BlockPos> logs) {
        for (BlockPos b : logs) {
            Block k = Forager.level.getBlockState(b).getBlock();
            if (Forager.logs.contains(k) && k != Blocks.STRIPPED_SPRUCE_WOOD && k != Blocks.STRIPPED_SPRUCE_LOG) {
                return 0;
            }
        }
        return TreeMemory.guess(height(logs));
    }

    /** Just got to the tree: is it still whole? Someone may have cut it meanwhile, or it looked whole from afar. */
    static boolean stillWhole(BlockPos log, long now) {
        if (Forager.mem == null || !Forager.cfg().leaveRegrowing || !isLog(log)) {
            return true;
        }
        Set<BlockPos> logs = connected(log);
        boolean ok = TreeMemory.see(Forager.mem, logs.size(), guess(logs), now);
        if (!ok) {
            com.ryclient.core.Log.log("forager", "tree at %s isn't whole up close (%d of %d logs): going to another one", com.ryclient.core.Log.p(log), logs.size(), Math.max(Forager.mem.full, guess(logs)));
        }
        return ok;
    }

    static boolean sizeOk(Set<BlockPos> logs) {
        return TreeKinds.plain(logs) || sizeOk0(sizeOf(logs));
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

    /** While looking for trees: the tree each log was already found to be part of. */
    private static Map<BlockPos, Set<BlockPos>> known;

    /** Stands on solid ground (not on another log or leaves). */
    static boolean grounded(BlockPos b) {
        BlockPos u = b.below();
        net.minecraft.world.level.block.state.BlockState st = Forager.level.getBlockState(u);
        return !Forager.logs.contains(st.getBlock()) && !(st.getBlock() instanceof LeavesBlock) && !st.getCollisionShape(Forager.level, u).isEmpty();
    }

    /** All logs of the tree this one is part of. Trees whose branches touch are told apart by their trunks. */
    static Set<BlockPos> connected(BlockPos var0) {
        if (known != null && known.get(var0) != null) {
            return known.get(var0);
        }
        Set<BlockPos> clump = new HashSet<>();
        ArrayDeque<BlockPos> var2 = new ArrayDeque<>();
        clump.add(var0);
        var2.add(var0);

        // far enough to have the trunks of the trees around it in too
        while (!var2.isEmpty() && clump.size() < 4000) {
            BlockPos var3 = var2.poll();

            for (BlockPos var5 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
                if (Math.abs(var5.getX() - var0.getX()) <= 28 && Math.abs(var5.getZ() - var0.getZ()) <= 28 && !clump.contains(var5) && isLog(var5)) {
                    BlockPos var6 = var5.immutable();
                    clump.add(var6);
                    var2.add(var6);
                }
            }
        }

        Set<BlockPos> out = TreeSplit.treeOf(var0, clump, TreeScanner::grounded);
        if (known != null) {
            for (BlockPos b : out) {
                known.putIfAbsent(b, out);
            }
        }
        return out;
    }
}
