package com.ryclient.gui.altar;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.altar.macro.ProfitTracker;
import com.ryclient.bazaar.craft.CraftMacro;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.core.inventory.Purse;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.FlatButton;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.SettingsScreen;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public class AltarScreen extends BrowserScreen {
    private static final int SHADE = 1073741824;
    private final int PANEL = Theme.panel();
    private final int PANEL_EDGE = Theme.edge();
    private final int HEADER = Theme.header();
    private final int ACCENT = Theme.accent();
    private static final int TEXT = -724230;
    private static final int MUTED = -4935226;
    private static final int GOOD = -8070750;
    private static final int BAD = -1863536;
    private static final int GOLD = -1522316;
    private static final int HOVER = 587202559;
    private final int ACTIVE = Theme.accent(51);
    private static final int TRACK = -14014408;
    private static boolean expanded = false;
    private static boolean sortPerFrag = false;
    private final AltarMacro macro;
    private List<DragonCalc.Result> rows = new ArrayList<>();
    private int scroll = 0;
    private boolean loading = false;
    private String error = null;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int rowH;
    private int barX;
    private int barY;
    private int barW;
    private int barH;
    private int profX;
    private int profY;
    private int profW;
    private int profH;
    private int setY;
    private int setH;
    private final Ui ui = new Ui();
    private FlatButton startButton;
    private FlatButton sortButton;
    private FlatButton bonusButton;

    public AltarScreen(AltarMacro var1) {
        super(Component.literal("Draconic Altar Flips"), Tabs.Tab.ALTAR);
        this.macro = var1;
    }

    private MacroConfig cfg() {
        return this.macro.config();
    }

    @Override
    protected void init() {
        if (expanded) {
            this.initExpanded();
        } else {
            this.initCompact();
        }

        if (PriceService.fresh()) {
            this.recalc();
        } else if (!this.loading) {
            this.refresh();
        }
    }

    private void initCompact() {
        this.rowH = 20;
        this.listX = Tabs.CONTENT_X;
        this.listY = 36;
        this.listW = Math.min(200, this.width / 3);
        this.listH = this.height - 36 - 10;
        this.barX = this.listX + this.listW + 10;
        this.barY = 36;
        this.barW = this.width - this.barX - 10;
        this.barH = 64;
        this.profX = this.barX;
        this.profY = this.barY + this.barH + 8;
        this.profW = this.barW;
        this.profH = this.listY + this.listH - this.profY;
        this.setH = this.profH - 116 > 80 ? 116 : 0;
        if (this.setH > 0) {
            this.profH = this.profH - (this.setH + 8);
            this.setY = this.profY + this.profH + 8;
        }

        this.addRenderableWidget(
            FlatButton.builder(Component.literal("⤢"), var1x -> this.setExpanded(true)).bounds(this.listX + this.listW - 20, this.listY + 4, 16, 16).build()
        );
        int var1 = this.barX + this.barW - 8;
        this.startButton = this.addRenderableWidget(
            FlatButton.builder(Component.literal(""), var1x -> this.toggleMacro()).bounds(var1 - 70, this.barY + 6, 70, 18).build()
        );
    }

    private void initExpanded() {
        this.rowH = 18;
        this.listX = Tabs.CONTENT_X;
        this.listY = 36;
        this.listW = this.width - Tabs.CONTENT_X - 10;
        this.listH = this.height - 36 - 10;
        int var1 = this.listY + this.listH - 26;
        String[] var2 = new String[]{"Collapse", "Refresh", "Sort", "Bonus", "Start", "Settings"};
        int var3 = Math.min(90, (this.listW - 20 - 30) / 6);
        int var4 = this.listX + (this.listW - (var3 * 6 + 30)) / 2;

        for (String var8 : var2) {
            FlatButton var9 = switch (var8) {
                case "Collapse" -> FlatButton.builder(Component.literal("Collapse"), var1x -> this.setExpanded(false)).bounds(var4, var1, var3, 18).build();
                case "Refresh" -> FlatButton.builder(Component.literal("Refresh prices"), var1x -> this.refresh()).bounds(var4, var1, var3, 18).build();
                case "Sort" -> FlatButton.builder(Component.literal(""), var1x -> {
                    sortPerFrag = !sortPerFrag;
                    this.recalc();
                }).bounds(var4, var1, var3, 18).build();
                case "Bonus" -> FlatButton.builder(Component.literal(""), var1x -> {
                    this.cfg().calc.bonusOnAllPieces = !this.cfg().calc.bonusOnAllPieces;
                    this.cfg().save();
                    this.recalc();
                }).bounds(var4, var1, var3, 18).build();
                case "Start" -> this.startButton = FlatButton.builder(Component.literal(""), var1x -> this.toggleMacro()).bounds(var4, var1, var3, 18).build();
                default -> FlatButton.builder(
                        Component.literal("Settings"), var1x -> Minecraft.getInstance().gui.setScreen(new SettingsScreen(this, this.macro))
                    )
                    .bounds(var4, var1, var3, 18)
                    .build();
            };
            this.addRenderableWidget(var9);
            if (var8.equals("Sort")) {
                this.sortButton = var9;
            }

            if (var8.equals("Bonus")) {
                this.bonusButton = var9;
            }

            var4 += var3 + 6;
        }
    }

    private void setExpanded(boolean var1) {
        expanded = var1;
        this.scroll = 0;
        this.rebuildWidgets();
    }

    private void updateLabels() {
        if (this.startButton != null) {
            this.startButton
                .setMessage(Component.literal(RyClient.anyRunning() ? "Stop" : ("craft".equalsIgnoreCase(this.cfg().mode) ? "Start craft" : "Start")));
        }

        if (this.sortButton != null) {
            this.sortButton.setMessage(Component.literal(sortPerFrag ? "Sort: per frag" : "Sort: profit"));
        }

        if (this.bonusButton != null) {
            this.bonusButton.setMessage(Component.literal(this.cfg().calc.bonusOnAllPieces ? "Bonus: all pieces" : "Bonus: helmets"));
        }
    }

    private void toggleMacro() {
        Minecraft var1 = Minecraft.getInstance();
        if (!RyClient.anyRunning()) {
            this.onClose();
        }

        RyClient.toggleSelected(var1);
    }

    private String statusText() {
        CraftMacro var1 = RyClient.craft();
        if (var1.running() || "craft".equalsIgnoreCase(this.cfg().mode) && !this.macro.running()) {
            String var2 = var1.estimate();
            return var2 == null ? var1.status() : var1.status() + "  ·  est " + var2;
        } else {
            return this.macro.status();
        }
    }

    private void refresh() {
        this.loading = true;
        this.error = null;
        Minecraft var1 = Minecraft.getInstance();
        PriceService.refresh(PriceService.allIds(this.cfg())).whenComplete((var2, var3) -> var1.execute(() -> {
            this.loading = false;
            if (var3 != null) {
                this.error = "Couldn't reach Cofl";
            } else if (!var2.isEmpty()) {
                this.error = "No price: " + String.join(", ", var2);
            }

            this.recalc();
        }));
    }

    private void recalc() {
        ArrayList var1 = new ArrayList();

        for (String var5 : DragonCalc.TYPES) {
            for (String var9 : DragonCalc.PIECES) {
                var1.add(DragonCalc.calc(var5, var9, this.cfg()));
            }
        }

        var1.sort(Comparator.<DragonCalc.Result>comparingDouble(var0 -> sortPerFrag ? var0.perFrag() : var0.profit()).reversed());
        this.rows = var1;
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
    }

    private int tableTop() {
        return this.listY + (expanded ? 62 : 30);
    }

    private int tableBottom() {
        return this.listY + this.listH - (expanded ? 34 : 6);
    }

    private int visibleRows() {
        return Math.max(1, (this.tableBottom() - this.tableTop()) / this.rowH);
    }

    private int maxScroll() {
        return Math.max(0, this.rows.size() - this.visibleRows());
    }

    private boolean isActive(DragonCalc.Result var1) {
        String var2 = this.cfg().donateItems.isEmpty() ? "" : this.cfg().donateItems.get(0).toLowerCase(Locale.ROOT);
        return var2.contains(var1.type().toLowerCase(Locale.ROOT)) && var2.contains(var1.piece().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(var7) * (expanded ? 3 : 1)));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), Tabs.Tab.ALTAR, this.macro)) {
            return true;
        } else if (super.mouseClicked(var1, var2)) {
            return true;
        } else if (this.ui.click(var1.x(), var1.y())) {
            return true;
        } else if (!expanded && var1.x() >= this.listX && var1.x() < this.listX + this.listW && var1.y() >= this.tableTop() && var1.y() < this.tableBottom()) {
            this.setExpanded(true);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        BrowserScreen.background(var1, this.width, this.height);
        this.panel(var1, this.listX, this.listY, this.listW, this.listH);
        if (!expanded) {
            this.panel(var1, this.barX, this.barY, this.barW, this.barH);
            if (this.profH > 60) {
                this.panel(var1, this.profX, this.profY, this.profW, this.profH);
            }

            if (this.setH > 0) {
                this.panel(var1, this.profX, this.setY, this.profW, this.setH);
            }
        }
    }

    private void panel(GuiGraphicsExtractor var1, int var2, int var3, int var4, int var5) {
        GuiUtil.roundedPanel(var1, var2, var3, var4, var5, 8, this.PANEL, this.PANEL_EDGE);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.updateLabels();
        this.ui.begin();
        if (expanded) {
            this.drawExpanded(var1, var2, var3);
        } else {
            this.drawCompactList(var1, var2, var3);
            this.drawStatusBar(var1);
            if (this.profH > 60) {
                this.drawProfitPanel(var1);
            }

            if (this.setH > 0) {
                this.drawSettings(var1, var2, var3);
            }
        }
    }

    private void drawSettings(GuiGraphicsExtractor var1, int var2, int var3) {
        MacroConfig var4 = this.cfg();
        GuiUtil.roundedRect(var1, this.profX + 3, this.setY + 3, this.profW - 6, 22, 5, this.HEADER);
        var1.text(this.font, "Altar settings", this.profX + 10, this.setY + 10, this.ACCENT, false);
        int var5 = this.profX + 12;
        int var6 = this.profW - 24;
        int var7 = this.setY + 32;
        var1.text(this.font, "Young Boots essence", var5, var7 + 4, -724230, false);
        int var8 = var4.calc.essence.getOrDefault("Young Boots", 20);
        this.stepper(var1, "ess", String.valueOf(var8), var5 + var6, var7, var2, var3, () -> {
            var4.calc.essence.put("Young Boots", Math.max(0, var8 - 1));
            var4.save();
            this.recalc();
        }, () -> {
            var4.calc.essence.put("Young Boots", Math.min(100, var8 + 1));
            var4.save();
            this.recalc();
        });
        var7 += 20;
        var1.text(this.font, "Buy 1,024 fragments when purse ≥", var5, var7 + 4, -724230, false);
        this.stepper(var1, "purse", DragonCalc.coins(var4.bigOrderPurse), var5 + var6, var7, var2, var3, () -> {
            var4.bigOrderPurse = Math.max(0L, var4.bigOrderPurse - 1000000L);
            var4.save();
        }, () -> {
            var4.bigOrderPurse = Math.min(100000000L, var4.bigOrderPurse + 1000000L);
            var4.save();
        });
        var7 += 20;
        // how fast fragments go into the crafting grid (also paces craft mode's grid)
        var1.text(this.font, "Crafting grid speed", var5, var7 + 4, -724230, false);
        double cps = Math.max(1.0, Math.min(20.0, var4.placeClicksPerSecond));
        this.stepper(var1, "cps", String.format(Locale.ROOT, "%.1f cps", cps), var5 + var6, var7, var2, var3, () -> {
            var4.placeClicksPerSecond = Math.max(1.0, cps - 0.5);
            var4.save();
        }, () -> {
            var4.placeClicksPerSecond = Math.min(20.0, cps + 0.5);
            var4.save();
        });
        var7 += 20;
        var1.text(this.font, "Sell offer rare drops (3+)", var5, var7 + 4, -724230, false);
        this.ui.toggle(var1, "sell", var5 + var6 - 24, var7 + 1, var4.autoSellEnabled, () -> {
            var4.autoSellEnabled = !var4.autoSellEnabled;
            var4.save();
        });
    }

    private void stepper(GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5, int var6, int var7, Runnable var8, Runnable var9) {
        this.ui.button(var1, this.font, var2 + "-", "-", var4 - 86, var5, 16, 15, var6, var7, false, var8);
        var1.text(this.font, var3, var4 - 43 - this.font.width(var3) / 2, var5 + 4, -724230, false);
        this.ui.button(var1, this.font, var2 + "+", "+", var4 - 16, var5, 16, 15, var6, var7, false, var9);
    }

    private void drawCompactList(GuiGraphicsExtractor var1, int var2, int var3) {
        GuiUtil.roundedRect(var1, this.listX + 3, this.listY + 3, this.listW - 6, 22, 5, this.HEADER);
        var1.text(this.font, "Profit per item", this.listX + 10, this.listY + 10, this.ACCENT, false);
        if (this.loading) {
            var1.text(this.font, "…", this.listX + this.listW - 32, this.listY + 9, -4935226, false);
        }

        int var4 = this.tableTop();
        int var5 = Math.min(this.rows.size(), this.scroll + this.visibleRows());

        for (int var6 = this.scroll; var6 < var5; var6++) {
            DragonCalc.Result var7 = this.rows.get(var6);
            boolean var8 = var2 >= this.listX && var2 < this.listX + this.listW && var3 >= var4 && var3 < var4 + this.rowH;
            if (this.isActive(var7)) {
                GuiUtil.roundedRect(var1, this.listX + 4, var4 + 1, this.listW - 8, this.rowH - 2, 4, this.ACTIVE);
            } else if (var8) {
                GuiUtil.roundedRect(var1, this.listX + 4, var4 + 1, this.listW - 8, this.rowH - 2, 4, 587202559);
            }

            int var9 = var4 + (this.rowH - 8) / 2;
            int var10 = var6 == 0 ? -1522316 : (var6 < 3 ? -724230 : -4935226);
            var1.text(this.font, String.valueOf(var6 + 1), this.listX + 10, var9, var10, false);
            var1.item(GuiUtil.armorIcon(var7.type(), var7.piece()), this.listX + 22, var4 + (this.rowH - 16) / 2);
            var1.text(this.font, var7.type() + " " + var7.piece(), this.listX + 42, var9, -724230, false);
            String var11 = DragonCalc.signed(var7.profit());
            var1.text(this.font, var11, this.listX + this.listW - 10 - this.font.width(var11), var9, var7.profit() >= 0.0 ? -8070750 : -1863536, false);
            var4 += this.rowH;
        }

        if (this.error != null) {
            var1.text(this.font, this.error, this.listX + 8, this.listY + this.listH - 14, -1863536, false);
        }
    }

    private void drawStatusBar(GuiGraphicsExtractor var1) {
        Minecraft var2 = Minecraft.getInstance();
        ProfitTracker var3 = this.macro.tracker();
        int var4 = this.barX + 10;
        var1.text(this.font, this.statusText(), var4, this.barY + 11, RyClient.anyRunning() ? -8070750 : -724230, false);
        String var5 = DragonCalc.signed(var3.profit(this.cfg())) + "  ·  " + DragonCalc.signed(var3.profitPerHour(this.cfg())) + "/h";
        int var6 = var4 + this.font.width(this.statusText()) + 14;
        if (var6 + this.font.width(var5) < this.barX + this.barW - 140) {
            var1.text(this.font, var5, var6, this.barY + 11, var3.profit(this.cfg()) >= 0.0 ? -8070750 : -1863536, false);
        }

        int var8 = this.barY + 30;
        int var9 = this.barW - 20;
        byte var10 = 6;
        GuiUtil.roundedRect(var1, var4, var8, var9, var10, 3, com.ryclient.gui.Theme.surf(0.220F));
        double var11 = this.macro.progress(var2);
        if (var11 >= 0.0) {
            int var13 = Math.max(6, (int)Math.round(var9 * var11));
            GuiUtil.roundedRect(var1, var4, var8, var13, var10, 3, this.ACCENT);
        }

        long var19 = Purse.read(var2);
        double var15 = var3.bonusRate();
        int var17 = this.barY + 42;
        int var18 = this.chip(var1, GuiUtil.boots(), String.valueOf(this.macro.bootsLeft(var2)), var4, var17);
        var18 = this.chip(
            var1, GuiUtil.FRAGMENT, String.valueOf(var2.player == null ? 0 : InventoryHelper.count(var2.player, this.cfg().craftIngredient)), var18, var17
        );
        var18 = this.chip(var1, GuiUtil.COINS, var19 < 0L ? "?" : DragonCalc.coins(var19), var18, var17);
        var18 = this.chip(
            var1,
            GuiUtil.EYE,
            "bonus " + (var15 < 0.0 ? "-" : Math.round(var15 * 100.0) + "%") + " / " + Math.round(this.cfg().calc.bonusChance * 100.0) + "%",
            var18,
            var17
        );
        this.chip(var1, GuiUtil.ESSENCE, var3.donations + " sacrificed", var18, var17);
    }

    private void drawProfitPanel(GuiGraphicsExtractor var1) {
        ProfitTracker var2 = this.macro.tracker();
        MacroConfig var3 = this.cfg();
        GuiUtil.roundedRect(var1, this.profX + 3, this.profY + 3, this.profW - 6, 22, 5, this.HEADER);
        var1.text(this.font, "Profit", this.profX + 10, this.profY + 10, this.ACCENT, false);
        String var4 = var2.donations + " sacrificed  ·  " + formatTime(var2.hours());
        var1.text(this.font, var4, this.profX + this.profW - 10 - this.font.width(var4), this.profY + 10, -4935226, false);
        double var5 = var2.profit(var3);
        double var7 = var2.estimated;
        int var9 = (this.profW - 20) / 2;
        this.bigStat(
            var1,
            "Actual",
            DragonCalc.signed(var5),
            var5 >= 0.0 ? -8070750 : -1863536,
            DragonCalc.signed(var2.profitPerHour(var3)) + "/h",
            this.profX + 10,
            this.profY + 32
        );
        double var10 = var5 - var7;
        this.bigStat(
            var1,
            "Estimated",
            DragonCalc.signed(var7),
            var7 >= 0.0 ? -8070750 : -1863536,
            (var10 >= 0.0 ? "luck " : "luck ") + DragonCalc.signed(var10),
            this.profX + 10 + var9,
            this.profY + 32
        );
        int var12 = this.profY + 74;
        var1.fill(this.profX + 10, var12 - 4, this.profX + this.profW - 10, var12 - 3, this.PANEL_EDGE);
        int var13 = this.profY + this.profH - 6;
        ArrayList<Entry<String, Integer>> var14 = new ArrayList<>(var2.received.entrySet());
        var14.sort(
            (var1x, var2x) -> Double.compare(
                var2x.getValue().intValue() * ProfitTracker.priceOf(var2x.getKey(), var3),
                var1x.getValue().intValue() * ProfitTracker.priceOf(var1x.getKey(), var3)
            )
        );

        for (Entry var16 : var14) {
            if (var12 + 16 > var13 - 18) {
                break;
            }

            this.line(
                var1,
                GuiUtil.iconFor((String)var16.getKey()),
                var16.getValue() + "x " + (String)var16.getKey(),
                "+" + DragonCalc.coins(((Integer)var16.getValue()).intValue() * ProfitTracker.priceOf((String)var16.getKey(), var3)),
                -8070750,
                var12
            );
            var12 += 16;
        }

        for (Entry var18 : var2.donated.entrySet()) {
            if (var12 + 16 > var13) {
                break;
            }

            this.line(
                var1,
                GuiUtil.iconFor((String)var18.getKey()),
                var18.getValue() + "x " + (String)var18.getKey() + " (craft cost)",
                "-" + DragonCalc.coins(((Integer)var18.getValue()).intValue() * ProfitTracker.priceOf((String)var18.getKey(), var3)),
                -1863536,
                var12
            );
            var12 += 16;
        }

        if (var14.isEmpty() && var2.donated.isEmpty()) {
            var1.text(this.font, "Start the macro to track profit. Values use sell-offer prices.", this.profX + 10, var12 + 4, -4935226, false);
        }
    }

    private void bigStat(GuiGraphicsExtractor var1, String var2, String var3, int var4, String var5, int var6, int var7) {
        var1.text(this.font, var2, var6, var7, -4935226, false);
        Matrix3x2fStack var8 = var1.pose();
        var8.pushMatrix();
        var8.translate(var6, var7 + 11);
        var8.scale(2.0F, 2.0F);
        var1.text(this.font, var3, 0, 0, var4, false);
        var8.popMatrix();
        var1.text(this.font, var5, var6 + this.font.width(var3) * 2 + 8, var7 + 19, -4935226, false);
    }

    private void line(GuiGraphicsExtractor var1, ItemStack var2, String var3, String var4, int var5, int var6) {
        var1.item(var2, this.profX + 10, var6);
        var1.text(this.font, this.font.plainSubstrByWidth(var3, this.profW - 100), this.profX + 30, var6 + 4, -724230, false);
        var1.text(this.font, var4, this.profX + this.profW - 12 - this.font.width(var4), var6 + 4, var5, false);
    }

    private static String formatTime(double var0) {
        int var2 = (int)Math.round(var0 * 60.0);
        return var2 < 60 ? var2 + "m" : var2 / 60 + "h " + var2 % 60 + "m";
    }

    private int chip(GuiGraphicsExtractor var1, ItemStack var2, String var3, int var4, int var5) {
        int var6 = 18 + this.font.width(var3) + 12;
        if (var4 + var6 > this.barX + this.barW - 6) {
            return var4;
        } else {
            var1.item(var2, var4, var5);
            var1.text(this.font, var3, var4 + 18, var5 + 4, -4935226, false);
            return var4 + var6;
        }
    }

    private void drawExpanded(GuiGraphicsExtractor var1, int var2, int var3) {
        ProfitTracker var4 = this.macro.tracker();
        GuiUtil.roundedRect(var1, this.listX + 3, this.listY + 3, this.listW - 6, 22, 5, this.HEADER);
        var1.text(this.font, "Draconic Altar flips", this.listX + 10, this.listY + 10, this.ACCENT, false);
        String var5 = this.loading ? "Fetching Cofl prices…" : (PriceService.fresh() ? "Cofl live prices" : "Prices stale – refresh");
        var1.text(this.font, var5, this.listX + this.listW - 10 - this.font.width(var5), this.listY + 9, -4935226, false);
        double var6 = var4.bonusRate();
        String var8 = String.format(
            Locale.ROOT,
            "Bonus roll %d%% (your session: %s)  ·  costs are after the fragments you get back  ·  %s",
            Math.round(this.cfg().calc.bonusChance * 100.0),
            var6 < 0.0 ? "-" : Math.round(var6 * 100.0) + "% of " + var4.donations,
            this.statusText()
        );
        var1.text(this.font, this.font.plainSubstrByWidth(var8, this.listW - 20), this.listX + 10, this.listY + 30, -4935226, false);
        int[] var9 = this.columns();
        int var10 = this.tableTop() - this.rowH;
        String[] var11 = new String[]{"#", "Sacrifice", "Net frags", "Net cost", "Essence", "Rare drops", "Profit", "Per frag"};

        for (int var12 = 0; var12 < var11.length; var12++) {
            this.cell(var1, var11[var12], var9, var12, var10 + 3, this.ACCENT);
        }

        var1.fill(this.listX + 8, this.tableTop() - 2, this.listX + this.listW - 8, this.tableTop() - 1, this.PANEL_EDGE);
        int var19 = this.tableTop();
        int var13 = Math.min(this.rows.size(), this.scroll + this.visibleRows());

        for (int var14 = this.scroll; var14 < var13; var14++) {
            DragonCalc.Result var15 = this.rows.get(var14);
            boolean var16 = var3 >= var19 && var3 < var19 + this.rowH && var2 >= this.listX && var2 < this.listX + this.listW;
            if (this.isActive(var15)) {
                GuiUtil.roundedRect(var1, this.listX + 6, var19, this.listW - 12, this.rowH, 4, this.ACTIVE);
            } else if (var16) {
                GuiUtil.roundedRect(var1, this.listX + 6, var19, this.listW - 12, this.rowH, 4, 587202559);
            }

            int var17 = var15.profit() >= 0.0 ? -8070750 : -1863536;
            int var18 = var19 + (this.rowH - 8) / 2;
            this.cell(var1, String.valueOf(var14 + 1), var9, 0, var18, var14 == 0 ? -1522316 : -4935226);
            var1.item(GuiUtil.armorIcon(var15.type(), var15.piece()), var9[1], var19 + (this.rowH - 16) / 2);
            var1.text(this.font, var15.type() + " " + var15.piece(), var9[1] + 20, var18, -724230, false);
            this.cell(var1, String.format(Locale.ROOT, "%.1f / %d", var15.netFrags(), var15.frags()), var9, 2, var18, -4935226);
            this.cell(var1, DragonCalc.coins(var15.netCost()), var9, 3, var18, -4935226);
            this.cell(var1, DragonCalc.coins(var15.essenceCoins()), var9, 4, var18, -4935226);
            this.cell(var1, DragonCalc.coins(var15.rareCoins()), var9, 5, var18, -4935226);
            this.cell(var1, DragonCalc.signed(var15.profit()), var9, 6, var18, var17);
            this.cell(var1, DragonCalc.signed(var15.perFrag()), var9, 7, var18, var17);
            var19 += this.rowH;
        }

        if (this.rows.size() > this.visibleRows()) {
            String var20 = this.scroll + 1 + "–" + var13 + " of " + this.rows.size();
            var1.text(this.font, var20, this.listX + this.listW - 10 - this.font.width(var20), this.tableBottom() + 2, -4935226, false);
        }

        if (this.error != null) {
            var1.text(this.font, this.error, this.listX + 10, this.tableBottom() + 2, -1863536, false);
        }
    }

    private int[] columns() {
        int var1 = this.listX + 14;
        int var2 = var1 + 20;
        int var3 = var2 + 150;
        int var4 = (this.listX + this.listW - 14 - var3) / 6;
        int[] var5 = new int[8];
        var5[0] = var1;
        var5[1] = var2;

        for (int var6 = 0; var6 < 6; var6++) {
            var5[2 + var6] = var3 + var4 * (var6 + 1);
        }

        return var5;
    }

    private void cell(GuiGraphicsExtractor var1, String var2, int[] var3, int var4, int var5, int var6) {
        if (var4 < 2) {
            var1.text(this.font, var2, var3[var4], var5, var6, false);
        } else {
            var1.text(this.font, var2, var3[var4] - this.font.width(var2), var5, var6, false);
        }
    }
}
