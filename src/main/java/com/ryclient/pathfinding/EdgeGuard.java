package com.ryclient.pathfinding;

import com.ryclient.core.Failsafes;
import com.ryclient.core.Log;
import com.ryclient.fish.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Never slides off into the void. Start of every tick while a macro runs: if you're on the ground and moving toward a
 * spot with no floor below it within your fall height (a void edge, a drop the pathfinder would never plan), hold
 * sneak and let go of forward, like a player at an edge: sneaking can't walk off a block. The logs: it arrived at a
 * stand spot on a ledge, let go of the keys, and its speed carried it off the edge into the void.
 */
public final class EdgeGuard {
    private static boolean holding;
    private static int holdTicks;

    private EdgeGuard() {
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        boolean danger = false;
        if (p != null && mc.level != null && Failsafes.watching() && p.onGround() && !p.isInWater() && mc.gui.screen() == null
            && !mc.options.keyJump.isDown()) { // a planned jump over a gap: leave it
            Vec3 v = p.getDeltaMovement();
            double sp = Math.hypot(v.x, v.z);
            if (sp > 0.03) {
                // where the slide takes you in the next few ticks, and the edge of your body in that direction
                double drop = Math.max(6.0, ModConfig.get().rotation.fallHeight + 2.0);
                Vec3 edge = p.position().add(v.x / sp * 0.35, 0.0, v.z / sp * 0.35);
                for (double t = 1.0; t <= 4.0 && !danger; t += 1.0) {
                    double reach = 0.3 + sp * t * 1.2;
                    Vec3 at = p.position().add(v.x / sp * reach, 0.0, v.z / sp * reach);
                    if (!noFloor(mc.level, edge, 1.2)) {
                        continue; // not at an edge yet
                    }
                    // the void, or a drop of more than 3 blocks the walker didn't plan (it slid off a ledge it had
                    // warped up to, fell 10+ blocks and had to warp back up)
                    danger = noFloor(mc.level, at, drop) || noFloor(mc.level, at, 3.5) && !Walker.dropPlannedNear(at, p.getY());
                }
            }
        }
        // standing right by a void edge: always crouch there, moving or not (it stopped, let go after 6 ticks, the walker
        // pushed on and it slid off into the void)
        if (!danger && p != null && mc.level != null && Failsafes.watching() && p.onGround() && mc.gui.screen() == null
            && !mc.options.keyJump.isDown() && PathSearch.nearVoid(mc.level, p.position(), 0.9)) {
            // only crouch: it may still walk (crouched, so it can't go off), e.g. away from the edge
            mc.options.keyShift.setDown(true);
            holding = true;
            holdTicks = 6;
            return;
        }
        if (danger) {
            if (!holding) {
                Log.log("edge", "sliding toward a drop into nothing at %s: sneaking so it can't go off the edge", Log.p(p.blockPosition()));
            }
            holding = true;
            holdTicks = 6;
            mc.options.keyShift.setDown(true);
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        } else if (holding && --holdTicks <= 0) {
            holding = false;
            mc.options.keyShift.setDown(false);
        }
    }

    /** Nothing to stand on below this spot for `depth` blocks. */
    private static boolean noFloor(Level level, Vec3 at, double depth) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int x = (int) Math.floor(at.x);
        int z = (int) Math.floor(at.z);
        int top = (int) Math.floor(at.y - 0.01);
        for (int y = top; y >= top - depth; y--) {
            m.set(x, y, z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty() || !level.getFluidState(m).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
