package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.core.MacroConfig;
import com.ryclient.dungeons.Loadouts;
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

/** Loadouts section. */
public final class LoadoutPage {
    private LoadoutPage() {
    }

    static int loadoutBody(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = WardrobePage.toggleKeyCard(s, var1, "ldOn", "Loadout swapper", "Menu key opens your loadouts; keybinds swap through /loadout.", var2, var3.ldOn, () -> {
            var3.ldOn = !var3.ldOn;
            DungeonsScreen.save();
        }, "ldMenuKey", var3.ldMenuKey, var1x -> {
            var3.ldMenuKey = var1x;
            DungeonsScreen.save();
        });
        if (!var3.ldOn) {
            return var2;
        } else {
            s.segModes = new String[]{"Horizontal", "Vertical"};
            s.segLabel = "/loadout layout";
            s.segGet = () -> var3.ldLayout;
            s.segSet = var1x -> var3.ldLayout = var1x;
            var2 = MenuLookPage.menuLook(s, var1, "ld", var3.ldLook, var2, () -> Minecraft.getInstance().gui.setScreen(new LoadoutMenuScreen(true)));
            s.segModes = null;
            return s.fold(var1, "ldOther", "Other settings", null, false, var2, var3xx -> loadoutOther(s, var1, var3xx, var3)) + 4;
        }
    }

    static int loadoutOther(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        Ui.card(var1, s.cx, var2, s.cw, 36);
        Ui.label(
            var1, s.font(), "Custom /loadout menu", "Current loadout on the left, your loadouts as cards on the right.", s.cx + 10, var2 + 7, s.cw - 140
        );
        s.ui
            .button(
                var1,
                s.font(),
                "ldMenuPrev",
                "Preview",
                s.cx + s.cw - 110,
                var2 + 10,
                64,
                16,
                var4,
                var5,
                false,
                () -> Minecraft.getInstance().gui.setScreen(LoadoutScreen.preview(s))
            );
        s.ui.toggle(var1, "ldMenuOn", s.cx + s.cw - 36, var2 + 12, var3.ldMenuOn, () -> {
            var3.ldMenuOn = !var3.ldMenuOn;
            DungeonsScreen.save();
        });
        var2 += 40;
        var2 = s.toggleCard(var1, "ldClose", "Auto close", "Close /loadout after swapping.", var2, var3.ldAutoClose, () -> {
            var3.ldAutoClose = !var3.ldAutoClose;
            DungeonsScreen.save();
        });
        int var6 = var3.ldBinds.size();
        byte var7 = 26;
        int var8 = 34 + Math.max(1, var6) * (var7 + 4) + 6;
        Ui.card(var1, s.cx, var2, s.cw, var8);
        Ui.label(var1, s.font(), "Keybinds", "Add one, press a key, then click the loadout in /loadout.", s.cx + 10, var2 + 7, s.cw - 130);
        s.ui.button(var1, s.font(), "ldAdd", "+ Add keybind", s.cx + s.cw - 94, var2 + 9, 84, 16, var4, var5, true, () -> {
            MacroConfig.LdBind var2x = new MacroConfig.LdBind();
            var3.ldBinds.add(var2x);
            DungeonsScreen.save();
            s.listening = "ldbind" + (var3.ldBinds.size() - 1);
            s.ldAfterKey = var2x;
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
            MacroConfig.LdBind var11 = var3.ldBinds.get(var10);
            boolean var12 = Ui.in(var4, var5, s.cx + 6, var9, s.cw - 12, var7);
            GuiUtil.roundedRect(var1, s.cx + 6, var9, s.cw - 12, var7, 7, var12 ? 486539263 : 285212671);
            s.keyButton(var1, "ldbind" + var10, var11.key, s.cx + 12, var9 + 5, var4, var5, var1x -> {
                var11.key = var1x;
                DungeonsScreen.save();
            });
            var1.text(s.font(), "→", s.cx + 100, var9 + 9, -6382936, false);
            int var13 = s.cx + 114;
            ItemStack var14 = var11.name.isEmpty() ? ItemStack.EMPTY : Loadouts.icon(var11.name);
            if (!var14.isEmpty()) {
                var1.item(var14, var13, var9 + 5);
                var13 += 20;
            }

            boolean var15 = Loadouts.linking() == var11;
            String var16 = var15 ? "waiting for a click in /loadout..." : (var11.name.isEmpty() ? "Not linked" : var11.name);
            var1.text(
                s.font(),
                s.font().plainSubstrByWidth(var16, s.cx + s.cw - 116 - var13),
                var13,
                var9 + 9,
                var15 ? Theme.accent() : (var11.name.isEmpty() ? -2056112 : -724230),
                false
            );
            s.ui
                .button(
                    var1,
                    s.font(),
                    "ldlink" + var10,
                    var11.name.isEmpty() ? "Link" : "Relink",
                    s.cx + s.cw - 106,
                    var9 + 5,
                    70,
                    16,
                    var4,
                    var5,
                    var11.name.isEmpty(),
                    () -> {
                        if (var11.key < 0) {
                            s.listening = "ldbind" + var3.ldBinds.indexOf(var11);
                            s.ldAfterKey = var11;
                            s.listenSet = var1xx -> {
                                var11.key = var1xx;
                                DungeonsScreen.save();
                            };
                        } else {
                            Loadouts.startLink(Minecraft.getInstance(), var11);
                        }
                    }
                );
            int var17 = var10;
            s.ui.button(var1, s.font(), "lddel" + var10, "✕", s.cx + s.cw - 30, var9 + 5, 18, 16, var4, var5, false, () -> {
                var3.ldBinds.remove(var17);
                DungeonsScreen.save();
            });
            var9 += var7 + 4;
        }

        return var2 + var8 + 4;
    }
}
