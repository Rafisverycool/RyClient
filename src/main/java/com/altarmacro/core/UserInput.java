package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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
