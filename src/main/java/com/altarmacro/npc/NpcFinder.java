package com.altarmacro.npc;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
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
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class NpcFinder {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hearth-npcs.json");
    private static final Map<String, String> WARPS = Map.ofEntries(
        Map.entry("Hub Island", "hub"),
        Map.entry("Crimson Isle", "isle"),
        Map.entry("Dwarven Mines", "mines"),
        Map.entry("Galatea", "galatea"),
        Map.entry("Deep Caverns", "deep"),
        Map.entry("Golemforge", "golem"),
        Map.entry("Jerry's Workshop", "jerry"),
        Map.entry("Mushroom Desert", "desert"),
        Map.entry("The Barn", "barn"),
        Map.entry("The Park", "park"),
        Map.entry("Critter Safari", "safari"),
        Map.entry("Lotus Atoll", "lotus"),
        Map.entry("Spider's Den", "spider"),
        Map.entry("The End", "end"),
        Map.entry("Backwater Bayou", "bayou"),
        Map.entry("Dungeon Hub", "dungeon_hub")
    );
    private static final double[] NEAR = new double[]{2.2, 3.5, 6.0};
    private static NpcWiki.Place to;
    private static NpcFinder.Phase phase;
    private static int ticks;
    private static int near;
    private static int warps;
    private static long since;
    private static Level level;
    private static Vec3 from;
    private static Vec3 last;
    private static String status = "";
    private static boolean etherTried;

    private NpcFinder() {
    }

    public static boolean running() {
        return to != null;
    }

    public static String status() {
        return status;
    }

    public static NpcWiki.Place target() {
        return to;
    }

    public static void load(boolean var0) {
        NpcWiki.load(FILE, var0);
    }

    public static String area(Minecraft var0) {
        if (var0.getConnection() == null) {
            return null;
        } else {
            for (PlayerInfo var2 : var0.getConnection().getListedOnlinePlayers()) {
                Component var3 = var2.getTabListDisplayName();
                String var4 = var3 == null ? null : ChatFormatting.stripFormatting(var3.getString());
                if (var4 != null) {
                    var4 = var4.trim();
                    if (var4.startsWith("Area: ") || var4.startsWith("Dungeon: ")) {
                        return var4.substring(var4.indexOf(58) + 1).trim();
                    }
                }
            }

            return null;
        }
    }

    private static Boolean here(Minecraft var0, NpcWiki.Place var1) {
        String var2 = area(var0);
        return var2 == null ? null : NpcWiki.sameIsland(var2, var1.island());
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        AltarMacroClient.openPage(Tabs.Tab.NPCS);
                        return 1;
                    }))
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.argument("npc", StringArgumentType.greedyString()).suggests((var0x, var1) -> {
                load(false);
                HashSet var2 = new HashSet();

                for (NpcWiki.Place var4 : NpcWiki.search(var1.getRemaining())) {
                    if (var2.size() < 30 && var2.add(var4.name())) {
                        var1.suggest(var4.name());
                    }
                }

                return var1.buildFuture();
            }).executes(var0x -> {
                find(Minecraft.getInstance(), StringArgumentType.getString(var0x, "npc"));
                return 1;
            }));
    }

    private static void find(Minecraft var0, String var1) {
        load(false);
        List<NpcWiki.Place> var2 = NpcWiki.search(var1);
        if (var2.isEmpty()) {
            say(
                var0,
                ChatFormatting.RED,
                NpcWiki.places().isEmpty()
                    ? (
                        NpcWiki.loading()
                            ? "still downloading the list from the wiki, try again in a few seconds."
                            : "couldn't get the list from the wiki: " + NpcWiki.error()
                    )
                    : "nothing on the wiki matches \"" + var1 + "\" (or it has no coordinates there)."
            );
        } else {
            NpcWiki.Place var3 = var2.get(0);
            if (var0.player != null) {
                for (NpcWiki.Place var5 : var2) {
                    if (var5.name().equals(var3.name())) {
                        boolean var6 = Boolean.TRUE.equals(here(var0, var5));
                        boolean var7 = Boolean.TRUE.equals(here(var0, var3));
                        if (var6 && !var7 || var6 && var0.player.position().distanceTo(pos(var5)) < var0.player.position().distanceTo(pos(var3))) {
                            var3 = var5;
                        }
                    }
                }
            }

            start(var0, var3);
        }
    }

    public static void start(Minecraft var0, NpcWiki.Place var1) {
        if (var0.player != null && var0.level != null) {
            if (!AltarMacroClient.config().moduleOn("NPCS")) {
                say(var0, ChatFormatting.RED, "its module is off (Modules page).");
            } else {
                AutomationController var2 = AutoFishClient.controller();
                if (!AltarMacroClient.anyRunning() && !Scheduler.running() && !Recorder.playing() && !Miner.keepFocus() && (var2 == null || !var2.isEnabled())) {
                    stop(var0, null);
                    GoTo.stop(var0, null);
                    LookAt.stop(var0, null);
                    Boolean var3 = here(var0, var1);
                    double var4 = var0.player.position().distanceTo(pos(var1));
                    String var6 = WARPS.get(var1.island());
                    boolean var7 = NpcWiki.sameIsland("The Farming Islands", var1.island()) && var4 > 150.0;
                    boolean var8 = !Boolean.TRUE.equals(var3) || var7;
                    if (var8 && (var6 == null || !AltarMacroClient.config().npcWarp)) {
                        if (var3 != null) {
                            say(
                                var0,
                                ChatFormatting.YELLOW,
                                var1.name()
                                    + " is in "
                                    + where(var1)
                                    + ". Go there first"
                                    + (var6 == null ? " (I don't warp there by myself)" : " or turn on Warp to the island")
                                    + ", then start again."
                            );
                            return;
                        }

                        var8 = false;
                    }

                    to = var1;
                    warps = 0;
                    near = 0;
                    etherTried = false;
                    go(var8 ? NpcFinder.Phase.WARP : NpcFinder.Phase.WALK, var8 ? "Warping to " + var1.island() : "Walking to " + var1.name());
                    begin(var0);
                    say(
                        var0,
                        ChatFormatting.AQUA,
                        String.format(
                            Locale.US,
                            "going to %s in %s (%.0f %.0f %.0f). Press any key while walking to cancel.",
                            var1.name(),
                            where(var1),
                            var1.x(),
                            var1.y(),
                            var1.z()
                        )
                    );
                } else {
                    say(var0, ChatFormatting.RED, "stop what's running first.");
                }
            }
        }
    }

    public static String where(NpcWiki.Place var0) {
        return var0.zone().isEmpty() ? var0.island() : (var0.zone().equals(var0.island()) ? var0.zone() : var0.zone() + ", " + var0.island());
    }

    private static Vec3 pos(NpcWiki.Place var0) {
        return new Vec3(var0.x(), var0.y(), var0.z());
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        AltarMacro.say(var0, var1, "NPC finder: " + var2);
    }

    public static void stop(Minecraft var0, String var1) {
        if (to != null) {
            if (phase == NpcFinder.Phase.ETHER && WarpTo.running()) {
                WarpTo.stop(var0, null);
            }
            to = null;
            level = null;
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                say(var0, ChatFormatting.GRAY, var1);
            }
        }
    }

    private static void go(NpcFinder.Phase var0, String var1) {
        phase = var0;
        status = var1;
        ticks = 0;
    }

    private static boolean etherOk(LocalPlayer p) {
        MacroConfig c = AltarMacroClient.config();
        return (c == null || c.npcQuestEther) && Hunter.etherSlot(p) >= 0 && p.position().distanceTo(pos(to)) > 12.0;
    }

    private static void begin(Minecraft var0) {
        Walker.stop();
        level = var0.level;
        last = null;
        since = System.currentTimeMillis();
    }

    public static void tick(Minecraft var0) {
        if (to != null) {
            LocalPlayer var1 = var0.player;
            if (var0.getConnection() == null) {
                stop(var0, null);
            } else if (var1 != null && var0.level != null) {
                ticks++;
                switch (phase) {
                    case WARP:
                        if (ticks != 1 && (var0.gui.screen() == null || warps != 0)) {
                            if (var0.level != level || var1.position().distanceTo(from) > 12.0) {
                                go(NpcFinder.Phase.LAND, "Arriving");
                            } else if (ticks > 160) {
                                if (warps >= 2) {
                                    stop(var0, "/warp " + WARPS.get(to.island()) + " didn't move you. Is it unlocked?");
                                } else {
                                    ticks = 0;
                                }
                            }
                        } else {
                            if (var0.gui.screen() != null) {
                                ticks = 0;
                                return;
                            }

                            level = var0.level;
                            from = var1.position();
                            warps++;
                            var0.getConnection().sendCommand("warp " + WARPS.get(to.island()));
                        }
                        break;
                    case LAND:
                        if (ticks < 40) {
                            return;
                        }

                        Boolean var5 = here(var0, to);
                        if (Boolean.FALSE.equals(var5) && ticks < 100) {
                            return;
                        }

                        begin(var0);
                        go(NpcFinder.Phase.WALK, "Walking to " + to.name());
                        break;
                    case WALK:
                        walk(var0, var1);
                        break;
                    case ETHER:
                        if (!WarpTo.running()) {
                            if (UserInput.last() > since + 400L && var1.position().distanceTo(pos(to)) > 12.0) {
                                stop(var0, "stopped, you took over.");
                            } else {
                                begin(var0);
                                go(NpcFinder.Phase.WALK, "Walking to " + to.name());
                            }
                        }
                        break;
                    case LOOK:
                        Vec3 var2 = pos(to).add(0.0, 1.6, 0.0);
                        float[] var3 = Rotator.anglesTo(var1.getEyePosition(), var2);
                        Rotator.lookAt(var3[0], var3[1]);
                        if (ticks > 5 && !Rotator.busy() || ticks > 60 || UserInput.last() > since + 400L) {
                            String var4 = to.name();
                            stop(var0, null);
                            say(var0, ChatFormatting.GREEN, "here's " + var4 + ".");
                        }
                }
            }
        }
    }

    private static void walk(Minecraft var0, LocalPlayer var1) {
        if (var0.level != level) {
            stop(var0, "you changed worlds.");
        } else if (UserInput.lastPress() > since + 400L) {
            stop(var0, "stopped, you took over.");
        } else if (var0.gui.screen() != null) {
            Walker.halt();
            last = null;
        } else {
            if (last != null && last.distanceTo(var1.position()) > 8.0) {
                Walker.stop();
            }

            if (!etherTried && etherOk(var1)) {
                etherTried = true;
                Walker.stop();
                net.minecraft.world.entity.Entity npc = NpcQuest.npcEntity(var0, to);
                WarpTo.start(var0, npc == null ? net.minecraft.core.BlockPos.containing(to.x(), to.y() - 1.0, to.z()) : null, npc);
                if (WarpTo.running()) {
                    since = System.currentTimeMillis();
                    go(NpcFinder.Phase.ETHER, "Etherwarping to " + to.name());
                    return;
                }
            }

            last = var1.position();
            Walker.Status var2 = Walker.walkTo(var0, var1, pos(to), NEAR[near], null);
            if (var2 == Walker.Status.ARRIVED) {
                Walker.stop();
                since = System.currentTimeMillis();
                go(NpcFinder.Phase.LOOK, "Looking at " + to.name());
            } else if (var2 == Walker.Status.FAILED) {
                Walker.stop();
                if (++near < NEAR.length) {
                    return;
                }

                stop(
                    var0,
                    String.format(
                        Locale.US,
                        "no way on foot from here, %.0f blocks to go. %s is at %.0f %.0f %.0f.",
                        var1.position().distanceTo(pos(to)),
                        to.name(),
                        to.x(),
                        to.y(),
                        to.z()
                    )
                );
            } else if (ticks > 12000) {
                stop(var0, "gave up after 10 minutes.");
            }
        }
    }

    public static void draw() {
        LocalPlayer var0 = Minecraft.getInstance().player;
        if (to != null && var0 != null && (phase == NpcFinder.Phase.WALK || phase == NpcFinder.Phase.LOOK)) {
            List var1 = Walker.waypoints(var0);

            for (int var2 = 1; var2 < var1.size(); var2++) {
                Gizmos.line(((Vec3)var1.get(var2 - 1)).add(0.0, 0.08, 0.0), ((Vec3)var1.get(var2)).add(0.0, 0.08, 0.0), Theme.accent(), 2.5F);
            }

            BlockPos var3 = BlockPos.containing(to.x(), to.y() + 0.01, to.z());
            Gizmos.cuboid(var3, GizmoStyle.strokeAndFill(-340971, 2.0F, 821742613));
        }
    }

    private static enum Phase {
        WARP,
        LAND,
        WALK,
        ETHER,
        LOOK;
    }
}
