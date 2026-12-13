package com.ryclient.core;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager;
import com.ryclient.mining.Miner;
import com.ryclient.pathfinding.SilentAim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Block breaking without turning the camera, shared by every mining macro (Miner, Forager).
 *
 * NO_ROTATE: the server is told you look at the block (SilentAim swaps the angle into the movement packet only),
 *   and a block is only hit when a ray along that angle really reaches it, so never through walls.
 * NUKER: RDBT style. No rotation at all, not even server side: "start breaking" is sent for the block straight
 *   away, on the side nearest your eyes, as long as it's in reach.
 *
 * The macros keep doing their own targeting and timing; they just call aim / hit / hold here instead of turning
 * the camera, reading the crosshair and holding left click.
 */
public final class Nuker {
    public static final int OFF = 0;
    public static final int NO_ROTATE = 1;
    public static final int NUKER = 2;
    public static final String[] MODES = {"Off", "No rotate", "Nuker"};

    private static BlockPos breaking;
    private static Direction breakingFace;

    private Nuker() {
    }

    /** The mode of whichever mining macro is running right now. */
    public static int mode() {
        ModConfig c = ModConfig.get();
        if (Miner.running()) {
            return c.mining.nuke;
        }
        if (Forager.running()) {
            return c.forage.nuke;
        }
        return OFF;
    }

    public static boolean on() {
        return mode() != OFF;
    }

    public static boolean silent() {
        return mode() == NO_ROTATE;
    }

    /** Instead of turning the camera. */
    public static void aim(float yaw, float pitch) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null && silent()) {
            SilentAim.look(p, yaw, pitch);
        }
    }

    /** The block the macro is "looking at" right now (instead of the crosshair). */
    public static BlockHitResult hit(Minecraft mc, BlockPos want) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return null;
        }
        if (mode() == NUKER) {
            if (want == null || mc.level.getBlockState(want).isAir()) {
                return null;
            }
            Vec3 eye = p.getEyePosition();
            AABB box = new AABB(want);
            double cx = Math.clamp(eye.x, box.minX, box.maxX);
            double cy = Math.clamp(eye.y, box.minY, box.maxY);
            double cz = Math.clamp(eye.z, box.minZ, box.maxZ);
            if (eye.distanceTo(new Vec3(cx, cy, cz)) > p.blockInteractionRange()) {
                return null;
            }
            Direction face = nearestFace(eye, want);
            return new BlockHitResult(Vec3.atCenterOf(want).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5)), face, want, false);
        }
        HitResult h = SilentAim.blockHit(mc, p);
        return h instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b : null;
    }

    public static boolean on(Minecraft mc, BlockPos want) {
        BlockHitResult h = hit(mc, want);
        return h != null && h.getBlockPos().equals(want);
    }

    /** Instead of holding left click: keeps breaking the block it's "looking at" (or stops). */
    public static void hold(Minecraft mc, boolean down, BlockPos want) {
        if (mc.gameMode == null || mc.player == null) {
            return;
        }
        BlockHitResult h = down ? hit(mc, want) : null;
        if (h == null) {
            stop(mc);
            return;
        }
        BlockPos pos = h.getBlockPos();
        if (!pos.equals(breaking)) {
            if (breaking != null) {
                mc.gameMode.stopDestroyBlock();
            }
            mc.gameMode.startDestroyBlock(pos, h.getDirection());
            breaking = pos.immutable();
            breakingFace = h.getDirection();
        } else {
            mc.gameMode.continueDestroyBlock(pos, breakingFace);
        }
        mc.player.swing(InteractionHand.MAIN_HAND, mc.player.getMainHandItem().getAttackAnimation(), false);
    }

    public static void stop(Minecraft mc) {
        if (breaking != null && mc.gameMode != null) {
            mc.gameMode.stopDestroyBlock();
        }
        breaking = null;
    }

    public static Direction nearestFace(Vec3 eye, BlockPos pos) {
        Vec3 c = Vec3.atCenterOf(pos);
        Direction best = Direction.UP;
        double bd = Double.MAX_VALUE;
        for (Direction d : Direction.values()) {
            double dist = c.add(Vec3.atLowerCornerOf(d.getUnitVec3i()).scale(0.5)).distanceToSqr(eye);
            if (dist < bd) {
                bd = dist;
                best = d;
            }
        }
        return best;
    }
}
