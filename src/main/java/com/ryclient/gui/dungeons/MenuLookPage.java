package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.MenuStyles;
import com.ryclient.gui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/** How the custom chest menus look. */
public final class MenuLookPage {
    private MenuLookPage() {
    }

    static int menuLook(DungeonsScreen s, GuiGraphicsExtractor var1, String var2, MacroConfig.MenuLook var3, int var4, Runnable var5) {
        return appearanceCard(s, 
            var1,
            var2 + "Look",
            var4,
            s.pmx,
            s.pmy,
            new String[]{"Size", "Card width", "Card height", "Corner radius", "Gap", "Cards per row"},
            new IntSupplier[]{() -> var3.scale, () -> var3.cardW, () -> var3.cardH, () -> var3.radius, () -> var3.gap, () -> var3.perRow},
            new IntConsumer[]{
                var1x -> var3.scale = var1x,
                var1x -> var3.cardW = var1x,
                var1x -> var3.cardH = var1x,
                var1x -> var3.radius = var1x,
                var1x -> var3.gap = var1x,
                var1x -> var3.perRow = var1x
            },
            new int[][]{{50, 200, 10}, {80, 320, 10}, {24, 160, 4}, {0, 30, 2}, {0, 60, 2}, {1, 9, 1}},
            () -> var3.border,
            () -> var3.border = !var3.border,
            () -> {
                MacroConfig.DungeonsCfg var2x = (new MacroConfig()).dungeons;
                MacroConfig.MenuLook var3x = var2.equals("eq") ? var2x.eqLook : (var2.equals("ld") ? var2x.ldLook : var2x.petLook);
                var3.scale = var3x.scale;
                var3.cardW = var3x.cardW;
                var3.cardH = var3x.cardH;
                var3.radius = var3x.radius;
                var3.gap = var3x.gap;
                var3.perRow = var3x.perRow;
                var3.border = var3x.border;
            },
            new String[]{"Background", "Card", "Hover", var2.equals("eq") ? "Equipped" : (var2.equals("ld") ? "Active" : "Summoned")},
            new IntSupplier[]{() -> var3.bg, () -> var3.card, () -> var3.hover, () -> var3.active},
            new IntConsumer[]{var1x -> var3.bg = var1x, var1x -> var3.card = var1x, var1x -> var3.hover = var1x, var1x -> var3.active = var1x},
            var2,
            "Preview menu",
            var5
        );
    }

    static int appearanceCard(DungeonsScreen s, 
        GuiGraphicsExtractor var1,
        String var2,
        int var3,
        int var4,
        int var5,
        String[] var6,
        IntSupplier[] var7,
        IntConsumer[] var8,
        int[][] var9,
        BooleanSupplier var10,
        Runnable var11,
        Runnable var12,
        String[] var13,
        IntSupplier[] var14,
        IntConsumer[] var15,
        String var16,
        String var17,
        Runnable var18
    ) {
        int var19 = s.cw > 300 ? 2 : 1;
        int var20 = (var13.length + var19 - 1) / var19;
        float var21 = s.ui.ease("dd:" + var2, DungeonsScreen.OPEN.contains(var2) ? 1.0F : 0.0F);
        String[] var22 = s.segModes;
        boolean var23 = MenuStyles.custom(var16);
        int var24 = (var22 != null ? 26 : 0) + var6.length * 20 + 24 + 18 + 22 + (var23 ? var20 * 20 + 6 : 0) + 30;
        int var25 = 26 + Math.round(var24 * var21);
        Ui.card(var1, s.cx, var3, s.cw, var25);
        dropHeader(s, var1, var2, "Appearance", var3, var4, var5);
        if (var21 < 0.99F) {
            int var26 = Math.round(255.0F * (1.0F - var21));

            for (int var27 = 0; var27 < var13.length; var27++) {
                Ui.swatch(
                    var1,
                    s.cx + s.cw - 34 - (var13.length - var27) * 14,
                    var3 + 8,
                    10,
                    10,
                    Math.min(var26, DungeonsScreen.shown(var16, var27, var14[var27]) >>> 24) << 24 | DungeonsScreen.shown(var16, var27, var14[var27]) & 16777215
                );
            }
        }

        if (var21 < 0.01F) {
            return var3 + var25 + 4;
        } else {
            int var39 = s.clipTop;
            int var40 = s.clipBot;
            int var28 = Math.max(var39, var3);
            int var29 = Math.max(var28, Math.min(var40, var3 + var25));
            var1.enableScissor(s.cx, var28, s.cx + s.cw, var29);
            s.ui.clip(var28, var29);
            if (var21 > 0.5F) {
                s.ui
                    .button(var1, s.font(), var2 + "Reset", "Reset", s.cx + s.cw - 76 - var13.length * 14, var3 + 6, 46, 14, var4, var5, false, () -> {
                        var12.run();
                        DungeonsScreen.save();
                    });
            }

            int var30 = var3 + 28;
            if (var22 != null) {
                var1.text(s.font(), s.segLabel, s.cx + 12, var30 + 4, -724230, false);
                int var31 = s.cx + s.cw - 10;

                for (int var32 = var22.length - 1; var32 >= 0; var32--) {
                    var31 -= s.font().width(var22[var32]) + 16 + (var32 < var22.length - 1 ? 2 : 0);
                }

                int var47 = s.segGet.getAsInt();
                IntConsumer var33 = s.segSet;
                GuiUtil.roundedRect(var1, var31 - 2, var30 - 2, s.cx + s.cw - 8 - var31, 19, 7, 536870912);

                for (int var34 = 0; var34 < var22.length; var34++) {
                    int var35 = s.font().width(var22[var34]) + 16;
                    boolean var36 = Ui.in(var4, var5, var31, var30, var35, 15);
                    float var37 = s.ui.ease(var2 + "seg" + var34, var34 == var47 ? 1.0F : 0.0F);
                    if (var37 > 0.01F || var36) {
                        GuiUtil.roundedRect(var1, var31, var30, var35, 15, 6, Ui.blend(419430399, Theme.accent(224), var37));
                    }

                    var1.text(s.font(), var22[var34], var31 + 8, var30 + 4, var34 == var47 ? Theme.onAccent() : -724230, false);
                    int var38 = var34;
                    s.ui.hit(var31, var30, var35, 15, () -> {
                        var33.accept(var38);
                        DungeonsScreen.save();
                    });
                    var31 += var35 + 2;
                }

                var30 += 26;
            }

            for (int var45 = 0; var45 < var6.length; var45++) {
                var1.text(s.font(), var6[var45], s.cx + 12, var30 + 4, -724230, false);
                s.slider(var1, var2 + ":" + var45, var30, var4, var5, var7[var45], var8[var45], var9[var45], var45 == 0 ? "%" : "");
                var30 += 20;
            }

            var1.text(s.font(), "Border", s.cx + 12, var30 + 6, -724230, false);
            s.ui.toggle(var1, var2 + "Border", s.cx + s.cw - 36, var30 + 2, var10.getAsBoolean(), () -> {
                var11.run();
                DungeonsScreen.save();
            });
            var30 += 24;
            var1.fill(s.cx + 10, var30 + 2, s.cx + s.cw - 10, var30 + 3, 352321535);
            var1.text(s.font(), "COLORS", s.cx + 12, var30 + 8, -8948865, false);
            var30 += 20;
            var1.text(s.font(), "Custom colors", s.cx + 12, var30 + 4, -724230, false);
            if (!var23) {
                var1.text(s.font(), "off: uses the theme's colors", s.cx + 18 + s.font().width("Custom colors"), var30 + 4, -6382936, false);
            }

            s.ui.toggle(var1, var2 + "Own", s.cx + s.cw - 36, var30, var23, () -> MenuStyles.flipCustom(var16));
            var30 += 22;
            if (!var23) {
                var20 = 0;
            }

            int var46 = (s.cw - 20) / var19;

            for (int var48 = 0; var48 < (var23 ? var13.length : 0); var48++) {
                int var49 = s.cx + 10 + var48 % var19 * var46;
                int var50 = var30 + var48 / var19 * 20;
                boolean var51 = Ui.in(var4, var5, var49, var50 - 2, var46 - 10, 18);
                if (var51) {
                    GuiUtil.roundedRect(var1, var49 - 4, var50 - 3, var46 - 6, 18, 5, 318767103);
                }

                var1.text(s.font(), var13[var48], var49, var50 + 3, -724230, false);
                Ui.swatch(var1, var49 + var46 - 44, var50, 30, 12, var14[var48].getAsInt());
                int var52 = var48;
                String var53 = var13[var48];
                s.ui.hit(var49 - 4, var50 - 3, var46 - 6, 18, () -> s.openPicker(var53, var49 + var46 - 44, var50 + 14, var14[var52], var15[var52]));
            }

            var30 += var20 * 20 + (var23 ? 6 : 0);
            s.ui.button(var1, s.font(), var2 + "Prev", var17, s.cx + 10, var30, s.font().width(var17) + 20, 16, var4, var5, true, var18);
            s.copyPaste(var1, var16, var30 - 8, var4, var5);
            var1.disableScissor();
            s.ui.clip(var39, var40);
            return var3 + var25 + 4;
        }
    }

    static boolean dropHeader(DungeonsScreen s, GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5, int var6) {
        boolean var7 = DungeonsScreen.OPEN.contains(var2);
        boolean var8 = Ui.in(var5, var6, s.cx, var4, s.cw, 26);
        if (var8) {
            GuiUtil.roundedRect(var1, s.cx + 2, var4 + 2, s.cw - 4, 22, 6, 285212671);
        }

        var1.text(s.font(), var3, s.cx + 10, var4 + 9, -724230, false);
        String var9 = var7 ? "▾" : "▸";
        var1.text(s.font(), var9, s.cx + s.cw - 16, var4 + 9, var8 ? -724230 : -6382936, false);
        s.ui.hit(s.cx, var4, s.cw, 26, () -> {
            if (!DungeonsScreen.OPEN.remove(var2)) {
                DungeonsScreen.OPEN.add(var2);
            }
        });
        return var7;
    }
}
