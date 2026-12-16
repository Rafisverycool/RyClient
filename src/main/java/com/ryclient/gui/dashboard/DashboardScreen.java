package com.ryclient.gui.dashboard;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.GuiFont;
import com.ryclient.gui.GuiScale;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Theme;
import com.ryclient.gui.Ui;
import com.ryclient.gui.render.Icons;
import com.ryclient.gui.skills.SkillsScreen;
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
 * RyClient's main menu: categories down the left with the cat credit at the bottom, a search bar and close button on
 * top, then a pixel-art banner for the category (with its On / Off switch when the category is one module), its
 * settings as one grouped list (each row opens its page, switchable ones carry a switch) and a few quick switches
 * underneath. Mob ESP's options unroll under its row; its targets and colours open in windows over the menu.
 */
public class DashboardScreen extends Screen {
    // palette (no outlines: depth comes from background shades, plus hairline dividers inside lists)
    private static int DIM;
    private static int FRAME;
    private static int NAV;
    private static int RULE;
    private static int NAV_SEL;
    private static int BANNER;
    private static int CARD;
    private static final int ROW_HOVER = 0x10FFFFFF;
    private static int TILE;
    private static int CARD_HOVER;
    private static int CHIP;
    private static int CHIP_HOVER;
    private static int FIELD;
    private static int FIELD_DARK;
    private static int FIELD_FOCUS;
    private static final int TEXT = 0xFFE9ECF2;
    private static final int NAV_TEXT = 0xFFC9CFDC;
    private static final int DESC = 0xFFA2ABBD;
    private static final int MUTED = 0xFF8A94A8;
    private static final int FAINT = 0xFF7D879C;
    private static int TRACK_OFF;
    private static final int HEART = 0xFFF0607A;


    private static final int GREEN = 0xFF3ECF8E;
    private static final net.minecraft.resources.Identifier CAT = net.minecraft.resources.Identifier.fromNamespaceAndPath("ryclient", "textures/gui/cat.png");
    /** Re-reads the theme colours (a theme can change while the menu is open). */
    private static void palette() {
        DIM = Theme.backdrop();
        FRAME = Theme.frame();
        NAV = Theme.nav();
        RULE = Theme.rule();
        NAV_SEL = Theme.navSel();
        BANNER = Theme.banner();
        CARD = Theme.card();
        TILE = Theme.tile();
        CARD_HOVER = Theme.surf(0.22F);
        CHIP = Theme.chip();
        CHIP_HOVER = Theme.chipHover();
        FIELD = Theme.field();
        FIELD_DARK = Theme.well();
        FIELD_FOCUS = Theme.surf(0.25F);
        TRACK_OFF = Theme.track();
    }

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
    /** The scrolling area, for panels that clip their own opening animation inside it. */
    private int viewTop;
    private int viewBottom;
    /** How far the Mob ESP options are open (0..1), set once per frame. */
    private float espT;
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

    /** A one-line switch under "Quick controls". */
    private record Quick(String name, BooleanSupplier on, Runnable flip) {
    }

    /**
     * A sidebar category. {@code master} is the module the whole category belongs to: its switch sits in the banner.
     * {@code quick} are the one-line switches listed under the settings.
     */
    private record Cat(String name, String icon, String subtitle, List<Entry> entries, Tabs.Tab master, List<Quick> quick) {
        Cat(String name, String icon, String subtitle, List<Entry> entries) {
            this(name, icon, subtitle, entries, null, List.of());
        }

        Cat(String name, String icon, String subtitle, List<Entry> entries, Tabs.Tab master) {
            this(name, icon, subtitle, entries, master, List.of());
        }

        Cat(String name, String icon, String subtitle, List<Entry> entries, List<Quick> quick) {
            this(name, icon, subtitle, entries, null, quick);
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

    /** A row that opens one section of a skills page (kind as in {@link SkillsScreen#at}). */
    private static final String[] GROUPS={"Fishing","Rotations","Mining","Foraging","Failsafes","Hunting","Auto Catch","Combat"};
    private static final String[] GROUP_ICONS={"fish","rotate","pick","tree","shield","target","scan","sword"};
    private static boolean matches(String text,String[] terms) {
        for(String word:terms)if(!text.contains(word))return false;
        return true;
    }

    private static Entry section(String name, String desc, String icon, int kind, int section, Tabs.Tab sw, String keywords) {
        boolean can = sw != null && Modules.switchable(sw);
        return new Entry(name, desc, icon,
            can ? () -> Modules.on(sw) : null,
            can ? () -> Modules.set(sw, !Modules.on(sw)) : null,
            () -> {
                if (sw != null) {
                    Tabs.setCurrent(sw);
                }
                Minecraft.getInstance().gui.setScreen(SkillsScreen.at(kind, section));
            }, keywords);
    }

    private static Entry feature(String name, String desc, String icon, BooleanSupplier on, Runnable flip, Runnable open, String keywords) {
        return new Entry(name, desc, icon, on, () -> {
            flip.run();
            save();
        }, open, keywords);
    }

    private static Quick quick(String name, BooleanSupplier on, Runnable flip) {
        return new Quick(name, on, () -> {
            flip.run();
            ModConfig.get().save();
        });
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
                () -> this.minecraft.gui.setScreen(new ItemChangerScreen(this)), "item look model swap hand"),
            feature("OPSEC mode", "Silences everything: no RyClient chat, no log files, no trackers on screen.", "shield",
                () -> v.opsec, () -> v.opsec = !v.opsec, null, "opsec stealth hide quiet silent chat logs trackers streamer"),
            feature("Profit tracker", "Coins/h from your purse plus trees/h, crops/h, blocks/h, shards/h on the HUD.", "chart",
                () -> v.rateTracker, () -> v.rateTracker = !v.rateTracker, null, "profit tracker rates trees per hour coins crops blocks shards hud"),
            feature("Chat messages", "RyClient's status and debug messages in chat.", "chat",
                () -> v.chatMessages, () -> v.chatMessages = !v.chatMessages, null, "chat messages debug logs spam"),
            feature("Debug log files", "Writes what macros do to ryclient/logs (for bug reports).", "folder",
                () -> v.fileLogs, () -> v.fileLogs = !v.fileLogs, null, "debug logs files log"),
            feature("Freecam", "Fly the camera around while your player stays put (/h freecam). Click to set its key, Esc for none.", "eye",
                com.ryclient.visuals.Freecam::on, () -> com.ryclient.visuals.Freecam.toggle(this.minecraft),
                () -> this.listenKey(com.ryclient.RyClient.freecamBind, "Freecam"), "freecam free camera spectate fly key bind"),
            feature("Picture-in-picture", "Small always-on-top window to watch a macro (/h pip). Click to set its key, Esc for none.", "layers",
                com.ryclient.visuals.Pip::on, () -> com.ryclient.visuals.Pip.toggle(this.minecraft),
                () -> this.listenKey(com.ryclient.RyClient.pipBind, "Picture-in-picture"), "pip picture in picture window small always on top key bind")
        );
        ModConfig mc = ModConfig.get();
        // one Mining entry opens the whole page (custom blocks, nuker, QoL... are folds on it, and still searchable)
        List<Entry> mining = List.of(
            section("Mining", "Mining mode, blocks, nuker, movement and QoL.", "pick", 2, 0, Tabs.Tab.MINING, "mining miner mithril mode hotkey stats excavator fossil glacite blocks nuker qol")
        );
        List<Quick> miningQuick = mc == null ? List.of() : List.of(
            quick("Walk to next vein", () -> mc.mining.walk, () -> mc.mining.walk = !mc.mining.walk),
            quick("Move while nuking", () -> mc.mining.nukeMove, () -> mc.mining.nukeMove = !mc.mining.nukeMove)
        );
        List<Quick> combatQuick = mc == null ? List.of() : List.of(
            quick("Walk to mobs", () -> mc.fight.walk, () -> mc.fight.walk = !mc.fight.walk),
            quick("Hostile mobs only", () -> mc.fight.hostileOnly, () -> mc.fight.hostileOnly = !mc.fight.hostileOnly)
        );
        List<Quick> skillsQuick = mc == null ? List.of() : List.of(
            quick("Foraging: walk to more trees while nuking", () -> mc.forage.nukeMove, () -> mc.forage.nukeMove = !mc.forage.nukeMove),
            quick("Hunting: always crouched", () -> mc.hunt.alwaysCrouched, () -> mc.hunt.alwaysCrouched = !mc.hunt.alwaysCrouched)
        );
        // Skills: Mining, Fishing, Foraging, Hunting
        List<Entry> skillEntries = new ArrayList<>(mining);
        skillEntries.add(page(Tabs.Tab.FISHING));
        skillEntries.add(page(Tabs.Tab.FORAGING));
        skillEntries.add(page(Tabs.Tab.FARMING));
        skillEntries.add(page(Tabs.Tab.HUNTING));
        List<Quick> skillQuicks = new ArrayList<>(miningQuick);
        skillQuicks.addAll(skillsQuick);
        List<Cat> cats = new ArrayList<>();
        List<Cat> rest = List.of(
            new Cat("Combat", "sword", "Mobs, dungeons and fighting", List.of(page(Tabs.Tab.COMBAT), page(Tabs.Tab.DUNGEONS)), combatQuick),
            new Cat("Skills", "tree", "Mining, fishing, foraging, farming and hunting", skillEntries, skillQuicks),
            new Cat("Visuals", "eye", "How the game looks", visuals, Tabs.Tab.VISUALS),
            new Cat("Bazaar", "coin", "Money makers and flips", List.of(page(Tabs.Tab.ALTAR), page(Tabs.Tab.CRAFT),
                feature("Book combiner", "Open an anvil (or /h books): merges matching enchanted books.", "box",
                    () -> ModConfig.get().books.auto, () -> { ModConfig.get().books.auto = !ModConfig.get().books.auto; ModConfig.get().save(); },
                    () -> com.ryclient.bazaar.BookCombiner.start(this.minecraft), "book combine combiner anvil enchanted books merge"),
                page(Tabs.Tab.BAZAAR_UNLOCKER), page(Tabs.Tab.STATS))),
            new Cat("Tools", "wrench", "Keys, recordings and schedules", List.of(page(Tabs.Tab.KEYS), page(Tabs.Tab.RECORDER), page(Tabs.Tab.SCHEDULER), page(Tabs.Tab.NPCS))),
            new Cat("Misc", "spark", "Small extras", List.of(discord(),
                feature("Quest runner", "Reads your objective and does it (/h quest run). Settings: weapon / tool slots, respawning. Key button: on/off key.", "scan",
                    null, null, () -> this.bindingInt = true, "quest runner objective auto complete talk npc key bind"),
                feature("Auto sell", "Full inventory during a macro: sells to the Bazaar and /trade. No cookie: the Builder in the Hub (/h autosell).", "chart",
                () -> v.autoSell, () -> v.autoSell = !v.autoSell, null, "auto sell bazaar trade npc builder full inventory cookie"),
                feature("Storage Search", "Search box on ender chest and backpack menus; matches light up (Ctrl+F).", "search",
                    () -> RyClient.config().misc.storageSearch, () -> RyClient.config().misc.storageSearch = !RyClient.config().misc.storageSearch,
                    () -> Tabs.open(Tabs.Tab.MISC, RyClient.macro()), "storage search ender chest backpack find ctrl f"),
                feature("Carnival shootout", "Hold the dart gun: shoots diamond zombies, lamps, then the rest.", "target",
                    () -> ModConfig.get().carnival.on, () -> { ModConfig.get().carnival.on = !ModConfig.get().carnival.on; ModConfig.get().save(); },
                    null, "carnival cowboy shootout dart tokens"),
                page(Tabs.Tab.RIFT)), Tabs.Tab.MISC),
            new Cat("Settings", "gear", "Rotations, failsafes and the GUI", List.of(page(Tabs.Tab.SETTINGS), page(Tabs.Tab.ROTATIONS), page(Tabs.Tab.FAILSAFES)))
        );
        // "Modules": every module page with its switch, in sidebar order
        List<Entry> all = new ArrayList<>();
        for (Tabs.Tab t : new Tabs.Tab[]{Tabs.Tab.COMBAT, Tabs.Tab.DUNGEONS, Tabs.Tab.MINING, Tabs.Tab.FISHING, Tabs.Tab.FORAGING, Tabs.Tab.FARMING,
            Tabs.Tab.HUNTING, Tabs.Tab.VISUALS, Tabs.Tab.ALTAR, Tabs.Tab.CRAFT, Tabs.Tab.BAZAAR_UNLOCKER, Tabs.Tab.STATS, Tabs.Tab.KEYS,
            Tabs.Tab.RECORDER, Tabs.Tab.SCHEDULER, Tabs.Tab.NPCS, Tabs.Tab.MISC, Tabs.Tab.RIFT}) {
            all.add(page(t));
        }
        cats.add(new Cat("Modules", "home", "Every module and its switch", all));
        cats.addAll(rest);
        return cats;
    }

    // ------------------------------------------------------------------ small drawing helpers

    private boolean over(int x, int y, int w, int h) {
        return Ui.in(this.mx, this.my, x, y, w, h);
    }

    /** The light accent the icons are drawn in. */
    private static int iconColor() {
        return Ui.blend(Theme.accent(), 0xFFFFFFFF, 0.35F);
    }

    private void switchAt(GuiGraphicsExtractor g, String id, int x, int y, int w, int h, boolean on, Runnable flip) {
        float t = this.ui.tween("sw:" + id, on, 180);
        GuiUtil.roundedRect(g, x, y, w, h, h / 2, Ui.blend(TRACK_OFF, Theme.accent(), t));
        int k = h - 4;
        // the knob glides to the screen pixel, not in whole GUI-pixel steps
        GuiUtil.roundedRectF(g, x + 2 + (w - k - 4) * t, y + 2, k, k, k / 2.0F, 0xFFFFFFFF);
    }

    /** {@code color} with its alpha scaled by {@code a} (0..1). */
    private static int alpha(int color, float a) {
        return Math.round((color >>> 24) * Math.max(0.0F, Math.min(1.0F, a))) << 24 | color & 0xFFFFFF;
    }

    /** A vertical line one screen pixel wide. */
    private static void vline(GuiGraphicsExtractor g, int x, int y0, int y1, int color) {
        double s = GuiScale.devicePerUnit();
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.scale((float) (1.0 / s), (float) (1.0 / s));
        int px = (int) Math.round(x * s);
        g.fill(px, (int) Math.round(y0 * s), px + 1, (int) Math.round(y1 * s), color);
        pose.popMatrix();
    }

    /** Text drawn bigger, its scale snapped so one font pixel covers whole screen pixels (no smeared glyphs). */
    private void scaled(GuiGraphicsExtractor g, Component text, int x, int y, float s, int color) {
        double gs = GuiScale.devicePerUnit();
        s = (float) (Math.max(1L, Math.round(s * gs)) / gs);
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.text(this.font, text, 0, 0, color, false);
        pose.popMatrix();
    }

    private static Component bold(String s) {
        return Component.literal(s).withStyle(net.minecraft.ChatFormatting.BOLD);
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
        int avail = Math.max(0, w - 21 - 8 - rightW - (text.isEmpty() ? 0 : 12)); // 0 while it's still just the icon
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

    // ---- RyClient menu size (see GuiScale): lay out on the scaled virtual screen
    @Override
    public void resize(int w, int h) {
        super.resize(GuiScale.layoutW(w), GuiScale.layoutH(h));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        palette();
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
        if (!GuiScale.backdropDone()) {
            g.fill(0, 0, this.width, this.height, DIM);
        }
        List<Cat> cats = this.cats();
        selected = Math.max(0, Math.min(selected, cats.size() - 1));
        boolean searching = !this.query.toString().isBlank();

        int pad = Math.max(8, Math.min(24, this.width / 40));
        int fx = pad;
        int fy = pad;
        int fw = this.width - pad * 2;
        int fh = this.height - pad * 2;
        GuiUtil.roundedRect(g, fx, fy, fw, fh, 12, FRAME);

        int navW = Math.max(112, Math.min(150, fw / 5));
        this.drawSidebar(g, cats, fx, fy, navW, fh, searching);

        // ---- top bar: search on the left, close on the right
        int cx = fx + navW + 16;
        int cw = fx + fw - 14 - cx;
        int ty = fy + 12;
        // the search starts as just its icon and slides open into the full bar when clicked or typed into
        boolean searchOpen = this.focus == 1 || !this.query.isEmpty();
        float open = this.ui.ease("searchOpen", searchOpen ? 1.0F : 0.0F);
        int full = Math.min(180, cw / 2);
        int sw = Math.round(24 + (full - 24) * open);
        int closeAt = cx + cw - 16;
        this.field(g, closeAt - 8 - sw, ty, sw, 20, FIELD, this.query, sw < 70 ? "" : "Search modules", this.focus == 1, null,
            () -> this.focus = 1, () -> {
                this.query.setLength(0);
                this.scroll = 0;
                this.ui.snap("scroll", 0.0F);
            });
        int closeX = cx + cw - 16;
        float closeHov = this.ui.ease("close", this.over(closeX - 2, ty, 20, 20) ? 1.0F : 0.0F);
        if (closeHov > 0.01F) {
            GuiUtil.roundedRect(g, closeX - 2, ty, 20, 20, 6, alpha(CARD_HOVER, closeHov));
        }
        Icons.draw(g, "close", closeX + 3, ty + 5, 10, Ui.blend(NAV_TEXT, 0xFFFFFFFF, closeHov));
        this.ui.hit(closeX - 2, ty, 20, 20, this::onClose);

        // ---- what this page lists
        Cat cat = cats.get(selected);
        List<Entry> entries = new ArrayList<>();
        if (searching) {
            String q = this.query.toString().toLowerCase(Locale.ROOT).trim();
            String[] terms=q.split("\\s+");
            for (int i = 1; i < cats.size(); i++) {
                for (Entry e : cats.get(i).entries()) {
                    // only the name and its search keywords count (a word only in the description doesn't)
                    String hay = (e.name() + " " + e.keywords()).toLowerCase(Locale.ROOT);
                    if (matches(hay,terms) && entries.stream().noneMatch(x -> x.name().equals(e.name()))) {
                        entries.add(e);
                    }
                }
            }
            for(int kind=0;kind<GROUPS.length;kind++){
                var names=SkillsScreen.sectionNames(kind);
                for(int i=0;i<names.size();i++){
                    String label=names.get(i);
                    if(label.equals("Overview") || label.equals(GROUPS[kind]))continue;
                    String path=GROUPS[kind]+" / "+label;
                    if(matches(path.toLowerCase(Locale.ROOT),terms))
                        entries.add(section(path,"Open "+label.toLowerCase(Locale.ROOT)+" settings.",GROUP_ICONS[kind],kind,i,null,""));
                }
            }
            // best first: name starts with it, then a word in the name starts with it, then the name has it,
            // then only the keywords have it; shorter names first within each
            final String first = terms.length == 0 ? "" : terms[0];
            entries.sort(java.util.Comparator.<Entry>comparingInt(e -> {
                String n = e.name().toLowerCase(Locale.ROOT);
                if (n.startsWith(q)) return 0;
                if ((" " + n).contains(" " + first)) return 1;
                if (matches(n, terms)) return 2;
                return 3;
            }).thenComparingInt(e -> e.name().length()));
        } else {
            entries.addAll(cat.entries());
        }
        String title = searching ? "Search" : cat.name();
        String sub = searching
            ? entries.size() + (entries.size() == 1 ? " result" : " results") + " for “" + this.query.toString().trim() + "”"
            : cat.subtitle();
        Tabs.Tab master = searching ? null : cat.master();
        if (master != null && !Modules.on(master)) {
            sub = "Off: everything in " + cat.name() + " is paused.";
        }

        // ---- scrolling content: banner, the settings list, quick controls
        int top = ty + 28;
        int bottom = fy + fh - 10;
        int contentW = cw - 6;
        this.viewTop = top;
        this.viewBottom = bottom;
        this.espT = this.ui.tween("esp", this.espOpen, 240);
        g.enableScissor(cx - 2, top, cx + contentW + 2, bottom);
        this.ui.clip(top, bottom);
        // the wheel moves the target; the page glides to it
        int shown = Math.round(this.ui.ease("scroll", this.scroll));
        int y = top - shown;
        int bh = 52;
        if (y + bh >= top && y <= bottom) {
            this.drawBanner(g, title, sub, cx, y, contentW, bh, master);
        }
        y += bh + 12;
        y = this.label(g, searching ? "RESULTS" : "CONFIGURATION", cx, y);
        y = this.drawList(g, entries, cx, y, contentW, top, bottom, searching);
        if (!searching && !cat.quick().isEmpty()) {
            y = this.label(g, "QUICK CONTROLS", cx, y + 4);
            y = this.drawQuick(g, cat.quick(), cx, y, contentW);
        }
        this.ui.unclip();
        g.disableScissor();
        int contentH = y + shown - top;
        this.maxScroll = Math.max(0, contentH - (bottom - top));
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
        if (this.maxScroll > 0) {
            int trackH = bottom - top;
            int barH = Math.max(18, trackH * trackH / (trackH + this.maxScroll));
            int barY = top + (trackH - barH) * Math.min(shown, this.maxScroll) / this.maxScroll;
            GuiUtil.roundedRect(g, cx + contentW + 3, barY, 3, barH, 1, com.ryclient.gui.Theme.surf(0.314F));
        }

        // ---- windows over the menu: they fade their backdrop in and rise into place
        float popT = this.ui.tween("popup", this.selectOpen, 200);
        float colT = this.ui.tween("colours", this.colourOpen, 200);
        Matrix3x2fStack pose = g.pose();
        if (this.selectOpen) {
            this.mx = this.realMx;
            this.my = this.realMy;
            g.nextStratum();
            g.fill(0, 0, this.width, this.height, alpha(0x99000000, popT));
            pose.pushMatrix();
            pose.translate(0.0F, (1.0F - popT) * 12.0F);
            this.drawPopup(g);
            pose.popMatrix();
        }
        if (this.colourOpen) {
            this.mx = this.realMx;
            this.my = this.realMy;
            g.nextStratum();
            g.fill(0, 0, this.width, this.height, alpha(0x99000000, colT));
            pose.pushMatrix();
            pose.translate(0.0F, (1.0F - colT) * 12.0F);
            this.drawColours(g);
            pose.popMatrix();
        }
        if (this.picker != null) {
            g.nextStratum();
            pose.pushMatrix();
            if (this.colourOpen) {
                pose.translate(0.0F, (1.0F - colT) * 12.0F);
            }
            this.picker.draw(g, this.font);
            pose.popMatrix();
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
        GuiUtil.roundedRect(g, x - 1, y - 1, w + 2, h + 2, 13, com.ryclient.gui.Theme.surf(0.259F));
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
        this.ui.hit(0, 0, this.width, this.height, this::closeColours);
        int x = this.colourPanelX();
        int y = this.colourPanelY();
        int w = COL_LIST_W + com.ryclient.gui.ColorPicker.W + 30;
        int h = com.ryclient.gui.ColorPicker.H + 44;
        GuiUtil.roundedRect(g, x - 1, y - 1, w + 2, h + 2, 13, com.ryclient.gui.Theme.surf(0.259F));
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
        this.ui.hit(0, 0, this.width, this.height, this::closePopup);
        int pw = Math.min(600, this.width - 60);
        int px = (this.width - pw) / 2;
        int top = 30;
        int ph = this.height - 60;
        GuiUtil.roundedRect(g, px - 1, top - 1, pw + 2, ph + 2, 13, com.ryclient.gui.Theme.surf(0.259F));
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

    // ------------------------------------------------------------------ sidebar

    private void drawSidebar(GuiGraphicsExtractor g, List<Cat> cats, int fx, int fy, int navW, int fh, boolean searching) {
        GuiUtil.roundedRect(g, fx, fy, navW, fh, 12, NAV);
        g.fill(fx + navW - 12, fy, fx + navW, fy + fh, NAV);
        vline(g, fx + navW, fy, fy + fh, RULE);

        this.scaled(g, bold("RyClient"), fx + 14, fy + 14, 1.5F, 0xFFFFFFFF);

        int footH = 40;
        int ny0 = fy + 40;
        int avail = fy + fh - footH - 6 - ny0;
        int step = Math.max(14, Math.min(24, avail / cats.size()));
        int rowH = step - 3;
        int ix = fx + 8;
        int iw = navW - 16;
        int iconC = iconColor();

        // the selection pill slides from row to row and fades out while searching
        float show = this.ui.ease("navShow", searching ? 0.0F : 1.0F);
        float selY = this.ui.ease("navSel", ny0 + selected * step);
        if (show > 0.01F) {
            GuiUtil.roundedRectF(g, ix, selY, iw, rowH, 6.0F, alpha(NAV_SEL, show));
        }

        int ny = ny0;
        for (int i = 0; i < cats.size(); i++) {
            Cat c = cats.get(i);
            boolean sel = i == selected && !searching;
            boolean hov = this.over(ix, ny, iw, rowH);
            float ht = this.ui.ease("nav" + i, hov && !sel ? 1.0F : 0.0F);
            float st = this.ui.ease("navT" + i, sel ? 1.0F : 0.0F);
            if (ht > 0.01F) {
                GuiUtil.roundedRect(g, ix, ny, iw, rowH, 6, alpha(NAV_SEL, ht * 0.55F));
            }
            Icons.draw(g, c.icon(), ix + 9, ny + (rowH - 12) / 2, 12, iconC);
            g.text(this.font, this.font.plainSubstrByWidth(c.name(), iw - 34), ix + 28, ny + (rowH - 8) / 2,
                Ui.blend(NAV_TEXT, 0xFFFFFFFF, Math.max(ht, st)), false);
            int k = i;
            this.ui.hit(ix, ny, iw, rowH, () -> {
                selected = k;
                this.query.setLength(0);
                this.focus = 0;
                this.adding = false;
                this.scroll = 0;
                this.ui.snap("scroll", 0.0F);
            });
            ny += step;
        }

        // footer: avatar and credits
        int fyb = fy + fh - footH;
        if (fyb > ny) {
            GuiUtil.hairline(g, fx + 10, fx + navW - 10, fyb, RULE);
            int ay = fyb + (footH - 20) / 2;
            // the cat credit
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, CAT, fx + 10, ay - 2, 0.0F, 0.0F, 24, 24, 128, 128, 128, 128);
            int tx = fx + 39;
            g.text(this.font, bold("RyClient"), tx, ay + 1, 0xFFFFFFFF, false);
            String by = "By Raf and Ym3i";
            g.text(this.font, this.font.plainSubstrByWidth(by, navW - 39 - 14), tx, ay + 12, DESC, false);
            this.heart(g, tx + this.font.width(by) + 4, ay + 13);
        }
    }

    /** A little pixel heart, 7x6. */
    private void heart(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x + 1, y, x + 3, y + 1, HEART);
        g.fill(x + 4, y, x + 6, y + 1, HEART);
        g.fill(x, y + 1, x + 7, y + 3, HEART);
        g.fill(x + 1, y + 3, x + 6, y + 4, HEART);
        g.fill(x + 2, y + 4, x + 5, y + 5, HEART);
        g.fill(x + 3, y + 5, x + 4, y + 6, HEART);
    }

    // ------------------------------------------------------------------ banner

    private static final Identifier BANNER_TEX = Identifier.fromNamespaceAndPath("ryclient", "dashboard_banner");
    private static String bannerKey;

    /** Paints the banner scene into an image in screen pixels, then becomes its texture. */
    private static final class BannerArt {
        final com.mojang.blaze3d.platform.NativeImage img;
        final int ox;
        final int oy;

        BannerArt(int w, int h, int ox, int oy) {
            this.img = new com.mojang.blaze3d.platform.NativeImage(Math.max(1, w), Math.max(1, h), true);
            this.ox = ox;
            this.oy = oy;
        }

        /** Same arguments as GuiGraphicsExtractor.fill, in absolute screen pixels. */
        void fill(int x0, int y0, int x1, int y1, int argb) {
            int a = Math.max(0, x0 - this.ox);
            int b = Math.max(0, y0 - this.oy);
            int c = Math.min(this.img.getWidth(), x1 - this.ox);
            int d = Math.min(this.img.getHeight(), y1 - this.oy);
            for (int y = b; y < d; y++) {
                for (int x = a; x < c; x++) {
                    this.img.setPixel(x, y, argb);
                }
            }
        }

        void upload() {
            Minecraft.getInstance().getTextureManager().register(BANNER_TEX, new net.minecraft.client.renderer.texture.DynamicTexture(() -> "ryclient banner", this.img));
        }
    }

    private static int hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    /**
     * Title and subtitle on the left, a pixel-art night scene (stars, moon, hills, pines) fading in on the right. The
     * scene is drawn straight in screen pixels with a fixed art-pixel size, so it stays sharp at every GUI scale.
     */
    private void drawBanner(GuiGraphicsExtractor g, String title, String sub, int x, int y, int w, int h, Tabs.Tab master) {
        int r = 8;
        GuiUtil.roundedRect(g, x, y, w, h, r, BANNER);

        double gs = GuiScale.devicePerUnit();
        int bx = (int) Math.round(x * gs);
        int by = (int) Math.round(y * gs);
        int bw = (int) Math.round((x + w) * gs) - bx;
        int bh = (int) Math.round((y + h) * gs) - by;
        int rd = (int) Math.round(r * gs);
        int p = Math.max(2, (int) Math.round(gs * 4.0 / 3.0)); // one art pixel, in screen pixels
        double u = 2.0 * gs / p; // art pixels per GUI-pixel pair: keeps shapes the same size at any scale

        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.scale((float) (1.0 / gs), (float) (1.0 / gs));

        int sceneX = bx + bw * 2 / 5;
        int cols = (bx + bw - sceneX + p - 1) / p;
        int rows = bh / p;
        int fade = Math.max(1, cols / 4);
        long now = System.currentTimeMillis();
        int skyTop = 0xFF262650;
        int skyBot = 0xFF5E4E8E;
        int far = 0xFF4E4680;
        int mid = 0xFF37345F;
        int near = 0xFF24243F;
        int moonC = cols * 3 / 4;
        int moonR = Math.max(4, rows / 6);
        int moonRow = rows * 2 / 5;
        int starOdds = Math.max(16, (int) Math.round(64 * u * u));
        int bottom = by + bh;

        // The scene only changes with the banner size, scale or theme: paint it once into a texture and reuse it
        // (it was thousands of rectangles every frame).
        String key = bw + "x" + bh + "/" + p + "/" + rd + "/" + BANNER;
        if (!key.equals(bannerKey)) {
            bannerKey = key;
            BannerArt art = new BannerArt(bw, bh, bx, by);
            for (int c = 0; c < cols; c++) {
                int px = sceneX + c * p;
                int px1 = Math.min(px + p, bx + bw);
                double cf = c / u; // the column in the scene's own units
                float t = Math.min(1.0F, c / (float) fade);
                t = t * t * (3 - 2 * t);
                // rounded right corners: keep inside the card
                int dx = px1 - (bx + bw - rd);
                int inset = 0;
                if (dx > 0) {
                    double d = Math.min(rd, dx);
                    inset = (int) Math.ceil(rd - Math.sqrt((double) rd * rd - d * d));
                }
                int y0 = by + inset;
                int y1 = bottom - inset;
                // sky in bands
                int bands = 6;
                for (int b = 0; b < bands; b++) {
                    int a = by + bh * b / bands;
                    int e = by + bh * (b + 1) / bands;
                    int col = Ui.blend(BANNER, Ui.blend(skyTop, skyBot, b / (float) (bands - 1)), t);
                    art.fill(px, Math.max(a, y0), px1, Math.min(e, y1), col);
                }
                // moon and its glow
                int mdx = c - moonC;
                for (int ring = 3; ring >= 0; ring--) {
                    int rr = moonR + (int) Math.round(ring * 2 * u);
                    if (Math.abs(mdx) <= rr) {
                        int half = (int) Math.round(Math.sqrt(rr * rr - mdx * mdx));
                        int col = ring == 0 ? 0xFFF7E8B5 : Ui.blend(Ui.blend(skyTop, skyBot, 0.4F), 0xFFF7E8B5, 0.12F * (4 - ring));
                        art.fill(px, Math.max(y0, by + (moonRow - half) * p), px1, Math.min(y1, by + (moonRow + half + 1) * p), Ui.blend(BANNER, col, t));
                    }
                }
                // stars (a few twinkle)
                for (int row = 1; row < rows / 2; row++) {
                    int hs = hash(c, row);
                    if (Math.floorMod(hs, starOdds) == 0 && Math.abs(mdx) > moonR + 6 * u) {
                        boolean twinkle = false;
                        int col = twinkle ? 0xFF8F8AB8 : 0xFFE6E4FF;
                        int sy = by + row * p;
                        if (sy >= y0 && sy + p <= y1) {
                            art.fill(px, sy, px1, sy + p, Ui.blend(BANNER, col, t * 0.9F));
                        }
                    }
                }
                // hills, far to near
                int farTop = (int) (rows * 0.52 + u * (3.2 * Math.sin(cf * 0.075) + 1.8 * Math.sin(cf * 0.21 + 1.3)));
                int midTop = (int) (rows * 0.66 + u * (2.4 * Math.sin(cf * 0.11 + 2.0) + 1.2 * Math.sin(cf * 0.33)));
                int nearTop = (int) (rows * 0.80 + u * 1.4 * Math.sin(cf * 0.09 + 0.5));
                art.fill(px, Math.max(by + farTop * p, y0), px1, y1, Ui.blend(BANNER, far, t));
                art.fill(px, Math.max(by + midTop * p, y0), px1, y1, Ui.blend(BANNER, mid, t));
                // pines on the mid ridge
                int oc = (int) Math.floor(cf);
                double pine = 0;
                for (int k = -4; k <= 4; k++) {
                    int hs = hash(oc + k, 99);
                    if ((hs & 7) == 0) {
                        int th = 4 + ((hs >>> 4) & 7);
                        pine = Math.max(pine, th - Math.abs(cf - (oc + k + 0.5)) * 2);
                    }
                }
                int nTop = nearTop;
                if (pine > 0) {
                    nTop = Math.min(nTop, (int) Math.round(midTop + u * (3 - pine)));
                }
                art.fill(px, Math.max(by + nTop * p, y0), px1, y1, Ui.blend(BANNER, near, t));
            }
            art.upload();
        }
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, BANNER_TEX, bx, by, 0.0F, 0.0F, bw, bh, bw, bh, 0xFFFFFFFF);

        // twinkling stars, live: same placement as the stars in the cached art
        for (int c = 0; c < cols; c++) {
            int px = sceneX + c * p;
            int px1 = Math.min(px + p, bx + bw);
            float t = Math.min(1.0F, c / (float) fade);
            t = t * t * (3 - 2 * t);
            int mdx = c - moonC;
            for (int row = 1; row < rows / 2; row++) {
                int hs = hash(c, row);
                if (Math.floorMod(hs, starOdds) == 0 && Math.abs(mdx) > moonR + 6 * u && (hs & 64) != 0 && (now / 600L + (hs >>> 8)) % 5L == 0L) {
                    int sy = by + row * p;
                    if (sy >= by + 1 && sy + p <= by + bh - 1 && px1 <= bx + bw - rd) {
                        g.fill(px, sy, px1, sy + p, Ui.blend(BANNER, 0xFF8F8AB8, t * 0.9F));
                    }
                }
            }
        }
        pose.popMatrix();

        // title over the left side
        int titleY = y + (h - 30) / 2;
        this.scaled(g, Component.literal(title), x + 14, titleY, 2.0F, 0xFFFFFFFF);
        g.text(this.font, this.font.plainSubstrByWidth(sub, w * 2 / 5 + 20), x + 15, titleY + 22, NAV_TEXT, false);
        if (master != null) {
            float s = (float) (Math.max(1L, Math.round(2.0 * gs)) / gs);
            this.masterControls(g, master, x + 14 + Math.round(this.font.width(title) * s) + 10, titleY + 1);
        }
    }

    /** A whole-category module's state, its switch and a button to its settings page, beside the banner title. */
    private void masterControls(GuiGraphicsExtractor g, Tabs.Tab tab, int tx, int ty) {
        boolean on = Modules.on(tab);
        float t = this.ui.tween("master:" + tab.name(), on, 180);
        String st = on ? "On" : "Off";
        int pw = this.font.width(st) + 14;
        GuiUtil.roundedRect(g, tx, ty, pw, 14, 7, Ui.blend(0x33FFFFFF, 0x333ECF8E, t));
        GuiUtil.roundedRect(g, tx + 5, ty + 5, 4, 4, 2, Ui.blend(FAINT, GREEN, t));
        g.text(this.font, st, tx + 11, ty + 3, Ui.blend(MUTED, GREEN, t), false);
        tx += pw + 6;
        this.switchAt(g, "master:" + tab.name(), tx, ty + 1, 24, 13, on, null);
        this.ui.hit(tx, ty - 2, 24, 18, () -> Modules.set(tab, !Modules.on(tab)));
        tx += 30;
        String set = "Settings";
        int bw = 12 + 4 + this.font.width(set) + 12;
        float hv = this.ui.ease("masterSet", this.over(tx, ty - 1, bw, 16) ? 1.0F : 0.0F);
        GuiUtil.roundedRect(g, tx, ty - 1, bw, 16, 5, Ui.blend(CHIP, CHIP_HOVER, hv));
        Icons.draw(g, "gear", tx + 6, ty + 1, 11, Ui.blend(MUTED, TEXT, hv));
        g.text(this.font, set, tx + 21, ty + 3, Ui.blend(0xFFC3CAD8, TEXT, hv), false);
        this.ui.hit(tx, ty - 1, bw, 16, () -> Tabs.open(tab, RyClient.macro()));
    }

    private int label(GuiGraphicsExtractor g, String text, int x, int y) {
        g.text(this.font, text, x + 2, y, MUTED, false);
        return y + 14;
    }

    // ------------------------------------------------------------------ settings list

    private static final int ROW = 34;

    private boolean isEsp(Entry e) {
        return "Mob ESP".equals(e.name());
    }

    private int optionsW(int listW) {
        return listW - 52;
    }

    private int rowHeight(Entry e, int w) {
        int h = ROW;
        if (this.isEsp(e) && this.espT > 0.0F) {
            h += Math.round((this.optionsHeight(this.optionsW(w)) + 8) * this.espT);
        }
        return h;
    }

    private int drawList(GuiGraphicsExtractor g, List<Entry> entries, int x, int y, int w, int top, int bottom, boolean searching) {
        if (entries.isEmpty()) {
            GuiUtil.roundedRect(g, x, y, w, 40, 8, CARD);
            String t = searching ? "Nothing matches that search." : "Nothing here yet.";
            g.text(this.font, t, x + (w - this.font.width(t)) / 2, y + 16, DESC, false);
            return y + 48;
        }
        int total = 8;
        for (Entry e : entries) {
            total += this.rowHeight(e, w);
        }
        GuiUtil.roundedRect(g, x, y, w, total, 8, CARD);
        int ry = y + 4;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            int rh = this.rowHeight(e, w);
            if (i > 0) {
                GuiUtil.hairline(g, x + 12, x + w - 12, ry, RULE);
            }
            if (ry + rh >= top && ry <= bottom) {
                this.drawRow(g, e, x + 4, ry, w - 8, rh, w);
            }
            ry += rh;
        }
        return y + total + 10;
    }

    private void drawRow(GuiGraphicsExtractor g, Entry e, int x, int y, int w, int h, int listW) {
        boolean esp = this.isEsp(e);
        boolean on = e.on() != null && e.on().getAsBoolean();
        boolean clickable = e.open() != null || e.flip() != null;
        float hv = this.ui.ease("row:" + e.name(), clickable && this.over(x, y + 1, w, ROW - 2) ? 1.0F : 0.0F);
        if (hv > 0.01F) {
            GuiUtil.roundedRect(g, x, y + 1, w, ROW - 2, 6, alpha(ROW_HOVER, hv));
        }
        // icon tile
        int ix = x + 6;
        int iy = y + (ROW - 22) / 2;
        GuiUtil.roundedRect(g, ix, iy, 22, 22, 6, Ui.blend(TILE, com.ryclient.gui.Theme.surf(0.306F), hv));
        Icons.draw(g, e.icon(), ix + 5, iy + 5, 12, iconColor());
        // right side: switch, then chevron (a key-bind row: just its key button)
        int right = x + w - 6;
        net.minecraft.client.KeyMapping bind = bindOf(e);
        boolean questRow = e.name().equals("Quest runner");
        if (bind != null || questRow) {
            boolean waiting = questRow ? this.bindingInt : bind == this.bindingKey;
            int qk = vis().questKey;
            String label = waiting ? "Press a key..." : questRow ? (qk < 0 ? "None" : Ui.keyName(qk))
                : bind.isUnbound() ? "None" : bind.getTranslatedKeyMessage().getString();
            if (questRow) {
                // the row opens the quest settings (Misc → Quests); the key button binds
                int cxp = right - 9 + Math.round(hv * 2.0F);
                Icons.draw(g, "chevronRight", cxp, y + (ROW - 9) / 2, 9, Ui.blend(NAV_TEXT, TEXT, hv));
                right -= 18;
            }
            int bw = Math.max(54, this.font.width(label) + 16);
            int by = y + (ROW - 16) / 2;
            boolean bo = this.over(right - bw, by, bw, 16);
            GuiUtil.roundedRect(g, right - bw, by, bw, 16, 5, waiting ? 0xFF6D5BD0 : Ui.blend(TILE, 0xFF30374E, bo ? 1.0F : 0.0F));
            g.text(this.font, label, right - bw + (bw - this.font.width(label)) / 2, by + 4, TEXT, false);
            if (questRow) {
                this.ui.hit(x, y, w, ROW, () -> com.ryclient.gui.misc.MiscScreen.openQuests());
                this.ui.hit(right - bw, by, bw, 16, e.open());
            } else {
                this.ui.hit(x, y, w, ROW, e.open());
            }
            right -= bw + 8;
            int tx = ix + 30;
            g.text(this.font, this.font.plainSubstrByWidth(e.name(), right - tx), tx, y + 7, TEXT, false);
            g.text(this.font, this.font.plainSubstrByWidth(e.desc(), right - tx), tx, y + 19, DESC, false);
            return;
        }
        boolean chevron = e.open() != null && !esp;
        if (chevron) {
            int cxp = right - 9 + Math.round(hv * 2.0F); // nudges right on hover
            Icons.draw(g, "chevronRight", cxp, y + (ROW - 9) / 2, 9, Ui.blend(NAV_TEXT, TEXT, hv));
            right -= 18;
        }
        if (e.on() != null) {
            int sw = 24;
            int sh = 13;
            this.switchAt(g, e.name(), right - sw, y + (ROW - sh) / 2, sw, sh, on, e.flip());
            right -= sw + 8;
        }
        // text
        int tx = ix + 30;
        int tw = right - tx;
        String name = this.font.plainSubstrByWidth(e.name(), tw);
        g.text(this.font, name, tx, y + 7, TEXT, false);
        if (esp) {
            Ui.chevron(g, tx + this.font.width(name) + 4, y + 7, 8, Ui.blend(FAINT, TEXT, hv), this.espT, false);
        }
        String d = e.desc();
        if (this.font.width(d) > tw) {
            d = this.font.plainSubstrByWidth(d, tw - this.font.width("...")) + "...";
        }
        g.text(this.font, d, tx, y + 19, DESC, false);
        // clicks: the last hit added wins, so the whole row goes first and the switch on top of it
        if (e.open() != null) {
            this.ui.hit(x, y, w, ROW, e.open());
        } else if (e.flip() != null) {
            this.ui.hit(x, y, w, ROW, e.flip());
        }
        if (e.on() != null) {
            this.ui.hit(right + 2, y + 4, 36, ROW - 8, e.flip());
        }
        // Mob ESP options unroll under the row: clipped to the open part, sliding down into place
        if (esp && this.espT > 0.01F) {
            int ct = Math.max(this.viewTop, y + ROW);
            int cb = Math.max(ct, Math.min(this.viewBottom, y + h));
            g.enableScissor(x, ct, x + w, cb);
            this.ui.clip(ct, cb);
            int slide = Math.round((1.0F - this.espT) * -8.0F);
            this.drawOptions(g, tx, y + ROW + slide, this.optionsW(listW));
            g.disableScissor();
            this.ui.clip(this.viewTop, this.viewBottom);
        }
    }

    private int drawQuick(GuiGraphicsExtractor g, List<Quick> quick, int x, int y, int w) {
        for (Quick q : quick) {
            int h = 24;
            boolean on = q.on().getAsBoolean();
            float hv = this.ui.ease("quick:" + q.name(), this.over(x, y, w, h) ? 1.0F : 0.0F);
            GuiUtil.roundedRect(g, x, y, w, h, 7, Ui.blend(CARD, CARD_HOVER, hv));
            g.text(this.font, this.font.plainSubstrByWidth(q.name(), w - 60), x + 12, y + (h - 8) / 2, TEXT, false);
            this.switchAt(g, "q:" + q.name(), x + w - 12 - 24, y + (h - 13) / 2, 24, 13, on, q.flip());
            this.ui.hit(x, y, w, h, q.flip());
            y += h + 5;
        }
        return y + 5;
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
        g.text(this.font, "?", x + (size - this.font.width("?")) / 2 + 1, y + (size - 8) / 2 + 1, 0xFFFFE9A8, false);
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
        if (this.eatChar || this.bindingInt || this.bindingKey != null) {
            this.eatChar = false;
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
        if (this.focus == 1) {
            this.scroll = 0;
            this.ui.snap("scroll", 0.0F);
        }
        return true;
    }

    /** A key bind waiting for its key (the gear on Freecam / Picture-in-picture). */
    private net.minecraft.client.KeyMapping bindingKey;
    private String bindingName;

    private static net.minecraft.client.KeyMapping bindOf(Entry e) {
        return switch (e.name()) {
            case "Freecam" -> com.ryclient.RyClient.freecamBind;
            case "Picture-in-picture" -> com.ryclient.RyClient.pipBind;
            default -> null;
        };
    }

    private void listenKey(net.minecraft.client.KeyMapping km, String name) {
        this.bindingKey = km;
        this.bindingName = name;
        if (this.minecraft.player != null) {
            this.minecraft.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                "§ePress a key for " + name + " §7(Esc: no key, now " + km.getTranslatedKeyMessage().getString() + ")"));
        }
    }

    /** Waiting for the quest runner's key. */
    private boolean bindingInt;
    /** The key just bound also arrives as a typed character: don't let it into the search bar. */
    private boolean eatChar;

    @Override
    public boolean keyPressed(KeyEvent e) {
        this.eatChar = false; // a key with no character (F5, arrows) must not eat the next letter you type
        if (this.bindingInt) {
            this.bindingInt = false;
            this.eatChar = true;
            vis().questKey = e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE ? -1 : e.key();
            save();
            return true;
        }
        if (this.bindingKey != null) {
            com.mojang.blaze3d.platform.InputConstants.Key key = e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE
                ? com.mojang.blaze3d.platform.InputConstants.UNKNOWN
                : com.mojang.blaze3d.platform.InputConstants.getKey(e);
            this.eatChar = true;
            this.bindingKey.setKey(key);
            net.minecraft.client.KeyMapping.resetMapping();
            this.minecraft.options.save();
            if (this.minecraft.player != null) {
                this.minecraft.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                    "§a" + this.bindingName + " key: " + this.bindingKey.getTranslatedKeyMessage().getString()));
            }
            this.bindingKey = null;
            return true;
        }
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
