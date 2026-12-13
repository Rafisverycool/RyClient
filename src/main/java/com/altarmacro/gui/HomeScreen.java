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


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class HomeScreen extends BrowserScreen {
    private static final int TEXT = -593430;
    private static final int MUTED = -5002850;
    private static final int GOOD = -7350620;
    private static final int BAD = -1863536;
    private static final String[] LINES = new String[]{
        "Kettle's on. What are we doing today?",
        "Pull up a chair by the fire.",
        "Slow and steady fills the purse.",
        "Everything's where you left it.",
        "Warm hands, quick clicks.",
        "Ctrl+L to search, Ctrl+Tab to flip pages."
    };
    private static final Tabs.Tab[] ALL_DIAL = new Tabs.Tab[]{
        Tabs.Tab.ALTAR,
        Tabs.Tab.CRAFT,
        Tabs.Tab.STATS,
        Tabs.Tab.KEYS,
        Tabs.Tab.RECORDER,
        Tabs.Tab.SCHEDULER,
        Tabs.Tab.DUNGEONS,
        Tabs.Tab.FISHING,
        Tabs.Tab.MINING,
        Tabs.Tab.FORAGING,
        Tabs.Tab.HUNTING,
        Tabs.Tab.COMBAT,
        Tabs.Tab.FAILSAFES,
        Tabs.Tab.NPCS,
        Tabs.Tab.ROTATIONS,
        Tabs.Tab.MODULES,
        Tabs.Tab.SETTINGS
    };
    private Tabs.Tab[] DIAL = ALL_DIAL;
    private static int searchX;
    private static int searchY;
    private static int searchW = 0;
    private static int searchH = 22;
    private static final int LINE = (int)(System.currentTimeMillis() / 1000L % LINES.length);
    private int mid;
    private int dialX;
    private int dialY;
    private int tileW;
    private int tileH;
    private int perRow;
    private int glanceY;

    public HomeScreen() {
        super(Component.literal("Home"), Tabs.Tab.HOME);
    }

    static boolean searchHit(double var0, double var2) {
        return searchW > 0 && var0 >= searchX && var0 < searchX + searchW && var2 >= searchY && var2 < searchY + searchH;
    }

    @Override
    protected void init() {
        this.DIAL = Arrays.stream(ALL_DIAL).filter(ModulesScreen::visible).toArray(Tabs.Tab[]::new);
        this.mid = (Tabs.SIDEBAR_W + this.width) / 2;
        int var1 = this.height - 36;
        searchW = Math.min(360, Tabs.contentW(this.width) - 40);
        searchX = this.mid - searchW / 2;
        searchY = 36 + Math.max(48, var1 / 4);
        this.tileW = 76;
        this.tileH = 62;
        this.perRow = Math.max(1, Math.min(this.DIAL.length, (Tabs.contentW(this.width) - 20) / (this.tileW + 10)));
        if (this.perRow > 3 && this.perRow < this.DIAL.length) {
            this.perRow = 3;
        }

        int var2 = this.perRow * this.tileW + (this.perRow - 1) * 10;
        this.dialX = this.mid - var2 / 2;
        this.dialY = searchY + searchH + 22;
        int var3 = (this.DIAL.length + this.perRow - 1) / this.perRow;
        this.glanceY = this.dialY + var3 * (this.tileH + 10) + 8;
    }

    private int[] tile(int var1) {
        return new int[]{this.dialX + var1 % this.perRow * (this.tileW + 10), this.dialY + var1 / this.perRow * (this.tileH + 10)};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (searchHit(var1.x(), var1.y())) {
            Tabs.focusSearch();
            return true;
        } else if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            for (int var3 = 0; var3 < this.DIAL.length; var3++) {
                int[] var4 = this.tile(var3);
                if (var1.x() >= var4[0] && var1.x() < var4[0] + this.tileW && var1.y() >= var4[1] && var1.y() < var4[1] + this.tileH) {
                    GuiUtil.clickSound();
                    Tabs.open(this.DIAL[var3], AltarMacroClient.macro());
                    return true;
                }
            }

            return super.mouseClicked(var1, var2);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        var1.fill(0, 0, this.width, this.height, Theme.backdrop());
        Cozy.glow(var1, Tabs.SIDEBAR_W, this.width, this.height, 1.0F);
        Cozy.ambience(var1, Tabs.SIDEBAR_W, 36, this.width, this.height);
    }

    private String greeting() {
        int var1 = LocalDateTime.now().getHour();
        String var2 = var1 < 5 ? "Up late" : (var1 < 12 ? "Good morning" : (var1 < 18 ? "Good afternoon" : "Good evening"));
        Minecraft var3 = Minecraft.getInstance();
        String var4 = AltarMacroClient.config().nickname;
        String var5 = var4 != null && !var4.isBlank() ? var4.trim() : (var3.player != null ? var3.player.getName().getString() : var3.getUser().getName());
        return var2 + ", " + var5;
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Matrix3x2fStack var5 = var1.pose();
        String var6 = this.greeting();
        float var7 = 2.0F;
        int var8 = (int)(this.font.width(var6) * var7) + 24;
        int var9 = this.mid - var8 / 2;
        int var10 = searchY - 44;
        var5.pushMatrix();
        var5.translate(var9, var10 - 4);
        var5.scale(1.25F, 1.25F);
        var1.item(Tabs.Tab.HOME.icon, 0, 0);
        var5.popMatrix();
        var5.pushMatrix();
        var5.translate(var9 + 24, var10);
        var5.scale(var7, var7);
        var1.text(this.font, var6, 0, 0, -593430, true);
        var5.popMatrix();
        MacroConfig var11 = AltarMacroClient.config();
        String var12 = LocalDateTime.now().format(DateTimeFormatter.ofPattern(var11.clock24 ? "EEEE d MMMM · HH:mm" : "EEEE d MMMM · h:mm a", Locale.ENGLISH))
            + (var11.showTips ? "   •   " + LINES[LINE] : "");
        var1.text(this.font, var12, this.mid - this.font.width(var12) / 2, var10 + 22, -1647409, true);
        boolean var13 = Tabs.focused();
        boolean var14 = searchHit(var2, var3);
        GuiUtil.roundedRect(var1, searchX - 1, searchY - 1, searchW + 2, searchH + 2, 12, var13 ? Theme.accent() : (var14 ? 1090519039 : 553648127));
        GuiUtil.roundedRect(var1, searchX, searchY, searchW, searchH, 11, Theme.field());
        Matrix3x2fStack var15 = var1.pose();
        var15.pushMatrix();
        var15.translate(searchX + 9, searchY + 3);
        var15.scale(1.7F, 1.7F);
        var1.text(this.font, "⌕", 0, 0, -5002850, false);
        var15.popMatrix();
        if (var13) {
            Tabs.drawQuery(var1, this.font, searchX + 27, searchY + 7, searchW - 37, "Search pages, settings, modules or type a /command");
        } else {
            var1.text(this.font, "Search pages, settings, modules or type a /command", searchX + 27, searchY + 7, -2130706433, false);
        }

        Tabs.anchorDropdown(searchX, searchY + searchH + 4, searchW);

        for (int var16 = 0; var16 < this.DIAL.length; var16++) {
            int[] var17 = this.tile(var16);
            Tabs.Tab var18 = this.DIAL[var16];
            boolean var19 = var2 >= var17[0] && var2 < var17[0] + this.tileW && var3 >= var17[1] && var3 < var17[1] + this.tileH;
            int var20 = var19 ? 2 : 0;
            if (var19) {
                GuiUtil.roundedRect(var1, var17[0] - 1, var17[1] - 1 - var20, this.tileW + 2, this.tileH + 2, 10, Theme.accent(160));
            }

            GuiUtil.roundedRect(var1, var17[0], var17[1] - var20, this.tileW, this.tileH, 9, var19 ? Theme.active() : Theme.panel());
            if (Theme.gradient()) {
                GuiUtil.accentRect(var1, var17[0] + this.tileW / 2 - 17, var17[1] + 7 - var20, 34, 34, 10, var19 ? 224 : 144);
            } else {
                GuiUtil.roundedRect(var1, var17[0] + this.tileW / 2 - 17, var17[1] + 7 - var20, 34, 34, 10, 587202559);
            }

            var5.pushMatrix();
            var5.translate(var17[0] + this.tileW / 2.0F - 12.0F, var17[1] + 12 - var20);
            var5.scale(1.5F, 1.5F);
            var1.item(var18.icon, 0, 0);
            var5.popMatrix();
            String var21 = this.font.plainSubstrByWidth(var18.title, this.tileW - 6);
            var1.text(
                this.font, var21, var17[0] + (this.tileW - this.font.width(var21)) / 2, var17[1] + this.tileH - 15 - var20, var19 ? -593430 : -1910064, true
            );
        }

        if (var11.showGlance && this.glanceY + 34 < this.height - 6) {
            MacroConfig.Stats var30 = AltarMacroClient.config().stats;
            AltarMacro var31 = AltarMacroClient.macro();
            double var32 = var31.lifetimeAltarProfit() + var30.craftProfit();
            long var33 = var30.macroMs / 60000L;
            String var22 = Recorder.recording() ? "Recording" : (Recorder.playing() ? "Playing" : (AltarMacroClient.anyRunning() ? "Running" : "Resting"));
            String[][] var23 = new String[][]{
                {"Profit", DragonCalc.signed(var32)},
                {"Macro time", var33 < 60L ? var33 + "m" : var33 / 60L + "h " + var33 % 60L + "m"},
                {"Status", var22},
                {"Held keys", String.valueOf(KeyHolder.heldCount())},
                {"Recordings", String.valueOf(Recorder.list().size())}
            };
            byte var24 = 92;
            byte var25 = 8;
            int var26 = var23.length;

            while (var26 > 1 && var26 * var24 + (var26 - 1) * var25 > Tabs.contentW(this.width) - 10) {
                var26--;
            }

            int var27 = this.mid - (var26 * var24 + (var26 - 1) * var25) / 2;

            for (int var28 = 0; var28 < var26; var27 += var24 + var25) {
                GuiUtil.roundedRect(var1, var27, this.glanceY, var24, 32, 8, Theme.panel());
                GuiUtil.roundedRect(var1, var27 + 3, this.glanceY + 7, 2, 18, 1, Theme.accentAt(var26 > 1 ? (float)var28 / (var26 - 1) : 0.0F, 255));
                var1.text(this.font, var23[var28][0], var27 + 8, this.glanceY + 6, -5002850, false);
                int var29 = var28 == 0 ? (var32 < 0.0 ? -1863536 : -7350620) : -593430;
                var1.text(this.font, this.font.plainSubstrByWidth(var23[var28][1], var24 - 14), var27 + 8, this.glanceY + 18, var29, true);
                var28++;
            }
        }
    }

    @Override
    public void removed() {
        searchW = 0;
        super.removed();
    }
}
