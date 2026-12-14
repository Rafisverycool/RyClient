package com.ryclient.pathfinding.training;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Picks a random place to stand within {@code radius} blocks of the start: a real block underneath, two blocks of
 * air for your body, no water or lava, in a loaded chunk. Works under ceilings too (Dwarven Mines), since it looks
 * at every standing spot in the column, not just the top.
 */
final class RandomTarget {
    private RandomTarget() {
    }

    static BlockPos pick(Level level, Vec3 center, int radius, Vec3 avoidNear) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int tries = 0; tries < 80; tries++) {
            double ang = r.nextDouble() * Math.PI * 2.0;
            double dist = 20.0 + r.nextDouble() * (radius - 20.0);
            int x = (int) Math.floor(center.x + Math.cos(ang) * dist);
            int z = (int) Math.floor(center.z + Math.sin(ang) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            List<BlockPos> spots = new ArrayList<>();
            int cy = (int) Math.floor(center.y);
            int lo = Math.max(level.getMinY() + 1, cy - 40);
            int hi = Math.min(level.getMaxY() - 3, cy + 60);
            for (int y = lo; y <= hi; y++) {
                if (standable(level, m, x, y, z)) {
                    spots.add(new BlockPos(x, y, z));
                }
            }
            if (spots.isEmpty()) {
                continue;
            }
            BlockPos pick = spots.get(r.nextInt(spots.size()));
            if (GotoMemory.isBadTarget(pick) || avoidNear != null && Vec3.atBottomCenterOf(pick).distanceTo(avoidNear) < 20.0) {
                continue;
            }
            return pick;
        }
        return null;
    }

    private static boolean standable(Level level, BlockPos.MutableBlockPos m, int x, int y, int z) {
        m.set(x, y - 1, z);
        if (level.getBlockState(m).getCollisionShape(level, m).isEmpty() || !level.getFluidState(m).isEmpty()) {
            return false;
        }
        for (int dy = 0; dy <= 1; dy++) {
            m.set(x, y + dy, z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty() || !level.getFluidState(m).isEmpty()) {
                return false;
            }
        }
        m.set(x, y - 1, z);
        return !level.getFluidState(m).is(FluidTags.LAVA);
    }
}
