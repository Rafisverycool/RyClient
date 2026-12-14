package com.ryclient.pathfinding.route;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.core.UserInput;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.RouteLength;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.aotv.AotvCommands;
import com.ryclient.pathfinding.aotv.AotvItem;
import com.ryclient.pathfinding.aotv.ClickPacer;
import com.ryclient.pathfinding.aotv.TeleportRay;
import com.ryclient.pathfinding.aotv.TeleportWatch;
import com.ryclient.rotation.Rotator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Mixed travel: follows the walking path, but each stretch goes by whatever {@link HybridPlan} worked out was
 * fastest before getting there: walking, an AOTV teleport down a straight run, or an etherwarp to a node further on.
 * A step that doesn't work is walked instead, and the rest is planned again from where you are.
 */
public final class HybridGo {
    private static BlockPos goalBlock;
    private static Vec3 goal;
    private static List<BlockPos> path;
    private static boolean partial;
    private static HybridPlan plan;
    private static int stepIdx;
    private static boolean walkInstead;
    private static boolean etherStarted;
    private static int stepTicks;
    private static int ticks;
    private static int replans;
    private static long startedAt;
    private static double predicted;
    private static final TeleportWatch watch = new TeleportWatch();
    private static final ClickPacer pacer = new ClickPacer();

    private HybridGo() {
    }

    public static boolean running() {
        return goal != null;
    }

    /** Seconds the first plan expected, for learning how good the guesses are. */
    public static double predictedSecs() {
        return predicted;
    }

    public static void start(Minecraft mc, BlockPos to) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        AotvCommands.stopOthers(mc);
        goalBlock = to;
        goal = Vec3.atBottomCenterOf(to);
        startedAt = System.currentTimeMillis();
        ticks = 0;
        replans = 0;
        predicted = 0.0;
        if (!replan(mc, p)) {
            return;
        }
        predicted = plan.secs;
        AltarMacro.say(mc, ChatFormatting.AQUA, String.format(Locale.US, "Mixed route to %d %d %d: %s (about %.1f s).",
            to.getX(), to.getY(), to.getZ(), counts(), plan.secs));
    }

    /** Plan for the current walking path from wherever you stand now. */
    static HybridPlan planFrom(Minecraft mc, LocalPlayer p, List<BlockPos> cells) {
        int aotv = AotvItem.slot(p);
        double aotvRange = aotv >= 0 && !AotvItem.lowMana() ? AotvItem.range(p, aotv) : 0.0;
        double etherRange = HuntWarps.etherSlot(p) >= 0 && !LobbySwap.lowMana() ? HuntEther.range() : 0.0;
        return HybridPlan.plan(mc.level, p, cells, 0, aotvRange, etherRange, EtherRay.eyeHeight(mc));
    }

    private static boolean replan(Minecraft mc, LocalPlayer p) {
        if (++replans > 12) {
            stop(mc, "Stopped: kept having to re-plan the route.");
            return false;
        }
        RouteLength.Route r = RouteLength.search(mc, p, goal);
        if (r == null) {
            stop(mc, "No path found. Is it reachable and in loaded chunks?");
            return false;
        }
        path = r.cells();
        partial = r.partial();
        long t = System.nanoTime();
        plan = planFrom(mc, p, path);
        stepIdx = 0;
        startStep();
        Log.log("hybrid", "plan (%d nodes, %.1f ms, ~%.1f s): %s", path.size(), (System.nanoTime() - t) / 1.0E6, plan.secs, plan.describe());
        com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "mixed plan from %s (%d nodes, ~%.1f s): %s", Log.p(p.blockPosition()), path.size(), plan.secs, plan.describe()));
        return true;
    }

    private static String counts() {
        int w = 0;
        int a = 0;
        int e = 0;
        for (HybridPlan.Step s : plan.steps) {
            switch (s.kind()) {
                case WALK -> w++;
                case AOTV -> a++;
                default -> e++;
            }
        }
        return w + " walk, " + a + " AOTV, " + e + " etherwarp";
    }

    public static void stop(Minecraft mc, String why) {
        if (!running()) {
            return;
        }
        com.ryclient.pathfinding.training.TravelReport.stopped(why);
        if (etherStarted) {
            HuntEther.end(mc);
            etherStarted = false;
        }
        goal = null;
        plan = null;
        watch.reset();
        Walker.stop();
        Rotator.settle();
        if (why != null) {
            AltarMacro.say(mc, ChatFormatting.GRAY, why);
        }
    }

    private static void startStep() {
        walkInstead = false;
        etherStarted = false;
        stepTicks = 0;
        watch.reset();
    }

    private static void nextStep() {
        stepIdx++;
        startStep();
    }

    public static void tick(Minecraft mc) {
        if (!running()) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            goal = null;
            Walker.stop();
            return;
        }
        if (UserInput.lastPress() > startedAt + 400L) {
            stop(mc, "Stopped: you took over.");
            return;
        }
        if (mc.gui.screen() != null) {
            Walker.halt();
            return;
        }
        if (++ticks > 12000) {
            stop(mc, "Gave up after 10 minutes.");
            return;
        }

        if (stepIdx >= plan.steps.size()) {
            if (plan.end < path.size() - 1 || partial) {
                replan(mc, p); // only planned part of the way: plan the next part from here
                return;
            }
            Walker.Status s = Walker.walkTo(mc, p, goal, 0.6, null);
            if (s == Walker.Status.ARRIVED) {
                double secs = (System.currentTimeMillis() - startedAt) / 1000.0;
                goal = null;
                Walker.stop();
                Rotator.settle();
                AltarMacro.say(mc, ChatFormatting.GREEN, String.format(Locale.US, "Arrived in %.1f s (mixed route).", secs));
            } else if (s == Walker.Status.FAILED) {
                stop(mc, "No path for the last bit.");
            }
            return;
        }

        HybridPlan.Step step = plan.steps.get(stepIdx);
        stepTicks++;
        if (step.kind() != HybridPlan.Kind.WALK && !walkInstead && NoAbilityZones.justBlocked()) {
            // "a mystical force in this room": no teleports here, plan the rest around it
            if (etherStarted) {
                HuntEther.end(mc);
                etherStarted = false;
            }
            Log.log("hybrid", "abilities blocked here, re-planning on foot");
            Walker.stop();
            replan(mc, p);
            return;
        }
        if (walkInstead || step.kind() == HybridPlan.Kind.WALK) {
            walkTo(mc, p, step);
        } else if (step.kind() == HybridPlan.Kind.AOTV) {
            aotv(mc, p, step);
        } else {
            ether(mc, p, step);
        }
    }

    private static void walkTo(Minecraft mc, LocalPlayer p, HybridPlan.Step step) {
        Vec3 node = HybridPlan.pos(path, step.to());
        boolean last = step.to() >= path.size() - 1;
        Walker.Status s = Walker.walkTo(mc, p, node, last ? 0.6 : 1.2, null);
        if (s == Walker.Status.ARRIVED) {
            nextStep();
        } else if (s == Walker.Status.FAILED || stepTicks > 1200) {
            Log.log("hybrid", "walk step to node %d failed, re-planning", step.to());
            Walker.stop();
            replan(mc, p);
        }
    }

    /** One AOTV teleport down the run; if it doesn't line up or doesn't happen, walk that stretch. */
    private static void aotv(Minecraft mc, LocalPlayer p, HybridPlan.Step step) {
        Walker.halt();
        if (watch.waiting()) {
            TeleportWatch.Result r = watch.tick(p);
            if (r == TeleportWatch.Result.DONE) {
                com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "aotv hop landed %s (planned node %s)", Log.p(p.blockPosition()), Log.p(path.get(step.to()))));
                Walker.stop();
                nextStep();
            } else if (r == TeleportWatch.Result.MISSED) {
                com.ryclient.pathfinding.training.TravelReport.aotvTrouble("teleport didn't happen (mixed route)");
                walkInstead = true;
            }
            return;
        }
        int slot = AotvItem.slot(p);
        Vec3 node = HybridPlan.pos(path, step.to());
        if (slot < 0 || stepTicks > 40 || !p.onGround()) {
            walkInstead = true;
            return;
        }
        if (!AotvItem.hold(p, slot)) {
            return;
        }
        Rotator.lookAt(Rotator.Aim.AOTV, step.yaw(), step.pitch());
        if (!Rotator.aimed(2.0F) || !pacer.ready()) {
            return;
        }
        Vec3 end = TeleportRay.end(mc.level, p, p.position(), TeleportRay.dir(p.getYRot(), p.getXRot()), AotvItem.range(p, slot));
        if (end == null || HybridPlan.flat(end, node) > 1.5 || end.y - node.y < -0.5 || end.y - node.y > 1.0 || !TeleportRay.groundUnder(mc.level, end, 2)) {
            walkInstead = true; // not lined up from where you actually stand
            return;
        }
        if (AotvItem.use(mc, p)) {
            pacer.clicked();
            watch.begin(p);
        }
    }

    /** Etherwarp onto the planned node; if it fails, that landing is skipped from now on and the stretch is walked. */
    private static void ether(Minecraft mc, LocalPlayer p, HybridPlan.Step step) {
        Walker.halt();
        BlockPos land = path.get(step.to()).below();
        if (!etherStarted) {
            HuntEther.begin(land);
            etherStarted = true;
        }
        HuntEther.Result r = HuntEther.tick(mc, p, HuntWarps.etherSlot(p));
        if (r == HuntEther.Result.GOING && stepTicks < 100) {
            return;
        }
        HuntEther.end(mc);
        etherStarted = false;
        if (r == HuntEther.Result.DONE) {
            Walker.stop();
            nextStep();
        } else {
            Log.log("hybrid", "etherwarp to %s: %s, walking that stretch", Log.p(land), r);
            com.ryclient.pathfinding.training.GotoRunLog.note("etherwarp to " + Log.p(land) + " " + r + ", walking that stretch");
            EtherRay.dead(land);
            walkInstead = true;
        }
    }
}
