package com.ryclient.foraging;

import com.ryclient.core.Log;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Guards for the forager against the ways it has gone wrong before:
 * <ul>
 * <li>falling into the void: remembers the last safe ground and etherwarps back onto it when falling with nothing
 * below;</li>
 * <li>warping around: at most a few etherwarps in a short time, then it walks;</li>
 * <li>looping: lots of picking/walking back and forth with no log broken leaves the tree for another one.</li>
 * </ul>
 */
final class Safety {
    private Safety() {
    }

    /** Last spot stood on that was real ground (not the tree, solid under it): where a fall gets warped back to. */
    static BlockPos lastSafe;
    private static boolean rescued;
    private static long rescueAt;

    /** Times of the forager's recent etherwarps. */
    private static final ArrayDeque<Long> warps = new ArrayDeque<>();
    private static final int MAX_WARPS = 3;
    private static final long WARP_WINDOW = 30000L;

    /** Phase changes since the last log broken, and when that streak started. */
    private static int churn;
    private static int churnCut = -1;
    private static long churnFrom;

    static void reset() {
        lastSafe = null;
        rescued = false;
        warps.clear();
        churn = 0;
        churnCut = -1;
    }

    /** Every forager tick. True while rescuing from a fall (the forager does nothing else then). */
    static boolean tick(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        if (p.onGround()) {
            rescued = false;
            BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.05, p.getZ());
            if (!ForagerWalk.unsafeFloor(p.position()) && ForagerWalk.solidGround(mc, under)) {
                lastSafe = under.immutable();
            }
        } else if (p.getDeltaMovement().y < -0.5 && voidBelow(mc, p)) {
            // falling with nothing at all below: get back onto the last real ground before it's too late
            if (!rescued) {
                rescued = true;
                rescueAt = now;
                Chopper.letGo(mc);
                Walker.stop();
                if (lastSafe != null && HuntWarps.etherSlot(p) >= 0) {
                    Log.log("forager", "falling into the void at %s: etherwarping back to %s", Log.p(p.blockPosition()), Log.p(lastSafe));
                    Forager.status = "Falling! Warping back to safe ground";
                    WarpTo.start(mc, lastSafe, null);
                } else {
                    Log.log("forager", "falling into the void at %s and nothing to warp back with", Log.p(p.blockPosition()));
                }
            }
            return true;
        }
        if (rescued && WarpTo.running() && now - rescueAt < 5000L) {
            return true;
        }
        loopCheck(mc, now);
        return false;
    }

    /** No block to land on in the 48 blocks under the player (any corner of their feet). */
    static boolean voidBelow(Minecraft mc, LocalPlayer p) {
        for (double dx : new double[]{-0.3, 0.3}) {
            for (double dz : new double[]{-0.3, 0.3}) {
                BlockPos b = BlockPos.containing(p.getX() + dx, p.getY(), p.getZ() + dz);
                for (int i = 1; i <= 48; i++) {
                    BlockPos c = b.below(i);
                    if (c.getY() < mc.level.getMinY()) {
                        break;
                    }
                    BlockState st = mc.level.getBlockState(c);
                    if (!st.isAir() && !st.getCollisionShape(mc.level, c).isEmpty()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether the forager may etherwarp now (not more than 3 times in 30 s: past that it walks). */
    static boolean mayWarp() {
        long now = System.currentTimeMillis();
        while (!warps.isEmpty() && now - warps.peekFirst() > WARP_WINDOW) {
            warps.pollFirst();
        }
        return warps.size() < MAX_WARPS;
    }

    /** For a short warp round an obstacle: keeps one back for getting to the next tree. */
    static boolean mayWarpClose() {
        return mayWarp() && warps.size() < MAX_WARPS - 1;
    }

    static void warped() {
        warps.addLast(System.currentTimeMillis());
    }

    /** Called on every phase change. */
    static void phaseChanged() {
        churn++;
    }

    /**
     * Going round in circles: 30+ phase changes (pick, walk, pick, walk...) in under 15 s with no log broken. That's
     * a loop it won't get out of by itself: leave the tree for another one.
     */
    private static void loopCheck(Minecraft mc, long now) {
        if (churnCut != Forager.logsCut || now - churnFrom > 15000L) {
            churnCut = Forager.logsCut;
            churnFrom = now;
            churn = 0;
            return;
        }
        if (churn >= 30 && !Forager.tree.isEmpty()) {
            Log.log("forager", "going round in circles (%d moves in %.0f s, no log broken): leaving this tree", churn, (now - churnFrom) / 1000.0);
            Forager.status = "Stuck on this tree, going to another one";
            churn = 0;
            churnFrom = now;
            Forager.leave(mc, now);
        }
    }
}
