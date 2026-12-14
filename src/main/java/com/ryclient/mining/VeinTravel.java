package com.ryclient.mining;

import com.ryclient.core.Log;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Getting to the next vein when nothing is left in reach.
 *
 * Picks the biggest vein nearby (not just the nearest single block), then the quickest way there out of the ones
 * allowed by "Ways to move":
 *   - far away and an Aspect of the Void in the hotbar: etherwarp next to it,
 *   - otherwise walk (the pathfinder never digs, so a walkable route always wins),
 *   - no walkable route at all: tunnel straight at it, mining what's in the way.
 */
public final class VeinTravel {

    /** MIDDLE: landed next to the vein, now walking / mining into its middle. */
    enum How { WALK, ETHER, TUNNEL, MIDDLE }

    /** The block nearest the middle of the vein we're going to. */
    static BlockPos middle;

    /** Travel that mustn't be cut short just because some block came into reach. */
    /** Mid-warp, or landed less than 5 ticks ago. */
    static boolean warping() {
        return how == How.ETHER || Miner.tickNo - landedTick < 5;
    }

    private static long landedTick = -100;

    static boolean busy() {
        return how == How.ETHER || how == How.MIDDLE;
    }

    static How how = How.WALK;
    private static int ticks;
    private static boolean etherFailed;
    private static BlockPos digging;
    private static int digTicks;

    private VeinTravel() {
    }

    static boolean etherOk() {
        return Miner.cfg().travelEther && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.MINING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER);
    }

    static boolean walkOk() {
        return Miner.cfg().travelWalk && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.MINING, com.ryclient.pathfinding.travel.TravelModes.Mode.WALK);
    }

    /** Mining through is automatic, but only in the Crystal Hollows (everywhere else it's off). */
    static boolean tunnelOk() {
        if (++areaCheck % 40 == 1 || hollows == null) {
            String a = com.ryclient.npc.NpcFinder.area(Minecraft.getInstance());
            hollows = a != null && a.toLowerCase(java.util.Locale.ROOT).contains("crystal hollows");
        }
        return hollows;
    }

    private static Boolean hollows;
    private static int areaCheck;

    /** New trip: forget how the last one went. */
    static void reset() {
        how = How.WALK;
        ticks = 0;
        etherFailed = false;
        digging = null;
        middle = null;
        com.ryclient.core.Nuker.warpSilent = false;
        HuntEther.snap = false;
    }

    static void stop(Minecraft mc) {
        if (how == How.ETHER) {
            HuntEther.end(mc);
        }
        if (how == How.TUNNEL || how == How.MIDDLE) {
            mc.options.keyUp.setDown(false);
        }
        reset();
    }

    // ---------------------------------------------------------------- vein picking

    /** The best vein to go to: big veins win over closer single blocks; priority colours still count. */
    static BlockPos find(Minecraft mc, LocalPlayer p) {
        int range = Miner.cfg().scanRange;
        BlockPos c = p.blockPosition();
        MutableBlockPos m = new MutableBlockPos();
        record Cand(BlockPos pos, double base) {
        }
        List<Cand> cands = new ArrayList<>();
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                if (x * x + z * z > range * range) {
                    continue;
                }
                for (int y = -12; y <= 12; y++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    BlockState s = mc.level.getBlockState(m);
                    int k = MinerTargets.kind(s);
                    if (k >= 0 && Miner.allow.test(k) && !Miner.skip.containsKey(m) && MinerTargets.exposed(mc, m)
                        && (Miner.anchor == null || m.distSqr(Miner.anchor) <= Miner.anchorR * Miner.anchorR)) {
                        cands.add(new Cand(m.immutable(), Math.sqrt(x * x + y * y * 2 + z * z) + MinerTargets.rank(k, s) * 3));
                    }
                }
            }
        }
        if (cands.isEmpty()) {
            return null;
        }
        cands.sort((a, b) -> Double.compare(a.base, b.base));
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < Math.min(80, cands.size()); i++) {
            Cand cd = cands.get(i);
            int size = veinSize(mc, cd.pos);
            // every block of vein is worth about a block of distance, up to 25
            double score = cd.base - Math.min(size, 25) * 1.0;
            if (score < bestScore) {
                bestScore = score;
                best = cd.pos;
            }
        }
        return best;
    }

    /** Target blocks within 2 of this one. */
    static int veinSize(Minecraft mc, BlockPos pos) {
        MutableBlockPos m = new MutableBlockPos();
        int n = 0;
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -2; z <= 2; z++) {
                    m.set(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
                    int k = MinerTargets.kind(mc.level.getBlockState(m));
                    if (k >= 0 && Miner.allow.test(k) && !Miner.skip.containsKey(m)) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- getting there

    /** Called once when a new vein is chosen: etherwarp if it's far and allowed, otherwise walk. */
    static void begin(Minecraft mc, LocalPlayer p, BlockPos vein) {
        reset();
        middle = middleOf(mc, vein);
        double dist = p.position().distanceTo(Vec3.atCenterOf(middle));
        // walking not allowed: warp to any vein that isn't right next to you
        if (etherOk() && dist > (walkOk() ? 10.0 : 4.0) && HuntWarps.etherSlot(p) >= 0 && !LobbySwap.lowMana()) {
            BlockPos spot = landingNear(mc, p, middle);
            if (spot == null) {
                spot = HuntEther.ground(mc, vein, 3);
            }
            if (spot != null) {
                Walker.halt();
                com.ryclient.core.Failsafes.expectMove(5000L);
                HuntEther.begin(spot, 2.0);
                how = How.ETHER;
                Log.log("mine", "etherwarp to vein near %s (%.0f blocks)", Log.p(vein), dist);
            }
        }
    }

    /**
     * One travel tick. Returns ARRIVED when the miner should look for blocks again, FAILED when this vein can't be
     * reached (it gets skipped), WALKING while on the way.
     */
    static Walker.Status tick(Minecraft mc, LocalPlayer p, BlockPos vein, double closeEnough) {
        com.ryclient.pathfinding.travel.TravelModes.using(com.ryclient.pathfinding.travel.TravelModes.Module.MINING);
        ticks++;
        switch (how) {
            case ETHER -> {
                // our own warp: tell the failsafe so it doesn't count it as being teleported by staff
                com.ryclient.core.Failsafes.expectMove(3000L);
                // No rotate on: the warp is aimed server-side only; otherwise a normal camera turn
                com.ryclient.core.Nuker.warpSilent = com.ryclient.core.Nuker.mode() == com.ryclient.core.Nuker.NO_ROTATE;
                HuntEther.snap = true;
                HuntEther.Result r = HuntEther.tick(mc, p, HuntWarps.etherSlot(p));
                if (r == HuntEther.Result.GOING && ticks >= 140) {
                    Log.log("mine", "STUCK: etherwarp to %s still going after 7 s (%s), giving up on it", Log.p(vein), HuntEther.debug());
                }
                if (r == HuntEther.Result.GOING && ticks < 140) {
                    Miner.status = "Etherwarping to the next vein";
                    return Walker.Status.WALKING;
                }
                HuntEther.end(mc);
                com.ryclient.core.Nuker.warpSilent = false;
                HuntEther.snap = false;
                landedTick = Miner.tickNo;
                if (r == HuntEther.Result.DONE) {
                    // landed next to the vein: now into its middle
                    how = How.MIDDLE;
                    ticks = 0;
                    digging = null;
                    return Walker.Status.WALKING;
                }
                // couldn't warp (no line of sight, no mana...): walk instead, if walking is allowed
                Log.log("mine", "etherwarp to vein %s ended %s: %s", Log.p(vein), r, walkOk() || tunnelOk() ? "walking instead" : "walking is off, skipping the vein");
                etherFailed = true;
                how = How.WALK;
                ticks = 0;
                return walkOk() || tunnelOk() ? Walker.Status.WALKING : Walker.Status.FAILED;
            }
            case TUNNEL -> {
                return tunnel(mc, p, middle == null ? vein : middle, false);
            }
            case MIDDLE -> {
                // into the middle of the vein, mining vein blocks in the way; anything else in the way: mine from here
                Walker.Status s = ticks > 200 ? Walker.Status.ARRIVED : tunnel(mc, p, middle == null ? vein : middle, true);
                if (s != Walker.Status.WALKING) {
                    mc.options.keyUp.setDown(false);
                    return Walker.Status.ARRIVED;
                }
                return s;
            }
            default -> {
                if (!walkOk()) {
                    // walking not ticked: only etherwarp (or digging in the Hollows) gets there
                    if (tunnelOk()) {
                        how = How.TUNNEL;
                        ticks = 0;
                        digging = null;
                        return Walker.Status.WALKING;
                    }
                    return Walker.Status.FAILED;
                }
                Walker.Status s = com.ryclient.pathfinding.travel.Travel.walkLooking(com.ryclient.pathfinding.travel.TravelModes.Module.MINING, mc, p, Vec3.atBottomCenterOf(middle == null ? vein : middle), closeEnough, Miner.lookNear(p));
                if (s == Walker.Status.FAILED) {
                    Log.log("mine", "no walkable path to %s from %s%s", Log.p(middle == null ? vein : middle), Log.p(p.position()), tunnelOk() ? ", tunnelling" : ", skipping it for 60 s");
                }
                if (s == Walker.Status.FAILED && tunnelOk()) {
                    // no route without digging: tunnel to it
                    Walker.halt();
                    how = How.TUNNEL;
                    ticks = 0;
                    digging = null;
                    Log.log("mine", "no walkable route to %s, tunnelling", Log.p(vein));
                    return Walker.Status.WALKING;
                }
                return s;
            }
        }
    }

    /** Walk straight at the vein, mining the feet and head blocks in the way. Never into lava or through bedrock. */
    private static Walker.Status tunnel(Minecraft mc, LocalPlayer p, BlockPos vein, boolean intoVein) {
        if (ticks > 600) {
            mc.options.keyUp.setDown(false);
            Log.log("mine", "STUCK: tunnel to %s took over 30 s, giving up", Log.p(vein));
            return Walker.Status.FAILED;
        }
        Vec3 feet = p.position();
        Vec3 to = Vec3.atBottomCenterOf(vein).subtract(feet);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        if (flat < 1.5 && Math.abs(to.y) < 3.0) {
            mc.options.keyUp.setDown(false);
            return Walker.Status.ARRIVED;
        }
        // the cell one step ahead along the main direction
        int sx = Math.abs(to.x) >= Math.abs(to.z) ? (int) Math.signum(to.x) : 0;
        int sz = sx == 0 ? (int) Math.signum(to.z) : 0;
        BlockPos base = p.blockPosition();
        BlockPos ahead = base.offset(sx, 0, sz);
        // going up: clear above the head too; going down: dig the floor ahead
        BlockPos[] cells = to.y > 1.0
            ? new BlockPos[]{ahead.above(), ahead, base.above(2), ahead.above(2)}
            : to.y < -1.0 ? new BlockPos[]{ahead.above(), ahead, ahead.below()} : new BlockPos[]{ahead.above(), ahead};
        for (BlockPos b : cells) {
            if (danger(mc, b)) {
                mc.options.keyUp.setDown(false);
                Log.log("mine", "tunnel stopped: lava or bedrock at %s", Log.p(b));
                return Walker.Status.FAILED;
            }
        }
        BlockPos block = null;
        for (BlockPos b : cells) {
            if (!mc.level.getBlockState(b).getCollisionShape(mc.level, b).isEmpty()) {
                block = b;
                break;
            }
        }
        if (intoVein && block != null && MinerTargets.kind(mc.level.getBlockState(block)) < 0 && !tunnelOk()) {
            // walking into the vein but plain stone is in the way (outside the Hollows): just mine from here
            return Walker.Status.ARRIVED;
        }
        if (block == null && floorGone(mc, ahead)) {
            // a drop ahead: don't walk off it blind
            mc.options.keyUp.setDown(false);
            return intoVein ? Walker.Status.ARRIVED : Walker.Status.FAILED;
        }
        if (block == null) {
            digging = null;
            Miner.attack(mc, false);
            float[] a = Rotator.anglesTo(p.getEyePosition(), Vec3.atCenterOf(ahead).add(0, 0.6, 0));
            Rotator.lookAt(a[0], 5.0F);
            mc.options.keyUp.setDown(true);
            Miner.status = "Tunnelling to the next vein (no walkable route)";
            return Walker.Status.WALKING;
        }
        mc.options.keyUp.setDown(false);
        if (!block.equals(digging)) {
            digging = block;
            digTicks = 0;
        }
        if (++digTicks > 120) {
            // won't break (wrong tool, protected block...)
            Log.log("mine", "STUCK: %s (%s) won't break after 6 s, giving up on the tunnel", Log.p(block), mc.level.getBlockState(block).getBlock().getName().getString());
            Miner.attack(mc, false);
            return Walker.Status.FAILED;
        }
        float[] a = Rotator.anglesTo(p.getEyePosition(), Vec3.atCenterOf(block));
        Rotator.lookAt(a[0], a[1]);
        boolean on = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(block);
        Miner.attack(mc, on);
        Miner.status = "Tunnelling to the next vein (mining the way)";
        return Walker.Status.WALKING;
    }

    private static boolean floorGone(Minecraft mc, BlockPos ahead) {
        BlockPos f = ahead.below();
        return mc.level.getBlockState(f).getCollisionShape(mc.level, f).isEmpty()
            && mc.level.getBlockState(f.below()).getCollisionShape(mc.level, f.below()).isEmpty();
    }

    /** The vein this block belongs to (touching target blocks, up to 8 away), and the member nearest its middle. */
    static BlockPos middleOf(Minecraft mc, BlockPos start) {
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        List<BlockPos> vein = new ArrayList<>();
        todo.add(start);
        seen.add(start);
        while (!todo.isEmpty() && vein.size() < 300) {
            BlockPos b = todo.poll();
            vein.add(b);
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos n = b.relative(d);
                if (seen.add(n) && n.distManhattan(start) <= 12) {
                    int k = MinerTargets.kind(mc.level.getBlockState(n));
                    if (k >= 0 && Miner.allow.test(k)) {
                        todo.add(n);
                    }
                }
            }
        }
        double x = 0, y = 0, z = 0;
        for (BlockPos b : vein) {
            x += b.getX();
            y += b.getY();
            z += b.getZ();
        }
        Vec3 c = new Vec3(x / vein.size() + 0.5, y / vein.size() + 0.5, z / vein.size() + 0.5);
        BlockPos best = start;
        double bd = Double.MAX_VALUE;
        for (BlockPos b : vein) {
            double d = Vec3.atCenterOf(b).distanceToSqr(c);
            if (d < bd) {
                bd = d;
                best = b;
            }
        }
        return best;
    }

    /** Somewhere to land as close to the vein's middle as possible without standing on a vein block. */
    static BlockPos landingNear(Minecraft mc, LocalPlayer p, BlockPos mid) {
        record Spot(BlockPos pos, double d) {
        }
        List<Spot> spots = new ArrayList<>();
        Vec3 c = Vec3.atCenterOf(mid);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = -6; dy <= 3; dy++) {
                    BlockPos stand = mid.offset(dx, dy, dz);
                    if (!HuntEther.landing(mc, stand) || MinerTargets.kind(mc.level.getBlockState(stand)) >= 0) {
                        continue;
                    }
                    spots.add(new Spot(stand, Vec3.atBottomCenterOf(stand.above()).add(0.0, 0.9, 0.0).distanceTo(c)));
                }
            }
        }
        if (spots.isEmpty()) {
            return null;
        }
        spots.sort((a, b) -> Double.compare(a.d, b.d));
        // a spot one warp can reach straight away beats a slightly closer one that needs a multi-hop plan
        Vec3 eye = p.position().add(0.0, com.ryclient.pathfinding.EtherRay.eyeHeight(mc), 0.0);
        double limit = spots.get(0).d + 3.0;
        for (int i = 0; i < Math.min(25, spots.size()) && spots.get(i).d <= limit; i++) {
            BlockPos s = spots.get(i).pos;
            float[] a = Rotator.anglesTo(eye, new Vec3(s.getX() + 0.5, s.getY() + 1.0, s.getZ() + 0.5));
            if (s.equals(com.ryclient.pathfinding.EtherRay.cast(mc.level, p, eye, a[0], a[1], HuntEther.range()))) {
                return s;
            }
        }
        return spots.get(0).pos;
    }

    private static boolean danger(Minecraft mc, BlockPos b) {
        BlockState s = mc.level.getBlockState(b);
        if (s.is(Blocks.BEDROCK) || s.is(Blocks.BARRIER)) {
            return true;
        }
        for (BlockPos n : new BlockPos[]{b, b.above(), b.north(), b.south(), b.east(), b.west()}) {
            if (!mc.level.getFluidState(n).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    static boolean etherFailed() {
        return etherFailed;
    }
}
