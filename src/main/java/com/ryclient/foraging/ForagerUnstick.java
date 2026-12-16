package com.ryclient.foraging;

import com.ryclient.core.Log;
import com.ryclient.pathfinding.Walker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Watchdog for the forager: when it's neither moving nor cutting logs (fell somewhere and sits there, or the
 * pathfinder gave up and nothing picked a new target), it gets itself going again, a bit harder each time:
 *  1. after 6 s: forget the current spot/shot and pick again
 *  2. after 12 s: give up on this tree, clear the "can't reach" memory and look for another
 *  3. after 20 s: etherwarp to the best landing next to the nearest other tree
 * Then it starts over. The general "stuck" failsafe still stops everything if none of this helps for long.
 */
final class ForagerUnstick {
    private ForagerUnstick() {
    }

    private static Vec3 at;
    private static int logs = -1;
    private static long since;
    private static int stage;

    static void reset() {
        at = null;
        logs = -1;
        since = 0;
        stage = 0;
    }

    static void tick(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        boolean busyElsewhere = Forager.waiting() || com.ryclient.pathfinding.WarpTo.running()
            || Forager.phase == Forager.Phase.THROW || mc.gui.screen() != null;
        if (at == null || busyElsewhere || p.position().distanceTo(at) > 1.5 || Forager.logsCut() != logs) {
            at = p.position();
            logs = Forager.logsCut();
            since = now;
            stage = 0;
            return;
        }
        long idle = now - since;
        if (stage == 0 && idle > 6000L) {
            stage = 1;
            Log.log("forager", "unstick 1: idle %d s at %s in %s: picking again", idle / 1000, Log.p(p.blockPosition()), Forager.phase);
            Walker.stop();
            Chopper.release(mc, true);
            Forager.spot = null;
            Forager.shot = null;
            Forager.onWay = null;
            Forager.set(Forager.Phase.PICK);
        } else if (stage == 1 && idle > 12000L) {
            stage = 2;
            Log.log("forager", "unstick 2: still idle: leaving this tree");
            Forager.unreachable.clear();
            Forager.tried.clear();
            Walker.stop();
            Forager.leave(mc, now);
            Forager.set(Forager.Phase.PICK);
        } else if (stage == 2 && idle > 20000L) {
            stage = 3;
            BlockPos tree = nearestTree(p);
            BlockPos land = tree == null ? null : ApproachPlanner.best(mc, p, tree);
            if (land != null && com.ryclient.hunting.HuntWarps.etherSlot(p) >= 0 && !com.ryclient.pathfinding.LobbySwap.lowMana()) {
                Log.log("forager", "unstick 3: etherwarping out to %s (tree %s)", Log.p(land), Log.p(tree));
                Forager.status = "Stuck: warping to another tree";
                Walker.stop();
                Chopper.release(mc, true);
                com.ryclient.pathfinding.WarpTo.startNear(mc, land);
            } else {
                Log.log("forager", "unstick 3: no tree in sight to warp to");
            }
        } else if (stage == 3 && idle > 30000L) {
            // start the ladder again from here
            since = now;
            stage = 0;
        }
    }

    /** The remembered tree nearest you, not the one you're on (any tree it can see from here will do). */
    private static BlockPos nearestTree(LocalPlayer p) {
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos b : TreeMemory.near(p.blockPosition(), 50)) {
            double d = Math.hypot(b.getX() - p.getX(), b.getZ() - p.getZ());
            if (d > 6.0 && d < bd) {
                bd = d;
                best = b;
            }
        }
        return best;
    }
}
