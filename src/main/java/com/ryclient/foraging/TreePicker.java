package com.ryclient.foraging;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager.*;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.Walker;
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

/** Chooses the next tree to chop and plans the order. */
public final class TreePicker {
    private TreePicker() {
    }

    static void pick(Minecraft var0, LocalPlayer var1, long var2) {
        if (Forager.hopping && !var1.onGround() && !var1.isInWater()) {
            Forager.Shot var4 = ForagerJumps.airPick(var0, var1);
            if (var4 != null) {
                Forager.shot = var4;
                Forager.wholeHop = false;
                Forager.off = 0;
                Forager.set(Forager.Phase.CHOP);
                Forager.status = "Jumping for high logs";
                return;
            }

            if ((Forager.phase != Forager.Phase.PICK || Forager.ticks % 3 == 0) && ForagerJumps.nextJump(var0, var1)) {
                return;
            }
        }

        Chopper.letGo(var0);
        if (!var1.onGround() && !var1.isInWater()) {
            if (Forager.phase != Forager.Phase.PICK) {
                Forager.set(Forager.Phase.PICK);
            }
        } else {
            List<BlockPos> var14 = TreeScanner.remaining(var1);
            if (var14.isEmpty() && Forager.logsHere && !Forager.cfg().untilGift && Chopper.finishFoot(var0, var2)) {
                var14 = TreeScanner.remaining(var1);
            }

            if (var14.isEmpty() && Forager.logsHere && (Forager.cfg().untilGift || Forager.footOnly) && again(var0)) {
                var14 = TreeScanner.remaining(var1);
            }

            if (var14.isEmpty()) {
                if (!Forager.tree.isEmpty() && Forager.logsHere) {
                    int left = TreeScanner.standing();
                    if (left <= Forager.treeSize / 10) {
                        TreeMemory.down(Forager.mem, left, var2); // as good as all of it is gone
                    }
                    Chopper.owe(var2);
                    if (!Forager.revisit) {
                        Forager.treesDone++;
                    }

                    Walker.level(5.0F);
                }

                Forager.started.removeAll(Forager.tree);

                for (BlockPos var6 : Forager.tree) {
                    if (TreeScanner.isLog(var6)) {
                        Forager.skip.putIfAbsent(var6, var2 + 60000L);
                    }
                }

                ModConfig.Route var15 = Forager.onRoute ? Routes.FORAGING.current() : null;
                if (var15 != null ? !TreeScanner.findTree(ForagerRoute.at(var15.steps.get(Forager.step)).above(), Forager.cfg().routeRange, 8, 10) : !TreeScanner.findTree(var1.blockPosition(), Forager.cfg().range, 8, 10)
                    )
                 {
                    if (var15 != null) {
                        ForagerRoute.stepDone(var0, var1, var15);
                    } else {
                        ForagerWalk.startLooking(var1);
                    }

                    return;
                }

                var14 = TreeScanner.remaining(var1);
                Forager.progressAt = var2;
                if (var15 != null) {
                    AxeThrow.takeAxe(var1, true);
                }
            }

            AxeThrow.takeAxe(var1);
            Forager.hopping = false;
            if (Forager.throwNext != null) {
                BlockPos var16 = Forager.throwNext;
                if (TreeScanner.isLog(var16) && !Forager.skip.containsKey(var16) && AxeThrow.throwAt(var0, var1, var16, var2)) {
                    return;
                }

                Forager.throwNext = null;
            }

            Vec3 var17 = var1.position();
            double var18 = ForagerJumps.canJump(var1) && !Forager.lowHead.contains(var1.blockPosition()) ? ForagerJumps.room(var0, var1, var17) : 0.0;
            int var8 = 0;
            Iterator var9 = var14.iterator();

            while (true) {
                if (var9.hasNext()) {
                    BlockPos var10 = (BlockPos)var9.next();
                    if (Forager.skip.containsKey(var10)) {
                        continue;
                    }

                    if (Forager.failed.contains(var10)) {
                        if (AxeThrow.throwAt(var0, var1, var10, var2)) {
                            return;
                        }
                        continue;
                    }

                    // standing on the tree itself with a long drop under it: don't chop from here, walk to safe ground
                    boolean unsafeHere = ForagerWalk.unsafeFloor(var1.position());
                    Forager.Shot var11 = unsafeHere ? null : ForagerWalk.fromHere(var1, var17, var14, var10.getY(), 0.0);
                    if (var11 == null && AxeThrow.throwFirst()) {
                        ArrayList<BlockPos> var12 = new ArrayList<>(var14);
                        var12.removeIf(TreeScanner::footLog);
                        Forager.Shot var13 = AxeThrow.throwShot(var1, var12, var10.getY());
                        if (var13 != null) {
                            AxeThrow.beginThrow(var13);
                            return;
                        }
                    }

                    if (var11 == null && var18 > 0.0 && !unsafeHere) {
                        var11 = ForagerWalk.fromHere(var1, var17, var14, var10.getY(), var18);
                    }

                    if (var11 != null) {
                        Forager.shot = var11.rise() > 0.0 ? ForagerJumps.steady(var1, var17, var18, var11) : var11;
                        Forager.off = 0;
                        Forager.wholeHop = true;
                        Forager.wasGround = true;
                        Forager.groundY = var1.getY();
                        Forager.roof = var18;
                        Forager.set(Forager.Phase.CHOP);
                        Forager.status = var11.rise() > 0.0 ? "Jumping for high logs" : "Chopping";
                        return;
                    }

                    // a log well above (lots of jumping to get at it): etherwarp up once instead
                    if (!unsafeHere && var10.getY() - var1.getY() > 3.5 && ForagerWalk.perchFor(var0, var1, var10)) {
                        return;
                    }

                    Forager.spot = Forager.walks.getOrDefault(var10, 0) < 4 ? ForagerWalk.findSpot(var0, var1, var10) : null;
                    if (Forager.spot != null) {
                        Forager.walks.merge(var10, 1, Integer::sum);
                        Walker.stop();
                        Forager.walkLog = var10;
                        Forager.toThrow = false;
                        Forager.onWay = null;
                        Forager.set(Forager.Phase.WALK);
                        Forager.status = "Moving to the next log";
                        return;
                    }

                    if (AxeThrow.throwAt(var0, var1, var10, var2)) {
                        return;
                    }

                    if (ForagerWalk.perchFor(var0, var1, var10)) {
                        return;
                    }

                    if (++var8 < 3) {
                        continue;
                    }
                }

                if (Forager.phase != Forager.Phase.PICK) {
                    Forager.set(Forager.Phase.PICK);
                }
                break;
            }
        }
    }

    static void addLoose() {
        int var0 = Integer.MAX_VALUE;
        int var1 = var0;
        int var2 = var0;
        int var3 = Integer.MIN_VALUE;
        int var4 = var3;
        int var5 = var3;

        for (BlockPos var7 : Forager.tree) {
            var0 = Math.min(var0, var7.getX());
            var3 = Math.max(var3, var7.getX());
            var1 = Math.min(var1, var7.getY());
            var4 = Math.max(var4, var7.getY());
            var2 = Math.min(var2, var7.getZ());
            var5 = Math.max(var5, var7.getZ());
        }

        if (var3 >= var0) {
            HashSet var10 = new HashSet<>(Forager.tree);

            for (BlockPos var8 : BlockPos.betweenClosed(var0 - 2, var1 - 1, var2 - 2, var3 + 2, var4 + 3, var5 + 2)) {
                if (!var10.contains(var8) && TreeScanner.isLog(var8)) {
                    Set var9 = TreeScanner.connected(var8.immutable());
                    var10.addAll(var9);
                    if (var9.size() < TreeKinds.minLogs() && !TreeKinds.pad(var9)) {
                        Forager.tree.addAll(var9);
                    }
                }
            }

            if (Forager.footOnly) {
                Forager.tree.removeIf(var0x -> !TreeScanner.isFoot(var0x, Forager.bottom));
            }
        }
    }

    static boolean again(Minecraft var0) {
        addLoose();
        int var1 = 0;

        for (BlockPos var3 : Forager.tree) {
            if (TreeScanner.isLog(var3)) {
                var1++;
            }
        }

        if (var1 == 0) {
            return false;
        } else if (++Forager.passes > 4) {
            AltarMacro.say(
                var0, ChatFormatting.YELLOW, "Foraging: can't get to the last " + var1 + " log" + (var1 == 1 ? "" : "s") + " of this tree, moving on."
            );
            return false;
        } else {
            Forager.skip.keySet().removeAll(Forager.tree);
            TreeWhitelist.forget();
            Forager.status = "Going over the last " + var1 + " logs";
            return true;
        }
    }

    static Forager.Plan plan(LocalPlayer var0, BlockPos var1) {
        HashSet var2 = new HashSet();

        for (BlockPos var4 : Forager.tree) {
            if (!var4.equals(var1) && TreeScanner.isLog(var4)) {
                var2.add(var4);
            }
        }

        if (Forager.footFirst) {
            HashSet<BlockPos> var5 = new HashSet<>(var2);
            var5.removeIf(var0x -> !TreeScanner.footLog(var0x) || Forager.skip.containsKey(var0x));
            if (!var5.isEmpty()) {
                var2 = var5;
            }
        }

        ModConfig.Foraging var6 = Forager.cfg();
        return plan(
            Forager.tree,
            Forager.trunk,
            var2,
            Forager.skip.keySet(),
            Forager.bottom,
            var6.order,
            var6.easyWay,
            var6.maxHeight,
            var6.untilGift,
            var0.getEyePosition(),
            var1xx -> ForagerWalk.airAround(var1xx, var1)
        );
    }

    static Forager.Plan plan(
        Set<BlockPos> var0,
        Set<BlockPos> var1,
        Set<BlockPos> var2,
        Set<BlockPos> var3,
        int var4,
        int var5,
        boolean var6,
        int var7,
        boolean var8,
        Vec3 var9,
        ToDoubleFunction<BlockPos> var10
    ) {
        ArrayList<BlockPos> var11 = new ArrayList<>();
        ArrayList<BlockPos> var12 = new ArrayList<>();

        for (BlockPos var14 : var2) {
            if (!var3.contains(var14)) {
                if (var7 == 0 || var14.getY() - var4 <= var7) {
                    var11.add(var14);
                } else if (var8) {
                    var12.add(var14);
                }
            }
        }

        Comparator<BlockPos> var29 = Comparator.comparingDouble(var1x -> Vec3.atCenterOf(var1x).distanceToSqr(var9));
        Comparator<BlockPos> var30 = Comparator.<BlockPos>comparingInt(Vec3i::getY).thenComparing(var29);
        if (!var6) {
            ArrayList var31 = var11.isEmpty() ? var12 : var11;
            if (var5 != 0) {
                ArrayList var33 = new ArrayList(var31);
                var33.removeIf(var2x -> var1.contains(var2x) != (var5 == 1));
                if (!var33.isEmpty()) {
                    var31 = var33;
                }
            }

            var31.sort(var30);
            return new Forager.Plan(var31, false, new HashSet<>(var31), var2.size());
        } else {
            HashSet var15 = new HashSet();

            for (BlockPos var17 : var1) {
                if (var0.contains(var17) && !var2.contains(var17)) {
                    var15.add(var17.getY());
                }
            }

            ArrayList<BlockPos> var32 = new ArrayList<>();
            ArrayList<BlockPos> var34 = new ArrayList<>();
            ArrayList<BlockPos> var18 = new ArrayList<>();
            ArrayList<BlockPos> var19 = new ArrayList<>();
            ArrayList var20 = new ArrayList();

            for (BlockPos var22 : var11) {
                if (!var1.contains(var22)) {
                    var34.add(var22);
                } else {
                    var20.add(var22);
                    if (var22.getY() > var4 && !var15.contains(var22.getY())) {
                        var32.add(var22);
                    }

                    (var22.getY() <= var4 + 3 ? var19 : var18).add(var22);
                }
            }

            if (var5 == 2 && !var34.isEmpty()) {
                var32.clear();
            }

            if (!var32.isEmpty()) {
                HashMap<BlockPos, Double> var36 = new HashMap<>();

                for (BlockPos var39 : var32) {
                    var36.put(var39, Vec3.atCenterOf(var39).distanceTo(var9) - 2.0 * var10.applyAsDouble(var39));
                }

                var32.sort(Comparator.comparingInt(Vec3i::getY).thenComparingDouble(var36::get));
                return new Forager.Plan(var32, false, new HashSet<>(var20), var2.size());
            } else {
                if (var5 == 0) {
                    var34.addAll(var18);
                    var18.clear();
                }

                ArrayList<BlockPos> var35 = !var34.isEmpty() ? var34 : (!var18.isEmpty() ? var18 : (!var19.isEmpty() ? var19 : var12));
                HashSet var37 = new HashSet<>(var35);
                HashMap<BlockPos, Double> var23 = new HashMap<>();

                for (BlockPos var25 : var35) {
                    int var26 = 0;

                    for (BlockPos var28 : BlockPos.betweenClosed(var25.offset(-1, -1, -1), var25.offset(1, 1, 1))) {
                        if (var37.contains(var28)) {
                            var26++;
                        }
                    }

                    var23.put(var25, Vec3.atCenterOf(var25).distanceTo(var9) - 0.1 * Math.min(10, var26) - 2.0 * var10.applyAsDouble(var25));
                }

                var35.sort(Comparator.comparingDouble(var23::get));
                return new Forager.Plan(var35, true, var37, var2.size());
            }
        }
    }
}
