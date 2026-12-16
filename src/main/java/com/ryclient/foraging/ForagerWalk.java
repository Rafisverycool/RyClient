package com.ryclient.foraging;

import com.ryclient.core.Log;
import com.ryclient.foraging.Forager.*;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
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

/** Walking to trees and finding a spot to stand and chop from. */
public final class ForagerWalk {
    private ForagerWalk() {
    }

    static void startLooking(LocalPlayer var0) {
        Forager.lookYaw = var0.getYRot();
        Forager.status = "Looking around for trees";
        Forager.set(Forager.Phase.LOOK);
    }

    static double circle(double var0) {
        double var2 = 3.5294117647058822;
        if (var0 <= 0.0) {
            return 0.0;
        } else if (var0 >= 117.0) {
            return 360.0;
        } else if (var0 < 15.0) {
            return var2 * var0 * var0 / 30.0;
        } else {
            return var0 > 102.0 ? 360.0 - var2 * (117.0 - var0) * (117.0 - var0) / 30.0 : var2 * (var0 - 7.5);
        }
    }

    static void lookAround(Minecraft var0, LocalPlayer var1) {
        if (Forager.ticks % 40 == 1 && TreeScanner.findTree(var1.blockPosition(), Math.max(48, Forager.cfg().range), 16, 16)) {
            Forager.status = "Found a tree further away";
            Forager.progressAt = System.currentTimeMillis();
            Forager.set(Forager.Phase.PICK);
        } else if (Forager.ticks > 127 && TreeScanner.growing > 0 && System.currentTimeMillis() - Forager.progressAt < 300000L) {
            // there are trees, they're just all growing back: stand and wait for the first one (5 minutes at most)
            Forager.status = "Waiting for " + TreeScanner.growing + (TreeScanner.growing == 1 ? " tree" : " trees") + " to grow back";
            if (Forager.ticks > 127 + 40) {
                Forager.ticks = 120; // 121 looks for trees again
            }
        } else if (Forager.ticks > 127) {
            Forager.noTrees = true;
            Forager.stop(var0, "no trees left around here." + TreeWhitelist.listHint());
        } else {
            Rotator.lookAt(Mth.wrapDegrees(Forager.lookYaw + (float)circle(Forager.ticks)), 5.0F);
        }
    }

    /** The stand spot whose walkability was last checked (so the check runs once per spot). */
    private static BlockPos checkedSpot;
    private static long checkedAt;

    /**
     * Before heading for a stand spot (and looking up at the tree on the way), make sure you can actually walk there.
     * If you can't (it's up on the tree, across a gap), etherwarp onto it or next to it instead. True while a warp
     * there is going.
     */
    private static long approachRetry;

    /** Real ground to land on: not part of a tree (log or leaves), with solid non-tree blocks under it (no void). */
    static boolean solidGround(Minecraft mc, BlockPos g) {
        for (int i = 0; i <= 3; i++) {
            BlockPos b = g.below(i);
            net.minecraft.world.level.block.state.BlockState st = mc.level.getBlockState(b);
            if (st.isAir() || Forager.logs.contains(st.getBlock()) || st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                || st.getCollisionShape(mc.level, b).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Ground to etherwarp onto 2-5 blocks from the stand spot (not on the tree), in plain view from the eyes. The one
     * nearest the player: the near side of the tree.
     */
    static BlockPos approachLand(Minecraft mc, LocalPlayer p, BlockPos spot) {
        // best of the ground spots all round the tree (worked out while chopping the last one)
        BlockPos planned = ApproachPlanner.best(mc, p, spot);
        if (planned != null && ForagerWalk.standable(mc, p, Vec3.atBottomCenterOf(planned.above())) && solidGround(mc, planned)) {
            return planned;
        }
        Vec3 eye = p.getEyePosition();
        ArrayList<Forager.Spot> cands = new ArrayList<>();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double h = Math.hypot(dx, dz);
                if (h > 5.0) {
                    continue;
                }
                for (int dy = -3; dy <= 3; dy++) {
                    BlockPos g = spot.offset(dx, dy - 1, dz);
                    if (!Forager.tree.contains(g) && !TreeScanner.isLog(g)) {
                        cands.add(new Forager.Spot(g, Vec3.atCenterOf(g).distanceTo(eye) + h * 0.5 + Math.abs(dy) * 0.5));
                    }
                }
            }
        }
        cands.sort(Comparator.comparingDouble(Forager.Spot::score));
        int checked = 0;
        for (Forager.Spot c : cands) {
            BlockPos g = c.feet();
            if (!com.ryclient.hunting.HuntEther.landing(mc, g) || !ForagerWalk.standable(mc, p, Vec3.atBottomCenterOf(g.above()))
                || !solidGround(mc, g)) {
                continue;
            }
            if (++checked > 60) {
                break;
            }
            Vec3 top = new Vec3(g.getX() + 0.5, g.getY() + 1.0, g.getZ() + 0.5);
            net.minecraft.world.phys.BlockHitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, top,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(g)) {
                return g;
            }
        }
        return null;
    }

    private static long closeWarpAt;
    /** When its last warp was still going: it walks for a bit after one instead of warping again to readjust. */
    private static long warpedAt;

    /** Close to the stand spot but with something in the way: etherwarps past it if walking round takes much longer. */
    private static boolean closeWarp(Minecraft mc, LocalPlayer p, Vec3 to) {
        Vec3 at = p.position();
        double d = at.distanceTo(to);
        long now = System.currentTimeMillis();
        if (d < (to.y - at.y >= 1.0 ? 3.5 : 5.0) || now - closeWarpAt < 1500L || now - warpedAt < 1500L || !Safety.mayWarpClose()
            || !com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER)
            || com.ryclient.hunting.HuntWarps.etherSlot(p) < 0 || com.ryclient.pathfinding.LobbySwap.lowMana()
            || com.ryclient.pathfinding.route.NoAbilityZones.blocked(at)
            || to.y - at.y < 2.0 && com.ryclient.pathfinding.PathSmoother.straight(mc.level, at, to)) {
            return false;
        }
        // a climb of 3+ blocks (several jumps up) is always worth one warp: jumping up step after step is slow and
        // looks silly
        double rise = to.y - at.y;
        java.util.List<BlockPos> path = com.ryclient.pathfinding.PathSearch.find(mc.level, at, to, 0.35);
        boolean gets = path != null && !Walker.partialPath();
        String why = "no way to walk there";
        if (gets) {
            double len = 0.0;
            int ups = 0;
            int drops = 0;
            Vec3 last = at;
            for (BlockPos b : path) {
                Vec3 v = Vec3.atBottomCenterOf(b);
                len += Math.hypot(v.x - last.x, v.z - last.z);
                ups += v.y - last.y > 0.9 ? 1 : 0;
                drops += last.y - v.y > 2.5 ? 1 : 0;
                last = v;
            }
            double straight = Math.hypot(to.x - at.x, to.z - at.z);
            // walk only smooth ground: no jumps, no big drops, barely a detour. Anything rough is a warp, then the
            // walker (and its AOTV hops) does the smooth last few blocks
            if (ups == 0 && drops == 0 && rise < 1.0 && len < straight + 2.0) {
                return false;
            }
            why = String.format(java.util.Locale.ROOT, "%.0f blocks to walk, %d jumps, %d drops", len, ups, drops);
        }
        BlockPos land = closeLand(mc, p, to);
        if (land == null) {
            // no "real ground" near the spot (it's up on a branch or a mushroom block): warp onto the block the stand
            // spot is on. It used to give up silently here and walk under the tree for 13 s
            BlockPos under = BlockPos.containing(to.x, to.y - 0.5, to.z);
            if (com.ryclient.hunting.HuntEther.landing(mc, under) && !Forager.tree.contains(under)) {
                land = under;
            } else {
                Log.log("forager", "something in the way to %s (%s) but nowhere to warp onto there", Log.p(Forager.spot), why);
                return false;
            }
        }
        closeWarpAt = now;
        Log.log("forager", "something in the way to %s (%.0f blocks, %s): etherwarping to %s", Log.p(Forager.spot), d, why, Log.p(land));
        Forager.status = "Etherwarping past what's in the way";
        Walker.stop();
        Chopper.release(mc, true);
        com.ryclient.pathfinding.WarpTo.startNear(mc, land);
        if (com.ryclient.pathfinding.WarpTo.running()) {
            Safety.warped();
            return true;
        }
        return false;
    }

    /** Real ground at most 3 blocks from the stand spot with a clear walk to it, rather one in plain view (one hop). */
    private static BlockPos closeLand(Minecraft mc, LocalPlayer p, Vec3 to) {
        Vec3 eye = p.getEyePosition();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -3; dy <= 1; dy++) {
                    BlockPos g = BlockPos.containing(to.x + dx, to.y + 0.01 + dy, to.z + dz);
                    Vec3 feet = new Vec3(g.getX() + 0.5, g.getY() + 1.0, g.getZ() + 0.5);
                    double off = feet.distanceTo(to);
                    if (off >= bestScore || off > 3.2 || feet.distanceTo(p.position()) < 4.0 || Forager.tree.contains(g)
                        || !com.ryclient.hunting.HuntEther.landing(mc, g) || !solidGround(mc, g) || !standable(mc, p, feet)
                        || !com.ryclient.pathfinding.PathSmoother.straight(mc.level, feet, to)) {
                        continue;
                    }
                    net.minecraft.world.phys.BlockHitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, feet,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                    boolean seen = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(g);
                    double score = off + (seen ? 0.0 : 4.0);
                    if (score < bestScore) {
                        bestScore = score;
                        best = g;
                    }
                }
            }
        }
        return best;
    }

    private static boolean warpIfNoPath(Minecraft mc, LocalPlayer p) {
        if (com.ryclient.pathfinding.WarpTo.running()) {
            Chopper.release(mc, true);
            // the travel code drops a warp nobody asks for any more: without this it cancelled its own warp halfway
            com.ryclient.pathfinding.travel.Travel.stillWanted(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING);
            warpedAt = System.currentTimeMillis();
            return true; // a warp up to the tree is on its way
        }
        if (Forager.spot == null) {
            return false;
        }
        // a stand spot 3+ blocks up: keep checking every second on the way (it checked once, at a moment it
        // couldn't warp, then jumped all the way round the outside instead of warping straight up)
        boolean climb = Forager.spot.getY() - p.getY() >= 1.0; // one block up already: warp rather than jump
        long nowMs = System.currentTimeMillis();
        // look again every second on the way, not once per spot: the ground ahead may turn rough
        if (Forager.spot.equals(checkedSpot) && nowMs - checkedAt <= 1000L) {
            return false;
        }
        if (!p.onGround()) {
            return false; // look at it once it has landed
        }
        checkedSpot = Forager.spot;
        checkedAt = nowMs;
        Vec3 to = Vec3.atBottomCenterOf(Forager.spot);
        // within 10 blocks it walks, unless something is in the way or it climbs a lot; a climb further away warps
        // straight up too (the shortest way, as a player would)
        // a tree 8-12 blocks off at about your height with nothing but air in between: one AOTV hop (the walker
        // does it, ~50 mana) instead of an etherwarp (180)
        double dTo = p.position().distanceTo(to);
        if (!climb && dTo >= 8.0 && dTo <= 12.0 && com.ryclient.fish.config.ModConfig.get().rotation.walkAotv
            && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.GROUND)
            && Math.abs(to.y - p.getY()) <= 1.5 && com.ryclient.pathfinding.AotvTravel.clearLine(mc.level, p.position(), to)) {
            return false;
        }
        if (dTo <= 14.0 || climb && dTo <= 40.0) {
            return closeWarp(mc, p, to);
        }
        if (Forager.perched
            || !com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER)
            || com.ryclient.hunting.HuntWarps.etherSlot(p) < 0 || com.ryclient.pathfinding.LobbySwap.lowMana()) {
            return false;
        }
        // far from the tree: etherwarp onto the ground a few blocks from it, then walk the last bit
        // open ground straight to the tree: the walker's AOTV hops get there for ~50 mana instead of 180 a warp
        if (com.ryclient.fish.config.ModConfig.get().rotation.walkAotv && p.onGround()
            && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.GROUND)
            && Math.abs(to.y - p.getY()) <= 1.5 && com.ryclient.pathfinding.AotvTravel.clearLine(mc.level, p.position(), to)) {
            return false;
        }
        if (System.currentTimeMillis() > approachRetry && System.currentTimeMillis() - warpedAt > 3000L && p.onGround() && Safety.mayWarp()) {
            BlockPos near = approachLand(mc, p, Forager.spot);
            if (near != null) {
                Log.log("forager", "etherwarping near the tree: %s (stand spot %s, %.0f blocks away)", Log.p(near), Log.p(Forager.spot), p.position().distanceTo(to));
                Forager.status = "Etherwarping to the tree";
                Walker.stop();
                Chopper.release(mc, true);
                com.ryclient.pathfinding.WarpTo.startNear(mc, near);
                if (com.ryclient.pathfinding.WarpTo.running()) {
                    Safety.warped();
                    return true;
                }
                approachRetry = System.currentTimeMillis() + 10000L; // couldn't: just walk, try again later
            }
        }
        if (com.ryclient.pathfinding.PathSearch.find(mc.level, p.position(), to, 0.35) != null) {
            return false; // walkable: walk it
        }
        BlockPos land = Forager.spot.below();
        if (!com.ryclient.hunting.HuntEther.landing(mc, land)) {
            land = com.ryclient.hunting.HuntEther.ground(mc, land, 3);
        }
        if (land == null || !p.onGround() || !solidGround(mc, land) || !Safety.mayWarp()) {
            return false; // never onto the tree itself (it gets felled under you) or from mid-air
        }
        Log.log("forager", "no walking path to stand spot %s: etherwarping onto %s", Log.p(Forager.spot), Log.p(land));
        Forager.status = "No path there, etherwarping up";
        Walker.stop();
        Chopper.release(mc, true);
        com.ryclient.pathfinding.WarpTo.startNear(mc, land);
        if (com.ryclient.pathfinding.WarpTo.running()) {
            Safety.warped();
            return true;
        }
        return false;
    }

    /** What it looks at on this walk, and for which log. */
    private static BlockPos lookFor;
    private static Vec3 lookSpot;

    /** The stand spot it's walking to, how close it has got to it and for how many ticks it hasn't got closer. */
    private static BlockPos nearingSpot;
    private static double nearest;
    private static int notNearer;

    /** Moving about without getting any closer to the stand spot for 5 s. */
    private static boolean goingNowhere(LocalPlayer p) {
        double d = p.position().distanceTo(Vec3.atBottomCenterOf(Forager.spot));
        if (!Forager.spot.equals(nearingSpot) || d < nearest - 0.5) {
            nearingSpot = Forager.spot;
            nearest = d;
            notNearer = 0;
            return false;
        }
        return ++notNearer > 50;
    }

    /** Where you were the last 2 s of this walk (to see it going back and forth on one spot). */
    private static final java.util.ArrayDeque<Vec3> recent = new java.util.ArrayDeque<>();

    /**
     * Walking back and forth: in the last 2 s it moved 3+ blocks in total but never left a 1.2 block patch
     * (overshooting the stand spot, turning, overshooting again). Moving counted as progress, so this went on.
     */
    private static boolean pacing(LocalPlayer p) {
        recent.addLast(p.position());
        if (recent.size() > 40) {
            recent.removeFirst();
        }
        if (recent.size() < 40) {
            return false;
        }
        double walked = 0.0;
        double span = 0.0;
        Vec3 prev = null;
        for (Vec3 v : recent) {
            if (prev != null) {
                walked += Math.hypot(v.x - prev.x, v.z - prev.z);
            }
            prev = v;
            for (Vec3 w : recent) {
                span = Math.max(span, Math.hypot(v.x - w.x, v.z - w.z));
            }
        }
        return walked > 3.0 && span < 1.2;
    }

    static void walk(Minecraft var0, LocalPlayer var1) {
        // head toward the tree, not to one exact spot: as soon as the closest log is within 3 blocks and in sight,
        // stop and start chopping from right here
        long nowCl = System.currentTimeMillis();
        if (nowCl - closeStopAt < 1500L && closeStopFrom != null && var1.position().distanceTo(closeStopFrom) < 1.0) {
            closeStopBlockUntil = nowCl + 3000L; // stopped here a moment ago and it walked again: it can't chop from here
        }
        if (nowCl > closeStopBlockUntil && var1.onGround() && !com.ryclient.pathfinding.WarpTo.running() && closeEnoughToChop(var1)) {
            Log.log("forager", "a log is within 3 blocks: chopping from here");
            closeStopAt = nowCl;
            closeStopFrom = var1.position();
            endWalk(var0);
            return;
        }
        if (warpIfNoPath(var0, var1)) {
            Forager.ticks = 0; // the warp is the walk: don't count it as stuck
            nearingSpot = null;
            return;
        }
        Vec3 var2 = null;
        if (Forager.cfg().chopMoving) {
            if (Forager.onWay != null && !TreeScanner.isLog(Forager.onWay.pos())) {
                Chopper.broke(var1);
                Forager.onWay = null;
            }

            if (!TreeScanner.isLog(Forager.walkLog)) {
                endWalk(var0);
                return;
            }

            Vec3 var3 = var1.getEyePosition();
            if (var1.onGround()
                && (
                    Forager.toThrow || Forager.ticks % 5 == 0 && AxeThrow.throwFirst() && !TreeScanner.footLog(Forager.walkLog)
                        ? AxeThrow.throwShot(var1, List.of(Forager.walkLog), Forager.walkLog.getY()) != null
                        : Chopper.aimAt(var1, var3, Forager.walkLog) != null
                )) {
                endWalk(var0);
                return;
            }

            if (Forager.onWay != null) {
                Vec3 var4 = Chopper.sees(var1, var3, Forager.onWay.aim(), Forager.onWay.pos()) ? Forager.onWay.aim() : Chopper.aimNear(var1, var3, Forager.onWay.pos());
                Forager.onWay = var4 == null ? null : new Forager.Shot(Forager.onWay.pos(), var4);
            }

            if (Forager.onWay == null && Forager.ticks % 4 == 0) {
                Forager.onWay = fromHere(var1, var1.position(), TreeScanner.remaining(var1), Forager.walkLog.getY(), 0.0);
            }

        }

        // One spot to look at for the whole walk: the log it's going for (the trunk at its height for a new tree).
        // Looking at every log it passed on the way swung the camera left and right
        if (!Forager.walkLog.equals(lookFor)) {
            lookFor = Forager.walkLog;
            lookSpot = (!Forager.logsHere && !Forager.toThrow ? foot(Forager.trunk, Forager.walkLog) : Vec3.atCenterOf(Forager.walkLog)).add(0.0, 1.5, 0.0); // look up a bit more
        }
        // look where it walks (the walker's own view along the path, down at drops) and only turn to the tree for
        // the last few blocks; looking at the tree the whole way made it walk sideways/backwards and overshoot
        boolean nearEnd = var1.position().distanceTo(Vec3.atBottomCenterOf(Forager.spot)) < 6.0;
        var2 = nearEnd ? lookSpot : null;
        if (Forager.onWay != null && (nearEnd ? Chopper.angle(var1.getEyePosition(), lookSpot, Forager.onWay.aim()) < 15.0
            : Chopper.angle(var1.getEyePosition(), var1.getEyePosition().add(var1.getLookAngle()), Forager.onWay.aim()) < 15.0)) {
            var2 = Forager.onWay.aim(); // nearly the same way: chop it in passing
        }

        com.ryclient.pathfinding.travel.TravelModes.using(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING);
        Walker.Status var6 = com.ryclient.pathfinding.travel.Travel.walkLooking(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, var0, var1, Vec3.atBottomCenterOf(Forager.spot), 0.35, var2);
        Chopper.attack(var0, Forager.onWay != null && Walker.watching() && Chopper.on(var0, Forager.onWay.pos()));
        if (Forager.walkFrom != null && !(var1.position().distanceTo(Forager.walkFrom) > 0.4)) {
            Forager.walkStill++;
        } else {
            Forager.walkFrom = var1.position();
            Forager.walkStill = 0;
        }

        if (var6 == Walker.Status.WALKING && Forager.walkStill > 40) {
            Log.log("forager", "walking to %s for log %s: not moving, giving that spot up", Log.p(Forager.spot), Log.p(Forager.walkLog));
            var6 = Walker.Status.FAILED;
            if (Forager.walkFails.merge(Forager.walkLog, 1, Integer::sum) >= 2) {
                // two spots for this log failed: leave it 15 s and go for other logs / another tree
                Forager.walkFails.remove(Forager.walkLog);
                Forager.skip.put(Forager.walkLog, System.currentTimeMillis() + 15000L);
                Log.log("forager", "can't get to log %s: leaving it for 15 s", Log.p(Forager.walkLog));
            }
        }

        if (var6 == Walker.Status.WALKING && pacing(var1)) {
            recent.clear();
            if (var1.position().distanceTo(Vec3.atBottomCenterOf(Forager.spot)) < 1.3) {
                // pacing right next to the spot: that's close enough to chop from
                Log.log("forager", "going back and forth at %s: close enough, stopping here", Log.p(Forager.spot));
                var6 = Walker.Status.ARRIVED;
            } else {
                Log.log("forager", "going back and forth on the way to %s: giving that spot up", Log.p(Forager.spot));
                var6 = Walker.Status.FAILED;
            }
        }

        if (var6 == Walker.Status.WALKING && goingNowhere(var1)) {
            Log.log("forager", "walking to %s for log %s: not getting any closer, giving that spot up", Log.p(Forager.spot), Log.p(Forager.walkLog));
            var6 = Walker.Status.FAILED;
        }

        if (var6 != Walker.Status.WALKING) {
            nearingSpot = null;
            recent.clear();
        }

        if (var6 == Walker.Status.FAILED && var1.onGround() && var1.getY() - Forager.spot.getY() > 4.0 && unsafeFloor(var1.position())) {
            // up on top of the tree with no way down to it: another tree (it can warp to that one)
            Log.log("forager", "on top of the tree with no way down to %s: going to another one", Log.p(Forager.spot));
            Forager.walkFrom = null;
            Forager.leave(var0, System.currentTimeMillis());
            Forager.status = "No way down to this tree, going to another one";
            return;
        }

        if (var6 != Walker.Status.WALKING || Forager.ticks >= 400) {
            Forager.walkFrom = null;
            if (var6 == Walker.Status.ARRIVED) {
                Forager.tried.add(Forager.spot);
            } else {
                Forager.unreachable.add(Forager.spot);
            }

            Walker.stop();
            Forager.spot = null;
            Forager.set(Forager.Phase.PICK);
        }
    }

    static Vec3 foot(Set<BlockPos> var0, BlockPos var1) {
        double var2 = 0.0;
        double var4 = 0.0;
        int var6 = 0;

        for (BlockPos var8 : var0) {
            if (var8.getY() == var1.getY() && Math.abs(var8.getX() - var1.getX()) <= 4 && Math.abs(var8.getZ() - var1.getZ()) <= 4) {
                var2 += var8.getX() + 0.5;
                var4 += var8.getZ() + 0.5;
                var6++;
            }
        }

        return var6 == 0 ? Vec3.atCenterOf(var1) : new Vec3(var2 / var6, var1.getY() + 0.5, var4 / var6);
    }

    static void endWalk(Minecraft var0) {
        Chopper.attack(var0, false);
        Walker.stop();
        Forager.spot = null;
        Forager.set(Forager.Phase.PICK);
    }

    static void move(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        if (var2 == null) {
            if (Forager.keys != 0) {
                hold(var0, 0);
            }

            Forager.keysDone = false;
        } else if (!Forager.keysDone) {
            Vec3 var3 = var1.getDeltaMovement();
            double var4 = var2.x - var1.getX();
            double var6 = var2.z - var1.getZ();
            float var8 = var1.getYRot();
            if (Forager.keys == 0) {
                if (Math.hypot(var4, var6) > 0.25) {
                    hold(var0, keysFor(Mth.wrapDegrees(Math.toDegrees(Math.atan2(var6, var4)) - 90.0 - var8)));
                    Forager.keysYaw = var8;
                } else {
                    Forager.keysDone = true;
                }
            } else if (arriving(var4, var6, var3.x, var3.z) || Math.abs(Mth.wrapDegrees(var8 - Forager.keysYaw)) > 50.0F) {
                hold(var0, 0);
                Forager.keysDone = true;
            }
        }
    }

    static boolean arriving(double var0, double var2, double var4, double var6) {
        double var8 = Math.hypot(var0, var2);
        return var8 < 0.15 || Math.hypot(var4, var6) > 0.02 && (var4 * var0 + var6 * var2) / var8 * 5.0 >= var8 - 0.1;
    }

    static int keysFor(double var0) {
        return (Math.abs(var0) < 67.5 ? 1 : 0)
            | (Math.abs(var0) > 112.5 ? 2 : 0)
            | (var0 < -22.5 && var0 > -157.5 ? 4 : 0)
            | (var0 > 22.5 && var0 < 157.5 ? 8 : 0);
    }

    static void hold(Minecraft var0, int var1) {
        var0.options.keyUp.setDown((var1 & 1) != 0);
        var0.options.keyDown.setDown((var1 & 2) != 0);
        var0.options.keyLeft.setDown((var1 & 4) != 0);
        var0.options.keyRight.setDown((var1 & 8) != 0);
        Forager.keys = var1;
    }

    static boolean perchFor(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        if (true) {
            return false; // the etherwarp onto a branch failed more often than not: chop from the ground instead
        }
        // one etherwarp up onto the branches per tree, never hopping around from branch to branch
        if (!Forager.perched && Forager.cfg().branchSizes[TreeScanner.sizeOf(Forager.tree)] && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER) && HuntWarps.etherSlot(var1) >= 0 && !LobbySwap.lowMana()) {
            BlockPos var3 = null;
            double var4 = Double.MAX_VALUE;
            Vec3 var6 = Vec3.atCenterOf(var2);

            for (int var7 = -4; var7 <= 4; var7++) {
                for (int var8 = -4; var8 <= 4; var8++) {
                    for (int var9 = -4; var9 <= 1; var9++) {
                        BlockPos var10 = var2.offset(var7, var9, var8);
                        if (!Forager.perchTried.contains(var10) && !var10.equals(var2) && EtherRay.landing(Forager.level, var10)) {
                            double var11 = new Vec3(var10.getX() + 0.5, var10.getY() + 1 + 1.62, var10.getZ() + 0.5).distanceTo(var6);
                            if (!(var11 > 4.2)) {
                                double var13 = var11 + (Forager.tree.contains(var10) ? 0.3 : 0.0) + (var10.getY() < var2.getY() - 2 ? 0.5 : 0.0);
                                if (var13 < var4) {
                                    var4 = var13;
                                    var3 = var10;
                                }
                            }
                        }
                    }
                }
            }

            if (var3 == null) {
                return false;
            } else {
                Forager.perchTried.add(var3);
                Forager.perched = true;
                Forager.perchAt = var3;
                Forager.perchTicks = 0;
                Chopper.letGo(var0);
                Walker.stop();
                HuntEther.begin(var3);
                Forager.set(Forager.Phase.PERCH);
                Forager.status = "Etherwarping onto a branch";
                return true;
            }
        } else {
            return false;
        }
    }

    static void perch(Minecraft var0, LocalPlayer var1, long var2) {
        Forager.progressAt = var2;
        if (++Forager.perchTicks > 300) {
            HuntEther.end(var0);
            Forager.set(Forager.Phase.PICK);
        } else {
            HuntEther.Result var4 = HuntEther.tick(var0, var1, HuntWarps.etherSlot(var1));
            if (var4 != HuntEther.Result.GOING) {
                HuntEther.end(var0);
                AxeThrow.takeAxe(var1, true);
                Forager.progressAt = var2;
                Forager.status = var4 == HuntEther.Result.DONE ? "On the branch: chopping" : "Couldn't get onto the branch";
                Forager.set(Forager.Phase.PICK);
            }
        }
    }

    /**
     * Extra cost for a log right by the one just broken (the same branch): go for a different branch next instead of
     * eating along one branch log by log in the same pattern every time. Trunk logs are exempt (trunk first).
     */
    static double sameBranch(BlockPos log) {
        BlockPos last = Forager.lastBroke;
        if (last == null || Forager.trunk.contains(log)) {
            return 0.0;
        }
        // keep eating along the branch it's on (small turns), instead of jumping to the other side of the tree
        // after every log: that swung the camera left, right, left
        double d = Math.sqrt(log.distSqr(last));
        return d <= 3.0 ? -20.0 + 4.0 * d : 0.0;
    }

    static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4) {
        return fromHere(var0, var1, var2, var3, var4, Forager.nearest);
    }

    static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4, boolean var6) {
        Vec3 var7 = var1.add(0.0, var0.getEyeHeight(), 0.0);
        if (var6) {
            double var17 = var0.blockInteractionRange() + 0.7;
            HashMap<BlockPos, Double> var10 = new HashMap<>();

            for (BlockPos var20 : var2) {
                if (!Forager.failed.contains(var20) && !Forager.skip.containsKey(var20)) {
                    Vec3 var22 = Vec3.atCenterOf(var20);
                    Vec3 var24 = var7.add(0.0, Math.clamp(var22.y - var7.y, 0.0, var4), 0.0);
                    double var26 = var22.distanceTo(var24);
                    if (var26 <= var17) {
                        var10.put(var20, Chopper.turn(var0, var24, var22) + 6.0 * var26 - 25.0 * airAround(var20, null) + hardCost(var0, var24, var20) + sameBranch(var20));
                    }
                }
            }

            ArrayList<BlockPos> var19 = new ArrayList<>(var10.keySet());
            var19.sort(Comparator.comparingDouble(var10::get));

            for (int var21 = 0; var21 < Math.min(var19.size(), var4 > 0.0 ? 20 : 40); var21++) {
                Vec3 var23 = var4 > 0.0 ? null : Chopper.aimNear(var0, var7, var19.get(var21));
                Forager.Shot var25 = var4 > 0.0 ? ForagerJumps.hop(var0, var1, var4, var19.get(var21)) : (var23 == null ? null : new Forager.Shot(var19.get(var21), var23));
                if (var25 != null) {
                    return var25;
                }
            }

            return null;
        } else {
            Forager.Shot var8 = null;
            double var9 = Double.MAX_VALUE;

            for (BlockPos var12 : var2) {
                if (var12.getY() > var3 + 1) {
                    break;
                }

                if (!Forager.failed.contains(var12) && !Forager.skip.containsKey(var12)) {
                    Vec3 var13 = var4 > 0.0 ? null : Chopper.aimNear(var0, var7, var12);
                    Forager.Shot var14 = var4 > 0.0 ? ForagerJumps.hop(var0, var1, var4, var12) : (var13 == null ? null : new Forager.Shot(var12, var13));
                    if (var14 != null) {
                        double var15 = Chopper.turn(var0, var7.add(0.0, var14.lo(), 0.0), var14.aim())
                            - 25.0 * airAround(var12, null)
                            + hardCost(var0, var7.add(0.0, var14.lo(), 0.0), var12)
                            + sameBranch(var12);
                        if (var15 < var9) {
                            var9 = var15;
                            var8 = var14;
                        }
                    }
                }
            }

            return var8;
        }
    }

    static double hardCost(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        int var3 = Forager.cfg().preferOpen;
        return var3 <= 0 ? 0.0 : 70.0 * var3 / 100.0 * hard(Forager.level, var0, var1, var2);
    }

    static double hard(BlockGetter var0, Entity var1, Vec3 var2, BlockPos var3) {
        int var4 = 0;

        for (BlockPos var6 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
            if (!var6.equals(var3) && var0.getBlockState(var6).getBlock() instanceof LeavesBlock) {
                var4 += var6.distManhattan(var3) == 1 ? 2 : 1;
            }
        }

        Vec3 var25 = Vec3.atCenterOf(var3);
        Vec3 var26 = var25.subtract(var2);
        double var7 = var26.length();
        HashSet var9 = new HashSet();

        for (double var10 = 0.3; var10 < var7 - 0.7; var10 += 0.25) {
            Vec3 var12 = var2.add(var26.scale(var10 / var7));
            BlockPos var13 = BlockPos.containing(var12);
            if (!var13.equals(var3) && var0.getBlockState(var13).getBlock() instanceof LeavesBlock) {
                var9.add(var13.immutable());
            }
        }

        int var27 = 0;
        int var11 = 0;

        for (Direction var15 : Direction.values()) {
            Vec3 var16 = Vec3.atLowerCornerOf(var15.getUnitVec3i());
            if (!(var2.subtract(var25).dot(var16) <= 0.55)) {
                Vec3 var17 = var25.add(var16.scale(0.5));

                for (double[] var21 : new double[][]{{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}}) {
                    Vec3 var22 = switch (var15.getAxis()) {
                        case X -> var17.add(0.0, var21[0], var21[1]);
                        case Y -> var17.add(var21[0], 0.0, var21[1]);
                        case Z -> var17.add(var21[0], var21[1], 0.0);
                    };
                    var11++;
                    ClipContext var23 = var1 == null
                        ? new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            CollisionContext.empty()
                        )
                        : new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            var1
                        );
                    BlockHitResult var24 = var0.clip(var23);
                    if (var24.getType() == Type.BLOCK && var24.getBlockPos().equals(var3)) {
                        var27++;
                    }
                }
            }
        }

        double var29 = var11 == 0 ? 0.0 : (double)var27 / var11;
        return Math.clamp(0.4 * Math.min(1.0, var4 / 24.0) + 0.35 * Math.min(1.0, var9.size() / 3.0) + 0.25 * (1.0 - var29), 0.0, 1.0);
    }

    static double airAround(BlockPos var0, BlockPos var1) {
        return air(var0, var1xx -> var1xx.equals(var1) || Forager.level.getBlockState(var1xx).getShape(Forager.level, var1xx).isEmpty());
    }

    static double air(BlockPos var0, Predicate<BlockPos> var1) {
        int var2 = 0;

        for (BlockPos var4 : BlockPos.betweenClosed(var0.offset(-1, -1, -1), var0.offset(1, 1, 1))) {
            if (!var4.equals(var0) && var1.test(var4)) {
                var2 += var4.distManhattan(var0) == 1 ? 2 : 1;
            }
        }

        return var2 / 32.0;
    }

    private static long closeStopAt;
    private static long closeStopBlockUntil;
    private static Vec3 closeStopFrom;

    /** The closest log of the tree is within 3 blocks of your eyes and you can hit it from here. */
    static boolean closeEnoughToChop(LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockPos best = null;
        double bestD = 3.0;
        for (BlockPos b : TreeScanner.remaining(p)) {
            double dx = Math.max(0.0, Math.abs(b.getX() + 0.5 - eye.x) - 0.5);
            double dy = Math.max(0.0, Math.abs(b.getY() + 0.5 - eye.y) - 0.5);
            double dz = Math.max(0.0, Math.abs(b.getZ() + 0.5 - eye.z) - 0.5);
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (d <= bestD) {
                bestD = d;
                best = b;
            }
        }
        return best != null && Chopper.aimAt(p, eye, best) != null;
    }

    static BlockPos findSpot(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        ArrayList<Forager.Spot> var3 = new ArrayList<>();
        Vec3 var4 = var1.position();
        double var5 = var1.blockInteractionRange() + 0.9;
        // the base of the tree is chopped standing on the ground at about its level, never by jumping at it
        boolean base = TreeScanner.startingTree(var2);
        double trunkX = var2.getX() + 0.5;
        double trunkZ = var2.getZ() + 0.5;
        if (!Forager.foot.isEmpty()) {
            trunkX = 0.0;
            trunkZ = 0.0;
            for (BlockPos f : Forager.foot) {
                trunkX += f.getX() + 0.5;
                trunkZ += f.getZ() + 0.5;
            }
            trunkX /= Forager.foot.size();
            trunkZ /= Forager.foot.size();
        }
        double var7 = Forager.cfg().jump && !base ? ForagerJumps.jumpHeight(var1) : 0.0;
        // trunk mined out: the middle of the tree is open now, and the branches are all round it. Stand in it
        // (it stayed out at the edge and reached, then walked round for the far side's logs)
        boolean trunkGone = !Forager.trunk.isEmpty();
        for (BlockPos t : Forager.trunk) {
            if (Forager.level.getBlockState(t).is(net.minecraft.tags.BlockTags.LOGS)) {
                trunkGone = false;
                break;
            }
        }

        for (int var9 = -4; var9 <= 4; var9++) {
            for (int var10 = -4; var10 <= 4; var10++) {
                for (int var11 = base ? -5 : -((int)Math.ceil(Math.min(12.0, var7) + var5 + var1.getEyeHeight())); var11 <= 2; var11++) {
                    BlockPos var12 = var2.offset(var9, var11, var10);
                    if (!Forager.unreachable.contains(var12) && !Forager.tried.contains(var12)) {
                        Vec3 var13 = Vec3.atBottomCenterOf(var12);
                        double var14 = Vec3.atCenterOf(var2).y - var13.y - var1.getEyeHeight();
                        double var16 = Math.max(0.0, var14 - var7);
                        if (!(var9 * var9 + var10 * var10 + var16 * var16 > var5 * var5) && standable(var0, var1, var13)) {
                            double var18 = Math.hypot(var13.x - var4.x, var13.z - var4.z) + Math.abs(var13.y - var4.y) * 1.5;
                            // stand on the ground within about 4 blocks of the trunk, not wherever is nearest to each log
                            // (that walked it round and round the tree)
                            double fromTrunk = Math.hypot(var13.x - trunkX, var13.z - trunkZ);
                            boolean sameLevel = Math.abs(var13.y - var4.y) <= 1.0;
                            // up on a ledge/branch already: staying at this height may be further from the trunk
                            if (trunkGone) {
                                // trunk gone: pull in toward the middle (within ~1.5 blocks of it)
                                var18 += Math.max(0.0, fromTrunk - 1.5) * 2.5;
                            } else {
                                var18 += Math.max(0.0, fromTrunk - (sameLevel ? 6.0 : 4.0)) * (sameLevel ? 3.0 : 6.0);
                            }
                            // going down costs a lot more than across: it dropped to the ground, then had to jump
                            // (or warp) all the way back up for the next logs
                            if (var13.y < var4.y - 1.0 && !base) {
                                var18 += (var4.y - var13.y) * 3.0;
                            }
                            // standing on leaves or a branch: only if no spot on real ground is anywhere near as good
                            net.minecraft.world.level.block.state.BlockState under = Forager.level.getBlockState(var12.below());
                            if (under.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock || under.is(net.minecraft.tags.BlockTags.LOGS)) {
                                var18 += 10.0;
                            }
                            var3.add(new Forager.Spot(var12, var18));
                        }
                    }
                }
            }
        }

        var3.sort(Comparator.comparingDouble(Forager.Spot::score));
        BlockPos var20 = null;
        double var21 = 0.0;

        for (Forager.Spot var23 : var3) {
            if (var20 != null && var23.score() > var21 + 4.0) {
                break;
            }

            Vec3 var24 = Vec3.atBottomCenterOf(var23.feet());
            if (Chopper.aimAt(var1, var24.add(0.0, var1.getEyeHeight(), 0.0), var2) != null) {
                return var23.feet();
            }

            if (var20 == null
                && !base
                && Forager.cfg().jump
                && !Forager.lowHead.contains(var23.feet())
                && Forager.level.getFluidState(var23.feet()).isEmpty()
                && ForagerJumps.hop(var1, var24, ForagerJumps.room(var0, var1, var24), var2) != null) {
                var20 = var23.feet();
                var21 = var23.score();
            }
        }

        return var20;
    }

    static boolean standable(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        AABB var3 = var1.getDimensions(var1.getPose()).makeBoundingBox(var2).deflate(0.01);
        return var0.level.noCollision(var1, var3) && !var0.level.noCollision(var1, var3.move(0.0, -0.1, 0.0)) && !unsafeFloor(var2)
            // never right next to a void edge (fell off one twice at the same tree)
            && !com.ryclient.pathfinding.PathSearch.nearVoid(var0.level, var2, 1.5)
            && !com.ryclient.pathfinding.PathSearch.byPad(var0.level, BlockPos.containing(var2.x, var2.y + 0.01, var2.z));
    }

    /**
     * The feet here rest on a log of a kind being chopped with no solid, non-log ground within 6 blocks below: when the
     * tree comes down (Treecapitator takes it all at once) you'd drop a long way or into the void.
     */
    static boolean unsafeFloor(Vec3 feet) {
        if (Forager.level == null) {
            return false;
        }
        boolean onLog = false;
        for (double dx : new double[]{-0.29, 0.29}) {
            for (double dz : new double[]{-0.29, 0.29}) {
                BlockPos b = BlockPos.containing(feet.x + dx, feet.y - 0.05, feet.z + dz);
                net.minecraft.world.level.block.state.BlockState fs = Forager.level.getBlockState(b);
                if (Forager.logs.contains(fs.getBlock()) || fs.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) {
                    onLog = true; // logs or leaves: part of the tree, gone when it's felled
                }
            }
        }
        if (!onLog) {
            return false;
        }
        BlockPos under = BlockPos.containing(feet.x, feet.y - 0.05, feet.z);
        for (int i = 1; i <= 6; i++) {
            BlockPos b = under.below(i);
            net.minecraft.world.level.block.state.BlockState st = Forager.level.getBlockState(b);
            if (!st.isAir() && !Forager.logs.contains(st.getBlock()) && !(st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)
                && !st.getCollisionShape(Forager.level, b).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
