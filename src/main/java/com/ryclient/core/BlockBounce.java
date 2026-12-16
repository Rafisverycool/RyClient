package com.ryclient.core;

import com.ryclient.fish.config.ModConfig;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that comes straight back after it was broken: the server (or its anticheat) refused the break and put it
 * back. Hitting it again and again is pointless and looks bad, so the mining and foraging macros leave it alone
 * for a minute. Regrowing ores/logs take much longer than this, so they don't count.
 */
public final class BlockBounce {
    /** Back within this long counts as refused. */
    private static final long BACK_MS = 1500L;
    private static final long AVOID_MS = 60000L;

    private record Broke(BlockState was, long at) {
    }

    private static final Map<BlockPos, Broke> pending = new HashMap<>();

    private BlockBounce() {
    }

    public static void broke(BlockPos pos, BlockState was) {
        if (!was.isAir() && pending.size() < 256) {
            pending.put(pos.immutable(), new Broke(was, System.currentTimeMillis()));
        }
    }

    /** Every tick. */
    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            pending.clear();
            return;
        }
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<BlockPos, Broke>> it = pending.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Broke> e = it.next();
            long age = now - e.getValue().at();
            if (age > BACK_MS) {
                it.remove();
            } else if (age >= 100L && mc.level.getBlockState(e.getKey()) == e.getValue().was() /* exactly the same: replanted crops (younger) don't count */) {
                it.remove();
                if (ModConfig.get().failsafe.bounce) {
                    Log.log("bounce", "%s at %s came straight back after breaking it: leaving it alone for %d s",
                        e.getValue().was().getBlock().getName().getString(), Log.p(e.getKey()), AVOID_MS / 1000L);
                    com.ryclient.mining.Miner.avoid(e.getKey(), AVOID_MS);
                    com.ryclient.foraging.Forager.avoid(e.getKey(), AVOID_MS);
                }
            }
        }
    }
}
