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


import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Bazaar module, flipper page: settings, the flips it's running and the best flips right now. */
public class BazaarFlipScreen extends BrowserScreen {
    private static final long[] COINS = {100_000L, 250_000L, 500_000L, 1_000_000L, 2_000_000L, 5_000_000L, 10_000_000L, 25_000_000L,
        50_000_000L, 100_000_000L, 250_000_000L};
    private static final long[] VOLUMES = {10_000L, 50_000L, 100_000L, 250_000L, 500_000L, 1_000_000L, 2_500_000L, 5_000_000L, 10_000_000L};
    private static final long[] MAX_PRICES = {0L, 100L, 1_000L, 10_000L, 100_000L, 1_000_000L, 10_000_000L};
    private static final double[] MARGINS = {0.5, 1.0, 2.0, 3.0, 5.0, 7.5, 10.0, 15.0, 20.0, 30.0};

    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int scroll;
    private int maxScroll;
    private List<BazaarFlipper.Candidate> best = List.of();
    private long bestAt;

    public BazaarFlipScreen() {
        super(Component.literal("Bazaar"), Tabs.Tab.CRAFT);
    }

    private static MacroConfig.BzFlip cfg() {
        MacroConfig c = AltarMacroClient.config();
        if (c.bzFlip == null) {
            c.bzFlip = new MacroConfig.BzFlip();
        }
        return c.bzFlip;
    }

    private static void save() {
        AltarMacroClient.config().save();
    }

    @Override
    protected void init() {
        this.w = Math.min(820, Tabs.contentW(this.width));
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        BazaarCatalog.refresh();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        Tabs.drawBackground(g, this.width, this.height);
    }

    private static int idx(long[] arr, long v) {
        int best = 0;
        for (int i = 0; i < arr.length; i++) {
            if (Math.abs(arr[i] - v) < Math.abs(arr[best] - v)) {
                best = i;
            }
        }
        return best;
    }

    private static int idx(double[] arr, double v) {
        int best = 0;
        for (int i = 0; i < arr.length; i++) {
            if (Math.abs(arr[i] - v) < Math.abs(arr[best] - v)) {
                best = i;
            }
        }
        return best;
    }

    /** A setting card with - / + buttons. */
    private void stepper(GuiGraphicsExtractor g, String id, String title, String value, int x, int y, int cw, int mx, int my, Runnable minus, Runnable plus) {
        Ui.card(g, x, y, cw, 34);
        Ui.label(g, this.font, title, value, x + 10, y + 7, cw - 64);
        this.ui.button(g, this.font, id + "-", "-", x + cw - 52, y + 9, 20, 16, mx, my, false, () -> {
            minus.run();
            save();
        });
        this.ui.button(g, this.font, id + "+", "+", x + cw - 28, y + 9, 20, 16, mx, my, false, () -> {
            plus.run();
            save();
        });
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float pt) {
        this.ui.begin();
        Minecraft mc = Minecraft.getInstance();
        MacroConfig.BzFlip c = cfg();
        boolean on = BazaarFlipper.running();

        GuiUtil.roundedPanel(g, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        g.text(this.font, "Bazaar flipper", this.left + 12, this.top + 11, -724230, false);
        int sx = this.left + 22 + this.font.width("Bazaar flipper");
        String st = on ? BazaarFlipper.status() : "Buy order at the top +0.1, Flip Order at the lowest offer -0.1, claim, repeat.";
        g.text(this.font, this.font.plainSubstrByWidth(st, this.left + this.w - 196 - sx), sx, this.top + 11, on ? -11870592 : -6382936, false);
        this.ui.button(g, this.font, "craft", "Craft flips", this.left + this.w - 172, this.top + 7, 88, 16, mx, my, false,
            () -> mc.gui.setScreen(new CraftScreen(null, AltarMacroClient.macro())));
        this.ui.button(g, this.font, "go", on ? "Stop" : "Start", this.left + this.w - 76, this.top + 7, 66, 16, mx, my, !on, () -> {
            BazaarFlipper.toggle(mc);
            if (BazaarFlipper.running()) {
                mc.gui.setScreen(null);
            }
        });

        int viewTop = this.top + 36;
        int viewBottom = this.height - 10;
        g.enableScissor(this.left - 2, viewTop, this.left + this.w + 2, viewBottom);
        this.ui.clip(viewTop, viewBottom);
        int y = viewTop - this.scroll;

        int cw = (this.w - 12) / 3;
        int x1 = this.left;
        int x2 = this.left + cw + 6;
        int x3 = this.left + 2 * (cw + 6);
        int cw3 = this.left + this.w - x3;
        this.stepper(g, "orders", "Orders at once", c.maxOrders + " flip" + (c.maxOrders == 1 ? "" : "s"), x1, y, cw, mx, my,
            () -> c.maxOrders = Math.max(1, c.maxOrders - 1), () -> c.maxOrders = Math.min(21, c.maxOrders + 1));
        int ci = idx(COINS, c.coinsPerOrder);
        this.stepper(g, "coins", "Coins per order", DragonCalc.coins(c.coinsPerOrder), x2, y, cw, mx, my,
            () -> c.coinsPerOrder = COINS[Math.max(0, ci - 1)], () -> c.coinsPerOrder = COINS[Math.min(COINS.length - 1, ci + 1)]);
        int mi = idx(MARGINS, c.minMargin);
        this.stepper(g, "margin", "Min margin (after tax)", String.format(Locale.ROOT, "%.1f %%", c.minMargin), x3, y, cw3, mx, my,
            () -> c.minMargin = MARGINS[Math.max(0, mi - 1)], () -> c.minMargin = MARGINS[Math.min(MARGINS.length - 1, mi + 1)]);
        y += 38;
        int vi = idx(VOLUMES, c.minVolume);
        this.stepper(g, "vol", "Min weekly volume", "≥ " + DragonCalc.coins(c.minVolume).replace(" coins", "") + " / week (both sides)", x1, y, cw, mx, my,
            () -> c.minVolume = VOLUMES[Math.max(0, vi - 1)], () -> c.minVolume = VOLUMES[Math.min(VOLUMES.length - 1, vi + 1)]);
        this.stepper(g, "fill", "Order size", "About " + c.fillHours + " h of that item's sales", x2, y, cw, mx, my,
            () -> c.fillHours = Math.max(1, c.fillHours - 1), () -> c.fillHours = Math.min(48, c.fillHours + 1));
        int pi = idx(MAX_PRICES, c.maxPrice);
        this.stepper(g, "maxp", "Max price per item", c.maxPrice <= 0 ? "No limit" : DragonCalc.coins(c.maxPrice), x3, y, cw3, mx, my,
            () -> c.maxPrice = MAX_PRICES[Math.max(0, pi - 1)], () -> c.maxPrice = MAX_PRICES[Math.min(MAX_PRICES.length - 1, pi + 1)]);
        y += 42;

        // ---- running flips
        List<BazaarFlipper.Flip> flips = BazaarFlipper.flips();
        g.text(this.font, "YOUR FLIPS", this.left + 4, y, -8948865, false);
        String summary = BazaarFlipper.done() + " done, " + DragonCalc.signed(BazaarFlipper.profit()) + " profit this session";
        g.text(this.font, summary, this.left + this.w - 4 - this.font.width(summary) - (on || flips.isEmpty() ? 0 : 70), y, -6382936, false);
        if (!on && !flips.isEmpty()) {
            this.ui.button(g, this.font, "forget", "Forget", this.left + this.w - 64, y - 4, 60, 15, mx, my, false, BazaarFlipper::clear);
        }
        y += 14;
        if (flips.isEmpty()) {
            g.text(this.font, on ? "Placing the first orders..." : "Nothing yet. Press Start.", this.left + 8, y + 2, -6382936, false);
            y += 16;
        }
        for (BazaarFlipper.Flip f : flips) {
            Ui.card(g, this.left, y, this.w, 22);
            String state = switch (f.state) {
                case PLACING -> "placing buy order";
                case BUYING -> "buy order up";
                case FILLED -> "filled, flipping next";
                case FLIPPING -> "flipping";
                case SELLING -> "sell offer up";
            };
            g.text(this.font, this.font.plainSubstrByWidth(String.format(Locale.ROOT, "%,dx %s", f.amount, f.name), this.w / 2 - 20), this.left + 10, y + 7, -724230, false);
            String right = state + "   buy " + DragonCalc.coins(f.buyEach) + (f.sellEach > 0 ? "  sell " + DragonCalc.coins(f.sellEach) : "");
            g.text(this.font, this.font.plainSubstrByWidth(right, this.w / 2), this.left + this.w - 10 - this.font.width(this.font.plainSubstrByWidth(right, this.w / 2)), y + 7,
                f.state == BazaarFlipper.State.SELLING ? -11870592 : -6382936, false);
            y += 24;
        }
        y += 8;

        // ---- best flips now
        if (System.currentTimeMillis() - this.bestAt > 2000L) {
            this.bestAt = System.currentTimeMillis();
            this.best = BazaarFlipper.candidates();
        }
        g.text(this.font, "BEST FLIPS NOW", this.left + 4, y, -8948865, false);
        String hint = BazaarCatalog.products().isEmpty() ? "loading prices..." : this.best.size() + " items pass your filters";
        g.text(this.font, hint, this.left + this.w - 4 - this.font.width(hint), y, -6382936, false);
        y += 14;
        int shown = 0;
        for (BazaarFlipper.Candidate cd : this.best) {
            if (shown++ >= 25) {
                break;
            }
            Ui.card(g, this.left, y, this.w, 22);
            g.text(this.font, this.font.plainSubstrByWidth(cd.name(), this.w / 3), this.left + 10, y + 7, -724230, false);
            String mid = DragonCalc.coins(cd.buy()) + " -> " + DragonCalc.coins(cd.sell());
            g.text(this.font, mid, this.left + this.w / 3 + 10, y + 7, -6382936, false);
            String r = String.format(Locale.ROOT, "%.1f%%  %s/item  %s/week", cd.margin(), DragonCalc.signed(cd.profitEach()), DragonCalc.coins(cd.weekly()));
            g.text(this.font, r, this.left + this.w - 10 - this.font.width(r), y + 7, -11870592, false);
            y += 24;
        }
        this.maxScroll = Math.max(0, y + this.scroll - viewBottom + 10);
        this.ui.unclip();
        g.disableScissor();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        this.scroll = (int) Math.clamp(this.scroll - Math.signum(v) * 36, 0, this.maxScroll);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        }
        return this.ui.click(e.x(), e.y()) ? true : super.mouseClicked(e, dbl);
    }
}
