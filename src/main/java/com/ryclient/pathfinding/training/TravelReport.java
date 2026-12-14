package com.ryclient.pathfinding.training;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The movers (/h goto, AOTV, air) tell the trainer what went wrong here. Only counted while /h goto random is
 * running; otherwise these do nothing.
 */
public final class TravelReport {
    private TravelReport() {
    }

    /** A mover stopped and said why (null reason = it finished). */
    /** The last reason any mover gave for stopping. */
    public static String lastStop;

    public static void stopped(String why) {
        lastStop = why;
        GotoTrainer.noteStop(why);
    }

    /** Flying hit trouble here (blocked, roof, had to drop and walk). */
    public static void airTrouble(String what) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            GotoRunLog.note("air trouble: " + what);
            GotoMemory.airFailed(p.position());
        }
    }

    /** A ground AOTV teleport didn't happen or went off the path here. */
    public static void aotvTrouble(String what) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p != null) {
            GotoRunLog.note("aotv trouble: " + what);
            GotoMemory.aotvFailed(p.position());
        }
    }

    static Vec3 here() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? Vec3.ZERO : p.position();
    }
}
