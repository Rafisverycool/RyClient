package com.ryclient.gui;

import com.ryclient.RyClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/**
 * Base of every module settings page: draws the page, then a slim bar on top with "Menu" (back to the dashboard),
 * the page's name and a close button. Esc also goes back to the menu.
 */
public abstract class BrowserScreen extends Screen {
    public static final int MENU_X = 8;
    public static final int MENU_W = 58;
    private static final int BAR = 0xF012151D;
    private static final int CHIP = 0xFF252B3C;
    private static final int CHIP_HOVER = 0xFF2E3650;
    private static final int TEXT = 0xFFE9ECF2;
    private static final int MUTED = 0xFF8A94A8;
    protected final Tabs.Tab tab;
    private final long openedAt = System.currentTimeMillis();

    protected float intro(float ms) {
        float t = Math.min(1.0F, (float) (System.currentTimeMillis() - this.openedAt) / ms);
        return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
    }

    protected BrowserScreen(Component title, Tabs.Tab tab) {
        super(title);
        this.tab = tab;
        Tabs.setCurrent(tab);
    }

    /** The page background every settings page draws first. */
    public static void background(GuiGraphicsExtractor g, int w, int h) {
        g.fill(0, 0, w, h, Theme.backdrop());
        Cozy.pageBackground(g, w, h);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        boolean onBar = my < Tabs.BAR_H;
        int px = onBar ? -1000 : mx;
        int py = onBar ? -1000 : my;
        float in = this.intro(240.0F);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(0.0F, (1.0F - in) * 12.0F);
        GuiFont.active = true;
        try {
            super.extractRenderState(g, px, py, pt);
            this.extractPage(g, px, py, pt);
            pose.popMatrix();
            g.nextStratum();
            Cozy.vignette(g, this.width, this.height);
            this.drawBar(g, mx, my);
            Cozy.sparkles(g, mx, my);
        } finally {
            GuiFont.active = false;
        }
    }

    private void drawBar(GuiGraphicsExtractor g, int mx, int my) {
        g.fill(0, 0, this.width, Tabs.BAR_H, BAR);
        int y = 6;
        boolean overMenu = Ui.in(mx, my, MENU_X, y, MENU_W, 16);
        GuiUtil.roundedRect(g, MENU_X, y, MENU_W, 16, 5, overMenu ? CHIP_HOVER : CHIP);
        String menu = "‹ Menu";
        g.text(this.font, menu, MENU_X + (MENU_W - this.font.width(menu)) / 2, y + 4, TEXT, false);
        g.item(this.tab.icon, MENU_X + MENU_W + 10, y);
        g.text(this.font, this.tab.title, MENU_X + MENU_W + 30, y + 4, TEXT, false);
        int cx = this.width - 22;
        boolean overClose = Ui.in(mx, my, cx - 4, y, 18, 16);
        if (overClose) {
            GuiUtil.roundedRect(g, cx - 4, y, 18, 16, 5, CHIP_HOVER);
        }
        g.text(this.font, "×", cx + 2, y + 4, overClose ? TEXT : MUTED, false);
    }

    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float pt) {
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        return Tabs.click(e.x(), e.y(), this.tab, RyClient.macro()) || super.mouseClicked(e, dbl);
    }

    @Override
    public void onClose() {
        RyClient.config().save();
        Tabs.menu();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
