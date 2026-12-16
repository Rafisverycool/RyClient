package com.ryclient.farming;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.rotation.Rotator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.phys.Vec3;

/**
 * Pest destroyer: while farming, watches the tab list's pest count; at your limit it pauses farming, teleports to each
 * infested plot (/plottp), travels to every pest with RyClient's own pathfinding (walk, AOTV or air, whatever GoTo
 * picks), tracks it with the humanized rotator and holds right click with a vacuum until it dies. Then /warp garden
 * and back to farming.
 *
 * Same idea as aether's pest destroyer (github.com/mizly/aether, by mizly): pests are bats / silverfish, the tab list
 * says how many are alive and on which plots, and a vacuum reaches about 7 blocks. Movement and aiming are RyClient's.
 */
public final class PestDestroyer {
    private PestDestroyer() {
    }

    private static final Pattern ALIVE = Pattern.compile("(?i)(?:Pests|Alive):?\\s*\\(?(\\d+)\\)?");
    private static final Pattern PLOTS = Pattern.compile("(?i)Plots?:\\s*(.+)");
    private static final double VACUUM_RANGE = 6.5;

    enum Phase { IDLE, PLOT_TP, SEARCH, TRAVEL, KILL, HOME }

    private static Phase phase = Phase.IDLE;
    private static int ticks;
    private static int tabTick;
    private static int alive;
    private static final ArrayDeque<String> plots = new ArrayDeque<>();
    private static Entity target;
    private static final Set<Integer> given = new HashSet<>();
    private static int killed;
    private static String status = "Off";
    private static boolean usingHeld;
    private static int searchTurns;

    static ModConfig.Farming cfg() {
        return ModConfig.get().farm;
    }

    public static boolean running() {
        return phase != Phase.IDLE;
    }

    public static String status() {
        return status;
    }

    public static int alive() {
        return alive;
    }

    public static int killed() {
        return killed;
    }

    /** Called from the client tick. Watches pests while farming and runs a clean-up when there are enough. */
    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.getConnection() == null) {
            return;
        }
        if (++tabTick >= 20) {
            tabTick = 0;
            readTab(mc);
        }
        if (phase == Phase.IDLE) {
            if (cfg().pests && Farmer.running() && !Farmer.paused() && alive >= Math.max(1, cfg().pestsAt) && !plots.isEmpty()) {
                begin(mc);
            }
            return;
        }
        if (!Farmer.running()) {
            stop(mc, null);
            return;
        }
        if (mc.gui.screen() != null) {
            vacuum(mc, false);
            return;
        }
        ticks++;
        switch (phase) {
            case PLOT_TP -> plotTp(mc);
            case SEARCH -> search(mc, p);
            case TRAVEL -> travel(mc, p);
            case KILL -> kill(mc, p);
            case HOME -> home(mc);
            default -> {
            }
        }
    }

    private static void begin(Minecraft mc) {
        Farmer.pause(mc, "pests");
        killed = 0;
        given.clear();
        say(mc, ChatFormatting.YELLOW, alive + " pests on plot" + (plots.size() == 1 ? " " : "s ") + String.join(", ", plots) + ". Cleaning up.");
        go(Phase.PLOT_TP);
    }

    public static void stop(Minecraft mc, String why) {
        if (phase == Phase.IDLE) {
            return;
        }
        vacuum(mc, false);
        GoTo.stop(mc, null);
        com.ryclient.pathfinding.fly.FlyGo.stop(mc);
        Rotator.release();
        target = null;
        plots.clear();
        phase = Phase.IDLE;
        status = "Off";
        if (why != null) {
            say(mc, ChatFormatting.GRAY, why);
        }
    }

    private static void go(Phase next) {
        phase = next;
        ticks = 0;
    }

    // ---- tab list ------------------------------------------------------------------------------------------------

    private static void readTab(Minecraft mc) {
        int found = -1;
        List<String> plotList = null;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            Component name = info.getTabListDisplayName();
            if (name == null) {
                continue;
            }
            String line = ChatFormatting.stripFormatting(name.getString()).trim();
            Matcher m = ALIVE.matcher(line);
            if (found < 0 && (line.startsWith("Alive") || line.startsWith("Pests")) && m.find()) {
                found = Integer.parseInt(m.group(1));
            }
            m = PLOTS.matcher(line);
            if (line.startsWith("Plot") && m.find()) {
                plotList = new ArrayList<>();
                for (String s : m.group(1).split("[,\\s]+")) {
                    if (!s.isBlank() && s.matches("[A-Za-z0-9]+")) {
                        plotList.add(s.trim());
                    }
                }
            }
        }
        alive = Math.max(0, found);
        if (phase == Phase.IDLE && plotList != null) {
            plots.clear();
            plots.addAll(plotList);
        }
    }

    // ---- phases --------------------------------------------------------------------------------------------------

    private static void plotTp(Minecraft mc) {
        if (ticks == 1) {
            String plot = plots.peekFirst();
            if (plot == null) {
                go(Phase.HOME);
                return;
            }
            status = "Teleporting to plot " + plot;
            mc.getConnection().sendCommand("plottp " + plot);
        } else if (ticks > 40) {
            searchTurns = 0;
            go(Phase.SEARCH);
        }
    }

    private static void search(Minecraft mc, LocalPlayer p) {
        target = closestPest(mc, p);
        if (target != null) {
            go(Phase.TRAVEL);
            return;
        }
        status = "Looking for pests";
        // nothing loaded near: look around a little, then move on to the next plot
        if (ticks % 30 == 1 && searchTurns < 4) {
            Rotator.lookAt(p.getYRot() + 90f, 10f);
            searchTurns++;
        }
        if (ticks > 140) {
            plots.pollFirst();
            go(plots.isEmpty() ? Phase.HOME : Phase.PLOT_TP);
        }
    }

    private static void travel(Minecraft mc, LocalPlayer p) {
        if (!alive(target)) {
            go(Phase.SEARCH);
            return;
        }
        double d = p.getEyePosition().distanceTo(target.position());
        status = String.format(Locale.ROOT, "Going to %s (%.0f blocks)", pestName(target), d);
        if (d <= VACUUM_RANGE) {
            GoTo.stop(mc, null);
            com.ryclient.pathfinding.fly.FlyGo.stop(mc);
            go(Phase.KILL);
            return;
        }
        // Garden: fly straight to it (pests are in the air); follow it as it moves
        if (com.ryclient.pathfinding.fly.FlyGo.allowed(mc) && p.getAbilities().mayfly) {
            Vec3 aimAt = target.position().add(0, 0.5, 0);
            if (!com.ryclient.pathfinding.fly.FlyGo.running()) {
                GoTo.stop(mc, null);
                com.ryclient.pathfinding.fly.FlyGo.start(mc, aimAt, VACUUM_RANGE - 1.5);
            } else {
                com.ryclient.pathfinding.fly.FlyGo.retarget(mc, aimAt);
            }
        } else if (!GoTo.running() || ticks % 60 == 1) {
            // (re)start the walk every few seconds: pests move
            BlockPos to = BlockPos.containing(target.position().add(0, -1, 0));
            GoTo.travel(mc, to, "auto");
        }
        if (ticks > 20 * 45) {
            given.add(target.getId());
            target = null;
            go(Phase.SEARCH);
        }
    }

    private static void kill(Minecraft mc, LocalPlayer p) {
        if (!alive(target)) {
            vacuum(mc, false);
            killed++;
            target = null;
            go(Phase.SEARCH);
            return;
        }
        double d = p.getEyePosition().distanceTo(target.position());
        if (d > VACUUM_RANGE + 2.5) {
            vacuum(mc, false);
            go(Phase.TRAVEL);
            return;
        }
        status = "Vacuuming " + pestName(target);
        int slot = vacuumSlot(p);
        if (slot < 0) {
            Farmer.stop(mc, null);
            stop(mc, "no vacuum in your hotbar, stopped.");
            return;
        }
        if (p.getInventory().getSelectedSlot() != slot) {
            PlayerActions.selectSlot(p, slot);
            return;
        }
        Rotator.track(target);
        // hold right click once the aim is on it
        vacuum(mc, Rotator.near(12f));
        if (ticks > 20 * 30) {
            given.add(target.getId());
            vacuum(mc, false);
            target = null;
            go(Phase.SEARCH);
        }
    }

    private static void home(Minecraft mc) {
        if (ticks == 1) {
            vacuum(mc, false);
            Rotator.release();
            status = "Back to the farm";
            mc.getConnection().sendCommand("warp garden");
        } else if (ticks > 50) {
            say(mc, ChatFormatting.GREEN, "pests cleared (" + killed + "). Back to farming.");
            phase = Phase.IDLE;
            status = "Off";
            Farmer.resume(mc);
        }
    }

    // ---- helpers -------------------------------------------------------------------------------------------------

    private static boolean alive(Entity e) {
        return e != null && !e.isRemoved() && e.isAlive();
    }

    private static Entity closestPest(Minecraft mc, LocalPlayer p) {
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Bat || e instanceof Silverfish) || !alive(e) || given.contains(e.getId())) {
                continue;
            }
            double d = e.distanceToSqr(p);
            if (d < 120 * 120 && d < bestD) {
                best = e;
                bestD = d;
            }
        }
        return best;
    }

    private static String pestName(Entity e) {
        return e instanceof Bat ? "pest (bat)" : "pest";
    }

    static int vacuumSlot(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            if (InventoryHelper.name(p.getInventory().getItem(i)).toLowerCase(Locale.ROOT).contains("vacuum")) {
                return i;
            }
        }
        return -1;
    }

    private static void vacuum(Minecraft mc, boolean on) {
        if (on != usingHeld) {
            mc.options.keyUse.setDown(on);
            usingHeld = on;
        }
    }

    static void say(Minecraft mc, ChatFormatting color, String msg) {
        AltarMacro.say(mc, color, "Pests: " + msg);
    }

    /** Pest spot for the status line, e.g. in the HUD. */
    public static Vec3 targetPos() {
        return target == null ? null : target.position();
    }
}
