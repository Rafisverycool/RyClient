package com.ryclient.pathfinding;

import com.ryclient.RyClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.ForagerRoute;
import com.ryclient.gui.skills.WaypointScreen;
import com.ryclient.pathfinding.Routes.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/** Draws routes in the world. */
public final class RouteRender {
    private RouteRender() {
    }

    public static void draw() {
        draw(Routes.MINING, Routes.running ? Routes.index : -1);
        if (RyClient.config().moduleOn("FORAGING")) {
            draw(Routes.FORAGING, ForagerRoute.routeIndex());
        }

        if (RyClient.config().moduleOn("HUNTING") && ModConfig.get().hunt.useRoute) {
            draw(Routes.HUNTING, -1);
        }
    }

    static void draw(Routes.Book var0, int var1) {
        ModConfig.Mining var2 = Routes.cfg();
        ModConfig.Route var3 = var0.current();
        if (var0.shown() && var3 != null && !var3.steps.isEmpty()) {
            int var4 = Math.round(var2.waypointOpacity * 2.55F) << 24;
            int var5 = Math.round(var2.waypointBorder * 2.55F) << 24;
            int var6 = var5 | var2.waypointColor & 16777215;
            Vec3 var7 = null;

            for (int var8 = 0; var8 < var3.steps.size(); var8++) {
                ModConfig.RouteStep var9 = var3.steps.get(var8);
                BlockPos var10 = new BlockPos(var9.x, var9.y, var9.z);
                boolean var11 = var8 == var1 || var9 == WaypointScreen.open();
                boolean var12 = var9.type.equals("warp");
                int var13 = var12 ? 12616956 : var2.waypointColor & 16777215;
                Gizmos.cuboid(var10, 0.01F, GizmoStyle.strokeAndFill(var11 ? -1 : var5 | var13, var11 ? 2.5F : (var12 ? 2.0F : 1.2F), var4 | var13))
                    .setAlwaysOnTop();
                Gizmos.billboardText(
                        var8 + 1 + " " + RouteCommands.typeName(var9.type),
                        Vec3.atCenterOf(var10).add(0.0, 1.0, 0.0),
                        Style.forColorAndCentered(0xFF000000 | var13).withScale(0.5F)
                    )
                    .setAlwaysOnTop();
                Vec3 var14 = Vec3.atCenterOf(var10).add(0.0, 0.52, 0.0);
                if (var7 != null) {
                    Gizmos.line(var7, var14, var12 ? var5 | 12616956 : var6, 1.5F);
                }

                var7 = var14;
            }

            if (var3.steps.size() > 2) {
                ModConfig.RouteStep var15 = var3.steps.get(0);
                Gizmos.line(var7, Vec3.atCenterOf(new BlockPos(var15.x, var15.y, var15.z)).add(0.0, 0.52, 0.0), var6 & 16777215 | 1073741824, 1.0F);
            }
        }
    }
}
