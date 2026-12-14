package com.ryclient.foraging;

import com.ryclient.core.Log;
import com.ryclient.foraging.Forager.*;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker;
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

/** Walking to trees and finding a spot to stand and chop from. */
public final class ForagerWalk {
    private ForagerWalk() {
    }

    static void startLooking(LocalPlayer var0) {
        Forager.lookYaw = var0.getYRot();
        Forager.status = "Looking around for trees";
        Forager.set(Forager.Phase.LOOK);
    }

    static double circle(double var0) {
        double var2 = 3.5294117647058822;
        if (var0 <= 0.0) {
            return 0.0;
        } else if (var0 >= 117.0) {
            return 360.0;
        } else if (var0 < 15.0) {
            return var2 * var0 * var0 / 30.0;
        } else {
            return var0 > 102.0 ? 360.0 - var2 * (117.0 - var0) * (117.0 - var0) / 30.0 : var2 * (var0 - 7.5);
        }
    }

    static void lookAround(Minecraft var0, LocalPlayer var1) {
        if (Forager.ticks % 40 == 1 && TreeScanner.findTree(var1.blockPosition(), Math.max(48, Forager.cfg().range), 16, 16)) {
            Forager.status = "Found a tree further away";
            Forager.progressAt = System.currentTimeMillis();
            Forager.set(Forager.Phase.PICK);
        } else if (Forager.ticks > 127) {
            Forager.noTrees = true;
            Forager.stop(var0, "no trees left around here." + TreeWhitelist.listHint());
        } else {
            Rotator.lookAt(Mth.wrapDegrees(Forager.lookYaw + (float)circle(Forager.ticks)), 5.0F);
        }
    }

    /** The stand spot whose walkability was last checked (so the check runs once per spot). */
    private static BlockPos checkedSpot;

    /**
     * Before heading for a stand spot (and looking up at the tree on the way), make sure you can actually walk there.
     * If you can't (it's up on the tree, across a gap), etherwarp onto it or next to it instead. True while a warp
     * there is going.
     */
    private static boolean warpIfNoPath(Minecraft mc, LocalPlayer p) {
        if (com.ryclient.pathfinding.WarpTo.running()) {
            Chopper.attack(mc, false);
            return true; // a warp up to the tree is on its way
        }
        if (Forager.spot == null || Forager.spot.equals(checkedSpot)) {
            return false;
        }
        checkedSpot = Forager.spot;
        Vec3 to = Vec3.atBottomCenterOf(Forager.spot);
        if (p.position().distanceTo(to) < 3.0
            || !com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER)
            || com.ryclient.hunting.HuntWarps.etherSlot(p) < 0 || com.ryclient.pathfinding.LobbySwap.lowMana()) {
            return false;
        }
        if (com.ryclient.pathfinding.PathSearch.find(mc.level, p.position(), to, 0.35) != null) {
            return false; // walkable: walk it
        }
        BlockPos land = Forager.spot.below();
        if (!com.ryclient.hunting.HuntEther.landing(mc, land)) {
            land = com.ryclient.hunting.HuntEther.ground(mc, land, 3);
        }
        if (land == null) {
            return false;
        }
        Log.log("forager", "no walking path to stand spot %s: etherwarping onto %s", Log.p(Forager.spot), Log.p(land));
        Forager.status = "No path there, etherwarping up";
        Walker.stop();
        Chopper.attack(mc, false);
        com.ryclient.pathfinding.WarpTo.start(mc, land, null);
        return com.ryclient.pathfinding.WarpTo.running();
    }

    static void walk(Minecraft var0, LocalPlayer var1) {
        if (warpIfNoPath(var0, var1)) {
            Forager.ticks = 0; // the warp is the walk: don't count it as stuck
            return;
        }
        Vec3 var2 = null;
        if (Forager.cfg().chopMoving) {
            if (Forager.onWay != null && !TreeScanner.isLog(Forager.onWay.pos())) {
                Chopper.broke(var1);
                Forager.onWay = null;
            }

            if (!TreeScanner.isLog(Forager.walkLog)) {
                endWalk(var0);
                return;
            }

            Vec3 var3 = var1.getEyePosition();
            if (var1.onGround()
                && (
                    Forager.toThrow || Forager.ticks % 5 == 0 && AxeThrow.throwFirst() && !TreeScanner.footLog(Forager.walkLog)
                        ? AxeThrow.throwShot(var1, List.of(Forager.walkLog), Forager.walkLog.getY()) != null
                        : Chopper.aimAt(var1, var3, Forager.walkLog) != null
                )) {
                endWalk(var0);
                return;
            }

            if (Forager.onWay != null) {
                Vec3 var4 = Chopper.sees(var1, var3, Forager.onWay.aim(), Forager.onWay.pos()) ? Forager.onWay.aim() : Chopper.aimNear(var1, var3, Forager.onWay.pos());
                Forager.onWay = var4 == null ? null : new Forager.Shot(Forager.onWay.pos(), var4);
            }

            if (Forager.onWay == null && Forager.ticks % 4 == 0) {
                Forager.onWay = fromHere(var1, var1.position(), TreeScanner.remaining(var1), Forager.walkLog.getY(), 0.0);
            }

            if (Forager.onWay != null) {
                var2 = Forager.onWay.aim();
            } else if (Vec3.atCenterOf(Forager.walkLog).distanceTo(var3) < 8.0) {
                var2 = Vec3.atCenterOf(Forager.walkLog);
            }
        }

        if (!Forager.logsHere && !Forager.toThrow && Forager.onWay == null) {
            Vec3 var5 = foot(Forager.trunk, Forager.walkLog);
            if (var5.distanceTo(var1.getEyePosition()) > 4.0) {
                var2 = var5;
            }
        }

        com.ryclient.pathfinding.travel.TravelModes.using(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING);
        Walker.Status var6 = com.ryclient.pathfinding.travel.Travel.walkLooking(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, var0, var1, Vec3.atBottomCenterOf(Forager.spot), 0.35, var2);
        Chopper.attack(var0, Forager.onWay != null && Walker.watching() && Chopper.on(var0, Forager.onWay.pos()));
        if (Forager.walkFrom != null && !(var1.position().distanceTo(Forager.walkFrom) > 0.4)) {
            Forager.walkStill++;
        } else {
            Forager.walkFrom = var1.position();
            Forager.walkStill = 0;
        }

        if (var6 == Walker.Status.WALKING && Forager.walkStill > 40) {
            Log.log("forager", "walking to %s for log %s: not moving, giving that spot up", Log.p(Forager.spot), Log.p(Forager.walkLog));
            var6 = Walker.Status.FAILED;
        }

        if (var6 != Walker.Status.WALKING || Forager.ticks >= 400) {
            Forager.walkFrom = null;
            if (var6 == Walker.Status.ARRIVED) {
                Forager.tried.add(Forager.spot);
            } else {
                Forager.unreachable.add(Forager.spot);
            }

            Walker.stop();
            Forager.spot = null;
            Forager.set(Forager.Phase.PICK);
        }
    }

    static Vec3 foot(Set<BlockPos> var0, BlockPos var1) {
        double var2 = 0.0;
        double var4 = 0.0;
        int var6 = 0;

        for (BlockPos var8 : var0) {
            if (var8.getY() == var1.getY() && Math.abs(var8.getX() - var1.getX()) <= 4 && Math.abs(var8.getZ() - var1.getZ()) <= 4) {
                var2 += var8.getX() + 0.5;
                var4 += var8.getZ() + 0.5;
                var6++;
            }
        }

        return var6 == 0 ? Vec3.atCenterOf(var1) : new Vec3(var2 / var6, var1.getY() + 0.5, var4 / var6);
    }

    static void endWalk(Minecraft var0) {
        Chopper.attack(var0, false);
        Walker.stop();
        Forager.spot = null;
        Forager.set(Forager.Phase.PICK);
    }

    static void move(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        if (var2 == null) {
            if (Forager.keys != 0) {
                hold(var0, 0);
            }

            Forager.keysDone = false;
        } else if (!Forager.keysDone) {
            Vec3 var3 = var1.getDeltaMovement();
            double var4 = var2.x - var1.getX();
            double var6 = var2.z - var1.getZ();
            float var8 = var1.getYRot();
            if (Forager.keys == 0) {
                if (Math.hypot(var4, var6) > 0.25) {
                    hold(var0, keysFor(Mth.wrapDegrees(Math.toDegrees(Math.atan2(var6, var4)) - 90.0 - var8)));
                    Forager.keysYaw = var8;
                } else {
                    Forager.keysDone = true;
                }
            } else if (arriving(var4, var6, var3.x, var3.z) || Math.abs(Mth.wrapDegrees(var8 - Forager.keysYaw)) > 50.0F) {
                hold(var0, 0);
                Forager.keysDone = true;
            }
        }
    }

    static boolean arriving(double var0, double var2, double var4, double var6) {
        double var8 = Math.hypot(var0, var2);
        return var8 < 0.15 || Math.hypot(var4, var6) > 0.02 && (var4 * var0 + var6 * var2) / var8 * 5.0 >= var8 - 0.1;
    }

    static int keysFor(double var0) {
        return (Math.abs(var0) < 67.5 ? 1 : 0)
            | (Math.abs(var0) > 112.5 ? 2 : 0)
            | (var0 < -22.5 && var0 > -157.5 ? 4 : 0)
            | (var0 > 22.5 && var0 < 157.5 ? 8 : 0);
    }

    static void hold(Minecraft var0, int var1) {
        var0.options.keyUp.setDown((var1 & 1) != 0);
        var0.options.keyDown.setDown((var1 & 2) != 0);
        var0.options.keyLeft.setDown((var1 & 4) != 0);
        var0.options.keyRight.setDown((var1 & 8) != 0);
        Forager.keys = var1;
    }

    static boolean perchFor(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        if (Forager.cfg().branchSizes[TreeScanner.sizeOf(Forager.tree)] && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.FORAGING, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER) && HuntWarps.etherSlot(var1) >= 0 && !LobbySwap.lowMana()) {
            BlockPos var3 = null;
            double var4 = Double.MAX_VALUE;
            Vec3 var6 = Vec3.atCenterOf(var2);

            for (int var7 = -4; var7 <= 4; var7++) {
                for (int var8 = -4; var8 <= 4; var8++) {
                    for (int var9 = -4; var9 <= 1; var9++) {
                        BlockPos var10 = var2.offset(var7, var9, var8);
                        if (!Forager.perchTried.contains(var10) && !var10.equals(var2) && EtherRay.landing(Forager.level, var10)) {
                            double var11 = new Vec3(var10.getX() + 0.5, var10.getY() + 1 + 1.62, var10.getZ() + 0.5).distanceTo(var6);
                            if (!(var11 > 4.2)) {
                                double var13 = var11 + (Forager.tree.contains(var10) ? 0.3 : 0.0) + (var10.getY() < var2.getY() - 2 ? 0.5 : 0.0);
                                if (var13 < var4) {
                                    var4 = var13;
                                    var3 = var10;
                                }
                            }
                        }
                    }
                }
            }

            if (var3 == null) {
                return false;
            } else {
                Forager.perchTried.add(var3);
                Forager.perchAt = var3;
                Forager.perchTicks = 0;
                Chopper.letGo(var0);
                Walker.stop();
                HuntEther.begin(var3);
                Forager.set(Forager.Phase.PERCH);
                Forager.status = "Etherwarping onto a branch";
                return true;
            }
        } else {
            return false;
        }
    }

    static void perch(Minecraft var0, LocalPlayer var1, long var2) {
        Forager.progressAt = var2;
        if (++Forager.perchTicks > 300) {
            HuntEther.end(var0);
            Forager.set(Forager.Phase.PICK);
        } else {
            HuntEther.Result var4 = HuntEther.tick(var0, var1, HuntWarps.etherSlot(var1));
            if (var4 != HuntEther.Result.GOING) {
                HuntEther.end(var0);
                AxeThrow.takeAxe(var1, true);
                Forager.progressAt = var2;
                Forager.status = var4 == HuntEther.Result.DONE ? "On the branch: chopping" : "Couldn't get onto the branch";
                Forager.set(Forager.Phase.PICK);
            }
        }
    }

    static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4) {
        return fromHere(var0, var1, var2, var3, var4, Forager.nearest);
    }

    static Forager.Shot fromHere(LocalPlayer var0, Vec3 var1, List<BlockPos> var2, int var3, double var4, boolean var6) {
        Vec3 var7 = var1.add(0.0, var0.getEyeHeight(), 0.0);
        if (var6) {
            double var17 = var0.blockInteractionRange() + 0.7;
            HashMap<BlockPos, Double> var10 = new HashMap<>();

            for (BlockPos var20 : var2) {
                if (!Forager.failed.contains(var20) && !Forager.skip.containsKey(var20)) {
                    Vec3 var22 = Vec3.atCenterOf(var20);
                    Vec3 var24 = var7.add(0.0, Math.clamp(var22.y - var7.y, 0.0, var4), 0.0);
                    double var26 = var22.distanceTo(var24);
                    if (var26 <= var17) {
                        var10.put(var20, Chopper.turn(var0, var24, var22) + 6.0 * var26 - 25.0 * airAround(var20, null) + hardCost(var0, var24, var20));
                    }
                }
            }

            ArrayList<BlockPos> var19 = new ArrayList<>(var10.keySet());
            var19.sort(Comparator.comparingDouble(var10::get));

            for (int var21 = 0; var21 < Math.min(var19.size(), var4 > 0.0 ? 20 : 40); var21++) {
                Vec3 var23 = var4 > 0.0 ? null : Chopper.aimNear(var0, var7, var19.get(var21));
                Forager.Shot var25 = var4 > 0.0 ? ForagerJumps.hop(var0, var1, var4, var19.get(var21)) : (var23 == null ? null : new Forager.Shot(var19.get(var21), var23));
                if (var25 != null) {
                    return var25;
                }
            }

            return null;
        } else {
            Forager.Shot var8 = null;
            double var9 = Double.MAX_VALUE;

            for (BlockPos var12 : var2) {
                if (var12.getY() > var3 + 1) {
                    break;
                }

                if (!Forager.failed.contains(var12) && !Forager.skip.containsKey(var12)) {
                    Vec3 var13 = var4 > 0.0 ? null : Chopper.aimNear(var0, var7, var12);
                    Forager.Shot var14 = var4 > 0.0 ? ForagerJumps.hop(var0, var1, var4, var12) : (var13 == null ? null : new Forager.Shot(var12, var13));
                    if (var14 != null) {
                        double var15 = Chopper.turn(var0, var7.add(0.0, var14.lo(), 0.0), var14.aim())
                            - 25.0 * airAround(var12, null)
                            + hardCost(var0, var7.add(0.0, var14.lo(), 0.0), var12);
                        if (var15 < var9) {
                            var9 = var15;
                            var8 = var14;
                        }
                    }
                }
            }

            return var8;
        }
    }

    static double hardCost(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        int var3 = Forager.cfg().preferOpen;
        return var3 <= 0 ? 0.0 : 70.0 * var3 / 100.0 * hard(Forager.level, var0, var1, var2);
    }

    static double hard(BlockGetter var0, Entity var1, Vec3 var2, BlockPos var3) {
        int var4 = 0;

        for (BlockPos var6 : BlockPos.betweenClosed(var3.offset(-1, -1, -1), var3.offset(1, 1, 1))) {
            if (!var6.equals(var3) && var0.getBlockState(var6).getBlock() instanceof LeavesBlock) {
                var4 += var6.distManhattan(var3) == 1 ? 2 : 1;
            }
        }

        Vec3 var25 = Vec3.atCenterOf(var3);
        Vec3 var26 = var25.subtract(var2);
        double var7 = var26.length();
        HashSet var9 = new HashSet();

        for (double var10 = 0.3; var10 < var7 - 0.7; var10 += 0.25) {
            Vec3 var12 = var2.add(var26.scale(var10 / var7));
            BlockPos var13 = BlockPos.containing(var12);
            if (!var13.equals(var3) && var0.getBlockState(var13).getBlock() instanceof LeavesBlock) {
                var9.add(var13.immutable());
            }
        }

        int var27 = 0;
        int var11 = 0;

        for (Direction var15 : Direction.values()) {
            Vec3 var16 = Vec3.atLowerCornerOf(var15.getUnitVec3i());
            if (!(var2.subtract(var25).dot(var16) <= 0.55)) {
                Vec3 var17 = var25.add(var16.scale(0.5));

                for (double[] var21 : new double[][]{{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}}) {
                    Vec3 var22 = switch (var15.getAxis()) {
                        case X -> var17.add(0.0, var21[0], var21[1]);
                        case Y -> var17.add(var21[0], 0.0, var21[1]);
                        case Z -> var17.add(var21[0], var21[1], 0.0);
                    };
                    var11++;
                    ClipContext var23 = var1 == null
                        ? new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            CollisionContext.empty()
                        )
                        : new ClipContext(
                            var2,
                            var22.add(var22.subtract(var2).normalize().scale(0.05)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE,
                            Fluid.NONE,
                            var1
                        );
                    BlockHitResult var24 = var0.clip(var23);
                    if (var24.getType() == Type.BLOCK && var24.getBlockPos().equals(var3)) {
                        var27++;
                    }
                }
            }
        }

        double var29 = var11 == 0 ? 0.0 : (double)var27 / var11;
        return Math.clamp(0.4 * Math.min(1.0, var4 / 24.0) + 0.35 * Math.min(1.0, var9.size() / 3.0) + 0.25 * (1.0 - var29), 0.0, 1.0);
    }

    static double airAround(BlockPos var0, BlockPos var1) {
        return air(var0, var1xx -> var1xx.equals(var1) || Forager.level.getBlockState(var1xx).getShape(Forager.level, var1xx).isEmpty());
    }

    static double air(BlockPos var0, Predicate<BlockPos> var1) {
        int var2 = 0;

        for (BlockPos var4 : BlockPos.betweenClosed(var0.offset(-1, -1, -1), var0.offset(1, 1, 1))) {
            if (!var4.equals(var0) && var1.test(var4)) {
                var2 += var4.distManhattan(var0) == 1 ? 2 : 1;
            }
        }

        return var2 / 32.0;
    }

    static BlockPos findSpot(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        ArrayList<Forager.Spot> var3 = new ArrayList<>();
        Vec3 var4 = var1.position();
        double var5 = var1.blockInteractionRange() + 0.9;
        // the base of the tree is chopped standing on the ground at about its level, never by jumping at it
        boolean base = TreeScanner.startingTree(var2);
        double var7 = Forager.cfg().jump && !base ? ForagerJumps.jumpHeight(var1) : 0.0;

        for (int var9 = -4; var9 <= 4; var9++) {
            for (int var10 = -4; var10 <= 4; var10++) {
                for (int var11 = base ? -2 : -((int)Math.ceil(Math.min(12.0, var7) + var5 + var1.getEyeHeight())); var11 <= (base ? 1 : 2); var11++) {
                    BlockPos var12 = var2.offset(var9, var11, var10);
                    if (!Forager.unreachable.contains(var12) && !Forager.tried.contains(var12)) {
                        Vec3 var13 = Vec3.atBottomCenterOf(var12);
                        double var14 = Vec3.atCenterOf(var2).y - var13.y - var1.getEyeHeight();
                        double var16 = Math.max(0.0, var14 - var7);
                        if (!(var9 * var9 + var10 * var10 + var16 * var16 > var5 * var5) && standable(var0, var1, var13)) {
                            double var18 = Math.hypot(var13.x - var4.x, var13.z - var4.z) + Math.abs(var13.y - var4.y) * 1.5;
                            var3.add(new Forager.Spot(var12, var18));
                        }
                    }
                }
            }
        }

        var3.sort(Comparator.comparingDouble(Forager.Spot::score));
        BlockPos var20 = null;
        double var21 = 0.0;

        for (Forager.Spot var23 : var3) {
            if (var20 != null && var23.score() > var21 + 4.0) {
                break;
            }

            Vec3 var24 = Vec3.atBottomCenterOf(var23.feet());
            if (Chopper.aimAt(var1, var24.add(0.0, var1.getEyeHeight(), 0.0), var2) != null) {
                return var23.feet();
            }

            if (var20 == null
                && !base
                && Forager.cfg().jump
                && !Forager.lowHead.contains(var23.feet())
                && Forager.level.getFluidState(var23.feet()).isEmpty()
                && ForagerJumps.hop(var1, var24, ForagerJumps.room(var0, var1, var24), var2) != null) {
                var20 = var23.feet();
                var21 = var23.score();
            }
        }

        return var20;
    }

    static boolean standable(Minecraft var0, LocalPlayer var1, Vec3 var2) {
        AABB var3 = var1.getDimensions(var1.getPose()).makeBoundingBox(var2).deflate(0.01);
        return var0.level.noCollision(var1, var3) && !var0.level.noCollision(var1, var3.move(0.0, -0.1, 0.0)) && !unsafeFloor(var2);
    }

    /**
     * The feet here rest on a log of a kind being chopped with no solid, non-log ground within 6 blocks below: when the
     * tree comes down (Treecapitator takes it all at once) you'd drop a long way or into the void.
     */
    static boolean unsafeFloor(Vec3 feet) {
        if (Forager.level == null) {
            return false;
        }
        boolean onLog = false;
        for (double dx : new double[]{-0.29, 0.29}) {
            for (double dz : new double[]{-0.29, 0.29}) {
                BlockPos b = BlockPos.containing(feet.x + dx, feet.y - 0.05, feet.z + dz);
                if (Forager.logs.contains(Forager.level.getBlockState(b).getBlock())) {
                    onLog = true;
                }
            }
        }
        if (!onLog) {
            return false;
        }
        BlockPos under = BlockPos.containing(feet.x, feet.y - 0.05, feet.z);
        for (int i = 1; i <= 6; i++) {
            BlockPos b = under.below(i);
            net.minecraft.world.level.block.state.BlockState st = Forager.level.getBlockState(b);
            if (!st.isAir() && !Forager.logs.contains(st.getBlock()) && !st.getCollisionShape(Forager.level, b).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
