package com.ryclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The Settings page: a scrolling list of settings on the left and the Themes card on the right (its own "Theme" tab
 * when the window is narrow). Everything is laid out from the screen size on every frame, so it stays put at any
 * menu size.
 */
public class SettingsScreen extends BrowserScreen {
    static final int TEXT = 0xFFE9ECF2;
    static final int MUTED = 0xFF8A94A8;
    static final Set<String> COLLAPSED = new HashSet<>();
    static List<String[]> index;
    static String focusLabel;
    static long flashUntil;
    static boolean pendingScroll;
    static String page = "General";
    static final String[] PAGES = new String[]{"General", "GUI"};
    /** What the colour wheel edits: 0 the accent, 2 the background tint. */
    static int lookTarget = 0;
    /** Below this panel width the Themes card moves to its own tab. */
    static final int NARROW = 500;
    static final int PAGE_W = 58;
    final Screen parent;
    final AltarMacro macro;
    final List<SettingCtl> ctls = new ArrayList<>();
    final List<SettingCtl> lookCtls = new ArrayList<>();
    final Ui ui = new Ui();
    String section = "General";
    SettingSlider accentBright;
    SettingSlider bgBright;

    // layout (recomputed every frame)
    int left;
    int top;
    int w;
    int h;
    int bodyTop;
    int bodyBottom;
    int listX;
    int listW;
    int lookX;
    int lookW;
    boolean narrow;
    // themes card positions (recomputed every frame, scrolled)
    int themesY;
    int tilesY;
    int tileCols;
    int customY;
    int targetY;
    int wheelCx;
    int wheelCy;
    int wheelR;
    int brightY;
    int hexY;
    int lookContentH;

    int mx = -1000;
    int my = -1000;
    int scroll;
    int scrollTarget;
    float scrollAt;
    int lookScrollTarget;
    int lookScroll;
    SettingCtl dragging;
    int dragX;
    int dragW;
    boolean draggingWheel;
    boolean resetArmed = false;
    boolean hexFocus;
    StringBuilder hexBuf = new StringBuilder();

    public static List<String[]> searchIndex() {
        if (index != null) {
            return index;
        }
        Tabs.Tab was = Tabs.current();
        SettingsScreen s = new SettingsScreen(null, RyClient.macro());
        Tabs.setCurrent(was);
        ArrayList<String[]> out = new ArrayList<>();
        for (SettingCtl c : s.ctls) {
            if (!(c instanceof SettingHeader) && !c.label.isEmpty()) {
                out.add(new String[]{c.label, c.section});
            }
        }
        for (SettingCtl c : s.lookCtls) {
            if (!c.label.isEmpty()) {
                out.add(new String[]{c.label, "Look"});
            }
        }
        out.add(new String[]{"Themes", "Look"});
        index = out;
        return out;
    }

    public static void focusSetting(String label, String section) {
        page = !section.equals("GUI") && !section.equals("Look") ? "General" : "GUI";
        COLLAPSED.remove(section);
        focusLabel = label;
        flashUntil = System.currentTimeMillis() + 1600L;
        pendingScroll = true;
    }

    public SettingsScreen(Screen parent, AltarMacro macro) {
        super(Component.literal("Settings"), Tabs.Tab.SETTINGS);
        this.parent = parent;
        this.macro = macro;
        this.build();
    }

    MacroConfig.VisualsCfg vis() {
        if (this.cfg().visuals == null) {
            this.cfg().visuals = new MacroConfig.VisualsCfg();
        }
        return this.cfg().visuals;
    }

    MacroConfig cfg() {
        return this.macro.config();
    }

    static String ms(double v) {
        return Math.round(v * 50.0) + " ms";
    }

    static String num(double v) {
        return String.format(Locale.ROOT, "%,d", Math.round(v));
    }

    /** {@code s} cut down with an ellipsis so it fits {@code max} pixels. */
    static String fit(Font f, String s, int max) {
        if (f.width(s) <= max) {
            return s;
        }
        String e = "...";
        int n = s.length();
        while (n > 0 && f.width(s.substring(0, n) + e) > max) {
            n--;
        }
        return n <= 0 ? "" : s.substring(0, n) + e;
    }

    static int alpha(int color, float a) {
        return Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, a))) << 24 | color & 0xFFFFFF;
    }

    void add(SettingCtl c) {
        if (c instanceof SettingHeader) {
            this.section = c.label;
        }
        c.section = this.section;
        this.ctls.add(c);
    }

    void build() {
        this.add(new SettingHeader("General"));
        this.add(
            new SettingChoice(
                "Start key runs",
                new String[]{"Altar", "Craft"},
                () -> "craft".equalsIgnoreCase(this.cfg().mode) ? 1 : 0,
                var1x -> this.cfg().mode = var1x == 1 ? "craft" : "altar"
            )
        );
        this.add(
            new SettingSlider(
                "Menu click delay",
                1.0,
                20.0,
                1.0,
                () -> this.cfg().actionDelayTicks,
                var1x -> this.cfg().actionDelayTicks = (int)Math.round(var1x),
                SettingsScreen::ms
            )
        );
        this.add(
            new SettingSlider(
                "Random extra delay",
                0.0,
                10.0,
                1.0,
                () -> this.cfg().randomDelayTicks,
                var1x -> this.cfg().randomDelayTicks = (int)Math.round(var1x),
                var0 -> "0-" + ms(var0)
            )
        );
        this.add(new SettingSwitch("Leave my mouse alone while running", () -> this.cfg().handsOff, () -> this.cfg().handsOff = !this.cfg().handsOff));
        this.add(new SettingSwitch("Free the mouse when tabbed out", () -> this.cfg().ungrabOnTabOut, () -> this.cfg().ungrabOnTabOut = !this.cfg().ungrabOnTabOut));
        this.add(new SettingSwitch("Hold macros when the game freezes or you alt-tab", () -> this.cfg().pauseOnHiccup, () -> this.cfg().pauseOnHiccup = !this.cfg().pauseOnHiccup));
        this.add(new SettingHeader("Craft"));
        this.add(new SettingSwitch("Always use the Bazaar NPC (no cookie is detected by itself)", () -> this.cfg().noCookie, () -> this.cfg().noCookie = !this.cfg().noCookie));
        this.add(
            new SettingSlider(
                "Biggest buy order",
                1600.0,
                71680.0,
                160.0,
                () -> this.cfg().craft.orderSize,
                var1x -> this.cfg().craft.orderSize = (int)Math.round(var1x),
                SettingsScreen::num
            )
        );
        this.add(
            new SettingSlider(
                "Open buy orders at once",
                1.0,
                14.0,
                1.0,
                () -> this.cfg().craft.maxOpenOrders,
                var1x -> this.cfg().craft.maxOpenOrders = (int)Math.round(var1x),
                var0 -> String.valueOf(Math.round(var0))
            )
        );
        this.add(
            new SettingSlider(
                "Flip into sacks from",
                0.0,
                50000.0,
                500.0,
                () -> this.cfg().craft.flipThreshold,
                var1x -> this.cfg().craft.flipThreshold = (int)Math.round(var1x),
                var0 -> var0 < 1.0 ? "Always" : num(var0) + " items"
            )
        );
        this.add(
            new SettingSlider(
                "Flip price markup",
                10.0,
                300.0,
                10.0,
                () -> this.cfg().craft.flipMarkup * 100.0,
                var1x -> this.cfg().craft.flipMarkup = var1x / 100.0,
                var0 -> "+" + Math.round(var0) + "%"
            )
        );
        this.add(
            new SettingSwitch(
                "Sell offer crafted items", () -> this.cfg().craft.sellAfterCraft, () -> this.cfg().craft.sellAfterCraft = !this.cfg().craft.sellAfterCraft
            )
        );
        this.add(
            new SettingSwitch(
                "Check purse before buying", () -> this.cfg().craft.checkPurse, () -> this.cfg().craft.checkPurse = !this.cfg().craft.checkPurse
            )
        );
        this.add(
            new SettingSwitch(
                "Claim coins from sold offers", () -> this.cfg().craft.claimCoins, () -> this.cfg().craft.claimCoins = !this.cfg().craft.claimCoins
            )
        );
        this.add(new SettingHeader("GUI"));
        this.add(new SettingChoice("Menu size", stepLabels(), () -> {
            int p = GuiScale.percent();
            for (int i = 0; i < GuiScale.STEPS.length; i++) {
                if (GuiScale.STEPS[i] == p) {
                    return i;
                }
            }
            return -1;
        }, k -> {
            this.vis().uiScalePct = GuiScale.STEPS[k];
            this.cfg().save();
            GuiUtil.clickSound();
            this.dragging = null;
            GuiScale.relayout(this);
        }));
        List<String> fonts = com.ryclient.gui.render.UiFonts.names();
        this.add(new SettingGrid("Font", fonts.toArray(new String[0]), () -> fonts.indexOf(com.ryclient.gui.render.UiFonts.selected()), k -> {
            this.vis().uiFont = fonts.get(k);
            GuiUtil.clickSound();
        }));
        this.add(new SettingSlider(
            "Font size", 7.0, 12.0, 0.5, () -> this.vis().uiFontSize, v -> this.vis().uiFontSize = (float) v.doubleValue(), v -> String.format(Locale.ROOT, "%.1f", v)
        ));
        this.add(new SettingChoice("Your fonts", new String[]{"Open folder", "Reload"}, () -> -1, k -> {
            GuiUtil.clickSound();
            if (k == 0) {
                com.ryclient.gui.render.UiFonts.openFolder();
            } else {
                com.ryclient.gui.render.UiFonts.reload();
                Minecraft.getInstance().gui.setScreen(new SettingsScreen(this.parent, this.macro));
            }
        }));
        this.add(new SettingSwitch("Click sounds", () -> this.cfg().clickSounds, () -> this.cfg().clickSounds = !this.cfg().clickSounds));

        this.accentBright = new SettingSlider("Brightness", 20.0, 100.0, 1.0, () -> this.cfg().themeVal * 100.0F, v -> {
            this.cfg().themeVal = (float) (v / 100.0);
            this.cfg().theme = null;
        }, v -> Math.round(v) + "%");
        this.bgBright = new SettingSlider("Brightness", 40.0, 160.0, 1.0, () -> this.cfg().bgLight * 100.0F, v -> {
            this.cfg().bgLight = (float) (v / 100.0);
            this.cfg().theme = null;
        }, v -> Math.round(v) + "%");
        this.lookCtls.add(this.accentBright);
    }

    static String[] stepLabels() {
        String[] out = new String[GuiScale.STEPS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = GuiScale.STEPS[i] + "%";
        }
        return out;
    }

    SettingSlider bright() {
        return lookTarget == 2 ? this.bgBright : this.accentBright;
    }

    // ---- layout -----------------------------------------------------------------------------------------------

    String[] pages() {
        return this.narrow ? new String[]{"General", "GUI", "Theme"} : PAGES;
    }

    boolean showList() {
        return !(this.narrow && page.equals("Theme"));
    }

    boolean showLook() {
        return !this.narrow || page.equals("Theme");
    }

    @Override
    protected void init() {
        this.layout();
        this.hexFocus = false;
    }

    void layout() {
        // never wider than a comfortable reading width; centred on big screens
        this.w = Math.max(200, Math.min(980, this.width - Tabs.CONTENT_X * 2));
        this.left = (this.width - this.w) / 2;
        this.top = Tabs.BAR_H + 6;
        this.h = Math.max(120, this.height - this.top - 8);
        this.narrow = this.w < NARROW;
        if (!this.narrow && page.equals("Theme")) {
            page = "GUI";
        }
        this.bodyTop = this.top + 46;
        this.bodyBottom = this.top + this.h - 12;
        if (this.narrow) {
            this.listX = this.left + 16;
            this.listW = this.w - 32 - 14;
            this.lookX = this.left + 16;
            this.lookW = this.w - 32 - 14;
        } else {
            this.lookW = Math.max(190, Math.min(250, this.w * 3 / 10));
            this.lookX = this.left + this.w - 20 - this.lookW;
            this.listX = this.left + 18;
            this.listW = this.lookX - 20 - 22 - this.listX;
        }
        this.layoutLook();
    }

    /** Positions inside the Themes card, top to bottom, shifted by its scroll. */
    void layoutLook() {
        int y = this.bodyTop - this.lookScroll;
        this.themesY = y;
        y += 18;
        this.tilesY = y;
        this.tileCols = this.lookW >= 330 ? 3 : 2;
        int rows = (THEMES.length + this.tileCols - 1) / this.tileCols;
        int tilesH = rows * (TILE_H + TILE_GAP) - TILE_GAP;
        y += tilesH + 16;
        this.customY = y;
        y += 18;
        this.targetY = y;
        y += 18 + 14;
        // the wheel takes what height is left, so the whole card fits without scrolling when it can
        int fixed = 18 + tilesH + 16 + 18 + 32 + 10 + 42 + 20;
        int fitR = (this.bodyBottom - this.bodyTop - fixed) / 2;
        this.wheelR = Math.max(26, Math.min(54, Math.min((this.lookW - 40) / 2, fitR)));
        this.wheelCx = this.lookX + this.lookW / 2;
        this.wheelCy = y + this.wheelR;
        y += this.wheelR * 2 + 10;
        this.brightY = y;
        y += 36 + 6;
        this.hexY = y;
        y += 20;
        this.lookContentH = y - (this.bodyTop - this.lookScroll);
    }

    int lookMax() {
        return Math.max(0, this.lookContentH - (this.bodyBottom - this.bodyTop));
    }

    List<SettingCtl> visible() {
        ArrayList<SettingCtl> out = new ArrayList<>();
        if (!this.showList()) {
            return out;
        }
        for (SettingCtl c : this.ctls) {
            boolean general = c.section.equals("General") || c.section.equals("Craft");
            if ((page.equals("General") ? general : c.section.equals(page)) && (c instanceof SettingHeader || !COLLAPSED.contains(c.section))) {
                out.add(c);
            }
        }
        return out;
    }

    int contentHeight() {
        int n = 0;
        for (SettingCtl c : this.visible()) {
            n += c.height();
        }
        return n;
    }

    int maxScroll() {
        return Math.max(0, this.contentHeight() - (this.bodyBottom - this.bodyTop));
    }

    int pageX() {
        return this.left + 16 + this.font.width("Settings") + 16;
    }

    String resetLabel() {
        String full = this.resetArmed ? "Click again to reset" : "Reset to defaults";
        int tabsEnd = this.pageX() + PAGE_W * this.pages().length + 10;
        // short label when the header is too narrow for the long one
        if (tabsEnd + this.font.width(full) + 20 > this.left + this.w - 14) {
            return this.resetArmed ? "Sure?" : "Reset";
        }
        return full;
    }

    int[] resetBox() {
        int bw = this.font.width(this.resetLabel()) + 20;
        return new int[]{this.left + this.w - 14 - bw, this.top + 11, bw, 20};
    }

    boolean overList(double x, double y) {
        return this.showList() && x >= this.listX - 8 && x < this.listX + this.listW + 16 && y >= this.bodyTop && y < this.bodyBottom;
    }

    boolean overLook(double x, double y) {
        return this.showLook() && x >= this.lookX - 12 && x < this.lookX + this.lookW + 12 && y >= this.bodyTop - 8 && y < this.bodyBottom + 6;
    }

    // ---- themes -----------------------------------------------------------------------------------------------

    static final int TILE_H = 24;
    static final int TILE_GAP = 5;

    /** A ready-made theme: the accent colour and the background tint every surface is shaded from. */
    record ThemePreset(String name, int accent, float bgHue, float bgSat, float bgLight) {
        int surf(float v) {
            return 0xFF000000 | Theme.hsv(this.bgHue, this.bgSat, Math.min(1.0F, v * this.bgLight));
        }
    }

    static final ThemePreset[] THEMES = {
        new ThemePreset("Periwinkle", 0x6F8CFF, 225.0F, 0.38F, 1.0F),
        new ThemePreset("Midnight", 0x8B9BFF, 238.0F, 0.5F, 0.72F),
        new ThemePreset("Ocean", 0x38BDF8, 205.0F, 0.5F, 1.0F),
        new ThemePreset("Aqua", 0x2DD4BF, 182.0F, 0.42F, 0.95F),
        new ThemePreset("Forest", 0x4ADE80, 150.0F, 0.35F, 0.9F),
        new ThemePreset("Lime", 0xA3E635, 95.0F, 0.25F, 0.9F),
        new ThemePreset("Amber", 0xFFC83D, 40.0F, 0.3F, 0.95F),
        new ThemePreset("Sunset", 0xFF8A4C, 18.0F, 0.38F, 1.0F),
        new ThemePreset("Crimson", 0xFF5C6C, 352.0F, 0.38F, 0.95F),
        new ThemePreset("Rose", 0xFF7AC0, 328.0F, 0.32F, 1.0F),
        new ThemePreset("Violet", 0xA27BFF, 266.0F, 0.42F, 1.0F),
        new ThemePreset("Graphite", 0xE8ECF4, 220.0F, 0.06F, 1.0F),
        new ThemePreset("OLED", 0x6F8CFF, 225.0F, 0.2F, 0.4F),
        new ThemePreset("Mocha", 0xD9A577, 28.0F, 0.3F, 0.95F)
    };

    static boolean near(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)) < 9;
    }

    int activeTheme() {
        MacroConfig c = this.cfg();
        for (int i = 0; i < THEMES.length; i++) {
            ThemePreset p = THEMES[i];
            float dh = Math.abs(((c.bgHue - p.bgHue()) % 360.0F + 540.0F) % 360.0F - 180.0F);
            if (near(Theme.accentRgb(), p.accent()) && dh < 1.5F && Math.abs(c.bgSat - p.bgSat()) < 0.015F && Math.abs(c.bgLight - p.bgLight()) < 0.015F) {
                return i;
            }
        }
        return -1;
    }

    void applyTheme(ThemePreset p) {
        MacroConfig c = this.cfg();
        float[] v = Theme.rgbToHsv(p.accent());
        c.themeHue = v[0];
        c.themeSat = v[1];
        c.themeVal = v[2];
        c.bgHue = p.bgHue();
        c.bgSat = p.bgSat();
        c.bgLight = p.bgLight();
        c.theme = p.name();
        this.syncHex();
        c.save();
    }

    int currentRgb() {
        return lookTarget == 2 ? Theme.surfRgb(0.6F) : Theme.accentRgb();
    }

    void setCurrentRgb(int rgb) {
        float[] v = Theme.rgbToHsv(rgb);
        MacroConfig c = this.cfg();
        c.theme = null;
        if (lookTarget == 2) {
            // the hex of a background is its tint at 60% brightness (what the swatch shows)
            c.bgHue = v[0];
            c.bgSat = v[1];
            c.bgLight = Math.max(0.4F, Math.min(1.6F, v[2] / 0.6F));
        } else {
            c.themeHue = v[0];
            c.themeSat = v[1];
            c.themeVal = Math.max(0.2F, v[2]);
        }
    }

    void syncHex() {
        if (!this.hexFocus) {
            this.hexBuf.setLength(0);
            this.hexBuf.append(String.format(Locale.ROOT, "%06X", this.currentRgb()));
        }
    }

    void pickColour(double x, double y) {
        double dx = x - this.wheelCx;
        double dy = y - this.wheelCy;
        float sat = (float) Math.min(1.0, Math.sqrt(dx * dx + dy * dy) / this.wheelR);
        float hue = ((float) Math.toDegrees(Math.atan2(dy, dx)) + 360.0F) % 360.0F;
        MacroConfig c = this.cfg();
        c.theme = null;
        if (lookTarget == 2) {
            c.bgHue = hue;
            c.bgSat = sat;
        } else {
            c.themeHue = hue;
            c.themeSat = sat;
        }
        this.syncHex();
    }

    // ---- input ------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        if (Tabs.click(e.x(), e.y(), Tabs.Tab.SETTINGS, this.macro)) {
            return true;
        }
        double x = e.x();
        double y = e.y();
        boolean wasHex = this.hexFocus;
        this.hexFocus = false;
        if (wasHex) {
            this.syncHex();
        }

        String[] p = this.pages();
        int px = this.pageX();
        if (y >= this.top + 11 && y < this.top + 31 && x >= px && x < px + PAGE_W * p.length) {
            String to = p[(int) Math.min(p.length - 1, (x - px) / PAGE_W)];
            if (!to.equals(page)) {
                page = to;
                this.scroll = 0;
                this.scrollTarget = 0;
                this.scrollAt = 0.0F;
                GuiUtil.clickSound();
            }
            return true;
        }
        int[] r = this.resetBox();
        if (Ui.in((int) x, (int) y, r[0], r[1], r[2], r[3])) {
            GuiUtil.clickSound();
            if (this.resetArmed) {
                this.resetArmed = false;
                this.resetToDefaults();
            } else {
                this.resetArmed = true;
            }
            return true;
        }
        this.resetArmed = false;

        if (this.overLook(x, y)) {
            if (y < this.bodyTop || y >= this.bodyBottom) {
                return true;
            }
            if (this.ui.click(x, y)) {
                return true;
            }
            double dx = x - this.wheelCx;
            double dy = y - this.wheelCy;
            if (dx * dx + dy * dy <= (this.wheelR + 3) * (this.wheelR + 3)) {
                this.draggingWheel = true;
                this.pickColour(x, y);
                return true;
            }
            SettingSlider b = this.bright();
            if (y >= this.brightY && y < this.brightY + b.height()) {
                if (b.press(this, x, y, this.lookX, this.brightY, this.lookW)) {
                    this.startDrag(b, this.lookX, this.lookW);
                    this.syncHex();
                }
                return true;
            }
            if (Ui.in((int) x, (int) y, this.lookX, this.hexY, 80, 20)) {
                this.hexFocus = true;
                this.hexBuf.setLength(0);
                GuiUtil.clickSound();
                return true;
            }
            return true;
        }

        if (this.overList(x, y)) {
            int ry = this.bodyTop - this.scroll;
            for (SettingCtl c : this.visible()) {
                if (y >= ry && y < ry + c.height()) {
                    if (c.press(this, x, y, this.listX, ry, this.listW)) {
                        this.startDrag(c, this.listX, this.listW);
                    }
                    this.cfg().save();
                    return true;
                }
                ry += c.height();
            }
            return true;
        }
        return super.mouseClicked(e, dbl);
    }

    void startDrag(SettingCtl c, int x, int w) {
        this.dragging = c;
        this.dragX = x;
        this.dragW = w;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        int step = (int) Math.signum(sy) * 30;
        if (this.overLook(x, y)) {
            this.lookScrollTarget = Math.max(0, Math.min(this.lookMax(), this.lookScrollTarget - step));
        } else {
            this.scrollTarget = Math.max(0, Math.min(this.maxScroll(), this.scrollTarget - step));
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (this.dragging != null) {
            this.dragging.drag(e.x(), this.dragX, this.dragW);
            this.syncHex();
            return true;
        }
        if (this.draggingWheel) {
            this.pickColour(e.x(), e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (this.dragging == null && !this.draggingWheel) {
            return super.mouseReleased(e);
        }
        this.dragging = null;
        this.draggingWheel = false;
        this.cfg().save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (this.hexFocus) {
            int k = e.key();
            if (k == InputConstants.KEY_BACKSPACE && this.hexBuf.length() > 0) {
                this.hexBuf.setLength(this.hexBuf.length() - 1);
            } else if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN) {
                this.hexFocus = false;
                this.syncHex();
            }
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (this.hexFocus) {
            String c = e.codepointAsString();
            if (c.matches("[0-9a-fA-F]") && this.hexBuf.length() < 6) {
                this.hexBuf.append(c.toUpperCase(Locale.ROOT));
                if (this.hexBuf.length() == 6) {
                    this.setCurrentRgb(Integer.parseInt(this.hexBuf.toString(), 16));
                    this.cfg().save();
                }
            }
            return true;
        }
        return super.charTyped(e);
    }

    void resetToDefaults() {
        MacroConfig c = this.cfg();
        MacroConfig d = new MacroConfig();
        var items = c.craft.items;
        try {
            for (Field f : MacroConfig.class.getFields()) {
                if (!Modifier.isStatic(f.getModifiers())) {
                    f.set(c, f.get(d));
                }
            }
        } catch (IllegalAccessException ex) {
            RyClient.LOGGER.error("Reset failed", ex);
        }
        c.craft.items = items;
        c.configVersion = 15;
        c.lookVersion = 3;
        c.save();
        lookTarget = 0;
        this.syncHex();
        GuiScale.relayout(this);
    }

    // ---- drawing ----------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
        BrowserScreen.background(g, this.width, this.height);
        GuiUtil.roundedRect(g, this.left, this.top, this.w, this.h, 10, Theme.frame());
        if (this.showLook()) {
            GuiUtil.roundedRect(g, this.lookX - 12, this.bodyTop - 8, this.lookW + 24, this.bodyBottom - this.bodyTop + 14, 10, Theme.card());
        }
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor g, int mx, int my, float pt) {
        this.ui.begin();
        this.mx = mx;
        this.my = my;
        this.layout();
        if (this.hexBuf.length() == 0 && !this.hexFocus) {
            this.syncHex();
        }

        // header: title, tabs, reset
        g.text(this.font, "Settings", this.left + 16, this.top + 17, TEXT, false);
        this.drawPages(g);
        int[] r = this.resetBox();
        float rh = this.ui.ease("reset", Ui.in(mx, my, r[0], r[1], r[2], r[3]) ? 1.0F : 0.0F);
        int rc = this.resetArmed ? 0xFFC0392B : Ui.blend(Theme.chip(), Theme.chipHover(), rh);
        GuiUtil.roundedRect(g, r[0], r[1], r[2], r[3], 10, rc);
        g.text(this.font, this.resetLabel(), r[0] + 10, r[1] + 6, TEXT, false);
        GuiUtil.hairline(g, this.left + 12, this.left + this.w - 12, this.top + 38, Theme.rule());

        if (this.showList()) {
            this.drawList(g, mx, my);
        }
        if (this.showLook()) {
            this.drawLook(g, mx, my);
        }
    }

    void drawPages(GuiGraphicsExtractor g) {
        String[] p = this.pages();
        int x = this.pageX();
        int y = this.top + 11;
        GuiUtil.roundedRect(g, x, y, PAGE_W * p.length, 20, 10, Theme.well());
        int sel = 0;
        for (int i = 0; i < p.length; i++) {
            if (p[i].equals(page)) {
                sel = i;
            }
        }
        float at = this.ui.ease("page", sel);
        GuiUtil.roundedRectF(g, x + at * PAGE_W, y, PAGE_W, 20, 10, Theme.accent());
        for (int i = 0; i < p.length; i++) {
            float on = Math.max(0.0F, 1.0F - Math.abs(at - i));
            boolean hov = i != sel && Ui.in(this.mx, this.my, x + i * PAGE_W, y, PAGE_W, 20);
            int col = Ui.blend(hov ? TEXT : MUTED, Theme.onAccent(), on);
            g.text(this.font, p[i], x + i * PAGE_W + (PAGE_W - this.font.width(p[i])) / 2, y + 6, col, false);
        }
    }

    void drawList(GuiGraphicsExtractor g, int mx, int my) {
        List<SettingCtl> rows = this.visible();
        if (pendingScroll && focusLabel != null) {
            int at = 0;
            for (SettingCtl c : rows) {
                if (c.label.equals(focusLabel)) {
                    this.scrollTarget = at - 30;
                    break;
                }
                at += c.height();
            }
            this.scrollTarget = Math.max(0, Math.min(this.scrollTarget, this.maxScroll()));
            this.scrollAt = this.scrollTarget;
            pendingScroll = false;
        }
        this.scrollTarget = Math.max(0, Math.min(this.scrollTarget, this.maxScroll()));
        this.scrollAt = this.ui.ease("scroll", this.scrollTarget);
        this.scroll = Math.round(this.scrollAt);

        boolean inList = this.overList(mx, my);
        // hover is only meaningful inside the visible list
        int hmx = inList ? mx : -1000;
        int hmy = inList ? my : -1000;
        int keepX = this.mx;
        int keepY = this.my;
        this.mx = hmx;
        this.my = hmy;

        g.enableScissor(this.listX - 10, this.bodyTop, this.listX + this.listW + 10, this.bodyBottom);
        int y = this.bodyTop - this.scroll;
        long now = System.currentTimeMillis();
        for (int i = 0; i < rows.size(); i++) {
            SettingCtl c = rows.get(i);
            int ch = c.height();
            if (y + ch > this.bodyTop && y < this.bodyBottom) {
                boolean header = c instanceof SettingHeader;
                if (!header) {
                    boolean over = hmy >= y && hmy < y + ch;
                    float hv = this.ui.ease("row" + System.identityHashCode(c), over || c == this.dragging ? 1.0F : 0.0F);
                    if (hv > 0.01F) {
                        GuiUtil.roundedRect(g, this.listX - 8, y, this.listW + 16, ch, 7, alpha(0x0CFFFFFF, hv));
                    }
                }
                if (now < flashUntil && c.label.equals(focusLabel) && !header) {
                    float t = (float) (flashUntil - now) / 1600.0F;
                    GuiUtil.roundedRect(g, this.listX - 8, y, this.listW + 16, ch, 7, Theme.accent(Math.round(100.0F * t)));
                }
                c.draw(this, g, this.listX, y, this.listW);
            }
            y += ch;
        }
        g.disableScissor();
        this.mx = keepX;
        this.my = keepY;

        if (this.maxScroll() > 0) {
            int vh = this.bodyBottom - this.bodyTop;
            int bh = Math.max(24, vh * vh / Math.max(1, this.contentHeight()));
            float by = this.bodyTop + (vh - bh) * this.scrollAt / this.maxScroll();
            float sh = this.ui.ease("bar", inList ? 1.0F : 0.0F);
            GuiUtil.roundedRectF(g, this.listX + this.listW + 12, by, 3, bh, 1.5F, alpha(0xFFFFFFFF, 0.15F + 0.25F * sh));
        }
    }

    void drawLook(GuiGraphicsExtractor g, int mx, int my) {
        this.lookScrollTarget = Math.max(0, Math.min(this.lookScrollTarget, this.lookMax()));
        this.lookScroll = Math.round(this.ui.ease("lookScroll", this.lookScrollTarget));
        this.layoutLook();
        boolean inLook = this.overLook(mx, my) && my >= this.bodyTop && my < this.bodyBottom;
        int hmx = inLook ? mx : -1000;
        int hmy = inLook ? my : -1000;
        int x = this.lookX;

        g.enableScissor(this.lookX - 12, this.bodyTop - 2, this.lookX + this.lookW + 12, this.bodyBottom);
        this.ui.clip(this.bodyTop, this.bodyBottom);

        int act = this.activeTheme();
        g.text(this.font, "Themes", x, this.themesY + 2, TEXT, false);
        String now = act >= 0 ? THEMES[act].name() : "Custom";
        g.text(this.font, now, x + this.lookW - this.font.width(now), this.themesY + 2, MUTED, false);

        int tw = (this.lookW - TILE_GAP * (this.tileCols - 1)) / this.tileCols;
        for (int i = 0; i < THEMES.length; i++) {
            ThemePreset p = THEMES[i];
            int tx = x + (i % this.tileCols) * (tw + TILE_GAP);
            int ty = this.tilesY + (i / this.tileCols) * (TILE_H + TILE_GAP);
            boolean over = Ui.in(hmx, hmy, tx, ty, tw, TILE_H);
            float hv = this.ui.ease("tile" + i, over ? 1.0F : 0.0F);
            float sel = this.ui.tween("tileSel" + i, i == act, 180);
            if (sel > 0.01F) {
                GuiUtil.roundedRectF(g, tx - 2, ty - 2, tw + 4, TILE_H + 4, 9, alpha(0xFF000000 | p.accent(), sel));
                GuiUtil.roundedRect(g, tx - 1, ty - 1, tw + 2, TILE_H + 2, 8, Theme.card());
            }
            // a tiny preview of the theme: its panel, sidebar strip and accent
            GuiUtil.roundedRect(g, tx, ty, tw, TILE_H, 7, Ui.blend(p.surf(0.15F), p.surf(0.26F), hv));
            GuiUtil.roundedRect(g, tx + 4, ty + 4, 6, TILE_H - 8, 3, p.surf(0.32F));
            GuiUtil.roundedRect(g, tx + 14, ty + (TILE_H - 10) / 2, 10, 10, 5, 0xFF000000 | p.accent());
            String name = fit(this.font, p.name(), tw - 34);
            g.text(this.font, name, tx + 29, ty + (TILE_H - 8) / 2, TEXT, false);
            this.ui.hit(tx, ty, tw, TILE_H, () -> this.applyTheme(p));
        }

        GuiUtil.hairline(g, x, x + this.lookW, this.customY - 8, Theme.rule());
        g.text(this.font, "Customize", x, this.customY + 2, TEXT, false);

        // which colour the wheel edits
        String[] tg = {"Accent", "Background"};
        int sw = this.lookW / 2;
        GuiUtil.roundedRect(g, x, this.targetY, this.lookW, 18, 9, Theme.well());
        float at = this.ui.ease("target", lookTarget == 2 ? 1.0F : 0.0F);
        GuiUtil.roundedRectF(g, x + at * sw, this.targetY, sw, 18, 9, Theme.accent());
        for (int i = 0; i < 2; i++) {
            float on = Math.max(0.0F, 1.0F - Math.abs(at - i));
            boolean hov = Ui.in(hmx, hmy, x + i * sw, this.targetY, sw, 18);
            int col = Ui.blend(hov ? TEXT : MUTED, Theme.onAccent(), on);
            g.text(this.font, tg[i], x + i * sw + (sw - this.font.width(tg[i])) / 2, this.targetY + 5, col, false);
            int to = i == 0 ? 0 : 2;
            this.ui.hit(x + i * sw, this.targetY, sw, 18, () -> {
                lookTarget = to;
                this.hexFocus = false;
                this.syncHex();
            });
        }

        this.drawWheel(g);
        int keepX = this.mx;
        int keepY = this.my;
        this.mx = hmx;
        this.my = hmy;
        this.bright().draw(this, g, x, this.brightY, this.lookW);
        this.mx = keepX;
        this.my = keepY;

        // hex field and swatch
        boolean hexOver = Ui.in(hmx, hmy, x, this.hexY, 80, 20);
        GuiUtil.roundedRect(g, x, this.hexY, 80, 20, 7, this.hexFocus ? Theme.surf(0.26F) : (hexOver ? Theme.chip() : Theme.well()));
        g.text(this.font, "#", x + 8, this.hexY + 6, MUTED, false);
        String hx = this.hexBuf.toString();
        boolean caret = this.hexFocus && System.currentTimeMillis() / 500L % 2L == 0L;
        g.text(this.font, hx + (caret ? "_" : ""), x + 8 + this.font.width("#") + 3, this.hexY + 6, TEXT, false);
        GuiUtil.roundedRect(g, x + 86, this.hexY, 20, 20, 7, 0xFF000000 | this.currentRgb());

        this.ui.unclip();
        g.disableScissor();

        if (this.lookMax() > 0) {
            int vh = this.bodyBottom - this.bodyTop;
            int bh = Math.max(24, vh * vh / Math.max(1, this.lookContentH));
            float by = this.bodyTop + (vh - bh) * (float) this.lookScroll / this.lookMax();
            GuiUtil.roundedRectF(g, this.lookX + this.lookW + 6, by, 3, bh, 1.5F, alpha(0xFFFFFFFF, inLook ? 0.4F : 0.15F));
        }
    }

    void drawWheel(GuiGraphicsExtractor g) {
        int r = this.wheelR;
        boolean bg = lookTarget == 2;
        float val = bg ? Math.max(0.35F, Math.min(1.0F, Theme.bgLight() * 0.6F)) : Theme.val();
        ColorPicker.drawWheel(g, this.wheelCx, this.wheelCy, r, val);
        double ang = Math.toRadians(bg ? Theme.bgHue() : Theme.hue());
        float sat = Math.min(1.0F, bg ? Theme.bgSat() : Theme.sat());
        float tx = (float) (this.wheelCx + Math.cos(ang) * sat * r);
        float ty = (float) (this.wheelCy + Math.sin(ang) * sat * r);
        // ease toward the target in wheel-relative coordinates, so scrolling the card never makes the knob lag
        float kx = this.wheelCx + this.ui.ease("kx", tx - this.wheelCx);
        float ky = this.wheelCy + this.ui.ease("ky", ty - this.wheelCy);
        if (this.draggingWheel) {
            kx = tx;
            ky = ty;
        }
        float k = this.draggingWheel ? 6.0F : 5.0F;
        GuiUtil.roundedRectF(g, kx - k, ky - k, k * 2, k * 2, k, 0xFFFFFFFF);
        GuiUtil.roundedRectF(g, kx - k + 2, ky - k + 2, k * 2 - 4, k * 2 - 4, k - 2, 0xFF000000 | this.currentRgb());
    }

    @Override
    public void onClose() {
        this.cfg().save();
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    Font font() {
        return this.font;
    }
}
