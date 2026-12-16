package com.ryclient.gui.farming;

import com.ryclient.RyClient;
import com.ryclient.farming.Farmer;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

/** Farming settings page. The macro itself is ported from aether by mizly (see {@link Farmer}). */
public class FarmingScreen extends BrowserScreen {
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int scroll;
    private int maxScroll;
    private boolean listening;
    private boolean dropOpen;
    private int dropX;
    private int dropY;
    private int dropW;

    public FarmingScreen() {
        super(Component.literal("Farming"), Tabs.Tab.FARMING);
    }

    private static ModConfig.Farming cfg() {
        return ModConfig.get().farm;
    }

    private static void save() {
        ModConfig.get().save();
    }

    @Override
    protected void init() {
        this.w = Math.min(760, Tabs.contentW(this.width));
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        BrowserScreen.background(g, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float pt) {
        this.ui.begin();
        ModConfig.Farming c = cfg();
        GuiUtil.roundedPanel(g, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(this.left + 12, this.top + 9);
        pose.scale(1.4F, 1.4F);
        g.text(this.font, "Farming", 0, 0, -724230, false);
        pose.popMatrix();
        g.text(this.font, Farmer.running() ? "Running: " + Farmer.status() : "Garden farming macro",
            this.left + 12 + Math.round(this.font.width("Farming") * 1.4F) + 16, this.top + 11,
            Farmer.running() ? Theme.accent() : -6382936, false);

        int bodyTop = this.top + 34;
        int bodyBot = this.height - 10;
        GuiUtil.roundedPanel(g, this.left, bodyTop, this.w, bodyBot - bodyTop, 9, Theme.panel(), 553648127);
        int x = this.left + 12;
        int cw = this.w - 24;
        int clipTop = bodyTop + 6;
        int clipBot = bodyBot - 6;
        g.enableScissor(x - 4, clipTop, x + cw + 6, clipBot);
        this.ui.clip(clipTop, clipBot);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
        int y = clipTop + 4 - this.scroll;

        // start / stop
        Ui.card(g, x, y, cw, 36);
        Ui.label(g, this.font, "Farm", "Stand at the start of your plot and press start (or /h farm, or your key).", x + 10, y + 7, cw - 110);
        this.ui.button(g, this.font, "farmGo", Farmer.running() ? "Stop" : "Start", x + cw - 80, y + 10, 70, 16, mx, my, !Farmer.running(),
            () -> { this.minecraft.gui.setScreen(null); Farmer.toggle(this.minecraft); });
        y += 40;
        Ui.card(g, x, y, cw, 36);
        Ui.label(g, this.font, "Toggle key", listening ? "Press a key (Esc clears)..." : "Starts and stops farming.", x + 10, y + 7, cw - 110);
        this.ui.button(g, this.font, "farmKey", listening ? "..." : Ui.keyName(c.toggleKey), x + cw - 80, y + 10, 70, 16, mx, my, listening,
            () -> this.listening = !this.listening);
        y += 48;

        section(g, "Pattern", x, y, cw);
        y += 16;
        // dropdown: the chosen pattern with its crops; the list opens on top (drawn last, after the scroll area)
        int pi = Math.clamp(c.pattern, 0, Farmer.PATTERNS.length - 1);
        Ui.card(g, x, y, cw, 40);
        int dx = x + 8, dw = cw - 16, dy = y + 6;
        boolean hov = Ui.in(mx, my, dx, dy, dw, 28);
        GuiUtil.roundedRect(g, dx, dy, dw, 28, 6, dropOpen ? Theme.accent() : (hov ? 822083583 : 419430399));
        GuiUtil.roundedRect(g, dx + 1, dy + 1, dw - 2, 26, 5, Theme.field());
        drawPattern(g, pi, dx + 6, dy + 6, dw - 30);
        Ui.chevron(g, dx + dw - 16, dy + 11, 6, -6382936, dropOpen ? 1F : 0F, false);
        this.ui.hit(dx, dy, dw, 28, () -> this.dropOpen = !this.dropOpen);
        this.dropX = dx;
        this.dropY = dy + 30;
        this.dropW = dw;
        y += 44;
        if (c.pattern == 0) {
            y = toggleRow(g, x, y, cw, "holdW", "Hold W while farming", "Skips the lane-switch step: walk A / D with W held.",
                c.holdForward, () -> c.holdForward = !c.holdForward);
        }
        if (c.pattern == 5) {
            y = toggleRow(g, x, y, cw, "mushRev", "Reverse lane", "D, S, S + A instead of A, S, S + D.",
                c.mushroomReverse, () -> c.mushroomReverse = !c.mushroomReverse);
        }
        y += 8;

        section(g, "Angles", x, y, cw);
        y += 16;
        y = toggleRow(g, x, y, cw, "cPitch", "Custom pitch", "Off: the pattern's own pitch.", c.customPitch, () -> c.customPitch = !c.customPitch);
        if (c.customPitch) {
            y = stepRow(g, x, y, cw, mx, my, "pitch", "Pitch", fmt(c.pitch) + "°", d -> c.pitch = Math.clamp(c.pitch + d * 0.5f, -90f, 90f));
            y = stepRow(g, x, y, cw, mx, my, "pitchH", "Pitch randomness", "± " + fmt(c.pitchHuman) + "°", d -> c.pitchHuman = Math.clamp(c.pitchHuman + d * 0.1f, 0f, 5f));
        }
        y = toggleRow(g, x, y, cw, "cYaw", "Custom yaw", "Off: nearest 90° plus the pattern's offset.", c.customYaw, () -> c.customYaw = !c.customYaw);
        if (c.customYaw) {
            y = stepRow(g, x, y, cw, mx, my, "yaw", "Yaw", fmt(c.yaw) + "°", d -> c.yaw = net.minecraft.util.Mth.wrapDegrees(c.yaw + d * 0.5f));
            y = stepRow(g, x, y, cw, mx, my, "yawH", "Yaw randomness", "± " + fmt(c.yawHuman) + "°", d -> c.yawHuman = Math.clamp(c.yawHuman + d * 0.1f, 0f, 5f));
        }
        y += 8;

        section(g, "Row switching", x, y, cw);
        y += 16;
        y = stepRow(g, x, y, cw, mx, my, "dMin", "Delay at row end (min)", c.switchDelayMin + " ms", d -> c.switchDelayMin = Math.clamp(c.switchDelayMin + d * 25, 0, 2000));
        y = stepRow(g, x, y, cw, mx, my, "dMax", "Delay at row end (max)", c.switchDelayMax + " ms", d -> c.switchDelayMax = Math.clamp(c.switchDelayMax + d * 25, 0, 2000));
        y += 8;

        section(g, "Gear", x, y, cw);
        y += 16;
        net.minecraft.client.player.LocalPlayer pl = this.minecraft.player;
        String tool = pl == null ? "" : com.ryclient.farming.FarmGear.toolName(pl);
        y = toggleRow(g, x, y, cw, "fTool", "Farming tool detector",
            tool.isEmpty() ? "Holds your hoe / dicer / knife / chopper on start. None in your hotbar now." : "Holds it on start. Found: " + tool + ".",
            c.detectTool, () -> c.detectTool = !c.detectTool);
        com.ryclient.farming.FarmGear.Mousemat mat = pl == null ? null : com.ryclient.farming.FarmGear.mousemat(pl);
        y = toggleRow(g, x, y, cw, "fMat", "Squeaky Mousemat",
            mat == null ? "Uses its saved angle and clicks it to snap there. None with an angle in your hotbar now."
                : "Found: yaw " + fmt(mat.yaw()) + ", pitch " + fmt(mat.pitch()) + ". Farming uses this angle.",
            c.useMousemat, () -> c.useMousemat = !c.useMousemat);
        y += 8;

        section(g, "Pests", x, y, cw);
        y += 16;
        y = toggleRow(g, x, y, cw, "fPest", "Pest destroyer",
            "At the limit: /plottp to each plot, flies or walks to pests, vacuums them, /warp garden, farms on. Needs a vacuum in your hotbar.",
            c.pests, () -> c.pests = !c.pests);
        if (c.pests) {
            y = stepRow(g, x, y, cw, mx, my, "fPestAt", "Clean up at", c.pestsAt + " pests", d -> c.pestsAt = Math.clamp(c.pestsAt + d, 1, 8));
            Ui.card(g, x, y, cw, 28);
            g.text(this.font, this.font.plainSubstrByWidth("Now: " + com.ryclient.farming.PestDestroyer.alive() + " alive. "
                + (com.ryclient.farming.PestDestroyer.running() ? com.ryclient.farming.PestDestroyer.status() : "Tip: /setspawn at your farm start so /warp garden lands there."), cw - 20),
                x + 10, y + 10, -6382936, false);
            y += 32;
        }
        y += 8;

        section(g, "Failsafes", x, y, cw);
        y += 16;
        y = toggleRow(g, x, y, cw, "fBps", "Low BPS", "Stops if crops broken per second fall below the minimum.", c.bpsFailsafe, () -> c.bpsFailsafe = !c.bpsFailsafe);
        if (c.bpsFailsafe) {
            y = stepRow(g, x, y, cw, mx, my, "fBpsMin", "Minimum BPS", fmt(c.bpsMin) + " (now " + fmt((float) com.ryclient.farming.FarmFailsafes.bps()) + ")",
                d -> c.bpsMin = Math.clamp(c.bpsMin + d * 0.5f, 1f, 20f));
            y = stepRow(g, x, y, cw, mx, my, "fBpsDelay", "Low for", c.bpsDelaySec + " s", d -> c.bpsDelaySec = Math.clamp(c.bpsDelaySec + d, 1, 30));
        }
        y = toggleRow(g, x, y, cw, "fDirt", "Placed blocks", "Stops if a block appears right next to you (staff checks).", c.dirtFailsafe, () -> c.dirtFailsafe = !c.dirtFailsafe);
        y = toggleRow(g, x, y, cw, "fGhost", "Ghost blocks", "Stops if no Farming XP shows for a while while farming.", c.ghostFailsafe, () -> c.ghostFailsafe = !c.ghostFailsafe);
        if (c.ghostFailsafe) {
            y = stepRow(g, x, y, cw, mx, my, "fGhostSec", "No XP for", c.ghostSec + " s", d -> c.ghostSec = Math.clamp(c.ghostSec + d, 2, 60));
        }
        y = stepRow(g, x, y, cw, mx, my, "fRand", "Random extra wait", "0-" + c.failsafeRandomMs + " ms", d -> c.failsafeRandomMs = Math.clamp(c.failsafeRandomMs + d * 100, 0, 5000));
        y += 8;

        section(g, "Plot maker", x, y, cw);
        y += 16;
        Ui.card(g, x, y, cw, 36);
        net.minecraft.client.player.LocalPlayer pp = this.minecraft.player;
        com.ryclient.farming.PlotMaker.Plot here = pp == null ? null : com.ryclient.farming.PlotMaker.plotAt(pp);
        Ui.label(g, this.font, "Dig plot to bedrock (beta)",
            com.ryclient.farming.PlotMaker.running() ? com.ryclient.farming.PlotMaker.status()
                : "Needs a Builder's Ruler and a Golden Shovel. " + (here == null ? "Stand in a plot." : "You're in plot " + here.number() + "."),
            x + 10, y + 7, cw - 110);
        this.ui.button(g, this.font, "plotGo", com.ryclient.farming.PlotMaker.running() ? "Stop" : "Start", x + cw - 80, y + 10, 70, 16, mx, my,
            !com.ryclient.farming.PlotMaker.running(), () -> {
                if (com.ryclient.farming.PlotMaker.running()) {
                    com.ryclient.farming.PlotMaker.stop(this.minecraft, "Stopped.");
                } else {
                    this.minecraft.gui.setScreen(null);
                    com.ryclient.farming.PlotMaker.start(this.minecraft, 0);
                }
            });
        y += 48;

        section(g, "Credits", x, y, cw);
        y += 16;
        Ui.card(g, x, y, cw, 36);
        Ui.label(g, this.font, "aether by mizly", "Farming patterns and lane switching ported from github.com/mizly/aether (GPL-3.0).", x + 10, y + 7, cw - 20);
        y += 40;

        this.maxScroll = Math.max(0, y + this.scroll - clipTop + 10 - (clipBot - clipTop));
        this.ui.unclip();
        g.disableScissor();

        if (this.dropOpen) {
            int rowH = 26;
            int n = Farmer.PATTERNS.length;
            int ly = Math.min(this.dropY, this.height - 8 - n * rowH - 4);
            GuiUtil.roundedRect(g, this.dropX, ly, this.dropW, n * rowH + 4, 6, (com.ryclient.gui.Theme.surfRgb(0.086F) | 0xF0000000));
            for (int i = 0; i < n; i++) {
                int ry = ly + 2 + i * rowH;
                boolean sel = i == c.pattern;
                if (sel || Ui.in(mx, my, this.dropX + 2, ry, this.dropW - 4, rowH)) {
                    GuiUtil.roundedRect(g, this.dropX + 2, ry, this.dropW - 4, rowH, 5, sel ? 0x33FFFFFF : 0x1AFFFFFF);
                }
                drawPattern(g, i, this.dropX + 6, ry + 5, this.dropW - 12);
                int idx = i;
                this.ui.hit(this.dropX + 2, ry, this.dropW - 4, rowH, () -> {
                    c.pattern = idx;
                    this.dropOpen = false;
                    save();
                });
            }
        }
    }

    /** Crop icons for each pattern, same order as Farmer.PATTERNS. */
    private static final net.minecraft.world.item.ItemStack[][] ICONS = {
        stacks(Items.WHEAT, Items.CARROT, Items.POTATO, Items.NETHER_WART),
        stacks(Items.CARROT, Items.POTATO, Items.WHEAT),
        stacks(Items.MELON_SLICE, Items.PUMPKIN),
        stacks(Items.SUGAR_CANE),
        stacks(Items.COCOA_BEANS),
        stacks(Items.RED_MUSHROOM, Items.BROWN_MUSHROOM),
    };

    private static net.minecraft.world.item.ItemStack[] stacks(net.minecraft.world.item.Item... items) {
        net.minecraft.world.item.ItemStack[] out = new net.minecraft.world.item.ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            out[i] = new net.minecraft.world.item.ItemStack(items[i]);
        }
        return out;
    }

    /** Icons, then the pattern name and its description, on one 16 px row. */
    private void drawPattern(GuiGraphicsExtractor g, int i, int x, int y, int w) {
        net.minecraft.world.item.ItemStack[] icons = ICONS[Math.min(i, ICONS.length - 1)];
        for (int k = 0; k < icons.length; k++) {
            g.item(icons[k], x + k * 17, y);
        }
        int tx = x + 4 * 17 + 6;
        Farmer.Pattern p = Farmer.PATTERNS[i];
        g.text(this.font, p.name(), tx, y + 4, -724230, false);
        int dx = tx + this.font.width(p.name()) + 10;
        if (dx < x + w - 20) {
            g.text(this.font, this.font.plainSubstrByWidth(p.desc(), x + w - dx), dx, y + 4, -6382936, false);
        }
    }

    private int toggleRow(GuiGraphicsExtractor g, int x, int y, int cw, String id, String name, String desc, boolean on, Runnable flip) {
        Ui.card(g, x, y, cw, 32);
        Ui.label(g, this.font, name, desc, x + 10, y + 5, cw - 60);
        this.ui.toggle(g, id, x + cw - 36, y + 10, on, () -> { flip.run(); save(); });
        return y + 36;
    }

    private int stepRow(GuiGraphicsExtractor g, int x, int y, int cw, int mx, int my, String id, String name, String value,
                        java.util.function.IntConsumer step) {
        Ui.card(g, x, y, cw, 28);
        g.text(this.font, name, x + 10, y + 10, -724230, false);
        int bx = x + cw - 130;
        this.ui.button(g, this.font, id + "-", "-", bx, y + 6, 18, 16, mx, my, false, () -> { step.accept(-1); save(); });
        g.text(this.font, value, bx + 24 + (70 - this.font.width(value)) / 2, y + 10, Theme.accent(), false);
        this.ui.button(g, this.font, id + "+", "+", bx + 100, y + 6, 18, 16, mx, my, false, () -> { step.accept(1); save(); });
        return y + 32;
    }

    private void section(GuiGraphicsExtractor g, String name, int x, int y, int cw) {
        com.ryclient.gui.render.Icons.draw(g, com.ryclient.gui.render.Icons.forSection(name), x, y - 1, 10, Theme.accent());
        Ui.section(g, this.font, name, x + 14, y, cw - 14);
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        this.dropOpen = false;
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int) Math.signum(v) * 24));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), this.tab, RyClient.macro())) {
            return true;
        }
        boolean wasOpen = this.dropOpen;
        if (this.ui.click(e.x(), e.y())) {
            return true;
        }
        if (wasOpen) {
            this.dropOpen = false;
            return true;
        }
        return super.mouseClicked(e, dbl);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (this.listening) {
            cfg().toggleKey = e.key() == 256 ? -1 : e.key();
            this.listening = false;
            save();
            return true;
        }
        return super.keyPressed(e);
    }
}
