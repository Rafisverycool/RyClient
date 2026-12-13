package com.altarmacro.gui.dungeons;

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

public class DungeonsScreen extends BrowserScreen {
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int h;
    private int catW;
    private int cx;
    private int cw;
    private int viewTop;
    private int viewBottom;
    private int scroll;
    private int contentH;
    private static final String[] SECTIONS = new String[]{"Wardrobe Swapper", "Loadout Swapper", "Leap Menu", "Equipment Menu", "Pets Menu"};
    private static final String[] FEATURES = new String[]{"fWd", "fLd", "fLeap", "fEq", "fPet"};
    private final int[] sectionY = new int[SECTIONS.length];
    private int pmx;
    private int pmy;
    private int clipTop;
    private int clipBot;
    private final Map<String, Integer> foldH = new HashMap<>();
    private MacroConfig.LdBind ldAfterKey;
    private String[] segModes;
    private String segLabel;
    private IntSupplier segGet;
    private IntConsumer segSet;
    private int dragX;
    private int dragW;
    private int[] dragRange;
    private IntConsumer dragSet;
    private String editId;
    private final StringBuilder editBuf = new StringBuilder();
    private IntConsumer editSet;
    private int[] editRange;
    private double clickX;
    private boolean textOn;
    private Consumer<String> editText;
    private boolean listDrop;
    private ColorPicker picker;
    private static final Set<String> OPEN = new HashSet<>();
    private String listening;
    private IntConsumer listenSet;
    private MacroConfig.WdBind linkAfterKey;
    private String copiedNote;
    private long copiedAt;

    private int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, DungeonsScreen.Body var7) {
        float var8 = this.ui.ease("dd:" + var2, OPEN.contains(var2) ? 1.0F : 0.0F);
        int var9 = this.foldH.getOrDefault(var2, 0);
        int var10 = 26 + Math.round((var9 + 4) * var8);
        Ui.card(var1, this.cx, var6, this.cw, var10);
        this.dropHeader(var1, var2, var3, var6, this.pmx, this.pmy);
        if (var4 != null) {
            int var11 = this.font.width(var4) + 10;
            int var12 = this.cx + this.cw - 26 - var11;
            GuiUtil.roundedRect(var1, var12, var6 + 6, var11, 14, 7, var5 ? Theme.accent(96) : 419430399);
            var1.text(this.font, var4, var12 + 5, var6 + 9, var5 ? -724230 : -6382936, false);
        }

        if (var8 < 0.01F) {
            return var6 + var10;
        } else {
            int var16 = this.clipTop;
            int var17 = this.clipBot;
            this.clipTop = Math.max(var16, var6 + 26);
            this.clipBot = Math.max(this.clipTop, Math.min(var17, var6 + var10));
            var1.enableScissor(this.cx, this.clipTop, this.cx + this.cw, this.clipBot);
            this.ui.clip(this.clipTop, this.clipBot);
            int var13 = this.cx;
            int var14 = this.cw;
            this.cx += 8;
            this.cw -= 16;
            int var15 = var7.draw(var6 + 28);
            this.cx = var13;
            this.cw = var14;
            this.foldH.put(var2, var15 - (var6 + 28));
            var1.disableScissor();
            this.clipTop = var16;
            this.clipBot = var17;
            this.ui.clip(var16, var17);
            return var6 + var10;
        }
    }

    private int toggleKeyCard(
        GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7, String var8, int var9, IntConsumer var10
    ) {
        Ui.card(var1, this.cx, var5, this.cw, 36);
        Ui.label(var1, this.font, var3, var4, this.cx + 10, var5 + 7, this.cw - (var8 != null ? 150 : 60));
        if (var8 != null) {
            this.keyButton(var1, var8, var9, this.cx + this.cw - 128, var5 + 10, this.pmx, this.pmy, var10);
        }

        this.ui.toggle(var1, var2, this.cx + this.cw - 36, var5 + 12, var6, var7);
        return var5 + 40;
    }

    private int wardrobeBody(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        var2 = this.toggleKeyCard(var1, "wdOn", "Wardrobe swapper", "Menu key opens your sets; keybinds swap directly.", var2, var3.wardrobeOn, () -> {
            var3.wardrobeOn = !var3.wardrobeOn;
            save();
        }, "menuKey", var3.wardrobeMenuKey, var1x -> {
            var3.wardrobeMenuKey = var1x;
            save();
        });
        if (!var3.wardrobeOn) {
            return var2;
        } else {
            var2 = this.appearanceCard(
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
            return this.fold(var1, "wdOther", "Other settings", null, false, var2, var3xx -> this.wardrobeOther(var1, var3xx, var3)) + 4;
        }
    }

    private int wardrobeOther(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        var2 = this.toggleCard(var1, "wdClose", "Auto close", "Close the wardrobe after swapping.", var2, var3.wardrobeAutoClose, () -> {
            var3.wardrobeAutoClose = !var3.wardrobeAutoClose;
            save();
        });
        int var6 = var3.wardrobeBinds.size();
        byte var7 = 26;
        int var8 = 34 + Math.max(1, var6) * (var7 + 4) + 6;
        Ui.card(var1, this.cx, var2, this.cw, var8);
        Ui.label(var1, this.font, "Keybinds", "Add one, press a key, then click the slot in /wd.", this.cx + 10, var2 + 7, this.cw - 130);
        this.ui.button(var1, this.font, "addBind", "+ Add keybind", this.cx + this.cw - 94, var2 + 9, 84, 16, var4, var5, true, () -> {
            MacroConfig.WdBind var2x = new MacroConfig.WdBind();
            var2x.set = 0;
            var3.wardrobeBinds.add(var2x);
            save();
            this.listening = "bind" + (var3.wardrobeBinds.size() - 1);
            this.linkAfterKey = var2x;
            this.listenSet = var1xx -> {
                var2x.key = var1xx;
                save();
            };
        });
        int var9 = var2 + 34;
        if (var6 == 0) {
            var1.text(this.font, "No keybinds yet.", this.cx + 12, var9 + 8, -6382936, false);
        }

        for (int var10 = 0; var10 < var6; var10++) {
            MacroConfig.WdBind var11 = var3.wardrobeBinds.get(var10);
            boolean var12 = Ui.in(var4, var5, this.cx + 6, var9, this.cw - 12, var7);
            GuiUtil.roundedRect(var1, this.cx + 6, var9, this.cw - 12, var7, 7, var12 ? 486539263 : 285212671);
            this.keyButton(var1, "bind" + var10, var11.key, this.cx + 12, var9 + 5, var4, var5, var1x -> {
                var11.key = var1x;
                save();
            });
            var1.text(this.font, "→", this.cx + 100, var9 + 9, -6382936, false);
            int var13 = this.cx + 114;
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
            var1.text(this.font, var17, var29, var9 + 9, var16 ? Theme.accent() : (var11.set > 0 ? -724230 : -2056112), false);
            this.ui
                .button(
                    var1,
                    this.font,
                    "link" + var10,
                    var11.set > 0 ? "Relink" : "Link in /wd",
                    this.cx + this.cw - 106,
                    var9 + 5,
                    70,
                    16,
                    var4,
                    var5,
                    var11.set < 1,
                    () -> {
                        if (var11.key < 0) {
                            this.listening = "bind" + var3.wardrobeBinds.indexOf(var11);
                            this.linkAfterKey = var11;
                            this.listenSet = var1xx -> {
                                var11.key = var1xx;
                                save();
                            };
                        } else {
                            Wardrobe.startLink(Minecraft.getInstance(), var11);
                        }
                    }
                );
            int var18 = var10;
            this.ui.button(var1, this.font, "del" + var10, "✕", this.cx + this.cw - 30, var9 + 5, 18, 16, var4, var5, false, () -> {
                var3.wardrobeBinds.remove(var18);
                save();
            });
            var9 += var7 + 4;
        }

        var2 += var8 + 4;
        byte var24 = 22;
        int var25 = 3 * (var24 - 2) + 4;
        Ui.card(var1, this.cx, var2, this.cw, 32 + var25 + 6);
        Ui.label(var1, this.font, "Sets in the menu", "Which wardrobe slots the wardrobe menu shows.", this.cx + 10, var2 + 7, this.cw - 20);

        for (int var26 = 1; var26 <= 27; var26++) {
            int var27 = (var26 - 1) % 9;
            int var28 = (var26 - 1) / 9;
            int var30 = this.cx + 10 + var27 * (var24 + 4);
            int var31 = var2 + 32 + var28 * (var24 - 2);
            boolean var32 = var3.wardrobeShown.contains(var26);
            boolean var33 = Ui.in(var4, var5, var30, var31, var24, var24 - 4);
            float var19 = this.ui.ease("chip" + var26, var32 ? 1.0F : 0.0F);
            GuiUtil.roundedRect(var1, var30, var31, var24, var24 - 4, 5, Ui.blend(var33 ? 956301311 : 553648127, Theme.accent(224), var19));
            String var20 = String.valueOf(var26);
            var1.text(this.font, var20, var30 + (var24 - this.font.width(var20)) / 2, var31 + 5, var32 ? Theme.onAccent() : -724230, false);
            int var21 = var26;
            this.ui.hit(var30, var31, var24, var24 - 4, () -> {
                if (!var3.wardrobeShown.remove(Integer.valueOf(var21))) {
                    var3.wardrobeShown.add(var21);
                }

                save();
            });
        }

        return var2 + 32 + var25 + 10;
    }

    private int loadoutBody(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = this.toggleKeyCard(var1, "ldOn", "Loadout swapper", "Menu key opens your loadouts; keybinds swap through /loadout.", var2, var3.ldOn, () -> {
            var3.ldOn = !var3.ldOn;
            save();
        }, "ldMenuKey", var3.ldMenuKey, var1x -> {
            var3.ldMenuKey = var1x;
            save();
        });
        if (!var3.ldOn) {
            return var2;
        } else {
            this.segModes = new String[]{"Horizontal", "Vertical"};
            this.segLabel = "/loadout layout";
            this.segGet = () -> var3.ldLayout;
            this.segSet = var1x -> var3.ldLayout = var1x;
            var2 = this.menuLook(var1, "ld", var3.ldLook, var2, () -> Minecraft.getInstance().gui.setScreen(new LoadoutMenuScreen(true)));
            this.segModes = null;
            return this.fold(var1, "ldOther", "Other settings", null, false, var2, var3xx -> this.loadoutOther(var1, var3xx, var3)) + 4;
        }
    }

    private int loadoutOther(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        Ui.card(var1, this.cx, var2, this.cw, 36);
        Ui.label(
            var1, this.font, "Custom /loadout menu", "Current loadout on the left, your loadouts as cards on the right.", this.cx + 10, var2 + 7, this.cw - 140
        );
        this.ui
            .button(
                var1,
                this.font,
                "ldMenuPrev",
                "Preview",
                this.cx + this.cw - 110,
                var2 + 10,
                64,
                16,
                var4,
                var5,
                false,
                () -> Minecraft.getInstance().gui.setScreen(LoadoutScreen.preview(this))
            );
        this.ui.toggle(var1, "ldMenuOn", this.cx + this.cw - 36, var2 + 12, var3.ldMenuOn, () -> {
            var3.ldMenuOn = !var3.ldMenuOn;
            save();
        });
        var2 += 40;
        var2 = this.toggleCard(var1, "ldClose", "Auto close", "Close /loadout after swapping.", var2, var3.ldAutoClose, () -> {
            var3.ldAutoClose = !var3.ldAutoClose;
            save();
        });
        int var6 = var3.ldBinds.size();
        byte var7 = 26;
        int var8 = 34 + Math.max(1, var6) * (var7 + 4) + 6;
        Ui.card(var1, this.cx, var2, this.cw, var8);
        Ui.label(var1, this.font, "Keybinds", "Add one, press a key, then click the loadout in /loadout.", this.cx + 10, var2 + 7, this.cw - 130);
        this.ui.button(var1, this.font, "ldAdd", "+ Add keybind", this.cx + this.cw - 94, var2 + 9, 84, 16, var4, var5, true, () -> {
            MacroConfig.LdBind var2x = new MacroConfig.LdBind();
            var3.ldBinds.add(var2x);
            save();
            this.listening = "ldbind" + (var3.ldBinds.size() - 1);
            this.ldAfterKey = var2x;
            this.listenSet = var1xx -> {
                var2x.key = var1xx;
                save();
            };
        });
        int var9 = var2 + 34;
        if (var6 == 0) {
            var1.text(this.font, "No keybinds yet.", this.cx + 12, var9 + 8, -6382936, false);
        }

        for (int var10 = 0; var10 < var6; var10++) {
            MacroConfig.LdBind var11 = var3.ldBinds.get(var10);
            boolean var12 = Ui.in(var4, var5, this.cx + 6, var9, this.cw - 12, var7);
            GuiUtil.roundedRect(var1, this.cx + 6, var9, this.cw - 12, var7, 7, var12 ? 486539263 : 285212671);
            this.keyButton(var1, "ldbind" + var10, var11.key, this.cx + 12, var9 + 5, var4, var5, var1x -> {
                var11.key = var1x;
                save();
            });
            var1.text(this.font, "→", this.cx + 100, var9 + 9, -6382936, false);
            int var13 = this.cx + 114;
            ItemStack var14 = var11.name.isEmpty() ? ItemStack.EMPTY : Loadouts.icon(var11.name);
            if (!var14.isEmpty()) {
                var1.item(var14, var13, var9 + 5);
                var13 += 20;
            }

            boolean var15 = Loadouts.linking() == var11;
            String var16 = var15 ? "waiting for a click in /loadout..." : (var11.name.isEmpty() ? "Not linked" : var11.name);
            var1.text(
                this.font,
                this.font.plainSubstrByWidth(var16, this.cx + this.cw - 116 - var13),
                var13,
                var9 + 9,
                var15 ? Theme.accent() : (var11.name.isEmpty() ? -2056112 : -724230),
                false
            );
            this.ui
                .button(
                    var1,
                    this.font,
                    "ldlink" + var10,
                    var11.name.isEmpty() ? "Link" : "Relink",
                    this.cx + this.cw - 106,
                    var9 + 5,
                    70,
                    16,
                    var4,
                    var5,
                    var11.name.isEmpty(),
                    () -> {
                        if (var11.key < 0) {
                            this.listening = "ldbind" + var3.ldBinds.indexOf(var11);
                            this.ldAfterKey = var11;
                            this.listenSet = var1xx -> {
                                var11.key = var1xx;
                                save();
                            };
                        } else {
                            Loadouts.startLink(Minecraft.getInstance(), var11);
                        }
                    }
                );
            int var17 = var10;
            this.ui.button(var1, this.font, "lddel" + var10, "✕", this.cx + this.cw - 30, var9 + 5, 18, 16, var4, var5, false, () -> {
                var3.ldBinds.remove(var17);
                save();
            });
            var9 += var7 + 4;
        }

        return var2 + var8 + 4;
    }

    private int leapBody(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        var2 = this.toggleKeyCard(
            var1, "leapOn", "Custom leap menu", "Replaces the Spirit Leap menu with teammate cards (1-4 to leap).", var2, var3.leapOn, () -> {
                var3.leapOn = !var3.leapOn;
                save();
            }, null, 0, null
        );
        if (!var3.leapOn) {
            return var2;
        } else {
            var2 = this.appearanceCard(
                var1,
                "leapLook",
                var2,
                var4,
                var5,
                new String[]{"Size", "Card width", "Card height", "Corner radius", "Gap between columns", "Gap between rows", "Face size"},
                new IntSupplier[]{
                    () -> var3.leapScale,
                    () -> var3.leapCardW,
                    () -> var3.leapCardH,
                    () -> var3.leapRadius,
                    () -> var3.leapGapX,
                    () -> var3.leapGapY,
                    () -> var3.leapFace
                },
                new IntConsumer[]{
                    var1x -> var3.leapScale = var1x,
                    var1x -> var3.leapCardW = var1x,
                    var1x -> var3.leapCardH = var1x,
                    var1x -> var3.leapRadius = var1x,
                    var1x -> var3.leapGapX = var1x,
                    var1x -> var3.leapGapY = var1x,
                    var1x -> var3.leapFace = var1x
                },
                new int[][]{{50, 200, 10}, {120, 320, 10}, {40, 120, 4}, {0, 40, 2}, {0, 200, 4}, {0, 100, 2}, {16, 64, 4}},
                () -> var3.leapBorder,
                () -> var3.leapBorder = !var3.leapBorder,
                () -> {
                    MacroConfig.DungeonsCfg var1x = new MacroConfig.DungeonsCfg();
                    var3.leapScale = var1x.leapScale;
                    var3.leapCardW = var1x.leapCardW;
                    var3.leapCardH = var1x.leapCardH;
                    var3.leapRadius = var1x.leapRadius;
                    var3.leapGapX = var1x.leapGapX;
                    var3.leapGapY = var1x.leapGapY;
                    var3.leapFace = var1x.leapFace;
                    var3.leapBorder = var1x.leapBorder;
                },
                new String[]{"Background", "Card", "Hover"},
                new IntSupplier[]{() -> var3.leapBg, () -> var3.leapCard, () -> var3.leapHover},
                new IntConsumer[]{var1x -> var3.leapBg = var1x, var1x -> var3.leapCard = var1x, var1x -> var3.leapHover = var1x},
                "leap",
                "Preview & arrange",
                () -> Minecraft.getInstance().gui.setScreen(new LeapScreen(null))
            );
            return this.fold(
                    var1,
                    "leapOther",
                    "Other settings",
                    null,
                    false,
                    var2,
                    var3xx -> {
                        var3xx = this.toggleCard(
                            var1, "leapClose", "Auto close", "Close the menu as soon as you pick someone.", var3xx, var3.leapAutoClose, () -> {
                                var3.leapAutoClose = !var3.leapAutoClose;
                                save();
                            }
                        );
                        var3xx = this.toggleCard(
                            var1, "leapCls", "Class colors", "Colour each card by the player's class.", var3xx, var3.leapClassColors, () -> {
                                var3.leapClassColors = !var3.leapClassColors;
                                save();
                            }
                        );
                        return this.toggleCard(
                            var1, "leapFull", "Full class color cards", "Fill the whole card with the class colour.", var3xx, var3.leapFullColor, () -> {
                                var3.leapFullColor = !var3.leapFullColor;
                                save();
                            }
                        );
                    }
                )
                + 4;
        }
    }

    private int eqBody(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = this.toggleKeyCard(
            var1, "eqOn", "Custom equipment menu", "Cards for each set in menus with \"Equipment\" in the title.", var2, var3.eqOn, () -> {
                var3.eqOn = !var3.eqOn;
                save();
            }, null, 0, null
        );
        return !var3.eqOn ? var2 : this.menuLook(var1, "eq", var3.eqLook, var2, () -> Minecraft.getInstance().gui.setScreen(EquipmentScreen.preview(this)));
    }

    private int petBody(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        var2 = this.toggleKeyCard(var1, "petOn", "Custom pets menu", "Key opens /pets; hold it and let go over a pet to summon it.", var2, var3.petOn, () -> {
            var3.petOn = !var3.petOn;
            save();
        }, "petKey", var3.petMenuKey, var1x -> {
            var3.petMenuKey = var1x;
            save();
        });
        if (var3.petOn) {
            this.segModes = new String[]{"Icon", "Icon + name", "Icon + name + level"};
            this.segLabel = "Card shows";
            this.segGet = () -> var3.petDisplay;
            this.segSet = var1x -> var3.petDisplay = var1x;
            var2 = this.menuLook(var1, "pet", var3.petLook, var2, () -> Minecraft.getInstance().gui.setScreen(PetsScreen.preview(this)));
            this.segModes = null;
            var2 = this.fold(
                    var1,
                    "petLists",
                    "Pet lists",
                    var3.petList >= 0 && !var3.petLists.isEmpty() ? var3.petLists.get(Math.min(var3.petList, var3.petLists.size() - 1)).name : "None",
                    true,
                    var2,
                    var3xx -> this.petLists(var1, var3xx, var3)
                )
                + 4;
        }

        return this.fold(
                var1,
                "petOther",
                "Other settings",
                null,
                false,
                var2,
                var3xx -> {
                    var3xx = this.toggleCard(
                        var1, "petClose", "Auto close /pets", "Close the pets menu after picking a pet.", var3xx, var3.petAutoClose, () -> {
                            var3.petAutoClose = !var3.petAutoClose;
                            save();
                        }
                    );
                    return this.fold(
                            var1,
                            "petBar",
                            "Bottom bar buttons",
                            var3.petHiddenButtons.isEmpty() ? null : var3.petHiddenButtons.size() + " hidden",
                            false,
                            var3xx,
                            var3xxx -> this.petButtons(var1, var3xxx, var3)
                        )
                        + 4;
                }
            )
            + 4;
    }

    private int petButtons(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        LinkedHashSet<String> var6 = new LinkedHashSet<>(var3.petButtons);
        var6.addAll(var3.petHiddenButtons);
        var1.text(this.font, "Click a button to show or hide it in the pets menu.", this.cx + 4, var2 + 2, -6382936, false);
        var2 += 16;
        if (var6.isEmpty()) {
            var1.text(this.font, "Open /pets once so Hearth can see its buttons.", this.cx + 4, var2, -6382936, false);
            return var2 + 14;
        } else {
            int var7 = this.cx + 4;

            for (String var9 : var6) {
                int var10 = this.font.width(var9) + 16;
                if (var7 + var10 > this.cx + this.cw - 4) {
                    var7 = this.cx + 4;
                    var2 += 19;
                }

                boolean var11 = !var3.petHiddenButtons.contains(var9);
                boolean var12 = Ui.in(var4, var5, var7, var2, var10, 15);
                float var13 = this.ui.ease("pb" + var9, var11 ? 1.0F : 0.0F);
                GuiUtil.roundedRect(var1, var7, var2, var10, 15, 7, Ui.blend(var12 ? 822083583 : 352321535, Theme.accent(224), var13));
                var1.text(this.font, var9, var7 + 8, var2 + 4, var11 ? Theme.onAccent() : -6382936, false);
                this.ui.hit(var7, var2, var10, 15, () -> {
                    if (!var3.petHiddenButtons.remove(var9)) {
                        var3.petHiddenButtons.add(var9);
                    }

                    save();
                });
                var7 += var10 + 4;
            }

            return var2 + 19;
        }
    }

    private int menuLook(GuiGraphicsExtractor var1, String var2, MacroConfig.MenuLook var3, int var4, Runnable var5) {
        return this.appearanceCard(
            var1,
            var2 + "Look",
            var4,
            this.pmx,
            this.pmy,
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

    private static int snap(int[] var0, double var1) {
        var1 = Math.max(0.0, Math.min(1.0, var1));
        int var3 = var0[0] + (int)Math.round(var1 * (var0[1] - var0[0]) / var0[2]) * var0[2];
        return Math.max(var0[0], Math.min(var0[1], var3));
    }

    private void dragTo(double var1) {
        if (this.dragSet != null) {
            this.dragSet.accept(snap(this.dragRange, (var1 - this.dragX) / Math.max(1, this.dragW)));
        }
    }

    private void commitEdit() {
        if (this.editId != null) {
            if (this.editText != null) {
                String var3 = this.editBuf.toString().trim();
                if (!var3.isEmpty()) {
                    this.editText.accept(var3);
                }

                save();
                this.editId = null;
                this.editText = null;
            } else {
                try {
                    int var1 = Integer.parseInt(this.editBuf.toString().trim());
                    this.editSet.accept(Math.max(this.editRange[0], Math.min(this.editRange[1], var1)));
                    save();
                } catch (NumberFormatException var2) {
                }

                this.editId = null;
            }
        }
    }

    private void slider(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, IntSupplier var6, IntConsumer var7, int[] var8, String var9) {
        int var10 = var6.getAsInt();
        int var11 = this.cx + Math.max(120, this.cw * 2 / 5);
        int var12 = this.cx + this.cw - 64 - var11;
        float var13 = (float)(var10 - var8[0]) / Math.max(1, var8[1] - var8[0]);
        boolean var14 = this.dragSet == var7;
        boolean var15 = Ui.in(var4, var5, var11 - 4, var3, var12 + 8, 15) || var14;
        float var16 = this.ui.ease(var2 + "h", var15 ? 1.0F : 0.0F);
        GuiUtil.roundedRect(var1, var11, var3 + 6, var12, 4, 2, 687865855);
        int var17 = var11 + Math.round(var13 * var12);
        if (var17 > var11) {
            GuiUtil.roundedRect(var1, var11, var3 + 6, var17 - var11, 4, 2, Theme.accent());
        }

        int var18 = 4 + Math.round(var16);
        GuiUtil.roundedRect(var1, var17 - var18, var3 + 8 - var18, var18 * 2, var18 * 2, var18, -724488);
        this.ui.hit(var11 - 4, var3, var12 + 8, 15, () -> {
            this.dragX = var11;
            this.dragW = var12;
            this.dragRange = var8;
            this.dragSet = var7;
            this.dragTo(this.clickX);
        });
        int var19 = this.cx + this.cw - 52;
        byte var20 = 42;
        boolean var21 = var2.equals(this.editId);
        boolean var22 = Ui.in(var4, var5, var19, var3, var20, 15);
        GuiUtil.roundedRect(var1, var19, var3, var20, 15, 5, var21 ? Theme.accent() : (var22 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var19 + 1, var3 + 1, var20 - 2, 13, 4, Theme.field());
        String var23 = var21 ? this.editBuf.toString() : var10 + var9;
        int var24 = this.font.width(var23);
        int var25 = var19 + (var20 - var24) / 2;
        var1.text(this.font, var23, var25, var3 + 4, -724230, false);
        if (var21 && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(var25 + var24 + 1, var3 + 3, var25 + var24 + 2, var3 + 12, -724230);
        }

        this.ui.hit(var19, var3, var20, 15, () -> {
            this.editId = var2;
            this.editBuf.setLength(0);
            this.editBuf.append(var10);
            this.editSet = var7;
            this.editRange = var8;
            this.editText = null;
        });
    }

    private int petLists(GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = this.pmx;
        int var5 = this.pmy;
        List var6 = var3.petLists;
        if (var3.petList >= var6.size()) {
            var3.petList = var6.size() - 1;
        }

        String var7 = var3.petList < 0 ? "None" : ((MacroConfig.PetList)var6.get(var3.petList)).name;
        int var8 = this.listDrop ? var6.size() + 2 : 0;
        Ui.card(var1, this.cx, var2, this.cw, 32 + var8 * 18 + (this.listDrop ? 4 : 0));
        var1.text(this.font, "Active list", this.cx + 10, var2 + 12, -724230, false);
        int var9 = this.cx + 80;
        int var10 = Math.min(180, this.cw - 90);
        boolean var11 = Ui.in(var4, var5, var9, var2 + 7, var10, 18);
        GuiUtil.roundedRect(var1, var9, var2 + 7, var10, 18, 6, this.listDrop ? Theme.accent() : (var11 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var9 + 1, var2 + 8, var10 - 2, 16, 5, Theme.field());
        var1.text(this.font, var7, var9 + 8, var2 + 12, -724230, false);
        var1.text(this.font, this.listDrop ? "▾" : "▸", var9 + var10 - 14, var2 + 12, -6382936, false);
        this.ui.hit(var9, var2 + 7, var10, 18, () -> this.listDrop = !this.listDrop);
        if (this.listDrop) {
            int var12 = var2 + 30;

            for (int var13 = -1; var13 <= var6.size(); var13++) {
                String var14 = var13 < 0 ? "None  (all pets)" : (var13 < var6.size() ? ((MacroConfig.PetList)var6.get(var13)).name : "+ New list");
                boolean var15 = var13 == var3.petList || var13 < 0 && var3.petList < 0;
                boolean var16 = Ui.in(var4, var5, var9, var12, var10, 17);
                if (var16 || var15) {
                    GuiUtil.roundedRect(var1, var9, var12, var10, 17, 5, var15 ? Theme.accent(80) : 419430399);
                }

                var1.text(this.font, var14, var9 + 8, var12 + 5, var13 == var6.size() ? Theme.accent() : -724230, false);
                int var17 = var13;
                this.ui.hit(var9, var12, var10, 17, () -> {
                    if (var17 == var6.size()) {
                        MacroConfig.PetList var4x = new MacroConfig.PetList();
                        var4x.name = var6.isEmpty() ? "Dungeons" : "List " + (var6.size() + 1);
                        var6.add(var4x);
                    }

                    var3.petList = var17;
                    this.listDrop = false;
                    save();
                });
                var12 += 18;
            }
        }

        var2 += 36 + var8 * 18 + (this.listDrop ? 4 : 0);
        if (var3.petList < 0) {
            return var2;
        } else {
            MacroConfig.PetList var34 = (MacroConfig.PetList)var6.get(var3.petList);
            Ui.card(var1, this.cx, var2, this.cw, 30);
            var1.text(this.font, "Name", this.cx + 10, var2 + 11, -6382936, false);
            int var35 = this.cx + 44;
            byte var36 = 120;
            boolean var37 = "plName".equals(this.editId);
            GuiUtil.roundedRect(
                var1, var35, var2 + 7, var36, 16, 5, var37 ? Theme.accent() : (Ui.in(var4, var5, var35, var2 + 7, var36, 16) ? 822083583 : 419430399)
            );
            GuiUtil.roundedRect(var1, var35 + 1, var2 + 8, var36 - 2, 14, 4, Theme.field());
            String var38 = var37 ? this.editBuf.toString() : var34.name;
            var38 = this.font.plainSubstrByWidth(var38, var36 - 12);
            var1.text(this.font, var38, var35 + 6, var2 + 11, -724230, false);
            if (var37 && System.currentTimeMillis() / 500L % 2L == 0L) {
                var1.fill(var35 + 7 + this.font.width(var38), var2 + 10, var35 + 8 + this.font.width(var38), var2 + 20, -724230);
            }

            this.ui.hit(var35, var2 + 7, var36, 16, () -> {
                this.editId = "plName";
                this.editBuf.setLength(0);
                this.editBuf.append(var34.name);
                this.editText = var1xx -> var34.name = var1xx.length() > 20 ? var1xx.substring(0, 20) : var1xx;
            });
            String[] var40 = new String[]{"Show all", "Only these", "Hide these"};
            int var18 = var35 + var36 + 12;

            for (int var19 = 0; var19 < var40.length; var19++) {
                int var20 = this.font.width(var40[var19]) + 14;
                boolean var21 = Ui.in(var4, var5, var18, var2 + 7, var20, 16);
                float var22 = this.ui.ease("plm" + var19, var34.mode == var19 ? 1.0F : 0.0F);
                GuiUtil.roundedRect(var1, var18, var2 + 7, var20, 16, 6, Ui.blend(var21 ? 822083583 : 419430399, Theme.accent(224), var22));
                var1.text(this.font, var40[var19], var18 + 7, var2 + 11, var34.mode == var19 ? Theme.onAccent() : -724230, false);
                int var23 = var19;
                this.ui.hit(var18, var2 + 7, var20, 16, () -> {
                    var34.mode = var23;
                    save();
                });
                var18 += var20 + 3;
            }

            this.ui.button(var1, this.font, "plDel", "Delete", this.cx + this.cw - 56, var2 + 7, 46, 16, var4, var5, false, () -> {
                var6.remove(var34);
                var3.petList = -1;
                save();
            });
            var2 += 34;
            List var41 = PetBook.pets();
            byte var42 = 22;
            int var43 = Math.max(1, (this.cw - 20) / (var42 + 4));
            int var44 = Math.max(1, (var41.size() + var43 - 1) / var43);
            int var45 = var41.isEmpty() ? 30 : 26 + var44 * (var42 + 4) + 4;
            Ui.card(var1, this.cx, var2, this.cw, var45);
            String var24 = var34.mode == 0
                ? "Showing every pet. Pick \"Only these\" or \"Hide these\" to use the picks below."
                : (var34.mode == 1 ? "Highlighted pets are the only ones shown." : "Highlighted pets are hidden.");
            if (!var41.isEmpty()) {
                var1.text(this.font, this.font.plainSubstrByWidth(var24, this.cw - 20), this.cx + 10, var2 + 9, -6382936, false);
            }

            if (var41.isEmpty()) {
                var1.text(this.font, "Open /pets once so Hearth can learn your pets.", this.cx + 10, var2 + 9, -6382936, false);
                return var2 + var45 + 4;
            } else {
                for (int var25 = 0; var25 < var41.size(); var25++) {
                    PetBook.Pet var26 = (PetBook.Pet)var41.get(var25);
                    int var27 = this.cx + 10 + var25 % var43 * (var42 + 4);
                    int var28 = var2 + 24 + var25 / var43 * (var42 + 4);
                    boolean var29 = var34.pets.contains(var26.name());
                    boolean var30 = Ui.in(var4, var5, var27, var28, var42, var42);
                    float var31 = this.ui.ease("plp" + var26.name(), var29 ? 1.0F : 0.0F);
                    if (var29) {
                        GuiUtil.roundedPanel(var1, var27, var28, var42, var42, 6, Ui.blend(419430399, Theme.accent(80), var31), Theme.accent());
                    } else {
                        GuiUtil.roundedRect(var1, var27, var28, var42, var42, 6, var30 ? 822083583 : 352321535);
                    }

                    var1.item(var26.item(), var27 + 3, var28 + 3);
                    if (var30) {
                        var1.setTooltipForNextFrame(this.font, var26.item(), var4, var5);
                    }

                    this.ui.hit(var27, var28, var42, var42, () -> {
                        if (!var34.pets.remove(var26.name())) {
                            var34.pets.add(var26.name());
                        }

                        save();
                    });
                }

                return var2 + var45 + 4;
            }
        }
    }

    private int appearanceCard(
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
        int var19 = this.cw > 300 ? 2 : 1;
        int var20 = (var13.length + var19 - 1) / var19;
        float var21 = this.ui.ease("dd:" + var2, OPEN.contains(var2) ? 1.0F : 0.0F);
        String[] var22 = this.segModes;
        boolean var23 = MenuStyles.custom(var16);
        int var24 = (var22 != null ? 26 : 0) + var6.length * 20 + 24 + 18 + 22 + (var23 ? var20 * 20 + 6 : 0) + 30;
        int var25 = 26 + Math.round(var24 * var21);
        Ui.card(var1, this.cx, var3, this.cw, var25);
        this.dropHeader(var1, var2, "Appearance", var3, var4, var5);
        if (var21 < 0.99F) {
            int var26 = Math.round(255.0F * (1.0F - var21));

            for (int var27 = 0; var27 < var13.length; var27++) {
                Ui.swatch(
                    var1,
                    this.cx + this.cw - 34 - (var13.length - var27) * 14,
                    var3 + 8,
                    10,
                    10,
                    Math.min(var26, shown(var16, var27, var14[var27]) >>> 24) << 24 | shown(var16, var27, var14[var27]) & 16777215
                );
            }
        }

        if (var21 < 0.01F) {
            return var3 + var25 + 4;
        } else {
            int var39 = this.clipTop;
            int var40 = this.clipBot;
            int var28 = Math.max(var39, var3);
            int var29 = Math.max(var28, Math.min(var40, var3 + var25));
            var1.enableScissor(this.cx, var28, this.cx + this.cw, var29);
            this.ui.clip(var28, var29);
            if (var21 > 0.5F) {
                this.ui
                    .button(var1, this.font, var2 + "Reset", "Reset", this.cx + this.cw - 76 - var13.length * 14, var3 + 6, 46, 14, var4, var5, false, () -> {
                        var12.run();
                        save();
                    });
            }

            int var30 = var3 + 28;
            if (var22 != null) {
                var1.text(this.font, this.segLabel, this.cx + 12, var30 + 4, -724230, false);
                int var31 = this.cx + this.cw - 10;

                for (int var32 = var22.length - 1; var32 >= 0; var32--) {
                    var31 -= this.font.width(var22[var32]) + 16 + (var32 < var22.length - 1 ? 2 : 0);
                }

                int var47 = this.segGet.getAsInt();
                IntConsumer var33 = this.segSet;
                GuiUtil.roundedRect(var1, var31 - 2, var30 - 2, this.cx + this.cw - 8 - var31, 19, 7, 536870912);

                for (int var34 = 0; var34 < var22.length; var34++) {
                    int var35 = this.font.width(var22[var34]) + 16;
                    boolean var36 = Ui.in(var4, var5, var31, var30, var35, 15);
                    float var37 = this.ui.ease(var2 + "seg" + var34, var34 == var47 ? 1.0F : 0.0F);
                    if (var37 > 0.01F || var36) {
                        GuiUtil.roundedRect(var1, var31, var30, var35, 15, 6, Ui.blend(419430399, Theme.accent(224), var37));
                    }

                    var1.text(this.font, var22[var34], var31 + 8, var30 + 4, var34 == var47 ? Theme.onAccent() : -724230, false);
                    int var38 = var34;
                    this.ui.hit(var31, var30, var35, 15, () -> {
                        var33.accept(var38);
                        save();
                    });
                    var31 += var35 + 2;
                }

                var30 += 26;
            }

            for (int var45 = 0; var45 < var6.length; var45++) {
                var1.text(this.font, var6[var45], this.cx + 12, var30 + 4, -724230, false);
                this.slider(var1, var2 + ":" + var45, var30, var4, var5, var7[var45], var8[var45], var9[var45], var45 == 0 ? "%" : "");
                var30 += 20;
            }

            var1.text(this.font, "Border", this.cx + 12, var30 + 6, -724230, false);
            this.ui.toggle(var1, var2 + "Border", this.cx + this.cw - 36, var30 + 2, var10.getAsBoolean(), () -> {
                var11.run();
                save();
            });
            var30 += 24;
            var1.fill(this.cx + 10, var30 + 2, this.cx + this.cw - 10, var30 + 3, 352321535);
            var1.text(this.font, "COLORS", this.cx + 12, var30 + 8, -8948865, false);
            var30 += 20;
            var1.text(this.font, "Custom colors", this.cx + 12, var30 + 4, -724230, false);
            if (!var23) {
                var1.text(this.font, "off: uses the theme's colors", this.cx + 18 + this.font.width("Custom colors"), var30 + 4, -6382936, false);
            }

            this.ui.toggle(var1, var2 + "Own", this.cx + this.cw - 36, var30, var23, () -> MenuStyles.flipCustom(var16));
            var30 += 22;
            if (!var23) {
                var20 = 0;
            }

            int var46 = (this.cw - 20) / var19;

            for (int var48 = 0; var48 < (var23 ? var13.length : 0); var48++) {
                int var49 = this.cx + 10 + var48 % var19 * var46;
                int var50 = var30 + var48 / var19 * 20;
                boolean var51 = Ui.in(var4, var5, var49, var50 - 2, var46 - 10, 18);
                if (var51) {
                    GuiUtil.roundedRect(var1, var49 - 4, var50 - 3, var46 - 6, 18, 5, 318767103);
                }

                var1.text(this.font, var13[var48], var49, var50 + 3, -724230, false);
                Ui.swatch(var1, var49 + var46 - 44, var50, 30, 12, var14[var48].getAsInt());
                int var52 = var48;
                String var53 = var13[var48];
                this.ui.hit(var49 - 4, var50 - 3, var46 - 6, 18, () -> this.openPicker(var53, var49 + var46 - 44, var50 + 14, var14[var52], var15[var52]));
            }

            var30 += var20 * 20 + (var23 ? 6 : 0);
            this.ui.button(var1, this.font, var2 + "Prev", var17, this.cx + 10, var30, this.font.width(var17) + 20, 16, var4, var5, true, var18);
            this.copyPaste(var1, var16, var30 - 8, var4, var5);
            var1.disableScissor();
            this.ui.clip(var39, var40);
            return var3 + var25 + 4;
        }
    }

    private static int shown(String var0, int var1, IntSupplier var2) {
        return MenuStyles.color(var0, var1, var2.getAsInt());
    }

    private boolean dropHeader(GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5, int var6) {
        boolean var7 = OPEN.contains(var2);
        boolean var8 = Ui.in(var5, var6, this.cx, var4, this.cw, 26);
        if (var8) {
            GuiUtil.roundedRect(var1, this.cx + 2, var4 + 2, this.cw - 4, 22, 6, 285212671);
        }

        var1.text(this.font, var3, this.cx + 10, var4 + 9, -724230, false);
        String var9 = var7 ? "▾" : "▸";
        var1.text(this.font, var9, this.cx + this.cw - 16, var4 + 9, var8 ? -724230 : -6382936, false);
        this.ui.hit(this.cx, var4, this.cw, 26, () -> {
            if (!OPEN.remove(var2)) {
                OPEN.add(var2);
            }
        });
        return var7;
    }

    public DungeonsScreen() {
        super(Component.literal("Dungeons"), Tabs.Tab.DUNGEONS);
    }

    private static MacroConfig cfgAll() {
        return AltarMacroClient.config();
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return cfgAll().dungeons;
    }

    private static void save() {
        cfgAll().save();
    }

    @Override
    protected void init() {
        this.left = Tabs.CONTENT_X;
        this.top = 36;
        this.w = Tabs.contentW(this.width);
        this.h = this.height - this.top - 10;
        this.catW = Math.min(150, this.w / 4);
        this.cx = this.left + this.catW + 16;
        this.cw = this.w - this.catW - 30;
        this.viewTop = this.top + 40;
        this.viewBottom = this.top + this.h - 6;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack var5 = var1.pose();
        var5.pushMatrix();
        var5.translate(this.left + 12, this.top + 9);
        var5.scale(1.4F, 1.4F);
        var1.text(this.font, "Dungeons", 0, 0, -724230, false);
        var5.popMatrix();
        int var6 = this.left + 12 + Math.round(this.font.width("Dungeons") * 1.4F) + 8;
        var1.fill(var6, this.top + 9, var6 + 1, this.top + 21, 822083583);
        var1.text(this.font, "Wardrobe, leap, equipment & pets", var6 + 8, this.top + 11, -6382936, false);
        GuiUtil.roundedPanel(var1, this.left, this.top + 34, this.w, this.h - 34, 9, Theme.panel(), 553648127);
        var1.fill(this.left + this.catW, this.top + 40, this.left + this.catW + 1, this.top + this.h - 6, 419430399);
        var1.text(this.font, "Dungeons", this.left + 12, this.top + 46, -724230, false);
        int var7 = this.top + 60;

        for (String var9 : this.wrap("Swap armor sets with a key and leap to teammates from a cleaner menu.", this.catW - 24)) {
            var1.text(this.font, var9, this.left + 12, var7, -6382936, false);
            var7 += 10;
        }

        var7 += 8;
        var1.fill(this.left + 12, var7, this.left + this.catW - 12, var7 + 1, 419430399);
        var7 += 8;
        var1.text(this.font, "CATEGORIES", this.left + 12, var7, -8948865, false);
        var7 += 14;
        int var18 = 0;

        for (int var19 = 1; var19 < SECTIONS.length; var19++) {
            if (this.scroll + 20 >= this.sectionY[var19] - this.viewTop) {
                var18 = var19;
            }
        }

        for (int var20 = 0; var20 < SECTIONS.length; var20++) {
            boolean var10 = var20 == var18;
            boolean var11 = Ui.in(var2, var3, this.left + 6, var7 - 4, this.catW - 12, 16);
            float var12 = this.ui.ease("cat" + var20, var10 ? 1.0F : (var11 ? 0.5F : 0.0F));
            if (var12 > 0.01F) {
                GuiUtil.roundedRect(var1, this.left + 6, var7 - 4, this.catW - 12, 16, 5, Ui.blend(16777215, 352321535, var12));
            }

            if (var10) {
                var1.fill(this.left + 6, var7 - 3, this.left + 8, var7 + 11, Theme.accent());
            }

            var1.text(this.font, SECTIONS[var20], this.left + 14, var7, var10 ? Theme.accent() : -724230, false);
            final int fi = var20;
            this.ui.hit(this.left + 6, var7 - 4, this.catW - 12, 16, () -> {
                OPEN.add(FEATURES[fi]);
                this.scroll = Math.max(0, Math.min(this.maxScroll(), this.sectionY[fi] - this.viewTop - 2));
            });
            var7 += 18;
        }

        var1.enableScissor(this.cx - 4, this.viewTop, this.cx + this.cw + 6, this.viewBottom);
        this.ui.clip(this.viewTop, this.viewBottom);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        int var21 = this.viewTop + 4 - this.scroll;
        MacroConfig.DungeonsCfg var22 = cfg();
        this.pmx = var2;
        this.pmy = var3;
        if (this.editId != null != this.textOn) {
            this.textOn = this.editId != null;
            GuiUtil.textInput(this, this.textOn);
        }

        this.clipTop = this.viewTop;
        this.clipBot = this.viewBottom;
        boolean[] var23 = new boolean[]{var22.wardrobeOn, var22.ldOn, var22.leapOn, var22.eqOn, var22.petOn};

        for (int var24 = 0; var24 < SECTIONS.length; var24++) {
            this.sectionY[var24] = var21 + this.scroll;
            int var13 = var24;
            var21 = this.fold(var1, FEATURES[var24], SECTIONS[var24], var23[var24] ? "On" : "Off", var23[var24], var21, var4x -> {
                return switch (var13) {
                    case 0 -> this.wardrobeBody(var1, var4x, var22);
                    case 1 -> this.loadoutBody(var1, var4x, var22);
                    case 2 -> this.leapBody(var1, var4x, var22);
                    case 3 -> this.eqBody(var1, var4x, var22);
                    default -> this.petBody(var1, var4x, var22);
                };
            }) + 6;
        }

        this.contentH = var21 + this.scroll - this.viewTop;
        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var25 = this.viewBottom - this.viewTop;
            int var26 = Math.max(20, var25 * var25 / (this.contentH + 10));
            int var14 = this.viewTop + (var25 - var26) * this.scroll / this.maxScroll();
            GuiUtil.roundedRect(var1, this.cx + this.cw + 3, var14, 3, var26, 1, 1358954495);
        }

        if (this.picker != null) {
            var1.nextStratum();
            this.picker.draw(var1, this.font);
        }
    }

    private int maxScroll() {
        return Math.max(0, this.contentH + 10 - (this.viewBottom - this.viewTop));
    }

    private int toggleCard(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7) {
        Ui.card(var1, this.cx, var5, this.cw, 36);
        Ui.label(var1, this.font, var3, var4, this.cx + 10, var5 + 7, this.cw - 60);
        this.ui.toggle(var1, var2, this.cx + this.cw - 36, var5 + 12, var6, var7);
        return var5 + 40;
    }

    private void copyPaste(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5) {
        boolean var6 = MenuStyles.canPaste(var2);
        int var7 = this.cx + this.cw - 86;
        int var8 = var7 - 80;
        this.ui.button(var1, this.font, var2 + "Copy", "Copy look", var8, var3 + 8, 74, 16, var4, var5, false, () -> {
            MenuStyles.copyLook(var2);
            this.copiedNote = var2;
            this.copiedAt = System.currentTimeMillis();
        });
        if (var6) {
            this.ui.button(var1, this.font, var2 + "Paste", "Paste look", var7, var3 + 8, 76, 16, var4, var5, true, () -> {
                MenuStyles.pasteLook(var2);
                this.copiedNote = var2;
                this.copiedAt = System.currentTimeMillis();
            });
            if (Ui.in(var4, var5, var7, var3 + 8, 76, 16)) {
                String var9 = "from the " + MenuStyles.name(MenuStyles.copiedFrom());
                var1.text(this.font, var9, var7 + 76 - this.font.width(var9), var3 + 26, -6382936, false);
            }
        }

        if (var2.equals(this.copiedNote) && System.currentTimeMillis() - this.copiedAt < 1500L) {
            String var10 = MenuStyles.copiedFrom() != null && !MenuStyles.copiedFrom().equals(var2) ? "Pasted" : "Copied";
            var1.text(this.font, var10, var8 - 8 - this.font.width(var10), var3 + 12, Theme.accent(), false);
        }
    }

    private void openPicker(String var1, int var2, int var3, IntSupplier var4, IntConsumer var5) {
        int var6 = Math.min(var2, this.width - 150 - 12);
        int var7 = Math.min(var3, this.height - 196 - 12);
        this.picker = new ColorPicker(var1, var6, var7, var4, var5);
    }

    private void dropUnfinished() {
        if (this.linkAfterKey != null && this.linkAfterKey.key < 0 && this.linkAfterKey.set < 1) {
            cfg().wardrobeBinds.remove(this.linkAfterKey);
            save();
        }

        this.linkAfterKey = null;
        if (this.ldAfterKey != null && this.ldAfterKey.key < 0 && this.ldAfterKey.name.isEmpty()) {
            cfg().ldBinds.remove(this.ldAfterKey);
            save();
        }

        this.ldAfterKey = null;
    }

    private void keyButton(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, int var6, int var7, IntConsumer var8) {
        boolean var9 = var2.equals(this.listening);
        String var10 = var9 ? "Press a key..." : Ui.keyName(var3);
        if (var9) {
            GuiUtil.roundedPanel(var1, var4, var5, 80, 16, 5, 805306368, Theme.accent());
        }

        this.ui.button(var1, this.font, "key" + var2, var9 ? "" : var10, var4, var5, 80, 16, var6, var7, false, () -> {
            this.listening = var2;
            this.listenSet = var8;
        });
        if (var9) {
            var1.text(this.font, var10, var4 + (80 - this.font.width(var10)) / 2, var5 + 4, Theme.accent(), false);
        }
    }

    private List<String> wrap(String var1, int var2) {
        ArrayList var3 = new ArrayList();
        StringBuilder var4 = new StringBuilder();

        for (String var8 : var1.split(" ")) {
            if (!var4.isEmpty() && this.font.width(var4 + " " + var8) > var2) {
                var3.add(var4.toString());
                var4.setLength(0);
            }

            if (!var4.isEmpty()) {
                var4.append(' ');
            }

            var4.append(var8);
        }

        if (!var4.isEmpty()) {
            var3.add(var4.toString());
        }

        return var3;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else if (this.picker != null) {
            if (!this.picker.press(var1.x(), var1.y())) {
                this.picker = null;
                save();
            }

            return true;
        } else {
            if (this.listening != null) {
                this.listening = null;
                this.listenSet = null;
                this.dropUnfinished();
            }

            this.commitEdit();
            this.clickX = var1.x();
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.dragTo(var1.x(), var1.y());
            return true;
        } else if (this.dragSet != null) {
            this.dragTo(var1.x());
            return true;
        } else {
            return super.mouseDragged(var1, var2, var4);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.release();
            save();
            return true;
        } else if (this.dragSet != null) {
            this.dragSet = null;
            save();
            return true;
        } else {
            return super.mouseReleased(var1);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        if (this.picker != null) {
            return true;
        } else {
            this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(var7) * 24));
            return true;
        }
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        if (this.editId != null) {
            int var2 = var1.codepoint();
            if (this.editText != null) {
                if (var1.isAllowedChatCharacter() && this.editBuf.length() < 20) {
                    this.editBuf.append(var1.codepointAsString());
                }
            } else if (var2 >= 48 && var2 <= 57 && this.editBuf.length() < 4) {
                this.editBuf.append((char)var2);
            }

            return true;
        } else {
            return super.charTyped(var1);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (this.editId != null) {
            int var6 = var1.key();
            if (var6 == 40 || var6 == 88 || var6 == 43) {
                this.commitEdit();
            } else if (var6 == 41) {
                this.editId = null;
                this.editText = null;
            } else if (var6 == 42 && !this.editBuf.isEmpty()) {
                this.editBuf.setLength(this.editBuf.length() - 1);
            }

            return true;
        } else if (this.listening == null) {
            if (this.picker != null && var1.key() == 41) {
                this.picker = null;
                save();
                return true;
            } else {
                return super.keyPressed(var1);
            }
        } else {
            int var2 = var1.key();
            boolean var3 = false;
            if (var2 != 41) {
                if (var2 != 42 && var2 != 76) {
                    this.listenSet.accept(var2);
                    var3 = true;
                } else {
                    this.listenSet.accept(-1);
                }
            }

            this.listening = null;
            this.listenSet = null;
            MacroConfig.WdBind var4 = this.linkAfterKey;
            MacroConfig.LdBind var5 = this.ldAfterKey;
            if (var3 && var4 != null) {
                this.linkAfterKey = null;
                Wardrobe.startLink(Minecraft.getInstance(), var4);
            } else if (var3 && var5 != null) {
                this.ldAfterKey = null;
                Loadouts.startLink(Minecraft.getInstance(), var5);
            } else {
                this.dropUnfinished();
            }

            return true;
        }
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public void removed() {
        this.commitEdit();
        if (this.textOn) {
            GuiUtil.textInput(this, false);
        }

        this.textOn = false;
        super.removed();
    }

    private interface Body {
        int draw(int var1);
    }
}
