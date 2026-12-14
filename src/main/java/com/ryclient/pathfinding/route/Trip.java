package com.ryclient.pathfinding.route;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.pathfinding.aotv.AirGo;
import com.ryclient.pathfinding.aotv.AotvCommands;
import com.ryclient.pathfinding.aotv.AotvGo;
import com.ryclient.pathfinding.training.GotoMemory;
import com.ryclient.pathfinding.training.TravelReport;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * /h goto (auto): tries every way of getting there, fastest guess first (TripPlanner). When one stops short it
 * carries on from wherever you ended up with the next one, until something makes it or nothing is left. Trips that
 * make it teach GotoMemory how fast that way really is.
 */
public final class Trip {
    private static BlockPos goalBlock;
    private static List<TripPlanner.Option> queue;
    private static TripPlanner.Option current;
    private static Vec3 attemptFrom;
    private static long attemptAt;
    private static String plan = "";
    private static final StringBuilder history = new StringBuilder();

    private Trip() {
    }

    public static boolean running() {
        return goalBlock != null;
    }

    /** "mixed ~6.2s, ether ~7.0s, walk ~25.0s": the order the last trip tried things in. */
    public static String plan() {
        return plan;
    }

    /** "mixed failed > walk ok": what the last trip did. */
    public static String history() {
        return history.toString();
    }

    public static void start(Minecraft mc, BlockPos to) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        stop(mc, null);
        AotvCommands.stopOthers(mc);
        AirGo.lastChoice = "";
        queue = TripPlanner.options(mc, p, to);
        goalBlock = to;
        history.setLength(0);
        plan = queue.stream().map(Object::toString).collect(Collectors.joining(", "));
        String air = AirGo.lastChoice.isEmpty() ? "" : " [air: " + AirGo.lastChoice + "]";
        Log.log("trip", "to %s, fastest first: %s%s", Log.p(to), plan, air);
        if (queue.isEmpty()) {
            goalBlock = null;
            AltarMacro.say(mc, ChatFormatting.RED, "No way to get there: no walking route and no AOTV/etherwarp to try.");
            TravelReport.stopped("No path: no way to get there.");
            return;
        }
        AltarMacro.say(mc, ChatFormatting.GRAY, "Route options, fastest first: " + plan + air);
        com.ryclient.pathfinding.training.GotoRunLog.note("options, fastest first: " + plan + air);
        next(mc, p);
    }

    public static void stop(Minecraft mc, String why) {
        if (!running()) {
            return;
        }
        goalBlock = null;
        queue = null;
        GoTo.stop(mc, null);
        AotvGo.stop(mc, null);
        AirGo.stop(mc, null);
        HybridGo.stop(mc, null);
        WarpTo.stop(mc, null);
        if (why != null) {
            AltarMacro.say(mc, ChatFormatting.GRAY, why);
        }
    }

    private static void next(Minecraft mc, LocalPlayer p) {
        if (queue.isEmpty()) {
            String tried = history.toString();
            goalBlock = null;
            TravelReport.stopped("No path: tried everything (" + tried + ")");
            AltarMacro.say(mc, ChatFormatting.RED, "Couldn't get there any way (" + tried + ").");
            return;
        }
        current = queue.remove(0);
        attemptFrom = p.position();
        attemptAt = System.currentTimeMillis();
        TravelReport.lastStop = null;
        Log.log("trip", "trying %s from %s", current, Log.p(p.blockPosition()));
        com.ryclient.pathfinding.training.GotoRunLog.note("trying " + current + " from " + Log.p(p.blockPosition()));
        switch (current.way()) {
            case AIR -> AirGo.start(mc, goalBlock);
            case ETHER -> WarpTo.start(mc, goalBlock.below(), null);
            case MIXED -> HybridGo.start(mc, goalBlock);
            default -> GoTo.travel(mc, goalBlock, "walk");
        }
    }

    static boolean moving() {
        return GoTo.running() || AotvGo.running() || AirGo.running() || WarpTo.running() || HybridGo.running();
    }

    public static void tick(Minecraft mc) {
        if (!running()) {
            return;
        }
        if (moving()) {
            // "a mystical force in this room": a full etherwarp or flight can't work from here, move on
            if (NoAbilityZones.justBlocked() && (current.way() == TripPlanner.Way.ETHER && WarpTo.running() || current.way() == TripPlanner.Way.AIR && AirGo.running())) {
                WarpTo.stop(mc, "abilities are blocked here");
                AirGo.stop(mc, "abilities are blocked here");
            }
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            goalBlock = null;
            return;
        }
        Vec3 goal = Vec3.atBottomCenterOf(goalBlock);
        double left = p.position().distanceTo(goal);
        double secs = (System.currentTimeMillis() - attemptAt) / 1000.0;
        String why = TravelReport.lastStop;
        if (why != null && why.contains("took over")) {
            history.append(history.length() > 0 ? " > " : "").append(current.way().key).append(" (you took over)");
            goalBlock = null;
            return;
        }
        if (left < 2.5) {
            history.append(history.length() > 0 ? " > " : "").append(current.way().key).append(" ok");
            GotoMemory.ranTrip(current.way().key, attemptFrom.distanceTo(goal), secs);
            if (current.way() == TripPlanner.Way.MIXED && HybridGo.predictedSecs() > 0.0) {
                GotoMemory.ranTrip("mixed-fix", secs, HybridGo.predictedSecs()); // actual / guessed time
            }
            Log.log("trip", "%s made it in %.1f s", current.way().key, secs);
            com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "%s made it in %.1f s", current.way().key, secs));
            goalBlock = null;
            return;
        }
        history.append(history.length() > 0 ? " > " : "").append(current.way().key).append(" failed");
        GotoMemory.failedTrip(current.way().key, attemptFrom.distanceTo(goal) - left, secs);
        Log.log("trip", "%s stopped %.1f blocks short after %.1f s (%s)", current.way().key, left, secs, why);
        com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "%s stopped %.1f blocks short after %.1f s (%s)", current.way().key, left, secs, why));
        if (!queue.isEmpty()) {
            AltarMacro.say(mc, ChatFormatting.GRAY, String.format(Locale.US, "%s didn't make it: trying %s.", current.way().key, queue.get(0).way().key));
        }
        next(mc, p);
    }
}
