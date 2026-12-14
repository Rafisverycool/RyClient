package com.ryclient.foraging;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager.*;
import com.ryclient.pathfinding.Routes;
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

/** Following a foraging route loaded by pathfinding/Routes. */
public final class ForagerRoute {
    private ForagerRoute() {
    }

    static BlockPos at(ModConfig.RouteStep var0) {
        return new BlockPos(var0.x, var0.y, var0.z);
    }

    public static int routeIndex() {
        return Forager.running && Forager.onRoute ? Forager.step : -1;
    }

    static boolean warping() {
        ModConfig.Route var0 = Routes.FORAGING.current();
        return Forager.phase == Forager.Phase.ROUTE && !Forager.onFoot && var0 != null && Forager.step < var0.steps.size() && var0.steps.get(Forager.step).type.equals("warp");
    }

    static void travel() {
        Rotator.release();
        Rotator.plain(false);
        Walker.stop();
        Routes.Travel.begin();
        Forager.set(Forager.Phase.ROUTE);
    }

    static void chopHere(Minecraft var0) {
        Routes.Travel.end(var0);
        Walker.stop();
        Rotator.release();
        Rotator.plain(!Forager.cfg().humanTurn);
        Forager.tree.clear();
        Forager.set(Forager.Phase.PICK);
    }

    static void route(Minecraft var0, LocalPlayer var1) {
        ModConfig.Route var2 = Routes.FORAGING.current();
        if (var2 != null && Forager.step < var2.steps.size()) {
            ModConfig.RouteStep var3 = var2.steps.get(Forager.step);
            Routes.Travel.Result var4 = Routes.Travel.go(var0, var1, Forager.onFoot ? new ModConfig.RouteStep("walk", var3.x, var3.y, var3.z) : var3, Forager.step + 1);
            Forager.status = Routes.Travel.status;
            if (var4 == Routes.Travel.Result.FAILED) {
                if (Forager.goingBack) {
                    nextStep(var0, var1, var2);
                } else if (Forager.onFoot && var3.type.equals("warp")) {
                    Forager.onFoot = false;
                    travel();
                } else {
                    Forager.stop(var0, Routes.Travel.status);
                }
            } else if (var4 == Routes.Travel.Result.DONE) {
                Routes.Travel.end(var0);
                boolean var5 = Forager.goingBack;
                Forager.onFoot = false;
                if (var5) {
                    nextStep(var0, var1, var2);
                } else {
                    chopHere(var0);
                }
            }
        } else {
            Forager.stop(var0, "the route is gone.");
        }
    }

    static void stepDone(Minecraft var0, LocalPlayer var1, ModConfig.Route var2) {
        ModConfig.RouteStep var3 = var2.steps.get((Forager.step + 1) % var2.steps.size());
        if (var3.type.equals("warp") && var1.position().distanceTo(Vec3.atBottomCenterOf(at(var2.steps.get(Forager.step)).above())) > 1.0) {
            Forager.onFoot = true;
            Forager.goingBack = true;
            travel();
        } else {
            nextStep(var0, var1, var2);
        }
    }

    static void nextStep(Minecraft var0, LocalPlayer var1, ModConfig.Route var2) {
        Forager.onFoot = false;
        Forager.goingBack = false;
        if (++Forager.quiet > var2.steps.size()) {
            if (!Forager.cfg().ignoreRoute) {
                Forager.noTrees = true;
                Forager.stop(var0, "no trees left on the route." + TreeWhitelist.listHint());
            } else {
                Forager.onRoute = false;
                AltarMacro.say(var0, ChatFormatting.AQUA, "No trees left on the route, looking for others nearby.");
                chopHere(var0);
            }
        } else {
            Forager.step = (Forager.step + 1) % var2.steps.size();
            travel();
        }
    }
}
