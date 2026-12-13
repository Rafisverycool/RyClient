package com.ryclient.hunting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class HuntLandingMemory {
    private final List<HuntLandingMemory.Visit> visits = new ArrayList<>();
    private Object world;
    private String area = "";
    private double range;

    synchronized void scope(Object world, String area, double range) {
        if (world != this.world || !Objects.equals(area, this.area) || this.range != range) {
            this.visits.clear();
            this.world = world;
            this.area = area;
            this.range = range;
        }
    }

    synchronized void record(Vec3 from, BlockPos to, boolean landed, long tick) {
        this.visits.removeIf(v -> v.to.equals(to) && v.from.distanceToSqr(from) <= 4.0);
        if (this.visits.size() >= 256) {
            this.visits.remove(0);
        }

        this.visits.add(new HuntLandingMemory.Visit(from, to.immutable(), landed, tick));
    }

    synchronized HuntLandingMemory.Tips tips(Vec3 from, BlockPos goal, long tick) {
        this.visits.removeIf(vx -> tick < vx.tick || tick - vx.tick >= 6000L);
        Set<BlockPos> blocked = new HashSet<>();
        Set<BlockPos> useful = new HashSet<>();
        Vec3 target = Vec3.atCenterOf(goal);

        for (HuntLandingMemory.Visit v : this.visits) {
            if (!v.landed) {
                if (tick - v.tick < 200L && from.distanceToSqr(v.from) <= 4.0) {
                    blocked.add(v.to);
                }
            } else {
                Vec3 feet = Vec3.atBottomCenterOf(v.to.above());
                if (feet.distanceTo(from) <= this.range + 1.0 && feet.distanceToSqr(target) < from.distanceToSqr(target)) {
                    useful.add(v.to);
                }
            }
        }

        useful.removeAll(blocked);
        return new HuntLandingMemory.Tips(useful.stream().sorted(Comparator.comparingDouble(goal::distSqr)).limit(8L).toList(), Set.copyOf(blocked));
    }

    public record Tips(List<BlockPos> hints, Set<BlockPos> blocked) {
        public static final HuntLandingMemory.Tips EMPTY = new HuntLandingMemory.Tips(List.of(), Set.of());
    }

    private record Visit(Vec3 from, BlockPos to, boolean landed, long tick) {
    }
}
