package com.ryclient.pathfinding;

import com.ryclient.core.UserInput;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.Jump;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.hunting.Hunter;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker.*;
import com.ryclient.rotation.Rotator;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** AOTV teleports, gap jumps and climbing out when walking alone is not enough. */
public final class AotvTravel {
    private AotvTravel() {
    }

    static boolean climbOut(Minecraft var0, LocalPlayer var1, BlockGetter var2) {
        boolean var3 = var1.isInWater();
        if (var3) {
            BlockPos var4 = bankNear(var2, Walker.path, Walker.idx, var1.position());
            if (var4 == null || !var4.equals(Walker.bank)) {
                Walker.bankTicks = 0;
            }

            Walker.bank = var4;
        } else if (var1.onGround() || Walker.bankTicks == 0) {
            Walker.bank = null;
        }

        if (Walker.bank == null) {
            Walker.bankTicks = 0;
            return false;
        } else if (++Walker.bankTicks > 70) {
            Walker.avoid.add(Walker.bank);
            Walker.bank = null;
            Walker.bankTicks = 0;
            Walker.path = null;
            return true;
        } else {
            Walker.progTicks = 0;
            Vec3 var6 = Vec3.atBottomCenterOf(Walker.bank);
            float var5 = PathSearch.flat(var1.position(), var6) < 0.3 ? var1.getYRot() : Rotator.anglesTo(var1.position(), var6)[0];
            if (Float.isNaN(Walker.lookYaw)) {
                Walker.lookYaw = var1.getYRot();
                Walker.lookPitch = var1.getXRot();
            }

            Walker.lookYaw = Walker.lookYaw + Math.clamp(Rotator.wrap(var5 - Walker.lookYaw), -24.0F, 24.0F);
            Rotator.steer(Walker.lookYaw, Walker.lookPitch);
            Walker.sprintKey(var0, false);
            Walker.press(var0, Math.abs(Rotator.wrap(var5 - var1.getYRot())) < 60.0F, false, false, false, var3 || var1.getY() < PathSearch.floorOr(var2, Walker.bank));
            Walker.pressing = true;
            return true;
        }
    }

    static BlockPos bankNear(BlockGetter var0, List<BlockPos> var1, int var2, Vec3 var3) {
        if (var1 == null) {
            return null;
        } else {
            for (int var4 = Math.max(0, var2 - 1); var4 < var1.size() && var4 <= var2 + 3; var4++) {
                BlockPos var5 = var1.get(var4);
                if (!PathSearch.water(var0, var5) && !PathSearch.lava(var0, var5)) {
                    double var6 = PathSearch.floor(var0, var5);
                    return !Double.isNaN(var6) && PathSearch.flat(var3, Vec3.atBottomCenterOf(var5)) < 1.9 && var6 > var3.y - 0.3 && var6 < var3.y + 1.8 ? var5 : null;
                }
            }

            return null;
        }
    }

    static void aotv(Minecraft var0, LocalPlayer var1, BlockGetter var2, Vec3 var3, double var4, float var6, Entity var7, boolean var8) {
        if (Walker.resync > 0) {
            Walker.resync--;
        }

        if (Walker.aotvCool > 0) {
            Walker.aotvCool--;
        }

        // keep the AOTV in hand for the whole walk so hops chain without swapping back and forth;
        // Walker.stop() puts the old item (axe/drill) back when the walk ends

        // open ground to the end of the route: more than 12 blocks to go and nothing but air at body height on a
        // straight line there. Then a plain AOTV hop is fine even on a short trip or a slightly curved path
        boolean open = false;
        Vec3 openEnd = null;
        if (ModConfig.get().rotation.walkAotv && var1.onGround()) {
            Vec3 end = PathSmoother.pointAt(var4);
            // foraging: a tree 6+ blocks off in a clear line is worth a hop too (the teleport stops at the tree)
            double openFrom = com.ryclient.pathfinding.travel.TravelModes.now() == com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING ? 6.0 : 12.0;
            open = PathSearch.flat(var3, end) > openFrom && Math.abs(end.y - Walker.groundY) <= 1.5 && airLine(var2, var3, end, Walker.groundY);
            openEnd = end;
        }
        // a run of 1-block steps up ahead (2+ in the next 12 blocks): one AOTV climbs them (the teleport steps up
        // a block at a time on its way) instead of jumping every one
        int steps = 0;
        if (ModConfig.get().rotation.walkAotv && var1.onGround() && var4 - Walker.routeS > 3.0) {
            double prevY = Walker.groundY;
            for (double d = 1.0; d <= 12.0; d += 1.0) {
                double y = PathSmoother.pointAt(Math.min(var4, Walker.routeS + d)).y;
                if (y - prevY > 0.5 && y - prevY < 1.3) {
                    steps++;
                    prevY = y;
                } else if (y < prevY - 0.5) {
                    steps = 0; // it goes down again: not a climb
                    break;
                }
            }
        }
        // two 1-block rises in a row (a ledge that takes 2 jumps) is enough
        // or a single step it's already walking into (it walked about for 2 s at one before hopping)
        boolean stairs = steps >= 2 || steps == 1 && var1.horizontalCollision;
        double climbEnd = stairs ? Math.min(var4 - Walker.routeS, 10.0) : 16.0;

        if (ModConfig.get().rotation.walkAotv
            && com.ryclient.pathfinding.travel.TravelModes.allowsNow(com.ryclient.pathfinding.travel.TravelModes.Mode.GROUND)
            && Walker.aotvCool <= 0
            && !var8
            && var7 == null
            && !Walker.watching
            && !var0.options.keyShift.isDown()
            && !(var4 - Walker.routeS < (open || stairs ? (stairs ? 3.0 : 6.0) : 14.0))
            && var1.onGround()
            && !var1.isInWater()
            && !var1.isInLava()
            && !(Math.abs(var1.getDeltaMovement().y) > 0.25)
            && Hunter.mana() >= hopCost(var1)
            && !LobbySwap.lowMana()) {
            int var9 = -1;
            byte var10 = 0;

            for (int var11 = 0; var11 < 9 && var9 < 0; var11++) {
                String var12 = InventoryHelper.name(var1.getInventory().getItem(var11));
                if (var12.contains("Aspect of the Void")) {
                    var9 = var11;
                    var10 = 12;
                }
            }

            for (int var20 = 0; var20 < 9 && var9 < 0; var20++) {
                if (InventoryHelper.name(var1.getInventory().getItem(var20)).contains("Aspect of the End")) {
                    var9 = var20;
                    var10 = 8;
                }
            }

            if (var9 >= 0) {
                for (double var21 = 4.0; var21 <= climbEnd; var21 += (stairs ? 2.0 : 4.0)) {
                    Vec3 var13 = PathSmoother.pointAt(Math.min(var4, Walker.routeS + var21));
                    if (!open && (Math.abs(Rotator.wrap(Rotator.anglesTo(var3, var13)[0] - var6)) > 32.0F
                        || (stairs ? var13.y - Walker.groundY > 4.5 || var13.y < Walker.groundY - 0.5 : Math.abs(var13.y - Walker.groundY) > 1.5))) {
                        return;
                    }
                }

                if (Math.abs(var1.getXRot()) > 25.0F) {
                    Walker.level(0.0F);
                } else if (!(Math.abs(Rotator.wrap(var1.getYRot() - var6)) > 15.0F)) {
                    Vec3 var22 = teleportEnd(var2, var1, var10);
                    if (var22 != null) {
                        double var23 = PathSearch.flat(var3, var22);
                        // open line: a short hop is fine if it ends near the end of the route (it stopped at the tree)
                        boolean nearEnd = open && openEnd != null && PathSearch.flat(var22, openEnd) <= 3.0 && var23 >= 3.0;
                        // the end is closer than a full hop: only a hop that stops near it (never one that flies past)
                        boolean short_ = open && openEnd != null && PathSearch.flat(var3, openEnd) < var10 - 1.0;
                        if ((nearEnd || !short_ && !(var23 < (stairs ? 2.5 : var10 - 2.5))) && (!stairs || var22.y >= Walker.groundY + (steps >= 2 ? 1.5 : 0.5)) && !(PathSearch.flat(var22, PathSmoother.pointAt(Math.min(var4, Walker.routeS + var23))) > (open ? 2.5 : 1.5))) {
                            int var14 = (int)Math.floor(var22.x);
                            int var15 = (int)Math.floor(var22.z);
                            int var16 = (int)Math.floor(var22.y + 0.01);
                            boolean var17 = false;

                            for (int var18 = var16; var18 >= var16 - 3 && !var17; var18--) {
                                BlockPos var19 = new BlockPos(var14, var18, var15);
                                if (PathSearch.lava(var2, var19)) {
                                    return;
                                }

                                var17 = !Double.isNaN(PathSearch.floor(var2, var19));
                                if (var17 && onLeaves(var2, var19)) {
                                    return; // lands on leaves: no hop
                                }
                            }

                            if (var17) {
                                if (var1.getInventory().getSelectedSlot() != var9) {
                                    if (Walker.aotvBack < 0) {
                                        Walker.aotvBack = var1.getInventory().getSelectedSlot();
                                    }

                                    Walker.aotvHeld = 0;
                                    PlayerActions.selectSlot(var1, var9);
                                } else {
                                    PlayerActions.useHeldItem(var0, var1);
                                    Walker.aotvCool = 6;
                                    Walker.resync = 12;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Stuck at a 1-block rise: teleport forward along the path. Aims where the path goes 3-6 blocks on (never more
     * than 60 degrees from where you face: no turning round), and only if the teleport would land within 1.5 blocks
     * of the path sideways and no further than the path's next 10 blocks (no overshooting off to one side).
     */
    static boolean unstickHop(Minecraft mc, LocalPlayer p, BlockGetter level, java.util.List<BlockPos> path, int idx) {
        if (!ModConfig.get().rotation.walkAotv || Walker.aotvCool > 0 || Hunter.mana() < hopCost(p) || LobbySwap.lowMana()) {
            return false;
        }
        if (roofed(level, p.blockPosition(), 4)) {
            return false; // indoors (a staircase under a ceiling): walk it, a teleport just hits the roof
        }
        BlockPos next = path.get(idx);
        double rise = PathSearch.floorOr(level, next) - Walker.groundY;
        if (rise < 0.5 || rise > 1.3) {
            return false; // not a 1-block step
        }
        int slot = -1;
        int reach = 0;
        for (int i = 0; i < 9 && slot < 0; i++) {
            String n = InventoryHelper.name(p.getInventory().getItem(i));
            if (n.contains("Aspect of the Void")) {
                slot = i;
                reach = 12;
            } else if (n.contains("Aspect of the End")) {
                slot = i;
                reach = 8;
            }
        }
        if (slot < 0) {
            return false;
        }
        // aim point: a few blocks along the path (straight past the step, not just at it)
        int aimIdx = Math.min(path.size() - 1, idx + 4);
        Vec3 aim = Vec3.atBottomCenterOf(path.get(aimIdx));
        float yaw = Rotator.anglesTo(p.position(), aim)[0];
        if (Math.abs(Rotator.wrap(yaw - p.getYRot())) > 100.0F) {
            return false; // would mean a big turn (or a 180): let the walker re-plan instead
        }
        if (Math.abs(Rotator.wrap(p.getYRot() - yaw)) > 4.0F || Math.abs(p.getXRot()) > 20.0F) {
            if (!Rotator.busy()) {
                Rotator.lookAt(yaw, 0.0F);
            }
            Walker.halt();
            return true;
        }
        Vec3 end = teleportEnd(level, p, reach);
        if (end == null || PathSearch.flat(p.position(), end) < 1.5 || end.y < Walker.groundY + 0.5) {
            return false; // wouldn't get up the step
        }
        // where it lands must be on the path: within 1.5 blocks sideways of one of the next 10 nodes
        boolean onPath = false;
        for (int i = idx; i < Math.min(path.size(), idx + 10) && !onPath; i++) {
            onPath = PathSearch.flat(end, Vec3.atBottomCenterOf(path.get(i))) <= 1.5;
        }
        if (!onPath || onLeaves(level, BlockPos.containing(end.x, end.y - 0.5, end.z))) {
            return false;
        }
        if (p.getInventory().getSelectedSlot() != slot) {
            if (Walker.aotvBack < 0) {
                Walker.aotvBack = p.getInventory().getSelectedSlot();
            }
            PlayerActions.selectSlot(p, slot);
            return true;
        }
        com.ryclient.core.Log.log("walker", "stuck at a 1-block step: AOTV forward to %s", com.ryclient.core.Log.p(BlockPos.containing(end)));
        PlayerActions.useHeldItem(mc, p);
        Walker.aotvCool = 6;
        Walker.resync = 12;
        return true;
    }

    public static boolean roofedAt(BlockGetter level, BlockPos feet) {
        return roofed(level, feet, 5);
    }

    /** A solid block within n blocks over your head. */
    static boolean roofed(BlockGetter level, BlockPos feet, int n) {
        for (int i = 2; i <= n + 1; i++) {
            BlockPos b = feet.above(i);
            if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The block you'd stand on here (or just below) is leaves. */
    static boolean onLeaves(BlockGetter level, BlockPos b) {
        for (int i = 0; i <= 1; i++) {
            net.minecraft.world.level.block.state.BlockState st = level.getBlockState(b.below(i));
            if (st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock || st.is(net.minecraft.tags.BlockTags.LOGS)) {
                return true; // leaves or a branch
            }
            if (!st.getCollisionShape(level, b.below(i)).isEmpty()) {
                return false;
            }
        }
        return false;
    }

    static Vec3 teleportEnd(BlockGetter var0, LocalPlayer var1, int var2) {
        double var3 = Math.toRadians(var1.getYRot());
        Vec3 var5 = new Vec3(-Math.sin(var3), 0.0, Math.cos(var3));
        Vec3 var6 = var1.position();
        Vec3 var7 = null;
        double var8 = var6.y;

        for (double var10 = 0.5; var10 <= var2; var10 += 0.5) {
            Vec3 var12 = var6.add(var5.scale(var10));
            if (!fits(var0, var12.x, var8, var12.z)) {
                if (!fits(var0, var12.x, var8 + 1.0, var12.z)) {
                    break;
                }

                var8++;
            }

            var7 = new Vec3(var12.x, var8, var12.z);
        }

        return var7;
    }

    static boolean runway(BlockGetter var0, Vec3 var1, float var2, double var3, double var5) {
        double var7 = -Math.sin(Math.toRadians(var2));
        double var9 = Math.cos(Math.toRadians(var2));

        for (double var11 = 0.5; var11 <= var5; var11 += 0.5) {
            if (deep(var0, var1.x + var7 * var11, var1.z + var9 * var11, var3)) {
                return false;
            }
        }

        return true;
    }

    static boolean deep(BlockGetter var0, double var1, double var3, double var5) {
        MutableBlockPos var7 = new MutableBlockPos();
        int var8 = (int)Math.floor(var1);
        int var9 = (int)Math.floor(var3);

        for (int var10 = (int)Math.floor(var5 + 0.5); var10 >= (int)Math.floor(var5 - Walker.maxDrop); var10--) {
            var7.set(var8, var10, var9);
            if (PathSearch.lava(var0, var7)) {
                return true;
            }

            if (PathSearch.water(var0, var7) || !var0.getBlockState(var7).getCollisionShape(var0, var7).isEmpty()) {
                return false;
            }
        }

        return true;
    }

    static int nextRise(BlockGetter var0) {
        for (int var1 = Math.max(0, Walker.idx - 1); var1 < Walker.path.size() && var1 <= Walker.idx + 3; var1++) {
            BlockPos var2 = Walker.path.get(var1);
            if (!(PathSearch.floorOr(var0, var2) <= Walker.groundY + Walker.STEP + 0.01)) {
                if (var1 > 0) {
                    BlockPos var3 = Walker.path.get(var1 - 1);
                    if (PathSearch.stairUp(var0, var2, var2.getX() - var3.getX(), var2.getZ() - var3.getZ())) {
                        return -1;
                    }
                }

                return var1;
            }
        }

        return -1;
    }

    static boolean roomUp(BlockGetter var0, Vec3 var1, double var2, double var4) {
        for (int var6 = 0; var6 < 4; var6++) {
            if (!PathSearch.clear(var0, (int)Math.floor(var1.x + (var6 % 2 == 0 ? 0.28 : -0.28)), (int)Math.floor(var1.z + (var6 < 2 ? 0.28 : -0.28)), var2 + Walker.STEP, var4)) {
                return false;
            }
        }

        return true;
    }

    static Vec3 landing(BlockGetter var0, LocalPlayer var1, int var2) {
        Vec3 var3 = var1.getDeltaMovement();

        for (int var4 = Math.min(Walker.path.size() - 1, var2 + 5); var4 > var2; var4--) {
            BlockPos var5 = Walker.path.get(var4);
            double var6 = PathSearch.floorOr(var0, var5);
            if (!(var6 - Walker.groundY > Walker.maxUp) && !(var6 < Walker.groundY + Walker.STEP) && !PathSearch.water(var0, var5) && !PathSearch.lava(var0, var5)) {
                Vec3 var8 = new Vec3(var5.getX() + 0.5, var6, var5.getZ() + 0.5);
                if (lands(var0, new Vec3(var1.getX(), Walker.groundY, var1.getZ()), var3.x, var3.z, var8, Jump.speed(var1), Jump.gravity(var1))) {
                    return var8;
                }
            }
        }

        BlockPos var9 = Walker.path.get(var2);
        return new Vec3(var9.getX() + 0.5, PathSearch.floorOr(var0, var9), var9.getZ() + 0.5);
    }

    static boolean lands(BlockGetter var0, Vec3 var1, double var2, double var4, Vec3 var6, double var7, double var9) {
        double var11 = var1.x;
        double var13 = var1.y;
        double var15 = var1.z;
        float var17 = Rotator.anglesTo(var1, var6)[0];
        double var18 = Math.sin(Math.toRadians(var17));
        double var20 = Math.cos(Math.toRadians(var17));

        for (int var22 = 0; var22 < 100; var22++) {
            int var23 = airKeys(var11, var13, var15, var2, var7, var4, var6, var17, var9);
            double var24 = (var23 & 1) - (var23 >> 1 & 1);
            double var26 = (var23 >> 3 & 1) - (var23 >> 2 & 1);
            double var28 = var24 != 0.0 && var26 != 0.0 ? 0.0141 : 0.0196;
            var2 += (-var18 * var24 - var20 * var26) * var28;
            var4 += (var20 * var24 - var18 * var26) * var28;
            double var30 = var13 + var7;
            if (var7 > 0.0 && !fits(var0, var11, var30, var15)) {
                return false;
            }

            if (var7 <= 0.0 && !fits(var0, var11, var30, var15)) {
                return Math.hypot(var11 - var6.x, var15 - var6.z) < 0.5 && var30 <= var6.y + 0.01 && var13 >= var6.y - 0.01;
            }

            var13 = var30;
            if (fits(var0, var11 + var2, var30, var15 + var4)) {
                var11 += var2;
                var15 += var4;
            } else {
                var4 = 0.0;
                var2 = 0.0;
            }

            if (var30 < var6.y - 0.01 && var7 <= 0.0) {
                return false;
            }

            var2 *= 0.91;
            var4 *= 0.91;
            var7 = (var7 - var9) * 0.98;
        }

        return false;
    }

    /** Mana for one AOTV hop: "Instant Transmission ... Mana Cost: N" on the item, else 50. Unknown mana: allowed. */
    static int hopCost(LocalPlayer p) {
        if (Hunter.mana() < 0) {
            return Integer.MIN_VALUE;
        }
        for (int i = 0; i < 9; i++) {
            net.minecraft.world.item.ItemStack st = p.getInventory().getItem(i);
            String n = InventoryHelper.name(st);
            if (!n.contains("Aspect of the Void") && !n.contains("Aspect of the End")) {
                continue;
            }
            boolean inst = false;
            for (String line : InventoryHelper.lore(st)) {
                if (line.contains("Instant Transmission")) {
                    inst = true;
                } else if (inst && line.contains("Ability:")) {
                    break;
                }
                if (inst) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("Mana Cost:\\s*([\\d,]+)").matcher(line);
                    if (m.find()) {
                        return Integer.parseInt(m.group(1).replace(",", ""));
                    }
                }
            }
            break;
        }
        return 50;
    }

    /** Your body fits all along the straight line from a to b at height y (nothing but air in between). */
    /** Nothing but air at body height on the straight line from a to b (on a's ground level). */
    public static boolean clearLine(BlockGetter level, Vec3 a, Vec3 b) {
        return airLine(level, a, b, a.y);
    }

    static boolean airLine(BlockGetter level, Vec3 a, Vec3 b, double y) {
        double len = PathSearch.flat(a, b);
        for (double d = 0.5; d < len; d += 0.4) {
            double t = d / len;
            if (!fits(level, a.x + (b.x - a.x) * t, y, a.z + (b.z - a.z) * t)) {
                return false;
            }
        }
        return true;
    }

    static boolean fits(BlockGetter var0, double var1, double var3, double var5) {
        for (int var7 = 0; var7 < 4; var7++) {
            if (!PathSearch.clear(var0, (int)Math.floor(var1 + (var7 % 2 == 0 ? 0.3 : -0.3)), (int)Math.floor(var5 + (var7 < 2 ? 0.3 : -0.3)), var3, var3 + 1.8)) {
                return false;
            }
        }

        return true;
    }

    static int airKeys(double var0, double var2, double var4, double var6, double var8, double var10, Vec3 var12, float var13, double var14) {
        int var16 = 0;
        double var17 = var2;

        for (double var19 = var8; var16 < 100 && (var19 > 0.0 || var17 > var12.y); var16++) {
            var17 += var19;
            var19 = (var19 - var14) * 0.98;
        }

        double var21 = (1.0 - Math.pow(0.91, var16)) / 0.09;
        boolean var23 = var8 > 0.0 && var2 < var12.y - 0.05;
        double var24 = var12.x - var0 - (var23 ? 0.0 : var6 * var21);
        double var26 = var12.z - var4 - (var23 ? 0.0 : var10 * var21);
        double var28 = Math.sin(Math.toRadians(var13));
        double var30 = Math.cos(Math.toRadians(var13));
        double var32 = -var28 * var24 + var30 * var26;
        double var34 = -var30 * var24 - var28 * var26;
        return (var32 > 0.15 ? 1 : 0) | (var32 < -0.35 ? 2 : 0) | (var34 < -0.25 ? 4 : 0) | (var34 > 0.25 ? 8 : 0);
    }

    static void airborne(Minecraft var0, LocalPlayer var1, Entity var2, Vec3 var3) {
        if (var2 != null) {
            Rotator.track(var2);
        } else if (!ModConfig.get().rotation.lookAround || System.currentTimeMillis() - UserInput.lastTurn() >= 1500L) {
            Walker.camera(var1, var3); // the same as on the ground: the keys do the steering
        }

        Vec3 var7 = var1.getDeltaMovement();
        int var5 = airKeys(var1.getX(), var1.getY(), var1.getZ(), var7.x, var7.y, var7.z, Walker.airTo, var1.getYRot(), Jump.gravity(var1));
        Walker.sprintKey(var0, false);
        Walker.press(var0, (var5 & 1) != 0, (var5 & 2) != 0, (var5 & 4) != 0, (var5 & 8) != 0, false);
        Walker.pressing = true;
    }

    static double obstacleAhead(BlockGetter var0, Vec3 var1, float var2, double var3, BlockPos var5) {
        double var6 = -Math.sin(Math.toRadians(var2));
        double var8 = Math.cos(Math.toRadians(var2));
        double var10 = PathSearch.floorOr(var0, var5);

        for (double var12 = 0.35; var12 <= 2.0; var12 += 0.1) {
            int var14 = (int)Math.floor(var1.x + var6 * var12);
            int var15 = (int)Math.floor(var1.z + var8 * var12);
            if (!PathSearch.passable(var0, var14, var15, var3, var6, var8)) {
                if (Math.max(Math.abs(var14 - var5.getX()), Math.abs(var15 - var5.getZ())) > 1) {
                    return -1.0;
                }

                double var16 = var10;
                if (var14 != var5.getX() || var15 != var5.getZ()) {
                    var16 = var3;

                    for (int var18 = (int)Math.floor(var3); var18 <= (int)Math.floor(var3 + 2.0); var18++) {
                        BlockPos var19 = new BlockPos(var14, var18, var15);
                        VoxelShape var20 = var0.getBlockState(var19).getCollisionShape(var0, var19);
                        if (!var20.isEmpty() && var18 + var20.min(Axis.Y) < var3 + 1.8) {
                            var16 = Math.max(var16, var18 + var20.max(Axis.Y));
                        }
                    }

                    if (var16 > var10 + 0.01) {
                        return -1.0;
                    }
                }

                double var21 = var16 - var3;
                if (!(var21 <= Walker.STEP) && !(var21 > Walker.maxUp + 0.01)) {
                    if (!PathSearch.clear(var0, var14, var15, var16, var16 + 1.8)) {
                        return -1.0;
                    }

                    if (!PathSearch.clear(var0, (int)Math.floor(var1.x), (int)Math.floor(var1.z), var3, var16 + 1.8)) {
                        return -1.0;
                    }

                    return var12;
                }

                return -1.0;
            }
        }

        return -1.0;
    }

    static Walker.Cell gapJump(BlockGetter var0, Walker.Cell var1, int var2, int var3, int var4, Long2ObjectOpenHashMap<Walker.Cell> var5) {
        BlockPos var6 = var1.pos;
        double var7 = var1.floor;
        double var9 = var7 + 1.8 + (Walker.high() ? Walker.jumpH : 1.1);

        for (int var11 = 1; var11 <= var4; var11++) {
            int var12 = var6.getX() + var2 * var11;
            int var13 = var6.getZ() + var3 * var11;

            for (int var14 = 0; var14 >= -1; var14--) {
                Walker.Cell var15 = PathSearch.cell(var0, var5, var12, var6.getY() + var14, var13);
                if (!Double.isNaN(var15.floor) && !PathSearch.water(var0, var15.pos) && !PathSearch.lava(var0, var15.pos)) {
                    return null;
                }
            }

            if (!PathSearch.clear(var0, var12, var13, var7 - 0.01, var9)) {
                return null;
            }
        }

        if (!PathSearch.clear(var0, var6.getX(), var6.getZ(), var7, var9)) {
            return null;
        } else {
            int var18 = var6.getX() + var2 * (var4 + 1);
            int var19 = var6.getZ() + var3 * (var4 + 1);

            for (int var20 = 0; var20 >= -2; var20--) {
                Walker.Cell var21 = PathSearch.cell(var0, var5, var18, var6.getY() + var20, var19);
                BlockPos var22 = var21.pos;
                double var16 = var21.floor;
                if (!Double.isNaN(var16)) {
                    if (!PathSearch.water(var0, var22) && !PathSearch.lava(var0, var22) && !PathSearch.onPad(var0, var22)) {
                        if (!(var16 > var7 + 0.05) && !(var16 < var7 - 1.5)) {
                            if (!PathSearch.clear(var0, var18, var19, var16, var9)) {
                                return null;
                            }

                            return var21;
                        }

                        return null;
                    }

                    return null;
                }
            }

            return null;
        }
    }
}
