package com.ryclient.farming;

import com.ryclient.core.Failsafes;
import com.ryclient.fish.config.ModConfig;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Farming failsafes, on top of RyClient's own (teleports, rotations, players...):
 *  - BPS: blocks broken per second fell below your minimum (stuck, lag-back, or staff froze you).
 *  - Dirt: a solid block appeared where a crop or air was, right next to you (staff boxing you in to test the macro).
 *  - Ghost blocks: you're "farming" but no Farming XP has shown in the action bar for a while.
 * Each waits a little (with a random extra) before firing, then stops everything through {@link Failsafes#external}.
 * Checks modelled on aether's farming failsafes (github.com/mizly/aether); written for RyClient.
 */
public final class FarmFailsafes {
    private FarmFailsafes() {
    }

    private static final ArrayDeque<Long> breaks = new ArrayDeque<>();
    private static long farmingMs;
    private static long lowSince;
    private static long lowExtra;
    private static long lastXp;
    private static long ghostSince;
    private static long ghostExtra;
    private static long dirtSince;
    private static long dirtExtra;
    private static final Map<BlockPos, BlockState> around = new HashMap<>();
    private static final Map<BlockPos, Long> suspicious = new HashMap<>();
    private static final Map<BlockPos, Long> brokeByUs = new HashMap<>();
    private static double bps;

    static ModConfig.Farming cfg() {
        return ModConfig.get().farm;
    }

    public static double bps() {
        return bps;
    }

    public static void reset() {
        breaks.clear();
        farmingMs = 0;
        lowSince = 0;
        lastXp = System.currentTimeMillis();
        ghostSince = 0;
        dirtSince = 0;
        around.clear();
        suspicious.clear();
        brokeByUs.clear();
        bps = 0;
    }

    /** From the block-break mixin: every block the client breaks. */
    public static void onBreak(BlockPos pos, BlockState state) {
        if (!Farmer.farming()) {
            return;
        }
        brokeByUs.put(pos.immutable(), System.currentTimeMillis());
        if (isCrop(state)) {
            Farmer.crops++;
            breaks.addLast(farmingMs);
        }
    }

    /** Action bar text: "+3.5 Farming (12,345/50,000)" means crops really broke. */
    public static void onOverlay(String text) {
        if (text != null && text.contains("Farming") && text.contains("+")) {
            lastXp = System.currentTimeMillis();
        }
    }

    static boolean isCrop(BlockState s) {
        Block b = s.getBlock();
        return b instanceof BonemealableBlock || b == Blocks.SUGAR_CANE || b == Blocks.CACTUS || b == Blocks.NETHER_WART
            || b == Blocks.MELON || b == Blocks.PUMPKIN || b == Blocks.COCOA || b == Blocks.RED_MUSHROOM
            || b == Blocks.BROWN_MUSHROOM || b == Blocks.SUNFLOWER || b == Blocks.ROSE_BUSH;
    }

    private static boolean farmable(BlockState s) {
        return s.isAir() || isCrop(s) || s.getBlock() == Blocks.WATER;
    }

    private static long extra() {
        int max = Math.max(0, cfg().failsafeRandomMs);
        return max == 0 ? 0 : ThreadLocalRandom.current().nextLong(max + 1L);
    }

    /** Runs every farming tick. True when a failsafe fired (everything is stopped). */
    static boolean tick(Minecraft mc) {
        ModConfig.Farming c = cfg();
        if (!Farmer.farming() || mc.player == null || mc.level == null) {
            lowSince = ghostSince = dirtSince = 0;
            return false;
        }
        long now = System.currentTimeMillis();
        farmingMs += 50;

        // ---- BPS ----
        long window = Math.max(1, c.bpsWindowSec) * 1000L;
        while (!breaks.isEmpty() && breaks.peekFirst() < farmingMs - window) {
            breaks.pollFirst();
        }
        double secs = Math.min(window, farmingMs) / 1000.0;
        bps = secs <= 0 ? 0 : breaks.size() / secs;
        if (c.bpsFailsafe && farmingMs >= window) {
            if (bps >= c.bpsMin) {
                lowSince = 0;
            } else if (lowSince == 0) {
                lowSince = now;
                lowExtra = extra();
            } else if (now - lowSince >= c.bpsDelaySec * 1000L + lowExtra) {
                return fire(mc, String.format(java.util.Locale.ROOT, "farming BPS fell to %.1f (minimum %.1f)", bps, c.bpsMin));
            }
        }

        // ---- ghost blocks ----
        if (c.ghostFailsafe) {
            if (now - lastXp <= 1500L) {
                ghostSince = 0;
            } else if (ghostSince == 0) {
                ghostSince = now;
                ghostExtra = extra();
            } else if (now - ghostSince >= c.ghostSec * 1000L + ghostExtra) {
                return fire(mc, "no Farming XP for " + c.ghostSec + "s while farming (ghost blocks?)");
            }
        }

        // ---- dirt / blocks placed around you ----
        if (c.dirtFailsafe) {
            brokeByUs.values().removeIf(t -> now - t > 10_000L);
            BlockPos feet = mc.player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 2, 2))) {
                BlockState st = mc.level.getBlockState(p);
                BlockPos key = p.immutable();
                BlockState was = around.put(key, st);
                if (was != null && farmable(was) && !farmable(st) && !st.getCollisionShape(mc.level, p).isEmpty()
                    && !brokeByUs.containsKey(key)) {
                    suspicious.put(key, now);
                }
            }
            around.keySet().removeIf(p -> p.distManhattan(feet) > 6);
            Vec3 eye = mc.player.getEyePosition();
            boolean touching = false;
            for (Iterator<Map.Entry<BlockPos, Long>> it = suspicious.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<BlockPos, Long> e = it.next();
                BlockState st = mc.level.getBlockState(e.getKey());
                if (now - e.getValue() > 120_000L || farmable(st)) {
                    it.remove();
                } else if (Vec3.atCenterOf(e.getKey()).distanceTo(eye) <= 1.5 || Vec3.atCenterOf(e.getKey()).distanceTo(mc.player.position()) <= 1.5) {
                    touching = true;
                }
            }
            if (!touching) {
                dirtSince = 0;
            } else if (dirtSince == 0) {
                dirtSince = now;
                dirtExtra = extra();
            } else if (now - dirtSince >= c.dirtDelaySec * 1000L + dirtExtra) {
                return fire(mc, "a block was placed right next to you while farming");
            }
        }
        return false;
    }

    /** True while a placed block is touching you: the macro shouldn't switch rows into it. */
    public static boolean touchingPlaced() {
        return dirtSince != 0;
    }

    private static boolean fire(Minecraft mc, String why) {
        reset();
        Failsafes.external(mc, why);
        return true;
    }
}
