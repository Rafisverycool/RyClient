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
 * Experimental ground pathfinder: walks the normal path, and wherever the path runs straight and flat for at least one
 * teleport, faces down it and right-clicks the AOTV (no sneak, so no etherwarp) to skip that stretch.
 */
public final class AotvGo {
    private static BlockPos targetBlock;
    private static Vec3 target;
    private static long startedAt;
    private static int ticks;
    private static int cool;
    private static int hops;
    private static int aimTicks;
    private static StraightStretch.Hop hop;
    private static final TeleportWatch watch = new TeleportWatch();
    private static final ClickPacer pacer = new ClickPacer();

    private AotvGo() {
    }

    public static boolean running() {
        return target != null;
    }

    /** An AOTV/AOTE in the hotbar, so ground teleports are possible. */
    public static boolean hasItem(LocalPlayer p) {
        return AotvItem.slot(p) >= 0;
    }

    static BlockPos targetBlock() {
        return targetBlock;
    }

    static StraightStretch.Hop hop() {
        return hop;
    }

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
        target = Vec3.atBottomCenterOf(to);
        startedAt = System.currentTimeMillis();
        ticks = 0;
        cool = 0;
        hops = 0;
        hop = null;
        watch.reset();
        AltarMacro.say(mc, ChatFormatting.AQUA, String.format(Locale.US,
            "[Experimental] AOTV-walking to %d %d %d (%.0f blocks). Teleports on straight runs of %.0f+ blocks. /h aotvgo stop to cancel.",
            to.getX(), to.getY(), to.getZ(), p.position().distanceTo(target), AotvItem.range(p, AotvItem.slot(p))));
    }

    public static void stop(Minecraft mc, String why) {
        if (!running()) {
            return;
        }
        com.ryclient.pathfinding.training.TravelReport.stopped(why);
        target = null;
        hop = null;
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
        if (++ticks > 12000) {
            stop(mc, "Gave up after 10 minutes.");
            return;
        }
        if (cool > 0) {
            cool--;
        }

        if (watch.waiting()) {
            Walker.halt();
            TeleportWatch.Result r = watch.tick(p);
            if (r == TeleportWatch.Result.DONE) {
                hops++;
                cool = 1;
                Walker.stop(); // new path from where you landed
                Log.log("aotvgo", "teleported, now at %s", Log.p(p.blockPosition()));
                com.ryclient.pathfinding.training.GotoRunLog.note("ground aotv landed " + Log.p(p.blockPosition()));
            } else if (r == TeleportWatch.Result.MISSED) {
                cool = 20;
                com.ryclient.pathfinding.training.TravelReport.aotvTrouble("teleport didn't happen");
                if (watch.misses >= 3) {
                    stop(mc, "Stopped: 3 teleports in a row didn't happen (out of mana? wrong item?).");
                }
            }
            return;
        }

        if (hop != null) {
            if (com.ryclient.pathfinding.route.NoAbilityZones.justBlocked()) {
                hop = null;
                cool = 40;
            } else {
                aim(mc, p);
                return;
            }
        }

        Walker.Status s = Walker.walkTo(mc, p, target, 0.6, null);
        if (s == Walker.Status.ARRIVED) {
            double secs = (System.currentTimeMillis() - startedAt) / 1000.0;
            target = null;
            Walker.stop();
            Rotator.settle();
            AltarMacro.say(mc, ChatFormatting.GREEN, String.format(Locale.US, "Arrived in %.1f s with %d teleport%s.", secs, hops, hops == 1 ? "" : "s"));
            return;
        }
        if (s == Walker.Status.FAILED) {
            stop(mc, "No path found. Is it reachable on foot and in loaded chunks?");
            return;
        }

        if (cool == 0 && ticks % 2 == 0 && !com.ryclient.pathfinding.training.GotoMemory.noAotv(p.position())
            && !com.ryclient.pathfinding.route.NoAbilityZones.blocked(p.position()) && p.onGround() && !p.isInWater() && !p.isInLava() && !AotvItem.lowMana()) {
            int slot = AotvItem.slot(p);
            if (slot >= 0) {
                hop = StraightStretch.find(mc.level, p, Walker.path(), Walker.pathIndex(), AotvItem.range(p, slot));
                if (hop != null) {
                    aimTicks = 0;
                    Walker.halt();
                    Log.log("aotvgo", "straight run: teleport toward %s", Log.p(BlockPos.containing(hop.end())));
                }
            }
        }
    }

    /** Turn down the run, then click once it's lined up and still lands where we planned. */
    private static void aim(Minecraft mc, LocalPlayer p) {
        Walker.halt();
        int slot = AotvItem.slot(p);
        if (slot < 0 || !p.onGround() || ++aimTicks > 30) {
            hop = null;
            cool = 10;
            return;
        }
        if (!AotvItem.hold(p, slot)) {
            return;
        }
        Rotator.lookAt(Rotator.Aim.AOTV, hop.yaw(), 0.0F);
        if (!Rotator.aimed(2.0F)) {
            return;
        }
        double range = AotvItem.range(p, slot);
        Vec3 dir = TeleportRay.dir(p.getYRot(), p.getXRot());
        Vec3 end = TeleportRay.end(mc.level, p, p.position(), dir, range);
        if (end == null || end.distanceTo(hop.end()) > 1.5 || !TeleportRay.groundUnder(mc.level, end, 1)) {
            hop = null; // drifted off the line while turning: walk on and look again
            cool = 4;
            return;
        }
        if (!pacer.ready()) {
            return;
        }
        if (AotvItem.use(mc, p)) {
            com.ryclient.pathfinding.training.GotoRunLog.note(String.format(java.util.Locale.US, "ground aotv click from %s yaw %.0f, expect %s", Log.p(p.blockPosition()), p.getYRot(), Log.p(BlockPos.containing(end))));
            pacer.clicked();
            watch.begin(p);
            hop = null;
        }
    }
}
