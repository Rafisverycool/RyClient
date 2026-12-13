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


import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class MenuStyles {
    public static final String[] IDS = new String[]{"wd", "leap", "eq", "pet", "ld"};
    private static MacroConfig.MenuLook clipboard;
    private static String copiedFrom;
    private static final Map<String, MacroConfig.MenuLook> LIVE = new HashMap<>();

    private MenuStyles() {
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    public static String name(String var0) {
        return switch (var0) {
            case "wd" -> "wardrobe";
            case "leap" -> "leap menu";
            case "eq" -> "equipment menu";
            case "ld" -> "loadout menu";
            default -> "pets menu";
        };
    }

    public static MacroConfig.MenuLook get(String var0) {
        MacroConfig.DungeonsCfg var1 = cfg();
        MacroConfig.MenuLook var2 = new MacroConfig.MenuLook();
        switch (var0) {
            case "wd":
                var2.scale = var1.wdScale;
                var2.radius = var1.wdRadius;
                var2.border = var1.wdBorder;
                var2.bg = var1.wdBg;
                var2.card = var1.wdCard;
                var2.hover = var1.wdHover;
                var2.active = var1.wdEquipped;
                break;
            case "leap":
                var2.scale = var1.leapScale;
                var2.radius = var1.leapRadius;
                var2.border = var1.leapBorder;
                var2.bg = var1.leapBg;
                var2.card = var1.leapCard;
                var2.hover = var1.leapHover;
                var2.active = var1.wdEquipped;
                break;
            case "eq":
                copy(var1.eqLook, var2);
                break;
            case "ld":
                copy(var1.ldLook, var2);
                break;
            default:
                copy(var1.petLook, var2);
        }

        return var2;
    }

    public static void set(String var0, MacroConfig.MenuLook var1) {
        MacroConfig.DungeonsCfg var2 = cfg();
        switch (var0) {
            case "wd":
                var2.wdScale = var1.scale;
                var2.wdRadius = Math.min(30, var1.radius);
                var2.wdBorder = var1.border;
                var2.wdBg = var1.bg;
                var2.wdCard = var1.card;
                var2.wdHover = var1.hover;
                var2.wdEquipped = var1.active;
                break;
            case "leap":
                var2.leapScale = var1.scale;
                var2.leapRadius = var1.radius;
                var2.leapBorder = var1.border;
                var2.leapBg = var1.bg;
                var2.leapCard = var1.card;
                var2.leapHover = var1.hover;
                break;
            case "eq":
                copy(var1, var2.eqLook);
                break;
            case "ld":
                copy(var1, var2.ldLook);
                break;
            default:
                copy(var1, var2.petLook);
        }
    }

    private static void copy(MacroConfig.MenuLook var0, MacroConfig.MenuLook var1) {
        var1.scale = var0.scale;
        var1.radius = var0.radius;
        var1.border = var0.border;
        var1.bg = var0.bg;
        var1.card = var0.card;
        var1.hover = var0.hover;
        var1.active = var0.active;
    }

    public static void copyLook(String var0) {
        clipboard = get(var0);
        copiedFrom = var0;
    }

    public static boolean canPaste(String var0) {
        return clipboard != null && !var0.equals(copiedFrom);
    }

    public static String copiedFrom() {
        return copiedFrom;
    }

    public static void pasteLook(String var0) {
        if (clipboard != null) {
            set(var0, clipboard);
            AltarMacroClient.config().save();
        }
    }

    public static boolean custom(String var0) {
        Set var1 = cfg().customColors;
        return var1 != null && var1.contains(var0);
    }

    public static void flipCustom(String var0) {
        if (cfg().customColors == null) {
            cfg().customColors = new HashSet<>();
        }

        if (!cfg().customColors.remove(var0)) {
            cfg().customColors.add(var0);
        }

        AltarMacroClient.config().save();
    }

    public static int themed(int var0) {
        return switch (var0) {
            case 0 -> -1342177280 | Theme.backdrop() & 16777215;
            case 1 -> -436207616 | Theme.panel() & 16777215;
            case 2 -> Theme.accent();
            default -> 0xFF000000 | (Theme.gradient() ? Theme.accent2Rgb() : 6019466);
        };
    }

    public static int color(String var0, int var1, int var2) {
        return custom(var0) ? var2 : themed(var1);
    }

    public static MacroConfig.MenuLook live(String var0, MacroConfig.MenuLook var1) {
        if (custom(var0)) {
            return var1;
        } else {
            MacroConfig.MenuLook var2 = LIVE.computeIfAbsent(var0, var0x -> new MacroConfig.MenuLook());
            var2.scale = var1.scale;
            var2.cardW = var1.cardW;
            var2.cardH = var1.cardH;
            var2.radius = var1.radius;
            var2.gap = var1.gap;
            var2.perRow = var1.perRow;
            var2.border = var1.border;
            var2.bg = themed(0);
            var2.card = themed(1);
            var2.hover = themed(2);
            var2.active = themed(3);
            return var2;
        }
    }

    public static void matchTheme() {
        int var0 = -2147483648 | Theme.backdrop() & 16777215;
        int var1 = -436207616 | Theme.panel() & 16777215;
        int var2 = Theme.accent();

        for (String var6 : IDS) {
            MacroConfig.MenuLook var7 = get(var6);
            var7.bg = var0;
            var7.card = var1;
            var7.hover = var2;
            set(var6, var7);
        }
    }
}
