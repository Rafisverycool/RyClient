package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.core.MacroConfig;
import com.ryclient.dungeons.Wardrobe;
import com.ryclient.gui.GuiUtil;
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

/** Wardrobe section. */
public final class WardrobePage {
    private WardrobePage() {
    }

    static int toggleKeyCard(DungeonsScreen s, 
        GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7, String var8, int var9, IntConsumer var10
    ) {
        Ui.card(var1, s.cx, var5, s.cw, 36);
        Ui.label(var1, s.font(), var3, var4, s.cx + 10, var5 + 7, s.cw - (var8 != null ? 150 : 60));
        if (var8 != null) {
            s.keyButton(var1, var8, var9, s.cx + s.cw - 128, var5 + 10, s.pmx, s.pmy, var10);
        }

        s.ui.toggle(var1, var2, s.cx + s.cw - 36, var5 + 12, var6, var7);
        return var5 + 40;
    }

    static int wardrobeBody(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        var2 = toggleKeyCard(s, var1, "wdOn", "Wardrobe swapper", "Menu key opens your sets; keybinds swap directly.", var2, var3.wardrobeOn, () -> {
            var3.wardrobeOn = !var3.wardrobeOn;
            DungeonsScreen.save();
        }, "menuKey", var3.wardrobeMenuKey, var1x -> {
            var3.wardrobeMenuKey = var1x;
            DungeonsScreen.save();
        });
        if (!var3.wardrobeOn) {
            return var2;
        } else {
            var2 = MenuLookPage.appearanceCard(s, 
                var1,
                "wdLook",
                var2,
                var4,
                var5,
                new String[]{"Size", "Card width", "Card height", "Corner radius", "Gap", "Cards per row"},
                new IntSupplier[]{() -> var3.wdScale, () -> var3.wdCardW, () -> var3.wdCardH, () -> var3.wdRadius, () -> var3.wdGap, () -> var3.wdPerRow},
                new IntConsumer[]{
                    var1x -> var3.wdScale = var1x,
                    var1x -> var3.wdCardW = var1x,
                    var1x -> var3.wdCardH = var1x,
                    var1x -> var3.wdRadius = var1x,
                    var1x -> var3.wdGap = var1x,
                    var1x -> var3.wdPerRow = var1x
                },
                new int[][]{{50, 200, 10}, {56, 160, 4}, {90, 220, 6}, {0, 30, 2}, {0, 60, 2}, {1, 9, 1}},
                () -> var3.wdBorder,
                () -> var3.wdBorder = !var3.wdBorder,
                () -> {
                    MacroConfig.DungeonsCfg var1x = new MacroConfig.DungeonsCfg();
                    var3.wdScale = var1x.wdScale;
                    var3.wdCardW = var1x.wdCardW;
                    var3.wdCardH = var1x.wdCardH;
                    var3.wdRadius = var1x.wdRadius;
                    var3.wdGap = var1x.wdGap;
                    var3.wdPerRow = var1x.wdPerRow;
                    var3.wdBorder = var1x.wdBorder;
                },
                new String[]{"Background", "Card", "Hover", "Equipped"},
                new IntSupplier[]{() -> var3.wdBg, () -> var3.wdCard, () -> var3.wdHover, () -> var3.wdEquipped},
                new IntConsumer[]{var1x -> var3.wdBg = var1x, var1x -> var3.wdCard = var1x, var1x -> var3.wdHover = var1x, var1x -> var3.wdEquipped = var1x},
                "wd",
                "Preview menu",
                () -> Minecraft.getInstance().gui.setScreen(new WardrobeMenuScreen(true))
            );
            return s.fold(var1, "wdOther", "Other settings", null, false, var2, var3xx -> wardrobeOther(s, var1, var3xx, var3)) + 4;
        }
    }

    static int wardrobeOther(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        var2 = s.toggleCard(var1, "wdClose", "Auto close", "Close the wardrobe after swapping.", var2, var3.wardrobeAutoClose, () -> {
            var3.wardrobeAutoClose = !var3.wardrobeAutoClose;
            DungeonsScreen.save();
        });
        int var6 = var3.wardrobeBinds.size();
        byte var7 = 26;
        int var8 = 34 + Math.max(1, var6) * (var7 + 4) + 6;
        Ui.card(var1, s.cx, var2, s.cw, var8);
        Ui.label(var1, s.font(), "Keybinds", "Add one, press a key, then click the slot in /wd.", s.cx + 10, var2 + 7, s.cw - 130);
        s.ui.button(var1, s.font(), "addBind", "+ Add keybind", s.cx + s.cw - 94, var2 + 9, 84, 16, var4, var5, true, () -> {
            MacroConfig.WdBind var2x = new MacroConfig.WdBind();
            var2x.set = 0;
            var3.wardrobeBinds.add(var2x);
            DungeonsScreen.save();
            s.listening = "bind" + (var3.wardrobeBinds.size() - 1);
            s.linkAfterKey = var2x;
            s.listenSet = var1xx -> {
                var2x.key = var1xx;
                DungeonsScreen.save();
            };
        });
        int var9 = var2 + 34;
        if (var6 == 0) {
            var1.text(s.font(), "No keybinds yet.", s.cx + 12, var9 + 8, -6382936, false);
        }

        for (int var10 = 0; var10 < var6; var10++) {
            MacroConfig.WdBind var11 = var3.wardrobeBinds.get(var10);
            boolean var12 = Ui.in(var4, var5, s.cx + 6, var9, s.cw - 12, var7);
            GuiUtil.roundedRect(var1, s.cx + 6, var9, s.cw - 12, var7, 7, var12 ? 486539263 : 285212671);
            s.keyButton(var1, "bind" + var10, var11.key, s.cx + 12, var9 + 5, var4, var5, var1x -> {
                var11.key = var1x;
                DungeonsScreen.save();
            });
            var1.text(s.font(), "→", s.cx + 100, var9 + 9, -6382936, false);
            int var13 = s.cx + 114;
            ItemStack[] var14 = var11.set > 0 ? Wardrobe.pieces(var11.set) : null;
            if (var14 != null) {
                for (int var15 = 0; var15 < 4; var15++) {
                    if (var14[var15] != null && !var14[var15].isEmpty()) {
                        var1.item(var14[var15], var13 + var15 * 17, var9 + 5);
                    } else {
                        GuiUtil.roundedRect(var1, var13 + var15 * 17 + 4, var9 + 11, 8, 4, 2, 553648127);
                    }
                }
            }

            int var29 = var13 + (var14 != null ? 74 : 0);
            boolean var16 = Wardrobe.linking() == var11;
            String var17 = var16 ? "waiting for a click in /wd..." : (var11.set > 0 ? "Slot " + var11.set : "Not linked");
            var1.text(s.font(), var17, var29, var9 + 9, var16 ? Theme.accent() : (var11.set > 0 ? -724230 : -2056112), false);
            s.ui
                .button(
                    var1,
                    s.font(),
                    "link" + var10,
                    var11.set > 0 ? "Relink" : "Link in /wd",
                    s.cx + s.cw - 106,
                    var9 + 5,
                    70,
                    16,
                    var4,
                    var5,
                    var11.set < 1,
                    () -> {
                        if (var11.key < 0) {
                            s.listening = "bind" + var3.wardrobeBinds.indexOf(var11);
                            s.linkAfterKey = var11;
                            s.listenSet = var1xx -> {
                                var11.key = var1xx;
                                DungeonsScreen.save();
                            };
                        } else {
                            Wardrobe.startLink(Minecraft.getInstance(), var11);
                        }
                    }
                );
            int var18 = var10;
            s.ui.button(var1, s.font(), "del" + var10, "✕", s.cx + s.cw - 30, var9 + 5, 18, 16, var4, var5, false, () -> {
                var3.wardrobeBinds.remove(var18);
                DungeonsScreen.save();
            });
            var9 += var7 + 4;
        }

        var2 += var8 + 4;
        byte var24 = 22;
        int var25 = 3 * (var24 - 2) + 4;
        Ui.card(var1, s.cx, var2, s.cw, 32 + var25 + 6);
        Ui.label(var1, s.font(), "Sets in the menu", "Which wardrobe slots the wardrobe menu shows.", s.cx + 10, var2 + 7, s.cw - 20);

        for (int var26 = 1; var26 <= 27; var26++) {
            int var27 = (var26 - 1) % 9;
            int var28 = (var26 - 1) / 9;
            int var30 = s.cx + 10 + var27 * (var24 + 4);
            int var31 = var2 + 32 + var28 * (var24 - 2);
            boolean var32 = var3.wardrobeShown.contains(var26);
            boolean var33 = Ui.in(var4, var5, var30, var31, var24, var24 - 4);
            float var19 = s.ui.ease("chip" + var26, var32 ? 1.0F : 0.0F);
            GuiUtil.roundedRect(var1, var30, var31, var24, var24 - 4, 5, Ui.blend(var33 ? 956301311 : 553648127, Theme.accent(224), var19));
            String var20 = String.valueOf(var26);
            var1.text(s.font(), var20, var30 + (var24 - s.font().width(var20)) / 2, var31 + 5, var32 ? Theme.onAccent() : -724230, false);
            int var21 = var26;
            s.ui.hit(var30, var31, var24, var24 - 4, () -> {
                if (!var3.wardrobeShown.remove(Integer.valueOf(var21))) {
                    var3.wardrobeShown.add(var21);
                }

                DungeonsScreen.save();
            });
        }

        return var2 + 32 + var25 + 10;
    }
}
