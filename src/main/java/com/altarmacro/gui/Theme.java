package com.altarmacro.gui;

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


public final class Theme {
    private Theme() {
    }

    private static MacroConfig cfg() {
        return AltarMacroClient.config();
    }

    public static float hue() {
        MacroConfig var0 = cfg();
        return var0 == null ? 28.0F : var0.themeHue;
    }

    public static float sat() {
        MacroConfig var0 = cfg();
        return var0 == null ? 0.62F : var0.themeSat;
    }

    public static float val() {
        MacroConfig var0 = cfg();
        return var0 == null ? 0.98F : var0.themeVal;
    }

    private static int opacity() {
        MacroConfig var0 = cfg();
        return var0 == null ? 94 : Math.max(30, Math.min(100, var0.panelOpacity));
    }

    public static int hsv(float var0, float var1, float var2) {
        var0 = (var0 % 360.0F + 360.0F) % 360.0F;
        float var3 = var2 * var1;
        float var4 = var3 * (1.0F - Math.abs(var0 / 60.0F % 2.0F - 1.0F));
        float var5 = var2 - var3;
        float var6;
        float var7;
        float var8;
        if (var0 < 60.0F) {
            var6 = var3;
            var7 = var4;
            var8 = 0.0F;
        } else if (var0 < 120.0F) {
            var6 = var4;
            var7 = var3;
            var8 = 0.0F;
        } else if (var0 < 180.0F) {
            var6 = 0.0F;
            var7 = var3;
            var8 = var4;
        } else if (var0 < 240.0F) {
            var6 = 0.0F;
            var7 = var4;
            var8 = var3;
        } else if (var0 < 300.0F) {
            var6 = var4;
            var7 = 0.0F;
            var8 = var3;
        } else {
            var6 = var3;
            var7 = 0.0F;
            var8 = var4;
        }

        return Math.round((var6 + var5) * 255.0F) << 16 | Math.round((var7 + var5) * 255.0F) << 8 | Math.round((var8 + var5) * 255.0F);
    }

    private static int mix(int var0, int var1, float var2) {
        int var3 = Math.round((var0 >> 16 & 0xFF) * (1.0F - var2) + (var1 >> 16 & 0xFF) * var2);
        int var4 = Math.round((var0 >> 8 & 0xFF) * (1.0F - var2) + (var1 >> 8 & 0xFF) * var2);
        int var5 = Math.round((var0 & 0xFF) * (1.0F - var2) + (var1 & 0xFF) * var2);
        return var3 << 16 | var4 << 8 | var5;
    }

    private static int argb(int var0, int var1) {
        return Math.max(0, Math.min(255, var0)) << 24 | var1 & 16777215;
    }

    public static float bgHue() {
        MacroConfig var0 = cfg();
        return var0 == null ? 22.0F : var0.bgHue;
    }

    public static float bgSat() {
        MacroConfig var0 = cfg();
        return var0 == null ? 0.2F : var0.bgSat;
    }

    public static float bgLight() {
        MacroConfig var0 = cfg();
        return var0 == null ? 1.0F : var0.bgLight;
    }

    private static int tinted(int var0) {
        float var1 = Math.max(0.0F, Math.min(1.0F, var0 / 255.0F * bgLight()));
        return hsv(bgHue(), bgSat(), var1);
    }

    public static int accentRgb() {
        return hsv(hue(), sat(), val());
    }

    public static boolean gradient() {
        MacroConfig var0 = cfg();
        return var0 != null && var0.gradient;
    }

    public static int accent2Rgb() {
        MacroConfig var0 = cfg();
        return var0 == null ? hsv(12.0F, 0.7F, 0.95F) : hsv(var0.themeHue2, var0.themeSat2, var0.themeVal2);
    }

    public static int accentAt(float var0, int var1) {
        return !gradient() ? accent(var1) : argb(var1, mix(accentRgb(), accent2Rgb(), Math.max(0.0F, Math.min(1.0F, var0))));
    }

    public static int onAccent() {
        int var0 = gradient() ? mix(accentRgb(), accent2Rgb(), 0.5F) : accentRgb();
        double var1 = (0.299 * (var0 >> 16 & 0xFF) + 0.587 * (var0 >> 8 & 0xFF) + 0.114 * (var0 & 0xFF)) / 255.0;
        return var1 > 0.6 ? -15461607 : -1;
    }

    public static float[] rgbToHsv(int var0) {
        float var1 = (var0 >> 16 & 0xFF) / 255.0F;
        float var2 = (var0 >> 8 & 0xFF) / 255.0F;
        float var3 = (var0 & 0xFF) / 255.0F;
        float var4 = Math.max(var1, Math.max(var2, var3));
        float var5 = Math.min(var1, Math.min(var2, var3));
        float var6 = var4 - var5;
        float var7 = 0.0F;
        if (var6 > 0.0F) {
            if (var4 == var1) {
                var7 = 60.0F * ((var2 - var3) / var6 % 6.0F);
            } else if (var4 == var2) {
                var7 = 60.0F * ((var3 - var1) / var6 + 2.0F);
            } else {
                var7 = 60.0F * ((var1 - var2) / var6 + 4.0F);
            }
        }

        return new float[]{(var7 + 360.0F) % 360.0F, var4 == 0.0F ? 0.0F : var6 / var4, var4};
    }

    public static int accent() {
        return argb(255, accentRgb());
    }

    public static int accent(int var0) {
        return argb(var0, accentRgb());
    }

    public static int panel() {
        return argb(opacity() * 255 / 100, tinted(43));
    }

    public static int edge() {
        return argb(255, tinted(60));
    }

    public static int header() {
        return argb(255, tinted(28));
    }

    public static int backdrop() {
        return argb(Math.min(255, opacity() * 250 / 100 + 10), tinted(27));
    }

    public static int sidebar() {
        return argb(Math.min(255, opacity() * 255 / 100 + 10), tinted(20));
    }

    public static int active() {
        return argb(255, tinted(69));
    }

    public static int tabStrip() {
        return argb(255, tinted(18));
    }

    public static int toolbar() {
        return argb(255, tinted(38));
    }

    public static int field() {
        return argb(255, tinted(24));
    }

    public static int hsvArgb(float var0, float var1, float var2) {
        return argb(255, hsv(var0, var1, var2));
    }
}
