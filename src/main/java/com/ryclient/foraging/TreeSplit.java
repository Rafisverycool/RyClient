package com.ryclient.foraging;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/**
 * Tells trees whose branches touch apart. A clump of connected logs is split by its trunks (logs standing on the
 * ground with more logs straight above): every log goes to the trunk it's the fewest logs away from.
 */
final class TreeSplit {
    private TreeSplit() {
    }

    /** Trunks closer together than this are one tree. */
    private static final double APART = 6.0;
    /** A single tree doesn't reach further than this from its trunk. */
    private static final int REACH = 16;

    /** The logs of the tree that {@code seed} is part of, out of a clump of connected logs. Always has the seed. */
    static Set<BlockPos> treeOf(BlockPos seed, Set<BlockPos> clump, Predicate<BlockPos> grounded) {
        List<List<BlockPos>> trunks = trunks(clump, grounded);
        Set<BlockPos> out = new HashSet<>();
        if (trunks.size() >= 2) {
            Map<BlockPos, Integer> owner = new HashMap<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (int i = 0; i < trunks.size(); i++) {
                for (BlockPos b : trunks.get(i)) {
                    owner.put(b, i);
                    queue.add(b);
                }
            }
            while (!queue.isEmpty()) {
                BlockPos b = queue.poll();
                int mine = owner.get(b);
                for (BlockPos n : around(b)) {
                    if (clump.contains(n) && !owner.containsKey(n)) {
                        owner.put(n, mine);
                        queue.add(n);
                    }
                }
            }
            Integer mine = owner.get(seed);
            if (mine != null) {
                owner.forEach((b, i) -> {
                    if (i.equals(mine)) {
                        out.add(b);
                    }
                });
                return out;
            }
        }
        // one trunk: what's in reach of it, so it counts the same from whichever side it's found. None (its bottom is
        // gone), or a log out of its reach: what's around that log
        BlockPos c = trunks.size() == 1 ? centre(trunks.get(0)) : seed;
        int reach = trunks.size() == 1 ? REACH : 12;
        if (Math.abs(seed.getX() - c.getX()) > reach || Math.abs(seed.getZ() - c.getZ()) > reach) {
            c = seed;
            reach = 12;
        }
        for (BlockPos b : clump) {
            if (Math.abs(b.getX() - c.getX()) <= reach && Math.abs(b.getZ() - c.getZ()) <= reach) {
                out.add(b);
            }
        }
        out.add(seed);
        return out;
    }

    /** Where a tree stands: the middle of its trunk's foot, or its column with the most logs when the foot is gone. */
    static BlockPos base(Set<BlockPos> logs, Predicate<BlockPos> grounded) {
        List<List<BlockPos>> trunks = trunks(logs, grounded);
        if (!trunks.isEmpty()) {
            return centre(trunks.get(0));
        }
        Map<Long, Integer> count = new HashMap<>();
        Map<Long, BlockPos> low = new HashMap<>();
        for (BlockPos b : logs) {
            long k = BlockPos.asLong(b.getX(), 0, b.getZ());
            count.merge(k, 1, Integer::sum);
            low.merge(k, b, (a, c) -> a.getY() <= c.getY() ? a : c);
        }
        long best = 0L;
        int most = 0;
        for (Map.Entry<Long, Integer> e : count.entrySet()) {
            if (e.getValue() > most || e.getValue() == most && e.getKey() < best) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        return low.get(best);
    }

    /** The feet of the trunks in a clump, the tallest trunk first. */
    private static List<List<BlockPos>> trunks(Set<BlockPos> clump, Predicate<BlockPos> grounded) {
        Set<BlockPos> feet = new HashSet<>();
        for (BlockPos b : clump) {
            if (!clump.contains(b.below()) && grounded.test(b)) {
                feet.add(b);
            }
        }
        List<List<BlockPos>> found = new ArrayList<>();
        Map<List<BlockPos>, Integer> tall = new HashMap<>();
        while (!feet.isEmpty()) {
            List<BlockPos> foot = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            BlockPos first = feet.iterator().next();
            feet.remove(first);
            queue.add(first);
            while (!queue.isEmpty()) {
                BlockPos b = queue.poll();
                foot.add(b);
                feet.removeIf(o -> {
                    boolean near = Math.abs(o.getX() - b.getX()) <= 2 && Math.abs(o.getZ() - b.getZ()) <= 2 && Math.abs(o.getY() - b.getY()) <= 3;
                    if (near) {
                        queue.add(o);
                    }
                    return near;
                });
            }
            int h = rise(clump, centre(foot));
            if (h >= 4) {
                found.add(foot);
                tall.put(foot, h);
            }
        }
        // (ties by place, so the answer doesn't depend on the order the logs came in)
        found.sort((a, b) -> tall.get(a).equals(tall.get(b)) ? centre(a).compareTo(centre(b)) : tall.get(b) - tall.get(a));
        List<List<BlockPos>> out = new ArrayList<>();
        for (List<BlockPos> foot : found) {
            BlockPos c = centre(foot);
            boolean own = true;
            for (List<BlockPos> o : out) {
                BlockPos oc = centre(o);
                if (Math.hypot(c.getX() - oc.getX(), c.getZ() - oc.getZ()) < APART) {
                    own = false;
                    o.addAll(foot); // a root of the same tree
                    break;
                }
            }
            if (own) {
                out.add(foot);
            }
        }
        return out;
    }

    /** How many blocks up from a foot there are logs without a gap (within 2 blocks sideways). */
    private static int rise(Set<BlockPos> clump, BlockPos foot) {
        int h = 0;
        while (h < 40) {
            boolean any = false;
            for (int dx = -2; dx <= 2 && !any; dx++) {
                for (int dz = -2; dz <= 2 && !any; dz++) {
                    any = clump.contains(foot.offset(dx, h, dz));
                }
            }
            if (!any) {
                break;
            }
            h++;
        }
        return h;
    }

    private static BlockPos centre(List<BlockPos> foot) {
        double x = 0.0;
        double z = 0.0;
        int y = Integer.MAX_VALUE;
        for (BlockPos b : foot) {
            x += b.getX();
            z += b.getZ();
            y = Math.min(y, b.getY());
        }
        return new BlockPos((int)Math.round(x / foot.size()), y, (int)Math.round(z / foot.size()));
    }

    private static List<BlockPos> around(BlockPos b) {
        List<BlockPos> out = new ArrayList<>(26);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dy != 0 || dz != 0) {
                        out.add(b.offset(dx, dy, dz));
                    }
                }
            }
        }
        return out;
    }
}
