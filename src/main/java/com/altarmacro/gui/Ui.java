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


import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Ui {
    public static final int TEXT = -724230;
    public static final int MUTED = -6382936;
    public static final int LINE = 587202559;
    private final List<Ui.Hit> hits = new ArrayList<>();
    private final Map<String, Float> anim = new HashMap<>();
    private long lastFrame = System.nanoTime();
    private float dt;
    private int clipY0 = Integer.MIN_VALUE;
    private int clipY1 = Integer.MAX_VALUE;

    public void begin() {
        this.hits.clear();
        long var1 = System.nanoTime();
        this.dt = Math.min(0.1F, (float)(var1 - this.lastFrame) / 1.0E9F);
        this.lastFrame = var1;
    }

    public void clip(int var1, int var2) {
        this.clipY0 = var1;
        this.clipY1 = var2;
    }

    public void unclip() {
        this.clipY0 = Integer.MIN_VALUE;
        this.clipY1 = Integer.MAX_VALUE;
    }

    public void hit(int var1, int var2, int var3, int var4, Runnable var5) {
        int var6 = Math.max(var2, this.clipY0);
        int var7 = Math.min(var2 + var4, this.clipY1);
        if (var7 > var6) {
            this.hits.add(new Ui.Hit(var1, var6, var3, var7 - var6, var5));
        }
    }

    public boolean click(double var1, double var3) {
        for (int var5 = this.hits.size() - 1; var5 >= 0; var5--) {
            if (this.hits.get(var5).contains(var1, var3)) {
                GuiUtil.clickSound();
                this.hits.get(var5).action().run();
                return true;
            }
        }

        return false;
    }

    public float ease(String var1, float var2) {
        float var3 = this.anim.getOrDefault(var1, var2);
        var3 += (var2 - var3) * Math.min(1.0F, this.dt * 14.0F);
        if (Math.abs(var2 - var3) < 0.002F) {
            var3 = var2;
        }

        this.anim.put(var1, var3);
        return var3;
    }

    public static boolean in(int var0, int var1, int var2, int var3, int var4, int var5) {
        return var0 >= var2 && var0 < var2 + var4 && var1 >= var3 && var1 < var3 + var5;
    }

    public static void section(GuiGraphicsExtractor var0, Font var1, String var2, int var3, int var4, int var5) {
        var0.text(var1, var2, var3, var4, -724230, false);
        int var6 = var3 + var1.width(var2) + 8;
        var0.fill(var6, var4 + 4, var3 + var5, var4 + 5, 587202559);
    }

    public static void card(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
        GuiUtil.roundedPanel(var0, var1, var2, var3, var4, 7, 1073741824 | Theme.field() & 16777215, 486539263);
    }

    public static void label(GuiGraphicsExtractor var0, Font var1, String var2, String var3, int var4, int var5, int var6) {
        var0.text(var1, var1.plainSubstrByWidth(var2, var6), var4, var5, -724230, false);
        if (var3 != null && !var3.isEmpty()) {
            var0.text(var1, var1.plainSubstrByWidth(var3, var6), var4, var5 + 12, -6382936, false);
        }
    }

    public void toggle(GuiGraphicsExtractor var1, String var2, int var3, int var4, boolean var5, Runnable var6) {
        float var7 = this.ease("sw:" + var2, var5 ? 1.0F : 0.0F);
        byte var8 = 24;
        byte var9 = 13;
        GuiUtil.roundedRect(var1, var3, var4, var8, var9, 6, 1090519039);
        if (var7 > 0.01F) {
            GuiUtil.roundedRect(var1, var3, var4, var8, var9, 6, Theme.accent(Math.round(255.0F * var7)));
        }

        int var10 = var3 + 1 + Math.round(11.0F * var7);
        GuiUtil.roundedRect(var1, var10, var4 + 1, 11, 11, 5, -724230);
        this.hit(var3 - 2, var4 - 2, var8 + 4, var9 + 4, var6);
    }

    public void button(
        GuiGraphicsExtractor var1,
        Font var2,
        String var3,
        String var4,
        int var5,
        int var6,
        int var7,
        int var8,
        int var9,
        int var10,
        boolean var11,
        Runnable var12
    ) {
        boolean var13 = in(var9, var10, var5, var6, var7, var8);
        float var14 = this.ease("bt:" + var3, var13 ? 1.0F : 0.0F);
        if (var11) {
            GuiUtil.accentRect(var1, var5, var6, var7, var8, Math.min(6, var8 / 2), 192 + Math.round(63.0F * var14));
        } else {
            GuiUtil.roundedRect(var1, var5, var6, var7, var8, Math.min(6, var8 / 2), blend(620756991, Theme.accent(96), var14));
        }

        String var15 = var2.plainSubstrByWidth(var4, var7 - 6);
        var1.text(var2, var15, var5 + (var7 - var2.width(var15)) / 2, var6 + (var8 - 8) / 2, var11 ? Theme.onAccent() : -724230, false);
        this.hit(var5, var6, var7, var8, var12);
    }

    public static void swatch(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4, int var5) {
        checker(var0, var1, var2, var3, var4);
        var0.fill(var1, var2, var1 + var3, var2 + var4, var5);
        var0.fill(var1, var2, var1 + var3, var2 + 1, 1090519039);
        var0.fill(var1, var2 + var4 - 1, var1 + var3, var2 + var4, 1090519039);
        var0.fill(var1, var2, var1 + 1, var2 + var4, 1090519039);
        var0.fill(var1 + var3 - 1, var2, var1 + var3, var2 + var4, 1090519039);
    }

    public static void checker(GuiGraphicsExtractor var0, int var1, int var2, int var3, int var4) {
        for (byte var5 = 0; var5 < var4; var5 = (byte)(var5 + 4)) {
            for (byte var6 = 0; var6 < var3; var6 = (byte)(var6 + 4)) {
                var0.fill(
                    var1 + var6,
                    var2 + var5,
                    var1 + Math.min(var3, var6 + 4),
                    var2 + Math.min(var4, var5 + 4),
                    (var6 + var5) / 4 % 2 == 0 ? -6645094 : -10855846
                );
            }
        }
    }

    public static int blend(int var0, int var1, float var2) {
        var2 = Math.max(0.0F, Math.min(1.0F, var2));
        int var3 = var0 >>> 24;
        int var4 = var0 >> 16 & 0xFF;
        int var5 = var0 >> 8 & 0xFF;
        int var6 = var0 & 0xFF;
        int var7 = var1 >>> 24;
        int var8 = var1 >> 16 & 0xFF;
        int var9 = var1 >> 8 & 0xFF;
        int var10 = var1 & 0xFF;
        return Math.round(var3 + (var7 - var3) * var2) << 24
            | Math.round(var4 + (var8 - var4) * var2) << 16
            | Math.round(var5 + (var9 - var5) * var2) << 8
            | Math.round(var6 + (var10 - var6) * var2);
    }

    public static String keyName(int var0) {
        if (var0 < 0) {
            return "None";
        } else {
            try {
                return Type.KEYBOARD.getOrCreate(var0).getDisplayName().getString();
            } catch (Exception var2) {
                return "Key " + var0;
            }
        }
    }

    public record Hit(int x, int y, int w, int h, Runnable action) {
        boolean contains(double var1, double var3) {
            return var1 >= this.x && var1 < this.x + this.w && var3 >= this.y && var3 < this.y + this.h;
        }
    }
}
