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


import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Cozy {
    public static final String[] AMBIENCE = new String[]{"Embers", "Snow", "Fireflies", "None", "Petals", "Stars"};
    public static final String[] PRESETS = new String[]{
        "Hearth", "Neon Night", "Plum & Peach", "Slate Board", "Sunset", "Aurora", "Cocoa", "Moss", "Rose", "Lavender", "Midnight"
    };
    private static final float[][] PRESET_VALUES = new float[][]{
        {28.0F, 0.62F, 0.98F, 12.0F, 0.7F, 0.95F, 22.0F, 0.2F, 1.0F, 100.0F, 0.0F, 94.0F},
        {192.0F, 0.72F, 0.98F, 282.0F, 0.68F, 0.98F, 226.0F, 0.48F, 0.85F, 160.0F, 1.0F, 98.0F},
        {30.0F, 0.4F, 0.96F, 18.0F, 0.45F, 0.94F, 252.0F, 0.36F, 1.85F, 170.0F, 0.0F, 100.0F},
        {174.0F, 0.7F, 0.9F, 318.0F, 0.45F, 0.98F, 228.0F, 0.32F, 1.15F, 60.0F, 1.0F, 100.0F},
        {28.0F, 0.75F, 0.98F, 330.0F, 0.6F, 0.98F, 280.0F, 0.3F, 0.85F, 140.0F, 1.0F, 96.0F},
        {160.0F, 0.65F, 0.92F, 200.0F, 0.7F, 0.98F, 205.0F, 0.4F, 0.8F, 140.0F, 1.0F, 96.0F},
        {30.0F, 0.45F, 0.86F, 18.0F, 0.55F, 0.8F, 20.0F, 0.34F, 0.9F, 100.0F, 0.0F, 94.0F},
        {95.0F, 0.42F, 0.82F, 140.0F, 0.4F, 0.8F, 85.0F, 0.2F, 0.9F, 100.0F, 0.0F, 94.0F},
        {345.0F, 0.42F, 0.98F, 320.0F, 0.38F, 0.98F, 340.0F, 0.16F, 1.0F, 120.0F, 1.0F, 94.0F},
        {265.0F, 0.36F, 0.98F, 230.0F, 0.4F, 0.98F, 260.0F, 0.16F, 1.0F, 120.0F, 1.0F, 94.0F},
        {212.0F, 0.5F, 0.96F, 250.0F, 0.5F, 0.96F, 222.0F, 0.32F, 0.8F, 100.0F, 0.0F, 94.0F}
    };

    private Cozy() {
    }

    private static MacroConfig cfg() {
        return AltarMacroClient.config();
    }

    public static void applyPreset(int var0) {
        MacroConfig var1 = cfg();
        float[] var2 = PRESET_VALUES[var0];
        var1.themeHue = var2[0];
        var1.themeSat = var2[1];
        var1.themeVal = var2[2];
        var1.themeHue2 = var2[3];
        var1.themeSat2 = var2[4];
        var1.themeVal2 = var2[5];
        var1.bgHue = var2[6];
        var1.bgSat = var2[7];
        var1.bgLight = var2[8];
        var1.roundness = (int)var2[9];
        var1.gradient = var2[10] > 0.0F;
        var1.panelOpacity = (int)var2[11];
        var1.style = PRESETS[var0];
        MenuStyles.matchTheme();
        var1.save();
    }

    public static int currentPreset() {
        MacroConfig var0 = cfg();

        for (int var1 = 0; var1 < PRESET_VALUES.length; var1++) {
            float[] var2 = PRESET_VALUES[var1];
            if (Math.abs(var0.themeHue - var2[0]) < 0.5F
                && Math.abs(var0.themeSat - var2[1]) < 0.01F
                && Math.abs(var0.bgHue - var2[6]) < 0.5F
                && Math.abs(var0.bgSat - var2[7]) < 0.01F
                && Math.abs(var0.bgLight - var2[8]) < 0.01F
                && var0.gradient == var2[10] > 0.0F) {
                return var1;
            }
        }

        return -1;
    }

    public static float flicker() {
        if (!cfg().flicker) {
            return 1.0F;
        } else {
            double var0 = System.currentTimeMillis() / 1000.0;
            double var2 = Math.sin(var0 * 1.7) * 0.5 + Math.sin(var0 * 3.1 + 1.3) * 0.3 + Math.sin(var0 * 7.3 + 0.4) * 0.2;
            return (float)(0.875 + 0.125 * var2);
        }
    }

    public static void glow(GuiGraphicsExtractor var0, int var1, int var2, int var3, float var4) {
        int var5 = Math.round(cfg().glow / 100.0F * 85.0F * var4 * flicker());
        if (var5 > 0) {
            var0.fillGradient(var1, var3 / 2, var2, var3, 0, Theme.accent(Math.min(255, var5)));
        }
    }

    public static void ambience(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
        MacroConfig var5 = cfg();
        int var6 = var5.ambience;
        if (var6 == 4 || var6 == 5) {
            petalsOrStars(var0, var1, var2, var3, var4, var6 == 4, Math.max(0, Math.min(150, var5.ambienceAmount)));
        } else if (var6 >= 0 && var6 <= 2) {
            int var7 = Math.max(0, Math.min(150, var5.ambienceAmount));
            int var8 = Math.max(1, var3 - var1);
            int var9 = Math.max(1, var4 - var2);
            long var10 = System.currentTimeMillis();
            double var12 = var10 / 1000.0;

            for (int var14 = 0; var14 < var7; var14++) {
                long var15 = (var14 + 1) * 2654435761L;
                int var17 = (int)(var15 >>> 8 & 65535L);
                int var18 = (int)(var15 >>> 24 & 65535L);
                int var19 = (int)(var15 >>> 40 & 65535L);
                switch (var6) {
                    case 0:
                        float var34 = 14 + var17 % 22;
                        float var35 = var9 / var34;
                        float var37 = (float)((var12 + var19 / 37.0) % var35);
                        float var38 = var4 - var37 * var34;
                        float var40 = var1 + var18 % var8 + (float)Math.sin(var37 * 1.3 + var14) * 6.0F;
                        float var41 = 1.0F - var37 / var35;
                        int var43 = (int)(var41 * var41 * 200.0F);
                        if (var43 >= 8 && !(var38 < var2)) {
                            int var44 = var14 % 5 == 0 ? 2 : 1;
                            int var45 = var14 % 3 == 0 ? 16765562 : (var14 % 3 == 1 ? 16755022 : Theme.accentRgb());
                            var0.fill((int)var40, (int)var38, (int)var40 + var44, (int)var38 + var44, var43 << 24 | var45);
                        }
                        break;
                    case 1:
                        float var33 = 8 + var17 % 14;
                        float var21 = var9 / var33;
                        float var36 = (float)((var12 + var19 / 29.0) % var21);
                        float var23 = var2 + var36 * var33;
                        float var39 = var1 + var18 % var8 + (float)Math.sin(var36 * 0.9 + var14 * 0.7) * 10.0F;
                        float var25 = Math.min(1.0F, Math.min(var36, var21 - var36) / 1.5F);
                        int var42 = (int)(var25 * (var14 % 4 == 0 ? 220 : 150));
                        if (var42 >= 8) {
                            int var27 = var14 % 4 == 0 ? 2 : 1;
                            var0.fill((int)var39, (int)var23, (int)var39 + var27, (int)var23 + var27, var42 << 24 | 16052716);
                        }
                        break;
                    default:
                        double var20 = var17 / 65535.0;
                        double var22 = var18 / 65535.0;
                        double var24 = Math.sin(var12 * (0.11 + var19 % 7 * 0.02) + var14) * 0.08 + Math.sin(var12 * 0.37 + var14 * 2.1) * 0.03;
                        double var26 = Math.cos(var12 * (0.09 + var19 % 5 * 0.02) + var14 * 1.7) * 0.08;
                        int var28 = var1 + (int)(((var20 + var24) % 1.0 + 1.0) % 1.0 * var8);
                        int var29 = var2 + var9 / 3 + (int)(((var22 + var26) % 1.0 + 1.0) % 1.0 * var9 * 2.0 / 3.0);
                        double var30 = Math.sin(var12 * (0.8 + var19 % 9 * 0.15) + var14 * 3.3);
                        int var32 = (int)(Math.max(0.0, var30) * 230.0);
                        if (var32 >= 10) {
                            var0.fill(var28 - 1, var29 - 1, var28 + 2, var29 + 2, var32 / 5 << 24 | 15265914);
                            var0.fill(var28, var29, var28 + 1, var29 + 1, var32 << 24 | 16186032);
                        }
                }
            }
        }
    }

    /** Cherry petals drifting down and turning, or a slow twinkling star field. */
    private static void petalsOrStars(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean petals, int n) {
        int w = Math.max(1, x1 - x0);
        int h = Math.max(1, y1 - y0);
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < n; i++) {
            long r = (i + 1) * 2654435761L;
            int a = (int)(r >>> 8 & 65535L);
            int b = (int)(r >>> 24 & 65535L);
            int c = (int)(r >>> 40 & 65535L);
            if (petals) {
                float speed = 10 + a % 14;
                float life = (h + 20) / speed;
                float age = (float)((t + c / 31.0) % life);
                float y = y0 - 10 + age * speed;
                float sway = (float)Math.sin(age * 1.1 + i) * 14.0F;
                float x = x0 + b % w + sway;
                float spin = (float)Math.sin(age * 3.0 + i * 0.7);
                int alpha = (int)(Math.min(1.0F, Math.min(age, life - age) / 1.2F) * 200);
                if (alpha < 10) {
                    continue;
                }
                int col = i % 3 == 0 ? 0xFFC1D9 : (i % 3 == 1 ? 0xF7A8C4 : 0xFFE3EE);
                int pw = Math.abs(spin) > 0.5F ? 3 : 2;
                g.fill((int)x, (int)y, (int)x + pw, (int)y + 2, alpha << 24 | col);
                g.fill((int)x + 1, (int)y + 2, (int)x + 2, (int)y + 3, (alpha / 2) << 24 | col);
            } else {
                int x = x0 + a % w;
                int y = y0 + b % h;
                double tw = Math.sin(t * (0.6 + c % 11 * 0.12) + i * 1.9);
                int alpha = (int)(Math.max(0.0, tw) * 210);
                if (alpha < 10) {
                    continue;
                }
                int col = i % 5 == 0 ? Theme.accentRgb() : 0xF4F0FF;
                g.fill(x, y, x + 1, y + 1, alpha << 24 | col);
                if (i % 6 == 0 && alpha > 140) {
                    int s = alpha / 3 << 24 | col;
                    g.fill(x - 1, y, x, y + 1, s);
                    g.fill(x + 1, y, x + 2, y + 1, s);
                    g.fill(x, y - 1, x + 1, y, s);
                    g.fill(x, y + 1, x + 1, y + 2, s);
                }
            }
        }
    }

    /** A slow light that glides along the top bar's bottom edge. */
    public static void shimmer(GuiGraphicsExtractor g, int w) {
        MacroConfig c = cfg();
        if (c.visuals == null || !c.visuals.shimmer) {
            return;
        }
        double t = System.currentTimeMillis() / 1000.0;
        int y = 27;
        int span = Math.max(1, w - Tabs.SIDEBAR_W);
        int cx = Tabs.SIDEBAR_W + (int)((t * 0.18 % 1.0) * (span + 240)) - 120;
        for (int dx = -120; dx <= 120; dx += 2) {
            int x = cx + dx;
            if (x < Tabs.SIDEBAR_W || x >= w) {
                continue;
            }
            double k = 1.0 - Math.abs(dx) / 120.0;
            int a = (int)(k * k * 150 * flicker());
            if (a > 4) {
                g.fill(x, y, x + 2, y + 1, a << 24 | Theme.accentRgb());
            }
        }
    }

    /** A soft dark frame around the page, like the light only reaches the middle. */
    public static void vignette(GuiGraphicsExtractor g, int w, int h) {
        MacroConfig c = cfg();
        if (c.visuals == null || !c.visuals.vignette) {
            return;
        }
        int d = 26;
        for (int i = 0; i < d; i += 2) {
            int a = (int)(70 * Math.pow(1.0 - (double)i / d, 2.2));
            int col = a << 24;
            g.fill(i, i, w - i, i + 2, col);
            g.fill(i, h - i - 2, w - i, h - i, col);
            g.fill(i, i + 2, i + 2, h - i - 2, col);
            g.fill(w - i - 2, i + 2, w - i, h - i - 2, col);
        }
    }

    private static final int TRAIL = 18;
    private static final float[] TX = new float[TRAIL];
    private static final float[] TY = new float[TRAIL];
    private static final long[] TT = new long[TRAIL];
    private static int head;
    private static int lastMx = Integer.MIN_VALUE;
    private static int lastMy;

    /** Little embers that follow your cursor around Hearth's pages. */
    public static void sparkles(GuiGraphicsExtractor g, int mx, int my) {
        MacroConfig c = cfg();
        if (c.visuals == null || !c.visuals.sparkles) {
            return;
        }
        long now = System.currentTimeMillis();
        if (lastMx != Integer.MIN_VALUE && (Math.abs(mx - lastMx) + Math.abs(my - lastMy)) > 3) {
            head = (head + 1) % TRAIL;
            TX[head] = mx + (float)(Math.random() * 4 - 2);
            TY[head] = my + (float)(Math.random() * 4 - 2);
            TT[head] = now;
        }
        lastMx = mx;
        lastMy = my;
        for (int i = 0; i < TRAIL; i++) {
            long age = now - TT[i];
            if (TT[i] == 0 || age > 700) {
                continue;
            }
            float k = 1.0F - age / 700.0F;
            int a = (int)(k * k * 220);
            float y = TY[i] - age / 70.0F;
            int col = i % 3 == 0 ? Theme.accentRgb() : (i % 3 == 1 ? 0xFFD27A : 0xFFB46E);
            int s = k > 0.6F ? 2 : 1;
            g.fill((int)TX[i], (int)y, (int)TX[i] + s, (int)y + s, a << 24 | col);
        }
    }

    public static void pageBackground(GuiGraphicsExtractor var0, int var1, int var2) {
        MacroConfig var3 = cfg();
        if (var3.glowEverywhere) {
            glow(var0, Tabs.SIDEBAR_W, var1, var2, 0.6F);
        }

        if (var3.ambienceEverywhere) {
            ambience(var0, Tabs.SIDEBAR_W, 36, var1, var2);
        }
    }

    public static void candle(GuiGraphicsExtractor var0, int var1, int var2) {
        if (cfg().candle) {
            float var3 = flicker();
            double var4 = System.currentTimeMillis() / 1000.0;
            int var6 = (int)Math.round(Math.sin(var4 * 2.3) * 0.6 + Math.sin(var4 * 5.1) * 0.4);
            int var7 = Math.round(48.0F * var3);
            GuiUtil.roundedRect(var0, var1 - 4 + var6, var2 - 3, 18, 14, 7, var7 << 24 | 16757575);
            int var8 = 5 + Math.round(2.0F * var3);
            var0.fill(var1 + 4 + var6, var2 + 8 - var8, var1 + 6 + var6, var2 + 8, -19641);
            var0.fill(var1 + 4 + var6, var2 + 9 - var8, var1 + 6 + var6, var2 + 9 - var8 + 2, -3920);
            var0.fill(var1 + 3 + var6, var2 + 5, var1 + 7 + var6, var2 + 8, -26052);
            var0.fill(var1 + 4, var2 + 6, var1 + 6, var2 + 8, -2872);
            var0.fill(var1 + 4, var2 + 8, var1 + 6, var2 + 9, -12965342);
            GuiUtil.roundedRect(var0, var1 + 1, var2 + 9, 8, 11, 2, -1055793);
            var0.fill(var1 + 7, var2 + 10, var1 + 8, var2 + 19, -2569808);
            var0.fill(var1 + 2, var2 + 9, var1 + 4, var2 + 13, -462622);
            GuiUtil.roundedRect(var0, var1 - 2, var2 + 19, 14, 3, 1, Theme.accent(192));
        }
    }
}
