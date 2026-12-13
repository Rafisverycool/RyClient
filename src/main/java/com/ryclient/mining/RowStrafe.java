package com.ryclient.mining;

import com.ryclient.fish.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Strafe along rows (normal, non-instamine blocks): when a lot of target blocks line up to one side, hold A or D and
 * walk along them while mining, like walking a strip in the recording. Only steps where there's ground.
 */
public final class RowStrafe {
    /** -1 strafing left (A), +1 right (D), 0 standing. */
    private static int dir;
    private static int checkIn;

    private RowStrafe() {
    }

    static void tick(Minecraft mc, LocalPlayer p, boolean mining) {
        ModConfig.Mining c = ModConfig.get().mining;
        if (!mining || !c.rowStrafe || !c.walk || Miner.stayPut) {
            set(mc, 0);
            return;
        }
        if (--checkIn > 0 && dir != 0 && safe(mc, p, dir)) {
            return;
        }
        checkIn = 5;
        int left = count(mc, p, -1);
        int right = count(mc, p, 1);
        int want = 0;
        // keep going while the row lasts; start only when it's clearly a row
        if (dir != 0 && (dir < 0 ? left : right) >= 2) {
            want = dir;
        } else if (Math.max(left, right) >= 4 && Math.abs(left - right) >= 2) {
            want = right > left ? 1 : -1;
        }
        if (want != 0 && !safe(mc, p, want)) {
            want = 0;
        }
        set(mc, want);
    }

    /** Target blocks 1.5 to 6 blocks to one side, in a strip in front of you, around your height. */
    private static int count(Minecraft mc, LocalPlayer p, int side) {
        double yaw = Math.toRadians(p.getYRot());
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 eye = p.getEyePosition();
        BlockPos c = p.blockPosition();
        MutableBlockPos m = new MutableBlockPos();
        int n = 0;
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                for (int y = -1; y <= 3; y++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    Vec3 off = Vec3.atCenterOf(m).subtract(eye);
                    double s = off.dot(right) * side;
                    double f = off.dot(fwd);
                    if (s < 1.5 || s > 6.0 || f < -0.5 || f > 4.5) {
                        continue;
                    }
                    int k = MinerTargets.kind(mc.level.getBlockState(m));
                    if (k >= 0 && Miner.allow.test(k) && !Miner.skip.containsKey(m) && !InstaSnake.is(mc.level.getBlockState(m))) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /** Ground under the next sideways step and room for your body; never into lava. */
    private static boolean safe(Minecraft mc, LocalPlayer p, int side) {
        double yaw = Math.toRadians(p.getYRot());
        // right of where you face is (-cos yaw, -sin yaw)
        Vec3 step = p.position().add(-Math.cos(yaw) * 0.8 * side, 0.0, -Math.sin(yaw) * 0.8 * side);
        BlockPos feet = BlockPos.containing(step);
        for (int i = 0; i <= 1; i++) {
            BlockState s = mc.level.getBlockState(feet.above(i));
            if (s.isCollisionShapeFullBlock(mc.level, feet.above(i))) {
                return false;
            }
        }
        for (int i = 1; i <= 2; i++) {
            BlockState below = mc.level.getBlockState(feet.below(i));
            if (below.getFluidState().is(FluidTags.LAVA)) {
                return false;
            }
            if (!below.isAir()) {
                return true;
            }
        }
        return false;
    }

    private static void set(Minecraft mc, int want) {
        if (want == dir) {
            return;
        }
        mc.options.keyLeft.setDown(want < 0);
        mc.options.keyRight.setDown(want > 0);
        dir = want;
    }

    static void stop(Minecraft mc) {
        set(mc, 0);
    }
}
