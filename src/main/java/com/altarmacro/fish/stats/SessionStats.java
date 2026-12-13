package com.altarmacro.fish.stats;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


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
