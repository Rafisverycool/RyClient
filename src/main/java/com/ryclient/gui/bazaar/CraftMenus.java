package com.ryclient.gui.bazaar;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.bazaar.craft.CraftPresets;
import com.ryclient.bazaar.finder.FlipFinder;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.FlatButton;
import com.ryclient.gui.GuiUtil;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Pop-up menus on the Bazaar craft page (presets, lists, amounts). */
public final class CraftMenus {
    private CraftMenus() {
    }

    static String volumeLabel(int var0) {
        return var0 == 5 ? "Custom filter" : FlipFinder.VOLUME_NAMES[Math.max(0, Math.min(FlipFinder.VOLUME_NAMES.length - 1, var0))];
    }

    static void openVolume(CraftScreen s, FlatButton var1) {
        openList(s, -4, var1, FlipFinder.VOLUME_NAMES);
    }

    static void openPresets(CraftScreen s, FlatButton var1) {
        if (s.openMenu == -2) {
            s.openMenu = -1;
        } else {
            s.menuOptions = new ArrayList<>(CraftPresets.builtIn().keySet());
            s.menuOptions.addAll(s.cfg().craft.presets.keySet());
            s.menuOptions.add("+ Save current queue");
            s.openMenu = -2;
            s.menuW = 190;
            s.menuX = var1.getX() + var1.getWidth() - s.menuW;
            s.menuY = var1.getY() + var1.getHeight() + 2;
        }
    }

    static void openList(CraftScreen s, int var1, FlatButton var2, String[] var3) {
        if (s.openMenu == var1) {
            s.openMenu = -1;
        } else {
            s.menuOptions = List.of(var3);
            s.openMenu = var1;
            s.menuW = Math.max(var2.getWidth(), 120);
            s.menuX = var2.getX() + var2.getWidth() - s.menuW;
            s.menuY = var2.getY() + var2.getHeight() + 2;
        }
    }

    static void openAmount(CraftScreen s, int var1, FlatButton var2) {
        if (s.openMenu == var1) {
            s.openMenu = -1;
        } else {
            s.menuOptions = List.of(MacroConfig.CraftItem.AMOUNT_NAMES);
            s.openMenu = var1;
            s.menuW = 150;
            s.menuX = var2.getX();
            s.menuY = var2.getY() + var2.getHeight() + 2;
        }
    }

    static boolean clickMenu(CraftScreen s, double var1, double var3, int var5) {
        int var6 = (int)((var3 - s.menuY - 3.0) / 16.0);
        boolean var7 = var1 >= s.menuX && var1 < s.menuX + s.menuW && var3 >= s.menuY && var3 < s.menuY + s.menuOptions.size() * 16 + 6;
        int var8 = s.openMenu;
        s.openMenu = -1;
        if (var7 && var6 >= 0 && var6 < s.menuOptions.size()) {
            GuiUtil.clickSound();
            String var9 = s.menuOptions.get(var6);
            if (var8 != -4 && var8 != -5) {
                if (var8 == -3) {
                    int var13 = var6 == 0 ? 0 : (var6 == 1 ? 1 : Math.max(1, s.cfg().craft.unparkCustom));
                    Minecraft var11 = Minecraft.getInstance();
                    var11.gui.setScreen(null);
                    RyClient.craft().unpark(var11, var13);
                    return true;
                } else {
                    if (var8 == -2) {
                        if (var9.startsWith("+ ")) {
                            String var10 = CraftPresets.saveCurrent(s.cfg());
                            s.presetNote = var10 == null ? "Queue is empty, nothing to save." : "Saved \"" + var10 + "\"";
                        } else if (var5 == 1 && !CraftPresets.isBuiltIn(var9)) {
                            s.cfg().craft.presets.remove(var9);
                            s.cfg().save();
                            s.presetNote = "Deleted \"" + var9 + "\"";
                        } else {
                            CraftPresets.load(s.cfg(), var9);
                            s.presetNote = "Loaded \"" + var9 + "\"";
                            s.loadPlans();
                        }
                    } else if (var8 >= 0 && var8 < s.cfg().craft.items.size()) {
                        MacroConfig.CraftItem var12 = s.cfg().craft.items.get(var8);
                        var12.amountMode = var6;
                        if (var6 == 0 && var12.crafts <= 0) {
                            var12.crafts = s.cfg().craft.defaultAmount > 0 ? s.cfg().craft.defaultAmount : 1000;
                        }

                        s.cfg().save();
                    }

                    s.rebuild();
                    return true;
                }
            } else {
                if (var8 == -4) {
                    s.cfg().craft.flipVolume = var6;
                } else {
                    s.cfg().craft.flipSort = var6;
                }

                s.cfg().save();
                s.flipScroll = 0;
                s.rebuild();
                return true;
            }
        } else {
            return true;
        }
    }

    static void drawMenu(CraftScreen s, GuiGraphicsExtractor var1, int var2, int var3) {
        if (s.openMenu != -1) {
            var1.nextStratum();
            int var4 = s.menuOptions.size() * 16 + 6;
            GuiUtil.roundedPanel(var1, s.menuX, s.menuY, s.menuW, var4, 6, Theme.toolbar(), Theme.edge());
            int var5 = s.openMenu >= 0 && s.openMenu < s.cfg().craft.items.size()
                ? s.cfg().craft.items.get(s.openMenu).amountMode
                : (s.openMenu == -4 ? s.cfg().craft.flipVolume : (s.openMenu == -5 ? s.cfg().craft.flipSort : -1));

            for (int var6 = 0; var6 < s.menuOptions.size(); var6++) {
                int var7 = s.menuY + 3 + var6 * 16;
                String var8 = s.menuOptions.get(var6);
                boolean var9 = var2 >= s.menuX && var2 < s.menuX + s.menuW && var3 >= var7 && var3 < var7 + 16;
                if (var9) {
                    GuiUtil.roundedRect(var1, s.menuX + 3, var7, s.menuW - 6, 16, 4, Theme.accent(64));
                }

                boolean var10 = s.openMenu == -2 && !var8.startsWith("+ ") && !CraftPresets.isBuiltIn(var8);
                int var11 = var8.startsWith("+ ") ? Theme.accent() : (var6 == var5 ? Theme.accent() : -263170);
                var1.text(
                    s.font(),
                    s.font().plainSubstrByWidth((var6 == var5 ? "✓ " : "") + var8, s.menuW - (var10 ? 40 : 14)),
                    s.menuX + 8,
                    var7 + 4,
                    var11,
                    false
                );
                if (var10) {
                    var1.text(s.font(), "saved", s.menuX + s.menuW - 8 - s.font().width("saved"), var7 + 4, -5198146, false);
                }
            }

            if (s.openMenu == -2) {
                String var12 = "right-click a saved one to delete it";
                var1.text(s.font(), var12, s.menuX + s.menuW - s.font().width(var12), s.menuY + var4 + 3, -5198146, false);
            }
        }
    }
}
