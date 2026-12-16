package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.pathfinding.Walker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

/**
 * Holds every macro for a moment when the game hiccups, instead of carrying on as if nothing happened:
 *  - the game froze: a client tick normally comes every 50 ms; a gap over FREEZE_MS means the game stalled (alt-tab,
 *    loading, a heavy check). Right after a stall the game runs the missed ticks back to back, so a macro would
 *    walk/click/turn several ticks' worth in one frame without seeing the world in between.
 *  - you tabbed out or back in: switching windows can stall the game, so hold briefly either way.
 * While held: no macro ticks, movement and mouse buttons let go. They carry on by themselves afterwards.
 */
public final class Hiccup {
    private static final long FREEZE_MS = 300L;
    private static final long TAB_HOLD_MS = 1000L;
    private static final long MAX_HOLD_MS = 3000L;

    private static long lastTick;
    private static long holdUntil;
    private static boolean wasActive = true;
    private static boolean held;
    public static String reason = "";

    private Hiccup() {
    }

    public static boolean holding() {
        return held;
    }

    /** Once per client tick. True: hold the macros this tick. */
    public static boolean tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        long gap = lastTick == 0L ? 0L : now - lastTick;
        lastTick = now;
        boolean active = mc.isWindowActive();
        boolean focusChanged = active != wasActive;
        wasActive = active;
        MacroConfig c = RyClient.config();
        boolean hiccups = c == null || c.pauseOnHiccup;
        if (mc.player == null) {
            held = false;
            return false;
        }
        boolean running = Failsafes.watching();

        com.ryclient.fish.config.ModConfig.Failsafe g = com.ryclient.fish.config.ModConfig.get().failsafe;
        if (g.guardSettle && now < settleUntil) {
            holdUntil = Math.max(holdUntil, settleUntil);
            reason = "settling after the server moved you";
        }
        // server lag: nothing the macro does now reaches the server in time, then lands in one burst
        if (g.guardLag && running && LagGuard.lagging(mc)) {
            hold(now, 250L, "the server is lagging (" + LagGuard.reason + ")");
        }

        if (hiccups && gap > FREEZE_MS) {
            hold(now, Math.min(MAX_HOLD_MS, 500L + gap), "the game froze for " + gap + " ms");
        }
        // tabbing in / out no longer holds anything: the game keeps running in the background (MinecraftMixin)
        if (focusChanged) {
            Log.log("hiccup", active ? "you tabbed back in" : "you tabbed out");
        }

        if (com.ryclient.misc.AutoSell.busy()) {
            holdUntil = Math.max(holdUntil, now + 100L); // selling: the macro waits
            reason = "selling the inventory";
        }
        boolean hold = now < holdUntil;
        if (hold && !held) {
            Walker.halt();
            mc.options.keyAttack.setDown(false);
            mc.options.keyUse.setDown(false);
            if (running && now - saidAt > 10000L && !reason.startsWith("settling")) {
                saidAt = now;
                AltarMacro.say(mc, ChatFormatting.GRAY, "Holding the macro for a moment: " + reason + ".");
            }
        }
        held = hold;
        return hold;
    }

    private static void hold(long now, long ms, String why) {
        if (now >= holdUntil) {
            Log.log("hiccup", "%s: holding the macros %d ms", why, ms);
        }
        holdUntil = Math.max(holdUntil, now + ms);
        reason = why;
    }

    private static long settleUntil;
    private static long saidAt;

    /** The server just set your position (a warp landing or a setback): wait 2-4 ticks, like a player reorienting. */
    public static void serverMoved() {
        settleUntil = System.currentTimeMillis() + 100L + (long) (Math.random() * 100.0);
    }

    /** Start of every client tick, before the game reads the keys: no walking while a menu is open. */
    public static void startTick(Minecraft mc) {
        if (mc.player == null || mc.gui.screen() == null || !com.ryclient.fish.config.ModConfig.get().failsafe.guardMenuKeys || !Failsafes.watching()) {
            return;
        }
        var o = mc.options;
        for (net.minecraft.client.KeyMapping k : new net.minecraft.client.KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint}) {
            k.setDown(false);
        }
    }
}
