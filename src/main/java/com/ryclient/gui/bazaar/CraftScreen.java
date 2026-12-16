package com.ryclient.gui.bazaar;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro;
import com.ryclient.bazaar.craft.CraftOrders;
import com.ryclient.bazaar.data.BazaarCatalog;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.bazaar.finder.FlipFinder;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.FlatButton;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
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

/** Bazaar craft page. */
public class CraftScreen extends BrowserScreen {
    final int BG = Theme.panel();
    final int EDGE = Theme.edge();
    final int HEADER = Theme.header();
    final int ACCENT = Theme.accent();
    static final int TEXT = -263170;
    static final int MUTED = -5198146;
    static final int GOOD = -8070750;
    static final int BAD = -1863536;
    static final int HOVER = 587202559;
    static final int ROW = 18;
    static final int QROW = 48;
    static final int ASK_H = 58;
    static final int OPT_H = 16;
    int openMenu = -1;
    int menuX;
    int menuY;
    int menuW;
    List<String> menuOptions = new ArrayList<>();
    String presetNote;
    final Screen parent;
    final AltarMacro macro;
    EditBox search;
    String query = "";
    List<BazaarCatalog.Product> results = new ArrayList<>();
    final Map<String, String> errors = new HashMap<>();
    String catalogError = null;
    BazaarCatalog.Product pending;
    String pendingError;
    FlatButton askDirect;
    FlatButton askRaw;
    final List<FlatButton> modeButtons = new ArrayList<>();
    int left;
    int top;
    int w;
    int h;
    int resultsTop;
    int queueTop;
    int sx;
    int sw;
    int fx;
    int fw;
    int qx;
    int qw;
    int colTop;
    int bottom;
    int flipsTop;
    int customY;
    int[] customBoxes;
    static final Set<String> expanded = new HashSet<>();
    int flipScroll = 0;
    final List<CraftScreen.Hit> hits = new ArrayList<>();
    /** Hover, scroll and chevron animations. */
    final com.ryclient.gui.Ui ui = new com.ryclient.gui.Ui();
    static final int FROW = 24;
    static final int LINE = 11;

    public CraftScreen(Screen var1, AltarMacro var2) {
        super(Component.literal("Bazaar"), Tabs.Tab.CRAFT);
        this.parent = var1;
        this.macro = var2;
    }

    MacroConfig cfg() {
        return this.macro.config();
    }

    static double ppi(RecipeService.Plan var0) {
        return var0 == null ? Double.NaN : CraftMacro.estimate(var0, var0.main().perCraft()) / Math.max(1, var0.outputCount());
    }

    static String ppiText(double var0) {
        return Double.isNaN(var0) ? "…" : DragonCalc.signed(var0) + "/item";
    }

    RecipeService.Plan planFor(MacroConfig.CraftItem var1) {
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
        this.search = new EditBox(this.font, this.sx + 20, this.colTop + 6, this.sw - 26, 12, Component.literal("Search"));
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
            FlatButton.builder(Component.literal(FlipFinder.SORT_NAMES[var6] + " ▾"), var1x -> CraftMenus.openList(this, -5, var1x, FlipFinder.SORT_NAMES))
                .bounds(this.fx + this.fw - var7, var8, var7, 16)
                .build()
        );
        this.addRenderableWidget(
            FlatButton.builder(Component.literal(CraftMenus.volumeLabel(var5) + " ▾"), var1x -> CraftMenus.openVolume(this, var1x))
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
            FlatButton.builder(Component.literal("Presets ▾"), var1x -> CraftMenus.openPresets(this, var1x)).bounds(this.qx + this.qw - 74, var1, 74, 16).build()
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
                FlatButton.builder(Component.literal(var16 + " ▾"), var2x -> CraftMenus.openAmount(this, var15, var2x)).bounds(this.qx + 64, var13, 96, 16).build()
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
        boolean busy = RyClient.anyRunning();
        this.addRenderableWidget(FlatButton.builder(Component.literal(busy ? "Stop macro" : "Start crafting"), var1x -> {
            Minecraft var2x = Minecraft.getInstance();
            if (RyClient.anyRunning()) {
                RyClient.stopAll(var2x);
                this.rebuildWidgets();
                return;
            }
            this.cfg().mode = "craft";
            this.cfg().save();
            var2x.gui.setScreen(null);
            RyClient.toggleSelected(var2x);
        }).bounds(var29, var23, var28, 18).primary().build());
        int var30 = RyClient.craft().parkedCount();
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
                RyClient.craft().autoFlip(var1x);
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
            RyClient.craft().emptyStash(var1x);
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

    void loadPlans() {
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
                    PriceService.refresh(CraftOrders.priceIds(this.cfg()));
                }
            }));
        }
    }

    void add(BazaarCatalog.Product var1) {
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
                    ArrayList var4xxx = new ArrayList<>(CraftOrders.priceIds(this.cfg()));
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

    void confirm(boolean var1) {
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
            return CraftMenus.clickMenu(this, var1.x(), var1.y(), var1.button());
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

            for (FlipFinder.Flip var11 : CraftLists.shownFlips(this)) {
                var9 += CraftLists.rowHeight(this, var11);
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
        BrowserScreen.background(var1, this.width, this.height);
        GuiUtil.roundedRect(var1, this.left, this.top, this.w, this.h, 10, Theme.frame());
        GuiUtil.roundedRect(var1, this.sx - 6, this.colTop - 6, this.sw + 12, this.bottom - this.colTop + 10, 8, Theme.card());
        GuiUtil.roundedRect(var1, this.fx - 8, this.colTop - 6, this.fw + 16, this.bottom - this.colTop + 10, 8, Theme.card());
        GuiUtil.roundedRect(var1, this.qx - 8, this.colTop - 6, this.qw + 16, this.bottom - this.colTop + 10, 8, Theme.card());
        GuiUtil.roundedRect(var1, this.sx, this.colTop, this.sw, 22, 7, Theme.well());
        GuiUtil.roundedRect(var1, this.left + 86, this.top + this.h - 26, 30, 18, 6, Theme.well());
        List var5 = this.cfg().craft.items;

        for (int var6 = 0; var6 < var5.size(); var6++) {
            int var7 = this.queueTop + var6 * 48;
            if (var7 + 48 - 4 > this.bottom) {
                break;
            }

            MacroConfig.CraftItem var8 = (MacroConfig.CraftItem)var5.get(var6);
            if (var8.amountMode != 1) {
                int var9 = var8.amountMode == 2 ? 32 : 54;
                GuiUtil.roundedRect(var1, this.qx + 164, var7 + 15, var9, 16, 6, Theme.well());
            }
        }

        if (this.pending != null) {
            GuiUtil.roundedRect(var1, this.qx - 4, this.colTop - 2, this.qw + 8, 58, 6, Theme.accent(48));
        }

        if (this.customBoxes != null) {
            GuiUtil.roundedRect(var1, this.customBoxes[0], this.customY, 58, 16, 6, Theme.well());
            GuiUtil.roundedRect(var1, this.customBoxes[1], this.customY, 68, 16, 6, Theme.well());
        }

        for (int var10 = 0; var10 < var5.size(); var10++) {
            int var11 = this.queueTop + var10 * 48;
            if (var11 + 48 - 4 > this.bottom) {
                break;
            }

            GuiUtil.roundedRect(var1, this.qx + this.qw - 82, var11 - 1, 56, 13, 5, Theme.well());
        }
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        var1.text(this.font, "Craft flips", this.left + 14, this.top + 11, TEXT, false);
        int px = this.left + 14 + this.font.width("Craft flips") + 10;
        boolean noCookie = com.ryclient.core.inventory.BazaarAccess.knownNoCookie();
        String pill = noCookie ? "No Booster Cookie: walks to the Bazaar" : "Opens with /bz";
        int pw = this.font.width(pill) + 18;
        GuiUtil.roundedRect(var1, px, this.top + 7, pw, 15, 7, Theme.well());
        GuiUtil.roundedRect(var1, px + 6, this.top + 12, 5, 5, 2, noCookie ? 0xFFFFC83D : GOOD);
        var1.text(this.font, pill, px + 14, this.top + 11, MUTED, false);
        String var5 = "Orders \u2265" + String.format(Locale.ROOT, "%,d", this.cfg().craft.flipThreshold) + " flip+cancel into sacks, smaller ones are claimed";
        int room = this.left + this.w - 128 - (px + pw + 12);
        String rule = this.font.plainSubstrByWidth(var5, Math.max(0, room));
        var1.text(this.font, rule, this.left + this.w - 128 - this.font.width(rule), this.top + 11, MUTED, false);
        GuiUtil.hairline(var1, this.left + 10, this.left + this.w - 10, this.top + 27, Theme.rule());
        com.ryclient.gui.render.Icons.draw(var1, "search", this.sx + 6, this.colTop + 6, 10, MUTED);
        CraftLists.drawSearch(this, var1, var2, var3);
        CraftLists.drawFlips(this, var1, var2, var3);
        CraftLists.drawQueue(this, var1, var2, var3);
        CraftMenus.drawMenu(this, var1, var2, var3);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    record Hit(int x, int y, int w, int h, String id, boolean add) {
    }

    net.minecraft.client.gui.Font font() {
        return this.font;
    }

    net.minecraft.client.Minecraft minecraft() {
        return this.minecraft;
    }

    void rebuild() {
        this.rebuildWidgets();
    }
}
