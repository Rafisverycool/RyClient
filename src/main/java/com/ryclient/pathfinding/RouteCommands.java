package com.ryclient.pathfinding;

import com.ryclient.foraging.TreeWhitelist;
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

/** /h route and /h add commands. */
public final class RouteCommands {
    private RouteCommands() {
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addCommand(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                    var0
                                )
                                .then(RouteLoader.addStep(Routes.MINING, "warp")))
                            .then(RouteLoader.addStep(Routes.MINING, "walk")))
                        .then(RouteLoader.mineAdd("minable")))
                    .then(RouteLoader.mineAdd("mine")))
                .then(TreeWhitelist.addCommand("foraging")))
            .then(TreeWhitelist.addCommand("forage"));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> routeCommand(String var0) {
        return routeCommand(var0, Routes.MINING, Routes::start, var0x -> Routes.stop(var0x, "Stopped."));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> routeCommand(String var0, Routes.Book var1, Consumer<Minecraft> var2, Consumer<Minecraft> var3) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                            var0
                                                        )
                                                        .executes(var1xx -> {
                                                            RouteLoader.list(Minecraft.getInstance(), var1);
                                                            return 1;
                                                        }))
                                                    .then(ClientCommands.literal("new").then(nameArg(var1).executes(var1xx -> {
                                                        RouteLoader.create(Minecraft.getInstance(), var1, arg(var1xx));
                                                        return 1;
                                                    }))))
                                                .then(ClientCommands.literal("load").then(nameArg(var1).executes(var1xx -> {
                                                    RouteLoader.load(Minecraft.getInstance(), var1, arg(var1xx));
                                                    return 1;
                                                }))))
                                            .then(ClientCommands.literal("delete").then(nameArg(var1).executes(var1xx -> {
                                                RouteLoader.delete(Minecraft.getInstance(), var1, arg(var1xx));
                                                return 1;
                                            }))))
                                        .then(ClientCommands.literal("unload").executes(var1xx -> {
                                            RouteLoader.unload(Minecraft.getInstance(), var1);
                                            return 1;
                                        })))
                                    .then(ClientCommands.literal("start").executes(var1x -> {
                                        var2.accept(Minecraft.getInstance());
                                        return 1;
                                    })))
                                .then(ClientCommands.literal("stop").executes(var1x -> {
                                    var3.accept(Minecraft.getInstance());
                                    return 1;
                                })))
                            .then(ClientCommands.literal("list").executes(var1xx -> {
                                RouteLoader.list(Minecraft.getInstance(), var1);
                                return 1;
                            })))
                        .then(ClientCommands.literal("show").executes(var1xx -> {
                            var1.shown(true);
                            RouteLoader.save();
                            return 1;
                        })))
                    .then(ClientCommands.literal("hide").executes(var1xx -> {
                        var1.shown(false);
                        RouteLoader.save();
                        return 1;
                    })))
                .then(ClientCommands.literal("clear").executes(var1xx -> {
                    RouteLoader.clear(Minecraft.getInstance(), var1);
                    return 1;
                })))
            .then(((LiteralArgumentBuilder)ClientCommands.literal("remove").executes(var1xx -> {
                RouteLoader.remove(Minecraft.getInstance(), var1, "last");
                return 1;
            })).then(ClientCommands.argument("which", StringArgumentType.word()).executes(var1xx -> {
                RouteLoader.remove(Minecraft.getInstance(), var1, StringArgumentType.getString(var1xx, "which"));
                return 1;
            })));
    }

    static RequiredArgumentBuilder<FabricClientCommandSource, String> nameArg(Routes.Book var0) {
        return ClientCommands.argument("name", StringArgumentType.word()).suggests((var1, var2) -> {
            for (String var4 : var0.routes().keySet()) {
                if (var4.startsWith(var2.getRemaining())) {
                    var2.suggest(var4);
                }
            }

            return var2.buildFuture();
        });
    }

    static String arg(CommandContext<FabricClientCommandSource> var0) {
        return StringArgumentType.getString(var0, "name");
    }

    public static String typeName(String var0) {
        return switch (var0) {
            case "warp" -> "Warp";
            case "mine" -> "Mine";
            default -> "Walk";
        };
    }
}
