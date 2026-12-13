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
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

public final class GoTo {
    private static Vec3 target;
    private static BlockPos targetBlock;
    private static long startedAt;
    private static int seenSearches;
    private static int ticks;
    private static double totalMs;
    private static int totalNodes;
    private static int searches;
    private static int seenRetries;
    private static boolean warping;
    private static boolean noEther;
    private static int warpCheck;
    private static int warpT;

    private GoTo() {
    }

    public static boolean running() {
        return target != null;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.argument("xyz", StringArgumentType.greedyString()).suggests((var0x, var1) -> {
                if (var1.getRemaining().isEmpty()) {
                    LocalPlayer var2 = Minecraft.getInstance().player;
                    var1.suggest("~ ~ ~");
                    if (var2 != null) {
                        var1.suggest(var2.getBlockX() + " " + var2.getBlockY() + " " + var2.getBlockZ());
                    }
                }

                return var1.buildFuture();
            }).executes(var0x -> {
                start(Minecraft.getInstance(), StringArgumentType.getString(var0x, "xyz").trim());
                return 1;
            }));
    }

    private static void start(Minecraft var0, String var1) {
        LocalPlayer var2 = var0.player;
        if (var2 != null && var0.level != null) {
            String[] var3 = var1.split("[\\s,]+");
            if (var3.length != 3) {
                AltarMacro.say(var0, ChatFormatting.RED, "Use /h goto <x> <y> <z> (~ works for relative, like ~10 ~ ~-5).");
            } else {
                double var4;
                double var6;
                double var8;
                try {
                    var4 = coord(var3[0], var2.getBlockX());
                    var6 = coord(var3[1], var2.getBlockY());
                    var8 = coord(var3[2], var2.getBlockZ());
                } catch (NumberFormatException var12) {
                    AltarMacro.say(var0, ChatFormatting.RED, "\"" + var1 + "\" isn't three coordinates.");
                    return;
                }

                if (ModConfig.get().rotation.etherTravel && Hunter.etherSlot(var2) >= 0) {
                    WarpTo.start(var0, BlockPos.containing(var4, var6, var8).below(), null);
                } else {
                    if (LookAt.running()) {
                        LookAt.stop(var0, null);
                    }

                    Forager.stop(var0, null);
                    NpcFinder.stop(var0, null);
                    if (Miner.running()) {
                        Miner.stop(var0, null);
                    }

                    Walker.stop();
                    noEther = false;
                    warping = false;
                    warpCheck = 0;
                    targetBlock = BlockPos.containing(var4, var6, var8);
                    target = Vec3.atBottomCenterOf(targetBlock);
                    startedAt = System.currentTimeMillis();
                    seenSearches = Walker.searches();
                    ticks = 0;
                    totalMs = 0.0;
                    searches = 0;
                    totalNodes = 0;
                    seenRetries = 0;
                    double var10 = var2.position().distanceTo(target);
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        String.format(
                            Locale.US,
                            "Going to %d %d %d (%.0f blocks away). /h goto stop or touch any key to cancel.",
                            targetBlock.getX(),
                            targetBlock.getY(),
                            targetBlock.getZ(),
                            var10
                        )
                    );
                }
            }
        }
    }

    private static boolean dynamic() {
        ModConfig.Rotation var0 = ModConfig.get().rotation;
        LocalPlayer var1 = Minecraft.getInstance().player;
        return var0.dynamicTravel && !noEther && var1 != null && Hunter.etherSlot(var1) >= 0 && !LobbySwap.lowMana();
    }

    private static BlockPos shortcut(Minecraft var0, LocalPlayer var1) {
        List var2 = Walker.path();
        if (var2 != null && !var2.isEmpty()) {
            int var3 = Math.max(0, Walker.pathIndex());
            int var4 = Math.max(6, ModConfig.get().rotation.dynamicMin);
            if (var2.size() - var3 < var4) {
                return null;
            } else {
                Vec3 var5 = var1.position().add(0.0, EtherPlan.eyeHeight(var0), 0.0);
                double var6 = Hunter.Ether.range();
                int var8 = 0;
                int var9 = Math.max(1, (var2.size() - var3) / 24);

                for (int var10 = var2.size() - 1; var10 >= var3 + var4 && var8 < 10; var10 -= var9) {
                    BlockPos var11 = (BlockPos)var2.get(var10);
                    BlockPos var12 = var11.below();
                    if (!(Vec3.atCenterOf(var12).distanceTo(var5) > var6 - 1.0) && EtherPlan.landing(var0.level, var12)) {
                        var8++;
                        if (EtherPlan.castAim(var0.level, var1, var5, var12, var6) != null) {
                            Log.log("goto", "shortcut: warp to %s skips %d blocks of walking", Log.p(var12), var10 - var3);
                            return var12;
                        }
                    }
                }

                return null;
            }
        } else {
            return null;
        }
    }

    private static double coord(String var0, int var1) {
        return var0.startsWith("~") ? var1 + (var0.length() > 1 ? Double.parseDouble(var0.substring(1)) : 0.0) : Double.parseDouble(var0);
    }

    public static void stop(Minecraft var0, String var1) {
        if (running()) {
            target = null;
            if (warping) {
                Hunter.Ether.end(var0);
            }

            warping = false;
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
                if (UserInput.lastPress() > startedAt + 400L) {
                    stop(var0, "Stopped: you took over.");
                } else if (var0.gui.screen() != null) {
                    Walker.halt();
                } else {
                    ticks++;
                    if (warping) {
                        Hunter.Ether.Result var6 = Hunter.Ether.tick(var0, var1, Hunter.etherSlot(var1));
                        if (var6 != Hunter.Ether.Result.GOING || ++warpT >= 100) {
                            Hunter.Ether.end(var0);
                            warping = false;
                            Log.log("goto", "shortcut warp: %s, now at %s", var6, Log.p(var1.position()));
                            if (var6 == Hunter.Ether.Result.NO_MANA || var6 == Hunter.Ether.Result.FAILED) {
                                noEther = true;
                            }

                            Walker.stop();
                            seenSearches = Walker.searches();
                        }
                    } else {
                        if (dynamic() && ++warpCheck % 10 == 0 && var1.onGround()) {
                            BlockPos var2 = shortcut(var0, var1);
                            if (var2 != null) {
                                Walker.halt();
                                Hunter.Ether.begin(var2);
                                warping = true;
                                warpT = 0;
                                return;
                            }
                        }

                        Walker.Status var5 = Walker.walkTo(var0, var1, target, 0.6, null);
                        if (Walker.searches() != seenSearches) {
                            seenSearches = Walker.searches();
                            searches++;
                            totalMs = totalMs + Walker.lastSearchMs();
                            totalNodes = totalNodes + Walker.lastSearchNodes();
                            List var3 = Walker.path();
                            boolean var4 = Walker.retries() != seenRetries;
                            seenRetries = Walker.retries();
                            if (var3 != null) {
                                AltarMacro.say(
                                    var0,
                                    ChatFormatting.GRAY,
                                    String.format(
                                        Locale.US,
                                        (var4 ? "Got stuck, new route. " : "") + "Path %s: %d blocks (%d straight legs), %,d nodes searched in %.1f ms%s",
                                        searches == 1 ? "found" : "#" + searches,
                                        var3.size(),
                                        Math.max(1, Walker.waypoints(var1).size() - 1),
                                        Walker.lastSearchNodes(),
                                        Walker.lastSearchMs(),
                                        Walker.partialPath() ? " (partial: too far for one search, will continue from its end)." : "."
                                    )
                                );
                            }
                        }

                        if (var5 == Walker.Status.ARRIVED) {
                            double var7 = (System.currentTimeMillis() - startedAt) / 1000.0;
                            target = null;
                            Walker.stop();
                            Rotator.settle();
                            AltarMacro.say(
                                var0,
                                ChatFormatting.GREEN,
                                String.format(
                                    Locale.US,
                                    "Arrived in %.1f s. Pathfinding: %d search%s, %,d nodes, %.1f ms total.",
                                    var7,
                                    searches,
                                    searches == 1 ? "" : "es",
                                    totalNodes,
                                    totalMs
                                )
                            );
                        } else if (var5 == Walker.Status.FAILED && dynamic()) {
                            Log.log("goto", "no walking route: etherwarping the rest");
                            AltarMacro.say(var0, ChatFormatting.GRAY, "No walking route: etherwarping there instead.");
                            BlockPos var8 = targetBlock.below();
                            target = null;
                            Walker.stop();
                            WarpTo.start(var0, var8, null);
                        } else if (var5 == Walker.Status.FAILED) {
                            stop(
                                var0,
                                String.format(
                                    Locale.US,
                                    "No path found (%,d nodes searched in %.1f ms). Is it in loaded chunks and reachable on foot?",
                                    Walker.lastSearchNodes(),
                                    Walker.lastSearchMs()
                                )
                            );
                        } else if (ticks > 12000) {
                            stop(var0, "Gave up after 10 minutes.");
                        }
                    }
                }
            } else {
                target = null;
                Walker.stop();
            }
        }
    }

    public static void draw() {
        if (running()) {
            LocalPlayer var0 = Minecraft.getInstance().player;
            if (var0 != null) {
                List var1 = Walker.waypoints(var0);

                for (int var2 = 1; var2 < var1.size(); var2++) {
                    float var3 = (float)var2 / Math.max(1, var1.size() - 1);
                    Vec3 var4 = ((Vec3)var1.get(var2 - 1)).add(0.0, 0.08, 0.0);
                    Vec3 var5 = ((Vec3)var1.get(var2)).add(0.0, 0.08, 0.0);
                    Gizmos.line(var4, var5, Ui.blend(Theme.accent(), -1, var3 * 0.6F), 2.5F);
                    if (var2 < var1.size() - 1) {
                        Gizmos.point(var5, -1, 4.0F);
                    }
                }
            }

            Gizmos.cuboid(targetBlock, GizmoStyle.strokeAndFill(-9508952, 2.0F, 812574632));
        }
    }
}
