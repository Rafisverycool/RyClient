package com.ryclient.foraging;

import com.ryclient.core.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where to etherwarp to get to a tree: not one fixed spot, but the best of the ground spots all round it. Splits the
 * ground around the tree into 8 directions, keeps the best spot in each, and scores each one by the warp plus the
 * walk from there to the tree (jumps up count a lot, a walk with something in the way more). So a spot on the near
 * side you can see straight away beats one round the back that needs a detour, and one on the far side that's level
 * with the tree beats one below it that needs a climb.
 *
 * While chopping (you stand still) it works these out in the background for every remembered tree nearby, so when the
 * next tree is picked the landing is already known.
 */
public final class ApproachPlanner {
    private ApproachPlanner() {
    }

    private static final double RANGE = 56.0;
    /** One etherwarp, in seconds (aim, crouch, click, land). */
    private static final double WARP_S = 1.1;
    private static final double WALK_SPEED = 4.3;

    record Plan(BlockPos land, double cost, BlockPos from, long at) {
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "RyClient approach planner");
        t.setDaemon(true);
        return t;
    });
    /** Tree base (as long) -> best landing worked out from {@link Plan#from}. */
    private static final Map<Long, Plan> CACHE = new ConcurrentHashMap<>();
    private static volatile boolean busy;
    private static long lastJob;

    /** Called every tick while chopping: plans the landings for the trees round here in the background. */
    static void precompute(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        if (busy || now - lastJob < 2000L || !p.onGround() || mc.level == null) {
            return;
        }
        lastJob = now;
        Vec3 eye = p.getEyePosition();
        BlockPos from = p.blockPosition();
        List<BlockPos> trees = new ArrayList<>();
        for (BlockPos b : TreeMemory.near(from, (int) RANGE + 6)) {
            if (!Forager.tree.contains(b) && Math.hypot(b.getX() - from.getX(), b.getZ() - from.getZ()) > 8.0) {
                trees.add(b);
            }
        }
        if (trees.isEmpty()) {
            return;
        }
        Level level = mc.level;
        busy = true;
        EXEC.execute(() -> {
            try {
                for (BlockPos t : trees) {
                    Plan pl = plan(level, eye, from, t);
                    if (pl != null) {
                        CACHE.put(t.asLong(), pl);
                    } else {
                        CACHE.remove(t.asLong());
                    }
                }
            } catch (RuntimeException e) {
                // the world changed under us (chunk unloaded): try again next time
            } finally {
                busy = false;
            }
        });
    }

    /** Best landing to reach {@code target} from where you are now: the background result if it's fresh, else worked out now. */
    static BlockPos best(Minecraft mc, LocalPlayer p, BlockPos target) {
        BlockPos here = p.blockPosition();
        for (Map.Entry<Long, Plan> e : CACHE.entrySet()) {
            BlockPos t = BlockPos.of(e.getKey());
            Plan pl = e.getValue();
            if (Math.hypot(t.getX() - target.getX(), t.getZ() - target.getZ()) <= 6.0
                && pl.from().distManhattan(here) <= 2
                && System.currentTimeMillis() - pl.at() < 20000L
                && landing(mc.level, pl.land())) {
                Log.log("forager", "warp landing %s from the background plan (%.1f s)", Log.p(pl.land()), pl.cost());
                return pl.land();
            }
        }
        Plan pl = plan(mc.level, p.getEyePosition(), here, target);
        if (pl != null) {
            Log.log("forager", "warp landing %s, best of the spots round the tree (%.1f s)", Log.p(pl.land()), pl.cost());
        }
        return pl == null ? null : pl.land();
    }

    private static Plan plan(Level level, Vec3 eye, BlockPos from, BlockPos tree) {
        // best ground spot in each of 8 directions round the tree
        BlockPos[] bestIn = new BlockPos[8];
        double[] bestShape = new double[8];
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double h = Math.hypot(dx, dz);
                if (h < 1.5 || h > 6.0) {
                    continue;
                }
                int sector = (int) Math.floorMod(Math.round(Math.atan2(dz, dx) / (Math.PI / 4.0)), 8);
                for (int dy = -4; dy <= 3; dy++) {
                    BlockPos g = tree.offset(dx, dy - 1, dz);
                    if (!landing(level, g)) {
                        continue;
                    }
                    // close to the tree (about 3 out) and about level with its base
                    double shape = Math.abs(h - 3.0) + Math.abs(dy) * 1.2;
                    if (bestIn[sector] == null || shape < bestShape[sector]) {
                        bestIn[sector] = g;
                        bestShape[sector] = shape;
                    }
                }
            }
        }
        Plan best = null;
        Vec3 base = Vec3.atBottomCenterOf(tree);
        for (BlockPos g : bestIn) {
            if (g == null) {
                continue;
            }
            Vec3 top = new Vec3(g.getX() + 0.5, g.getY() + 1.0, g.getZ() + 0.5);
            if (top.distanceTo(eye) > RANGE) {
                continue;
            }
            BlockHitResult hit = level.clip(new ClipContext(eye, top, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(g)) {
                continue; // can't see it from here: would need another warp
            }
            Vec3 stand = Vec3.atBottomCenterOf(g.above());
            double flat = Math.hypot(base.x - stand.x, base.z - stand.z);
            double up = Math.max(0.0, base.y - stand.y);
            double down = Math.max(0.0, stand.y - base.y - 2.0);
            double walk = flat + up * 2.5 + down * 1.5 + (com.ryclient.pathfinding.AotvTravel.clearLine(level, stand, base) ? 0.0 : 5.0);
            double cost = WARP_S + walk / WALK_SPEED;
            if (best == null || cost < best.cost()) {
                best = new Plan(g, cost, from, System.currentTimeMillis());
            }
        }
        return best;
    }

    /** Solid ground you can stand on (not leaves, not a log, no fluid), two blocks of air above it. */
    static boolean landing(Level level, BlockPos g) {
        BlockState st = level.getBlockState(g);
        if (st.getBlock() instanceof LeavesBlock || st.is(BlockTags.LOGS) || !st.getFluidState().isEmpty()
            || st.getCollisionShape(level, g).isEmpty()) {
            return false;
        }
        return level.getBlockState(g.above()).getCollisionShape(level, g.above()).isEmpty()
            && level.getBlockState(g.above(2)).getCollisionShape(level, g.above(2)).isEmpty()
            && level.getFluidState(g.above()).isEmpty();
    }

    static void clear() {
        CACHE.clear();
    }
}
