package com.ryclient.pathfinding;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.mining.MinerTargets;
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

/** Loads, saves and edits routes (the files in the ryclient folder). */
public final class RouteLoader {
    private RouteLoader() {
    }

    public static ModConfig.Route current() {
        return Routes.MINING.current();
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addStep(Routes.Book var0, String var1) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)ClientCommands.literal(var1).executes(var2 -> {
            add(Minecraft.getInstance(), var0, var1, null);
            return 1;
        });
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> mineAdd(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)ClientCommands.literal(var0).executes(var0x -> {
            add(Minecraft.getInstance(), Routes.MINING, "mine", null);
            return 1;
        })).then(ClientCommands.argument("blocks", StringArgumentType.greedyString()).suggests((var0x, var1) -> {
            String var2 = var1.getRemaining();
            String var3 = var2.contains(" ") ? var2.substring(var2.lastIndexOf(32) + 1) : var2;
            String var4 = var2.substring(0, var2.length() - var3.length());
            int var5 = 0;

            for (Block var7 : BuiltInRegistries.BLOCK) {
                String var8 = BuiltInRegistries.BLOCK.getKey(var7).getPath();
                if (var8.startsWith(var3.replace("minecraft:", "")) && var5++ < 40) {
                    var1.suggest(var4 + var8);
                }
            }

            return var1.buildFuture();
        }).executes(var0x -> {
            add(Minecraft.getInstance(), Routes.MINING, "mine", StringArgumentType.getString(var0x, "blocks"));
            return 1;
        }));
    }

    static void save() {
        ModConfig.get().save();
    }

    public static void create(Minecraft var0, Routes.Book var1, String var2) {
        var1.halt(var0);
        if (!var1.routes().containsKey(var2)) {
            var1.routes().put(var2, new ModConfig.Route());
        }

        var1.name(var2);
        var1.shown(true);
        save();
        AltarMacro.say(var0, ChatFormatting.GREEN, "Route \"" + var2 + "\" loaded. Add steps with " + var1.addCmd + " (" + var1.steps + ").");
    }

    public static void load(Minecraft var0, Routes.Book var1, String var2) {
        if (!var1.routes().containsKey(var2)) {
            AltarMacro.say(var0, ChatFormatting.RED, "No route called \"" + var2 + "\". " + var1.routeCmd + " list shows them.");
        } else {
            var1.halt(var0);
            var1.name(var2);
            var1.shown(true);
            save();
            AltarMacro.say(
                var0,
                ChatFormatting.GREEN,
                "Loaded \""
                    + var2
                    + "\" ("
                    + var1.current().steps.size()
                    + " steps). "
                    + (var1.editable() ? "Right-click a waypoint with an empty hand to change its place. " : "")
                    + var1.routeCmd
                    + " start runs it."
            );
        }
    }

    public static void unload(Minecraft var0, Routes.Book var1) {
        var1.halt(var0);
        var1.name("");
        save();
        AltarMacro.say(var0, ChatFormatting.GRAY, "Route unloaded.");
    }

    public static void delete(Minecraft var0, Routes.Book var1, String var2) {
        if (var1.routes().remove(var2) == null) {
            AltarMacro.say(var0, ChatFormatting.RED, "No route called \"" + var2 + "\".");
        } else {
            if (var2.equals(var1.name())) {
                var1.halt(var0);
                var1.name("");
            }

            save();
            AltarMacro.say(var0, ChatFormatting.GRAY, "Deleted route \"" + var2 + "\".");
        }
    }

    static void list(Minecraft var0, Routes.Book var1) {
        if (var1.routes().isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No routes yet. " + var1.routeCmd + " new <name>, or just " + var1.addCmd + " walk.");
        } else {
            StringBuilder var2 = new StringBuilder("Routes: ");
            var1.routes()
                .forEach(
                    (var2xx, var3) -> var2.append(var2xx.equals(var1.name()) ? "[" + var2xx + "]" : var2xx)
                        .append(" (")
                        .append(var3.steps.size())
                        .append("), ")
                );
            AltarMacro.say(var0, ChatFormatting.AQUA, var2.substring(0, var2.length() - 2));
        }
    }

    static void clear(Minecraft var0, Routes.Book var1) {
        ModConfig.Route var2 = var1.current();
        if (var2 != null) {
            var1.halt(var0);
            var2.steps.clear();
            save();
            AltarMacro.say(var0, ChatFormatting.GRAY, "Cleared \"" + var1.name() + "\".");
        }
    }

    static void remove(Minecraft var0, Routes.Book var1, String var2) {
        ModConfig.Route var3 = var1.current();
        if (var3 != null && !var3.steps.isEmpty()) {
            var1.halt(var0);

            int var4;
            try {
                var4 = var2.equals("last") ? var3.steps.size() - 1 : Integer.parseInt(var2) - 1;
            } catch (NumberFormatException var6) {
                AltarMacro.say(var0, ChatFormatting.RED, var1.routeCmd + " remove [step number | last]");
                return;
            }

            if (var4 >= 0 && var4 < var3.steps.size()) {
                ModConfig.RouteStep var5 = var3.steps.remove(var4);
                save();
                AltarMacro.say(var0, ChatFormatting.GRAY, "Removed step " + (var4 + 1) + " (" + var5.type + ").");
            }
        }
    }

    static void add(Minecraft var0, Routes.Book var1, String var2, String var3) {
        LocalPlayer var4 = var0.player;
        if (var4 != null && var0.level != null) {
            if (var1.current() == null) {
                String var5 = "route";

                for (int var6 = 2; var1.routes().containsKey(var5); var6++) {
                    var5 = "route" + var6;
                }

                create(var0, var1, var5);
            }

            BlockPos var11;
            if (var2.equals("warp")) {
                BlockHitResult var12 = lookedAt(var0, var4, 61.0);
                if (var12 == null) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Look at the block to etherwarp onto (within 61 blocks).");
                    return;
                }

                var11 = var12.getBlockPos();
            } else {
                var11 = var4.blockPosition().below();
            }

            ModConfig.RouteStep var13 = new ModConfig.RouteStep(var2, var11.getX(), var11.getY(), var11.getZ());
            if (var2.equals("mine")) {
                if (var3 != null && !var3.isBlank()) {
                    for (String var10 : var3.trim().split("[\\s,]+")) {
                        var13.blocks.add(var10.contains(":") ? var10 : "minecraft:" + var10);
                    }
                } else {
                    BlockHitResult var7 = lookedAt(var0, var4, 6.0);
                    if (var7 == null) {
                        AltarMacro.say(var0, ChatFormatting.RED, "Look at a block to mine here, or name them: /h add minable stone cobblestone");
                        return;
                    }

                    var13.blocks.add(BuiltInRegistries.BLOCK.getKey(var0.level.getBlockState(var7.getBlockPos()).getBlock()).toString());
                }

                List var15 = MinerTargets.blocks(var13.blocks);
                if (var15.size() != var13.blocks.size()) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Unknown block in: " + String.join(", ", var13.blocks));
                    return;
                }
            }

            var1.current().steps.add(var13);
            save();
            AltarMacro.say(
                var0,
                ChatFormatting.GREEN,
                "Step "
                    + var1.current().steps.size()
                    + ": "
                    + var2
                    + " at "
                    + var11.toShortString()
                    + (var2.equals("mine") ? " (" + String.join(", ", var13.blocks.stream().map(var0x -> var0x.replace("minecraft:", "")).toList()) + ")" : "")
                    + "."
            );
        }
    }

    public static BlockHitResult lookedAt(Minecraft var0, LocalPlayer var1, double var2) {
        Vec3 var4 = var1.getEyePosition();
        Vec3 var5 = var4.add(var1.getViewVector(1.0F).scale(var2));
        BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
        return var6.getType() == Type.BLOCK ? var6 : null;
    }
}
