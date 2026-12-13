package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.core.MacroConfig;
import com.ryclient.dungeons.PetBook;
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

/** Pets and equipment sections. */
public final class PetsPage {
    private PetsPage() {
    }

    static int eqBody(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = WardrobePage.toggleKeyCard(s, 
            var1, "eqOn", "Custom equipment menu", "Cards for each set in menus with \"Equipment\" in the title.", var2, var3.eqOn, () -> {
                var3.eqOn = !var3.eqOn;
                DungeonsScreen.save();
            }, null, 0, null
        );
        return !var3.eqOn ? var2 : MenuLookPage.menuLook(s, var1, "eq", var3.eqLook, var2, () -> Minecraft.getInstance().gui.setScreen(EquipmentScreen.preview(s)));
    }

    static int petBody(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = WardrobePage.toggleKeyCard(s, var1, "petOn", "Custom pets menu", "Key opens /pets; hold it and let go over a pet to summon it.", var2, var3.petOn, () -> {
            var3.petOn = !var3.petOn;
            DungeonsScreen.save();
        }, "petKey", var3.petMenuKey, var1x -> {
            var3.petMenuKey = var1x;
            DungeonsScreen.save();
        });
        if (var3.petOn) {
            s.segModes = new String[]{"Icon", "Icon + name", "Icon + name + level"};
            s.segLabel = "Card shows";
            s.segGet = () -> var3.petDisplay;
            s.segSet = var1x -> var3.petDisplay = var1x;
            var2 = MenuLookPage.menuLook(s, var1, "pet", var3.petLook, var2, () -> Minecraft.getInstance().gui.setScreen(PetsScreen.preview(s)));
            s.segModes = null;
            var2 = s.fold(
                    var1,
                    "petLists",
                    "Pet lists",
                    var3.petList >= 0 && !var3.petLists.isEmpty() ? var3.petLists.get(Math.min(var3.petList, var3.petLists.size() - 1)).name : "None",
                    true,
                    var2,
                    var3xx -> petLists(s, var1, var3xx, var3)
                )
                + 4;
        }

        return s.fold(
                var1,
                "petOther",
                "Other settings",
                null,
                false,
                var2,
                var3xx -> {
                    var3xx = s.toggleCard(
                        var1, "petClose", "Auto close /pets", "Close the pets menu after picking a pet.", var3xx, var3.petAutoClose, () -> {
                            var3.petAutoClose = !var3.petAutoClose;
                            DungeonsScreen.save();
                        }
                    );
                    return s.fold(
                            var1,
                            "petBar",
                            "Bottom bar buttons",
                            var3.petHiddenButtons.isEmpty() ? null : var3.petHiddenButtons.size() + " hidden",
                            false,
                            var3xx,
                            var3xxx -> petButtons(s, var1, var3xxx, var3)
                        )
                        + 4;
                }
            )
            + 4;
    }

    static int petButtons(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        LinkedHashSet<String> var6 = new LinkedHashSet<>(var3.petButtons);
        var6.addAll(var3.petHiddenButtons);
        var1.text(s.font(), "Click a button to show or hide it in the pets menu.", s.cx + 4, var2 + 2, -6382936, false);
        var2 += 16;
        if (var6.isEmpty()) {
            var1.text(s.font(), "Open /pets once so RyClient can see its buttons.", s.cx + 4, var2, -6382936, false);
            return var2 + 14;
        } else {
            int var7 = s.cx + 4;

            for (String var9 : var6) {
                int var10 = s.font().width(var9) + 16;
                if (var7 + var10 > s.cx + s.cw - 4) {
                    var7 = s.cx + 4;
                    var2 += 19;
                }

                boolean var11 = !var3.petHiddenButtons.contains(var9);
                boolean var12 = Ui.in(var4, var5, var7, var2, var10, 15);
                float var13 = s.ui.ease("pb" + var9, var11 ? 1.0F : 0.0F);
                GuiUtil.roundedRect(var1, var7, var2, var10, 15, 7, Ui.blend(var12 ? 822083583 : 352321535, Theme.accent(224), var13));
                var1.text(s.font(), var9, var7 + 8, var2 + 4, var11 ? Theme.onAccent() : -6382936, false);
                s.ui.hit(var7, var2, var10, 15, () -> {
                    if (!var3.petHiddenButtons.remove(var9)) {
                        var3.petHiddenButtons.add(var9);
                    }

                    DungeonsScreen.save();
                });
                var7 += var10 + 4;
            }

            return var2 + 19;
        }
    }

    static int petLists(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        List var6 = var3.petLists;
        if (var3.petList >= var6.size()) {
            var3.petList = var6.size() - 1;
        }

        String var7 = var3.petList < 0 ? "None" : ((MacroConfig.PetList)var6.get(var3.petList)).name;
        int var8 = s.listDrop ? var6.size() + 2 : 0;
        Ui.card(var1, s.cx, var2, s.cw, 32 + var8 * 18 + (s.listDrop ? 4 : 0));
        var1.text(s.font(), "Active list", s.cx + 10, var2 + 12, -724230, false);
        int var9 = s.cx + 80;
        int var10 = Math.min(180, s.cw - 90);
        boolean var11 = Ui.in(var4, var5, var9, var2 + 7, var10, 18);
        GuiUtil.roundedRect(var1, var9, var2 + 7, var10, 18, 6, s.listDrop ? Theme.accent() : (var11 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var9 + 1, var2 + 8, var10 - 2, 16, 5, Theme.field());
        var1.text(s.font(), var7, var9 + 8, var2 + 12, -724230, false);
        var1.text(s.font(), s.listDrop ? "▾" : "▸", var9 + var10 - 14, var2 + 12, -6382936, false);
        s.ui.hit(var9, var2 + 7, var10, 18, () -> s.listDrop = !s.listDrop);
        if (s.listDrop) {
            int var12 = var2 + 30;

            for (int var13 = -1; var13 <= var6.size(); var13++) {
                String var14 = var13 < 0 ? "None  (all pets)" : (var13 < var6.size() ? ((MacroConfig.PetList)var6.get(var13)).name : "+ New list");
                boolean var15 = var13 == var3.petList || var13 < 0 && var3.petList < 0;
                boolean var16 = Ui.in(var4, var5, var9, var12, var10, 17);
                if (var16 || var15) {
                    GuiUtil.roundedRect(var1, var9, var12, var10, 17, 5, var15 ? Theme.accent(80) : 419430399);
                }

                var1.text(s.font(), var14, var9 + 8, var12 + 5, var13 == var6.size() ? Theme.accent() : -724230, false);
                int var17 = var13;
                s.ui.hit(var9, var12, var10, 17, () -> {
                    if (var17 == var6.size()) {
                        MacroConfig.PetList var4x = new MacroConfig.PetList();
                        var4x.name = var6.isEmpty() ? "Dungeons" : "List " + (var6.size() + 1);
                        var6.add(var4x);
                    }

                    var3.petList = var17;
                    s.listDrop = false;
                    DungeonsScreen.save();
                });
                var12 += 18;
            }
        }

        var2 += 36 + var8 * 18 + (s.listDrop ? 4 : 0);
        if (var3.petList < 0) {
            return var2;
        } else {
            MacroConfig.PetList var34 = (MacroConfig.PetList)var6.get(var3.petList);
            Ui.card(var1, s.cx, var2, s.cw, 30);
            var1.text(s.font(), "Name", s.cx + 10, var2 + 11, -6382936, false);
            int var35 = s.cx + 44;
            byte var36 = 120;
            boolean var37 = "plName".equals(s.editId);
            GuiUtil.roundedRect(
                var1, var35, var2 + 7, var36, 16, 5, var37 ? Theme.accent() : (Ui.in(var4, var5, var35, var2 + 7, var36, 16) ? 822083583 : 419430399)
            );
            GuiUtil.roundedRect(var1, var35 + 1, var2 + 8, var36 - 2, 14, 4, Theme.field());
            String var38 = var37 ? s.editBuf.toString() : var34.name;
            var38 = s.font().plainSubstrByWidth(var38, var36 - 12);
            var1.text(s.font(), var38, var35 + 6, var2 + 11, -724230, false);
            if (var37 && System.currentTimeMillis() / 500L % 2L == 0L) {
                var1.fill(var35 + 7 + s.font().width(var38), var2 + 10, var35 + 8 + s.font().width(var38), var2 + 20, -724230);
            }

            s.ui.hit(var35, var2 + 7, var36, 16, () -> {
                s.editId = "plName";
                s.editBuf.setLength(0);
                s.editBuf.append(var34.name);
                s.editText = var1xx -> var34.name = var1xx.length() > 20 ? var1xx.substring(0, 20) : var1xx;
            });
            String[] var40 = new String[]{"Show all", "Only these", "Hide these"};
            int var18 = var35 + var36 + 12;

            for (int var19 = 0; var19 < var40.length; var19++) {
                int var20 = s.font().width(var40[var19]) + 14;
                boolean var21 = Ui.in(var4, var5, var18, var2 + 7, var20, 16);
                float var22 = s.ui.ease("plm" + var19, var34.mode == var19 ? 1.0F : 0.0F);
                GuiUtil.roundedRect(var1, var18, var2 + 7, var20, 16, 6, Ui.blend(var21 ? 822083583 : 419430399, Theme.accent(224), var22));
                var1.text(s.font(), var40[var19], var18 + 7, var2 + 11, var34.mode == var19 ? Theme.onAccent() : -724230, false);
                int var23 = var19;
                s.ui.hit(var18, var2 + 7, var20, 16, () -> {
                    var34.mode = var23;
                    DungeonsScreen.save();
                });
                var18 += var20 + 3;
            }

            s.ui.button(var1, s.font(), "plDel", "Delete", s.cx + s.cw - 56, var2 + 7, 46, 16, var4, var5, false, () -> {
                var6.remove(var34);
                var3.petList = -1;
                DungeonsScreen.save();
            });
            var2 += 34;
            List var41 = PetBook.pets();
            byte var42 = 22;
            int var43 = Math.max(1, (s.cw - 20) / (var42 + 4));
            int var44 = Math.max(1, (var41.size() + var43 - 1) / var43);
            int var45 = var41.isEmpty() ? 30 : 26 + var44 * (var42 + 4) + 4;
            Ui.card(var1, s.cx, var2, s.cw, var45);
            String var24 = var34.mode == 0
                ? "Showing every pet. Pick \"Only these\" or \"Hide these\" to use the picks below."
                : (var34.mode == 1 ? "Highlighted pets are the only ones shown." : "Highlighted pets are hidden.");
            if (!var41.isEmpty()) {
                var1.text(s.font(), s.font().plainSubstrByWidth(var24, s.cw - 20), s.cx + 10, var2 + 9, -6382936, false);
            }

            if (var41.isEmpty()) {
                var1.text(s.font(), "Open /pets once so RyClient can learn your pets.", s.cx + 10, var2 + 9, -6382936, false);
                return var2 + var45 + 4;
            } else {
                for (int var25 = 0; var25 < var41.size(); var25++) {
                    PetBook.Pet var26 = (PetBook.Pet)var41.get(var25);
                    int var27 = s.cx + 10 + var25 % var43 * (var42 + 4);
                    int var28 = var2 + 24 + var25 / var43 * (var42 + 4);
                    boolean var29 = var34.pets.contains(var26.name());
                    boolean var30 = Ui.in(var4, var5, var27, var28, var42, var42);
                    float var31 = s.ui.ease("plp" + var26.name(), var29 ? 1.0F : 0.0F);
                    if (var29) {
                        GuiUtil.roundedPanel(var1, var27, var28, var42, var42, 6, Ui.blend(419430399, Theme.accent(80), var31), Theme.accent());
                    } else {
                        GuiUtil.roundedRect(var1, var27, var28, var42, var42, 6, var30 ? 822083583 : 352321535);
                    }

                    var1.item(var26.item(), var27 + 3, var28 + 3);
                    if (var30) {
                        var1.setTooltipForNextFrame(s.font(), var26.item(), var4, var5);
                    }

                    s.ui.hit(var27, var28, var42, var42, () -> {
                        if (!var34.pets.remove(var26.name())) {
                            var34.pets.add(var26.name());
                        }

                        DungeonsScreen.save();
                    });
                }

                return var2 + var45 + 4;
            }
        }
    }
}
