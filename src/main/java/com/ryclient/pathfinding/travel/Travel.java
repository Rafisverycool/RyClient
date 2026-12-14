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
        double d = p.position().distanceTo(to);
        if (d < LONG) {
            return null;
        }
        BlockPos target = BlockPos.containing(to);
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
        if (TravelModes.allows(m, TravelModes.Mode.ETHER) && (walkOff || d >= 60.0) && HuntWarps.etherSlot(p) >= 0
            && !LobbySwap.lowMana() && !NoAbilityZones.blocked(p.position()) && mc.level.hasChunk(target.getX() >> 4, target.getZ() >> 4)
            && (HuntEther.landing(mc, target.below()) || HuntEther.ground(mc, target.below(), 3) != null)) {
            Log.log("travel", "%s: etherwarping to %s (%.0f blocks)", m.label, Log.p(target), d);
            Walker.stop();
            WarpTo.start(mc, target.below(), null);
            if (WarpTo.running()) {
                claim(m, to);
                return Walker.Status.WALKING;
            }
        }
        done = to; // nothing else fits: walk it, and don't keep re-checking
        return null;
    }

    private static void claim(TravelModes.Module m, Vec3 to) {
        owner = m;
        goal = to;
        lastPoll = System.currentTimeMillis();
        done = null;
    }

    /** Every tick: if the module that started a flight/warp stopped asking for it, stop it too. */
    public static void tick(Minecraft mc) {
        if (owner != null && System.currentTimeMillis() - lastPoll > 500L) {
            stopOwned(mc, "the module stopped");
        }
    }

    private static void stopOwned(Minecraft mc, String why) {
        Log.log("travel", "%s: dropping its flight/warp (%s)", owner.label, why);
        owner = null;
        if (AirGo.running()) {
            AirGo.stop(mc, null);
        }
        if (WarpTo.running()) {
            WarpTo.stop(mc, null);
        }
    }
}
