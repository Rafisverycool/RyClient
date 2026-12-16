package com.ryclient.pathfinding.travel;

import com.ryclient.fish.config.ModConfig;
import java.util.HashMap;
import java.util.Map;

/**
 * Travel modes: which ways of getting around each module may use (air AOTV, ground AOTV, etherwarp, walk).
 * Saved in the main config as {@code travel}. Also remembers which module is moving right now, so shared code
 * (the walker's AOTV hops) can ask "is this allowed for whoever is walking?".
 */
public final class TravelModes {
    public enum Module {
        FORAGING("Foraging"), MINING("Mining"), COMMISSIONS("Commissions"), COMBAT("Combat"), FISHING("Fishing"), NPC("NPCs"),
        HUNTING("Hunting (catching)"), RECORDINGS("Recordings");

        public final String label;

        Module(String label) {
            this.label = label;
        }
    }

    public enum Mode { AIR, GROUND, ETHER, WALK }

    public static final String[] NAMES = {"Air AOTV", "Ground AOTV", "Etherwarp", "Walk"};

    /** Module name -> {air, ground, ether, walk}. */
    public Map<String, boolean[]> on = new HashMap<>();

    private static Module active;
    private static long activeAt;

    public boolean[] get(Module m) {
        if (this.on == null) {
            this.on = new HashMap<>();
        }
        boolean[] v = this.on.get(m.name());
        if (v == null || v.length != 4) {
            v = new boolean[]{true, true, true, true};
            this.on.put(m.name(), v);
        }
        return v;
    }

    public static boolean allows(Module m, Mode mode) {
        if (m == null) {
            return true;
        }
        ModConfig c = ModConfig.get();
        return c == null || c.travel == null || c.travel.get(m)[mode.ordinal()];
    }

    /** The module that is moving you right now (call every tick you move). */
    public static void using(Module m) {
        active = m;
        activeAt = System.currentTimeMillis();
    }

    /** The module that moved you in the last 0.5 s, or null. */
    public static Module now() {
        return System.currentTimeMillis() - activeAt < 500L ? active : null;
    }

    /** Allowed for whichever module moved you in the last 0.5 s (anything else, like /h goto, is always allowed). */
    public static boolean allowsNow(Mode mode) {
        return allows(System.currentTimeMillis() - activeAt < 500L ? active : null, mode);
    }
}
