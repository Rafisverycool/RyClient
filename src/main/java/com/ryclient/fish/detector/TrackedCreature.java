package com.ryclient.fish.detector;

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
