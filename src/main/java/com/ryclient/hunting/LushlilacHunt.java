package com.ryclient.hunting;

import com.ryclient.core.Log;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.hunting.Hunter.*;
import com.ryclient.pathfinding.EtherAim;
import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.EtherwarpPrediction;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.SilentAim;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Lushlilac: finding flowering bushes and breaking them. */
public final class LushlilacHunt {
    private LushlilacHunt() {
    }

    static void findBush(Minecraft var0, LocalPlayer var1) {
        if (Hunter.cfg().useRoute) {
            Hunter.go(Hunter.Phase.BREAK);
        } else {
            scan(var0, var1, false);
            if (!inReach(var0, var1).isEmpty()) {
                Hunter.go(Hunter.Phase.BREAK);
            } else {
                Hunter.BushPick pick = pickBush(var0, var1);
                BlockPos var2 = pick == null ? null : pick.bush();
                double var3 = pick == null ? 0.0 : pick.distanceSq();
                if (var2 == null) {
                    Hunter.status = "No Lushlilac Hunter.bushes in sight";
                    if (++Hunter.idle > 200 && Hunter.cfg().rewarp != 0) {
                        Hunter.idle = 0;
                        Hunter.rewarpStep = 0;
                        Hunter.go(Hunter.Phase.REWARP);
                    }
                } else {
                    Hunter.idle = 0;
                    BlockPos var9 = pick.land();
                    if (var9 == null) {
                        Hunter.skip.put(var2.asLong(), System.currentTimeMillis() + 5000L);
                    } else {
                        Hunter.bush = var2;
                        Hunter.land = var9;
                        Hunter.goal = Vec3.atCenterOf(var2);
                        Hunter.targetAt = System.currentTimeMillis();
                        HuntEther.begin(var9, 0.0, pick.oneHop() ? null : pick.spots());
                        Hunter.go(Hunter.Phase.WARP);
                        Hunter.status = "Etherwarping to a bush (" + Math.round(Math.sqrt(var3)) + " blocks)";
                    }
                }
            }
        }
    }

    static void scan(Minecraft var0, LocalPlayer var1, boolean var2) {
        if (++Hunter.tickNo - Hunter.scanAt >= 10) {
            Hunter.scanAt = Hunter.tickNo;
            ArrayList var3 = new ArrayList();
            int var4;
            int var5;
            int var6;
            int var7;
            int var8;
            int var9;
            if (var2) {
                BlockPos var10 = var1.blockPosition();
                int var11 = Hunter.cfg().routeRange;
                var4 = var10.getX() - var11;
                var5 = var10.getX() + var11;
                var6 = var10.getY() - var11;
                var7 = var10.getY() + var11;
                var8 = var10.getZ() - var11;
                var9 = var10.getZ() + var11;
            } else {
                var4 = -760;
                var5 = -535;
                var6 = 80;
                var7 = 150;
                var8 = -90;
                var9 = 110;
            }

            MutableBlockPos var23 = new MutableBlockPos();

            for (int var24 = var4 >> 4; var24 <= var5 >> 4; var24++) {
                for (int var12 = var8 >> 4; var12 <= var9 >> 4; var12++) {
                    if (var0.level.hasChunk(var24, var12)) {
                        LevelChunk var13 = var0.level.getChunk(var24, var12);
                        LevelChunkSection[] var14 = var13.getSections();

                        for (int var15 = 0; var15 < var14.length; var15++) {
                            LevelChunkSection var16 = var14[var15];
                            int var17 = var0.level.getSectionYFromSectionIndex(var15) << 4;
                            if (var16 != null
                                && !var16.hasOnlyAir()
                                && var17 + 15 >= var6
                                && var17 <= var7
                                && var16.maybeHas(var0x -> var0x.is(Blocks.FLOWERING_AZALEA))) {
                                for (int var18 = Math.max(0, var6 - var17); var18 <= Math.min(15, var7 - var17); var18++) {
                                    for (int var19 = 0; var19 < 16; var19++) {
                                        for (int var20 = 0; var20 < 16; var20++) {
                                            if (var16.getBlockState(var20, var18, var19).is(Blocks.FLOWERING_AZALEA)) {
                                                int var21 = (var24 << 4) + var20;
                                                int var22 = (var12 << 4) + var19;
                                                if (var21 >= var4 && var21 <= var5 && var22 >= var8 && var22 <= var9) {
                                                    var3.add(var23.set(var21, var17 + var18, var22).immutable());
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Hunter.bushesSeen = var3;
        }
    }

    static Hunter.BushPick pickBush(Minecraft client, LocalPlayer player) {
        Vec3 feet = player.position();
        List<BlockPos> nearest = Hunter.bushesSeen.stream()
            .filter(candidate -> !Hunter.skip.containsKey(candidate.asLong()))
            .sorted(Comparator.comparingDouble(candidate -> Vec3.atCenterOf(candidate).distanceToSqr(feet)))
            .limit(8L)
            .toList();
        if (nearest.isEmpty()) {
            return null;
        } else {
            double eyeHeight = EtherRay.crouchedEyeHeight(player);
            Vec3 eye = feet.add(0.0, eyeHeight, 0.0);
            double range = HuntEther.range();
            Set<BlockPos> blocked = HuntWarps.warpTips(client, feet, nearest.get(0), range).blocked();
            List<Hunter.BushPick> picks = nearest.parallelStream()
                .map(
                    candidate -> {
                        List<BlockPos> spots = breakSpots(client, player, candidate, eyeHeight);
                        double distanceSq = Vec3.atCenterOf(candidate).distanceToSqr(feet);
                        if (spots.isEmpty()) {
                            return new Hunter.BushPick(candidate, distanceSq, null, spots, false);
                        } else {
                            for (BlockPos spot : spots) {
                                if (!(EtherRay.eyeOn(spot, eyeHeight).distanceToSqr(eye) < 1.0)
                                    && EtherAim.quickAim(client.level, player, eye, spot, range) != null
                                    && !blocked.contains(spot)) {
                                    return new Hunter.BushPick(candidate, distanceSq, spot, spots, true);
                                }
                            }

                            return new Hunter.BushPick(candidate, distanceSq, spots.get(0), spots, false);
                        }
                    }
                )
                .toList();
            Hunter.BushPick closest = picks.get(0);

            for (Hunter.BushPick pick : picks) {
                if (pick.oneHop() && pick.distanceSq() <= Math.max(closest.distanceSq() * 4.0, 100.0)) {
                    if (pick != closest) {
                        Log.log("hunt", "picked %s (one hop) over the closer %s", Log.p(pick.bush()), Log.p(closest.bush()));
                    }

                    return pick;
                }
            }

            return closest;
        }
    }

    static List<BlockPos> breakSpots(Minecraft client, LocalPlayer player, BlockPos bush, double eyeHeight) {
        List<BlockPos> spots = new ArrayList<>();
        if (EtherwarpPrediction.canLand(client.level, bush) && canBreakFrom(client, player, bush, bush, eyeHeight)) {
            spots.add(bush);
        }

        List<BlockPos> around = new ArrayList<>();

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = -4; dy <= 2; dy++) {
                    BlockPos stand = bush.offset(dx, dy, dz);
                    if (!stand.equals(bush) && EtherwarpPrediction.canLand(client.level, stand) && canBreakFrom(client, player, stand, bush, eyeHeight)) {
                        around.add(stand);
                    }
                }
            }
        }

        Vec3 center = Vec3.atCenterOf(bush);
        around.sort(Comparator.comparingDouble(standx -> EtherRay.eyeOn(standx, eyeHeight).distanceToSqr(center)));
        spots.addAll(around);
        return spots;
    }

    static boolean canBreakFrom(Minecraft client, LocalPlayer player, BlockPos stand, BlockPos bush, double eyeHeight) {
        Vec3 eye = EtherRay.eyeOn(stand, eyeHeight);
        double range = player.blockInteractionRange() - 0.1;
        Vec3 center = Vec3.atCenterOf(bush);
        Vec3 closest = new Vec3(
            Mth.clamp(eye.x, (double)bush.getX(), bush.getX() + 1.0),
            Mth.clamp(eye.y, (double)bush.getY(), bush.getY() + 1.0),
            Mth.clamp(eye.z, (double)bush.getZ(), bush.getZ() + 1.0)
        );
        if (eye.distanceTo(closest) > range) {
            return false;
        } else {
            for (Vec3 point : new Vec3[]{closest.lerp(center, 0.1), center}) {
                if (!(eye.distanceTo(point) > range)) {
                    BlockHitResult hit = client.level
                        .clip(new ClipContext(eye, point.add(point.subtract(eye).normalize().scale(0.5)), Block.OUTLINE, Fluid.NONE, CollisionContext.empty()));
                    if (hit.getType() == Type.BLOCK && bush.equals(hit.getBlockPos())) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    static double reach(LocalPlayer var0) {
        return var0.blockInteractionRange();
    }

    static Map<BlockPos, Vec3> inReach(Minecraft client, LocalPlayer player) {
        Map<BlockPos, Vec3> visible = new LinkedHashMap<>();

        for (BlockPos candidate : Hunter.bushesSeen) {
            if (!Hunter.skip.containsKey(candidate.asLong())
                && player.isWithinBlockInteractionRange(candidate, 0.0)
                && client.level.getBlockState(candidate).is(Blocks.FLOWERING_AZALEA)) {
                Vec3 hit = MudwormHunt.interactionPoint(client, player, candidate);
                if (hit != null) {
                    visible.put(candidate, hit);
                }
            }
        }

        return visible;
    }

    static void updateBushCount(Minecraft client) {
        if (!Hunter.attackedBushes.isEmpty()) {
            if (client.level != null && Hunter.level == client.level) {
                long now = System.currentTimeMillis();
                Hunter.attackedBushes.entrySet().removeIf(entry -> {
                    BlockPos hit = entry.getKey();
                    if (!client.level.hasChunk(hit.getX() >> 4, hit.getZ() >> 4)) {
                        return true;
                    } else if (!client.level.getBlockState(hit).is(Blocks.FLOWERING_AZALEA)) {
                        Hunter.bushes++;
                        Hunter.skip.put(hit.asLong(), now + 5000L);
                        return true;
                    } else {
                        return now - entry.getValue() > 1500L;
                    }
                });
            } else {
                Hunter.attackedBushes.clear();
            }
        }
    }

    static void breakBushes(Minecraft var0, LocalPlayer var1) {
        scan(var0, var1, Hunter.cfg().useRoute);
        Map<BlockPos, Vec3> var2 = inReach(var0, var1);
        if (Hunter.bush != null && !var0.level.getBlockState(Hunter.bush).is(Blocks.FLOWERING_AZALEA)) {
            Hunter.bush = null;
        }

        if (Hunter.bush == null || !var2.containsKey(Hunter.bush)) {
            Hunter.bush = null;
            float var3 = Float.MAX_VALUE;

            for (BlockPos var5 : var2.keySet()) {
                Vec3 var6 = var2.get(var5);
                float[] var7 = Rotator.anglesTo(var1.getEyePosition(), var6);
                float var8 = Math.abs(Mth.wrapDegrees(var7[0] - SilentAim.yaw(var1))) + Math.abs(var7[1] - SilentAim.pitch(var1));
                if (var8 < var3) {
                    var3 = var8;
                    Hunter.bush = var5;
                }
            }

            Hunter.targetAt = System.currentTimeMillis();
        }

        if (Hunter.bush == null) {
            Hunter.attack(var0, false);
            if (Hunter.cfg().useRoute) {
                Routes.Travel.begin();
                Hunter.go(Hunter.Phase.ROUTE);
            } else {
                Hunter.go(Hunter.Phase.FIND);
            }
        } else if (System.currentTimeMillis() - Hunter.targetAt > 1500L) {
            Hunter.attack(var0, false);
            Hunter.skip.put(Hunter.bush.asLong(), System.currentTimeMillis() + 5000L);
            Hunter.bush = null;
        } else {
            Vec3 var9 = var2.get(Hunter.bush);
            if (var9 == null) {
                Hunter.bush = null;
            } else {
                float[] var10 = Rotator.anglesTo(var1.getEyePosition(), var9);
                Hunter.look(var1, var10[0], var10[1]);
                boolean var11 = MudwormHunt.crosshairCanHit(var0, var1, Hunter.bush);
                Hunter.attack(var0, false);
                Hunter.status = "Breaking Hunter.bushes(" + var2.size() + " in reach)";
                if (var11 && Hunter.takeActionTick()) {
                    hitNow(var0, var1);
                    long now = System.currentTimeMillis();
                    Hunter.attackedBushes.put(Hunter.bush, now);
                    Hunter.skip.put(Hunter.bush.asLong(), now + 1500L);
                    Hunter.attack(var0, false);
                    Hunter.bush = null;
                    Hunter.hitThisTick = true;
                }
            }
        }
    }

    static void hitNow(Minecraft client, LocalPlayer player) {
        if (client.gameMode != null && SilentAim.blockHit(client, player) instanceof BlockHitResult hit && hit.getType() == Type.BLOCK) {
            Log.log("hunt", "HIT %s", Log.p(hit.getBlockPos()));
            client.gameMode.startDestroyBlock(hit.getBlockPos(), hit.getDirection());
            player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), false);
        } else {
            PlayerActions.attack(client);
        }
    }
}
