package com.altarmacro.gui.bazaar;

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

public class CraftScreen extends BrowserScreen {
    private final int BG = Theme.panel();
    private final int EDGE = Theme.edge();
    private final int HEADER = Theme.header();
    private final int ACCENT = Theme.accent();
    private static final int TEXT = -263170;
    private static final int MUTED = -5198146;
    private static final int GOOD = -8070750;
    private static final int BAD = -1863536;
    private static final int HOVER = 587202559;
    private static final int ROW = 18;
    private static final int QROW = 48;
    private static final int ASK_H = 58;
    private static final int OPT_H = 16;
    private int openMenu = -1;
    private int menuX;
    private int menuY;
    private int menuW;
    private List<String> menuOptions = new ArrayList<>();
    private String presetNote;
    private final Screen parent;
    private final AltarMacro macro;
    private EditBox search;
    private String query = "";
    private List<BazaarCatalog.Product> results = new ArrayList<>();
    private final Map<String, String> errors = new HashMap<>();
    private String catalogError = null;
    private BazaarCatalog.Product pending;
    private String pendingError;
    private FlatButton askDirect;
    private FlatButton askRaw;
    private final List<FlatButton> modeButtons = new ArrayList<>();
    private int left;
    private int top;
    private int w;
    private int h;
    private int resultsTop;
    private int queueTop;
    private int sx;
    private int sw;
    private int fx;
    private int fw;
    private int qx;
    private int qw;
    private int colTop;
    private int bottom;
    private int flipsTop;
    private int customY;
    private int[] customBoxes;
    private static final Set<String> expanded = new HashSet<>();
    private int flipScroll = 0;
    private final List<CraftScreen.Hit> hits = new ArrayList<>();
    private static final int FROW = 24;
    private static final int LINE = 11;

    public CraftScreen(Screen var1, AltarMacro var2) {
        super(Component.literal("Bazaar"), Tabs.Tab.CRAFT);
        this.parent = var1;
        this.macro = var2;
    }

    private MacroConfig cfg() {
        return this.macro.config();
    }

    private static double ppi(RecipeService.Plan var0) {
        return var0 == null ? Double.NaN : CraftMacro.estimate(var0, var0.main().perCraft()) / Math.max(1, var0.outputCount());
    }

    private static String ppiText(double var0) {
        return Double.isNaN(var0) ? "…" : DragonCalc.signed(var0) + "/item";
    }

    private RecipeService.Plan planFor(MacroConfig.CraftItem var1) {
        return var1.fromRaw ? RecipeService.cachedRaw(var1.target) : RecipeService.cached(var1.target);
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.h = this.height - 36 - 10;
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.colTop = this.top + 32;
        this.bottom = this.top + this.h - 34;
        this.sw = Math.max(110, Math.min(180, this.w * 20 / 100));
        this.qw = Math.max(262, Math.min(320, this.w * 34 / 100));
        this.sx = this.left + 10;
        this.qx = this.left + this.w - 10 - this.qw;
        this.fx = this.sx + this.sw + 14;
        this.fw = this.qx - 14 - this.fx;
        this.resultsTop = this.colTop + 26;
        int var1 = this.colTop + (this.pending != null ? 62 : 0);
        this.queueTop = var1 + 24;
        boolean var2 = this.fw < 280;
        boolean var3 = this.cfg().craft.flipVolume == 5;
        this.customY = this.colTop + (var2 ? 34 : 20);
        this.flipsTop = this.colTop + (var2 ? 46 : 32) + (var3 ? 18 : 0);
        this.modeButtons.clear();
        this.search = new EditBox(this.font, this.sx + 6, this.colTop + 5, this.sw - 12, 12, Component.literal("Search"));
        this.search.setHint(Component.literal("Search bazaar items…"));
        this.search.setBordered(false);
        this.search.setValue(this.query);
        this.search.setResponder(var1x -> {
            this.query = var1x;
            this.results = BazaarCatalog.search(var1x, 60);
        });
        this.addRenderableWidget(this.search);
        this.setInitialFocus(this.search);
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Bazaar flipper ›"), var1x -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new BazaarFlipScreen()))
                .bounds(this.left + this.w - 120, this.top + 7, 112, 16)
                .build()
        );
        MacroConfig.CraftFlip var4 = this.cfg().craft;
        int var5 = Math.max(0, Math.min(FlipFinder.VOLUME_NAMES.length - 1, var4.flipVolume));
        int var6 = Math.max(0, Math.min(FlipFinder.SORT_NAMES.length - 1, var4.flipSort));
        int var7 = var2 ? (this.fw - 4) / 2 : 104;
        int var8 = var2 ? this.colTop + 14 : this.colTop;
        this.addRenderableWidget(
            FlatButton.builder(Component.literal(FlipFinder.SORT_NAMES[var6] + " ▾"), var1x -> this.openList(-5, var1x, FlipFinder.SORT_NAMES))
                .bounds(this.fx + this.fw - var7, var8, var7, 16)
                .build()
        );
        this.addRenderableWidget(
            FlatButton.builder(Component.literal(volumeLabel(var5) + " ▾"), var1x -> this.openVolume(var1x))
                .bounds(this.fx + this.fw - 2 * var7 - 4, var8, var7, 16)
                .build()
        );
        if (var3) {
            int var9 = this.fx + this.font.width("min vol/wk") + 6;
            EditBox var10 = new EditBox(this.font, var9 + 4, this.customY + 4, 50, 10, Component.literal("Min volume"));
            var10.setBordered(false);
            var10.setMaxLength(10);
            var10.setValue(String.valueOf(var4.flipCustomVolume));
            var10.setResponder(var2x -> {
                String var3x = var2x.replaceAll("[^0-9]", "");
                var4.flipCustomVolume = var3x.isEmpty() ? 0L : Long.parseLong(var3x);
                this.cfg().save();
            });
            this.addRenderableWidget(var10);
            int var11 = var9 + 64 + this.font.width("max cost") + 6;
            EditBox var12 = new EditBox(this.font, var11 + 4, this.customY + 4, 60, 10, Component.literal("Max cost"));
            var12.setBordered(false);
            var12.setMaxLength(12);
            var12.setHint(Component.literal("any"));
            var12.setValue(var4.flipMaxCost > 0L ? String.valueOf(var4.flipMaxCost) : "");
            var12.setResponder(var2x -> {
                String var3x = var2x.replaceAll("[^0-9]", "");
                var4.flipMaxCost = var3x.isEmpty() ? 0L : Long.parseLong(var3x);
                this.cfg().save();
            });
            this.addRenderableWidget(var12);
            this.customBoxes = new int[]{var9, var11};
        } else {
            this.customBoxes = null;
        }

        this.askDirect = this.askRaw = null;
        if (this.pending != null) {
            int var19 = this.colTop + 18;
            int var21 = (this.qw - 30) / 2;
            this.askDirect = this.addRenderableWidget(
                FlatButton.builder(Component.literal("Ingredients"), var1x -> this.confirm(false)).bounds(this.qx, var19, var21, 18).build()
            );
            this.askRaw = this.addRenderableWidget(
                FlatButton.builder(Component.literal("Raw materials"), var1x -> this.confirm(true)).bounds(this.qx + var21 + 4, var19, var21, 18).build()
            );
            this.addRenderableWidget(FlatButton.builder(Component.literal("×"), var1x -> {
                this.pending = null;
                this.rebuildWidgets();
            }).bounds(this.qx + this.qw - 22, var19, 18, 18).build());
        }

        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Presets ▾"), var1x -> this.openPresets(var1x)).bounds(this.qx + this.qw - 74, var1, 74, 16).build()
        );
        List var20 = this.cfg().craft.items;

        for (int var22 = 0; var22 < var20.size(); var22++) {
            MacroConfig.CraftItem var24 = (MacroConfig.CraftItem)var20.get(var22);
            int var26 = this.queueTop + var22 * 48;
            if (var26 + 48 - 4 > this.bottom) {
                break;
            }

            int var13 = var26 + 15;
            FlatButton var14 = FlatButton.builder(Component.literal(var24.fromRaw ? "Raw" : "Direct"), var2x -> {
                var24.fromRaw = !var24.fromRaw;
                this.cfg().save();
                this.loadPlans();
                var2x.setMessage(Component.literal(var24.fromRaw ? "Raw" : "Direct"));
            }).bounds(this.qx + 20, var13, 40, 16).build();
            this.modeButtons.add(this.addRenderableWidget(var14));
            int var15 = var22;

            String var16 = switch (var24.amountMode) {
                case 1 -> "Max amount";
                case 2 -> "% of purse";
                default -> "Custom amount";
            };
            this.addRenderableWidget(
                FlatButton.builder(Component.literal(var16 + " ▾"), var2x -> this.openAmount(var15, var2x)).bounds(this.qx + 64, var13, 96, 16).build()
            );
            if (var24.amountMode != 1) {
                boolean var17 = var24.amountMode == 2;
                EditBox var18 = new EditBox(this.font, this.qx + 168, var13 + 4, var17 ? 24 : 46, 10, Component.literal(var17 ? "Percent" : "Crafts"));
                var18.setBordered(false);
                var18.setHint(Component.literal(var17 ? "50" : "1000"));
                var18.setValue(var17 ? String.valueOf(var24.pursePercent) : (var24.crafts > 0 ? String.valueOf(var24.crafts) : ""));
                var18.setMaxLength(var17 ? 3 : 9);
                var18.setResponder(var3x -> {
                    String var4x = var3x.replaceAll("[^0-9]", "");
                    if (var17) {
                        var24.pursePercent = var4x.isEmpty() ? 50 : Math.max(1, Math.min(100, Integer.parseInt(var4x)));
                    } else {
                        var24.crafts = var4x.isEmpty() ? 0 : Integer.parseInt(var4x);
                    }

                    this.cfg().save();
                });
                this.addRenderableWidget(var18);
            }

            this.addRenderableWidget(FlatButton.builder(Component.literal("×"), var2x -> {
                this.cfg().craft.items.remove(var15);
                this.cfg().save();
                this.openMenu = -1;
                this.rebuildWidgets();
            }).bounds(this.qx + this.qw - 22, var26 - 1, 18, 14).build());
            EditBox var32 = new EditBox(this.font, this.qx + this.qw - 78, var26 + 1, 50, 10, Component.literal("Max buy price"));
            var32.setBordered(false);
            var32.setMaxLength(12);
            var32.setHint(Component.literal("max price"));
            var32.setValue(
                var24.maxBuyPrice > 0.0
                    ? (var24.maxBuyPrice == Math.floor(var24.maxBuyPrice) ? String.valueOf((long)var24.maxBuyPrice) : String.valueOf(var24.maxBuyPrice))
                    : ""
            );
            var32.setResponder(var2x -> {
                String var3x = var2x.replaceAll("[^0-9.]", "");

                try {
                    var24.maxBuyPrice = var3x.isEmpty() ? 0.0 : Math.max(0.0, Double.parseDouble(var3x));
                } catch (NumberFormatException var5x) {
                }

                this.cfg().save();
            });
            var32.setTooltip(
                Tooltip.create(
                    Component.literal("Most to pay per unit of the main ingredient. Buy orders go Top Order +0.1, but never above this. Empty = no max.")
                )
            );
            this.addRenderableWidget(var32);
        }

        int var23 = this.top + this.h - 26;
        int var25 = this.left + 124;
        int var27 = this.w - 324;
        int var28 = Math.max(60, Math.min(100, (var27 - 10) / 3));
        int var29 = var25 + (var27 - (3 * var28 + 10)) / 2;
        this.addRenderableWidget(FlatButton.builder(Component.literal("Start crafting"), var1x -> {
            this.cfg().mode = "craft";
            this.cfg().save();
            Minecraft var2x = Minecraft.getInstance();
            var2x.gui.setScreen(null);
            if (!AltarMacroClient.anyRunning()) {
                AltarMacroClient.toggleSelected(var2x);
            }
        }).bounds(var29, var23, var28, 18).primary().build());
        int var30 = AltarMacroClient.craft().parkedCount();
        this.addRenderableWidget(
            FlatButton.builder(
                    Component.literal("Unpark ▾"),
                    var2x -> {
                        if (this.openMenu == -3) {
                            this.openMenu = -1;
                        } else {
                            int var3x = Math.max(1, this.cfg().craft.unparkCustom);
                            this.menuOptions = new ArrayList<>(
                                List.of(
                                    "All orders" + (var30 > 0 ? " (" + var30 + " parked)" : ""),
                                    "1 order",
                                    "Custom: " + var3x + " order" + (var3x == 1 ? "" : "s")
                                )
                            );
                            this.openMenu = -3;
                            this.menuW = 160;
                            this.menuX = var2x.getX();
                            this.menuY = var2x.getY() - this.menuOptions.size() * 16 - 8;
                        }
                    }
                )
                .bounds(this.left + 12, var23, 70, 18)
                .build()
        );
        EditBox var31 = new EditBox(this.font, this.left + 91, var23 + 5, 22, 10, Component.literal("Orders"));
        var31.setBordered(false);
        var31.setMaxLength(2);
        var31.setValue(String.valueOf(this.cfg().craft.unparkCustom));
        var31.setResponder(var1x -> {
            String var2x = var1x.replaceAll("[^0-9]", "");
            this.cfg().craft.unparkCustom = var2x.isEmpty() ? 1 : Math.max(1, Integer.parseInt(var2x));
            this.cfg().save();
        });
        this.addRenderableWidget(var31);
        this.addRenderableWidget(FlatButton.builder(Component.literal("Auto flip"), var0 -> {
                Minecraft var1x = Minecraft.getInstance();
                var1x.gui.setScreen(null);
                AltarMacroClient.craft().autoFlip(var1x);
            }).bounds(this.left + this.w - 196, var23, 90, 18).build())
            .setTooltip(
                Tooltip.create(
                    Component.literal(
                        "Crafts the best flip per week (volume filter above) that your collections have unlocked. Uses up to "
                            + this.cfg().craft.autoFlipPercent
                            + "% of your purse."
                    )
                )
            );
        this.addRenderableWidget(FlatButton.builder(Component.literal("Empty stash"), var0 -> {
            Minecraft var1x = Minecraft.getInstance();
            var1x.gui.setScreen(null);
            AltarMacroClient.craft().emptyStash(var1x);
        }).bounds(this.left + this.w - 102, var23, 90, 18).build());
        this.addRenderableWidget(FlatButton.builder(Component.literal("Refresh prices"), var1x -> {
            this.loadPlans();
            FlipFinder.scan(true);
        }).bounds(var29 + var28 + 5, var23, var28, 18).build());
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Close"), var1x -> this.onClose()).bounds(var29 + 2 * var28 + 10, var23, var28, 18).build()
        );
        BazaarCatalog.load().whenComplete((var1x, var2x) -> Minecraft.getInstance().execute(() -> {
            if (var2x != null) {
                this.catalogError = "Couldn't load the bazaar item list";
            } else {
                this.results = BazaarCatalog.search(this.query, 60);
            }
        }));
        this.loadPlans();
        FlipFinder.scan(false);
    }

    private static String volumeLabel(int var0) {
        return var0 == 5 ? "Custom filter" : FlipFinder.VOLUME_NAMES[Math.max(0, Math.min(FlipFinder.VOLUME_NAMES.length - 1, var0))];
    }

    private void openVolume(FlatButton var1) {
        this.openList(-4, var1, FlipFinder.VOLUME_NAMES);
    }

    private List<FlipFinder.Flip> shownFlips() {
        MacroConfig.CraftFlip var1 = this.cfg().craft;
        boolean var2 = var1.flipVolume == 5;
        long var3 = var2 ? var1.flipCustomVolume : FlipFinder.VOLUMES[Math.max(0, Math.min(FlipFinder.VOLUMES.length - 1, var1.flipVolume))];
        long var5 = var2 ? var1.flipMaxCost : 0L;
        ArrayList var7 = new ArrayList();

        for (FlipFinder.Flip var9 : FlipFinder.flips()) {
            if (var9.profitPerItem() > 0.0 && var9.volume() >= var3 && (var5 <= 0L || var9.costPerItem() <= var5)) {
                var7.add(var9);
            }
        }
        Comparator var10 = switch (var1.flipSort) {
            case 1 -> Comparator.comparingDouble(FlipFinder.Flip::weekly);
            case 2 -> Comparator.comparingDouble(FlipFinder.Flip::margin);
            case 3 -> Comparator.comparingLong(FlipFinder.Flip::volume);
            default -> Comparator.comparingDouble(FlipFinder.Flip::profitPerItem);
        };
        var7.sort(var10.reversed());
        return var7;
    }

    private int rowHeight(FlipFinder.Flip var1) {
        return expanded.contains(var1.id()) ? 24 + (var1.plan().ingredients().size() + 3) * 11 + 4 : 24;
    }

    private void openPresets(FlatButton var1) {
        if (this.openMenu == -2) {
            this.openMenu = -1;
        } else {
            this.menuOptions = new ArrayList<>(CraftPresets.builtIn().keySet());
            this.menuOptions.addAll(this.cfg().craft.presets.keySet());
            this.menuOptions.add("+ Save current queue");
            this.openMenu = -2;
            this.menuW = 190;
            this.menuX = var1.getX() + var1.getWidth() - this.menuW;
            this.menuY = var1.getY() + var1.getHeight() + 2;
        }
    }

    private void openList(int var1, FlatButton var2, String[] var3) {
        if (this.openMenu == var1) {
            this.openMenu = -1;
        } else {
            this.menuOptions = List.of(var3);
            this.openMenu = var1;
            this.menuW = Math.max(var2.getWidth(), 120);
            this.menuX = var2.getX() + var2.getWidth() - this.menuW;
            this.menuY = var2.getY() + var2.getHeight() + 2;
        }
    }

    private void openAmount(int var1, FlatButton var2) {
        if (this.openMenu == var1) {
            this.openMenu = -1;
        } else {
            this.menuOptions = List.of(MacroConfig.CraftItem.AMOUNT_NAMES);
            this.openMenu = var1;
            this.menuW = 150;
            this.menuX = var2.getX();
            this.menuY = var2.getY() + var2.getHeight() + 2;
        }
    }

    private boolean clickMenu(double var1, double var3, int var5) {
        int var6 = (int)((var3 - this.menuY - 3.0) / 16.0);
        boolean var7 = var1 >= this.menuX && var1 < this.menuX + this.menuW && var3 >= this.menuY && var3 < this.menuY + this.menuOptions.size() * 16 + 6;
        int var8 = this.openMenu;
        this.openMenu = -1;
        if (var7 && var6 >= 0 && var6 < this.menuOptions.size()) {
            GuiUtil.clickSound();
            String var9 = this.menuOptions.get(var6);
            if (var8 != -4 && var8 != -5) {
                if (var8 == -3) {
                    int var13 = var6 == 0 ? 0 : (var6 == 1 ? 1 : Math.max(1, this.cfg().craft.unparkCustom));
                    Minecraft var11 = Minecraft.getInstance();
                    var11.gui.setScreen(null);
                    AltarMacroClient.craft().unpark(var11, var13);
                    return true;
                } else {
                    if (var8 == -2) {
                        if (var9.startsWith("+ ")) {
                            String var10 = CraftPresets.saveCurrent(this.cfg());
                            this.presetNote = var10 == null ? "Queue is empty, nothing to save." : "Saved \"" + var10 + "\"";
                        } else if (var5 == 1 && !CraftPresets.isBuiltIn(var9)) {
                            this.cfg().craft.presets.remove(var9);
                            this.cfg().save();
                            this.presetNote = "Deleted \"" + var9 + "\"";
                        } else {
                            CraftPresets.load(this.cfg(), var9);
                            this.presetNote = "Loaded \"" + var9 + "\"";
                            this.loadPlans();
                        }
                    } else if (var8 >= 0 && var8 < this.cfg().craft.items.size()) {
                        MacroConfig.CraftItem var12 = this.cfg().craft.items.get(var8);
                        var12.amountMode = var6;
                        if (var6 == 0 && var12.crafts <= 0) {
                            var12.crafts = this.cfg().craft.defaultAmount > 0 ? this.cfg().craft.defaultAmount : 1000;
                        }

                        this.cfg().save();
                    }

                    this.rebuildWidgets();
                    return true;
                }
            } else {
                if (var8 == -4) {
                    this.cfg().craft.flipVolume = var6;
                } else {
                    this.cfg().craft.flipSort = var6;
                }

                this.cfg().save();
                this.flipScroll = 0;
                this.rebuildWidgets();
                return true;
            }
        } else {
            return true;
        }
    }

    private void drawMenu(GuiGraphicsExtractor var1, int var2, int var3) {
        if (this.openMenu != -1) {
            var1.nextStratum();
            int var4 = this.menuOptions.size() * 16 + 6;
            GuiUtil.roundedPanel(var1, this.menuX, this.menuY, this.menuW, var4, 6, Theme.toolbar(), Theme.edge());
            int var5 = this.openMenu >= 0 && this.openMenu < this.cfg().craft.items.size()
                ? this.cfg().craft.items.get(this.openMenu).amountMode
                : (this.openMenu == -4 ? this.cfg().craft.flipVolume : (this.openMenu == -5 ? this.cfg().craft.flipSort : -1));

            for (int var6 = 0; var6 < this.menuOptions.size(); var6++) {
                int var7 = this.menuY + 3 + var6 * 16;
                String var8 = this.menuOptions.get(var6);
                boolean var9 = var2 >= this.menuX && var2 < this.menuX + this.menuW && var3 >= var7 && var3 < var7 + 16;
                if (var9) {
                    GuiUtil.roundedRect(var1, this.menuX + 3, var7, this.menuW - 6, 16, 4, Theme.accent(64));
                }

                boolean var10 = this.openMenu == -2 && !var8.startsWith("+ ") && !CraftPresets.isBuiltIn(var8);
                int var11 = var8.startsWith("+ ") ? Theme.accent() : (var6 == var5 ? Theme.accent() : -263170);
                var1.text(
                    this.font,
                    this.font.plainSubstrByWidth((var6 == var5 ? "✓ " : "") + var8, this.menuW - (var10 ? 40 : 14)),
                    this.menuX + 8,
                    var7 + 4,
                    var11,
                    false
                );
                if (var10) {
                    var1.text(this.font, "saved", this.menuX + this.menuW - 8 - this.font.width("saved"), var7 + 4, -5198146, false);
                }
            }

            if (this.openMenu == -2) {
                String var12 = "right-click a saved one to delete it";
                var1.text(this.font, var12, this.menuX + this.menuW - this.font.width(var12), this.menuY + var4 + 3, -5198146, true);
            }
        }
    }

    private void loadPlans() {
        Minecraft var1 = Minecraft.getInstance();

        for (MacroConfig.CraftItem var3 : this.cfg().craft.items) {
            RecipeService.plan(var3.target).thenCompose(var1x -> RecipeService.rawPlan(var3.target)).whenComplete((var3xx, var4) -> var1.execute(() -> {
                if (var4 != null) {
                    Throwable var3xxx = var4;

                    while (var3xxx.getCause() != null) {
                        var3xxx = var3xxx.getCause();
                    }

                    this.errors.put(var3.target, var3xxx.getMessage());
                } else {
                    this.errors.remove(var3.target);
                    PriceService.refresh(CraftMacro.priceIds(this.cfg()));
                }
            }));
        }
    }

    private void add(BazaarCatalog.Product var1) {
        for (MacroConfig.CraftItem var3 : this.cfg().craft.items) {
            if (var3.target.equals(var1.id())) {
                return;
            }
        }

        this.pending = var1;
        this.pendingError = null;
        this.rebuildWidgets();
        Minecraft var4 = Minecraft.getInstance();
        RecipeService.plan(var1.id()).thenCompose(var1xx -> RecipeService.rawPlan(var1.id())).whenComplete((var3x, var4xx) -> var4.execute(() -> {
            if (this.pending == var1) {
                if (var4xx != null) {
                    Throwable var11 = var4xx;

                    while (var11.getCause() != null) {
                        var11 = var11.getCause();
                    }

                    this.pendingError = var11.getMessage();
                } else {
                    ArrayList var4xxx = new ArrayList<>(CraftMacro.priceIds(this.cfg()));
                    var4xxx.add(var1.id());

                    for (RecipeService.Plan var8 : new RecipeService.Plan[]{RecipeService.cached(var1.id()), var3x}) {
                        if (var8 != null) {
                            for (RecipeService.Ingredient var10 : var8.ingredients()) {
                                var4xxx.add(var10.id());
                            }
                        }
                    }

                    PriceService.refresh(var4xxx);
                    if (!var3x.raw()) {
                        this.confirm(false);
                    }
                }
            }
        }));
    }

    private void confirm(boolean var1) {
        if (this.pending != null) {
            MacroConfig.CraftItem var2 = MacroConfig.CraftItem.of(this.pending.id(), this.cfg().craft.defaultAmount);
            var2.fromRaw = var1;
            this.cfg().craft.items.add(var2);
            this.cfg().save();
            this.pending = null;
            this.rebuildWidgets();
            this.loadPlans();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), Tabs.Tab.CRAFT, this.macro)) {
            return true;
        } else if (this.openMenu != -1) {
            return this.clickMenu(var1.x(), var1.y(), var1.button());
        } else if (super.mouseClicked(var1, var2)) {
            return true;
        } else {
            if (var1.x() >= this.sx && var1.x() < this.sx + this.sw && var1.y() >= this.resultsTop) {
                int var3 = (int)((var1.y() - this.resultsTop) / 18.0);
                if (var3 >= 0 && var3 < this.results.size() && this.resultsTop + (var3 + 1) * 18 <= this.bottom) {
                    this.add(this.results.get(var3));
                    return true;
                }
            }

            for (CraftScreen.Hit var4 : this.hits) {
                if (!(var1.x() < var4.x()) && !(var1.x() >= var4.x() + var4.w()) && !(var1.y() < var4.y()) && !(var1.y() >= var4.y() + var4.h())) {
                    GuiUtil.clickSound();
                    if (var4.add()) {
                        for (FlipFinder.Flip var6 : FlipFinder.flips()) {
                            if (var6.id().equals(var4.id())) {
                                this.add(new BazaarCatalog.Product(var6.id(), var6.name()));
                                break;
                            }
                        }
                    } else if (!expanded.remove(var4.id())) {
                        expanded.add(var4.id());
                    }

                    return true;
                }
            }

            return false;
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        if (var1 >= this.fx && var1 < this.fx + this.fw && var3 >= this.flipsTop && var3 < this.bottom) {
            int var9 = 0;

            for (FlipFinder.Flip var11 : this.shownFlips()) {
                var9 += this.rowHeight(var11);
            }

            int var12 = Math.max(0, var9 - (this.bottom - this.flipsTop));
            this.flipScroll = Math.max(0, Math.min(var12, this.flipScroll - (int)(var7 * 24.0)));
            return true;
        } else {
            return super.mouseScrolled(var1, var3, var5, var7);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, this.h, 8, this.BG, this.EDGE);
        GuiUtil.roundedRect(var1, this.sx - 4, this.colTop - 4, this.sw + 8, this.bottom - this.colTop + 8, 6, 352321535);
        GuiUtil.roundedRect(var1, this.fx - 6, this.colTop - 4, this.fw + 12, this.bottom - this.colTop + 8, 6, 805306368);
        GuiUtil.roundedRect(var1, this.qx - 6, this.colTop - 4, this.qw + 12, this.bottom - this.colTop + 8, 6, 352321535);
        GuiUtil.roundedRect(var1, this.sx, this.colTop, this.sw, 20, 6, 822083583);
        GuiUtil.roundedRect(var1, this.left + 86, this.top + this.h - 26, 30, 18, 6, 822083583);
        List var5 = this.cfg().craft.items;

        for (int var6 = 0; var6 < var5.size(); var6++) {
            int var7 = this.queueTop + var6 * 48;
            if (var7 + 48 - 4 > this.bottom) {
                break;
            }

            MacroConfig.CraftItem var8 = (MacroConfig.CraftItem)var5.get(var6);
            if (var8.amountMode != 1) {
                int var9 = var8.amountMode == 2 ? 32 : 54;
                GuiUtil.roundedRect(var1, this.qx + 164, var7 + 15, var9, 16, 6, 822083583);
            }
        }

        if (this.pending != null) {
            GuiUtil.roundedRect(var1, this.qx - 4, this.colTop - 2, this.qw + 8, 58, 6, Theme.accent(48));
        }

        if (this.customBoxes != null) {
            GuiUtil.roundedRect(var1, this.customBoxes[0], this.customY, 58, 16, 6, 822083583);
            GuiUtil.roundedRect(var1, this.customBoxes[1], this.customY, 68, 16, 6, 822083583);
        }

        for (int var10 = 0; var10 < var5.size(); var10++) {
            int var11 = this.queueTop + var10 * 48;
            if (var11 + 48 - 4 > this.bottom) {
                break;
            }

            GuiUtil.roundedRect(var1, this.qx + this.qw - 82, var11 - 1, 56, 13, 5, 822083583);
        }
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        GuiUtil.roundedRect(var1, this.left + 4, this.top + 4, this.w - 8, 22, 6, this.HEADER);
        var1.text(this.font, "Craft flips", this.left + 12, this.top + 11, this.ACCENT, true);
        String var5 = "Orders ≥" + String.format(Locale.ROOT, "%,d", this.cfg().craft.flipThreshold) + " flip+cancel into sacks, smaller ones are claimed";
        int var6 = Math.min(this.font.width(var5), this.w - 250);
        var1.text(this.font, this.font.plainSubstrByWidth(var5, this.w - 250), this.left + this.w - 128 - var6, this.top + 11, -5198146, true);
        this.drawSearch(var1, var2, var3);
        this.drawFlips(var1, var2, var3);
        this.drawQueue(var1, var2, var3);
        this.drawMenu(var1, var2, var3);
    }

    private void drawSearch(GuiGraphicsExtractor var1, int var2, int var3) {
        if (this.catalogError != null) {
            var1.text(this.font, this.catalogError, this.sx, this.resultsTop + 4, -1863536, true);
        } else if (this.query.isBlank()) {
            var1.text(this.font, "Type to search,", this.sx + 2, this.resultsTop + 4, -5198146, true);
            var1.text(this.font, "click to add", this.sx + 2, this.resultsTop + 15, -5198146, true);
        } else if (this.results.isEmpty()) {
            var1.text(this.font, BazaarCatalog.products().isEmpty() ? "Loading items…" : "No matches", this.sx, this.resultsTop + 4, -5198146, true);
        }

        int var4 = this.resultsTop;

        for (BazaarCatalog.Product var6 : this.results) {
            if (var4 + 18 > this.bottom) {
                break;
            }

            boolean var7 = var2 >= this.sx && var2 < this.sx + this.sw && var3 >= var4 && var3 < var4 + 18;
            if (var7) {
                GuiUtil.roundedRect(var1, this.sx, var4, this.sw, 18, 4, 587202559);
            }

            var1.item(ItemIcons.get(var6.id()), this.sx + 2, var4 + 1);
            var1.text(this.font, this.font.plainSubstrByWidth(var6.name(), this.sw - 34), this.sx + 22, var4 + 5, -263170, true);
            if (var7) {
                var1.text(this.font, "+", this.sx + this.sw - 10, var4 + 5, -8070750, true);
            }

            var4 += 18;
        }
    }

    private void drawFlips(GuiGraphicsExtractor var1, int var2, int var3) {
        this.hits.clear();
        var1.text(this.font, "Best flips", this.fx, this.colTop + 4, this.ACCENT, true);
        if (this.customBoxes != null) {
            var1.text(this.font, "min vol/wk", this.fx, this.customY + 4, -5198146, true);
            var1.text(this.font, "max cost", this.customBoxes[0] + 64, this.customY + 4, -5198146, true);
        }

        List<FlipFinder.Flip> var4 = this.shownFlips();
        String var5 = FlipFinder.scanning()
            ? "Looking up recipes " + FlipFinder.progress() + "…"
            : (
                FlipFinder.flips().isEmpty()
                    ? "No data yet (Refresh prices)"
                    : var4.size() + " profitable · buy orders → supercraft → sell offer · click to expand"
            );
        var1.text(this.font, this.font.plainSubstrByWidth(var5, this.fw), this.fx, this.flipsTop - 12, -5198146, true);
        int var6 = this.flipsTop - this.flipScroll;

        for (FlipFinder.Flip var8 : var4) {
            int var9 = this.rowHeight(var8);
            if (var6 >= this.bottom) {
                break;
            }

            if (var6 + var9 <= this.flipsTop) {
                var6 += var9;
            } else {
                boolean var10 = expanded.contains(var8.id());
                if (var6 >= this.flipsTop && var6 + 24 <= this.bottom) {
                    boolean var11 = var2 >= this.fx - 2 && var2 < this.fx + this.fw + 2 && var3 >= var6 && var3 < var6 + 24;
                    if (var11 || var10) {
                        GuiUtil.roundedRect(
                            var1, this.fx - 2, var6, this.fw + 4, var10 ? Math.min(var9, this.bottom - var6) : 24, 4, var10 ? 419430399 : 587202559
                        );
                    }

                    var1.item(ItemIcons.get(var8.id()), this.fx, var6 + 3);
                    String var12 = DragonCalc.signed(var8.profitPerItem()) + "/item";
                    int var13 = this.font.width(var12);
                    var1.text(this.font, this.font.plainSubstrByWidth(var8.name(), this.fw - 30 - var13), this.fx + 20, var6 + 3, -263170, true);
                    var1.text(this.font, var12, this.fx + this.fw - 2 - var13, var6 + 3, -8070750, true);
                    String var14 = "vol "
                        + DragonCalc.coins(var8.volume())
                        + "/wk · "
                        + DragonCalc.signed(var8.weekly())
                        + "/wk · "
                        + Math.round(var8.margin())
                        + "%";
                    var1.text(this.font, this.font.plainSubstrByWidth(var14, this.fw - 34), this.fx + 20, var6 + 13, -5198146, true);
                    var1.text(this.font, var10 ? "▴" : "▾", this.fx + this.fw - 8, var6 + 13, -5198146, true);
                    this.hits.add(new CraftScreen.Hit(this.fx - 2, var6, this.fw + 4, 24, var8.id(), false));
                }

                if (var10) {
                    int var17 = var6 + 24;
                    ArrayList var18 = new ArrayList();
                    ArrayList var19 = new ArrayList();
                    var18.add(
                        "Sell offer "
                            + DragonCalc.coins(var8.sellPrice())
                            + " · cost "
                            + DragonCalc.coins(var8.costPerItem())
                            + " each"
                            + (var8.plan().outputCount() > 1 ? " · makes " + var8.plan().outputCount() + " per craft" : "")
                    );
                    var19.add(-263170);

                    for (RecipeService.Ingredient var15 : var8.plan().ingredients()) {
                        BazaarCatalog.Stats var16 = BazaarCatalog.stats(var15.id());
                        var18.add(
                            String.format(Locale.ROOT, "%,dx ", var15.perCraft())
                                + var15.name()
                                + (
                                    var16 == null
                                        ? ""
                                        : " @ " + DragonCalc.coins(var16.instaSell()) + " · " + DragonCalc.coins(var16.soldWeek()) + " insta-sold/wk"
                                )
                        );
                        var19.add(-5198146);
                    }

                    var18.add(DragonCalc.coins(var8.itemBoughtWeek()) + " insta-bought/wk (fills your sell offers)");
                    var19.add(-5198146);

                    for (int var21 = 0; var21 < var18.size(); var17 += 11) {
                        if (var17 >= this.flipsTop && var17 + 11 <= this.bottom) {
                            var1.text(
                                this.font,
                                this.font.plainSubstrByWidth((String)var18.get(var21), this.fw - 24),
                                this.fx + 20,
                                var17,
                                (Integer)var19.get(var21),
                                true
                            );
                        }

                        var21++;
                    }

                    if (var17 >= this.flipsTop && var17 + 11 <= this.bottom) {
                        String var22 = "+ Add to queue";
                        boolean var23 = var2 >= this.fx + 18 && var2 < this.fx + 22 + this.font.width(var22) && var3 >= var17 - 1 && var3 < var17 + 11;
                        var1.text(this.font, var22, this.fx + 20, var17, var23 ? this.ACCENT : -8070750, true);
                        this.hits.add(0, new CraftScreen.Hit(this.fx + 18, var17 - 1, this.font.width(var22) + 4, 11, var8.id(), true));
                    }
                }

                var6 += var9;
            }
        }
    }

    private void drawQueue(GuiGraphicsExtractor var1, int var2, int var3) {
        if (this.pending != null) {
            RecipeService.Plan var4 = RecipeService.cached(this.pending.id());
            RecipeService.Plan var5 = RecipeService.cachedRaw(this.pending.id());
            String var6 = this.pendingError != null ? this.pendingError : "Craft " + (var4 != null ? var4.targetName() : this.pending.name()) + " from…";
            var1.text(
                this.font, this.font.plainSubstrByWidth(var6, this.qw - 8), this.qx + 2, this.colTop + 4, this.pendingError != null ? -1863536 : -263170, true
            );
            double var7 = ppi(var4);
            double var9 = ppi(var5);
            if (this.askDirect != null) {
                this.askDirect.setMessage(Component.literal("Ingredients " + ppiText(var7)));
            }

            if (this.askRaw != null) {
                this.askRaw.setMessage(Component.literal("Raw " + ppiText(var9)));
            }

            if (!Double.isNaN(var7) && !Double.isNaN(var9)) {
                String var11 = var9 > var7
                    ? "Raw materials make " + DragonCalc.signed(var9 - var7) + " more per item"
                    : "Buying ingredients makes " + DragonCalc.signed(var7 - var9) + " more per item";
                var1.text(this.font, this.font.plainSubstrByWidth(var11, this.qw - 6), this.qx + 2, this.colTop + 42, var9 > var7 ? -8070750 : -5198146, true);
            }
        }

        int var26 = this.queueTop - 24;
        var1.text(this.font, "Craft queue", this.qx, var26 + 4, this.ACCENT, true);
        if (this.presetNote != null) {
            var1.text(this.font, this.font.plainSubstrByWidth(this.presetNote, this.qw - 150), this.qx + 70, var26 + 4, -5198146, true);
        }

        List var27 = this.cfg().craft.items;
        if (var27.isEmpty()) {
            var1.text(
                this.font, this.font.plainSubstrByWidth("Nothing queued: add from search or Best flips", this.qw), this.qx, this.queueTop + 4, -5198146, true
            );
        }

        for (int var28 = 0; var28 < var27.size(); var28++) {
            MacroConfig.CraftItem var29 = (MacroConfig.CraftItem)var27.get(var28);
            int var8 = this.queueTop + var28 * 48;
            if (var8 + 48 - 4 > this.bottom) {
                break;
            }

            GuiUtil.roundedRect(var1, this.qx - 4, var8 - 4, this.qw + 8, 44, 6, 419430399);
            if (var29.amountMode == 2) {
                var1.text(this.font, "%", this.qx + 200, var8 + 19, -5198146, true);
            } else if (var29.amountMode == 1) {
                var1.text(this.font, "until broke", this.qx + 166, var8 + 19, -5198146, true);
            } else {
                var1.text(this.font, "crafts", this.qx + 222, var8 + 19, -5198146, true);
            }

            RecipeService.Plan var30 = this.planFor(var29);
            RecipeService.Plan var10 = var29.fromRaw ? RecipeService.cached(var29.target) : RecipeService.cachedRaw(var29.target);
            String var31 = var30 != null ? var30.targetName() : BazaarCatalog.pretty(var29.target);
            var1.item(ItemIcons.get(var29.target), this.qx, var8);
            var1.text(this.font, this.font.plainSubstrByWidth(var31, this.qw - 110), this.qx + 20, var8 + 2, -263170, true);
            int var13 = -5198146;
            String var12;
            if (this.errors.containsKey(var29.target)) {
                var12 = this.errors.get(var29.target);
                var13 = -1863536;
            } else if (var30 == null) {
                var12 = "looking up recipe…";
            } else {
                int var14 = this.cfg().craft.orderSize;
                int var15 = CraftMacro.cycleCrafts(var30, var29, var14, 0);
                boolean var16 = var15 * var30.main().perCraft() >= this.cfg().craft.flipThreshold;
                double var17 = ppi(var30);
                double var19 = ppi(var10);
                double var21;
                String var23;
                if (var29.goal() > 0) {
                    long var24 = (long)Math.ceil((double)var29.goal() / var30.outputCount()) * var30.main().perCraft();
                    var21 = Double.isNaN(var17) ? Double.NaN : var17 * var29.goal();
                    var23 = DragonCalc.coins(var24) + " " + var30.main().name() + " in " + CraftMacro.orders(var30, var29, var14) + " order(s)";
                } else {
                    var21 = CraftMacro.estimate(var30, var15 * var30.main().perCraft());
                    var23 = "orders of "
                        + String.format(Locale.ROOT, "%,d", var15 * var30.main().perCraft())
                        + " "
                        + var30.main().name()
                        + (var29.amountMode == 2 ? " up to " + var29.pursePercent + "% of purse" : " until broke");
                }

                var12 = var23
                    + " · "
                    + (var16 ? "flip→sack" : "claim")
                    + (Double.isNaN(var21) ? "" : " · " + DragonCalc.signed(var21) + (var29.goal() > 0 ? " total" : "/order") + " · " + ppiText(var17))
                    + (
                        var10 != null && var10.raw() != var30.raw() && !Double.isNaN(var19)
                            ? " (" + (var29.fromRaw ? "direct " : "raw ") + ppiText(var19) + ")"
                            : ""
                    );
                if (!Double.isNaN(var21)) {
                    var13 = var21 >= 0.0 ? -8070750 : -1863536;
                }
            }

            var1.text(this.font, this.font.plainSubstrByWidth(var12, this.qw - 24), this.qx + 20, var8 + 34, var13, true);
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private record Hit(int x, int y, int w, int h, String id, boolean add) {
    }
}
