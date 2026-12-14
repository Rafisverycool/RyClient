package com.ryclient.pathfinding.aotv;

import com.ryclient.fish.config.ModConfig;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Autoclicker timing for AOTV right-clicks: aims for the AOTV CPS setting, with each gap nudged randomly by up to the
 * randomness setting (bell-shaped, so most gaps sit near the average like a real hand).
 */
public final class ClickPacer {
    private long nextAt;

    public boolean ready() {
        return System.currentTimeMillis() >= this.nextAt;
    }

    public void clicked() {
        ModConfig.Rotation r = ModConfig.get().rotation;
        // never below 12 while flying: slower than that and you drop between teleports
        double cps = Math.max(12.0, Math.min(30.0, r.aotvCps));
        double spread = Math.max(0.0, Math.min(50.0, r.aotvCpsRandom)) / 100.0;
        double f = 1.0 + ThreadLocalRandom.current().nextGaussian() * spread * 0.5;
        f = Math.max(1.0 - spread, Math.min(1.0 + spread, f));
        long now = System.currentTimeMillis();
        long gap = Math.round(1000.0 / cps * f);
        // schedule from when this click was due, not from now: clicks can only land on game ticks (every 50 ms), and
        // counting from "now" rounded every gap up (12 cps came out as 8-10, unevenly). Due-time keeps the real
        // average on target; never more than one gap behind, so a pause doesn't turn into a burst.
        long from = this.nextAt <= 0L ? now : Math.max(this.nextAt, now - gap / 2);
        this.nextAt = from + gap;
    }

    public void reset() {
        this.nextAt = 0L;
    }
}
