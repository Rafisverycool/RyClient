package com.ryclient.gui.rift;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The Rift module: a placeholder page until its macros are ready. */
public class RiftScreen extends BrowserScreen {
    private static final String[] PLANNED = {
        "Rift quest helper (uses Auto goto quest NPC)",
        "Motes farming",
        "Timecharm helpers",
        "Vampire slayer helpers"
    };
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;

    public RiftScreen() {
        super(Component.literal("Rift"), Tabs.Tab.RIFT);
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
        g.text(this.font, "Rift", this.left + 12, this.top + 11, -724230, false);
        int x = this.left + 22 + this.font.width("Rift");
        g.text(this.font, "Not available yet", x, this.top + 11, -340971, false);

        int y = this.top + 40;
        Ui.card(g, this.left, y, this.w, 44);
        g.text(this.font, "Coming soon", this.left + 12, y + 9, Theme.accent(), false);
        g.text(this.font, this.font.plainSubstrByWidth("The Rift module isn't available yet. Nothing here runs.", this.w - 24),
            this.left + 12, y + 24, -6382936, false);
        y += 52;
        g.text(this.font, "PLANNED", this.left + 4, y, -8948865, false);
        y += 14;
        for (String s : PLANNED) {
            GuiUtil.roundedRect(g, this.left, y, this.w, 22, 7, 218103807);
            g.text(this.font, this.font.plainSubstrByWidth(s, this.w - 120), this.left + 12, y + 7, -10067346, false);
            String soon = "Soon";
            g.text(this.font, soon, this.left + this.w - 12 - this.font.width(soon), y + 7, -11185828, false);
            y += 26;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), this.tab, RyClient.macro())) {
            return true;
        }
        return this.ui.click(e.x(), e.y()) ? true : super.mouseClicked(e, dbl);
    }
}
