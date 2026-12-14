package com.ryclient.pathfinding.aotv;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.Walker;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

/** /h aotvgo and /h airgo: start, stop, and set Tuned Transmission. */
public final class AotvCommands {
    private AotvCommands() {
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> ground(String name) {
        return build(name, AotvGo::start, () -> AotvGo.stop(Minecraft.getInstance(), "Stopped."));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> air(String name) {
        return build(name, AirGo::start, () -> AirGo.stop(Minecraft.getInstance(), "Stopped."))
            .then(ClientCommands.literal("perf").executes(c -> {
                // timings since the last /h airgo perf, then start counting afresh
                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, AirPerf.report());
                AirPerf.reset();
                return 1;
            }));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> build(String name, BiConsumer<Minecraft, BlockPos> go, Runnable stop) {
        return ClientCommands.literal(name)
            .then(ClientCommands.literal("stop").executes(c -> {
                stop.run();
                return 1;
            }))
            .then(ClientCommands.literal("tuned").then(ClientCommands.argument("blocks", IntegerArgumentType.integer(0, 4)).executes(c -> {
                AotvItem.tuned = IntegerArgumentType.getInteger(c, "blocks");
                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Tuned Transmission: +" + AotvItem.tuned + " blocks per teleport.");
                return 1;
            })))
            .then(ClientCommands.argument("xyz", StringArgumentType.greedyString()).suggests((c, b) -> {
                LocalPlayer p = Minecraft.getInstance().player;
                if (b.getRemaining().isEmpty() && p != null) {
                    b.suggest(p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ());
                }
                return b.buildFuture();
            }).executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                BlockPos to = parse(mc, StringArgumentType.getString(c, "xyz").trim());
                if (to == null) {
                    AltarMacro.say(mc, ChatFormatting.RED, "Use /h " + name + " <x> <y> <z> (~ works, like ~40 ~ ~).");
                } else {
                    go.accept(mc, to);
                }
                return 1;
            }));
    }

    private static BlockPos parse(Minecraft mc, String s) {
        LocalPlayer p = mc.player;
        String[] a = s.split("[\\s,]+");
        if (p == null || a.length != 3) {
            return null;
        }
        try {
            return BlockPos.containing(coord(a[0], p.getBlockX()), coord(a[1], p.getBlockY()), coord(a[2], p.getBlockZ()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double coord(String s, int here) {
        return s.startsWith("~") ? here + (s.length() > 1 ? Double.parseDouble(s.substring(1)) : 0.0) : Double.parseDouble(s);
    }

    /** Only one mover at a time. */
    public static void stopOthers(Minecraft mc) {
        GoTo.stop(mc, null);
        if (LookAt.running()) {
            LookAt.stop(mc, null);
        }
        AotvGo.stop(mc, null);
        AirGo.stop(mc, null);
        com.ryclient.pathfinding.route.HybridGo.stop(mc, null);
        Walker.stop();
    }

    public static void tick(Minecraft mc) {
        AotvGo.tick(mc);
        AirGo.tick(mc);
    }
}
