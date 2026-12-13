package com.ryclient.fish.core;

public enum AutomationState {
    IDLE("Idle"),
    CASTING("Casting"),
    WAITING_FOR_BITE("Waiting for a bite"),
    REELING("Reeling in"),
    COMBAT_SWEEP("Clearing mobs"),
    RETURNING("Walking back to your spot"),
    PAUSED("Paused");

    private final String label;

    private AutomationState(String nullxx) {
        this.label = nullxx;
    }

    public String label() {
        return this.label;
    }

    private static AutomationState[] $values() {
        return new AutomationState[]{IDLE, CASTING, WAITING_FOR_BITE, REELING, COMBAT_SWEEP, PAUSED};
    }
}
