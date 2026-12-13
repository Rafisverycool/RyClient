package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.Tabs.*;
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

/** The tab picker dropdown. */
public final class TabPicker {
    private TabPicker() {
    }

    static int pickW() {
        return Math.max(Tabs.SIDEBAR_W, 140);
    }

    public static int leftEdge() {
        return Tabs.picker ? pickW() : Tabs.SIDEBAR_W;
    }

    static List<Tabs.PickRow> pickRows() {
        ArrayList var0 = new ArrayList();
        var0.add(new Tabs.PickRow("RyClient", null));

        for (Tabs.Tab var4 : new Tabs.Tab[]{Tabs.Tab.HOME, Tabs.Tab.MODULES, Tabs.Tab.SETTINGS, Tabs.Tab.FAILSAFES}) {
            var0.add(new Tabs.PickRow(null, var4));
        }

        for (ModulesScreen.Group var12 : ModulesScreen.GROUPS) {
            var0.add(new Tabs.PickRow(var12.name(), null));

            for (Tabs.Tab var8 : var12.tabs()) {
                var0.add(new Tabs.PickRow(null, var8));
            }
        }

        return var0;
    }

    static int rowH(Tabs.PickRow var0) {
        return var0.tab() == null ? 16 : 20;
    }

    static void drawPicker(GuiGraphicsExtractor var0, Font var1, Tabs.Tab var2, int var3, int var4, int var5) {
        int var6 = pickW();
        var0.nextStratum();
        var0.fill(0, 0, var6, var3, Theme.sidebar() | 0xFF000000);
        var0.fill(var6, 0, var6 + 1, var3, Theme.edge());
        boolean var7 = var4 < var6 && var5 >= 6 && var5 < 24;
        GuiUtil.roundedRect(var0, 4, 6, var6 - 8, 18, 6, var7 ? 822083583 : 419430399);
        var0.text(var1, "«  Back to tabs", 12, 11, var7 ? -593430 : -5002850, false);
        GuiUtil.roundedRect(var0, 4, 30, var6 - 8, 20, 6, Theme.active());
        var0.text(var1, "All modules", 12, 36, Theme.accent(), false);
        var0.text(var1, "Esc", var6 - 10 - var1.width("Esc"), 36, -5002850, false);
        List<Tabs.PickRow> var8 = pickRows();
        int var9 = 0;

        for (Tabs.PickRow var11 : var8) {
            var9 += rowH(var11);
        }

        int var20 = var3 - 56 - 6;
        Tabs.pickScroll = Math.max(0.0, Math.min(Tabs.pickScroll, (double)Math.max(0, var9 - var20)));
        var0.enableScissor(0, 56, var6, var3 - 6);
        MacroConfig var21 = RyClient.config();
        int var12 = 56 - (int)Tabs.pickScroll;

        for (Tabs.PickRow var14 : var8) {
            if (var14.tab() == null) {
                var0.text(var1, var14.head().toUpperCase(Locale.ROOT), 10, var12 + 5, -8948865, false);
            } else {
                Tabs.Tab var15 = var14.tab();
                boolean var16 = ModulesScreen.visible(var15);
                boolean var17 = var4 < var6 && var5 >= var12 && var5 < var12 + 20 && var5 >= 56;
                if (var15 == var2) {
                    GuiUtil.roundedRect(var0, 4, var12, var6 - 8, 18, 5, Theme.active());
                } else if (var17) {
                    GuiUtil.roundedRect(var0, 4, var12, var6 - 8, 18, 5, 620756991);
                }

                var0.item(var15.icon, 8, var12 + 1);
                var0.text(var1, var1.plainSubstrByWidth(var15.title, var6 - 50), 28, var12 + 5, var16 ? -593430 : -5002850, false);
                boolean var18 = var21 != null && var21.closedTabs.contains(var15.name());
                String var19 = !var16 ? "off" : (var18 ? "+" : "●");
                var0.text(var1, var19, var6 - 10 - var1.width(var19), var12 + 5, !var16 ? -8948865 : (var18 ? -5002850 : Theme.accent()), false);
            }

            var12 += rowH(var14);
        }

        var0.disableScissor();
        if (var9 > var20) {
            int var22 = Math.max(16, var20 * var20 / var9);
            int var23 = 56 + (int)((var20 - var22) * Tabs.pickScroll / (var9 - var20));
            GuiUtil.roundedRect(var0, var6 - 3, var23, 2, var22, 1, 1358954495);
        }
    }

    static void pickClick(double var0, double var2, Tabs.Tab var4) {
        if (var2 >= 6.0 && var2 < 24.0) {
            GuiUtil.clickSound();
            Tabs.picker = false;
        } else if (!(var2 < 56.0)) {
            int var5 = 56 - (int)Tabs.pickScroll;

            for (Tabs.PickRow var7 : pickRows()) {
                int var8 = rowH(var7);
                if (var7.tab() != null && var2 >= var5 && var2 < var5 + var8) {
                    GuiUtil.clickSound();
                    Tabs.Tab var9 = var7.tab();
                    MacroConfig var10 = RyClient.config();
                    if (!ModulesScreen.visible(var9)) {
                        ModulesScreen.setModule(var10, var9, true);
                    }

                    Tabs.picker = false;
                    Tabs.open(var9, null);
                    return;
                }

                var5 += var8;
            }
        }
    }

    public static boolean scroll(double var0, double var2, double var4) {
        if (Tabs.picker && !(var0 >= pickW())) {
            Tabs.pickScroll = Math.max(0.0, Tabs.pickScroll - var4 * 20.0 * 2.0);
            return true;
        } else {
            return false;
        }
    }
}
