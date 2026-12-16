package com.ryclient;

import com.ryclient.core.HandsOff;
import com.ryclient.core.MacroConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;

/**
 * Lets go of the mouse by itself:
 *  - when a macro starts (with "Leave my mouse alone while running" on), and grabs it back when the macro stops,
 *    but only if it was the one that let go and you're still in the game
 *  - when you tab out of the game (with "Free the mouse when tabbed out" on). Normally the pause menu does this, but
 *    while a macro runs there's no pause menu, so the cursor stayed locked to the game window
 * The release here doesn't move the cursor to the middle of the game window (vanilla does), so tabbing out doesn't
 * pull your cursor back onto the game.
 */
public final class MouseFree {
    /** Read by MouseHandlerMixin: release without moving the cursor. */
    public static boolean quiet;
    private static boolean wasRunning;
    private static boolean freedForMacro;

    private MouseFree() {
    }

    public static void tick(Minecraft mc) {
        MacroConfig c = RyClient.config();
        if (c == null) {
            return;
        }
        MouseHandler m = mc.mouseHandler;
        // any macro: mining, foraging, fishing, altar, recordings... (HandsOff.macroRunning only counts altar/craft)
        boolean running = com.ryclient.core.Failsafes.watching();
        if (running && !wasRunning && c.handsOff && m.isMouseGrabbed()) {
            release(mc);
            freedForMacro = true;
        }
        // macro stopped: grab the mouse back, whether the macro let go of it or you did (the release key) while it
        // ran. Only in the game window with no menu open; tabbed out it grabs once you click back in (vanilla)
        if (!running && wasRunning && (freedForMacro || RyClient.mouseFree)) {
            freedForMacro = false;
            RyClient.mouseFree = false;
            if (mc.isWindowActive() && mc.gui.screen() == null && !m.isMouseGrabbed()) {
                m.grabMouse();
            }
        }
        wasRunning = running;
        if (c.ungrabOnTabOut && !mc.isWindowActive() && m.isMouseGrabbed()) {
            release(mc);
        }
    }

    public static void release(Minecraft mc) {
        quiet = true;
        try {
            mc.mouseHandler.releaseMouse();
        } finally {
            quiet = false;
        }
    }
}
