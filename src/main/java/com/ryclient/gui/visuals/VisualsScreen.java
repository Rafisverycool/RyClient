package com.ryclient.gui.visuals;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Cozy;
import com.ryclient.gui.GuiFont;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import com.ryclient.visuals.Visuals;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Visuals module: a GUI section (RyClient's own look) and a Visuals section (the game world). */
public class VisualsScreen extends BrowserScreen {
    private static final int PINK = 0xFFF5A9C8;
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;

    public VisualsScreen() {
        super(Component.literal("Visuals"), Tabs.Tab.VISUALS);
    }

    private static MacroConfig cfg() {
        return RyClient.config();
    }

    private static MacroConfig.VisualsCfg vis() {
        MacroConfig c = cfg();
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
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

    private int section(GuiGraphicsExtractor g, String name, int y) {
        g.text(this.font, name, this.left + 4, y, -8948865, false);
        return y + 14;
    }

    private int toggleCard(GuiGraphicsExtractor g, String id, String title, String desc, boolean on, Runnable flip, int y) {
        Ui.card(g, this.left, y, this.w, 34);
        Ui.label(g, this.font, title, desc, this.left + 10, y + 7, this.w - 60);
        this.ui.toggle(g, id, this.left + this.w - 36, y + 10, on, () -> {
            flip.run();
            cfg().save();
        });
        return y + 38;
    }

    private int choiceCard(GuiGraphicsExtractor g, String id, String title, String[] opts, int sel, java.util.function.IntConsumer set, int y, int mx, int my) {
        Ui.card(g, this.left, y, this.w, 30);
        g.text(this.font, title, this.left + 10, y + 11, -724230, false);
        int bw = Math.min(96, (this.w - 140) / opts.length);
        int x = this.left + this.w - 8 - bw * opts.length - 4 * (opts.length - 1);
        for (int i = 0; i < opts.length; i++) {
            int k = i;
            this.ui.button(g, this.font, id + i, opts[i], x, y + 7, bw, 16, mx, my, i == sel, () -> {
                set.accept(k);
                cfg().save();
            });
            x += bw + 4;
        }
        return y + 34;
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float pt) {
        this.ui.begin();
        MacroConfig c = cfg();
        MacroConfig.VisualsCfg v = vis();
        GuiUtil.roundedPanel(g, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        g.text(this.font, "Visuals", this.left + 12, this.top + 11, -724230, false);
        g.text(this.font, "How RyClient and the game look", this.left + 22 + this.font.width("Visuals"), this.top + 11, -6382936, false);

        int y = this.top + 40;
        y = this.section(g, "GUI", y);
        y = this.choiceCard(g, "font", "Font", GuiFont.NAMES, GuiFont.choice(), k -> v.font = k, y, mx, my);
        y = this.choiceCard(g, "amb", "Ambience", Cozy.AMBIENCE, c.ambience, k -> c.ambience = k, y, mx, my);
        y = this.toggleCard(g, "vig", "Soft vignette", "A dark frame around the page, like the firelight only reaches the middle.", v.vignette, () -> v.vignette = !v.vignette, y);
        y = this.toggleCard(g, "spark", "Cursor sparkles", "Little embers follow your mouse around RyClient's pages.", v.sparkles, () -> v.sparkles = !v.sparkles, y);
        y = this.toggleCard(g, "shim", "Shimmering top bar", "A slow light glides along the top bar.", v.shimmer, () -> v.shimmer = !v.shimmer, y);
        y = this.toggleCard(g, "cand", "Candle in the sidebar", "The little flickering candle under the tabs.", c.candle, () -> c.candle = !c.candle, y);
        g.text(this.font, "Colours, styles, glow and corners: Settings -> GUI.", this.left + 6, y + 1, -8948865, false);
        y += 18;

        y = this.section(g, "VISUALS", y);
        y = this.toggleCard(
            g, "pack", "Pack Disabler",
            "Hypixel SkyBlock's resource pack is answered as loaded but never applied. SkyBlock items get their real vanilla look and head skins back. Rejoin to apply."
                + (Visuals.blocked > 0 ? " Skipped " + Visuals.blocked + " this session." : ""),
            v.packDisabler, () -> v.packDisabler = !v.packDisabler, y
        );
        String note = "made by my goat Noamm <3";
        g.text(this.font, note, this.left + this.w - 8 - this.font.width(note), y - 2, PINK, false);
        y += 12;
        y = this.toggleCard(g, "bright", "Fullbright", "Everything lit like full night vision, caves and night included.", v.fullbright, () -> v.fullbright = !v.fullbright, y);
        Ui.card(g, this.left, y, this.w, 34);
        Ui.label(g, this.font, "Item changer", "Make any item look like another one, and resize, move or turn what you hold. Client side only. Also /ry item.", this.left + 10, y + 7, this.w - 110);
        this.ui.button(g, this.font, "itemch", "Open", this.left + this.w - 78, y + 9, 70, 16, mx, my, false, () -> this.minecraft.gui.setScreen(new ItemChangerScreen(this)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), this.tab, RyClient.macro())) {
            return true;
        }
        return this.ui.click(e.x(), e.y()) ? true : super.mouseClicked(e, dbl);
    }
}
