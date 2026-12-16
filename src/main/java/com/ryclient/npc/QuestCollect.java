package com.ryclient.npc;

import com.ryclient.core.Log;
import com.ryclient.mining.MinerTargets;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.travel.Travel;
import com.ryclient.pathfinding.travel.TravelModes;
import com.ryclient.rotation.Rotator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * "Collect anything": finds the nearest block of the wanted kinds (only grown crops), walks up to it, looks at it and
 * holds left click until it breaks, then walks over the drops. No blocks around: roams in widening circles round where
 * it started. Used for things no macro covers (flowers, crops on the Hub farm, sand, gravel, mushrooms...).
 */
final class QuestCollect {
    private static Set<Block> want = Set.of();
    private static boolean on;
    private static BlockPos target;
    private static int targetTicks;
    private static ItemEntity pickup;
    private static int pickupTicks;
    private static Vec3 home;
    private static Vec3 roam;
    private static int roamN;
    private static int noneTicks;
    private static final Map<BlockPos, Long> bad = new HashMap<>();
    static int broken;
    static String status = "";

    private QuestCollect() {
    }

    static boolean running() {
        return on;
    }

    static boolean start(Minecraft mc, List<String> ids) {
        List<Block> b = MinerTargets.blocks(ids);
        if (b.isEmpty() || mc.player == null) {
            return false;
        }
        want = new HashSet<>(b);
        on = true;
        target = null;
        pickup = null;
        roam = null;
        roamN = 0;
        noneTicks = 0;
        broken = 0;
        bad.clear();
        home = mc.player.position();
        Log.log("quest", "collecting %s", ids);
        return true;
    }

    static void stop(Minecraft mc) {
        if (!on) {
            return;
        }
        on = false;
        mc.options.keyAttack.setDown(false);
        Walker.stop();
        Rotator.settle();
    }

    private static boolean ripe(BlockState s) {
        return !(s.getBlock() instanceof CropBlock c) || c.isMaxAge(s);
    }

    private static BlockPos nearest(Minecraft mc, LocalPlayer p) {
        BlockPos c = p.blockPosition();
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        long now = System.currentTimeMillis();
        bad.values().removeIf(t -> now - t > 60_000L);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -24; x <= 24; x++) {
            for (int y = -8; y <= 8; y++) {
                for (int z = -24; z <= 24; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    BlockState s = mc.level.getBlockState(m);
                    if (want.contains(s.getBlock()) && ripe(s) && !bad.containsKey(m)) {
                        double d = m.distSqr(c) + Math.abs(y) * 6.0; // prefer the same height
                        if (d < bd) {
                            bd = d;
                            best = m.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    static void tick(Minecraft mc) {
        if (!on) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        // walk over drops first (they despawn)
        if (pickup != null) {
            if (!pickup.isAlive() || ++pickupTicks > 80) {
                pickup = null;
            } else {
                mc.options.keyAttack.setDown(false);
                Travel.walkTo(TravelModes.Module.NPC, mc, p, pickup.position(), 0.6, null);
                return;
            }
        }
        if (target == null || !want.contains(mc.level.getBlockState(target).getBlock())) {
            if (target != null) {
                broken++;
                // drops of what just broke
                for (ItemEntity it : mc.level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(4.0))) {
                    pickup = it;
                    pickupTicks = 0;
                    break;
                }
            }
            target = nearest(mc, p);
            targetTicks = 0;
            mc.options.keyAttack.setDown(false);
            if (target == null) {
                roam(mc, p);
                return;
            }
            Walker.stop();
            roam = null;
            noneTicks = 0;
        }
        targetTicks++;
        Vec3 c = Vec3.atCenterOf(target);
        double reach = p.blockInteractionRange() - 0.4;
        if (p.getEyePosition().distanceTo(c) > reach) {
            mc.options.keyAttack.setDown(false);
            status = "Walking to " + mc.level.getBlockState(target).getBlock().getName().getString();
            Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, c, 2.0, null);
            if (s == Walker.Status.FAILED || targetTicks > 400) {
                bad.put(target, System.currentTimeMillis());
                target = null;
                Walker.stop();
            }
            return;
        }
        Walker.halt();
        float[] a = Rotator.anglesTo(p.getEyePosition(), c);
        Rotator.lookAt(a[0], a[1]);
        status = "Breaking " + mc.level.getBlockState(target).getBlock().getName().getString() + " (" + broken + ")";
        boolean onIt = mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult h && h.getBlockPos().equals(target);
        mc.options.keyAttack.setDown(onIt);
        if (targetTicks > 200) {
            bad.put(target, System.currentTimeMillis());
            target = null;
        }
    }

    /** Nothing in sight: walk to spots on widening circles round where it started. */
    private static void roam(Minecraft mc, LocalPlayer p) {
        noneTicks++;
        if (roam == null || p.position().distanceTo(roam) < 2.0 || noneTicks % 300 == 0) {
            roamN++;
            double r = 12.0 + 8.0 * (roamN / 6);
            double ang = roamN * Math.PI / 3.0;
            roam = home.add(Math.cos(ang) * r, 0.0, Math.sin(ang) * r);
            Walker.stop();
        }
        status = "Looking around for blocks";
        Travel.walkTo(TravelModes.Module.NPC, mc, p, roam, 2.0, null);
    }
}
