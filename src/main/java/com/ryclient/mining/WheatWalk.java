package com.ryclient.mining;

import com.ryclient.pathfinding.Walker;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;

/** Walking destinations only. The miner calls this after the normal breaking tick. */
final class WheatWalk {
    private Set<BlockPos> field = Set.of();
    private final Map<BlockPos, Long> retry = new HashMap<>();
    private BlockPos goal;
    private long nextScan;



    // Follow the soil, including harvested gaps. Positions are at crop height.
    static Set<BlockPos> connected(BlockPos seed, Predicate<BlockPos> soil) {
        Set<BlockPos> result = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        result.add(seed);
        queue.add(seed);
        while (!queue.isEmpty() && result.size() < 4096) {
            BlockPos p = queue.remove();
            for (BlockPos n : List.of(p.north(), p.south(), p.east(), p.west())) {
                if (!result.contains(n) && soil.test(n)) {
                    result.add(n);
                    queue.add(n);
                }
            }
        }
        return result;
    }

    private static boolean soil(ClientLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos.below()).is(Blocks.FARMLAND);
    }

    private static boolean ripe(ClientLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE;
    }

    static BlockPos nearest(Iterable<BlockPos> candidates, Vec3 feet, double range,
                            Predicate<BlockPos> eligible) {
        double best = range * range;
        BlockPos found = null;
        for (BlockPos pos : candidates) {
            double dx = pos.getX() + .5 - feet.x, dz = pos.getZ() + .5 - feet.z;
            double dy = pos.getY() - feet.y;
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= best && eligible.test(pos)) {
                found = pos.immutable();
                best = d;
            }
        }
        return found;
    }

    private int emptyChecks, failures;
    private Vec3 progress;
    private int stationary, travelTicks;
    private int pauseTicks;
    private boolean clearing;
    private BlockPos approach;
    private boolean started;
    private final Map<BlockPos,Long> completed = new HashMap<>();

    // Keep a heading across a swath instead of turning to each newly exposed stalk.
    static BlockPos patch(Set<BlockPos> field, Vec3 feet, Vec3 forward, Predicate<BlockPos> ready) {
        BlockPos best = null;
        double score = Double.POSITIVE_INFINITY;
        for (BlockPos p : field) {
            if (!ready.test(p)) continue;
            double x = p.getX()+.5-feet.x, z = p.getZ()+.5-feet.z;
            double distance = Math.hypot(x,z);
            double alignment = (x*forward.x + z*forward.z) / Math.max(.01,distance);
            double cost = Math.abs(distance-7) + 4*(1-alignment);
            if (cost < score) {
                best = p;
                score = cost;
            }
        }
        return best;
    }

    // The goal remains useful after its center is harvested if its neighbors still need a pass.
    static boolean useful(BlockPos center, Set<BlockPos> field, Predicate<BlockPos> ready) {
        if (ready.test(center)) return true;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-2,0,-2), center.offset(2,0,2))) {
            if (field.contains(p) && ready.test(p)) return true;
        }
        return false;
    }

    BlockPos plan(Vec3 feet, Vec3 forward, int range, long tick, boolean busy,
                  Predicate<BlockPos> farmland, Predicate<BlockPos> mature) {
        retry.values().removeIf(t -> t <= tick);
        completed.values().removeIf(t -> t <= tick);
        Predicate<BlockPos> ready = p -> !retry.containsKey(p) && mature.test(p);
        BlockPos under = BlockPos.containing(feet.add(0,.2,0));
        if (!started) {
            started = true;
            if (farmland.test(under)) field = connected(under, farmland);
        }
        if (goal != null && useful(goal, field, ready)) return goal;
        goal = approach = null;
        if (tick < nextScan) return null;
        if (!field.isEmpty()) {
            // Search the entire connected plot, even if we walked beyond the initial scan radius.
            BlockPos local = patch(field, feet, forward, ready);
            if (local != null) {
                emptyChecks = 0;
                return select(local);
            }
            // Confirm with a second scan after delayed block updates. Never switch while harvesting.
            if (busy || ++emptyChecks < 2) {
                nextScan = tick + 4;
                return null;
            }
            for (BlockPos p : field) completed.put(p, tick + 100);
            field = Set.of();
            emptyChecks = 0;
        }
        if (busy) return null;
        BlockPos entry = nearest(BlockPos.betweenClosed(under.offset(-range,-5,-range),
                under.offset(range,5,range)), feet, range,
                p -> !completed.containsKey(p) && ready.test(p) && farmland.test(p));
        if (entry == null) {
            nextScan = tick + 15;
            return null;
        }
        field = connected(entry, farmland);
        return select(entry);
    }

    private BlockPos select(BlockPos p) {
        progress = null;
        failures = stationary = travelTicks = 0;
        goal = approach = p;
        return p;
    }

    boolean stalled(Vec3 feet) {
        if (progress == null || feet.distanceToSqr(progress) > .36) {
            progress = feet;
            stationary = 0;
        }
        return ++stationary >= 30 || ++travelTicks >= 260;
    }

    void reroute(Vec3 feet, long tick) {
        // Try a walkable neighboring tile within harvesting reach before deferring the patch.
        if (++failures == 1) {
            BlockPos alternate = nearest(field, feet, Double.MAX_VALUE, p -> {
                double d = p.distSqr(goal);
                return d >= 4 && d <= 9 && !retry.containsKey(p);
            });
            if (alternate != null) {
                approach = alternate;
                progress = null;
                travelTicks = 0;
                return;
            }
        }
        for (BlockPos p : field) if (p.distSqr(goal) <= 4) retry.put(p,tick+80);
        goal = approach = null;
    }

    String tick(Minecraft mc, int range, long tick, boolean busy) {
        Vec3 feet = mc.player.position();
        Vec3 facing = Vec3.directionFromRotation(0,mc.player.getYRot());
        BlockPos previous = goal;
        BlockPos target = plan(feet, facing, range, tick, busy, p -> soil(mc.level,p), p -> ripe(mc.level,p));
        if (target == null) {
            if (previous != null) Walker.stop();
            else Walker.halt();
            return busy ? "Harvesting wheat" : "Checking for ripe wheat";
        }
        // Let the existing breaker clear a dense patch before walking beyond its reach.
        if (!busy) {
            clearing = false;
            pauseTicks = 0;
        } else {
            int count = 0;
            double radius = Math.max(1,mc.player.blockInteractionRange() - .5);
            Vec3 eye=mc.player.getEyePosition();
            BlockPos center=BlockPos.containing(eye);
            int r=(int)Math.ceil(radius);
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-r,-r,-r),center.offset(r,r,r))) {
                if (eye.distanceToSqr(p.getX()+.5,p.getY()+.5,p.getZ()+.5)<=radius*radius && field.contains(p)
                        && ripe(mc.level,p) && ++count >= 10) break;
            }
            // Resume at a lower threshold so movement does not toggle every other tick.
            clearing = count >= (clearing ? 4 : 10);
            if (clearing && ++pauseTicks <= 40) {
                Walker.halt();
                return "Clearing wheat nearby";
            }
            if (!clearing) pauseTicks = 0;
        }
        if (!target.equals(previous)) Walker.stop();
        Walker.Status state = Walker.walkTo(mc,mc.player,Vec3.atBottomCenterOf(approach),1.1,null);
        if (state == Walker.Status.WALKING && !stalled(feet)) return "Walking to wheat";
        Walker.stop();
        if (state == Walker.Status.ARRIVED && busy && ++travelTicks < 260) {
            progress = null;
            return "Harvesting wheat";
        }
        reroute(feet,tick);
        return "Checking another approach";
    }
}
