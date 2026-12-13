package com.altarmacro.fish.ui;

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


import com.altarmacro.fish.core.AutomationState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Theme {
    static final int BACKGROUND_RGB = 987929;
    static final int BACKGROUND = -183561447;
    static final int SIDEBAR = -1476395008;
    static final int PAGE_SHADE = 939524096;
    static final int TEXT_PANEL = -1275068416;
    static final int SURFACE = -1005183962;
    static final int SURFACE_HOVER = -601213370;
    static final int BORDER = 654311423;
    static final int DIVIDER = 520093695;
    static final int TRACK = -14012100;
    static final int TEXT = -854793;
    static final int MUTED = -7497819;
    static final int INK = -16052717;
    static final int OFF = -9735038;
    static final int ACCENT = -13058568;
    static final int BLUE = -10443270;
    static final int GREEN = -11870592;
    static final int YELLOW = -340971;
    static final int RED = -495247;
    static final int ORANGE = -290244;

    private Theme() {
    }

    static int stateColor(boolean var0, AutomationState var1) {
        if (!var0) {
            return -9735038;
        } else {
            return switch (var1) {
                case IDLE, CASTING -> -10443270;
                case WAITING_FOR_BITE -> -11870592;
                case REELING -> -340971;
                case COMBAT_SWEEP -> -495247;
                case PAUSED -> -290244;
                default -> throw new MatchException((String)null, (Throwable)null);
            };
        }
    }

    static int alpha(int var0, int var1) {
        return var1 << 24 | var0 & 16777215;
    }

    static void panel(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5) {
        var0.fill(var1 + 1, var2, var1 + var3 - 1, var2 + var4, var5);
        var0.fill(var1, var2 + 1, var1 + 1, var2 + var4 - 1, var5);
        var0.fill(var1 + var3 - 1, var2 + 1, var1 + var3, var2 + var4 - 1, var5);
    }

    static void border(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5) {
        var0.fill(var1 + 1, var2, var1 + var3 - 1, var2 + 1, var5);
        var0.fill(var1 + 1, var2 + var4 - 1, var1 + var3 - 1, var2 + var4, var5);
        var0.fill(var1, var2 + 1, var1 + 1, var2 + var4 - 1, var5);
        var0.fill(var1 + var3 - 1, var2 + 1, var1 + var3, var2 + var4 - 1, var5);
    }

    static void shadow(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
        for (int var5 = 1; var5 <= 3; var5++) {
            border(var0, var1 - var5, var2 - var5, var3 + 2 * var5, var4 + 2 * var5, 72 - var5 * 18 << 24);
        }
    }

    static void badge(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5) {
        int var6 = var1.width(var2) + 10;
        panel(var0, var3 - var6, var4, var6, 13, alpha(var5, 56));
        border(var0, var3 - var6, var4, var6, 13, alpha(var5, 176));
        var0.text(var1, var2, var3 - var6 + 5, var4 + 3, var5, false);
    }

    static void bar(GuiGraphicsExtractor var0, int var1, int var2, int var3, float var4, int var5) {
        panel(var0, var1, var2, var3, 4, -14012100);
        int var6 = Math.round(var3 * Math.clamp(var4, 0.0F, 1.0F));
        if (var6 > 2) {
            panel(var0, var1, var2, var6, 4, var5);
            var0.fill(var1 + 1, var2, var1 + var6 - 1, var2 + 1, 1358954495);
        }
    }

    static void tile(GuiGraphicsExtractor var0, Font var1, int var2, int var3, int var4, int var5, String var6, String var7, int var8) {
        panel(var0, var2, var3, var4, var5, -1005183962);
        var0.fill(var2, var3 + 3, var2 + 2, var3 + var5 - 3, var8);
        int var9 = var3 + (var5 - 19) / 2;
        var0.text(var1, fit(var1, var6, var4 - 10), var2 + 6, var9, -7497819, false);
        var0.text(var1, fit(var1, var7, var4 - 10), var2 + 6, var9 + 11, -854793);
    }

    static String fit(Font var0, String var1, int var2) {
        return var0.width(var1) <= var2 ? var1 : var0.plainSubstrByWidth(var1, var2 - var0.width("..")) + "..";
    }

    static String capitalize(String var0) {
        return var0.isEmpty() ? var0 : Character.toUpperCase(var0.charAt(0)) + var0.substring(1);
    }
}
