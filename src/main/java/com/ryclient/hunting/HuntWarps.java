package com.ryclient.hunting;

import com.ryclient.core.Failsafes;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.hunting.Hunter.*;
import com.ryclient.npc.NpcFinder;
import com.ryclient.pathfinding.Routes;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Etherwarping between hunting spots and /warp hub when out of mana. */
public final class HuntWarps {
    private HuntWarps() {
    }

    public static String warpStats() {
        return Hunter.attemptedWarps + " attempted, " + Hunter.confirmedWarps + " landed, " + Hunter.failedWarps + " failed";
    }

    public static String forestWhisperStats() {
        long estimate = 100L * Hunter.bushes;
        long elapsed = (Hunter.running ? System.currentTimeMillis() : Hunter.stoppedAt) - Hunter.startedAt;
        String rate = elapsed >= 10000L ? String.format(Locale.ROOT, " | ~%,d/hr", estimate * 3600000L / elapsed) : "";
        return String.format(Locale.ROOT, "~%,d Forest Whispers (%d bushes)", estimate, Hunter.bushes) + rate;
    }

    public static HuntLandingMemory.Tips warpTips(Minecraft client, Vec3 origin, BlockPos goal, double range) {
        Hunter.landingMemory.scope(client.level, NpcFinder.area(client), range);
        return Hunter.landingMemory.tips(origin, goal, client.level.getGameTime());
    }

    public static void rememberWarp(Minecraft client, Vec3 origin, BlockPos landing, double range, boolean success) {
        Hunter.landingMemory.scope(client.level, NpcFinder.area(client), range);
        Hunter.landingMemory.record(origin, landing, success, client.level.getGameTime());
    }

    static void route(Minecraft var0, LocalPlayer var1) {
        ModConfig.Route var2 = Routes.HUNTING.current();
        if (var2 != null && !var2.steps.isEmpty()) {
            Hunter.routeAt = Hunter.routeAt % var2.steps.size();
            ModConfig.RouteStep var3 = var2.steps.get(Hunter.routeAt);
            if (var3.type.equals("warp") && Routes.Travel.canPauseForHarvest()) {
                LushlilacHunt.scan(var0, var1, true);
                if (!LushlilacHunt.inReach(var0, var1).isEmpty()) {
                    Routes.Travel.end(var0);
                    Hunter.go(Hunter.Phase.BREAK);
                    return;
                }
            }

            Routes.Travel.Result var4 = Routes.Travel.go(var0, var1, var3, Hunter.routeAt + 1, true);
            Hunter.status = Routes.Travel.status;
            if (var4 != Routes.Travel.Result.GOING) {
                if (var4 != Routes.Travel.Result.DONE || !var3.type.equals("warp")) {
                    Routes.Travel.end(var0);
                }

                if (var4 == Routes.Travel.Result.FAILED) {
                    Hunter.say(var0, ChatFormatting.YELLOW, Routes.Travel.status + " Skipping it.");
                }

                Hunter.routeAt = (Hunter.routeAt + 1) % var2.steps.size();
                Hunter.scanAt = -100;
                Hunter.go(Hunter.Phase.BREAK);
            }
        } else {
            Hunter.stop(var0, "The route is gone.");
        }
    }

    static void warp(Minecraft var0, LocalPlayer var1) {
        if (!HuntEther.inFlight()) {
            if (Hunter.cfg().mode == 1 && !LushlilacHunt.inReach(var0, var1).isEmpty()) {
                HuntEther.end(var0);
                Hunter.go(Hunter.Phase.BREAK);
                return;
            }

            if (Hunter.cfg().mode == 0 && Hunter.worm == null && MudwormHunt.pickLocalWorm(var0, var1)) {
                return;
            }
        }

        if (Hunter.cfg().mode == 0 && Hunter.worm != null && Hunter.worm.isRemoved()) {
            HuntEther.end(var0);
            Hunter.go(Hunter.Phase.FIND);
        } else {
            HuntEther.Result var2 = HuntEther.tick(var0, var1, etherSlot(var1), true);
            if (var2 == HuntEther.Result.GOING) {
                if (System.currentTimeMillis() - Hunter.targetAt <= Hunter.cfg().timeoutSec * 1000L) {
                    return;
                }

                var2 = HuntEther.Result.FAILED;
            }

            HuntEther.end(var0, var2 == HuntEther.Result.DONE && Hunter.cfg().mode == 0 && Hunter.worm != null);
            if (var2 == HuntEther.Result.NO_MANA) {
                Hunter.go(Hunter.Phase.FIND);
            } else if (var2 == HuntEther.Result.FAILED) {
                if (Hunter.goal != null) {
                    Hunter.skip.put(BlockPos.containing(Hunter.goal).asLong(), System.currentTimeMillis() + 10000L);
                }

                if (++Hunter.noWay >= 3) {
                    Hunter.noWay = 0;
                    Log.log("hunt", "stuck at %s: no route to anything 3 times Hunter.running", Log.p(var1.position()));
                    if (Hunter.cfg().rewarp != 0) {
                        Hunter.say(var0, ChatFormatting.YELLOW, "Stuck somewhere it can't warp out of: rewarping.");
                        Hunter.rewarpStep = 0;
                        Hunter.go(Hunter.Phase.REWARP);
                    } else {
                        Hunter.stop(var0, "Stuck somewhere it can't warp out of (turn on Rewarp in the Hunting tab to get out automatically).");
                    }
                } else {
                    Hunter.go(Hunter.Phase.FIND);
                }
            } else {
                Hunter.noWay = 0;
                Hunter.lastWarpAt = System.currentTimeMillis();
                if (Hunter.cfg().mode == 0) {
                    Hunter.go(Hunter.worm != null ? Hunter.Phase.CLICK : Hunter.Phase.FIND);
                } else {
                    Hunter.go(Hunter.Phase.BREAK);
                }
            }
        }
    }

    static void rewarp(Minecraft var0, LocalPlayer var1) {
        String var2 = Hunter.cfg().rewarp == 2 ? "torrhus" : "galatea";
        switch (Hunter.rewarpStep) {
            case 0:
                Hunter.status = "Out of mana: going to the hub";
                Failsafes.expectMove(15000L);
                var0.getConnection().sendCommand("warp hub");
                Hunter.hubFrom = var0.level;
                Hunter.hubTries = 1;
                Hunter.rewarpStep = 1;
                Hunter.ticks = 0;
                break;
            case 1:
                if (var0.level == Hunter.hubFrom) {
                    Hunter.status = "Out of mana: going to the hub";
                    if (Hunter.ticks >= 60 && Hunter.hubTries < 5) { // warp cooldown ate it: send it again
                        Failsafes.expectMove(15000L);
                        var0.getConnection().sendCommand("warp hub");
                        Hunter.hubTries++;
                        Hunter.ticks = 0;
                    } else if (Hunter.hubTries >= 5 && Hunter.ticks >= 60) {
                        Hunter.stop(var0, "/warp hub didn't move you.");
                    }
                    return;
                }
                if (Hunter.hubFrom != null) {
                    Hunter.hubFrom = null;
                    Hunter.ticks = 0;
                }
                Hunter.status = "Waiting at the hub";
                if (Hunter.ticks < 100) {
                    return;
                }

                Failsafes.expectMove(15000L);
                var0.getConnection().sendCommand("warp " + var2);
                Hunter.lastWarpAt = System.currentTimeMillis();
                Hunter.rewarpStep = 2;
                Hunter.ticks = 0;
                break;
            default:
                Hunter.status = "Warping back to " + var2;
                if (var0.level != Hunter.level) {
                    Hunter.level = var0.level;
                    Hunter.ticks = 0;
                }

                if (Hunter.ticks < 60) {
                    return;
                }

                if (Hunter.ticks > 600) {
                    Hunter.stop(var0, "the warp back didn't work.");
                    return;
                }

                Hunter.done.clear();
                Hunter.skip.clear();
                Hunter.idle = 0;
                Hunter.go(Hunter.Phase.FIND);
        }
    }

    public static int etherSlot(LocalPlayer var0) {
        int var1 = -1;

        for (int var2 = 0; var2 < 9; var2++) {
            String var3 = InventoryHelper.name(var0.getInventory().getItem(var2));
            if (var3.contains("Aspect of the Void")) {
                return var2;
            }

            if (var3.contains("Aspect of the End") && var1 < 0) {
                var1 = var2;
            }
        }

        return var1;
    }
}
