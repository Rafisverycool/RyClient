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


import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class WarpTo {
    private static BlockPos goal;
    private static Entity follow;
    private static long startedAt;
    private static int retargets;
    private static int ticks;
    private static boolean keyDown;
    private static String status = "";
    private static boolean swapped;

    private WarpTo() {
    }

    public static boolean running() {
        return goal != null;
    }

    public static String status() {
        return status;
    }

    private static ModConfig.Rotation cfg() {
        return ModConfig.get().rotation;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        pick(Minecraft.getInstance());
                        return 1;
                    }))
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.argument("xyz", StringArgumentType.greedyString()).executes(var0x -> {
                Minecraft var1 = Minecraft.getInstance();
                String[] var2 = StringArgumentType.getString(var0x, "xyz").trim().split("[\\s,]+");
                LocalPlayer var3 = var1.player;
                if (var3 == null) {
                    return 1;
                } else {
                    try {
                        if (var2.length != 3) {
                            throw new NumberFormatException();
                        }

                        BlockPos var4 = BlockPos.containing(
                            coord(var2[0], var3.getBlockX()), coord(var2[1], var3.getBlockY()), coord(var2[2], var3.getBlockZ())
                        );
                        start(var1, var4, null);
                    } catch (NumberFormatException var51) {
                        AltarMacro.say(var1, ChatFormatting.RED, "Use /h warp (what you look at) or /h warp <x> <y> <z>.");
                    }

                    return 1;
                }
            }));
    }

    private static double coord(String var0, int var1) {
        return var0.startsWith("~") ? var1 + (var0.length() > 1 ? Double.parseDouble(var0.substring(1)) : 0.0) : Double.parseDouble(var0);
    }

    public static void pick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var1 != null && var0.level != null) {
            Vec3 var2 = var1.getEyePosition();
            Vec3 var3 = var1.getViewVector(1.0F);
            Vec3 var4 = var2.add(var3.scale(200.0));
            BlockHitResult var5 = var0.level.clip(new ClipContext(var2, var4, Block.OUTLINE, Fluid.NONE, var1));
            double var6 = var5.getType() == Type.BLOCK ? var5.getLocation().distanceTo(var2) : 200.0;
            Entity var8 = null;
            double var9 = var6;

            for (Entity var12 : var0.level.entitiesForRendering()) {
                if (var12 != var1 && var12 instanceof LivingEntity && !(var12 instanceof ArmorStand) && var12.isAlive()) {
                    Optional var13 = var12.getBoundingBox().inflate(0.3).clip(var2, var4);
                    if (!var13.isEmpty()) {
                        double var14 = ((Vec3)var13.get()).distanceTo(var2);
                        if (var14 < var9) {
                            var9 = var14;
                            var8 = var12;
                        }
                    }
                }
            }

            if (var8 != null) {
                start(var0, null, var8);
            } else if (var5.getType() == Type.BLOCK) {
                start(var0, var5.getBlockPos(), null);
            } else {
                AltarMacro.say(var0, ChatFormatting.RED, "Warp: nothing under your crosshair (up to 200 blocks).");
            }
        }
    }

    public static void start(Minecraft var0, BlockPos var1, Entity var2) {
        LocalPlayer var3 = var0.player;
        if (var3 != null && var0.level != null) {
            if (Hunter.etherSlot(var3) < 0) {
                AltarMacro.say(var0, ChatFormatting.RED, "Warp: no Aspect of the Void (or End) in your hotbar.");
            } else {
                if (Hunter.running()) {
                    Hunter.stop(var0, null);
                }

                if (GoTo.running()) {
                    GoTo.stop(var0, null);
                }

                Walker.stop();
                follow = var2;
                BlockPos var4 = var2 != null ? landNear(var0, var2) : (Hunter.Ether.landing(var0, var1) ? var1 : Hunter.Ether.ground(var0, var1, 3));
                if (var4 == null) {
                    AltarMacro.say(
                        var0,
                        ChatFormatting.RED,
                        "Warp: nowhere to stand " + (var2 != null ? "next to " + var2.getName().getString() : "at " + var1.toShortString()) + "."
                    );
                } else {
                    goal = var4;
                    ticks = 0;
                    retargets = 0;
                    startedAt = System.currentTimeMillis();
                    Hunter.Ether.begin(var4);
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        String.format(
                            Locale.US,
                            "Warping to %s (%.0f blocks). Touch any key to cancel.",
                            var2 != null ? var2.getName().getString() : var4.toShortString(),
                            var3.position().distanceTo(Vec3.atCenterOf(var4))
                        )
                    );
                }
            }
        }
    }

    private static BlockPos landNear(Minecraft var0, Entity var1) {
        BlockPos var2 = var1.blockPosition().below();
        return Hunter.Ether.landing(var0, var2) ? var2 : Hunter.Ether.ground(var0, var2, 3);
    }

    public static void stop(Minecraft var0, String var1) {
        if (running()) {
            goal = null;
            follow = null;
            Hunter.Ether.end(var0);
            Rotator.settle();
            status = "";
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Warp: " + var1);
            }
        }
    }

    public static void tick(Minecraft var0) {
        int var1 = cfg().warpKey;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null) {
            if (running()) {
                stop(var0, "Stopped.");
            } else {
                pick(var0);
            }
        }

        keyDown = var2;
        if (running()) {
            LocalPlayer var3 = var0.player;
            if (var3 != null && var0.level != null) {
                if (UserInput.lastPress() > startedAt + 400L && !var2) {
                    stop(var0, "Stopped: you took over.");
                } else if (var0.gui.screen() != null) {
                    Hunter.Ether.pause(var0);
                } else if (LobbySwap.active()) {
                    status = LobbySwap.status();
                    swapped = true;
                    Hunter.Ether.pause(var0);
                    startedAt = System.currentTimeMillis();
                } else {
                    if (swapped) {
                        swapped = false;
                        Hunter.Ether.begin(goal);
                    }

                    ticks++;
                    if (follow != null
                        && follow.isAlive()
                        && follow.position().distanceTo(Vec3.atBottomCenterOf(goal.above())) > 6.0
                        && retargets < 5
                        && ticks % 10 == 0) {
                        BlockPos var4 = landNear(var0, follow);
                        if (var4 != null) {
                            goal = var4;
                            retargets++;
                            Hunter.Ether.begin(var4);
                        }
                    }

                    Hunter.Ether.Result var8 = Hunter.Ether.tick(var0, var3, Hunter.etherSlot(var3));
                    int var5 = Hunter.Ether.hopsLeft();
                    status = var5 < 0 ? "Planning warps" : "Warping (" + var5 + " to go)";
                    if (var8 == Hunter.Ether.Result.NO_MANA) {
                        if (!LobbySwap.enabled() || !LobbySwap.begin(var0)) {
                            stop(var0, "out of mana.");
                        }
                    } else if (var8 == Hunter.Ether.Result.DONE) {
                        double var6 = (System.currentTimeMillis() - startedAt) / 1000.0;
                        goal = null;
                        follow = null;
                        Hunter.Ether.end(var0);
                        Rotator.settle();
                        AltarMacro.say(var0, ChatFormatting.GREEN, String.format(Locale.US, "Warp: there in %.1f s.", var6));
                    } else if (var8 == Hunter.Ether.Result.FAILED || ticks > 1200) {
                        stop(var0, "couldn't get there by etherwarp (no landing spot it can see, or out of mana).");
                    }
                }
            } else {
                goal = null;
            }
        }
    }

    public static void draw() {
        if (running()) {
            Gizmos.cuboid(new AABB(goal), GizmoStyle.strokeAndFill(-5796870, 2.0F, 816286714));
            if (follow != null) {
                Gizmos.cuboid(follow.getBoundingBox(), GizmoStyle.strokeAndFill(-5796870, 1.5F, 0));
            }
        }
    }
}
