package com.altarmacro.gui.keys;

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


import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class KeysScreen extends BrowserScreen {
    private static final int TEXT = -855819;
    private static final int MUTED = -6514525;
    private static final int TRACK = 1090519039;
    private static final int BAR = -14408921;
    private static final int BAR_EDGE = -13685197;
    private static final int CASE = -13882576;
    private static final int CASE_EDGE = -12961473;
    private static final int LEDGE = -14935265;
    private static final int SLOT = -15461609;
    private static final int OUTLINE = -868018;
    private static final int OFF_CAP = -12238005;
    private static final int HOLD_CAP = -1857974;
    private int left;
    private int top;
    private int w;
    private final int barH = 34;
    private int boardX;
    private int boardY;
    private int unit;
    private int boardW;
    private int boardH;
    private int footY;
    private int mouseX0;
    private int mouseY0;
    private String hoveredKey;

    public KeysScreen() {
        super(Component.literal("Key Holder"), Tabs.Tab.KEYS);
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        int var1 = this.height - 36 - 10;
        int var2 = this.w - 40;
        int var3 = var1 - 34 - 34 - 30 - 72;
        this.unit = (int)Math.max(10.0F, Math.min(var2 / 22.5F, var3 / 6.25F));
        this.boardW = Math.round(22.5F * this.unit);
        this.boardH = Math.round(6.25F * this.unit);
        this.boardX = this.left + (this.w - this.boardW) / 2;
        this.boardY = this.top + 34 + 32;
        this.footY = this.boardY + this.boardH + 30;
    }

    private int inset() {
        return Math.max(1, this.unit / 12);
    }

    private int[] rect(KeyHolder.KeyDef var1) {
        int var2 = this.boardX + Math.round(var1.x() * this.unit);
        int var3 = this.boardY + Math.round(var1.y() * this.unit);
        int var4 = this.boardX + Math.round((var1.x() + var1.w()) * this.unit);
        int var5 = this.boardY + Math.round((var1.y() + var1.h()) * this.unit);
        int var6 = this.inset();
        return new int[]{var2 + var6, var3 + var6, var4 - var2 - 2 * var6, var5 - var3 - 2 * var6};
    }

    private int[] mouseRect(int var1) {
        return var1 == 0 ? new int[]{this.mouseX0 + 15, this.mouseY0, 18, 22} : new int[]{this.mouseX0 + 37, this.mouseY0, 18, 22};
    }

    private String keyAt(double var1, double var3) {
        for (KeyHolder.KeyDef var6 : KeyHolder.LAYOUT) {
            int[] var7 = this.rect(var6);
            if (var1 >= var7[0] && var1 < var7[0] + var7[2] && var3 >= var7[1] && var3 < var7[1] + var7[3]) {
                return var6.id();
            }
        }

        for (int var8 = 0; var8 < KeyHolder.MOUSE.size(); var8++) {
            int[] var9 = this.mouseRect(var8);
            if (var1 >= var9[0] && var1 < var9[0] + var9[2] && var3 >= var9[1] && var3 < var9[1] + var9[3]) {
                return KeyHolder.MOUSE.get(var8).id();
            }
        }

        return null;
    }

    private KeysScreen.Btn releaseBtn() {
        String var1 = "Release all";
        int var2 = this.font.width(var1) + 20;
        return new KeysScreen.Btn(this.left + this.w - 8 - var2, this.top + 6, var2, 22, var1);
    }

    private KeysScreen.Btn resetBtn() {
        String var1 = "Reset keys";
        int var2 = this.font.width(var1) + 16;
        KeysScreen.Btn var3 = this.releaseBtn();
        return new KeysScreen.Btn(var3.x() - 6 - var2, this.top + 9, var2, 16, var1);
    }

    private KeysScreen.Btn holdMenusSwitch() {
        return new KeysScreen.Btn(this.left + this.w - 16 - 24, this.footY + 4, 24, 13, "Keep holding in menus");
    }

    private KeysScreen.Btn rgbSwitch() {
        return new KeysScreen.Btn(this.left + this.w - 16 - 24, this.footY + 24, 24, 13, "RGB wave");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            double var3 = var1.x();
            double var5 = var1.y();
            String var7 = this.keyAt(var3, var5);
            if (var7 != null) {
                GuiUtil.clickSound();
                if (var1.button() == 1) {
                    KeyHolder.setMode(var7, 0);
                } else {
                    KeyHolder.cycle(var7);
                }

                return true;
            } else if (this.releaseBtn().hit(var3, var5) && KeyHolder.heldCount() > 0) {
                GuiUtil.clickSound();
                KeyHolder.releaseAll();
                return true;
            } else if (this.resetBtn().hit(var3, var5)) {
                GuiUtil.clickSound();
                KeyHolder.resetAll();
                return true;
            } else {
                MacroConfig.KeyHolderCfg var8 = AltarMacroClient.config().keys;
                if (this.holdMenusSwitch().hit(var3, var5)) {
                    var8.holdInMenus = !var8.holdInMenus;
                    AltarMacroClient.config().save();
                    GuiUtil.clickSound();
                    return true;
                } else if (this.rgbSwitch().hit(var3, var5)) {
                    var8.rgb = !var8.rgb;
                    AltarMacroClient.config().save();
                    GuiUtil.clickSound();
                    return true;
                } else {
                    return super.mouseClicked(var1, var2);
                }
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
    }

    private int pttColour(float var1) {
        if (AltarMacroClient.config().keys.rgb) {
            float var2 = (float)(System.currentTimeMillis() % 100000L) / 1000.0F;
            return Theme.hsvArgb(var1 * 14.0F - var2 * 40.0F, 0.36F, 0.82F);
        } else {
            return Theme.hsvArgb(Theme.hue(), Math.min(0.4F, Theme.sat()), 0.82F);
        }
    }

    private static int shade(int var0, float var1) {
        int var2 = Math.min(255, Math.round((var0 >> 16 & 0xFF) * var1));
        int var3 = Math.min(255, Math.round((var0 >> 8 & 0xFF) * var1));
        int var4 = Math.min(255, Math.round((var0 & 0xFF) * var1));
        return var0 & 0xFF000000 | var2 << 16 | var3 << 8 | var4;
    }

    private int capFor(int var1, float var2) {
        return switch (var1) {
            case 1 -> this.pttColour(var2);
            case 2 -> -1857974;
            default -> -12238005;
        };
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.hoveredKey = this.keyAt(var2, var3);
        GuiUtil.roundedRect(var1, this.left, this.top, this.w, 34, 8, -13685197);
        GuiUtil.roundedRect(var1, this.left + 1, this.top + 1, this.w - 2, 32, 7, -14408921);
        GuiUtil.roundedRect(var1, this.left + 8, this.top + 4, 26, 26, 13, -868018);
        GuiUtil.roundedRect(var1, this.left + 10, this.top + 6, 22, 22, 11, -15001058);
        var1.item(Tabs.Tab.KEYS.icon, this.left + 13, this.top + 9);
        var1.text(this.font, "Key Holder", this.left + 44, this.top + 13, -855819, false);
        int var5 = this.left + 44 + this.font.width("Key Holder") + 16;
        int[] var6 = new int[]{0, 1, 2};

        for (int var10 : var6) {
            String var11 = KeyHolder.MODE_SHORT[var10] + (var10 == 0 ? "" : " " + KeyHolder.count(var10));
            int var12 = this.font.width(var11) + 20;
            if (var5 + var12 > this.resetBtn().x() - 8) {
                break;
            }

            GuiUtil.roundedRect(var1, var5, this.top + 11, var12, 13, 4, -12961472);
            GuiUtil.roundedRect(var1, var5 + 4, this.top + 14, 7, 7, 2, this.capFor(var10, 3.0F));
            var1.text(this.font, var11, var5 + 15, this.top + 14, var10 == 0 ? -6514525 : -855819, false);
            var5 += var12 + 5;
        }

        KeysScreen.Btn var18 = this.resetBtn();
        var1.text(this.font, var18.label(), var18.x() + 8, var18.y() + 4, var18.hit(var2, var3) ? -855819 : -6514525, false);
        KeysScreen.Btn var19 = this.releaseBtn();
        boolean var20 = KeyHolder.heldCount() > 0;
        boolean var21 = var20 && var19.hit(var2, var3);
        GuiUtil.roundedRect(var1, var19.x(), var19.y(), var19.w(), var19.h(), 6, var20 ? (var21 ? Theme.accent() : Theme.accent(208)) : -13619147);
        var1.text(this.font, var19.label(), var19.x() + 10, var19.y() + 7, var20 ? -15330545 : -9540747, false);
        String var22;
        if (this.hoveredKey != null) {
            int var23 = KeyHolder.mode(this.hoveredKey);
            List var13 = KeyHolder.boundActions(this.hoveredKey);
            var22 = KeyHolder.key(this.hoveredKey).getDisplayName().getString()
                + " ("
                + (var13.isEmpty() ? "unbound" : String.join(", ", var13))
                + ")  •  "
                + KeyHolder.MODE_LONG[var23]
                + ": "
                + KeyHolder.MODE_HELP[var23]
                + (KeyHolder.isActive(this.hoveredKey) ? "  [holding]" : "");
        } else {
            var22 = "Left-click a key: OFF → PTT → HOLD.   Right-click: back to OFF.   Only keys you turn on are touched.";
        }

        var1.text(this.font, this.font.plainSubstrByWidth(var22, this.w - 20), this.left + 10, this.top + 34 + 6, -6514525, false);
        int var24 = this.boardX - 12;
        int var25 = this.boardY - 11;
        int var14 = this.boardW + 24;
        int var15 = this.boardH + 22;
        GuiUtil.roundedRect(var1, var24 + 8, var25 + var15 - 4, var14 - 16, 16, 6, -14935265);
        var1.item(Tabs.Tab.KEYS.icon, var24 + var14 / 2 - 8, var25 + var15 - 1);
        GuiUtil.roundedRect(var1, var24, var25, var14, var15, 8, -12961473);
        GuiUtil.roundedRect(var1, var24 + 1, var25 + 1, var14 - 2, var15 - 2, 7, -13882576);
        GuiUtil.roundedRect(var1, var24 - 3, var25 + 8, 8, Math.min(40, var15 / 3), 4, -12961473);
        GuiUtil.roundedRect(var1, var24 - 1, var25 + 10, 4, Math.min(40, var15 / 3) - 4, 2, -15461609);

        for (KeyHolder.KeyDef var17 : KeyHolder.LAYOUT) {
            this.drawKey(var1, var17.label(), var17.id(), this.rect(var17), var17.x() + var17.w() / 2.0F);
        }

        this.mouseX0 = this.left + 16;
        this.mouseY0 = this.footY;
        this.drawMouse(var1);
        int var26 = this.mouseX0 + 80;
        this.drawLegendLine(var1, var26, this.footY + 2, 1, "PTT", "press it in game to start holding, again to let go");
        this.drawLegendLine(var1, var26, this.footY + 15, 2, "HOLD", "held down right now, until you click it back");
        this.drawLegendLine(var1, var26, this.footY + 28, 0, "OFF", "a normal key, never touched");
        var1.text(this.font, "Holding only keeps a key pressed down. It never spam-clicks.", var26, this.footY + 42, -8948867, false);
        MacroConfig.KeyHolderCfg var27 = AltarMacroClient.config().keys;
        this.toggle(var1, this.holdMenusSwitch(), var27.holdInMenus);
        this.toggle(var1, this.rgbSwitch(), var27.rgb);
    }

    private void drawMouse(GuiGraphicsExtractor var1) {
        int var2 = this.mouseX0 + 12;
        int var3 = this.mouseY0 - 3;
        byte var4 = 46;
        byte var5 = 58;
        var1.fill(var2 + var4 / 2 - 1, var3 - 7, var2 + var4 / 2 + 1, var3, -12961473);
        var1.fill(var2 + var4 / 2 + 1, var3 - 9, var2 + var4 / 2 + 7, var3 - 7, -12961473);
        GuiUtil.roundedRect(var1, var2 - 1, var3 - 1, var4 + 2, var5 + 2, 21, -12961473);
        GuiUtil.roundedRect(var1, var2, var3, var4, var5, 20, -13882576);
        GuiUtil.roundedRect(var1, var2 + 4, var3 + var5 - 14, var4 - 8, 10, 5, 285212671);
        var1.fill(var2 + 6, var3 + 26, var2 + var4 - 6, var3 + 27, 805306368);
        String[] var6 = new String[]{"L", "R"};

        for (int var7 = 0; var7 < KeyHolder.MOUSE.size(); var7++) {
            KeyHolder.KeyDef var8 = KeyHolder.MOUSE.get(var7);
            this.drawKey(var1, var6[var7], var8.id(), this.mouseRect(var7), 2 + var7);
        }

        GuiUtil.roundedRect(var1, var2 + 21, var3 + 5, 4, 11, 2, -14014162);
        var1.fill(var2 + 22, var3 + 7, var2 + 24, var3 + 8, 1090519039);
        var1.fill(var2 + 22, var3 + 10, var2 + 24, var3 + 11, 1090519039);
        var1.fill(var2 + 22, var3 + 13, var2 + 24, var3 + 14, 1090519039);
    }

    private void drawLegendLine(GuiGraphicsExtractor var1, int var2, int var3, int var4, String var5, String var6) {
        GuiUtil.roundedRect(var1, var2, var3, 9, 9, 2, this.capFor(var4, 3.0F));
        var1.text(this.font, var5, var2 + 14, var3 + 1, -855819, false);
        var1.text(this.font, var6, var2 + 14 + 32, var3 + 1, -6514525, false);
    }

    private void toggle(GuiGraphicsExtractor var1, KeysScreen.Btn var2, boolean var3) {
        var1.text(this.font, var2.label(), var2.x() - 8 - this.font.width(var2.label()), var2.y() + 3, -855819, false);
        if (var3) {
            GuiUtil.accentRect(var1, var2.x(), var2.y(), var2.w(), var2.h(), 6);
        } else {
            GuiUtil.roundedRect(var1, var2.x(), var2.y(), var2.w(), var2.h(), 6, 1090519039);
        }

        GuiUtil.roundedRect(var1, var3 ? var2.x() + 12 : var2.x() + 1, var2.y() + 1, 11, 11, 5, -593430);
    }

    private void badge(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, int var6, int var7, int var8) {
        int var9 = Math.min(var5 - 4, Math.max(14, this.font.width(var2) * 6 / 10 + 6));
        int var10 = Math.min(var6 - 4, 9);
        int var11 = var3 + (var5 - var9) / 2;
        int var12 = var6 >= 22 ? var4 + var6 - var10 - 3 : var4 + (var6 - var10) / 2;
        GuiUtil.roundedRect(var1, var11, var12, var9, var10, 2, var8);
        Matrix3x2fStack var13 = var1.pose();
        var13.pushMatrix();
        float var14 = Math.min(0.6F, (float)(var9 - 2) / this.font.width(var2));
        var13.translate(var11 + (var9 - this.font.width(var2) * var14) / 2.0F, var12 + (var10 - 8.0F * var14) / 2.0F + 0.5F);
        var13.scale(var14, var14);
        var1.text(this.font, var2, 0, 0, var7, false);
        var13.popMatrix();
    }

    private void drawKey(GuiGraphicsExtractor var1, String var2, String var3, int[] var4, float var5) {
        int var6 = var4[0];
        int var7 = var4[1];
        int var8 = var4[2];
        int var9 = var4[3];
        int var10 = KeyHolder.mode(var3);
        boolean var11 = KeyHolder.isActive(var3);
        boolean var12 = KeyHolder.physical(var3);
        boolean var13 = var3.equals(this.hoveredKey);
        int var14 = Math.max(2, Math.min(4, this.unit / 7));
        int var15 = this.capFor(var10, var5);
        if (var10 == 1 && !var11) {
            var15 = shade(var15, 0.78F);
        }

        if (var11) {
            float var16 = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 220.0);
            GuiUtil.roundedRect(var1, var6 - 2, var7 - 2, var8 + 4, var9 + 4, var14 + 2, (int)(80.0F + var16 * 96.0F) << 24 | var15 & 16777215);
            var15 = shade(var15, 1.15F);
        }

        if (var12) {
            var15 = shade(var15, 0.72F);
        }

        if (var13) {
            GuiUtil.roundedRect(var1, var6 - 1, var7 - 1, var8 + 2, var9 + 2, var14 + 1, -868018);
        }

        GuiUtil.roundedRect(var1, var6, var7, var8, var9, var14, var15);
        boolean var22 = var10 != 0;
        if (!var2.isEmpty() && (!var22 || var9 >= 22)) {
            int var17 = var10 == 0 ? -2961448 : -1;
            float var18 = 1.0F;
            int var19 = this.font.width(var2);
            if (var19 > var8 - 4) {
                var18 = Math.max(0.5F, (float)(var8 - 4) / var19);
            }

            if (this.unit < 20) {
                var18 = Math.min(var18, 0.75F);
            }

            Matrix3x2fStack var20 = var1.pose();
            var20.pushMatrix();
            float var21 = var22 ? var7 + 3 : var7 + (var9 - 8.0F * var18) / 2.0F;
            var20.translate(var6 + (var8 - var19 * var18) / 2.0F, var21);
            var20.scale(var18, var18);
            var1.text(this.font, var2, 0, 0, var17, true);
            var20.popMatrix();
        }

        if (var10 == 1) {
            this.badge(var1, var11 ? "ON" : "PTT", var6, var7, var8, var9, shade(var15, 0.45F), -1);
        } else if (var10 == 2) {
            this.badge(var1, "HOLD", var6, var7, var8, var9, -1, -8761838);
        }

        if (var11) {
            int var23 = Math.max(4, Math.min(7, this.unit / 4));
            GuiUtil.roundedRect(var1, var6 + var8 - var23 / 2 - 2, var7 - var23 / 2 + 1, var23, var23, var23 / 2, -15001058);
            GuiUtil.roundedRect(var1, var6 + var8 - var23 / 2 - 1, var7 - var23 / 2 + 2, var23 - 2, var23 - 2, (var23 - 2) / 2, -1);
        }
    }

    private record Btn(int x, int y, int w, int h, String label) {
        boolean hit(double var1, double var3) {
            return var1 >= this.x && var1 < this.x + this.w && var3 >= this.y && var3 < this.y + this.h;
        }
    }
}
