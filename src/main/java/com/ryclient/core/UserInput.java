package com.ryclient.core;

import net.minecraft.client.Minecraft;

public final class UserInput {
    private static volatile long last;
    private static volatile long lastTurn;
    private static volatile long lastPress;
    private static double moved;
    private static long movedAt;

    private UserInput() {
    }

    public static long lastPress() {
        return lastPress;
    }

    public static long lastTurn() {
        return lastTurn;
    }

    public static long last() {
        return last;
    }

    public static void press(int var0) {
        if (var0 == 1 && Minecraft.getInstance().gui.screen() == null) {
            last = lastPress = System.currentTimeMillis();
        }
    }

    public static void turned(double var0, double var2) {
        long var4 = System.currentTimeMillis();
        if (var4 - movedAt > 250L) {
            moved = 0.0;
        }

        movedAt = var4;
        moved = moved + (Math.abs(var0) + Math.abs(var2));
        if (moved > 2.0) {
            lastTurn = var4;
            last = var4;
        }
    }
}
