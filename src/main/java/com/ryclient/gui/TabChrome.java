package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.Tabs.*;
import com.ryclient.keys.KeyHolder;
import com.ryclient.recorder.Recorder;
import com.ryclient.scheduler.Scheduler;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/** Draws the browser chrome: sidebar, tab strip and address bar. */
public final class TabChrome {
    private TabChrome() {
    }

    public static Tabs.Tab[] sidebar(Tabs.Tab var0) {
        MacroConfig var1 = RyClient.config();
        return Arrays.stream(Tabs.shown()).filter(var2 -> var2 == var0 || var1 == null || !var1.closedTabs.contains(var2.name())).toArray(Tabs.Tab[]::new);
    }

    public static boolean sideButton(int var0) {
        if (var0 == 3) {
            Tabs.back();
            return true;
        } else if (var0 == 4) {
            Tabs.forward();
            return true;
        } else {
            return false;
        }
    }

    static int addressX() {
        return Tabs.SIDEBAR_W + 10;
    }

    static int addressW(int var0) {
        return Math.max(80, var0 - addressX() - 190);
    }

    public static void drawBackground(GuiGraphicsExtractor var0, int var1, int var2) {
        var0.fill(0, 0, var1, var2, Theme.backdrop());
        Cozy.pageBackground(var0, var1, var2);
    }

    public static void drawChrome(GuiGraphicsExtractor var0, Font var1, Tabs.Tab var2, int var3, int var4, int var5, int var6) {
        Tabs.Tab[] var7 = sidebar(var2);
        boolean var8 = Tabs.SIDEBAR_W == 34;
        var0.fill(0, 0, Tabs.SIDEBAR_W, var4, Theme.sidebar());
        var0.fill(Tabs.SIDEBAR_W, 0, Tabs.SIDEBAR_W + 1, var4, Theme.edge());
        Matrix3x2fStack var9 = var0.pose();
        var0.item(Tabs.Tab.HOME.icon, var8 ? (Tabs.SIDEBAR_W - 16) / 2 : 9, 7);
        if (!var8) {
            var0.text(var1, "RyClient", 30, 11, Theme.accent(), true);
        }

        var0.fill(6, 29, Tabs.SIDEBAR_W - 6, 30, 419430399);
        int var10 = Arrays.asList(var7).indexOf(var2);
        if (var10 >= 0) {
            float var11 = 34 + var10 * 26;
            long var12 = System.nanoTime();
            float var14 = Math.min(0.1F, (float)(var12 - Tabs.lastFrame) / 1.0E9F);
            Tabs.lastFrame = var12;
            Tabs.hlY = Tabs.hlY < 0.0F ? var11 : Tabs.hlY + (var11 - Tabs.hlY) * Math.min(1.0F, var14 * 16.0F);
            if (Math.abs(var11 - Tabs.hlY) < 0.3F) {
                Tabs.hlY = var11;
            }

            int var15 = Math.round(Tabs.hlY);
            GuiUtil.roundedRect(var0, 4, var15, Tabs.SIDEBAR_W - 8, 24, 6, Theme.active());
            if (Theme.gradient()) {
                GuiUtil.accentRect(var0, 4, var15, Tabs.SIDEBAR_W - 8, 24, 6, 80);
            }

            var0.fill(1, var15 + 6, 3, var15 + 24 - 6, Theme.accent());
        }

        for (int var38 = 0; var38 < var7.length; var38++) {
            Tabs.Tab var40 = var7[var38];
            int var13 = 34 + var38 * 26;
            boolean var43 = var40 == var2;
            if (Tabs.dragging && var40 == Tabs.pressed) {
                GuiUtil.roundedPanel(var0, 3, var13 - 1, Tabs.SIDEBAR_W - 6, 26, 7, 822083583, Theme.accent());
            }

            boolean var45 = var5 >= 4 && var5 < Tabs.SIDEBAR_W - 4 && var6 >= var13 && var6 < var13 + 24;
            if (!var43 && var45) {
                GuiUtil.roundedRect(var0, 4, var13, Tabs.SIDEBAR_W - 8, 24, 6, 620756991);
            }

            int var16 = var8 ? (Tabs.SIDEBAR_W - 16) / 2 : 10;
            var0.item(var40.icon, var16, var13 + 4);
            if (!var8) {
                var0.text(var1, var1.plainSubstrByWidth(var40.title, Tabs.SIDEBAR_W - 40), 32, var13 + 8, var43 ? -593430 : -5002850, false);
                String var17 = var40 == Tabs.Tab.RECORDER && Recorder.recording()
                    ? "●"
                    : (
                        var40 == Tabs.Tab.RECORDER && Recorder.playing()
                            ? "▶"
                            : (
                                var40 == Tabs.Tab.SCHEDULER && Scheduler.running()
                                    ? "●"
                                    : (
                                        var40 == Tabs.Tab.KEYS && KeyHolder.heldCount() > 0
                                            ? String.valueOf(KeyHolder.heldCount())
                                            : (var40 == Tabs.Tab.ALTAR && RyClient.anyRunning() ? "●" : "")
                                    )
                            )
                    );
                if (!var17.isEmpty() && !var45) {
                    int var18 = var40 == Tabs.Tab.RECORDER && Recorder.recording() ? -2075061 : Theme.accent();
                    var0.text(var1, var17, Tabs.SIDEBAR_W - 12 - var1.width(var17), var13 + 8, var18, false);
                }
            }

            if (var45) {
                int var48 = Tabs.closeX();
                boolean var51 = Tabs.overClose(var5, var6, var13);
                if (var51) {
                    GuiUtil.roundedRect(var0, var48 - 2, var13 + 5, 14, 14, 4, 1090519039);
                }

                var0.text(var1, "✕", var48 + 1, var13 + 8, var51 ? -593430 : -5002850, false);
            }

            if (var8 && var45 && !var43) {
                int var49 = var1.width(var40.title) + 10;
                GuiUtil.roundedRect(var0, Tabs.SIDEBAR_W + 4, var13 + 4, var49, 16, 4, Theme.toolbar());
                var0.text(var1, var40.title, Tabs.SIDEBAR_W + 9, var13 + 8, -593430, false);
            }
        }

        int var39 = 34 + var7.length * 26 + 4;
        boolean var41 = var5 < Tabs.SIDEBAR_W && var6 >= var39 && var6 < var39 + 20;
        if (var41) {
            GuiUtil.roundedRect(var0, 4, var39, Tabs.SIDEBAR_W - 8, 20, 6, 620756991);
        }

        var0.text(var1, var8 ? "+" : "+  All modules", var8 ? Tabs.SIDEBAR_W / 2 - 3 : 12, var39 + 6, -5002850, false);
        if (!var8 && var4 - 60 > var39 + 24) {
            Cozy.candle(var0, Tabs.SIDEBAR_W - 22, var4 - 52);
        }

        boolean var42 = var5 < Tabs.SIDEBAR_W && var6 >= var4 - 26;
        if (var42) {
            GuiUtil.roundedRect(var0, 4, var4 - 24, Tabs.SIDEBAR_W - 8, 20, 6, 620756991);
        }

        String var44 = var8 ? "»" : "«  Collapse";
        var0.text(var1, var44, var8 ? Tabs.SIDEBAR_W / 2 - 3 : 12, var4 - 18, -5002850, false);
        if (Tabs.picker) {
            TabPicker.drawPicker(var0, var1, var2, var4, var5, var6);
        }

        var0.fill(Tabs.SIDEBAR_W + 1, 0, var3, 28, Theme.toolbar());
        var0.fill(Tabs.SIDEBAR_W + 1, 28, var3, 29, 1073741824);
        int var46 = addressX();
        int var47 = addressW(var3);
        byte var50 = 5;
        byte var52 = 18;
        boolean var19 = var5 >= var46 && var5 < var46 + var47 && var6 >= var50 && var6 < var50 + var52;
        boolean var20 = var2 == Tabs.Tab.HOME;
        boolean var21 = Tabs.focused && !var20;
        GuiUtil.roundedRect(var0, var46, var50, var47, var52, 9, var21 ? Theme.accent() : (var19 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var0, var46 + 1, var50 + 1, var47 - 2, var52 - 2, 8, Theme.field());
        Matrix3x2fStack var22 = var0.pose();
        var22.pushMatrix();
        var22.translate(var46 + 6, var50 + 2);
        var22.scale(1.6F, 1.6F);
        var0.text(var1, "⌕", 0, 0, -5002850, false);
        var22.popMatrix();
        int var23 = var46 + 22;
        if (var21) {
            TabSearch.drawQuery(var0, var1, var23, var50 + 5, var47 - 28, "Search pages, settings, modules or type a /command");
        } else {
            var0.text(var1, "Search", var23, var50 + 5, -2130706433, false);
        }

        boolean var24 = var5 >= var3 - 22 && var6 < 28;
        if (var24) {
            GuiUtil.roundedRect(var0, var3 - 21, var50, 18, 18, 9, -4045510);
        }

        var0.text(var1, "✕", var3 - 15, var50 + 5, var24 ? -1 : -5002850, false);
        int var25 = var3 - 28;
        Minecraft var26 = Minecraft.getInstance();
        if (var26.player != null) {
            var25 -= 14;
            PlayerFaceExtractor.extractRenderState(var0, var26.player.getSkin(), var25, var50 + 2, 14);
        }

        String var27 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        var25 -= var1.width(var27) + 6;
        var0.text(var1, var27, var25, var50 + 5, -593430, false);
        String var28 = null;
        int var29 = -5002850;
        if (Recorder.recording()) {
            var28 = "● REC " + Recorder.clock(Recorder.recordTicks());
            var29 = -2075061;
        } else if (Recorder.playing()) {
            var28 = "▶ " + Recorder.playingName();
            var29 = Theme.accent();
        } else if (RyClient.anyRunning()) {
            var28 = "● Macro running";
            var29 = -8070750;
        } else if (KeyHolder.heldCount() > 0) {
            var28 = KeyHolder.heldCount() + " key" + (KeyHolder.heldCount() == 1 ? "" : "s") + " held";
            var29 = Theme.accent();
        }

        if (var28 != null) {
            var28 = var1.plainSubstrByWidth(var28, 96);
            int var30 = var1.width(var28) + 14;
            int var31 = var25 - 8 - var30;
            GuiUtil.roundedRect(var0, var31, var50 + 1, var30, 16, 8, 587202559);
            var0.text(var1, var28, var31 + 7, var50 + 5, var29, false);
        }

        if (Tabs.focused && !Tabs.suggestions.isEmpty()) {
            int var55 = Tabs.anchorX >= 0 ? Tabs.anchorX : var46;
            int var56 = Tabs.anchorX >= 0 ? Tabs.anchorY : var50 + var52 + 2;
            int var32 = Tabs.anchorX >= 0 ? Tabs.anchorW : var47;
            Tabs.dropX = var55;
            Tabs.dropY = var56;
            Tabs.dropW = var32;
            Tabs.dropH = Tabs.suggestions.size() * 18 + 8;
            GuiUtil.roundedPanel(var0, var55, var56, var32, Tabs.dropH, 8, Theme.toolbar(), Theme.edge());

            for (int var33 = 0; var33 < Tabs.suggestions.size(); var33++) {
                Tabs.Suggestion var34 = Tabs.suggestions.get(var33);
                int var35 = var56 + 4 + var33 * 18;
                boolean var36 = var5 >= var55 && var5 < var55 + var32 && var6 >= var35 && var6 < var35 + 18;
                if (var36) {
                    Tabs.selected = var33;
                }

                if (var33 == Tabs.selected) {
                    GuiUtil.roundedRect(var0, var55 + 4, var35, var32 - 8, 18, 5, Theme.accent(64));
                }

                var0.item(var34.icon(), var55 + 8, var35 + 1);
                var0.text(var1, var1.plainSubstrByWidth(var34.label(), var32 - 120), var55 + 30, var35 + 5, -593430, false);
                String var37 = var1.plainSubstrByWidth(var34.hint(), 90);
                var0.text(var1, var37, var55 + var32 - 10 - var1.width(var37), var35 + 5, -5002850, false);
            }
        } else {
            Tabs.dropW = 0;
        }

        Tabs.anchorX = -1;
    }
}
