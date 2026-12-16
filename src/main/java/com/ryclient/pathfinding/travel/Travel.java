package com.ryclient.pathfinding.travel;

import com.ryclient.core.Log;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.pathfinding.aotv.AirGo;
import com.ryclient.pathfinding.route.NoAbilityZones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Drop-in for {@link Walker#walkTo} that modules call each tick. Short trips and chasing mobs just walk (the walker's
 * own AOTV hops follow the module's Ground AOTV toggle). Long trips to a fixed spot fly (Air AOTV) or etherwarp
 * (Etherwarp) when the module allows it, then walk whatever is left.
 */
public final class Travel {
    /** Trips shorter than this always walk. */
    private static final double LONG = 40.0;

    private static TravelModes.Module owner;
    private static Vec3 goal;
    private static long lastPoll;
    /** Goal a fly/warp already ran for: walk the rest instead of trying again. */
    private static Vec3 done;

    private Travel() {
    }

    public static Walker.Status walkTo(TravelModes.Module m, Minecraft mc, LocalPlayer p, Vec3 to, double near, Entity follow) {
        TravelModes.using(m);
        if (follow == null && p != null && mc.level != null) {
            Walker.Status s = longTrip(m, mc, p, to, near);
            if (s != null) {
                return s;
            }
        }
        return Walker.walkTo(mc, p, to, near, follow);
    }

    /** Same as {@link #walkTo} for walkers that keep looking at something (mining, foraging) while walking. */
    public static Walker.Status walkLooking(TravelModes.Module m, Minecraft mc, LocalPlayer p, Vec3 to, double near, Vec3 look) {
        TravelModes.using(m);
        if (p != null && mc.level != null) {
            Walker.Status s = longTrip(m, mc, p, to, near);
            if (s != null) {
                return s;
            }
        }
        return Walker.walkLooking(mc, p, to, near, look);
    }

    private static Walker.Status longTrip(TravelModes.Module m, Minecraft mc, LocalPlayer p, Vec3 to, double near) {
        if (owner != null) {
            if (owner != m || goal.distanceTo(to) > 2.0) {
                stopOwned(mc, "new destination");
            } else {
                lastPoll = System.currentTimeMillis();
                if (AirGo.running() || WarpTo.running()) {
                    return Walker.Status.WALKING;
                }
                owner = null;
                done = to;
                if (p.position().distanceTo(to) <= near + 1.0) {
                    return Walker.Status.ARRIVED;
                }
                return null; // walk the rest
            }
        }
        if (done != null && done.distanceTo(to) < 2.0) {
            return null;
        }
        if (System.currentTimeMillis() < calmUntil) {
            return null; // warps/flights kept getting dropped and restarted: just walk for a bit
        }
        double d = p.position().distanceTo(to);
        BlockPos target = BlockPos.containing(to);
        // water (a river, a lake) on the straight line: etherwarp over it instead of swimming, even on short trips
        // (foraging never warps to something within 15 blocks)
        if (d >= 10.0 && (m != TravelModes.Module.FORAGING || d > 15.0) && d < LONG && p.onGround() && TravelModes.allows(m, TravelModes.Mode.ETHER) && waterBetween(mc, p.position(), to)
            && etherOk(mc, p, target)) {
            Log.log("travel", "%s: etherwarping over water to %s (%.0f blocks)", m.label, Log.p(target), d);
            Walker.stop();
            WarpTo.startNear(mc, target.below());
            if (WarpTo.running()) {
                claim(m, to);
                return Walker.Status.WALKING;
            }
        }
        // a cliff or wall up to the target, or a long open stretch it can see straight across: etherwarp there
        // instead of walking the long way round / all the way
        // (a short trip that climbs 3+ blocks too: a couple of jumps up a slope takes seconds, a warp one click)
        double rise = to.y - p.getY();
        // never from mid-air (falling), and not for foraging: its own warp lands next to the tree on real ground; this
        // one landed up in the trees and fell into the void
        if (d >= 6.0 && p.onGround() && m != TravelModes.Module.FORAGING && TravelModes.allows(m, TravelModes.Mode.ETHER) && (d >= 12.0 || rise >= 3.0) && etherOk(mc, p, target)) {
            String why = rise >= 3.0 ? "uphill" : cliffBetween(mc, p.position(), to) ? "up a cliff"
                : d >= 25.0 && seesTarget(mc, p, to) ? "across open ground" : null;
            if (why != null) {
                Log.log("travel", "%s: etherwarping %s to %s (%.0f blocks)", m.label, why, Log.p(target), d);
                Walker.stop();
                WarpTo.startNear(mc, target.below());
                if (WarpTo.running()) {
                    claim(m, to);
                    return Walker.Status.WALKING;
                }
            }
        }
        if (d < LONG) {
            return null;
        }
        boolean walkOff = !TravelModes.allows(m, TravelModes.Mode.WALK);
        if (TravelModes.allows(m, TravelModes.Mode.AIR) && AirGo.worthFlying(mc, target)) {
            Log.log("travel", "%s: flying to %s (%.0f blocks)", m.label, Log.p(target), d);
            Walker.stop();
            AirGo.start(mc, target);
            if (AirGo.running()) {
                claim(m, to);
                return Walker.Status.WALKING;
            }
        }
        if (TravelModes.allows(m, TravelModes.Mode.ETHER) && (walkOff || d >= 60.0 || waterBetween(mc, p.position(), to))
            && etherOk(mc, p, target)) {
            Log.log("travel", "%s: etherwarping to %s (%.0f blocks)", m.label, Log.p(target), d);
            Walker.stop();
            WarpTo.startNear(mc, target.below());
            if (WarpTo.running()) {
                claim(m, to);
                return Walker.Status.WALKING;
            }
        }
        done = to; // nothing else fits: walk it, and don't keep re-checking
        return null;
    }

    private static boolean etherOk(Minecraft mc, LocalPlayer p, BlockPos target) {
        return HuntWarps.etherSlot(p) >= 0 && !LobbySwap.lowMana() && !NoAbilityZones.blocked(p.position())
            && mc.level.hasChunk(target.getX() >> 4, target.getZ() >> 4)
            && (HuntEther.landing(mc, target.below()) || HuntEther.ground(mc, target.below(), 3) != null);
    }

    /**
     * A cliff on the way: the target stands 4+ blocks above us and somewhere along the straight line the ground
     * jumps up by 3+ blocks from one block to the next (a wall you can't walk up).
     */
    static boolean cliffBetween(Minecraft mc, Vec3 from, Vec3 to) {
        if (to.y - from.y < 4.0) {
            return false;
        }
        double len = Math.hypot(to.x - from.x, to.z - from.z);
        int last = Integer.MIN_VALUE;
        for (double t = 0.0; t <= len; t += 1.0) {
            int x = (int) Math.floor(from.x + (to.x - from.x) * t / Math.max(1.0, len));
            int z = (int) Math.floor(from.z + (to.z - from.z) * t / Math.max(1.0, len));
            int top = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (last != Integer.MIN_VALUE && top - last >= 3 && top <= to.y + 2.0) {
                return true;
            }
            last = top;
        }
        return false;
    }

    /** Nothing in the way between our eyes and the target spot: it's out in the open, in plain view. */
    static boolean seesTarget(Minecraft mc, LocalPlayer p, Vec3 to) {
        Vec3 eye = p.getEyePosition();
        Vec3 aim = to.add(0.0, 0.2, 0.0);
        net.minecraft.world.phys.BlockHitResult h = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, aim,
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return h.getType() == net.minecraft.world.phys.HitResult.Type.MISS || h.getLocation().distanceTo(aim) < 2.0;
    }

    /** At least 3 blocks of water at the surface along the straight line (a river or lake in the way). */
    static boolean waterBetween(Minecraft mc, Vec3 from, Vec3 to) {
        double len = Math.hypot(to.x - from.x, to.z - from.z);
        int wet = 0;
        net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (double t = 0.0; t <= len; t += 1.0) {
            int x = (int) Math.floor(from.x + (to.x - from.x) * t / Math.max(1.0, len));
            int z = (int) Math.floor(from.z + (to.z - from.z) * t / Math.max(1.0, len));
            int y = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
            m.set(x, y, z);
            if (mc.level.getFluidState(m).is(net.minecraft.tags.FluidTags.WATER) && ++wet >= 3) {
                return true;
            }
        }
        return false;
    }

    private static void claim(TravelModes.Module m, Vec3 to) {
        owner = m;
        goal = to;
        lastPoll = System.currentTimeMillis();
        done = null;
    }

    /** The module is still waiting for the flight/warp started here (for one that doesn't call walkTo meanwhile). */
    public static void stillWanted(TravelModes.Module m) {
        if (owner == m) {
            lastPoll = System.currentTimeMillis();
        }
    }

    /** Every tick: if the module that started a flight/warp stopped asking for it, stop it too. */
    public static void tick(Minecraft mc) {
        if (owner == null) {
            return;
        }
        if (!AirGo.running() && !WarpTo.running()) {
            // the flight/warp already finished: hand it back quietly. This used to wait 500 ms and then count as a
            // "drop", so two normal warps in a row (the macro went on chopping straight after) made it walk for 20 s
            done = goal;
            owner = null;
            return;
        }
        long idle = System.currentTimeMillis() - lastPoll;
        // a macro that's still on can skip asking for a few ticks (nuker owning the tick, a phase change mid-warp):
        // only drop its warp if it's really stopped, or it hasn't asked for 5 s
        if (idle > 500L && (!moduleRunning(owner) || idle > 5000L)) {
            stopOwned(mc, moduleRunning(owner) ? "the module stopped asking for it" : "the module stopped");
        }
    }

    private static boolean moduleRunning(TravelModes.Module m) {
        return switch (m) {
            case FORAGING -> com.ryclient.foraging.Forager.running();
            case MINING -> com.ryclient.mining.Miner.running();
            default -> false;
        };
    }

    /** Until when not to start warps/flights (after they kept being dropped and started again). */
    private static long calmUntil;
    private static final java.util.ArrayDeque<Long> drops = new java.util.ArrayDeque<>();

    private static void stopOwned(Minecraft mc, String why) {
        Log.log("travel", "%s: dropping its flight/warp (%s)", owner.label, why);
        long now = System.currentTimeMillis();
        drops.addLast(now);
        while (!drops.isEmpty() && now - drops.peekFirst() > 10000L) {
            drops.pollFirst();
        }
        if (drops.size() >= 2) {
            // dropped and restarted over and over (it once kept doing this while falling into the void): stop warping
            // and flying for 20 s and walk instead
            drops.clear();
            calmUntil = now + 20000L;
            Log.log("travel", "warps/flights keep getting dropped: walking only for 20 s");
        }
        owner = null;
        if (AirGo.running()) {
            AirGo.stop(mc, null);
        }
        if (WarpTo.running()) {
            WarpTo.stop(mc, null);
        }
    }
}
