package com.altarmacro.fish.detector;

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
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.UUID;

public final class TrackedCreature {
    private final int entityId;
    private final UUID uuid;
    private final String name;
    private final OptionalInt level;
    private double health;
    private OptionalDouble maxHealth;

    TrackedCreature(int var1, UUID var2, CreatureNameParser.Parsed var3) {
        this.entityId = var1;
        this.uuid = var2;
        this.name = var3.name();
        this.level = var3.level();
        this.health = var3.health();
        this.maxHealth = var3.maxHealth();
    }

    public int entityId() {
        return this.entityId;
    }

    public UUID uuid() {
        return this.uuid;
    }

    public String name() {
        return this.name;
    }

    public OptionalInt level() {
        return this.level;
    }

    public double health() {
        return this.health;
    }

    public OptionalDouble maxHealth() {
        return this.maxHealth;
    }

    void update(CreatureNameParser.Parsed var1) {
        this.health = var1.health();
        if (var1.maxHealth().isPresent()) {
            this.maxHealth = var1.maxHealth();
        }
    }

    public String healthText() {
        String var1 = String.format(Locale.US, "%,.0f", this.health);
        return this.maxHealth.isPresent() ? var1 + " / " + String.format(Locale.US, "%,.0f", this.maxHealth.getAsDouble()) + " HP" : var1 + " HP";
    }

    public String describe() {
        String var1 = this.name;
        return var1 + (this.level.isPresent() ? " (Lv " + this.level.getAsInt() + ")" : "") + ", " + this.healthText();
    }
}
