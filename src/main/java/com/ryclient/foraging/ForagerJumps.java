package com.ryclient.foraging;

import com.ryclient.foraging.Forager.*;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Jumping between trees and perches: jump physics, paths and drift. */
public final class ForagerJumps {
    private ForagerJumps() {
    }

    static Vec3 ahead(LocalPlayer var0, double var1) {
        Vec3 var3 = var0.getDeltaMovement();
        double var4 = var0.onGround() ? Forager.groundY : fall(var0.getY() - Forager.groundY, var3.y, var0.getAttributeValue(Attributes.GRAVITY), var1, Forager.roof) + Forager.groundY;
        return new Vec3(var0.getX() + var3.x * var1 * 0.8, var4, var0.getZ() + var3.z * var1 * 0.8);
    }

    static double fall(double var0, double var2, double var4, double var6, double var8) {
        for (double var10 = var6; var10 > 0.0; var10--) {
            var0 += var2 * Math.min(1.0, var10);
            if (var0 >= var8) {
                var0 = var8;
                var2 = Math.min(var2, 0.0);
            }

            if (var0 <= 0.0) {
                return 0.0;
            }

            var2 = (var2 - var4) * 0.98;
        }

        return var0;
    }

    static Forager.Shot airPick(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = new Vec3(var1.getX(), Forager.groundY, var1.getZ());
        double var3 = Rotator.plainLag();
        Vec3 var5 = ahead(var1, var3 + 1.0).add(0.0, var1.getEyeHeight(), 0.0);
        Vec3 var6 = ahead(var1, var3 + 4.0).add(0.0, var1.getEyeHeight(), 0.0);
        ArrayList<BlockPos> var7 = new ArrayList<>(TreeScanner.remaining(var1));
        double var8 = var1.blockInteractionRange() + 0.7;
        var7.removeIf(var4 -> Forager.failed.contains(var4) || Vec3.atCenterOf(var4).distanceTo(var5) > var8 || Vec3.atCenterOf(var4).distanceTo(var6) > var8);
        HashMap<BlockPos, Double> var10 = new HashMap<>();

        for (BlockPos var12 : var7) {
            var10.put(var12, Chopper.turn(var1, var5, Vec3.atCenterOf(var12)) - 25.0 * ForagerWalk.airAround(var12, null) + ForagerWalk.hardCost(var1, var5, var12));
        }

        var7.sort(Comparator.comparingDouble(var10::get));
        int var15 = 0;

        for (BlockPos var13 : var7) {
            if (++var15 > 12) {
                break;
            }

            if (Chopper.aimNear(var1, var5, var13) != null && Chopper.aimNear(var1, var6, var13) != null) {
                Forager.Shot var14 = hop(var1, var2, Forager.roof, var13);
                if (var14 != null) {
                    return steady(var1, var2, Forager.roof, var14);
                }
            }
        }

        return null;
    }

    static boolean nextJump(Minecraft var0, LocalPlayer var1) {
        if (Forager.throwNext != null) {
            return false;
        } else {
            List var2 = TreeScanner.remaining(var1);
            if (var2.isEmpty()) {
                return false;
            } else {
                Vec3 var3 = new Vec3(var1.getX(), Forager.groundY, var1.getZ());
                int var4 = ((BlockPos)var2.get(0)).getY();
                Forager.Shot var5 = ForagerWalk.fromHere(var1, var3, var2, var4, 0.0);
                if (var5 != null) {
                    Chopper.look(var3.add(0.0, var1.getEyeHeight(), 0.0), var5.aim());
                    return false;
                } else if (!AxeThrow.throwFirst() && canJump(var1) && !Forager.lowHead.contains(BlockPos.containing(var3.add(0.0, 0.01, 0.0)))) {
                    var5 = ForagerWalk.fromHere(var1, var3, var2, var4, Forager.roof);
                    if (var5 == null) {
                        return false;
                    } else {
                        Forager.shot = steady(var1, var3, Forager.roof, var5);
                        Forager.wasGround = false;
                        Forager.wholeHop = false;
                        Forager.drift = null;
                        Forager.off = 0;
                        Forager.set(Forager.Phase.CHOP);
                        Forager.status = "Jumping for high logs";
                        Chopper.look(var1.getEyePosition(), Forager.shot.aim());
                        return true;
                    }
                } else {
                    return false;
                }
            }
        }
    }

    static Vec3 driftTo(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = new Vec3(var1.getX(), Forager.groundY, var1.getZ());
        Vec3 var3 = Vec3.atCenterOf(Forager.shot.pos());
        Vec3 var4 = null;

        for (BlockPos var6 : TreeScanner.remaining(var1)) {
            if (!var6.equals(Forager.shot.pos()) && Math.abs(var6.getY() - Forager.shot.pos().getY()) <= 2) {
                Vec3 var7 = Vec3.atCenterOf(var6);
                if (var4 == null || var7.distanceToSqr(var3) < var4.distanceToSqr(var3)) {
                    var4 = var7;
                }
            }
        }

        Vec3 var21 = null;
        double var22 = spotScore(var2, var3, var4) - 0.15 + 0.4 * Forager.fails.getOrDefault(Forager.shot.pos(), 0).intValue();

        for (int var8 = 0; var8 < 8; var8++) {
            Vec3 var9 = new Vec3(Math.cos(var8 * Math.PI / 4.0), 0.0, Math.sin(var8 * Math.PI / 4.0));

            for (double var13 : new double[]{0.6, 1.2}) {
                Vec3 var15 = var2.add(var9.scale(var13));
                double var16 = spotScore(var15, var3, var4);
                if (!(var16 >= var22) && !Forager.lowHead.contains(BlockPos.containing(var15.add(0.0, 0.01, 0.0)))) {
                    boolean var18 = ForagerWalk.standable(var0, var1, var2.add(var9.scale(var13 + 0.4)));

                    for (double var19 = 0.3; var18 && var19 <= var13 + 0.01; var19 += 0.3) {
                        var18 = ForagerWalk.standable(var0, var1, var2.add(var9.scale(var19))) && room(var0, var1, var2.add(var9.scale(var19))) > Forager.shot.lo();
                    }

                    if (var18 && hop(var1, var15, room(var0, var1, var15), Forager.shot.pos()) != null) {
                        var21 = var15;
                        var22 = var16;
                    }
                }
            }
        }

        return var21;
    }

    static double spotScore(Vec3 var0, Vec3 var1, Vec3 var2) {
        return Math.abs(Math.hypot(var0.x - var1.x, var0.z - var1.z) - 1.3) + (var2 == null ? 0.0 : 0.35 * Math.hypot(var0.x - var2.x, var0.z - var2.z));
    }

    static boolean canJump(LocalPlayer var0) {
        return Forager.cfg().jump && !var0.isInWater();
    }

    static double jumpSpeed(LocalPlayer var0) {
        MobEffectInstance var1 = var0.getEffect(MobEffects.JUMP_BOOST);
        return var0.getAttributeValue(Attributes.JUMP_STRENGTH) + (var1 == null ? 0.0 : 0.1 * (var1.getAmplifier() + 1));
    }

    static double jumpHeight(LocalPlayer var0) {
        double var1 = jumpSpeed(var0);
        double var3 = var0.getAttributeValue(Attributes.GRAVITY);
        double var5 = 0.0;

        for (int var7 = 0; var7 < 200 && var1 > 0.0; var7++) {
            var5 += var1;
            var1 = (var1 - var3) * 0.98;
        }

        return var5;
    }

    static double room(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        double var3 = jumpHeight(var1);
        double var5 = 0.0;
        AABB var7 = var1.getDimensions(var1.getPose()).makeBoundingBox(var2).deflate(0.01);
        if (!(var3 < 0.4) && !var0.level.noCollision(var1, var7.expandTowards(0.0, var3, 0.0))) {
            while (var3 - var5 > 0.05) {
                double var8 = (var5 + var3) / 2.0;
                if (var0.level.noCollision(var1, var7.expandTowards(0.0, var8, 0.0))) {
                    var5 = var8;
                } else {
                    var3 = var8;
                }
            }

            return var5 < 0.4 ? 0.0 : var5;
        } else {
            return var3 < 0.4 ? 0.0 : var3;
        }
    }

    static Forager.Shot hop(LocalPlayer var0, Vec3 var1, double var2, BlockPos var4) {
        if (TreeScanner.startingTree(var4)) {
            return null; // starting a tree at its base: from the ground, no jumping at it
        }
        if (var2 <= 0.0) {
            return null;
        } else {
            double var5 = -1.0;
            double var7 = -1.0;
            Vec3 var9 = null;
            double var10 = 0.25;

            while (true) {
                double var12 = Math.min(var10, var2);
                Vec3 var14 = Chopper.aimAt(var0, var1.add(0.0, var0.getEyeHeight() + var12, 0.0), var4);
                if (var14 != null) {
                    if (var5 < 0.0) {
                        var5 = var12;
                        var9 = var14;
                    }

                    var7 = var12;
                } else if (var5 >= 0.0) {
                    break;
                }

                if (var10 >= var2) {
                    break;
                }

                var10 += 0.25;
            }

            if (var5 < 0.0) {
                return null;
            } else {
                boolean var15 = var2 < jumpHeight(var0) - 0.1;
                return airTicks(jumpSpeed(var0), var0.getAttributeValue(Attributes.GRAVITY), var2, var5, var7) >= (var15 ? 6 : 4)
                    ? new Forager.Shot(var4, var9, var5, var7)
                    : null;
            }
        }
    }

    static Forager.Shot steady(LocalPlayer var0, Vec3 var1, double var2, Forager.Shot var4) {
        double[] var5 = jumpPath(jumpSpeed(var0), var0.getAttributeValue(Attributes.GRAVITY), var2);
        double var6 = var0.blockInteractionRange() - 0.2;
        Forager.Steady var8 = steadyPoint(
            var1.add(0.0, var0.getEyeHeight(), 0.0),
            var5,
            var4.pos(),
            var6,
            (var2x, var3) -> {
                BlockHitResult var4x = Forager.level.clip(
                    new ClipContext(var2x, var3.lerp(Vec3.atCenterOf(var4.pos()), 0.04), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0)
                );
                return var4x.getType() == Type.BLOCK && var4x.getBlockPos().equals(var4.pos());
            },
            Forager.badAims
        );
        Forager.dwell = var8 == null ? 0 : var8.ticks();
        return var8 == null ? var4 : new Forager.Shot(var4.pos(), var8.aim(), var8.lo(), Math.max(var8.hi(), var8.lo() + 0.01));
    }

    static Forager.Steady steadyPoint(Vec3 var0, double[] var1, BlockPos var2, double var3, BiPredicate<Vec3, Vec3> var5, Set<Vec3> var6) {
        Forager.Steady var7 = null;
        double var8 = 0.0;
        Vec3 var10 = Vec3.atCenterOf(var2);

        for (Direction var14 : Direction.values()) {
            Vec3 var15 = Vec3.atLowerCornerOf(var14.getUnitVec3i());
            Vec3 var16 = var10.add(var15.scale(0.5));

            for (int var17 = 0; var17 < 9; var17++) {
                double var18 = Forager.POINTS[var17][0];
                double var20 = Forager.POINTS[var17][1];
                double var22 = 0.0;
                double var24 = 0.0;

                Vec3 var26 = switch (var14.getAxis()) {
                    case X -> var16.add(0.0, var18, var20);
                    case Y -> var16.add(var18, 0.0, var20);
                    case Z -> var16.add(var18, var20, 0.0);
                };
                if (!var6.contains(var26)) {
                    int var27 = 0;

                    for (double var31 : var1) {
                        Vec3 var33 = var0.add(0.0, var31, 0.0);
                        if (!(var33.subtract(var16).dot(var15) < 0.05) && !(var33.distanceTo(var26) > var3) && var5.test(var33, var26)) {
                            if (var27 == 0 || var31 < var22) {
                                var22 = var31;
                            }

                            if (var27 == 0 || var31 > var24) {
                                var24 = var31;
                            }

                            var27++;
                        }
                    }

                    double var34 = var27 - 6.0 * Math.hypot(var18, var20);
                    if (var27 != 0 && (var7 == null || !(var34 <= var8))) {
                        var8 = var34;
                        var7 = new Forager.Steady(var26, var22, var24, var27);
                    }
                }
            }
        }

        return var7;
    }

    static double[] jumpPath(double var0, double var2, double var4) {
        ArrayList<Double> var6 = new ArrayList<>();
        double var7 = 0.0;

        for (int var9 = 0; var9 < 200; var9++) {
            var7 += var0;
            if (var7 >= var4) {
                var7 = var4;
                var0 = Math.min(var0, 0.0);
            }

            if (var7 <= 0.0) {
                break;
            }

            var6.add(var7);
            var0 = (var0 - var2) * 0.98;
        }

        return var6.stream().mapToDouble(Double::doubleValue).toArray();
    }

    static int airTicks(double var0, double var2, double var4, double var6, double var8) {
        int var10 = 0;
        double var11 = 0.0;

        for (int var13 = 0; var13 < 200; var13++) {
            var11 += var0;
            if (var11 >= var4) {
                var11 = var4;
                var0 = Math.min(var0, 0.0);
            }

            if (var11 <= 0.0) {
                break;
            }

            if (var11 >= var6 - 0.05 && var11 <= var8 + 0.05) {
                var10++;
            }

            var0 = (var0 - var2) * 0.98;
        }

        return var10;
    }

    static void jump(Minecraft var0, boolean var1) {
        if (var1 || Forager.jumpHeld) {
            var0.options.keyJump.setDown(var1);
            Forager.jumpHeld = var1;
        }
    }
}
