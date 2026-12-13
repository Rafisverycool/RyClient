package com.altarmacro.gui.altar;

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


import java.util.ArrayList;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class StatsScreen extends BrowserScreen {
    private static final int TEXT = -724230;
    private static final int MUTED = -5198146;
    private static final int GOOD = -8070750;
    private static final int BAD = -1863536;
    private static final int ROW = 20;
    private final AltarMacro macro;
    private int left;
    private int top;
    private int w;
    private int h;
    private int scroll;
    private boolean resetArmed;

    public StatsScreen(AltarMacro var1) {
        super(Component.literal("Stats"), Tabs.Tab.STATS);
        this.macro = var1;
    }

    private MacroConfig cfg() {
        return this.macro.config();
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.h = this.height - 36 - 10;
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
    }

    private static String hours(long var0) {
        long var2 = var0 / 60000L;
        return var2 < 60L ? var2 + "m" : var2 / 60L + "h " + var2 % 60L + "m";
    }

    private String resetLabel() {
        return this.resetArmed ? "Click again to reset" : "Reset stats";
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), Tabs.Tab.STATS, this.macro)) {
            return true;
        } else {
            int var3 = this.font.width(this.resetLabel()) + 16;
            int var4 = this.left + this.w - 10 - var3;
            if (var1.y() >= this.top + 6 && var1.y() < this.top + 24 && var1.x() >= var4 && var1.x() < var4 + var3) {
                GuiUtil.clickSound();
                if (this.resetArmed) {
                    this.cfg().stats = new MacroConfig.Stats();
                    this.macro.resetBanked();
                    this.macro.tracker().reset();
                    this.cfg().save();
                    this.resetArmed = false;
                } else {
                    this.resetArmed = true;
                }

                return true;
            } else {
                this.resetArmed = false;
                return super.mouseClicked(var1, var2);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.max(0, this.scroll - (int)Math.signum(var7) * 20);
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, this.h, 8, Theme.panel(), Theme.edge());
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        MacroConfig.Stats var5 = this.cfg().stats;
        GuiUtil.roundedRect(var1, this.left + 4, this.top + 4, this.w - 8, 22, 6, Theme.header());
        var1.text(this.font, "Stats", this.left + 12, this.top + 11, Theme.accent(), true);
        String var6 = this.resetLabel();
        int var7 = this.font.width(var6) + 16;
        int var8 = this.left + this.w - 10 - var7;
        boolean var9 = var2 >= var8 && var2 < var8 + var7 && var3 >= this.top + 6 && var3 < this.top + 24;
        GuiUtil.roundedRect(var1, var8, this.top + 7, var7, 16, 6, this.resetArmed ? -1059037088 : (var9 ? Theme.accent(85) : 687865855));
        var1.text(this.font, var6, var8 + 8, this.top + 11, -724230, true);
        double var10 = this.macro.lifetimeAltarProfit();
        double var12 = var5.craftProfit();
        double var14 = var10 + var12;
        double var16 = var5.macroMs / 3600000.0;
        String[][] var18 = new String[][]{
            {"Total profit", DragonCalc.signed(var14)},
            {"Macro time", hours(var5.macroMs)},
            {"Per hour", var16 > 0.01 ? DragonCalc.signed(var14 / var16) : "-"},
            {"Altar", DragonCalc.signed(var10)},
            {"Crafting", DragonCalc.signed(var12)}
        };
        int var19 = this.top + 34;
        byte var20 = 6;
        int var21 = (this.w - 24 - var20 * (var18.length - 1)) / var18.length;

        for (int var22 = 0; var22 < var18.length; var22++) {
            int var23 = this.left + 12 + var22 * (var21 + var20);
            GuiUtil.roundedRect(var1, var23, var19, var21, 40, 7, 419430399);
            var1.text(this.font, var18[var22][0], var23 + 8, var19 + 7, -5198146, true);
            boolean var24 = var22 != 1;
            boolean var25 = var18[var22][1].startsWith("-") && var18[var22][1].length() > 1;
            int var26 = !var24 ? -724230 : (var25 ? -1863536 : -8070750);
            Matrix3x2fStack var27 = var1.pose();
            var27.pushMatrix();
            var27.translate(var23 + 8, var19 + 20);
            var27.scale(1.5F, 1.5F);
            var1.text(this.font, this.font.plainSubstrByWidth(var18[var22][1], (int)((var21 - 12) / 1.5F)), 0, 0, var26, true);
            var27.popMatrix();
        }

        int var41 = var19 + 52;
        var1.text(this.font, "CRAFTED ITEMS", this.left + 12, var41, Theme.accent(), true);
        int[] var42 = new int[]{
            this.left + 12,
            this.left + this.w - 12 - 320,
            this.left + this.w - 12 - 240,
            this.left + this.w - 12 - 160,
            this.left + this.w - 12 - 80,
            this.left + this.w - 12
        };
        String[] var43 = new String[]{"Item", "Crafted", "Spent", "Earned", "Profit"};
        int var44 = var41 + 14;

        for (int var45 = 0; var45 < var43.length; var45++) {
            if (var45 == 0) {
                var1.text(this.font, var43[var45], var42[0] + 20, var44, -5198146, true);
            } else {
                var1.text(this.font, var43[var45], var42[var45 + 1] - this.font.width(var43[var45]), var44, -5198146, true);
            }
        }

        var1.fill(this.left + 12, var44 + 11, this.left + this.w - 12, var44 + 12, 553648127);
        ArrayList<Entry<String, MacroConfig.ItemStat>> var46 = new ArrayList<>(var5.items.entrySet());
        var46.sort((var0, var1x) -> Double.compare(var1x.getValue().earned - var1x.getValue().spent, var0.getValue().earned - var0.getValue().spent));
        int var47 = var44 + 16;
        int var28 = this.top + this.h - 10;
        this.scroll = Math.min(this.scroll, Math.max(0, var46.size() * 20 - (var28 - var47)));
        if (var46.isEmpty()) {
            var1.text(this.font, "Nothing crafted yet. Start Craft mode and it shows up here.", this.left + 12, var47 + 4, -5198146, true);
        }

        var1.enableScissor(this.left + 6, var47, this.left + this.w - 6, var28);
        int var29 = var47 - this.scroll;

        for (Entry var31 : var46) {
            MacroConfig.ItemStat var32 = (MacroConfig.ItemStat)var31.getValue();
            if (var29 + 20 > var47 && var29 < var28) {
                boolean var33 = var3 >= var29 && var3 < var29 + 20 && var2 >= this.left && var2 < this.left + this.w;
                if (var33) {
                    GuiUtil.roundedRect(var1, this.left + 8, var29, this.w - 16, 20, 5, 419430399);
                }

                var1.item(ItemIcons.get((String)var31.getKey()), var42[0], var29 + 2);
                String var34 = var32.name != null ? var32.name : BazaarCatalog.pretty((String)var31.getKey());
                var1.text(this.font, this.font.plainSubstrByWidth(var34, var42[1] - var42[0] - 90), var42[0] + 20, var29 + 6, -724230, true);
                String var35 = String.format(Locale.ROOT, "%,d", var32.crafted);
                var1.text(this.font, var35, var42[2] - this.font.width(var35), var29 + 6, -724230, true);
                String var36 = DragonCalc.coins(var32.spent);
                String var37 = DragonCalc.coins(var32.earned);
                var1.text(this.font, var36, var42[3] - this.font.width(var36), var29 + 6, -5198146, true);
                var1.text(this.font, var37, var42[4] - this.font.width(var37), var29 + 6, -5198146, true);
                double var38 = var32.earned - var32.spent;
                String var40 = DragonCalc.signed(var38);
                var1.text(this.font, var40, var42[5] - this.font.width(var40), var29 + 6, var38 >= 0.0 ? -8070750 : -1863536, true);
            }

            var29 += 20;
        }

        var1.disableScissor();
    }
}
