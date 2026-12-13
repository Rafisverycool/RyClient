package com.ryclient.gui.bazaarunlocker;

import com.ryclient.RyClient;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** BazaarUnlocker page: features show up here as they're rolled out. */
public class BazaarUnlockerScreen extends BrowserScreen {
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;

    public BazaarUnlockerScreen() {
        super(Component.literal("Bazaar Unlocker"), Tabs.Tab.BAZAAR_UNLOCKER);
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
        GuiUtil.roundedPanel(g, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        g.text(this.font, "Bazaar Unlocker", this.left + 12, this.top + 11, -724230, false);
        g.text(this.font, "Rolling out soon", this.left + 22 + this.font.width("Bazaar Unlocker"), this.top + 11, -340971, false);
        int y = this.top + 40;
        Ui.card(g, this.left, y, this.w, 44);
        g.text(this.font, "Nothing here yet", this.left + 12, y + 9, Theme.accent(), false);
        g.text(this.font, this.font.plainSubstrByWidth("Features for this module will be added one at a time. Nothing here runs yet.", this.w - 24),
            this.left + 12, y + 24, -6382936, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), this.tab, RyClient.macro())) {
            return true;
        }
        return this.ui.click(e.x(), e.y()) ? true : super.mouseClicked(e, dbl);
    }
}
