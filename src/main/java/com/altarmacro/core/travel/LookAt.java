package com.altarmacro.core.travel;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

public final class LookAt {
    private static final int MAX_TRIES = 8;
    private static final double REACH = 3.6;
    private static Block block;
    private static String blockName;
    private static List<BlockPos> candidates = List.of();
    private static int tryIdx;
    private static BlockPos target;
    private static Vec3 aimPoint;
    private static boolean looking;
    private static int ticks;
    private static long startedAt;

    private LookAt() {
    }

    public static boolean running() {
        return block != null;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.argument("block", StringArgumentType.greedyString()).suggests((var0x, var1) -> {
                String var2 = var1.getRemaining().toLowerCase(Locale.ROOT);
                int var3 = 0;

                for (Identifier var5 : BuiltInRegistries.BLOCK.keySet()) {
                    String var6 = var5.getNamespace().equals("minecraft") ? var5.getPath() : var5.toString();
                    if (var6.startsWith(var2) || var2.length() >= 3 && var6.contains(var2)) {
                        var1.suggest(var6);
                        if (++var3 > 60) {
                            break;
                        }
                    }
                }

                return var1.buildFuture();
            }).executes(var0x -> {
                start(Minecraft.getInstance(), StringArgumentType.getString(var0x, "block").trim());
                return 1;
            }));
    }

    private static void start(Minecraft var0, String var1) {
        LocalPlayer var2 = var0.player;
        if (var2 != null && var0.level != null) {
            String var3 = var1.toLowerCase(Locale.ROOT).replace(' ', '_');
            Identifier var4 = Identifier.tryParse(var3.contains(":") ? var3 : "minecraft:" + var3);
            Block var5 = var4 == null ? null : BuiltInRegistries.BLOCK.getOptional(var4).orElse(null);
            if (var5 != null && var5 != Blocks.AIR) {
                if (running()) {
                    stop(var0, null);
                }

                if (GoTo.running()) {
                    GoTo.stop(var0, null);
                }

                NpcFinder.stop(var0, null);
                Forager.stop(var0, null);
                if (Miner.running()) {
                    Miner.stop(var0, null);
                }

                BlockPos var6 = var2.blockPosition();
                ArrayList<BlockPos> var7 = new ArrayList<>();
                MutableBlockPos var8 = new MutableBlockPos();
                int var9 = Math.max(2, var0.options.getEffectiveRenderDistance());
                int var10 = var6.getX() >> 4;
                int var11 = var6.getZ() >> 4;

                for (int var12 = var10 - var9; var12 <= var10 + var9; var12++) {
                    for (int var13 = var11 - var9; var13 <= var11 + var9; var13++) {
                        LevelChunk var14 = var0.level.getChunkSource().getChunk(var12, var13, false);
                        if (var14 != null) {
                            LevelChunkSection[] var15 = var14.getSections();

                            for (int var16 = 0; var16 < var15.length; var16++) {
                                LevelChunkSection var17 = var15[var16];
                                if (var17 != null && !var17.hasOnlyAir() && var17.maybeHas(var1x -> var1x.is(var5))) {
                                    int var18 = var14.getSectionYFromSectionIndex(var16) << 4;

                                    for (int var19 = 0; var19 < 16; var19++) {
                                        for (int var20 = 0; var20 < 16; var20++) {
                                            for (int var21 = 0; var21 < 16; var21++) {
                                                if (var17.getBlockState(var21, var19, var20).is(var5)) {
                                                    var8.set((var12 << 4) + var21, var18 + var19, (var13 << 4) + var20);
                                                    if (exposed(var0, var8)) {
                                                        var7.add(var8.immutable());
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

                if (var7.isEmpty()) {
                    AltarMacro.say(var0, ChatFormatting.RED, "No " + prettyName(var5) + " you can get to in the loaded area (" + var9 + " chunks around you).");
                } else {
                    Vec3 var22 = var2.getEyePosition();
                    var7.sort(Comparator.comparingDouble(var1x -> Vec3.atCenterOf(var1x).distanceToSqr(var22)));
                    block = var5;
                    blockName = prettyName(var5);
                    candidates = var7.subList(0, Math.min(8, var7.size()));
                    tryIdx = 0;
                    startedAt = System.currentTimeMillis();
                    pick();
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        "Found "
                            + var7.size()
                            + " "
                            + blockName
                            + ". Heading to the closest one ("
                            + target.getX()
                            + " "
                            + target.getY()
                            + " "
                            + target.getZ()
                            + "). /h lookAt stop to cancel."
                    );
                }
            } else {
                AltarMacro.say(var0, ChatFormatting.RED, "Unknown block \"" + var1 + "\". Try tab to see block names.");
            }
        }
    }

    private static void pick() {
        target = candidates.get(tryIdx);
        looking = false;
        ticks = 0;
        ThreadLocalRandom var0 = ThreadLocalRandom.current();
        aimPoint = Vec3.atCenterOf(target).add(var0.nextDouble(-0.25, 0.25), var0.nextDouble(-0.25, 0.25), var0.nextDouble(-0.25, 0.25));
        Walker.stop();
    }

    public static void stop(Minecraft var0, String var1) {
        if (running()) {
            block = null;
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, var1);
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (running()) {
            LocalPlayer var1 = var0.player;
            if (var1 != null && var0.level != null) {
                if (UserInput.last() > startedAt + 400L) {
                    stop(var0, "Stopped: you took over.");
                } else if (var0.gui.screen() != null) {
                    Walker.halt();
                } else if (var0.level.getBlockState(target).is(block) || next(var0, "That " + blockName + " is gone, trying the next one.")) {
                    ticks++;
                    double var2 = var1.getEyePosition().distanceTo(aimPoint);
                    if (!looking) {
                        if (!(var2 <= 3.6)) {
                            Walker.Status var5 = Walker.walkTo(var0, var1, Vec3.atBottomCenterOf(target), 2.4000000000000004, null);
                            if (var5 != Walker.Status.FAILED && ticks <= 4800) {
                                if (var5 == Walker.Status.ARRIVED) {
                                    Walker.halt();
                                    looking = true;
                                }

                                return;
                            }

                            next(var0, "Can't reach that one, trying the next.");
                            return;
                        }

                        Walker.halt();
                        looking = true;
                    }

                    float[] var4 = Rotator.anglesTo(var1.getEyePosition(), aimPoint);
                    Rotator.lookAt(var4[0], var4[1]);
                    if (Rotator.aimed(1.5F) && !Rotator.busy()) {
                        block = null;
                        Walker.stop();
                        Rotator.settle();
                        AltarMacro.say(
                            var0, ChatFormatting.GREEN, "Looking at " + blockName + " (" + target.getX() + " " + target.getY() + " " + target.getZ() + ")."
                        );
                    }
                }
            } else {
                block = null;
                Walker.stop();
            }
        }
    }

    private static boolean next(Minecraft var0, String var1) {
        if (++tryIdx >= candidates.size()) {
            stop(var0, "Couldn't reach any " + blockName + " nearby.");
            return false;
        } else {
            AltarMacro.say(var0, ChatFormatting.GRAY, var1);
            pick();
            return true;
        }
    }

    private static boolean exposed(Minecraft var0, BlockPos var1) {
        for (Direction var5 : Direction.values()) {
            BlockPos var6 = var1.relative(var5);
            if (var0.level.getBlockState(var6).getCollisionShape(var0.level, var6).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    private static String prettyName(Block var0) {
        return var0.getName().getString();
    }
}
