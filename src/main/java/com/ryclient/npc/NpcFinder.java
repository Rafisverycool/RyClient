package com.ryclient.npc;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.UserInput;
import com.ryclient.core.data.Sheet;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.gui.Tabs;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.mining.Miner;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.PathSmoother;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.recorder.Recorder;
import com.ryclient.rotation.Rotator;
import com.ryclient.scheduler.Scheduler;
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
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ryclient-npcs.json");
    private static final Map<String, String> WARPS = com.ryclient.core.data.Sheet.map("npc_warps");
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
                        RyClient.openPage(Tabs.Tab.NPCS);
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
            if (!RyClient.config().moduleOn("NPCS")) {
                say(var0, ChatFormatting.RED, "its module is off (Modules page).");
            } else {
                AutomationController var2 = AutoFishClient.controller();
                if (!RyClient.anyRunning() && !Scheduler.running() && !Recorder.playing() && !Miner.keepFocus() && (var2 == null || !var2.isEnabled())) {
                    stop(var0, null);
                    GoTo.stop(var0, null);
                    LookAt.stop(var0, null);
                    Boolean var3 = here(var0, var1);
                    double var4 = var0.player.position().distanceTo(pos(var1));
                    String var6 = WARPS.get(var1.island());
                    boolean var7 = NpcWiki.sameIsland("The Farming Islands", var1.island()) && var4 > 150.0;
                    boolean var8 = !Boolean.TRUE.equals(var3) || var7;
                    if (var8 && (var6 == null || !RyClient.config().npcWarp)) {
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
            if (phase == NpcFinder.Phase.PORTAL) {
                var0.options.keyUp.setDown(false);
            }
            notVisited = false;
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
        MacroConfig c = RyClient.config();
        return (c == null || c.npcQuestEther) && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.NPC, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER) && HuntWarps.etherSlot(p) >= 0 && p.position().distanceTo(pos(to)) > 12.0
            // indoors (them or you under a roof): walk, etherwarping just hits the ceiling
            && !com.ryclient.pathfinding.AotvTravel.roofedAt(p.level(), p.blockPosition())
            && !com.ryclient.pathfinding.AotvTravel.roofedAt(p.level(), BlockPos.containing(to.x(), to.y(), to.z()));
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
                                if (warps >= 1 && notVisited) {
                                    startPortal(var0, var1);
                                } else if (warps >= 2) {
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
                    case PORTAL:
                        portal(var0, var1);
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
        } else if (userMoving(var0)) {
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
            Walker.Status var2 = com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.NPC, var0, var1, goal(var0), NEAR[near], null);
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

    // ------------------------------------------------------------------ not visited yet: walk through the Hub's pad

    private static boolean notVisited;
    private static Vec3 portalGoal;
    private static boolean portalSeen;

    /** "You need to have visited this island at least once before fast traveling to it!" */
    public static void onChat(String raw) {
        if (to != null && phase == Phase.WARP && raw.contains("You need to have visited this island")) {
            notVisited = true;
            ticks = 150; // decide right away
        }
    }

    /** A movement key really held down by you (not alt-tab, not keys the macro presses). */
    private static boolean userMoving(Minecraft mc) {
        if (mc.gui.screen() != null || !mc.isWindowActive()) {
            return false;
        }
        for (net.minecraft.client.KeyMapping k : new net.minecraft.client.KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump}) {
            com.mojang.blaze3d.platform.InputConstants.Key key = ((com.ryclient.mixin.KeyMappingAccessor) k).ryclient$getKey();
            if (key != null && key.getValue() >= 32
                && com.mojang.blaze3d.platform.InputConstants.isKeyDown(key.getValue()) && UserInput.lastPress() > since + 400L) {
                return true;
            }
        }
        return false;
    }

    private static void startPortal(Minecraft mc, LocalPlayer p) {
        notVisited = false;
        String area = String.valueOf(area(mc)).toLowerCase(Locale.ROOT);
        if (!area.contains("hub")) {
            stop(mc, "you haven't been to " + to.island() + " yet and I only know the way from the Hub: /warp hub, then start again.");
            return;
        }
        portalGoal = null;
        portalSeen = false;
        begin(mc);
        go(Phase.PORTAL, "Walking to the " + to.island() + " pad");
        say(mc, ChatFormatting.YELLOW, "you haven't been to " + to.island() + " yet: walking to its pad in the Hub.");
    }

    /**
     * Look for the pad's sign (an armour stand named like the island) and the slime / portal blocks under it; walk onto
     * them. Not in sight yet: head the way the island lies. Done when the world changes.
     */
    private static void portal(Minecraft mc, LocalPlayer p) {
        if (mc.level != level) {
            mc.options.keyUp.setDown(false);
            go(Phase.LAND, "Arriving");
            return;
        }
        if (userMoving(mc)) {
            stop(mc, "stopped, you took over.");
            return;
        }
        if (ticks > 20 * 120) {
            stop(mc, "couldn't find the " + to.island() + " pad in 2 minutes. Walk into it once yourself, then /warp works.");
            return;
        }
        if (ticks % 20 == 1) {
            Vec3 found = findPad(mc, p);
            if (found != null) {
                if (portalGoal == null || portalGoal.distanceTo(found) > 1.5) {
                    Walker.stop();
                }
                portalGoal = found;
                portalSeen = true;
                status = "Walking onto the " + to.island() + " pad";
            } else if (!portalSeen) {
                // head toward where the island lies, 40 blocks at a time
                Vec3 d = new Vec3(to.x() - p.getX(), 0, to.z() - p.getZ());
                if (d.length() > 1) {
                    Vec3 g = p.position().add(d.normalize().scale(Math.min(40.0, d.length())));
                    if (portalGoal == null || portalGoal.distanceTo(p.position()) < 4.0) {
                        portalGoal = g;
                        Walker.stop();
                    }
                }
            }
        }
        if (portalGoal == null) {
            return;
        }
        // close to the pad: no pathing, just face it and walk in
        if (portalSeen && p.position().distanceTo(portalGoal) < 4.0) {
            Walker.stop();
            float[] an = Rotator.anglesTo(p.getEyePosition(), portalGoal);
            Rotator.lookAt(an[0], 10.0F);
            mc.options.keyUp.setDown(true);
            return;
        }
        Walker.Status s = com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.NPC, mc, p, portalGoal, portalSeen ? 0.4 : 3.0, null);
        if (s == Walker.Status.FAILED) {
            Walker.stop();
            portalGoal = null;
        }
    }

    /** The pad for the target island: blocks under / near a floating name that matches it. */
    private static Vec3 findPad(Minecraft mc, LocalPlayer p) {
        String want = to.island().toLowerCase(Locale.ROOT).replaceFirst("^the ", "");
        net.minecraft.world.entity.Entity label = null;
        double best = Double.MAX_VALUE;
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof net.minecraft.world.entity.decoration.ArmorStand) || !e.hasCustomName()) {
                continue;
            }
            String n = e.getCustomName().getString().replaceAll("\u00a7.", "").toLowerCase(Locale.ROOT);
            if (n.contains(want) && e.distanceTo(p) < best) {
                best = e.distanceTo(p);
                label = e;
            }
        }
        if (label == null) {
            return null;
        }
        BlockPos c = label.blockPosition();
        BlockPos bestB = null;
        double bd = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -6; x <= 6; x++) {
            for (int y = -8; y <= 2; y++) {
                for (int z = -6; z <= 6; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    net.minecraft.world.level.block.Block b = mc.level.getBlockState(m).getBlock();
                    boolean pad = b == net.minecraft.world.level.block.Blocks.SLIME_BLOCK || b == net.minecraft.world.level.block.Blocks.NETHER_PORTAL
                        || b == net.minecraft.world.level.block.Blocks.END_PORTAL || b == net.minecraft.world.level.block.Blocks.END_GATEWAY;
                    if (pad && m.distSqr(c) < bd) {
                        bd = m.distSqr(c);
                        bestB = m.immutable();
                    }
                }
            }
        }
        if (bestB == null) {
            return new Vec3(label.getX(), label.getY() - 2, label.getZ());
        }
        boolean slime = mc.level.getBlockState(bestB).getBlock() == net.minecraft.world.level.block.Blocks.SLIME_BLOCK;
        return Vec3.atBottomCenterOf(slime ? bestB.above() : bestB);
    }

    /** Where to walk: the NPC itself once it's loaded (the wiki's spot can be off by a floor), else the wiki's spot. */
    private static Vec3 goal(Minecraft mc) {
        net.minecraft.world.entity.Entity e = NpcQuest.npcEntity(mc, to);
        if (e != null && e.distanceTo(mc.player) < 48.0) {
            Vec3 g = e.position();
            if (goalLogged == null || goalLogged.distanceTo(g) > 2.0) {
                goalLogged = g;
                com.ryclient.core.Log.log("npc", "%s is really at %s (wiki says %.0f %.0f %.0f)", to.name(), com.ryclient.core.Log.p(g), to.x(), to.y(), to.z());
            }
            return g;
        }
        return pos(to);
    }

    private static Vec3 goalLogged;

    public static void draw() {
        LocalPlayer var0 = Minecraft.getInstance().player;
        if (to != null && var0 != null && (phase == NpcFinder.Phase.WALK || phase == NpcFinder.Phase.LOOK)) {
            List var1 = PathSmoother.waypoints(var0);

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
        LOOK,
        PORTAL;
    }
}
