package com.ryclient.fish.stats;

import java.util.Locale;

public final class SessionStats {
    private int bites;
    private int kills;
    private long activeTicks;

    public void addBite() {
        this.bites++;
    }

    public void addKill() {
        this.kills++;
    }

    public void tickActive() {
        this.activeTicks++;
    }

    public void reset() {
        this.bites = 0;
        this.kills = 0;
        this.activeTicks = 0L;
    }

    public int bites() {
        return this.bites;
    }

    public int kills() {
        return this.kills;
    }

    public String activeTime() {
        long var1 = this.activeTicks / 20L;
        return String.format(Locale.US, "%d:%02d:%02d", var1 / 3600L, var1 / 60L % 60L, var1 % 60L);
    }

    public String bitesPerHour() {
        return this.activeTicks < 1200L ? "-" : Long.toString(Math.round(this.bites * 72000.0 / this.activeTicks));
    }

    public String summary() {
        return String.format(Locale.US, "Catches: %d | Defeated (estimated): %d | Active time: %s", this.bites, this.kills, this.activeTime());
    }
}
