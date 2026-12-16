package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.gui.render.Icons;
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
    public static final int MENU_W = 68;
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
        if (!GuiScale.backdropDone()) {
            g.fill(0, 0, w, h, Theme.backdrop());
        }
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
            this.drawBar(g, mx, my);
        } finally {
            GuiFont.active = false;
        }
    }

    private void drawBar(GuiGraphicsExtractor g, int mx, int my) {
        g.fill(0, 0, this.width, Tabs.BAR_H, Theme.nav());
        int y = 4;
        int h = 20;
        boolean overMenu = Ui.in(mx, my, MENU_X, y, MENU_W, h);
        GuiUtil.roundedRect(g, MENU_X, y, MENU_W, h, 6, overMenu ? Theme.chipHover() : Theme.chip());
        String menu = "Menu";
        int mw = 12 + 5 + this.font.width(menu);
        int mx0 = MENU_X + (MENU_W - mw) / 2;
        Icons.draw(g, "back", mx0, y + 4, 12, TEXT);
        g.text(this.font, menu, mx0 + 17, y + 6, TEXT, false);
        GuiUtil.roundedRect(g, MENU_X + MENU_W + 8, y, h, h, 6, Theme.accent());
        Icons.draw(g, this.tab.icon, MENU_X + MENU_W + 11, y + 3, 14, Theme.onAccent());
        g.text(this.font, this.tab.title, MENU_X + MENU_W + 35, y + 6, TEXT, false);
        int cx = this.width - 25;
        boolean overClose = Ui.in(mx, my, cx - 5, y, 22, h);
        if (overClose) {
            GuiUtil.roundedRect(g, cx - 5, y, 22, h, 6, Theme.chipHover());
        }
        Icons.draw(g, "close", cx, y + 4, 12, overClose ? TEXT : MUTED);
        this.drawSearch(g, mx, my, cx - 9, y, h);
    }

    // ---- search (top right, next to the close button): starts as an icon, slides open to the left -----------------
    /** What's typed in the page search (shared by every settings page, so it stays while you switch pages). */
    static final StringBuilder SEARCH = new StringBuilder();
    static boolean searchFocus;
    private static float searchOpen;
    private static long searchAnimAt;
    private static int searchX, searchY, searchW, searchH;

    /** Something is typed in the search. */
    public static boolean searching() {
        return !SEARCH.isEmpty();
    }

    /** Rows shown for the search so far this frame (a section with none is hidden). */
    public static int matched;
    /** Inside a section whose own title matches: everything in it shows. */
    public static int suspend;

    public static String query() {
        return SEARCH.toString();
    }

    /** This row matches what's typed (always true when nothing is). Every word has to appear. Counts the match. */
    public static boolean shows(String... texts) {
        if (SEARCH.isEmpty()) {
            return true;
        }
        if (suspend > 0 || hit(texts)) {
            matched++;
            return true;
        }
        return false;
    }

    /** The words typed all appear in these texts (no counting). */
    public static boolean hit(String... texts) {
        if (SEARCH.isEmpty()) {
            return true;
        }
        StringBuilder all = new StringBuilder();
        for (String t : texts) {
            if (t != null) {
                all.append(t.toLowerCase(java.util.Locale.ROOT)).append(' ');
            }
        }
        for (String word : SEARCH.toString().toLowerCase(java.util.Locale.ROOT).trim().split("\\s+")) {
            if (!word.isEmpty() && all.indexOf(word) < 0) {
                return false;
            }
        }
        return true;
    }

    private void drawSearch(GuiGraphicsExtractor g, int mx, int my, int right, int y, int h) {
        long now = System.currentTimeMillis();
        float dt = searchAnimAt == 0L ? 0.0F : Math.min(0.1F, (now - searchAnimAt) / 1000.0F);
        searchAnimAt = now;
        float want = searchFocus || !SEARCH.isEmpty() ? 1.0F : 0.0F;
        searchOpen += (want - searchOpen) * Math.min(1.0F, dt * 14.0F);
        if (Math.abs(want - searchOpen) < 0.002F) {
            searchOpen = want;
        }
        int w = Math.round(22 + (Math.min(220, this.width / 4) - 22) * searchOpen);
        int x = right - w;
        searchX = x;
        searchY = y;
        searchW = w;
        searchH = h;
        boolean over = Ui.in(mx, my, x, y, w, h);
        if (searchOpen > 0.02F || over) {
            GuiUtil.roundedRect(g, x, y, w, h, 6, searchFocus ? Theme.chipHover() : Theme.chip());
        }
        Icons.draw(g, "search", x + 5, y + 4, 12, searchFocus || over ? TEXT : MUTED);
        if (w > 40) {
            int tx = x + 22;
            int avail = Math.max(0, w - 30);
            String shown = SEARCH.isEmpty() && !searchFocus ? "" : this.font.plainSubstrByWidth(SEARCH.toString(), avail, true);
            if (SEARCH.isEmpty()) {
                g.text(this.font, this.font.plainSubstrByWidth("Search settings", avail), tx, y + 6, MUTED, false);
            } else {
                g.text(this.font, shown, tx, y + 6, TEXT, false);
            }
            if (searchFocus && now / 500L % 2L == 0L) {
                int cx = tx + (SEARCH.isEmpty() ? 0 : this.font.width(shown)) + 1;
                g.fill(cx, y + 5, cx + 1, y + 15, TEXT);
            }
        }
    }

    /** A click on the top bar: true if it was the search (focus it); a click anywhere else leaves it. */
    static boolean searchClick(double x, double y) {
        if (x >= searchX && x < searchX + searchW && y >= searchY && y < searchY + searchH) {
            searchFocus = true;
            return true;
        }
        searchFocus = false;
        return false;
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent e) {
        if (searchFocus) {
            if (e.isAllowedChatCharacter() && SEARCH.length() < 40) {
                SEARCH.append(e.codepointAsString());
            }
            return true;
        }
        return super.charTyped(e);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
        int k = e.key();
        if (searchFocus) {
            if (k == 42) { // backspace
                if (!SEARCH.isEmpty()) {
                    SEARCH.setLength(SEARCH.length() - 1);
                }
            } else if (k == 41) { // escape: clear, then close the search
                if (!SEARCH.isEmpty()) {
                    SEARCH.setLength(0);
                } else {
                    searchFocus = false;
                }
            } else if (k == 40) { // enter
                searchFocus = false;
            }
            return true;
        }
        if (k == 9 && e.hasControlDown()) { // Ctrl+F
            searchFocus = true;
            return true;
        }
        return super.keyPressed(e);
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

    // ---- RyClient menu size (see GuiScale): lay out on the scaled virtual screen
    @Override
    public void resize(int w, int h) {
        super.resize(GuiScale.layoutW(w), GuiScale.layoutH(h));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
