package com.ryclient.pathfinding;

import com.ryclient.core.Log;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Watchdog for every walk, whichever macro asked for it (foraging, mining, hunting, pests, /h goto...): a macro keeps
 * asking the walker for a goal but you don't move (fell into a hole and sit there, wedged on something, the path
 * search keeps failing). Gets it going again, a bit harder each time:
 *  1. after 5 s: throw the path away and plan from scratch
 *  2. after 9 s: plan again steering clear of this spot, with a jump to get off whatever it's caught on
 *  3. after 14 s: etherwarp to ground next to the goal (several hops if needed)
 * then starts over. Macros' own give-up rules (and the general "stuck" failsafe) still apply on top.
 */
public final class PathUnstick {
    private PathUnstick() {
    }

    private static Vec3 at;
    private static long since;
    private static int stage;
    private static int jumpTicks;
    /** Our own warp is running: the walker stands still meanwhile so the macro's walk doesn't fight it. */
    private static boolean warping;

    public static boolean warping() {
        return warping && WarpTo.running();
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (warping && !WarpTo.running()) {
            warping = false;
            Walker.stop();
        }
        if (jumpTicks > 0) {
            jumpTicks--;
            mc.options.keyJump.setDown(jumpTicks > 2);
        }
        Vec3 goal = Walker.askedGoal();
        long now = System.currentTimeMillis();
        if (p != null && goal != null && boost(mc, p, goal, now)) {
            return;
        }
        boolean walking = p != null && goal != null && now - Walker.askedAt() < 500L && mc.gui.screen() == null
            && !WarpTo.running() && !com.ryclient.pathfinding.aotv.AirGo.running();
        if (!walking || at == null || p.position().distanceTo(at) > 1.5 || p.position().distanceTo(goal) < 2.0) {
            at = p == null ? null : p.position();
            since = now;
            stage = 0;
            return;
        }
        long idle = now - since;
        if (stage == 0 && idle > 5000L) {
            stage = 1;
            Log.log("unstick", "walk to %s: not moved for 5 s at %s: planning from scratch", Log.p(BlockPos.containing(goal)), Log.p(p.blockPosition()));
            BlockDump.auto(net.minecraft.client.Minecraft.getInstance());
            Walker.stop();
        } else if (stage == 1 && idle > 9000L) {
            stage = 2;
            Log.log("unstick", "still stuck: avoiding this spot and jumping");
            PathSearch.avoidAround(p.blockPosition(), 6000L);
            Walker.stop();
            jumpTicks = 8;
        } else if (stage == 2 && idle > 14000L) {
            stage = 3;
            BlockPos land = landNear(mc, goal);
            if (land != null && com.ryclient.hunting.HuntWarps.etherSlot(p) >= 0 && !LobbySwap.lowMana()
                && !com.ryclient.pathfinding.route.NoAbilityZones.blocked(p.position())) {
                Log.log("unstick", "still stuck: etherwarping to %s next to the goal", Log.p(land));
                Walker.stop();
                WarpTo.startNear(mc, land);
                warping = WarpTo.running();
            } else {
                Log.log("unstick", "still stuck and can't warp (no etherwarp item, mana, or ground near the goal)");
            }
        } else if (stage == 3 && idle > 25000L) {
            since = now;
            stage = 0;
        }
    }

    private static long boostCheckedAt;
    private static long boostWarpedAt;

    /**
     * Any macro's walk: etherwarp over as much of it as possible. Once a second, while a macro is walking a path with
     * 12+ blocks left, warp to the furthest spot on it you can hit from here; the walker (and its AOTV hops) does the
     * rest. Out of mana (or no etherwarp item, or not allowed for this module): it just walks, AOTV hopping where it
     * can. True when it started a warp this tick.
     */
    private static boolean boost(Minecraft mc, LocalPlayer p, Vec3 goal, long now) {
        if (now - Walker.askedAt() > 500L || now - boostCheckedAt < 1000L || now - boostWarpedAt < 1500L
            || WarpTo.running() || GoTo.running() || com.ryclient.pathfinding.aotv.AirGo.running() || !p.onGround()
            || mc.gui.screen() != null || !com.ryclient.fish.config.ModConfig.get().rotation.dynamicTravel) {
            return false;
        }
        boostCheckedAt = now;
        if (!com.ryclient.pathfinding.travel.TravelModes.allowsNow(com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER)
            || com.ryclient.hunting.HuntWarps.etherSlot(p) < 0 || LobbySwap.lowMana()
            || com.ryclient.pathfinding.route.NoAbilityZones.blocked(p.position())) {
            return false;
        }
        java.util.List<BlockPos> path = Walker.path();
        if (path == null || path.isEmpty()) {
            return false;
        }
        int from = Math.max(0, Walker.pathIndex());
        if (path.size() - from < 12) {
            return false;
        }
        Vec3 eye = p.position().add(0.0, EtherRay.eyeHeight(mc), 0.0);
        double range = com.ryclient.hunting.HuntEther.range();
        int casts = 0;
        int step = Math.max(1, (path.size() - from) / 24);
        for (int i = path.size() - 1; i >= from + 8 && casts < 10; i -= step) {
            BlockPos land = path.get(i).below();
            double d = Vec3.atCenterOf(land).distanceTo(p.position());
            if (d < 10.0) {
                break; // the rest is close: walk / AOTV it
            }
            if (Vec3.atCenterOf(land).distanceTo(eye) > range - 1.0 || !EtherRay.landing(mc.level, land)) {
                continue;
            }
            casts++;
            if (EtherAim.castAim(mc.level, p, eye, land, range) != null) {
                Log.log("unstick", "walk to %s: etherwarping to %s, skips %d blocks of path", Log.p(BlockPos.containing(goal)), Log.p(land), i - from);
                boostWarpedAt = now;
                Walker.stop();
                WarpTo.start(mc, land, null);
                warping = WarpTo.running();
                return warping;
            }
        }
        return false;
    }

    /** Ground you can warp onto within 4 blocks of the goal, nearest first. */
    private static BlockPos landNear(Minecraft mc, Vec3 goal) {
        BlockPos g = BlockPos.containing(goal);
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (BlockPos b : BlockPos.betweenClosed(g.offset(-4, -4, -4), g.offset(4, 2, 4))) {
            double d = Vec3.atBottomCenterOf(b.above()).distanceTo(goal);
            if (d < bd && EtherRay.landing(mc.level, b)) {
                bd = d;
                best = b.immutable();
            }
        }
        return best;
    }
}
