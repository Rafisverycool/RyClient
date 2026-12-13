package com.ryclient.fish.detector;

public interface CreatureListener {
    default void onCreatureDetected(TrackedCreature var1) {
    }

    default void onCreatureDied(TrackedCreature var1) {
    }

    default void onCreatureLost(TrackedCreature var1) {
    }
}
