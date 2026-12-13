package com.ryclient.mining;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.rotation.Rotator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Instamine snake, for custom blocks marked "Instamine". Those blocks are assumed to break the moment they're hit, so
 * the miner never waits on one: one tick on it and it flicks on to the next block in the same direction, sweeping
 * left-right-left like a player. It walks the way the recording does: W held, strafing the way it sweeps
 * (D while sweeping right, A while sweeping left).
 */
public final class InstaSnake {
    /** +1 sweeping right (yaw going up), -1 sweeping left. */
    private static int dir = 1;
    private static Set<Block> blocks = Set.of();
    /** Instamine blocks clicked a second time (red "Blatant"): instant snaps, a block every tick. */
    private static Set<Block> blatant = Set.of();
    private static boolean walking;
    /** Blocks we hit and moved on from: counted as mined once they're gone. */
    private static final Map<BlockPos, Long> hit = new HashMap<>();

    private InstaSnake() {
    }

    static void load(List<Block> custom) {
        Set<Block> s = new HashSet<>();
        for (Block b : MinerTargets.blocks(cfg().instaBlocks)) {
            if (custom.contains(b)) {
                s.add(b);
            }
        }
        Set<Block> b = new HashSet<>();
        for (Block x : MinerTargets.blocks(cfg().blatantBlocks)) {
            if (custom.contains(x)) {
                b.add(x);
                s.add(x);
            }
        }
        blocks = Set.copyOf(s);
        blatant = Set.copyOf(b);
        hit.clear();
    }

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    static boolean any() {
        return Miner.mode == Miner.Mode.CUSTOM && !blocks.isEmpty();
    }

    static boolean is(BlockState s) {
        return any() && blocks.contains(s.getBlock());
    }

    static boolean is(Minecraft mc, BlockPos pos) {
        return pos != null && mc.level != null && is(mc.level.getBlockState(pos));
    }

    static boolean blatant(Minecraft mc, BlockPos pos) {
        return pos != null && mc.level != null && any() && blatant.contains(mc.level.getBlockState(pos).getBlock());
    }

    /** Blatant: straight onto it this instant, no easing, no reaction time. */
    static void snap(float yaw, float pitch) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            return;
        }
        Rotator.settle();
        float y = p.getYRot() + Miner.wrap(yaw - p.getYRot());
        p.setYRot(y);
        p.setXRot(Math.clamp(pitch, -90.0F, 90.0F));
        p.yRotO = y;
        p.xRotO = p.getXRot();
    }

    /**
     * Rotate less: aim at the spot on the block's face nearest to where the crosshair already is (not its middle),
     * so each flick is only as long as it has to be.
     */
    static Miner.Target lessTurn(Minecraft mc, LocalPlayer p, Miner.Target t) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F);
        Vec3 n = Vec3.atLowerCornerOf(t.face().getUnitVec3i());
        Vec3 c = Vec3.atCenterOf(t.pos());
        Vec3 plane = c.add(n.scale(0.5));
        double den = look.dot(n);
        Vec3 hitPt = Math.abs(den) < 1.0E-4 ? c : eye.add(look.scale(plane.subtract(eye).dot(n) / den));
        double in = 0.35;
        Vec3 aim = new Vec3(
            n.x != 0.0 ? plane.x : Math.clamp(hitPt.x, c.x - in, c.x + in),
            n.y != 0.0 ? plane.y : Math.clamp(hitPt.y, c.y - in, c.y + in),
            n.z != 0.0 ? plane.z : Math.clamp(hitPt.z, c.z - in, c.z + in)
        ).subtract(n.scale(0.02));
        if (!MinerTargets.seen(mc, p, t.pos(), aim)) {
            return t;
        }
        float[] a = Rotator.anglesTo(eye, aim);
        return new Miner.Target(t.pos(), t.kind(), aim, t.face(), a[0], a[1]);
    }

    /** The next instamine block along the sweep; at the end of a row it turns round. Null: none in reach. */
    static Miner.Target next(Minecraft mc, LocalPlayer p) {
        Vec3 eye = p.getEyePosition();
        double reach = Miner.mineReach(p);
        int r = (int) Math.ceil(reach) + 1;
        BlockPos c = BlockPos.containing(eye);
        MutableBlockPos m = new MutableBlockPos();
        List<Object[]> found = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (!is(mc.level.getBlockState(m)) || Miner.skip.containsKey(m) || hit.containsKey(m)
                        || Vec3.atCenterOf(m).distanceTo(eye) > reach + 0.8) {
                        continue;
                    }
                    float[] a = Rotator.anglesTo(eye, Vec3.atCenterOf(m));
                    found.add(new Object[]{m.immutable(), Miner.wrap(a[0] - p.getYRot()), a[1] - p.getXRot()});
                }
            }
        }
        for (int turn = 0; turn < 2; turn++) {
            int d = dir;
            found.sort((a, b) -> Double.compare(score(a, d), score(b, d)));
            int tried = 0;
            for (Object[] f : found) {
                if (score(f, d) >= 1e9 || ++tried > 16) {
                    break;
                }
                Miner.Target t = MinerTargets.visible(mc, p, (BlockPos) f[0], 4);
                if (t != null) {
                    return t;
                }
            }
            dir = -dir;
        }
        return null;
    }

    /** Lower is better: the closest step onwards in the sweep direction, staying near the same height. */
    private static double score(Object[] f, int d) {
        double yaw = (float) f[1] * d;
        double pitch = Math.abs((float) f[2]);
        if (yaw < -1.0 || yaw > 170.0) {
            return 1e9;
        }
        return Math.max(0.0, yaw) + pitch * 2.5;
    }

    /** One tick spent on it is enough: remember it and go on. */
    static void moved(BlockPos pos, long now) {
        hit.put(pos.immutable(), now + Math.max(350L, TickGlide.pingMs() * 2L + 200L));
    }

    static void tick(Minecraft mc, long now) {
        if (hit.isEmpty() || mc.level == null) {
            return;
        }
        Iterator<Map.Entry<BlockPos, Long>> it = hit.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Long> e = it.next();
            if (!is(mc.level.getBlockState(e.getKey()))) {
                Miner.mined++;
                Miner.minedKind[4]++;
                it.remove();
            } else if (now > e.getValue()) {
                it.remove();
            }
        }
    }

    /** W held, strafing the way it sweeps, only where it's safe to step. */
    static void walk(Minecraft mc, LocalPlayer p, boolean on) {
        boolean go = on && cfg().instaWalk && safeAhead(mc, p);
        if (!go && !walking) {
            return;
        }
        mc.options.keyUp.setDown(go);
        mc.options.keyRight.setDown(go && dir > 0);
        mc.options.keyLeft.setDown(go && dir < 0);
        walking = go;
    }

    static void stop(Minecraft mc) {
        walk(mc, mc.player, false);
        hit.clear();
    }

    /** Ground under the next step, nothing solid at head height in front, and not into lava. */
    private static boolean safeAhead(Minecraft mc, LocalPlayer p) {
        double yaw = Math.toRadians(p.getYRot());
        Vec3 ahead = p.position().add(-Math.sin(yaw) * 0.8, 0.0, Math.cos(yaw) * 0.8);
        BlockPos feet = BlockPos.containing(ahead);
        boolean ground = false;
        for (int i = 1; i <= 3; i++) {
            BlockState below = mc.level.getBlockState(feet.below(i));
            if (below.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) {
                return false;
            }
            if (!below.isAir()) {
                ground = true;
                break;
            }
        }
        BlockState head = mc.level.getBlockState(feet.above());
        return ground && (head.isAir() || is(head)) && !mc.level.getBlockState(feet).getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
    }
}
