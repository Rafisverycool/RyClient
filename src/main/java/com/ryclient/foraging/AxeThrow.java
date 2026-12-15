package com.ryclient.foraging;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.foraging.Forager.*;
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

/** Throwing the axe at far trees. */
public final class AxeThrow {
    private AxeThrow() {
    }

    static void takeAxe(LocalPlayer var0) {
        takeAxe(var0, Forager.cfg().autoAxe);
    }

    static void takeAxe(LocalPlayer var0, boolean var1) {
        if (var1 && !var0.getMainHandItem().is(ItemTags.AXES)) {
            for (int var2 = 0; var2 < 9; var2++) {
                if (var0.getInventory().getItem(var2).is(ItemTags.AXES)) {
                    var0.getInventory().setSelectedSlot(var2);
                    return;
                }
            }
        }
    }

    static Forager.Shot throwShot(LocalPlayer var0, List<BlockPos> var1, int var2) {
        if (!var0.getMainHandItem().is(ItemTags.AXES)) {
            return null;
        } else {
            Vec3 var3 = var0.getEyePosition();
            int var4 = 0;

            for (BlockPos var6 : var1) {
                if (!Forager.nearest && var6.getY() > var2 + 1 || ++var4 > 60) {
                    break;
                }

                if (!TreeScanner.leaves(var6) && Forager.misses.getOrDefault(var6, 0) < Forager.cfg().throwTries) {
                    Vec3 var7 = Chopper.aimAt(var0, var3, var6, Forager.cfg().throwRange);
                    if (var7 != null && var7.distanceTo(var3) > var0.blockInteractionRange() + 0.1) {
                        return new Forager.Shot(var6, var7);
                    }
                }
            }

            return null;
        }
    }

    static boolean throwFirst() {
        return throwFirst(Forager.cfg(), Forager.present);
    }

    static boolean throwFirst(ModConfig.Foraging var0, int var1) {
        return var0.throwAxe && (var0.throwEarly || var1 < var0.throwLeft);
    }

    static boolean throwAt(Minecraft var0, LocalPlayer var1, BlockPos var2, long var3) {
        if (Forager.cfg().throwAxe && Forager.misses.getOrDefault(var2, 0) < Forager.cfg().throwTries) {
            Forager.Shot var5 = throwShot(var1, List.of(var2), var2.getY());
            if (var5 != null) {
                Forager.throwNext = var2;
                beginThrow(var5);
                return true;
            }

            Forager.spot = var1.getMainHandItem().is(ItemTags.AXES) && Forager.throwWalks.merge(var2, 1, Integer::sum) <= 3 ? throwSpot(var0, var1, var2) : null;
            if (Forager.spot != null) {
                Walker.stop();
                Forager.walkLog = var2;
                Forager.throwNext = var2;
                Forager.toThrow = true;
                Forager.onWay = null;
                Forager.set(Forager.Phase.WALK);
                Forager.status = "Stepping back to throw the axe";
                return true;
            }
        }

        Forager.skip.put(var2, var3 + 60000L);
        return false;
    }

    static BlockPos throwSpot(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        ArrayList<Forager.Spot> var3 = new ArrayList<>();
        BlockPos var4 = var1.blockPosition();
        int var5 = Math.min(15, 7 + 4 * Forager.passes);
        int var6 = 0;

        for (int var7 = -var5; var7 <= var5; var7++) {
            for (int var8 = -var5; var8 <= var5; var8++) {
                for (int var9 = -3; var9 <= 3; var9++) {
                    BlockPos var10 = var4.offset(var7, var9, var8);
                    if (!Forager.unreachable.contains(var10) && !Forager.tried.contains(var10)) {
                        double var11 = Vec3.atBottomCenterOf(var10).add(0.0, var1.getEyeHeight(), 0.0).distanceTo(Vec3.atCenterOf(var2));
                        if (!(var11 < var1.blockInteractionRange() + 1.2) && !(var11 > Forager.cfg().throwRange)) {
                            var3.add(new Forager.Spot(var10, Math.hypot(var7, var8) + Math.abs(var9) * 1.5));
                        }
                    }
                }
            }
        }

        var3.sort(Comparator.comparingDouble(Forager.Spot::score));

        for (Forager.Spot var14 : var3) {
            Vec3 var15 = Vec3.atBottomCenterOf(var14.feet());
            if (ForagerWalk.standable(var0, var1, var15)) {
                if (++var6 > 300) {
                    break;
                }

                if (Chopper.aimAt(var1, var15.add(0.0, var1.getEyeHeight(), 0.0), var2, Forager.cfg().throwRange) != null) {
                    return var14.feet();
                }
            }
        }

        return null;
    }

    static void beginThrow(Forager.Shot var0) {
        Forager.shot = var0;
        Forager.thrownAt = 0L;
        Forager.set(Forager.Phase.THROW);
        Forager.status = "Throwing the axe";
    }

    /** Logs of the tree standing when the axe was thrown (to tell a hit on any of them from a miss). */
    private static int standingAtThrow;

    private static int standing() {
        int n = 0;
        for (BlockPos b : Forager.tree) {
            if (TreeScanner.isLog(b)) {
                n++;
            }
        }
        return n;
    }

    static void throwAxe(Minecraft var0, LocalPlayer var1, long var2) {
        boolean hitOther = Forager.thrownAt > 0L && standing() < standingAtThrow;
        if (!TreeScanner.isLog(Forager.shot.pos()) || hitOther) {
            if (Forager.thrownAt > 0L) {
                // a hit: the log aimed at, or any other log of the tree the axe took on its way
                com.ryclient.core.Log.log("forager", "axe throw at %s hit (%d logs down)", com.ryclient.core.Log.p(Forager.shot.pos()), standingAtThrow - standing());
                Forager.misses.remove(Forager.shot.pos());
                Chopper.broke(var1);
            }

            TreePicker.pick(var0, var1, var2);
        } else {
            Chopper.look(var1.getEyePosition(), Forager.shot.aim());
            if (Forager.thrownAt == 0L && var0.hitResult instanceof BlockHitResult bh && bh.getType() == Type.BLOCK
                && Forager.tree.contains(bh.getBlockPos()) && TreeScanner.isLog(bh.getBlockPos())) {
                // a log of this tree is in reach right in front of the throw: chop that one instead of waiting
                TreePicker.pick(var0, var1, var2);
                return;
            }
            if (Forager.thrownAt > 0L ? var2 - Forager.thrownAt <= 1200L : Forager.ticks <= 60 + Forager.cfg().throwCooldownMs / 50) {
                if (Forager.thrownAt == 0L && var2 >= Forager.throwReady && Rotator.aimed(1.5F) && var0.hitResult != null && var0.hitResult.getType() == Type.MISS) {
                    PlayerActions.useHeldItem(var0, var1);
                    standingAtThrow = standing();
                    Forager.thrownAt = var2;
                    Forager.throwReady = var2 + Forager.cfg().throwCooldownMs;
                }
            } else {
                com.ryclient.core.Log.log("forager", "axe throw at %s: %s", com.ryclient.core.Log.p(Forager.shot.pos()),
                    Forager.thrownAt > 0L ? "missed" : "never thrown (crosshair " + (var0.hitResult == null ? "none" : var0.hitResult.getType()) + ", aimed " + Rotator.aimed(1.5F) + ")");
                Forager.misses.merge(Forager.shot.pos(), 1, Integer::sum);
                TreePicker.pick(var0, var1, var2);
            }
        }
    }
}
