package com.ryclient.gui.dashboard;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.GuiFont;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import com.ryclient.gui.render.Icons;
import com.ryclient.gui.visuals.ItemChangerScreen;
import com.ryclient.visuals.MobEsp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.joml.Matrix3x2fStack;

/**
 * RyClient's main menu: categories on the left, a search bar, and every module or feature as a card with its own
 * switch. Clicking a module card opens its full settings page. The Visuals page also holds the Mob ESP target list.
 */
public class DashboardScreen extends Screen {
    // palette (no outlines anywhere: depth comes from background shades only)
    private static final int DIM = 0xA00E1117;
    private static final int FRAME = 0xFA161A23;
    private static final int NAV = 0xFF12151D;
    private static final int CARD = 0xFF1C2130;
    private static final int CARD_HOVER = 0xFF232939;
    private static final int CARD_OPEN = 0xFF202636;
    private static final int CHIP = 0xFF252B3C;
    private static final int CHIP_HOVER = 0xFF2E3650;
    private static final int FIELD = 0xFF1E2331;
    private static final int FIELD_DARK = 0xFF161A23;
    private static final int FIELD_FOCUS = 0xFF262D3F;
    private static final int STATUS = 0xFF1A1F2B;
    private static final int TEXT = 0xFFE9ECF2;
    private static final int NAV_TEXT = 0xFFB8C0D0;
    private static final int DESC = 0xFFA2ABBD;
    private static final int MUTED = 0xFF8A94A8;
    private static final int FAINT = 0xFF7D879C;
    private static final int TRACK_OFF = 0xFF363E53;


    private static final int GREEN = 0xFF3ECF8E;
    private static final net.minecraft.resources.Identifier CAT = net.minecraft.resources.Identifier.fromNamespaceAndPath("ryclient", "textures/gui/cat.png");
    private static final int[] RANGES = {32, 64, 128, 256};

    /** Set by /ry dash or the menu key: opened next tick, once the chat box has closed. */
    public static volatile boolean openNow;
    private static int selected = 4; // Visuals

    private final Ui ui = new Ui();
    private final StringBuilder query = new StringBuilder();
    private final StringBuilder mobQuery = new StringBuilder();
    /** 0 nothing, 1 module search, 2 mob search. */
    private int focus;
    private boolean adding;
    private boolean espOpen = true;
    /** The "Select mobs" popup, and the colour picker opened from a picked mob's colour dot. */
    private boolean selectOpen;
    /** The Colour(s) window: picked mobs on the left, one colour wheel on the right. */
    private boolean colourOpen;
    /** When the welcome window first appeared (0 = not showing). It can't be closed for 5 seconds. */
    private long welcomeAt;
    private static final long WELCOME_LOCK_MS = 5_000L;
    /** Mob being coloured in that window; null = all of them. */
    private String colourKey;
    private int colourScroll;
    private int popScroll;
    private int popMax;
    private com.ryclient.gui.ColorPicker picker;
    /** Mouse button of the click being handled: 0 left, 1 right, 2 middle. */
    private int lastButton;
    /** Middle-click on a number button: typing a custom value for {@code numKey} (focus 3). */
    private String numKey;
    private final StringBuilder numBuf = new StringBuilder();
    private int scroll;
    private int maxScroll;
    private int mx;
    private int my;

    public DashboardScreen() {
        super(Component.literal("RyClient"));
    }

    /** The menu opened on Visuals, Mob ESP targets showing (used by /ry esp). */
    public static DashboardScreen visuals() {
        selected = 4;
        DashboardScreen s = new DashboardScreen();
        s.espOpen = true;
        return s;
    }

    // ------------------------------------------------------------------ data

    private record Entry(String name, String desc, String icon, BooleanSupplier on, Runnable flip, Runnable open, String keywords) {
    }

    /** A sidebar category. {@code master} is the module the whole category belongs to: its switch sits in the header. */
    private record Cat(String name, String icon, String subtitle, List<Entry> entries, Tabs.Tab master) {
        Cat(String name, String icon, String subtitle, List<Entry> entries) {
            this(name, icon, subtitle, entries, null);
        }

    }

    private static MacroConfig.VisualsCfg vis() {
        MacroConfig c = RyClient.config();
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
    }

    private static void save() {
        RyClient.config().save();
    }

    private static Entry page(Tabs.Tab tab) {
        boolean sw = Modules.switchable(tab);
        String d = Modules.desc(tab);
        return new Entry(tab.title, d.isEmpty() ? "Open " + tab.title + " settings." : d, tab.icon,
            sw ? () -> Modules.on(tab) : null,
            sw ? () -> Modules.set(tab, !Modules.on(tab)) : null,
            () -> Tabs.open(tab, RyClient.macro()), tab.keywords);
    }

    private static Entry feature(String name, String desc, String icon, BooleanSupplier on, Runnable flip, Runnable open, String keywords) {
        return new Entry(name, desc, icon, on, () -> {
            flip.run();
            save();
        }, open, keywords);
    }

    /** Discord status lives in ModConfig, so it saves there rather than through feature(). */
    private static Entry discord() {
        String d = "Shows RYClient and the cat on your Discord profile, with a line that changes every 5 s.";
        return new Entry("Discord Status", d, "chat", () -> com.ryclient.fish.config.ModConfig.get().discordRpc, () -> {
            com.ryclient.fish.config.ModConfig m = com.ryclient.fish.config.ModConfig.get();
            m.discordRpc = !m.discordRpc;
            m.save();
        }, null, "discord rpc rich presence status profile");
    }

    private List<Cat> cats() {
        MacroConfig.VisualsCfg v = vis();
        List<Entry> visuals = List.of(
            feature("Fullbright", "Everything lit like night vision, caves too.", "sun",
                () -> v.fullbright, () -> v.fullbright = !v.fullbright, null, "brightness gamma night vision"),
            feature("Pack Disabler", "Skips the SkyBlock pack, keeps real item looks.", "layers",
                () -> v.packDisabler, () -> v.packDisabler = !v.packDisabler, null, "resource pack texture"),
            feature("Mob ESP", "Boxes around the mobs you pick, through walls.", "scan",
                () -> v.mobEsp, () -> v.mobEsp = !v.mobEsp, () -> this.espOpen = !this.espOpen, "esp mobs highlight tracers"),
            feature("Item Changer", "Make held items look like something else.", "swap",
                () -> v.itemChanger, () -> v.itemChanger = !v.itemChanger,
                () -> this.minecraft.gui.setScreen(new ItemChangerScreen(this)), "item look model swap hand")
        );
        List<Cat> cats = new ArrayList<>();
        List<Cat> rest = List.of(
            new Cat("Combat", "sword", "Fight mobs and run dungeons", List.of(page(Tabs.Tab.COMBAT), page(Tabs.Tab.DUNGEONS))),
            new Cat("Mining", "pick", "Mines, commissions and QoL", List.of(page(Tabs.Tab.MINING))),
            new Cat("Skills", "tree", "Fishing, foraging and hunting", List.of(page(Tabs.Tab.FISHING), page(Tabs.Tab.FORAGING), page(Tabs.Tab.HUNTING))),
            new Cat("Visuals", "eye", "How the game looks", visuals, Tabs.Tab.VISUALS),
            new Cat("Bazaar", "coin", "Money makers", List.of(page(Tabs.Tab.ALTAR), page(Tabs.Tab.CRAFT), page(Tabs.Tab.BAZAAR_UNLOCKER), page(Tabs.Tab.STATS))),
            new Cat("Tools", "wrench", "Keys, recordings and schedules", List.of(page(Tabs.Tab.KEYS), page(Tabs.Tab.RECORDER), page(Tabs.Tab.SCHEDULER), page(Tabs.Tab.NPCS))),
            new Cat("Misc", "spark", "Small extras", List.of(discord(),
                feature("Storage Search", "Search box on ender chest and backpack menus; matches light up (Ctrl+F).", "search",
                    () -> RyClient.config().misc.storageSearch, () -> RyClient.config().misc.storageSearch = !RyClient.config().misc.storageSearch,
                    () -> Tabs.open(Tabs.Tab.MISC, RyClient.macro()), "storage search ender chest backpack find ctrl f"),
                page(Tabs.Tab.RIFT)), Tabs.Tab.MISC),
            new Cat("Settings", "gear", "Rotations, failsafes and the GUI", List.of(page(Tabs.Tab.SETTINGS), page(Tabs.Tab.ROTATIONS), page(Tabs.Tab.FAILSAFES)))
        );
        List<Entry> running = new ArrayList<>();
        for (Cat c : rest) {
            for (Entry e : c.entries()) {
                if (e.on() != null && e.on().getAsBoolean()) {
                    running.add(e);
                }
            }
        }
        cats.add(new Cat("Home", "home", "Everything running right now", running));
        cats.addAll(rest);
        return cats;
    }

    // ------------------------------------------------------------------ small drawing helpers

    private boolean over(int x, int y, int w, int h) {
        return Ui.in(this.mx, this.my, x, y, w, h);
    }

    private void switchAt(GuiGraphicsExtractor g, String id, int x, int y, int w, int h, boolean on, Runnable flip) {
        float t = this.ui.ease("sw:" + id, on ? 1.0F : 0.0F);
        GuiUtil.roundedRect(g, x, y, w, h, h / 2, Ui.blend(TRACK_OFF, Theme.accent(), t));
        int k = h - 4;
        GuiUtil.roundedRect(g, x + 2 + Math.round((w - k - 4) * t), y + 2, k, k, k / 2, 0xFFFFFFFF);
    }

    private int pill(GuiGraphicsExtractor g, String text, int x, int y, int bg, int fg) {
        int w = Math.max(14, this.font.width(text) + 8);
        GuiUtil.roundedRect(g, x, y, w, 11, 4, bg);
        g.text(this.font, text, x + (w - this.font.width(text)) / 2, y + 2, fg, false);
        return w;
    }

    private List<String> wrap(String s, int w, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (this.font.width(next) > w && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (!line.isEmpty()) {
            out.add(line.toString());
        }
        if (out.size() > max) {
            List<String> cut = new ArrayList<>(out.subList(0, max));
            cut.set(max - 1, this.font.plainSubstrByWidth(cut.get(max - 1), w - this.font.width("...")) + "...");
            return cut;
        }
        return out;
    }

    /** A search field with no outline: lighter when hovered or typing. */
    private void field(GuiGraphicsExtractor g, int x, int y, int w, int h, int base, StringBuilder text, String hint, boolean focused, String right, Runnable onFocus, Runnable onClear) {
        int bg = focused ? FIELD_FOCUS : (this.over(x, y, w, h) ? CARD_HOVER : base);
        GuiUtil.roundedRect(g, x, y, w, h, 6, bg);
        int ty = y + (h - 8) / 2;
        Icons.draw(g, "search", x + 7, y + (h - 10) / 2, 10, MUTED);
        int tx = x + 21;
        int rightW = right == null ? 0 : this.font.width(right) + 8;
        int avail = w - 21 - 8 - rightW - (text.isEmpty() ? 0 : 12);
        if (text.isEmpty() && !focused) {
            g.text(this.font, this.font.plainSubstrByWidth(hint, avail), tx, ty, FAINT, false);
        } else {
            String shown = this.font.plainSubstrByWidth(text.toString(), avail, true);
            g.text(this.font, shown, tx, ty, TEXT, false);
            if (focused && System.currentTimeMillis() / 500L % 2L == 0L) {
                int cx = tx + this.font.width(shown) + 1;
                g.fill(cx, ty - 1, cx + 1, ty + 9, TEXT);
            }
        }
        if (right != null) {
            g.text(this.font, right, x + w - 8 - this.font.width(right) - (text.isEmpty() ? 0 : 12), ty, FAINT, false);
        }
        this.ui.hit(x, y, w, h, onFocus);
        if (!text.isEmpty()) {
            int cx = x + w - 15;
            Icons.draw(g, "close", cx - 1, y + (h - 8) / 2, 8, this.over(cx - 3, y, 12, h) ? TEXT : MUTED);
            this.ui.hit(cx - 3, y, 12, h, onClear);
        }
    }

    // ------------------------------------------------------------------ frame

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        this.mx = mouseX;
        this.my = mouseY;
        this.ui.begin();
        GuiFont.active = true;
        try {
            this.drawAll(g);
        } finally {
            GuiFont.active = false;
        }
    }

    private void drawAll(GuiGraphicsExtractor g) {
        this.realMx = this.mx;
        this.realMy = this.my;
        if (this.welcomeAt == 0L && !RyClient.config().welcomeSeen) {
            this.welcomeAt = System.currentTimeMillis();
        }
        if (this.selectOpen || this.colourOpen || this.welcomeAt != 0L) {
            this.mx = -10000;
            this.my = -10000;
        }
        g.fill(0, 0, this.width, this.height, DIM);
        List<Cat> cats = this.cats();
        selected = Math.max(0, Math.min(selected, cats.size() - 1));
        boolean searching = !this.query.toString().isBlank();

        int pad = Math.max(8, Math.min(24, this.width / 40));
        int fx = pad;
        int fy = pad;
        int fw = this.width - pad * 2;
        int fh = this.height - pad * 2;
        GuiUtil.roundedRect(g, fx, fy, fw, fh, 12, FRAME);

        // ---- sidebar
        int navW = Math.max(110, Math.min(150, fw / 6));
        GuiUtil.roundedRect(g, fx, fy, navW, fh, 12, NAV);
        g.fill(fx + navW - 12, fy, fx + navW, fy + fh, NAV);
        int ny = fy + 12;
        g.text(this.font, "RyClient", fx + 12, ny + 4, TEXT, false);
        ny += 26;
        int running = cats.get(0).entries().size();
        // rows shrink to fit short windows; the status line goes first if even that is not enough
        int step = Math.min(22, (fy + fh - 64 - ny) / cats.size());
        boolean status = step >= 16;
        if (!status) {
            step = Math.max(12, Math.min(22, (fy + fh - 6 - ny) / cats.size()));
        }
        int rowH = step - 2;
        for (int i = 0; i < cats.size(); i++) {
            Cat c = cats.get(i);
            boolean sel = i == selected && !searching;
            int ix = fx + 6;
            int iw = navW - 12;
            boolean hov = this.over(ix, ny, iw, rowH);
            if (sel) {
                GuiUtil.roundedRect(g, ix, ny, iw, rowH, 6, Theme.accent());
            } else if (hov) {
                GuiUtil.roundedRect(g, ix, ny, iw, rowH, 6, 0x14FFFFFF);
            }
            Icons.draw(g, c.icon(), ix + 5, ny + (rowH - 12) / 2, 12, sel ? Theme.onAccent() : (hov ? TEXT : NAV_TEXT));
            g.text(this.font, this.font.plainSubstrByWidth(c.name(), iw - 50), ix + 24, ny + (rowH - 8) / 2, sel ? Theme.onAccent() : (hov ? TEXT : NAV_TEXT), false);
            String n = String.valueOf(i == 0 ? running : c.entries().size());
            int pw = Math.max(14, this.font.width(n) + 8);
            this.pill(g, n, ix + iw - 4 - pw, ny + (rowH - 11) / 2, sel ? 0x2E0C1020 : FIELD, sel ? Theme.onAccent() : MUTED);
            int k = i;
            this.ui.hit(ix, ny, iw, rowH, () -> {
                selected = k;
                this.query.setLength(0);
                this.focus = 0;
                this.adding = false;
                this.scroll = 0;
            });
            ny += step;
        }
        int sy = fy + fh - 62;
        if (status && sy > ny + 2) {
            GuiUtil.roundedRect(g, fx + 6, sy, navW - 12, 22, 7, STATUS);
            GuiUtil.roundedRect(g, fx + 13, sy + 8, 6, 6, 3, GREEN);
            g.text(this.font, running + " modules on", fx + 25, sy + 7, 0xFFA9B2C4, false);
            // credits: the cat
            int ky = sy + 28;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, CAT, fx + 10, ky, 0.0F, 0.0F, 24, 24, 128, 128, 128, 128);
            g.text(this.font, net.minecraft.network.chat.Component.literal("RyClient").withStyle(net.minecraft.ChatFormatting.BOLD), fx + 40, ky + 2, TEXT, false);
            g.text(this.font, net.minecraft.network.chat.Component.literal("By Raf and Ym3i ")
                .append(net.minecraft.network.chat.Component.literal("\u2764").withColor(0xFF5577)), fx + 40, ky + 13, MUTED, false);
        }

        // ---- header
        int cx = fx + navW + 16;
        int cw = fx + fw - 16 - cx;
        int hy = fy + 14;
        Cat cat = cats.get(selected);
        String title = searching ? "Search" : cat.name();
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, hy);
        pose.scale(1.5F, 1.5F);
        g.text(this.font, title, 0, 0, TEXT, false);
        pose.popMatrix();

        List<Entry> entries = new ArrayList<>();
        if (searching) {
            String q = this.query.toString().toLowerCase(Locale.ROOT).trim();
            for (int i = 1; i < cats.size(); i++) {
                for (Entry e : cats.get(i).entries()) {
                    String hay = (e.name() + " " + e.desc() + " " + e.keywords() + " " + cats.get(i).name()).toLowerCase(Locale.ROOT);
                    if (hay.contains(q) && entries.stream().noneMatch(x -> x.name().equals(e.name()))) {
                        entries.add(e);
                    }
                }
            }
        } else {
            entries.addAll(cat.entries());
        }
        String sub = searching ? entries.size() + (entries.size() == 1 ? " result" : " results") + " for “" + this.query.toString().trim() + "”" : cat.subtitle();
        if (!searching && cat.master() != null) {
            Tabs.Tab tab = cat.master();
            boolean on = Modules.on(tab);
            int tx = cx + Math.round(this.font.width(title) * 1.5F) + 12;
            String st = on ? "On" : "Off";
            int pw = this.font.width(st) + 14;
            GuiUtil.roundedRect(g, tx, hy, pw, 14, 7, on ? 0x333ECF8E : 0x33FFFFFF);
            GuiUtil.roundedRect(g, tx + 5, hy + 5, 4, 4, 2, on ? GREEN : FAINT);
            g.text(this.font, st, tx + 11, hy + 3, on ? GREEN : MUTED, false);
            tx += pw + 6;
            this.switchAt(g, "master:" + tab.name(), tx, hy + 1, 24, 13, on, null);
            this.ui.hit(tx, hy - 2, 24, 18, () -> Modules.set(tab, !Modules.on(tab)));
            tx += 30;
            String set = "Settings";
            int bw = 12 + 4 + this.font.width(set) + 12;
            boolean hov = this.over(tx, hy - 1, bw, 16);
            GuiUtil.roundedRect(g, tx, hy - 1, bw, 16, 5, hov ? CHIP_HOVER : CHIP);
            Icons.draw(g, "gear", tx + 6, hy + 1, 11, hov ? TEXT : MUTED);
            g.text(this.font, set, tx + 21, hy + 3, hov ? TEXT : 0xFFC3CAD8, false);
            this.ui.hit(tx, hy - 1, bw, 16, () -> Tabs.open(tab, RyClient.macro()));
            if (!on) {
                sub = "Off: everything in " + cat.name() + " is paused.";
            }
        }
        g.text(this.font, sub, cx, hy + 16, MUTED, false);
        int sw = Math.min(180, cw / 2 - 10);
        this.field(g, cx + cw - sw, hy, sw, 20, FIELD, this.query, "Search modules", this.focus == 1, null,
            () -> this.focus = 1, () -> {
                this.query.setLength(0);
                this.scroll = 0;
            });

        // ---- scrolling content
        int top = hy + 32;
        int bottom = fy + fh - 10;
        int contentX = cx;
        int contentW = cw - 8;
        g.enableScissor(contentX - 2, top, contentX + contentW + 2, bottom);
        this.ui.clip(top, bottom);
        int y = top - this.scroll;
        y = this.drawCards(g, entries, contentX, y, contentW, top, bottom, searching);
        this.ui.unclip();
        g.disableScissor();
        int contentH = y + this.scroll - top;
        this.maxScroll = Math.max(0, contentH - (bottom - top));
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
        if (this.maxScroll > 0) {
            int trackH = bottom - top;
            int barH = Math.max(18, trackH * trackH / (trackH + this.maxScroll));
            int barY = top + (trackH - barH) * this.scroll / this.maxScroll;
            GuiUtil.roundedRect(g, contentX + contentW + 4, barY, 3, barH, 1, 0xFF323A50);
        }
        if (this.selectOpen) {
            this.mx = this.realMx;
            this.my = this.realMy;
            g.nextStratum();
            this.drawPopup(g);
        }
        if (this.colourOpen) {
            this.mx = this.realMx;
            this.my = this.realMy;
            g.nextStratum();
            this.drawColours(g);
        }
        if (this.picker != null) {
            g.nextStratum();
            this.picker.draw(g, this.font);
        }
        if (this.welcomeAt != 0L) {
            this.mx = this.realMx;
            this.my = this.realMy;
            g.nextStratum();
            this.drawWelcome(g);
        }
    }

    private static final String[][] WELCOME = {
        {"HOW TO USE", ""},
        {"", "Pick a category on the left, then flip a card's switch to turn that feature on or off."},
        {"", "Settings opens a feature's own page. Start typing anywhere to search every feature."},
        {"", "Visuals and Misc have an On / Off switch at the top that pauses everything in them."},
        {"GUI BUTTONS", ""},
        {"", "Left click to turn up, right click to turn down, middle click for a custom amount."},
        {"", "Click a colour dot to change a colour. Esc or the X closes any window."},
        {"CAUTION", ""},
        {"", "Macros and some features break Hypixel's rules and can get you banned. Use them at your own risk."},
        {"", "Only get RyClient from the official GitHub. Never share your config files or your session."},
    };

    private int welcomeLeft() {
        return (int) Math.max(0L, (WELCOME_LOCK_MS - (System.currentTimeMillis() - this.welcomeAt) + 999L) / 1000L);
    }

    private void closeWelcome() {
        if (this.welcomeLeft() > 0) {
            return;
        }
        this.welcomeAt = 0L;
        RyClient.config().welcomeSeen = true;
        save();
    }

    /** First open ever: what RyClient is and how to get around. Locked for 5 seconds so it actually gets read. */
    private void drawWelcome(GuiGraphicsExtractor g) {
        g.fill(0, 0, this.width, this.height, 0xB0000000);
        this.ui.hit(0, 0, this.width, this.height, () -> {
        });
        int w = Math.min(380, this.width - 40);
        int tw = w - 32;
        List<String> lines = new ArrayList<>();
        int h = 54;
        for (String[] row : WELCOME) {
            if (!row[0].isEmpty()) {
                h += 18;
            } else {
                h += this.wrap(row[1], tw - 10, 4).size() * 10 + 3;
            }
        }
        h += 22 + 34;
        int x = (this.width - w) / 2;
        int y = Math.max(10, (this.height - h) / 2);
        GuiUtil.roundedRect(g, x - 1, y - 1, w + 2, h + 2, 13, 0xFF2A3142);
        GuiUtil.roundedRect(g, x, y, w, h, 12, FRAME);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, CAT, x + 16, y + 14, 0.0F, 0.0F, 24, 24, 128, 128, 128, 128);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + 48, y + 16);
        pose.scale(1.4F, 1.4F);
        g.text(this.font, net.minecraft.network.chat.Component.literal("Welcome to RyClient!").withStyle(net.minecraft.ChatFormatting.BOLD), 0, 0, TEXT, false);
        pose.popMatrix();
        g.text(this.font, "A quick look around before you start.", x + 48, y + 31, MUTED, false);
        int ty = y + 54;
        for (String[] row : WELCOME) {
            if (!row[0].isEmpty()) {
                ty += 6;
                g.text(this.font, row[0], x + 16, ty, row[0].equals("CAUTION") ? 0xFFFF6B6B : Theme.accent(), false);
                ty += 12;
                continue;
            }
            List<String> ws = this.wrap(row[1], tw - 10, 4);
            g.text(this.font, "\u2022", x + 18, ty, MUTED, false);
            for (String l : ws) {
                g.text(this.font, l, x + 26, ty, DESC, false);
                ty += 10;
            }
            ty += 3;
        }
        ty += 6;
        g.text(this.font, net.minecraft.network.chat.Component.literal("If you have any questions, DM ")
            .append(net.minecraft.network.chat.Component.literal("Incelled").withStyle(net.minecraft.ChatFormatting.BOLD))
            .append(" on Discord."), x + 16, ty, TEXT, false);
        int left = this.welcomeLeft();
        String label = left > 0 ? "Read this first... " + left : "Got it, let's go";
        int bw = 140;
        int bx = x + (w - bw) / 2;
        int by = y + h - 30;
        boolean ready = left == 0;
        boolean hov = ready && this.over(bx, by, bw, 20);
        GuiUtil.roundedRect(g, bx, by, bw, 20, 6, ready ? (hov ? 0xFF3ECF8E : 0xFF35B67C) : CHIP);
        g.text(this.font, label, bx + (bw - this.font.width(label)) / 2, by + 6, ready ? 0xFF0E1117 : MUTED, false);
        if (ready) {
            this.ui.hit(bx, by, bw, 20, this::closeWelcome);
        }
    }

    private int realMx;
    private int realMy;

    private void closePopup() {
        this.selectOpen = false;
        this.adding = false;
        this.picker = null;
        this.mobQuery.setLength(0);
        this.focus = 0;
    }

    private void openPicker(String key, int x, int y) {
        int px = Math.max(8, Math.min(x, this.width - com.ryclient.gui.ColorPicker.W - 8));
        int py = Math.max(8, Math.min(y + 18, this.height - com.ryclient.gui.ColorPicker.H - 8));
        this.picker = new com.ryclient.gui.ColorPicker("Box colour + opacity", px, py, () -> MobEsp.argbOf(key), c -> MobEsp.setArgb(key, c));
    }

    private static final int COL_LIST_W = 170;

    /** Opens the Colour(s) window, colouring every picked mob until one is chosen from its list. */
    private void openPickerAll() {
        this.colourOpen = true;
        this.colourScroll = 0;
        this.selectColour(null);
    }

    private void closeColours() {
        this.colourOpen = false;
        this.picker = null;
    }

    private int colourPanelX() {
        return (this.width - (COL_LIST_W + com.ryclient.gui.ColorPicker.W + 30)) / 2;
    }

    private int colourPanelY() {
        return Math.max(8, (this.height - (com.ryclient.gui.ColorPicker.H + 44)) / 2);
    }

    /** Points the wheel at one mob (or all of them when key is null). */
    private void selectColour(String key) {
        this.colourKey = key;
        int px = this.colourPanelX() + 10 + COL_LIST_W + 10;
        int py = this.colourPanelY() + 34;
        List<String> keys = new ArrayList<>(vis().mobEspMobs.keySet());
        if (key == null) {
            this.picker = new com.ryclient.gui.ColorPicker("Every mob", px, py,
                () -> keys.isEmpty() ? 0xFF000000 | MobEsp.COLORS[0] : MobEsp.argbOf(keys.get(0)), c -> {
                    for (String k : vis().mobEspMobs.keySet()) {
                        MobEsp.setArgb(k, c);
                    }
                });
        } else {
            this.picker = new com.ryclient.gui.ColorPicker(this.colourName(key), px, py, () -> MobEsp.argbOf(key), c -> MobEsp.setArgb(key, c));
        }
    }

    private String colourName(String key) {
        if (key.startsWith(MobEsp.CUSTOM)) {
            return this.customLabel(key);
        }
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(key)).map(MobEsp::name).orElse(key);
    }

    /** The Colour(s) window. The wheel itself is the picker, drawn on top of this. */
    private void drawColours(GuiGraphicsExtractor g) {
        g.fill(0, 0, this.width, this.height, 0x99000000);
        this.ui.hit(0, 0, this.width, this.height, this::closeColours);
        int x = this.colourPanelX();
        int y = this.colourPanelY();
        int w = COL_LIST_W + com.ryclient.gui.ColorPicker.W + 30;
        int h = com.ryclient.gui.ColorPicker.H + 44;
        GuiUtil.roundedRect(g, x - 1, y - 1, w + 2, h + 2, 13, 0xFF2A3142);
        GuiUtil.roundedRect(g, x, y, w, h, 12, FRAME);
        this.ui.hit(x, y, w, h, () -> {
        });
        g.text(this.font, net.minecraft.network.chat.Component.literal("Colour(s)").withStyle(net.minecraft.ChatFormatting.BOLD), x + 12, y + 12, TEXT, false);
        g.text(this.font, "Click a mob, then pick its colour", x + 12, y + 23, MUTED, false);
        int cx = x + w - 26;
        boolean overClose = this.over(cx - 5, y + 8, 22, 20);
        if (overClose) {
            GuiUtil.roundedRect(g, cx - 5, y + 8, 22, 20, 6, CHIP_HOVER);
        }
        Icons.draw(g, "close", cx, y + 12, 12, overClose ? TEXT : MUTED);
        this.ui.hit(cx - 5, y + 8, 22, 20, this::closeColours);

        List<String> rows = new ArrayList<>();
        rows.add(null);
        rows.addAll(vis().mobEspMobs.keySet());
        int lx = x + 10;
        int top = y + 36;
        int bottom = y + h - 10;
        int rowH = 22;
        int maxScroll = Math.max(0, rows.size() * rowH - (bottom - top));
        this.colourScroll = Math.max(0, Math.min(this.colourScroll, maxScroll));
        g.enableScissor(lx, top, lx + COL_LIST_W, bottom);
        this.ui.clip(top, bottom);
        int ry = top - this.colourScroll;
        for (String k : rows) {
            if (ry + rowH >= top && ry <= bottom) {
                boolean sel = java.util.Objects.equals(k, this.colourKey);
                boolean hov = this.over(lx, ry, COL_LIST_W, rowH - 2);
                GuiUtil.roundedRect(g, lx, ry, COL_LIST_W, rowH - 2, 6, sel ? Theme.accent() : hov ? CHIP_HOVER : CHIP);
                int tx = lx + 6;
                if (k != null && !k.startsWith(MobEsp.CUSTOM)) {
                    EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(k)).orElse(null);
                    if (t != null) {
                        MobHeads.draw(g, t, tx - 2, ry + 2, 16);
                        tx += 18;
                    }
                }
                String name = k == null ? "All mobs" : this.colourName(k);
                g.text(this.font, this.font.plainSubstrByWidth(name, COL_LIST_W - (tx - lx) - 22), tx, ry + 6, sel ? Theme.onAccent() : TEXT, false);
                if (k != null) {
                    GuiUtil.roundedRect(g, lx + COL_LIST_W - 16, ry + 6, 8, 8, 4, 0xFF000000 | MobEsp.colorOf(k));
                }
                this.ui.hit(lx, ry, COL_LIST_W, rowH - 2, () -> this.selectColour(k));
            }
            ry += rowH;
        }
        this.ui.unclip();
        g.disableScissor();
        if (rows.size() == 1) {
            g.text(this.font, "Pick mobs first", lx + 6, top + rowH + 4, MUTED, false);
        }
    }

    /** "Select mobs": the ESP target list in a window over the menu. Clicking outside closes it. */
    private void drawPopup(GuiGraphicsExtractor g) {
        g.fill(0, 0, this.width, this.height, 0x99000000);
        this.ui.hit(0, 0, this.width, this.height, this::closePopup);
        int pw = Math.min(600, this.width - 60);
        int px = (this.width - pw) / 2;
        int top = 30;
        int ph = this.height - 60;
        GuiUtil.roundedRect(g, px - 1, top - 1, pw + 2, ph + 2, 13, 0xFF2A3142);
        GuiUtil.roundedRect(g, px, top, pw, ph, 12, FRAME);
        this.ui.hit(px, top, pw, ph, () -> {
        });
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(px + 16, top + 14);
        pose.scale(1.3F, 1.3F);
        g.text(this.font, "Select mobs", 0, 0, TEXT, false);
        pose.popMatrix();
        g.text(this.font, "Pick what Mob ESP boxes. Click a colour dot to change its colour and opacity.", px + 16, top + 30, MUTED, false);
        int cx = px + pw - 26;
        boolean overClose = this.over(cx - 5, top + 10, 22, 20);
        if (overClose) {
            GuiUtil.roundedRect(g, cx - 5, top + 10, 22, 20, 6, CHIP_HOVER);
        }
        Icons.draw(g, "close", cx, top + 14, 12, overClose ? TEXT : MUTED);
        this.ui.hit(cx - 5, top + 10, 22, 20, this::closePopup);
        int viewTop = top + 46;
        int viewBottom = top + ph - 10;
        g.enableScissor(px + 4, viewTop, px + pw - 4, viewBottom);
        this.ui.clip(viewTop, viewBottom);
        this.adding = true;
        int end = this.drawTargets(g, px + 10, viewTop - this.popScroll, pw - 20);
        this.ui.unclip();
        g.disableScissor();
        this.popMax = Math.max(0, end + this.popScroll - viewTop - (viewBottom - viewTop));
        this.popScroll = Math.max(0, Math.min(this.popScroll, this.popMax));
    }

    // ------------------------------------------------------------------ module cards

    private int cardHeight(Entry e, int w) {
        int lines = this.wrap(e.desc(), w - 46 - 34, 2).size();
        int h = Math.max(42, 12 + 10 + 2 + lines * 10 + 10);
        if (this.isEsp(e) && this.espOpen) {
            h += 8 + this.optionsHeight(w - 46 - 10);
        }
        return h;
    }

    private boolean isEsp(Entry e) {
        return "Mob ESP".equals(e.name());
    }

    private int drawCards(GuiGraphicsExtractor g, List<Entry> entries, int x, int y, int w, int top, int bottom, boolean searching) {
        if (entries.isEmpty()) {
            GuiUtil.roundedRect(g, x, y, w, 44, 10, CARD);
            String t = searching ? "Nothing matches that search." : "Nothing is running yet. Pick a category and flip a switch.";
            g.text(this.font, t, x + (w - this.font.width(t)) / 2, y + 18, DESC, false);
            return y + 52;
        }
        int cols = w >= 380 ? 2 : 1;
        int gap = 8;
        int cardW = (w - gap * (cols - 1)) / cols;
        for (int i = 0; i < entries.size(); i += cols) {
            int rowH = 0;
            for (int c = 0; c < cols && i + c < entries.size(); c++) {
                rowH = Math.max(rowH, this.cardHeight(entries.get(i + c), cardW));
            }
            for (int c = 0; c < cols && i + c < entries.size(); c++) {
                Entry e = entries.get(i + c);
                int ex = x + c * (cardW + gap);
                int eh = this.cardHeight(e, cardW);
                if (y + eh >= top && y <= bottom) {
                    this.drawCard(g, e, ex, y, cardW, eh);
                }
            }
            y += rowH + gap;
        }
        return y;
    }

    private void drawCard(GuiGraphicsExtractor g, Entry e, int x, int y, int w, int h) {
        boolean esp = this.isEsp(e);
        boolean open = esp && this.espOpen;
        boolean on = e.on() != null && e.on().getAsBoolean();
        boolean hov = this.over(x, y, w, h) && this.my >= 0;
        GuiUtil.roundedRect(g, x, y, w, h, 10, open ? CARD_OPEN : (hov && e.open() != null ? CARD_HOVER : CARD));
        // icon tile
        GuiUtil.roundedRect(g, x + 10, y + 10, 24, 24, 7, on ? Theme.accent() : CHIP);
        Icons.draw(g, e.icon(), x + 15, y + 15, 14, on ? Theme.onAccent() : DESC);
        // text
        int tx = x + 44;
        int tw = w - 44 - 44;
        String name = e.name();
        g.text(this.font, this.font.plainSubstrByWidth(name, tw), tx, y + 11, TEXT, false);
        if (esp) {
            Icons.draw(g, open ? "chevronUp" : "chevronDown", tx + this.font.width(name) + 3, y + 11, 8, FAINT);
        } else if (e.open() != null && e.on() == null) {
            Icons.draw(g, "chevronRight", x + w - 18, y + 11, 9, FAINT);
        }
        int ly = y + 23;
        for (String line : this.wrap(e.desc(), tw, 2)) {
            g.text(this.font, line, tx, ly, DESC, false);
            ly += 10;
        }
        if (e.open() != null) {
            this.ui.hit(x, y, w, 44, e.open());
        } else if (e.flip() != null) {
            this.ui.hit(x, y, w, 44, e.flip());
        }
        if (e.on() != null) {
            this.switchAt(g, name, x + w - 36, y + 15, 24, 13, on, e.flip());
            this.ui.hit(x + w - 42, y + 8, 38, 28, e.flip());
        }
        if (open) {
            this.drawOptions(g, x + 44, y + h - 8 - this.optionsHeight(w - 46 - 10), w - 46 - 10);
        }
    }

    // ------------------------------------------------------------------ Mob ESP options

    private List<String[]> options() {
        MacroConfig.VisualsCfg v = vis();
        int n = vis().mobEspMobs.size();
        return List.of(
            new String[]{"Select mobs" + (n > 0 ? " (" + n + ")" : ""), "select"},
            new String[]{"Colour(s)", "colour"},
            new String[]{"Through walls", v.mobEspThroughWalls ? "1" : "0"},
            new String[]{"Tracers", v.mobEspTracers ? "1" : "0"},
            new String[]{"Names", v.mobEspLabels ? "1" : "0"},
            new String[]{"Fill", v.mobEspFill ? "1" : "0"},
            new String[]{"Skip invisible", v.mobEspHideInvisible ? "1" : "0"},
            new String[]{"Range " + v.mobEspRange + "m", "range"},
            new String[]{"Fill " + Math.round(v.mobEspFillAlpha * 100 / 255.0F) + "%", "fillA"},
            new String[]{"Line " + (v.mobEspLineWidth == (int) v.mobEspLineWidth ? String.valueOf((int) v.mobEspLineWidth) : String.valueOf(v.mobEspLineWidth)) + "px", "line"}
        );
    }

    private void flipOption(String key) {
        MacroConfig.VisualsCfg v = vis();
        switch (key) {
            case "Through walls" -> v.mobEspThroughWalls = !v.mobEspThroughWalls;
            case "Tracers" -> v.mobEspTracers = !v.mobEspTracers;
            case "Names" -> v.mobEspLabels = !v.mobEspLabels;
            case "Fill" -> v.mobEspFill = !v.mobEspFill;
            case "Skip invisible" -> v.mobEspHideInvisible = !v.mobEspHideInvisible;
            case "select" -> {
                this.selectOpen = true;
                this.adding = true;
                this.popScroll = 0;
                this.mobQuery.setLength(0);
                this.focus = 2;
                return;
            }
            case "colour" -> {
                this.openPickerAll();
                return;
            }
            case "fillA", "line", "range" -> {
                if (this.lastButton == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE) {
                    this.numKey = key;
                    this.numBuf.setLength(0);
                    this.focus = 3;
                    return;
                }
                int dir = this.lastButton == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1;
                switch (key) {
                    case "fillA" -> v.mobEspFillAlpha = Math.round(step(new float[]{0, 26, 51, 64, 102, 153, 204}, v.mobEspFillAlpha, dir));
                    case "line" -> v.mobEspLineWidth = step(new float[]{1.0F, 1.5F, 2.0F, 3.0F, 4.0F}, v.mobEspLineWidth, dir);
                    default -> {
                        float[] r = new float[RANGES.length];
                        for (int i = 0; i < r.length; i++) {
                            r[i] = RANGES[i];
                        }
                        v.mobEspRange = Math.round(step(r, v.mobEspRange, dir));
                    }
                }
            }
        }
        save();
    }

    /** The next (dir 1) or previous (dir -1) step after {@code cur}, wrapping round; works for custom values between steps. */
    private static float step(float[] steps, float cur, int dir) {
        if (dir > 0) {
            for (float f : steps) {
                if (f > cur + 0.001F) {
                    return f;
                }
            }
            return steps[0];
        }
        for (int i = steps.length - 1; i >= 0; i--) {
            if (steps[i] < cur - 0.001F) {
                return steps[i];
            }
        }
        return steps[steps.length - 1];
    }

    /** Applies a typed (middle-click) value, clamped to a sane range. */
    private void commitNumber() {
        String key = this.numKey;
        this.numKey = null;
        this.focus = 0;
        float val;
        try {
            val = Float.parseFloat(this.numBuf.toString().trim());
        } catch (NumberFormatException ex) {
            return;
        }
        MacroConfig.VisualsCfg v = vis();
        switch (key) {
            case "fillA" -> v.mobEspFillAlpha = Math.round(Math.max(0, Math.min(100, val)) * 255 / 100.0F);
            case "line" -> v.mobEspLineWidth = Math.max(0.5F, Math.min(10.0F, val));
            case "range" -> v.mobEspRange = Math.round(Math.max(4, Math.min(512, val)));
            default -> {
            }
        }
        save();
    }

    private int optionsHeight(int w) {
        int x = 0;
        int rows = 1;
        for (String[] o : this.options()) {
            int bw = this.font.width(o[0]) + 14;
            if (x + bw > w && x > 0) {
                rows++;
                x = 0;
            }
            x += bw + 4;
        }
        return rows * 20 - 4;
    }

    private void drawOptions(GuiGraphicsExtractor g, int x, int y, int w) {
        int ox = 0;
        int oy = 0;
        for (String[] o : this.options()) {
            int bw = this.font.width(o[0]) + 14;
            if (ox + bw > w && ox > 0) {
                ox = 0;
                oy += 20;
            }
            int bx = x + ox;
            int by = y + oy;
            boolean button = "select".equals(o[1]);
            boolean active = "1".equals(o[1]);
            boolean hov = this.over(bx, by, bw, 16);
            int bg = button ? (hov ? 0xFF3ECF8E : 0xFF35B67C) : active ? Theme.accent() : (hov ? CHIP_HOVER : CHIP);
            GuiUtil.roundedRect(g, bx, by, bw, 16, 5, bg);
            g.text(this.font, o[0], bx + 7, by + 4, button ? 0xFF0E1117 : active ? Theme.onAccent() : 0xFFC3CAD8, false);
            String key = "0".equals(o[1]) || "1".equals(o[1]) ? o[0] : o[1];
            if (this.focus == 3 && key.equals(this.numKey)) {
                // typing a custom value: the button becomes a little number field
                String unit = key.equals("fillA") ? "%" : key.equals("line") ? "px" : "m";
                String txt = this.numBuf + unit;
                GuiUtil.roundedRect(g, bx, by, bw, 16, 5, FIELD_FOCUS);
                g.text(this.font, txt, bx + 7, by + 4, TEXT, false);
                if (System.currentTimeMillis() / 500L % 2L == 0L) {
                    int cx2 = bx + 7 + this.font.width(this.numBuf.toString());
                    g.fill(cx2, by + 3, cx2 + 1, by + 13, TEXT);
                }
            }
            this.ui.hit(bx, by, bw, 16, () -> this.flipOption(key));
            ox += bw + 4;
        }
    }

    // ------------------------------------------------------------------ ESP targets

    private List<EntityType<?>> picked() {
        List<EntityType<?>> out = new ArrayList<>();
        for (String id : vis().mobEspMobs.keySet()) {
            Identifier key = Identifier.tryParse(id);
            if (key != null) {
                BuiltInRegistries.ENTITY_TYPE.getOptional(key).ifPresent(out::add);
            }
        }
        return out;
    }

    private List<EntityType<?>> addable() {
        String q = this.mobQuery.toString().toLowerCase(Locale.ROOT).trim();
        List<EntityType<?>> out = new ArrayList<>();
        for (EntityType<?> t : MobEsp.mobTypes()) {
            if (!MobEsp.picked(t) && (q.isEmpty() || MobEsp.name(t).toLowerCase(Locale.ROOT).contains(q))) {
                out.add(t);
            }
        }
        return out;
    }

    private int chipW(EntityType<?> t, boolean heads) {
        return (heads ? 22 : 8) + this.font.width(MobEsp.name(t)) + 6 + 16 + 14;
    }

    private String customLabel(String key) {
        return "\u201C" + MobEsp.customText(key) + "\u201D";
    }

    private int customW(String key, boolean heads) {
        return (heads ? 22 : 8) + this.font.width(this.customLabel(key)) + 6 + 16 + 14;
    }

    /** The "?" head used for custom (by name) targets. */
    private void questionHead(GuiGraphicsExtractor g, int x, int y, int size) {
        GuiUtil.roundedRect(g, x, y, size, size, 3, 0xFF6B4F2E);
        GuiUtil.roundedRect(g, x + 1, y + 1, size - 2, size - 2, 2, 0xFF8A6A3F);
        g.text(this.font, "?", x + (size - this.font.width("?")) / 2 + 1, y + (size - 8) / 2 + 1, 0xFFFFE9A8, true);
    }

    private int drawTargets(GuiGraphicsExtractor g, int x, int y, int w) {
        MacroConfig.VisualsCfg v = vis();
        boolean heads = v.mobEspHeads;
        List<EntityType<?>> picked = this.picked();
        List<EntityType<?>> addable = this.adding ? this.addable() : List.of();
        int left = 0;
        for (EntityType<?> t : MobEsp.mobTypes()) {
            if (!MobEsp.picked(t)) {
                left++;
            }
        }

        // measure
        int inner = w - 24;
        int chipRows = 1;
        int px = 0;
        List<String> customs = MobEsp.customs();
        List<Integer> widths = new ArrayList<>();
        for (String k : customs) {
            widths.add(this.customW(k, heads));
        }
        for (EntityType<?> t : picked) {
            widths.add(this.chipW(t, heads));
        }
        for (int cw2 : widths) {
            if (px + cw2 > inner && px > 0) {
                chipRows++;
                px = 0;
            }
            px += cw2 + 4;
        }
        int cols = Math.max(2, inner / 120);
        int tileW = (inner - 4 * (cols - 1)) / cols;
        int tiles = addable.size() + 1; // the Custom tile comes first
        int tileRows = (tiles + cols - 1) / cols;
        int h = 12 + 16 + 10 + chipRows * 24 - 4 + 12;
        if (this.adding) {
            h += 6 + 20 + 8 + Math.max(1, tileRows) * 26 - 4 + 2;
        }
        GuiUtil.roundedRect(g, x, y, w, h, 10, CARD);

        // header row
        int hy = y + 12;
        g.text(this.font, "ESP targets", x + 12, hy + 4, TEXT, false);
        this.pill(g, String.valueOf(picked.size()), x + 18 + this.font.width("ESP targets"), hy + 3, CHIP, 0xFFA9B2C4);
        String addLabel = this.adding ? "Done" : "+ Add mob";
        int aw = this.font.width(addLabel) + 16;
        int ax = x + w - 12 - aw;
        GuiUtil.roundedRect(g, ax, hy, aw, 16, 5, this.adding ? (this.over(ax, hy, aw, 16) ? CHIP_HOVER : CHIP) : Theme.accent());
        g.text(this.font, addLabel, ax + 8, hy + 4, this.adding ? 0xFFC3CAD8 : Theme.onAccent(), false);
        this.ui.hit(ax, hy, aw, 16, () -> {
            if (this.selectOpen) {
                this.closePopup();
                return;
            }
            this.adding = !this.adding;
            this.mobQuery.setLength(0);
            this.focus = this.adding ? 2 : 0;
        });
        String hl = "Head icons";
        int hw = 26 + this.font.width(hl) + 12;
        int hx = ax - 6 - hw;
        GuiUtil.roundedRect(g, hx, hy, hw, 16, 5, this.over(hx, hy, hw, 16) ? CHIP_HOVER : CHIP);
        this.switchAt(g, "heads", hx + 6, hy + 3, 18, 10, heads, null);
        g.text(this.font, hl, hx + 28, hy + 4, 0xFFC3CAD8, false);
        this.ui.hit(hx, hy, hw, 16, () -> {
            v.mobEspHeads = !v.mobEspHeads;
            save();
        });

        // picked chips
        int cy = hy + 26;
        int cx = x + 12;
        if (picked.isEmpty() && customs.isEmpty()) {
            g.text(this.font, "No mobs picked yet. Add one to start highlighting.", cx, cy + 6, MUTED, false);
        }
        for (String k : customs) {
            int cw2 = this.customW(k, heads);
            if (cx + cw2 > x + 12 + inner && cx > x + 12) {
                cx = x + 12;
                cy += 24;
            }
            boolean hov = this.over(cx, cy, cw2, 20);
            GuiUtil.roundedRect(g, cx, cy, cw2, 20, 6, hov ? CHIP_HOVER : CHIP);
            int ix = cx + 6;
            if (heads) {
                this.questionHead(g, ix - 2, cy + 2, 16);
                ix += 18;
            }
            String label = this.customLabel(k);
            g.text(this.font, label, ix, cy + 6, TEXT, false);
            int dx = ix + this.font.width(label) + 6;
            GuiUtil.roundedRect(g, dx + 4, cy + 6, 8, 8, 4, 0xFF000000 | MobEsp.colorOf(k));
            int pdx = dx;
            int pcy = cy;
            this.ui.hit(dx, cy, 16, 20, () -> this.openPicker(k, pdx, pcy));
            int xx = dx + 18;
            Icons.draw(g, "close", xx - 1, cy + 6, 8, this.over(xx - 3, cy, 12, 20) ? TEXT : FAINT);
            this.ui.hit(xx - 3, cy, 12, 20, () -> MobEsp.removeKey(k));
            cx += cw2 + 4;
        }
        for (EntityType<?> t : picked) {
            int cw2 = this.chipW(t, heads);
            if (cx + cw2 > x + 12 + inner && cx > x + 12) {
                cx = x + 12;
                cy += 24;
            }
            boolean hov = this.over(cx, cy, cw2, 20);
            GuiUtil.roundedRect(g, cx, cy, cw2, 20, 6, hov ? CHIP_HOVER : CHIP);
            int ix = cx + 6;
            if (heads) {
                MobHeads.draw(g, t, ix - 2, cy + 2, 16);
                ix += 18;
            }
            g.text(this.font, MobEsp.name(t), ix, cy + 6, TEXT, false);
            int dx = ix + this.font.width(MobEsp.name(t)) + 6;
            int color = 0xFF000000 | MobEsp.color(t);
            GuiUtil.roundedRect(g, dx + 4, cy + 6, 8, 8, 4, color);
            int pdx = dx;
            int pcy = cy;
            this.ui.hit(dx, cy, 16, 20, () -> this.openPicker(MobEsp.id(t), pdx, pcy));
            int xx = dx + 18;
            Icons.draw(g, "close", xx - 1, cy + 6, 8, this.over(xx - 3, cy, 12, 20) ? TEXT : FAINT);
            this.ui.hit(xx - 3, cy, 12, 20, () -> MobEsp.toggle(t));
            cx += cw2 + 4;
        }
        int after = y + 12 + 16 + 10 + chipRows * 24 - 4;

        // add panel: search + grid of faces
        if (this.adding) {
            int ay = after + 6;
            this.field(g, x + 12, ay, inner, 20, FIELD_DARK, this.mobQuery, "Search mobs, e.g. zombie", this.focus == 2,
                addable.size() + " of " + left, () -> this.focus = 2, () -> this.mobQuery.setLength(0));
            int gy = ay + 28;
            // Custom tile: boxes mobs by name (SkyBlock names), using what is typed in the search box
            {
                String q = this.mobQuery.toString().trim();
                boolean hov = this.over(x + 12, gy, tileW, 22);
                GuiUtil.roundedRect(g, x + 12, gy, tileW, 22, 6, hov ? CHIP_HOVER : CHIP);
                this.questionHead(g, x + 16, gy + 3, 16);
                String label = q.isEmpty() ? "Custom: type the exact mob name" : "Custom \u201C" + q + "\u201D";
                g.text(this.font, this.font.plainSubstrByWidth(label, tileW - 36), x + 37, gy + 7, hov ? TEXT : 0xFFC3CAD8, false);
                Icons.draw(g, "plus", x + 12 + tileW - 13, gy + 6, 9, FAINT);
                this.ui.hit(x + 12, gy, tileW, 22, () -> {
                    if (MobEsp.addCustom(this.mobQuery.toString())) {
                        this.mobQuery.setLength(0);
                    }
                    this.focus = 2;
                });
            }
            for (int i = 0; i < addable.size(); i++) {
                EntityType<?> t = addable.get(i);
                int slot = i + 1;
                int tx = x + 12 + (slot % cols) * (tileW + 4);
                int ty = gy + (slot / cols) * 26;
                boolean hov = this.over(tx, ty, tileW, 22);
                GuiUtil.roundedRect(g, tx, ty, tileW, 22, 6, hov ? CHIP_HOVER : CHIP);
                MobHeads.draw(g, t, tx + 4, ty + 3, 16);
                g.text(this.font, this.font.plainSubstrByWidth(MobEsp.name(t), tileW - 36), tx + 25, ty + 7, hov ? TEXT : 0xFFC3CAD8, false);
                Icons.draw(g, "plus", tx + tileW - 13, ty + 6, 9, FAINT);
                this.ui.hit(tx, ty, tileW, 22, () -> MobEsp.toggle(t));
            }
        }
        return y + h + 8;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (this.colourOpen) {
            this.colourScroll = Math.max(0, this.colourScroll - (int) Math.signum(sy) * 22);
            return true;
        }
        if (this.selectOpen) {
            this.popScroll = Math.max(0, Math.min(this.popMax, this.popScroll - (int) Math.signum(sy) * 26));
            return true;
        }
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int) Math.signum(sy) * 26));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        this.lastButton = e.button();
        if (this.welcomeAt != 0L) {
            this.ui.click(e.x(), e.y());
            return true;
        }
        if (this.focus == 3) {
            this.numKey = null;
        }
        if (this.colourOpen) {
            // the wheel first, then the window's list / close button / outside
            if (this.picker == null || !this.picker.press(e.x(), e.y())) {
                this.ui.click(e.x(), e.y());
            }
            return true;
        }
        if (this.picker != null) {
            if (!this.picker.press(e.x(), e.y())) {
                this.picker = null;
            }
            return true;
        }
        int before = this.focus;
        this.focus = 0;
        if (this.ui.click(e.x(), e.y())) {
            return true;
        }
        return before != 0 || super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.dragTo(e.x(), e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.release();
            return true;
        }
        return super.mouseReleased(e);
    }

    private StringBuilder typing() {
        return this.focus == 3 ? this.numBuf : this.focus == 2 ? this.mobQuery : (this.focus == 1 ? this.query : null);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (this.welcomeAt != 0L) {
            return true;
        }
        if (this.focus == 3) {
            String c = e.codepointAsString();
            if (c.matches("[0-9.]") && this.numBuf.length() < 6) {
                this.numBuf.append(c);
            }
            return true;
        }
        if (this.focus == 0) {
            // typing anywhere searches: mobs while the add panel is open, modules otherwise
            this.focus = this.adding ? 2 : 1;
        }
        this.typing().append(e.codepointAsString());
        this.scroll = this.focus == 1 ? 0 : this.scroll;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (this.welcomeAt != 0L) {
            // locked for 5 seconds; after that Esc / Enter close the welcome (not the menu)
            int k = e.key();
            if (k == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || k == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
                this.closeWelcome();
            }
            return true;
        }
        StringBuilder t = this.typing();
        if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            if (this.colourOpen) {
                this.closeColours();
                return true;
            }
            if (this.picker != null) {
                this.picker = null;
                return true;
            }
            if (this.selectOpen && (t == null || t.isEmpty())) {
                this.closePopup();
                return true;
            }
        }
        if (t != null) {
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE) {
                if (!t.isEmpty()) {
                    t.setLength(t.length() - 1);
                }
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
                if (!t.isEmpty()) {
                    t.setLength(0);
                } else {
                    this.focus = 0;
                }
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN && this.focus == 3) {
                this.commitNumber();
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && this.focus == 3) {
                this.numKey = null;
                this.focus = 0;
                return true;
            }
            if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
                // Enter in the mob search adds what is typed as a custom (by name) target
                if (this.focus == 2 && MobEsp.addCustom(t.toString())) {
                    t.setLength(0);
                    return true;
                }
                this.focus = 0;
                return true;
            }
        } else if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && this.adding) {
            this.adding = false;
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        save();
        Minecraft.getInstance().gui.setScreen(null);
    }
}
