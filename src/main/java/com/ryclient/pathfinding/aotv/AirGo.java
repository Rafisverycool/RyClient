package com.ryclient.pathfinding.aotv;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.core.UserInput;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Experimental air pathfinder. Teleports straight up to a cruising height over everything on the way, hops toward
 * the target with the AOTV (aiming a little up to make up for falling), dives along the straight line once nothing
 * is in the way, then walks the last few blocks.
 */
public final class AirGo {
    enum Phase { EXIT, RISE, CRUISE, DESCEND, DIVE, ETHER, WALK }

    /** Blocks of air kept between you and the terrain while flying, everywhere except the last two hops. */
    static final double TERRAIN_GAP = 5.0;

    /** Etherwarp the last stretch once the target is this close (and in etherwarp range and sight). */
    static final double ETHER_FINISH = 60.0; // start the finishing etherwarp as soon as it's in etherwarp range

    private static BlockPos targetBlock;
    private static Vec3 target;
    private static Phase phase;
    private static double cruiseY;
    private static long startedAt;
    private static int ticks;
    private static int cool;
    private static int hops;
    private static int raises;
    private static int etherT;
    private static boolean etherTried;
    private static final TeleportWatch watch = new TeleportWatch();
    private static final ClickPacer pacer = new ClickPacer();
    /** Last cruise hop worked out, reused for a couple of ticks: the search is the costly part of flying. */
    private static float[] cachedHop;
    /** Open-sky spot to walk to first when you start under a roof (null when you don't need one). */
    private static Vec3 exitSpot;
    private static int exitT;
    /** Direction of the hop before this one: new hops stay close to it, so the flight holds a line instead of zigzagging. */
    private static float[] lastHop;
    /** This flight's "straight up": a hand never lands on exactly -90, and keeps roughly the same slight lean all flight. */
    private static float upPitch = -89.0F;
    private static int cachedHopAt = -99;
    private static Vec3 cachedHopFrom;
    /** The flight check worthFlying just did, reused by start so it isn't worked out twice. */
    private static FlightCheck.Plan lastPlan;
    private static BlockPos lastPlanFor;
    /** Where each click still on its way should land, oldest first (at most 2, so it never clicks blind). */
    /** The climb direction held while rising: {yaw, pitch}. */
    private static float[] riseAim;
    private static Vec3 riseFrom;
    private static final java.util.ArrayDeque<Vec3[]> inFlight = new java.util.ArrayDeque<>(); // {from, expected}
    /** Etherwarp finish attempts this flight (each try after a fresh hop landing). */
    private static int etherTries;
    private static double etherStartY;
    private static double etherLastY;

    private AirGo() {
    }

    public static boolean running() {
        return target != null;
    }

    static BlockPos targetBlock() {
        return targetBlock;
    }

    static double cruiseY() {
        return cruiseY;
    }

    static Phase phase() {
        return phase;
    }

    /**
     * Whether /h goto should fly: an AOTV/AOTE in the hotbar, mana, the target 16+ blocks away, a wide open lane to
     * fly in (hub, big Mines caverns; not tunnels), and the flight no longer than 2.5x the walking route. Flying wins
     * those ties because it's quicker and it's what a player with an AOTV does anyway.
     */
    public static boolean worthFlying(Minecraft mc, BlockPos to) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || p.isInWater() || p.isInLava() || AotvItem.lowMana() || AotvItem.slot(p) < 0) {
            return false;
        }
        Vec3 pos = p.position();
        Vec3 goal = Vec3.atBottomCenterOf(to);
        int min = com.ryclient.fish.config.ModConfig.get().rotation.airMinBlocks;
        if (pos.distanceTo(goal) < min) {
            lastChoice = "under " + min + " blocks, not worth flying";
            return false;
        }
        if (com.ryclient.pathfinding.training.GotoMemory.noFly(pos, goal)) {
            lastChoice = "learned: flying kept failing around here";
            return false;
        }
        int s = AotvItem.slot(p);
        double r = AotvItem.range(p, s);
        float toward = Rotator.anglesTo(pos, goal)[0];
        // no roof check here: the climb tilts away from anything close overhead, and roofs are handled mid-flight
        if (TeleportRay.reachLoose(mc.level, pos, TeleportRay.dir(0.0F, -90.0F), r) < 2.0 && tiltAway(mc, p, pos, goal, r) == null) {
            lastChoice = "boxed in: no way up from here";
            return false;
        }
        // the flight check below takes ~75 ms (up to a second) on the game thread: if it just said there's no
        // airspace between these two areas, don't redo it for a minute
        long key = noAirKey(pos, goal);
        Long until = NO_AIR.get(key);
        if (until != null && until > System.currentTimeMillis()) {
            lastChoice = "no airspace here a moment ago (not checking again for a bit)";
            return false;
        }
        // no open lane low down just means flying higher: the flight check below tries heights up to the sky
        double lane = AirPlan.openLane(mc.level, pos, goal);
        double startY = Double.isNaN(lane) ? AirPlan.cruiseHeight(mc.level, pos, goal) : lane + TERRAIN_GAP;
        // check the whole flight up front: climb, cruise corridor with room around you, way down
        FlightCheck.Plan plan = FlightCheck.plan(mc.level, pos, goal, startY, com.ryclient.pathfinding.training.GotoMemory.airExtraHeight(pos, goal));
        lastPlan = plan;
        lastPlanFor = to;
        if (!plan.ok()) {
            if (NO_AIR.size() > 256) {
                NO_AIR.clear();
            }
            NO_AIR.put(key, System.currentTimeMillis() + 60000L);
            lastChoice = plan.describe();
            Log.log("goto", "air: %s", lastChoice);
            return false;
        }
        double fly = plan.length();
        double walk = com.ryclient.pathfinding.RouteLength.walking(mc, p, goal);
        lastChoice = String.format(Locale.US, "%s; flying %.0f blocks vs walking %s", plan.describe(), fly,
            Double.isInfinite(walk) ? "(no route)" : String.format(Locale.US, "%.0f blocks", walk));
        Log.log("goto", "air or ground: %s", lastChoice);
        boolean yes = fly <= walk * 2.5;
        if (yes) {
            // flying it is: start planning the smooth curve now, before takeoff, so it's ready when you need it
            planCurve(mc.level, pos, goal);
        }
        return yes;
    }

    /** Start area (16-block cells) + target area (8-block cells) -> until when flying there is known not to fit. */
    private static final java.util.Map<Long, Long> NO_AIR = new java.util.HashMap<>();

    private static long noAirKey(Vec3 from, Vec3 to) {
        long a = ((long) Math.floorDiv((int) Math.floor(from.x), 16) & 0xFFFL) << 36 | ((long) Math.floorDiv((int) Math.floor(from.z), 16) & 0xFFFL) << 24;
        long b = ((long) Math.floorDiv((int) Math.floor(to.x), 8) & 0xFFFL) << 12 | ((long) Math.floorDiv((int) Math.floor(to.z), 8) & 0xFFFL);
        return a | b;
    }

    /** Why the last {@link #worthFlying} call decided what it did, for the chat message. */
    public static String lastChoice = "";

    public static void start(Minecraft mc, BlockPos to) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        AotvCommands.stopOthers(mc);
        if (AotvItem.slot(p) < 0) {
            AltarMacro.say(mc, ChatFormatting.RED, "Put an Aspect of the Void (or End) in your hotbar first.");
            return;
        }
        targetBlock = to;
        lastHop = null;
        riseAim = null;
        riseFrom = null;
        upPitch = -88.4F - java.util.concurrent.ThreadLocalRandom.current().nextFloat() * 1.2F;
        target = Vec3.atBottomCenterOf(to);
        exitSpot = null;
        exitT = 0;
        Vec3 from = p.position();
        double r0 = AotvItem.range(p, AotvItem.slot(p));
        double lane = AirPlan.openLane(mc.level, from, target);
        double extra = com.ryclient.pathfinding.training.GotoMemory.airExtraHeight(from, target);
        final Vec3 planFrom = from;
        FlightCheck.Plan plan = to.equals(lastPlanFor) && lastPlan != null ? lastPlan
            : FlightCheck.plan(mc.level, planFrom, target, Double.isNaN(lane) ? AirPlan.cruiseHeight(mc.level, planFrom, target) : lane + TERRAIN_GAP, extra);
        lastPlan = null;
        lastPlanFor = null;
        com.ryclient.pathfinding.training.GotoRunLog.note("flight check: " + plan.describe());
        if (plan.ok()) {
            cruiseY = plan.cruiseY();
        } else {
            // asked for air anyway (/h goto ... air): fly as high as the checks went and let the in-flight checks cope
            cruiseY = (Double.isNaN(lane) ? AirPlan.cruiseHeight(mc.level, p.position(), target) : lane + TERRAIN_GAP) + extra + 9.0;
            AltarMacro.say(mc, ChatFormatting.GRAY, "Heads up: " + plan.describe() + ". Flying anyway since you asked.");
        }
        cruiseY = Math.min(cruiseY, mc.level.getMaxY() - 3.0);
        phase = exitSpot != null ? Phase.EXIT : Phase.RISE;
        // outdoors at both ends (nothing over either): plan the cruise as one smooth curve while you climb. Under a
        // ceiling (Dwarven Mines) the map's column heights are the ceiling, so it flies hop by hop there instead.
        if (!AirRoute.has(planFrom, target)) {
            planCurve(mc.level, planFrom, target);
        }
        startedAt = System.currentTimeMillis();
        ticks = 0;
        cool = 0;
        pacer.reset();
        hops = 0;
        raises = 0;
        etherTried = false;
        etherTries = 0;
        inFlight.clear();
        watch.reset();
        AltarMacro.say(mc, ChatFormatting.AQUA, String.format(Locale.US,
            "[Experimental] Flying to %d %d %d (%.0f blocks) at y %.0f%s. /h airgo stop to cancel.",
            to.getX(), to.getY(), to.getZ(), p.position().distanceTo(target), cruiseY,
            AirPlan.unknownChunks ? " (some of the way isn't loaded, so going extra high)" : ""));
    }

    public static void stop(Minecraft mc, String why) {
        if (!running()) {
            return;
        }
        mc.options.keyUp.setDown(false);
        Rotator.aimBoost = 1.0F;
        com.ryclient.pathfinding.training.TravelReport.stopped(why);
        if (phase == Phase.ETHER) {
            com.ryclient.hunting.HuntEther.end(mc);
        }
        target = null;
        AirRoute.clear();
        watch.reset();
        Walker.stop();
        Rotator.settle();
        if (why != null) {
            AltarMacro.say(mc, ChatFormatting.GRAY, why);
        }
    }

    public static void tick(Minecraft mc) {
        if (!running()) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            target = null;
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
        if (++ticks > 3600) {
            stop(mc, "Gave up after 3 minutes.");
            return;
        }
        if (cool > 0) {
            cool--;
        }

        if (phase != Phase.WALK && com.ryclient.pathfinding.route.NoAbilityZones.justBlocked()) {
            toWalk(mc, "Abilities are blocked here: walking the rest.");
            return;
        }

        if (watch.waiting()) {
            TeleportWatch.Result r = watch.tick(p);
            if (r == TeleportWatch.Result.DONE) {
                hops++;
                Vec3[] hop = inFlight.poll();
                if (hop != null) {
                    Vec3 expected = hop[1];
                    Vec3 lastClickFrom = hop[0];
                    double off = p.position().distanceTo(expected);
                    // the server lands you a bit off (block centres): move the clicks still on their way by the same
                    // amount, so the next hops are aimed from where you really are instead of drifting off the line
                    Vec3 shift = p.position().subtract(expected);
                    for (Vec3[] h : inFlight) {
                        h[0] = h[0].add(shift);
                        h[1] = h[1].add(shift);
                    }
                    com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "%s hop landed %s, expected %s (%.1f off)", phase, fmt(p.position()), fmt(expected), off));
                    if (off > 2.5 && p.position().distanceTo(lastClickFrom) < expected.distanceTo(lastClickFrom) - 2.0) {
                        com.ryclient.pathfinding.training.TravelReport.airTrouble("hop stopped short: ran into something");
                        cool = 1; // let the client catch up before the next click (one tick: longer and you drop)
                        inFlight.clear();
                    }
                }
                if (!inFlight.isEmpty()) {
                    watch.begin(p);
                } else if (etherTried && etherTries < 3 && phase != Phase.ETHER) {
                    etherTried = false; // fresh landing: the etherwarp finish may try again
                }
            } else if (r == TeleportWatch.Result.MISSED) {
                inFlight.clear();
            }
            if (r == TeleportWatch.Result.MISSED && watch.misses >= 3) {
                com.ryclient.pathfinding.training.TravelReport.airTrouble("teleports stopped going through");
                phase = Phase.WALK;
                AltarMacro.say(mc, ChatFormatting.GRAY, "Teleports stopped going through (mana?): walking the rest.");
                return;
            }
            // no waiting for the teleport to land: keep clicking at the AOTV CPS like spamming right-click
        }

        if (phase == Phase.WALK) {
            walk(mc, p);
            return;
        }

        if (phase == Phase.ETHER) {
            etherFinish(mc, p);
            return;
        }

        if (phase == Phase.EXIT) {
            // under a roof: walk out to the open-sky spot, then take off from there
            if (exitSpot == null || StraightStretch.flat(p.position(), exitSpot) < 1.2
                || p.onGround() && !underRoof(mc.level, p.position(), climbLeft(p.position(), AotvItem.range(p, AotvItem.slot(p))))) {
                Walker.halt();
                exitSpot = null;
                phase = Phase.RISE;
                Log.log("airgo", "out from under the roof at %s: taking off", Log.p(p.blockPosition()));
            } else if (++exitT > 400 || Walker.walkTo(mc, p, exitSpot, 0.8, null) == Walker.Status.FAILED) {
                toWalk(mc, "Couldn't get out from under the roof: walking instead.");
            }
            return;
        }

        int slot = AotvItem.slot(p);
        if (slot < 0) {
            stop(mc, "Stopped: no Aspect of the Void/End in the hotbar.");
            return;
        }
        if (AotvItem.lowMana()) {
            phase = Phase.WALK;
            AltarMacro.say(mc, ChatFormatting.GRAY, "Low on mana: dropping down and walking the rest.");
            return;
        }
        Walker.halt();
        // players hold W once they're flying, not while still standing there aiming up (that walked you off ledges)
        mc.options.keyUp.setDown(!(phase == Phase.RISE && p.onGround()));
        double range = AotvItem.range(p, slot);
        // plan from where you'll be once the clicks already sent have landed
        Vec3 pos = inFlight.isEmpty() ? p.position() : inFlight.peekLast()[1];

        // etherwarp only from a fresh landing (nothing still on its way), so you aren't falling away from the aim
        // within etherwarp range of the target (60 blocks): stop sending AOTV clicks, and once the last one has landed
        // etherwarp onto any spot you can see near the target instead of hopping all the way there
        if (phase != Phase.RISE && phase != Phase.ETHER && !etherTried && pos.distanceTo(target) <= ETHER_FINISH + 2.0
            && com.ryclient.hunting.HuntWarps.etherSlot(p) >= 0) {
            if (!inFlight.isEmpty() || watch.waiting()) {
                return; // a teleport is still landing: wait for it before aiming the etherwarp
            }
            if (tryEther(mc, p)) {
                return;
            }
            etherTried = true; // nothing in sight from here: AOTV on, try again after the next landing
        }

        // close and about level with the target: a few steps (and a jump) beat another teleport
        double flatNow = StraightStretch.flat(pos, target);
        if (inFlight.isEmpty() && flatNow < 16.0 && Math.abs(target.y - pos.y) < 4.0 && (p.onGround() || pos.y - target.y > -1.0)) {
            com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "%.0f blocks left and about level: walking", flatNow));
            phase = Phase.WALK;
            return;
        }
        if (pos.distanceTo(target) < 3.0 || p.onGround() && (phase == Phase.DIVE || phase == Phase.DESCEND) && StraightStretch.flat(pos, target) < range) {
            phase = Phase.WALK;
            return;
        }

        // straight shot to the target once nothing is in the way
        if (phase != Phase.RISE) {
            // start looking down at the target as soon as there's a clear line to it (from 140 blocks out, not 80)
            boolean clear = pos.distanceTo(target) < 140.0 && TeleportRay.lineClear(mc.level, p, pos, target);
            if (clear && phase != Phase.DIVE) {
                Log.log("airgo", "clear line to target from %s: diving", Log.p(p.blockPosition()));
                phase = Phase.DIVE;
            } else if (!clear && phase == Phase.DIVE) {
                phase = Phase.CRUISE;
            }
            // right over the target but high up (flew over a mountain): come down instead of circling above it
            boolean over = StraightStretch.flat(pos, target) < range * 1.2 && pos.y - target.y > 4.0;
            if (phase == Phase.CRUISE && over) {
                Log.log("airgo", "over the target at %s, coming down", Log.p(BlockPos.containing(pos)));
                com.ryclient.pathfinding.training.GotoRunLog.note("over the target, coming down");
                phase = Phase.DESCEND;
            } else if (phase == Phase.DESCEND && !over && StraightStretch.flat(pos, target) > range * 2.0) {
                phase = Phase.CRUISE;
            }
        }

        float yaw;
        float pitch;
        switch (phase) {
            case RISE -> {
                // no need to go any higher: a clear line to the target means dive straight at it, and being above all
                // the ground on the way means cruise on, instead of climbing to the full cruising height first
                // from the ground too: it used to climb first anyway, then aim back down at the target and bump its
                // head on leaves on the way up. The check is at feet and head height, so leaves in the way count
                if (pos.distanceTo(target) < 140.0 && TeleportRay.lineClear(mc.level, p, pos, target)) {
                    Log.log("airgo", "clear line to target from %s: no climb, straight there", Log.p(p.blockPosition()));
                    phase = Phase.DIVE;
                    riseAim = null;
                    return;
                }
                if (!p.onGround() && overEverything(mc.level, pos, target)) {
                    cruiseY = pos.y; // hold this height, don't go back up to the planned one
                    phase = Phase.CRUISE;
                    riseAim = null;
                    return;
                }
                if (pos.y >= cruiseY - 0.5) {
                    phase = Phase.CRUISE;
                    riseAim = null;
                    return;
                }
                // pick the climb once per landing and hold it while clicks are on their way (no twitching about)
                // only after you've actually moved (a hop landed): standing still it keeps the same aim
                if (riseAim == null || riseFrom == null || inFlight.isEmpty() && !watch.waiting() && riseFrom.distanceTo(pos) > 2.0) {
                    riseAim = climbAim(mc, p, pos, range);
                    riseFrom = pos;
                }
                if (riseAim == null) {
                    toWalk(mc, "Boxed in above: walking instead.");
                    return;
                }
                yaw = riseAim[0];
                pitch = riseAim[1];
            }
            case CRUISE -> {
                float[] hop;
                if (cachedHop != null && ticks - cachedHopAt < 3 && cachedHopFrom != null && cachedHopFrom.distanceTo(pos) < 1.0) {
                    hop = cachedHop;
                } else {
                    long t0 = AirPerf.start();
                    hop = humanize(mc, p, pos, cruiseHop(mc, p, pos, range), range);
                    AirPerf.end(AirPerf.HOP, t0);
                    cachedHop = hop;
                    if (hop != null) {
                        lastHop = hop;
                    }
                    cachedHopAt = ticks;
                    cachedHopFrom = pos;
                }
                yaw = hop == null ? 0.0F : hop[0];
                pitch = hop == null ? 0.0F : hop[1];
                if (hop == null) {
                    if (++raises > 6) {
                        toWalk(mc, "Kept running into things up here: dropping down and walking.");
                        return;
                    }
                    com.ryclient.pathfinding.training.TravelReport.airTrouble("blocked at cruising height");
                    cruiseY = Math.min(mc.level.getMaxY() - 3.0, cruiseY + 6.0);
                    phase = Phase.RISE;
                    Log.log("airgo", "blocked while cruising, going up to y %.0f", cruiseY);
                    com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "no clear hop from %s, climbing to y %.0f", fmt(pos), cruiseY));
                    return;
                }
            }
            case DESCEND -> {
                // down toward the target; if that's blocked, straight down, then steep angles around it
                float toward = Rotator.anglesTo(pos, target)[0];
                float[] at = Rotator.anglesTo(pos, target.add(0.0, 0.1, 0.0));
                float[][] tries = {at, {toward, 90.0F}, {toward, 70.0F}, {toward + 90.0F, 70.0F}, {toward - 90.0F, 70.0F}, {toward + 180.0F, 70.0F}};
                float[] pick = null;
                for (float[] t : tries) {
                    if (TeleportRay.reach(mc.level, p, pos, TeleportRay.dir(t[0], t[1]), range) >= Math.min(range - 0.5, pos.distanceTo(target) - 1.0)) {
                        pick = t;
                        break;
                    }
                }
                if (pick == null) {
                    return; // nothing clear: let yourself fall onto whatever is below
                }
                yaw = pick[0];
                pitch = pick[1];
            }
            default -> { // DIVE
                float[] a = Rotator.anglesTo(pos, target.add(0.0, 0.1, 0.0));
                yaw = a[0];
                pitch = a[1];
                // steep down at the end: hold the camera still (the yaw to a point nearly below you swings wildly,
                // that's the shaking) and only move it when the aim is off by more than a few degrees
                if (pitch > 55.0F) {
                    if (Math.abs(Rotator.wrap(yaw - p.getYRot())) < 10.0F || pitch > 80.0F) {
                        yaw = p.getYRot();
                    }
                    if (Math.abs(pitch - p.getXRot()) < 5.0F) {
                        pitch = p.getXRot();
                    }
                }
                double want = Math.min(range, pos.distanceTo(target)) - 1.0;
                if (TeleportRay.reach(mc.level, p, pos, TeleportRay.dir(yaw, pitch), range) < want) {
                    phase = Phase.CRUISE; // something in the way after all
                    return;
                }
            }
        }

        // you move fast and the camera lags a little behind: aim a touch higher than needed while cruising or coming
        // down, so a hop that lands a bit off skims over the slope instead of clipping it. Not on the last hops
        // onto the target, which have to land on it.
        if ((phase == Phase.CRUISE || phase == Phase.DESCEND || phase == Phase.DIVE) && pitch < 55.0F) {
            float lift = pos.distanceTo(target) > range * 2.5 ? 4.0F : pos.distanceTo(target) > range * 1.5 ? 2.0F : 0.0F;
            if (lift > 0.0F && TeleportRay.reach(mc.level, p, pos, TeleportRay.dir(yaw, pitch - lift), range) >= range - 0.5) {
                pitch -= lift;
            }
        }
        fire(mc, p, slot, yaw, pitch, pos, range);
    }

    /**
     * Picks the cruising hop: straight at the target, aimed a bit up to cancel the fall, but if anything is within one
     * teleport (with a margin) it tries nearby angles (higher first, then a little left/right) and takes the clear one
     * that still gets closest to the target. Null when nothing nearby is fully clear.
     */
    private static float[] cruiseHop(Minecraft mc, LocalPlayer p, Vec3 pos, double range) {
        float toward = Rotator.anglesTo(pos, target)[0];
        // far out: hold cruising height. Within 80 blocks: slope down (or up) toward the target's height, as low as
        // the hop checks allow, so you arrive near its level instead of high above it
        double flatLeft = StraightStretch.flat(pos, target);
        // far out (100+ blocks): hold cruising height. Closer: head for the target itself, up or down, as soon as the
        // way there is clear, so once you're past a mountain you start coming down instead of holding height over it
        boolean near = flatLeft < 100.0;
        // far out with the smooth curve planned: steer at a point two hops along it, at the curve's height
        Vec3 aimAt = near ? null : AirRoute.aim(pos, range * 2.0);
        if (aimAt != null) {
            toward = Rotator.anglesTo(pos, aimAt)[0];
        }
        double wantY = aimAt != null ? aimAt.y : cruiseY;
        double climb = wantY - pos.y + 1.0;
        float base = near ? Rotator.anglesTo(pos, target.add(0.0, 1.0, 0.0))[1]
            : (float) Math.max(-40.0, Math.min(45.0, -Math.toDegrees(Math.atan2(climb, range))));
        base = Math.max(-40.0F, Math.min(50.0F, base));
        // every hop but the last two keeps TERRAIN_GAP blocks of air around you; if no hop manages that, the
        // closest-to-the-ground one is still better than hanging in the air
        boolean keepGap = flatLeft > range * 2.0;
        // look this far ahead along each direction: a wall 30 blocks out already bends the line, so it curves
        // around things wide and early instead of flying at them and swerving at the last second
        double look = Math.min(range * 3.0, flatLeft);
        Vec3 headFor = aimAt != null ? aimAt : target;
        Vec3 flatTo = new Vec3(headFor.x - pos.x, 0.0, headFor.z - pos.z).normalize();
        HopSearch hs = new HopSearch(mc, p, pos, range, toward, base, near, keepGap, look, wantY, flatTo);

        // coarse first: a rough spread of directions...
        hs.tryHop(0.0F, 0.0F);
        if (hs.best != null && hs.bestPenalty == 0.0) {
            return hs.best; // straight ahead is clear a long way out: don't go sideways for nothing
        }
        for (float dy : new float[]{0.0F, -30.0F, 30.0F, -60.0F, 60.0F}) {
            for (float dp : new float[]{0.0F, -15.0F, 16.0F, -35.0F, -50.0F}) {
                hs.tryHop(dy, dp);
            }
        }
        // ...then fine, only around the best rough one
        float[] rough = hs.best != null ? hs.bestOffsets : hs.tight != null ? hs.tightOffsets : null;
        if (rough != null) {
            for (float ddy : new float[]{-12.0F, -6.0F, 0.0F, 6.0F, 12.0F}) {
                for (float ddp : new float[]{-8.0F, -4.0F, 0.0F, 4.0F, 8.0F}) {
                    hs.tryHop(Math.max(-70.0F, Math.min(70.0F, rough[0] + ddy)), Math.max(-50.0F, Math.min(25.0F, rough[1] + ddp)));
                }
            }
        } else {
            // nothing in the rough spread got anywhere: the full fine grid, as careful as before
            for (float dy : new float[]{0.0F, -12.0F, 12.0F, -25.0F, 25.0F, -40.0F, 40.0F, -55.0F, 55.0F, -70.0F, 70.0F}) {
                for (float dp : new float[]{0.0F, -6.0F, 8.0F, -12.0F, 16.0F, -20.0F, 25.0F, -30.0F, -40.0F, -50.0F}) {
                    hs.tryHop(dy, dp);
                }
            }
        }
        return hs.best != null ? hs.best : hs.tight;
    }

    /** One hop search: scores each direction tried and keeps the best clear one (and the best too-close one). */
    private static final class HopSearch {
        final Minecraft mc;
        final LocalPlayer p;
        final Vec3 pos;
        final double range;
        final float toward;
        final float base;
        final boolean near;
        final boolean keepGap;
        final double look;
        final double wantY;
        final Vec3 flatTo;
        float[] best;
        float[] bestOffsets;
        double bestScore = Double.NEGATIVE_INFINITY;
        double bestPenalty;
        float[] tight;
        float[] tightOffsets;
        double tightScore = Double.NEGATIVE_INFINITY;
        private final java.util.Set<Long> tried = new java.util.HashSet<>();

        HopSearch(Minecraft mc, LocalPlayer p, Vec3 pos, double range, float toward, float base, boolean near, boolean keepGap,
            double look, double wantY, Vec3 flatTo) {
            this.mc = mc;
            this.p = p;
            this.pos = pos;
            this.range = range;
            this.toward = toward;
            this.base = base;
            this.near = near;
            this.keepGap = keepGap;
            this.look = look;
            this.wantY = wantY;
            this.flatTo = flatTo;
        }

        void tryHop(float dy, float dp) {
            if (!this.tried.add((long) Math.round(dy * 10.0F) << 32 ^ Math.round(dp * 10.0F) & 0xFFFFFFFFL)) {
                return; // the fine pass overlaps the rough one
            }
            float yaw = this.toward + dy;
            float pitch = Math.max(-60.0F, Math.min(55.0F, this.base + dp));
            // best this hop could score (a full range of progress): if that can't beat the best so far, don't
            // even cast its ray
            double steady = lastHop == null ? 0.0
                : Math.abs(Rotator.wrap(yaw - lastHop[0])) * 0.02 + Math.abs(pitch - lastHop[1]) * 0.015;
            if (this.range - Math.abs(dy) * 0.04 - Math.abs(dp) * (this.near ? 0.02 : 0.03) - steady <= this.bestScore) {
                return;
            }
            Vec3 dir = TeleportRay.dir(yaw, pitch);
            Vec3 end = TeleportRay.end(this.mc.level, this.p, this.pos, dir, this.range);
            if (end == null || end.distanceTo(this.pos) < this.range - 0.5) {
                return; // something within one teleport
            }
            double progress = end.subtract(this.pos).multiply(1.0, 0.0, 1.0).dot(this.flatTo);
            boolean useful = this.near ? this.pos.distanceTo(target) - end.distanceTo(target) > 2.0 : progress > this.range * 0.25;
            if (!useful) {
                return;
            }
            // stay near the last hop's line (a person holds a direction and corrects gently, they don't zigzag)
            double raw = (this.near
                // close: how much nearer the target (in 3D) the hop gets you
                ? this.pos.distanceTo(target) - end.distanceTo(target) - Math.abs(dy) * 0.04 - Math.abs(dp) * 0.02
                : progress - Math.abs(dy) * 0.04 - Math.abs(dp) * 0.03 - Math.abs(this.wantY - end.y) * 0.2) - steady;
            // the look-ahead only ever lowers the score: skip the costly rays for a hop that can't win anyway
            if (raw <= this.bestScore) {
                return;
            }
            double ahead = freeAhead(this.mc, this.p, this.pos, dir, this.look);
            double penalty = Math.max(0.0, this.look - 1.0 - ahead) * 0.7;
            double score = raw - penalty;
            if (this.keepGap && score > this.bestScore && freeAhead(this.mc, this.p, this.pos, dir, this.range, TERRAIN_GAP) < this.range - 0.5) {
                if (score > this.tightScore) {
                    this.tightScore = score;
                    this.tight = new float[]{yaw, pitch};
                    this.tightOffsets = new float[]{dy, dp};
                }
                return; // this hop passes within 5 blocks of the terrain
            }
            if (score > this.bestScore) {
                this.bestScore = score;
                this.bestPenalty = penalty;
                this.best = new float[]{yaw, pitch};
                this.bestOffsets = new float[]{dy, dp};
            }
        }
    }

    /**
     * A hand doesn't aim to the exact degree: nudge the chosen hop a little (well under a degree, bell-shaped), and
     * keep the nudge only if that hop is still fully clear for one teleport.
     */
    private static float[] humanize(Minecraft mc, LocalPlayer p, Vec3 pos, float[] hop, double range) {
        if (hop == null) {
            return null;
        }
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        float yaw = hop[0] + (float) Math.max(-1.5, Math.min(1.5, r.nextGaussian() * 0.6));
        float pitch = Math.max(-60.0F, Math.min(55.0F, hop[1] + (float) Math.max(-1.0, Math.min(1.0, r.nextGaussian() * 0.4))));
        Vec3 end = TeleportRay.end(mc.level, p, pos, TeleportRay.dir(yaw, pitch), range);
        return end != null && end.distanceTo(pos) >= range - 0.5 ? new float[]{yaw, pitch} : hop;
    }

    /**
     * Something solid in the {@code height} blocks over your head (straight up from where you stand). Only what's in
     * the way of the climb counts, so a high cavern ceiling (Dwarven Mines) isn't a roof.
     */
    static boolean underRoof(net.minecraft.world.level.Level level, Vec3 feet, double height) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int x = (int) Math.floor(feet.x);
        int z = (int) Math.floor(feet.z);
        int y0 = (int) Math.floor(feet.y) + 2;
        int y1 = (int) Math.floor(feet.y + Math.max(2.0, height) + 1.8);
        for (int y = y0; y <= y1; y++) {
            m.set(x, y, z);
            if (!level.getBlockState(m).getCollisionShape(level, m).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** How much climb still counts for the roof check: up to cruising height, at most one teleport. */
    private static double climbLeft(Vec3 feet, double range) {
        return Math.max(2.0, Math.min(range, cruiseY - feet.y));
    }

    /**
     * A hop that takes you out from under a roof: slanted up toward the target first, then further round, keeping
     * the one that is clear for at least 3 blocks and lands with nothing over it for {@code clear} blocks. Null when there isn't one.
     */
    private static float[] escapeHop(Minecraft mc, LocalPlayer p, Vec3 pos, Vec3 goal, double range, double clear) {
        float toward = Rotator.anglesTo(pos, goal)[0];
        for (float dy : new float[]{0.0F, -30.0F, 30.0F, -60.0F, 60.0F, -90.0F, 90.0F, -120.0F, 120.0F, 180.0F}) {
            for (float pitch : new float[]{-55.0F, -40.0F, -70.0F, -25.0F}) {
                float yaw = toward + dy;
                Vec3 dir = TeleportRay.dir(yaw, pitch);
                double reach = TeleportRay.reach(mc.level, p, pos, dir, range);
                if (reach < 3.0) {
                    continue;
                }
                Vec3 land = pos.add(dir.scale(reach));
                if (!underRoof(mc.level, land, clear)) {
                    return new float[]{yaw, pitch};
                }
            }
        }
        return null;
    }

    /** Where you'd be once out from under a roof: the slanted hop's landing, else a walk-out spot. Null: no way out. */
    private static Vec3 wayOut(Minecraft mc, LocalPlayer p, Vec3 pos, Vec3 goal, double range) {
        float[] hop = escapeHop(mc, p, pos, goal, range, range);
        if (hop != null) {
            Vec3 dir = TeleportRay.dir(hop[0], hop[1]);
            return pos.add(dir.scale(TeleportRay.reach(mc.level, p, pos, dir, range)));
        }
        return openSkyNear(mc.level, pos, goal, 16, range);
    }

    /**
     * Nearest spot within {@code radius} blocks you can stand on with nothing over it for {@code clear} blocks, nearer the target breaking ties.
     * Rings outward, so the first ring with a spot holds the closest ones.
     */
    static Vec3 openSkyNear(net.minecraft.world.level.Level level, Vec3 from, Vec3 toward, int radius, double clear) {
        BlockPos base = BlockPos.containing(from);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int r = 1; r <= radius; r++) {
            Vec3 best = null;
            double bestD = Double.MAX_VALUE;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue; // ring only
                    }
                    for (int dyy = -2; dyy <= 2; dyy++) {
                        int x = base.getX() + dx;
                        int y = base.getY() + dyy;
                        int z = base.getZ() + dz;
                        if (!level.hasChunk(x >> 4, z >> 4)) {
                            continue;
                        }
                        m.set(x, y - 1, z);
                        boolean floor = !level.getBlockState(m).getCollisionShape(level, m).isEmpty();
                        m.set(x, y, z);
                        boolean feet = level.getBlockState(m).getCollisionShape(level, m).isEmpty();
                        m.set(x, y + 1, z);
                        boolean head = level.getBlockState(m).getCollisionShape(level, m).isEmpty();
                        if (floor && feet && head && !underRoof(level, new Vec3(x + 0.5, y, z + 0.5), clear)) {
                            Vec3 c = new Vec3(x + 0.5, y, z + 0.5);
                            double d = c.distanceTo(toward);
                            if (d < bestD) {
                                bestD = d;
                                best = c;
                            }
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    /**
     * Plans the cruise curve in the background if both ends are outdoors (nothing over them). Under a ceiling
     * (Dwarven Mines) the map's column heights are the ceiling, so there it flies hop by hop instead.
     */
    private static void planCurve(net.minecraft.world.level.Level level, Vec3 from, Vec3 to) {
        if (FlightCheck.top(level, (int) Math.floor(from.x), (int) Math.floor(from.z)) <= Math.floor(from.y) + 1
            && FlightCheck.top(level, (int) Math.floor(to.x), (int) Math.floor(to.z)) <= Math.floor(to.y) + 1) {
            AirRoute.begin(level, from, to, TERRAIN_GAP, level.getMaxY() - 3.0);
        } else {
            AirRoute.clear();
        }
    }

    /**
     * Which way to climb from here, like a player: far from the target with open air ahead, slant up toward it;
     * otherwise straight up, leaning just a little away from anything overhead so you don't hit your head on it.
     * Null only if no way up gets even a block.
     */
    private static float[] climbAim(Minecraft mc, LocalPlayer p, Vec3 pos, double range) {
        float toward = Rotator.anglesTo(pos, target)[0];
        if (StraightStretch.flat(pos, target) > range * 2.0 && !overhead(mc, pos, range)) {
            // one straight line: the angle that clears every bit of ground between here and the target (from the
            // map's column heights, worked out before the hop) with TERRAIN_GAP to spare, held hop after hop
            float lp = launchPitch(mc.level, pos, target);
            for (float a = lp; a >= -85.0F; a -= 5.0F) {
                Vec3 dir = TeleportRay.dir(toward, a);
                if (TeleportRay.reachLoose(mc.level, pos, dir, range) >= range - 0.5 && freeAhead(mc, p, pos, dir, range) >= range - 1.0) {
                    note("climb: straight line at %.0f toward the target", a);
                    return new float[]{toward, a};
                }
            }
        }
        if (!overhead(mc, pos, range) && TeleportRay.reachLoose(mc.level, pos, TeleportRay.dir(toward, upPitch), range) >= range - 0.5) {
            note("climb: straight up");
            return new float[]{toward, upPitch};
        }
        float[] tilt = tiltAway(mc, p, pos, target, range);
        if (tilt != null) {
            note("climb: something overhead, leaning away: yaw %.0f pitch %.0f (%.1f blocks)", tilt[0], tilt[1],
                TeleportRay.reachLoose(mc.level, pos, TeleportRay.dir(tilt[0], tilt[1]), range));
            return tilt;
        }
        double up = TeleportRay.reachLoose(mc.level, pos, TeleportRay.dir(toward, upPitch), range);
        note("climb: nothing better than straight up (%.1f blocks)", up);
        return up >= 1.0 ? new float[]{toward, upPitch} : null;
    }

    /**
     * Pitch of the straight line from {@code pos} that passes TERRAIN_GAP over all the ground on the way to the target
     * and reaches it: the steepest of those angles, at least 20 degrees up and at most 85.
     */
    static float launchPitch(net.minecraft.world.level.Level level, Vec3 pos, Vec3 goal) {
        double flat = StraightStretch.flat(pos, goal);
        double ux = (goal.x - pos.x) / Math.max(1.0E-6, flat);
        double uz = (goal.z - pos.z) / Math.max(1.0E-6, flat);
        double best = Math.atan2(goal.y + 1.0 - pos.y, Math.max(1.0, flat));
        for (double d = 2.0; d < flat - 4.0; d += 2.0) {
            int x = (int) Math.floor(pos.x + ux * d);
            int z = (int) Math.floor(pos.z + uz * d);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            best = Math.max(best, Math.atan2(FlightCheck.top(level, x, z) + TERRAIN_GAP - pos.y, d));
        }
        return (float) -Math.max(20.0, Math.min(85.0, Math.toDegrees(best)));
    }

    /** Above the ground all the way to the target, with room: the straight line needs no more climbing. */
    static boolean overEverything(net.minecraft.world.level.Level level, Vec3 pos, Vec3 goal) {
        double flat = StraightStretch.flat(pos, goal);
        double ux = (goal.x - pos.x) / Math.max(1.0E-6, flat);
        double uz = (goal.z - pos.z) / Math.max(1.0E-6, flat);
        for (double d = 2.0; d < flat - 4.0; d += 2.0) {
            int x = (int) Math.floor(pos.x + ux * d);
            int z = (int) Math.floor(pos.z + uz * d);
            if (level.hasChunk(x >> 4, z >> 4) && FlightCheck.top(level, x, z) + TERRAIN_GAP > pos.y) {
                return false;
            }
        }
        return true;
    }

    /** Any block in the 3x3 columns over your head, up to one teleport high. */
    private static boolean overhead(Minecraft mc, Vec3 pos, double range) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int bx = (int) Math.floor(pos.x);
        int bz = (int) Math.floor(pos.z);
        int y0 = (int) Math.floor(pos.y) + 2;
        for (int x = bx - 1; x <= bx + 1; x++) {
            for (int z = bz - 1; z <= bz + 1; z++) {
                int top = Math.min(y0 + (int) range, FlightCheck.top(mc.level, x, z) - 1);
                for (int y = y0; y <= top; y++) {
                    m.set(x, y, z);
                    if (!mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void note(String fmt, Object... args) {
        com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, fmt, args));
    }

    /**
     * Something close above you: the smallest tilt off straight up that clears a full hop, leaning away from what's
     * overhead (and toward the target when either way works). Null if no tilt up to 30 degrees gets a full hop.
     */
    static float[] tiltAway(Minecraft mc, LocalPlayer p, Vec3 pos, Vec3 goal, double range) {
        // which way the stuff overhead is: average of blocked spots in the few blocks above, around your head
        double ox = 0.0;
        double oz = 0.0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int bx = (int) Math.floor(pos.x);
        int bz = (int) Math.floor(pos.z);
        int by = (int) Math.floor(pos.y) + 2;
        for (int y = by; y <= by + 6; y++) {
            for (int x = bx - 2; x <= bx + 2; x++) {
                for (int z = bz - 2; z <= bz + 2; z++) {
                    m.set(x, y, z);
                    if (!mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) {
                        ox += x + 0.5 - pos.x;
                        oz += z + 0.5 - pos.z;
                    }
                }
            }
        }
        float away = ox * ox + oz * oz < 1.0E-4 ? Rotator.anglesTo(pos, goal)[0]
            : (float) Math.toDegrees(Math.atan2(ox, -oz)); // yaw pointing from the overhead stuff to you (MC: x=-sin, z=cos)
        float toGoal = Rotator.anglesTo(pos, goal)[0];
        // like doing it by hand: the smallest lean (from about 6 degrees off straight up) that gets a full teleport,
        // tried away from what's overhead first; if none does, the lean that gets you furthest up out from under it
        float[] longest = null;
        double longestUp = 3.0;
        for (float pitch : new float[]{-86.0F, -83.0F, -80.0F, -77.0F, -74.0F, -70.0F, -65.0F, -60.0F, -55.0F}) {
            float[] best = null;
            double bestCost = Double.MAX_VALUE;
            for (int i = 0; i < 24; i++) {
                float yaw = away + i * 15.0F;
                double got = TeleportRay.reachLoose(mc.level, pos, TeleportRay.dir(yaw, pitch), range);
                double up = got * Math.sin(Math.toRadians(-pitch));
                if (up > longestUp) {
                    longestUp = up;
                    longest = new float[]{Rotator.wrap(yaw), pitch};
                }
                if (got < range - 0.5) {
                    continue;
                }
                double cost = Math.abs(Rotator.wrap(yaw - away)) + Math.abs(Rotator.wrap(yaw - toGoal)) * 0.3;
                if (cost < bestCost) {
                    bestCost = cost;
                    best = new float[]{Rotator.wrap(yaw), pitch};
                }
            }
            if (best != null) {
                return best;
            }
        }
        return longest;
    }

    /** Hypixel puts you in the middle of the block you teleport into. */
    private static Vec3 snap(Vec3 v) {
        return new Vec3(Math.floor(v.x) + 0.5, v.y, Math.floor(v.z) + 0.5);
    }

    /**
     * How far you could keep going along {@code dir} (up to {@code max}) before your body, with a block of room on each
     * side and above, would touch something. Rays at the corners of that wider body; cheap enough to run every tick.
     */
    private static double freeAhead(Minecraft mc, LocalPlayer p, Vec3 from, Vec3 dir, double max) {
        return freeAhead(mc, p, from, dir, max, 1.0);
    }

    /** {@link #freeAhead} with {@code room} blocks of space kept on each side, below and above your body. */
    private static double freeAhead(Minecraft mc, LocalPlayer p, Vec3 from, Vec3 dir, double max, double room) {
        long t = AirPerf.start();
        try {
            return freeAheadImpl(mc, p, from, dir, max, room);
        } finally {
            AirPerf.end(AirPerf.AHEAD, t);
        }
    }

    /**
     * Every column a ray passes over (walked cell by cell, none skipped) has its highest block under the ray's lowest
     * point, so the ray can't hit anything: no need to trace it through the blocks.
     */
    private static boolean overGround(net.minecraft.world.level.Level level, Vec3 a, Vec3 b) {
        int floorY = (int) Math.floor(Math.min(a.y, b.y));
        int x = (int) Math.floor(a.x);
        int z = (int) Math.floor(a.z);
        int ex = (int) Math.floor(b.x);
        int ez = (int) Math.floor(b.z);
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        int stepX = dx > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double tdx = dx == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dx);
        double tdz = dz == 0 ? Double.MAX_VALUE : Math.abs(1.0 / dz);
        double tx = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? (x + 1 - a.x) : (a.x - x)) * tdx;
        double tz = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? (z + 1 - a.z) : (a.z - z)) * tdz;
        for (int guard = 0; guard < 512; guard++) {
            if (!level.hasChunk(x >> 4, z >> 4) || FlightCheck.top(level, x, z) > floorY) {
                return false;
            }
            if (x == ex && z == ez) {
                return true;
            }
            if (tx < tz) {
                tx += tdx;
                x += stepX;
            } else {
                tz += tdz;
                z += stepZ;
            }
        }
        return false;
    }

    private static double freeAheadImpl(Minecraft mc, LocalPlayer p, Vec3 from, Vec3 dir, double max, double room) {
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        if (side.lengthSqr() < 1.0E-4) {
            side = new Vec3(1.0, 0.0, 0.0);
        }
        side = side.normalize().scale(0.3 + room - 0.1);
        double best = max;
        for (double h : room > 1.0 ? new double[]{0.1 - room, 1.0, 1.8 + room} : new double[]{0.1, 1.0, 2.8}) {
            for (int s = -1; s <= 1; s++) {
                Vec3 a = from.add(side.scale(s)).add(0.0, h, 0.0);
                if (overGround(mc.level, a, a.add(dir.scale(best)))) {
                    continue; // over open ground the whole way: nothing to trace
                }
                net.minecraft.world.phys.HitResult hit = mc.level.clip(new net.minecraft.world.level.ClipContext(a, a.add(dir.scale(best)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                    best = Math.min(best, hit.getLocation().distanceTo(a));
                }
            }
        }
        return best;
    }

    private static String fmt(Vec3 v) {
        return String.format(Locale.US, "%.1f,%.1f,%.1f", v.x, v.y, v.z);
    }

    private static void fire(Minecraft mc, LocalPlayer p, int slot, float yaw, float pitch, Vec3 from, double range) {
        if (!AotvItem.hold(p, slot)) {
            return;
        }
        // turn quicker than other macros during air flight, quickest on big turns (cruise to looking down)
        float gap = Math.abs(Rotator.wrap(yaw - p.getYRot())) + Math.abs(pitch - p.getXRot());
        // big turns stay quick; the small steady corrections in between move gently
        Rotator.aimBoost = gap > 20.0F ? 1.8F : 0.9F;
        Rotator.lookAt(Rotator.Aim.AOTV, yaw, pitch);
        if (cool > 0 || !pacer.ready()) {
            return;
        }
        if (!Rotator.aimed(phase == Phase.DIVE ? 3.0F : 6.0F)) {
            // still turning: keep clicking at the normal pace wherever the camera points, as long as that hop is clear
            // and gets you closer to the target, instead of hanging in the air while the turn finishes
            if (phase == Phase.RISE || phase == Phase.ETHER || phase == Phase.WALK) {
                return;
            }
            Vec3 look = TeleportRay.dir(p.getYRot(), p.getXRot());
            Vec3 at = TeleportRay.end(mc.level, p, from, look, range);
            if (at == null || at.distanceTo(from) < range * 0.6 || at.distanceTo(target) > from.distanceTo(target) - 2.0
                || phase == Phase.CRUISE && freeAhead(mc, p, from, look, range * 2.0) < range * 2.0 - 1.0
                || freeAhead(mc, p, from, look, range, 2.0) < range - 0.5) {
                return; // that hop would pass close to the ground: wait for the turn
            }
        }
        // check again with where the camera really points now, from where you'll really be
        Vec3 look = TeleportRay.dir(p.getYRot(), p.getXRot());
        Vec3 end = phase == Phase.RISE ? from.add(look.scale(TeleportRay.reachLoose(mc.level, from, look, range)))
            : TeleportRay.end(mc.level, p, from, look, range);
        double need = phase == Phase.CRUISE ? range - 0.5 : 1.0;
        if (end == null || end.distanceTo(from) < need) {
            return;
        }
        // spam right-click like a player: the server only takes one teleport every few ticks, the extra clicks just
        // make sure there's never a gap. Only the first click of each teleport gets a predicted landing (the next hop
        // is planned from there); the spam ones go wherever the camera points, which is that next hop already.
        // the last hops down onto the target: one click each, an extra one would carry you past it
        // (straight down onto it is fine to spam: the ground stops you)
        boolean last = (phase == Phase.DIVE || phase == Phase.DESCEND) && from.distanceTo(target) < range * 2.0
            && StraightStretch.flat(from, target) > 2.0;
        for (int i = 0; i < (last ? 1 : 2) && pacer.ready() && (i == 0 || Rotator.aimed(4.0F)); i++) {
            if (!AotvItem.use(mc, p)) {
                break;
            }
            pacer.clicked();
            if (inFlight.isEmpty()) {
                inFlight.add(new Vec3[]{from, snap(end)});
                com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "%s click from %s yaw %.0f pitch %.0f -> expect %s", phase, fmt(from), p.getYRot(), p.getXRot(), fmt(end)));
                if (!watch.waiting()) {
                    watch.begin(p);
                }
            }
        }
    }

    /** Within 50 blocks with the landing block in sight: start an etherwarp onto it instead of more AOTV hops. */
    private static boolean tryEther(Minecraft mc, LocalPlayer p) {
        int ether = com.ryclient.hunting.HuntWarps.etherSlot(p);
        int mana = com.ryclient.hunting.Hunter.mana();
        if (ether < 0 || com.ryclient.pathfinding.LobbySwap.lowMana() || mana >= 0 && mana < 120) {
            return false;
        }
        // falling (mid-air after an AOTV hop): the aim can't settle before you've dropped 8+ blocks and it gave up
        // ("fell while aiming") three times in a row, then dived. Only line up from the ground or a near-still hover
        if (!p.onGround() && p.getDeltaMovement().y < -0.2) {
            return false;
        }
        BlockPos goalLand = targetBlock.below();
        Vec3 eye = p.position().add(0.0, com.ryclient.pathfinding.EtherRay.eyeHeight(mc), 0.0);
        double reach = Math.min(ETHER_FINISH, com.ryclient.hunting.HuntEther.range() - 1.0);
        if (Vec3.atCenterOf(goalLand).distanceTo(eye) < 12.0) {
            return false; // too short to be worth an etherwarp: AOTV/walk the last bit
        }
        // doesn't have to be the exact block: anything you can stand on within 4 blocks of it will do (you walk the
        // rest), nearest to the target first
        java.util.List<BlockPos> spots = new java.util.ArrayList<>();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -3; dy <= 2; dy++) {
                    if (dx * dx + dz * dz <= 16) {
                        spots.add(goalLand.offset(dx, dy, dz));
                    }
                }
            }
        }
        spots.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(goalLand)));
        BlockPos land = null;
        int casts = 0;
        for (BlockPos b : spots) {
            double d = Vec3.atCenterOf(b).distanceTo(eye);
            if (d > reach || d < 12.0 || !com.ryclient.pathfinding.EtherRay.landing(mc.level, b)) {
                continue;
            }
            if (++casts > 14) {
                break; // enough tries for one tick
            }
            if (com.ryclient.pathfinding.EtherAim.castAim(mc.level, p, eye, b, com.ryclient.hunting.HuntEther.range()) != null) {
                land = b;
                break;
            }
        }
        if (land == null) {
            return false;
        }
        double dist = Vec3.atCenterOf(land).distanceTo(eye);
        Log.log("airgo", "%.0f blocks out with the target in sight: etherwarping onto %s", eye.distanceTo(Vec3.atCenterOf(land)), Log.p(land));
        com.ryclient.hunting.HuntEther.begin(land);
        phase = Phase.ETHER;
        etherT = 0;
        etherTried = true;
        etherTries++;
        etherStartY = p.getY();
        etherLastY = p.getY();
        com.ryclient.pathfinding.training.GotoRunLog.note(String.format(Locale.US, "etherwarp finish try %d from %s onto %s (%.0f blocks)", etherTries, fmt(p.position()), Log.p(land), dist));
        return true;
    }

    private static void etherFinish(Minecraft mc, LocalPlayer p) {
        Walker.halt();
        com.ryclient.hunting.HuntEther.Result r = com.ryclient.hunting.HuntEther.tick(mc, p, com.ryclient.hunting.HuntWarps.etherSlot(p));
        if (r == com.ryclient.hunting.HuntEther.Result.GOING) {
            // falling while lining up spoils the aim, and a multi-hop re-plan from mid-air just burns mana:
            // give up quickly, AOTV on and try again from the next landing
            // a teleport still landing from before the etherwarp started isn't falling: measure from after it
            if (Math.abs(p.getY() - etherLastY) > 3.0) {
                etherStartY = p.getY();
            }
            etherLastY = p.getY();
            boolean fell = etherStartY - p.getY() > 8.0; // a little falling is fine: the aim follows you
            boolean detour = com.ryclient.hunting.HuntEther.hopsLeft() > 1;
            if (++etherT < 30 && !fell && !detour) {
                return;
            }
            com.ryclient.hunting.HuntEther.end(mc);
            String why = fell ? "fell while aiming" : detour ? "needed a detour" : "took too long";
            Log.log("airgo", "etherwarp finish dropped (%s), back to AOTV", why);
            com.ryclient.pathfinding.training.GotoRunLog.note("etherwarp finish dropped (" + why + "), back to AOTV hops");
            phase = TeleportRay.lineClear(mc.level, p, p.position(), target) ? Phase.DIVE : Phase.CRUISE;
            return;
        }
        com.ryclient.hunting.HuntEther.end(mc);
        Log.log("airgo", "etherwarp finish: %s", r);
        if (r == com.ryclient.hunting.HuntEther.Result.DONE || r == com.ryclient.hunting.HuntEther.Result.NO_MANA) {
            phase = Phase.WALK; // landed (or out of mana): walk whatever is left
        } else {
            com.ryclient.pathfinding.training.TravelReport.airTrouble("etherwarp finish didn't work, kept flying");
            phase = Phase.CRUISE;
        }
    }

    private static void toWalk(Minecraft mc, String why) {
        com.ryclient.pathfinding.training.TravelReport.airTrouble(why);
        phase = Phase.WALK;
        AltarMacro.say(mc, ChatFormatting.GRAY, why);
    }

    private static void walk(Minecraft mc, LocalPlayer p) {
        if (!p.onGround() && !p.isInWater()) {
            mc.options.keyUp.setDown(false); // let go of W from the flight so you don't drift past
            Walker.halt(); // still falling
            return;
        }
        // landed on (or right next to) the target block: stop there, no walking the last bit
        boolean onIt = StraightStretch.flat(p.position(), target) < 3.5 && Math.abs(p.getY() - target.y) < 2.0;
        Walker.Status s = onIt ? Walker.Status.ARRIVED : Walker.walkTo(mc, p, target, 0.6, null);
        if (s == Walker.Status.ARRIVED) {
            mc.options.keyUp.setDown(false);
            double secs = (System.currentTimeMillis() - startedAt) / 1000.0;
            target = null;
            Walker.stop();
            Rotator.settle();
            AltarMacro.say(mc, ChatFormatting.GREEN, String.format(Locale.US, "Arrived in %.1f s with %d teleport%s.", secs, hops, hops == 1 ? "" : "s"));
        } else if (s == Walker.Status.FAILED) {
            stop(mc, "Landed, but there's no walking path to the target from here.");
        }
    }
}
