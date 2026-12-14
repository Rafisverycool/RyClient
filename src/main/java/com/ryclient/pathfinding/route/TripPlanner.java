package com.ryclient.pathfinding.route;

import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.RouteLength;
import com.ryclient.pathfinding.aotv.AirGo;
import com.ryclient.pathfinding.training.GotoMemory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Lists every way to get there, with a guess of how long each takes, fastest first. Guesses use the speeds trips
 * actually managed before (GotoMemory), so the order gets better the more you travel.
 */
final class TripPlanner {
    enum Way {
        AIR("air", 15.0),
        ETHER("ether", 25.0),
        MIXED("mixed", 0.0),
        WALK("walk", 5.6);

        final String key;
        final double guessBps;

        Way(String key, double guessBps) {
            this.key = key;
            this.guessBps = guessBps;
        }
    }

    record Option(Way way, double secs) {
        @Override
        public String toString() {
            return String.format(Locale.US, "%s ~%.1fs", this.way.key, this.secs);
        }
    }

    private TripPlanner() {
    }

    static List<Option> options(Minecraft mc, LocalPlayer p, BlockPos to) {
        Vec3 goal = Vec3.atBottomCenterOf(to);
        double straight = p.position().distanceTo(goal);
        List<Option> out = new ArrayList<>();
        RouteLength.Route walk = RouteLength.search(mc, p, goal);

        if (walk != null) {
            out.add(new Option(Way.WALK, walk.length() / GotoMemory.speed("walk", Way.WALK.guessBps)));
            HybridPlan plan = HybridGo.planFrom(mc, p, walk.cells());
            boolean useful = plan.steps.stream().anyMatch(s -> s.kind() != HybridPlan.Kind.WALK);
            if (useful) {
                // the plan's own guess, scaled by how far off past mixed trips were
                double fix = GotoMemory.speed("mixed-fix", 1.0);
                double rest = walk.partial() ? HybridPlan.pos(walk.cells(), walk.cells().size() - 1).distanceTo(goal) / Way.WALK.guessBps : 0.0;
                out.add(new Option(Way.MIXED, (plan.secs + rest) * fix));
            }
        }
        boolean blocked = NoAbilityZones.blocked(p.position());
        // only if there's somewhere to land at the target that the client can see (loaded, standable)
        boolean landable = mc.level.hasChunk(to.getX() >> 4, to.getZ() >> 4)
            && (com.ryclient.hunting.HuntEther.landing(mc, to.below()) || com.ryclient.hunting.HuntEther.ground(mc, to.below(), 3) != null);
        if (HuntWarps.etherSlot(p) >= 0 && !blocked && landable) {
            out.add(new Option(Way.ETHER, straight / GotoMemory.speed("ether", Way.ETHER.guessBps) + 0.5));
        }
        if (!blocked && AirGo.worthFlying(mc, to)) {
            out.add(new Option(Way.AIR, straight / GotoMemory.speed("air", Way.AIR.guessBps) + 1.0));
        }
        out.sort(Comparator.comparingDouble(Option::secs));
        return out;
    }
}
