package com.altarmacro.gui;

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
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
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


import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

public final class Tabs {
    public static final int SIDEBAR_FULL = 112;
    public static final int SIDEBAR_SLIM = 34;
    public static int SIDEBAR_W = 112;
    public static final int BAR_Y = 0;
    public static final int BAR_H = 28;
    public static final int TOP = 36;
    public static int CONTENT_X = SIDEBAR_W + 10;
    private static final int TAB_H = 24;
    private static final int TABS_Y = 34;
    private static boolean collapsedLoaded;
    public static final int TEXT = -593430;
    public static final int MUTED = -5002850;
    public static final int HOVER = 620756991;
    private static Tabs.Tab current = Tabs.Tab.HOME;
    private static final Deque<Tabs.Tab> BACK = new ArrayDeque<>();
    private static final Deque<Tabs.Tab> FORWARD = new ArrayDeque<>();
    private static Tabs.Tab pressed;
    private static float hlY = -1.0F;
    private static long lastFrame = System.nanoTime();
    private static double pressY;
    private static boolean dragging;
    private static final StringBuilder query = new StringBuilder();
    private static boolean focused;
    private static boolean allSelected;
    private static int selected;
    private static List<Tabs.Suggestion> suggestions = List.of();
    private static long caretTime;
    private static int anchorX = -1;
    private static int anchorY;
    private static int anchorW;
    private static int dropX;
    private static int dropY;
    private static int dropW;
    private static int dropH;
    static final Object SEARCH_INPUT = new Object();
    private static boolean picker;
    private static double pickScroll;
    private static final int PICK_ROW = 20;
    private static final int PICK_HEAD = 16;
    private static final int PICK_TOP = 56;
    private static final int ROW = 18;

    public static int centerX(int var0, int var1) {
        return CONTENT_X + Math.max(0, (var0 - CONTENT_X - 10 - var1) / 2);
    }

    public static int contentW(int var0) {
        return var0 - CONTENT_X - 10;
    }

    private static void loadCollapsed() {
        if (!collapsedLoaded) {
            collapsedLoaded = true;
            MacroConfig var0 = AltarMacroClient.config();
            setCollapsed(var0 != null && var0.sidebarCollapsed);
        }
    }

    private static void setCollapsed(boolean var0) {
        SIDEBAR_W = var0 ? 34 : 112;
        CONTENT_X = SIDEBAR_W + 10;
    }

    private static void toggleCollapsed() {
        MacroConfig var0 = AltarMacroClient.config();
        var0.sidebarCollapsed = !var0.sidebarCollapsed;
        var0.save();
        setCollapsed(var0.sidebarCollapsed);
        Minecraft var1 = Minecraft.getInstance();
        Screen var2 = var1.gui.screen();
        if (var2 != null) {
            var2.init(var1.getWindow().getGuiScaledWidth(), var1.getWindow().getGuiScaledHeight());
        }
    }

    private Tabs() {
    }

    public static Tabs.Tab current() {
        return current;
    }

    static void setCurrent(Tabs.Tab var0) {
        current = var0;
    }

    public static void open(Tabs.Tab var0, AltarMacro var1) {
        if (var0 == Tabs.Tab.CATCH) {
            var0 = Tabs.Tab.HUNTING;
        }

        MacroConfig var2 = AltarMacroClient.config();
        if (var2 != null && var2.closedTabs.remove(var0.name())) {
            var2.save();
        }

        if (var0 != current) {
            BACK.push(current);
            FORWARD.clear();
        }

        show(var0);
    }

    private static void show(Tabs.Tab var0) {
        current = var0;
        closeSearch();
        Minecraft.getInstance().gui.setScreen(create(var0));
    }

    public static Screen create(Tabs.Tab var0) {
        loadCollapsed();
        AltarMacro var1 = AltarMacroClient.macro();

        return (Screen)(switch (var0) {
            case HOME -> new HomeScreen();
            case ALTAR -> new AltarScreen(var1);
            case CRAFT -> new CraftScreen(null, var1);
            case STATS -> new StatsScreen(var1);
            case KEYS -> new KeysScreen();
            case RECORDER -> new MyomScreen();
            case SCHEDULER -> new SchedulerScreen();
            case DUNGEONS -> new DungeonsScreen();
            case FISHING -> new FishingScreen();
            case MINING -> new FishingScreen(2);
            case FORAGING -> new FishingScreen(3);
            case HUNTING -> new FishingScreen(5);
            case COMBAT -> new FishingScreen(7);
            case CATCH -> new FishingScreen(5);
            case FAILSAFES -> new FishingScreen(4);
            case NPCS -> new NpcScreen();
            case RIFT -> new RiftScreen();
            case VISUALS -> new com.altarmacro.gui.visuals.VisualsScreen();
            case BAZAAR_UNLOCKER -> new com.altarmacro.gui.bazaarunlocker.BazaarUnlockerScreen();
            case ROTATIONS -> new FishingScreen(true);
            case MISC -> new MiscScreen();
            case MODULES -> new ModulesScreen();
            case SETTINGS -> new SettingsScreen(null, var1);
        });
    }

    public static Tabs.Tab[] shown() {
        MacroConfig var0 = AltarMacroClient.config();
        List var1 = var0 == null ? List.of() : var0.tabOrder;
        return Arrays.stream(Tabs.Tab.values()).filter(ModulesScreen::visible).sorted(Comparator.comparingInt(var1xx -> {
            int var2 = var1.indexOf(var1xx.name());
            return var2 < 0 ? 1000 + var1xx.ordinal() : var2;
        })).toArray(Tabs.Tab[]::new);
    }

    public static void drag(double var0) {
        if (pressed != null) {
            if (!dragging && Math.abs(var0 - pressY) > 4.0) {
                dragging = true;
            }

            if (dragging) {
                Tabs.Tab var2 = current;
                ArrayList<Tabs.Tab> var3 = new ArrayList<>(Arrays.asList(sidebar(var2)));
                int var4 = Math.max(0, Math.min(var3.size() - 1, (int)Math.floor((var0 - 34.0) / 26.0)));
                if (var3.indexOf(pressed) != var4) {
                    var3.remove(pressed);
                    var3.add(var4, pressed);
                    MacroConfig var5 = AltarMacroClient.config();
                    ArrayList var6 = new ArrayList();

                    for (Tabs.Tab var8 : var3) {
                        var6.add(var8.name());
                    }

                    for (Tabs.Tab var10 : Tabs.Tab.values()) {
                        if (!var6.contains(var10.name())) {
                            var6.add(var10.name());
                        }
                    }

                    var5.tabOrder = var6;
                    hlY = -1.0F;
                }
            }
        }
    }

    public static void release() {
        if (pressed != null) {
            Tabs.Tab var0 = pressed;
            boolean var1 = dragging;
            pressed = null;
            dragging = false;
            if (var1) {
                AltarMacroClient.config().save();
            } else if (var0 != current) {
                open(var0, null);
            }
        }
    }

    public static Tabs.Tab[] sidebar(Tabs.Tab var0) {
        MacroConfig var1 = AltarMacroClient.config();
        return Arrays.stream(shown()).filter(var2 -> var2 == var0 || var1 == null || !var1.closedTabs.contains(var2.name())).toArray(Tabs.Tab[]::new);
    }

    private static void closeTab(Tabs.Tab var0, Tabs.Tab var1) {
        MacroConfig var2 = AltarMacroClient.config();
        Tabs.Tab[] var3 = sidebar(var1);
        if (!var2.closedTabs.contains(var0.name())) {
            var2.closedTabs.add(var0.name());
        }

        var2.save();
        if (var0 == var1) {
            int var4 = Arrays.asList(var3).indexOf(var0);
            Tabs.Tab var5 = Tabs.Tab.HOME;
            if (var3.length > 1) {
                var5 = var3[var4 + 1 < var3.length ? var4 + 1 : var4 - 1];
            }

            if (var5 == var0) {
                var5 = Tabs.Tab.HOME;
            }

            BACK.remove(var0);
            open(var5, null);
        }
    }

    private static boolean overClose(double var0, double var2, int var4) {
        int var5 = closeX();
        return var0 >= var5 - 2 && var0 < var5 + 12 && var2 >= var4 + 5 && var2 < var4 + 24 - 5;
    }

    private static int closeX() {
        return SIDEBAR_W == 34 ? SIDEBAR_W - 12 : SIDEBAR_W - 20;
    }

    private static void back() {
        if (!BACK.isEmpty()) {
            FORWARD.push(current);
            show(BACK.pop());
        }
    }

    private static void forward() {
        if (!FORWARD.isEmpty()) {
            BACK.push(current);
            show(FORWARD.pop());
        }
    }

    public static boolean focused() {
        return focused;
    }

    public static String query() {
        return query.toString();
    }

    public static void focusSearch() {
        focused = true;
        allSelected = !query.isEmpty();
        caretTime = System.currentTimeMillis();
        Screen var0 = Minecraft.getInstance().gui.screen();
        if (var0 != null) {
            var0.setFocused(null);
        }

        GuiUtil.textInput(SEARCH_INPUT, true);
        refresh();
    }

    public static void closeSearch() {
        if (focused) {
            GuiUtil.textInput(SEARCH_INPUT, false);
        }

        focused = false;
        allSelected = false;
        query.setLength(0);
        suggestions = List.of();
    }

    public static void anchorDropdown(int var0, int var1, int var2) {
        anchorX = var0;
        anchorY = var1;
        anchorW = var2;
    }

    private static void refresh() {
        selected = 0;
        suggestions = buildSuggestions(query.toString().trim());
    }

    private static boolean matches(String var0, String... var1) {
        if (var0.isEmpty()) {
            return true;
        } else {
            String var2 = var0.toLowerCase(Locale.ROOT);

            for (String var6 : var1) {
                if (var6 != null && var6.toLowerCase(Locale.ROOT).contains(var2)) {
                    return true;
                }
            }

            for (String var15 : var2.split("\\s+")) {
                boolean var7 = false;

                for (String var11 : var1) {
                    if (var11 != null && var11.toLowerCase(Locale.ROOT).contains(var15)) {
                        var7 = true;
                    }
                }

                if (!var7) {
                    return false;
                }
            }

            return true;
        }
    }

    private static List<Tabs.Suggestion> buildSuggestions(String var0) {
        List<Tabs.Suggestion> var1 = new ArrayList<>();
        Minecraft var2 = Minecraft.getInstance();
        if (var0.startsWith("/")) {
            String var11 = var0.substring(1);
            var1.add(new Tabs.Suggestion("Run " + var0, "command", new ItemStack(Items.COMMAND_BLOCK), () -> runCommand(var11)));
            if (var11.isEmpty() || "hearth record".startsWith(var11) || var11.startsWith("record")) {
                var1.add(new Tabs.Suggestion("/hearth record <name>", "start recording a preset", new ItemStack(Items.JUKEBOX), () -> {
                    query.setLength(0);
                    query.append("/hearth record ");
                    allSelected = false;
                    refresh();
                }));
            }

            return var1;
        } else {
            for (Tabs.Tab var6 : shown()) {
                if (matches(var0, var6.title, var6.keywords, var6.url)) {
                    var1.add(new Tabs.Suggestion(var6.title, var6.url, var6.icon, () -> open(var6, null)));
                }
            }

            if (!var0.isEmpty()) {
                MacroConfig var10 = AltarMacroClient.config();

                for (Tabs.Tab var7 : ModulesScreen.MODULES) {
                    if (matches(var0, var7.title + " module", var7.keywords + " module toggle enable disable on off")) {
                        boolean var8 = var10.moduleOn(var7.name());
                        var1.add(new Tabs.Suggestion((var8 ? "Turn off " : "Turn on ") + var7.title, "module", var7.icon, () -> {
                            ModulesScreen.setModule(var10, var7, !var10.moduleOn(var7.name()));
                            refresh();
                        }));
                    }
                }

                for (String[] var16 : SettingsScreen.searchIndex()) {
                    if (matches(var0, var16[0], var16[1] + " setting")) {
                        var1.add(new Tabs.Suggestion(var16[0], "settings · " + var16[1], Tabs.Tab.SETTINGS.icon, () -> {
                            SettingsScreen.focusSetting(var16[0], var16[1]);
                            open(Tabs.Tab.SETTINGS, null);
                        }));
                    }
                }

                String[][] var14 = new String[][]{
                    {"Wardrobe swapper", "DUNGEONS", "wd keybind armor"},
                    {"Wardrobe menu keybind", "DUNGEONS", "wd"},
                    {"Leap menu", "DUNGEONS", "spirit leap class position arrange"},
                    {"Name changer", "MISC", "nick fake name"},
                    {"Hide server ID", "MISC", "server id hider scoreboard streamer"},
                    {"Storage search", "MISC", "storage ender chest backpack search find highlight"},
                    {"Pet menu keybind", "DUNGEONS", "pets quick summon swap"},
                    {"Equipment menu", "DUNGEONS", "equipment eq"},
                    {"Pets menu", "DUNGEONS", "pets"},
                    {"Loadout swapper", "DUNGEONS", "loadout ld keybind swap"},
                    {"Auto fishing", "FISHING", "autofish start stop toggle key"},
                    {"Bite detection", "FISHING", "bite marker sound splash motion"},
                    {"Sea creature auto-kill", "FISHING", "combat hyperion weapon radius aim"},
                    {"Fishing safety", "FISHING", "health drift knockback anti afk"},
                    {"Fishing HUD", "FISHING", "status hud overlay corner opacity"},
                    {"Mithril miner", "MINING", "mine mithril start stop key"},
                    {"Mining priority", "MINING", "priority blue green gray titanium msb"},
                    {"Self-learning mining", "MINING", "learn mining habits rotation"},
                    {"Foraging route", "FORAGING", "custom route walk warp waypoint steps load save"},
                    {"Selected trees", "FORAGING", "tree outline whitelist blacklist list only skip"},
                    {"Throw axe", "FORAGING", "throw axe range cooldown"},
                    {"Chop order", "FORAGING", "order trunk branches bottom top sweep"},
                    {"Look around while walking", "ROTATIONS", "free look camera rotate moving pathfinder"},
                    {"Rotation multiplier", "ROTATIONS", "speed multiplier turn pace"},
                    {"Self-learning rotations", "ROTATIONS", "learn mouse habits profile"},
                    {"Walking (pathfinder)", "ROTATIONS", "walk sprint run jump pathfinding lookat"},
                    {"Mudworm macro", "HUNTING", "mudworm etherwarp aotv rewarp"},
                    {"Lushlilac macro", "HUNTING", "lushlilac lilac azalea bush route etherwarp"},
                    {"Auto Lasso Reel", "HUNTING", "lasso reel hunting"},
                    {"Auto Catch", "HUNTING", "auto catch mobs lasso frog axolotl"},
                    {"Blatant rotations", "ROTATIONS", "blatant snap fast rotation"},
                    {"Etherwarp travel", "ROTATIONS", "etherwarp aotv warp travel teleport goto target"},
                    {"Kill mobs around you", "COMBAT", "combat kill mobs leash"}
                };

                for (String[] var23 : var14) {
                    Tabs.Tab var9 = Tabs.Tab.valueOf(var23[1]);
                    if (ModulesScreen.visible(var9) && matches(var0, var23[0], var23[2])) {
                        var1.add(new Tabs.Suggestion(var23[0], "settings · " + var9.title, var9.icon, () -> open(var9, null)));
                    }
                }

                for (String var21 : Recorder.names()) {
                    if (matches(var0, var21, "play replay recording preset")) {
                        var1.add(new Tabs.Suggestion("Play \"" + var21 + "\"", "recording", new ItemStack(Items.MUSIC_DISC_CAT), () -> {
                            var2.gui.setScreen(null);
                            Recorder.play(var2, var21, false);
                        }));
                    }
                }

                if (matches(var0, "start record new recording")) {
                    var1.add(new Tabs.Suggestion("Start a new recording", "recorder", new ItemStack(Items.REDSTONE), () -> {
                        var2.gui.setScreen(null);
                        Recorder.startCountdown(var2, Recorder.autoName());
                    }));
                }

                if (matches(var0, "release held keys stop holding all")) {
                    var1.add(new Tabs.Suggestion("Release all held keys", KeyHolder.heldCount() + " held", new ItemStack(Items.TRIPWIRE_HOOK), () -> {
                        KeyHolder.releaseAll();
                        closeSearch();
                    }));
                }

                if (matches(var0, "start stop macro run toggle")) {
                    var1.add(
                        new Tabs.Suggestion(
                            AltarMacroClient.anyRunning() ? "Stop the macro" : "Start the macro", "macro", new ItemStack(Items.REDSTONE_TORCH), () -> {
                                closeSearch();
                                AltarMacroClient.toggleSelected(var2);
                            }
                        )
                    );
                }
            }

            if (var1.size() > 8) {
                var1 = var1.subList(0, 8);
            }

            return var1;
        }
    }

    private static void runCommand(String var0) {
        Minecraft var1 = Minecraft.getInstance();
        closeSearch();
        if (var1.getConnection() != null && !var0.isBlank()) {
            var1.gui.setScreen(null);
            var1.getConnection().sendCommand(var0.trim());
        }
    }

    private static void submit() {
        if (!suggestions.isEmpty()) {
            GuiUtil.clickSound();
            suggestions.get(Math.max(0, Math.min(selected, suggestions.size() - 1))).action().run();
        }
    }

    public static boolean keyPressed(KeyEvent var0, Tabs.Tab var1) {
        int var2 = var0.key();
        boolean var3 = var0.hasControlDown();
        if (var3 && var2 == 15) {
            focusSearch();
            return true;
        } else if (var3 && var2 == 23) {
            open(Tabs.Tab.HOME, null);
            return true;
        } else if (picker && var2 == 41) {
            picker = false;
            return true;
        } else if (var3 && var2 >= 30 && var2 <= 38) {
            Tabs.Tab[] var8 = sidebar(var1);
            int var9 = var2 - 30;
            if (var9 < var8.length) {
                open(var8[var9], null);
            }

            return true;
        } else if (var3 && var2 == 16) {
            picker = !picker;
            pickScroll = 0.0;
            return true;
        } else if (var3 && var2 == 43) {
            Tabs.Tab[] var7 = sidebar(var1);
            int var5 = Arrays.asList(var7).indexOf(var1);
            int var6 = (Math.max(0, var5) + (var0.hasShiftDown() ? var7.length - 1 : 1)) % var7.length;
            open(var7[var6], null);
            return true;
        } else if (var0.hasAltDown() && var2 == 80) {
            back();
            return true;
        } else if (var0.hasAltDown() && var2 == 79) {
            forward();
            return true;
        } else if (!focused) {
            return false;
        } else {
            switch (var2) {
                case 4:
                    if (var3) {
                        allSelected = true;
                    }
                    break;
                case 25:
                    if (var3) {
                        if (allSelected) {
                            query.setLength(0);
                        }

                        allSelected = false;
                        String var4 = Minecraft.getInstance().keyboardHandler.getClipboard();
                        query.append(var4.replaceAll("[\\r\\n]", " "));
                        refresh();
                    }
                    break;
                case 40:
                case 88:
                    submit();
                    break;
                case 41:
                    closeSearch();
                    break;
                case 42:
                    if (!allSelected && !var3) {
                        if (!query.isEmpty()) {
                            query.setLength(query.length() - 1);
                        }
                    } else {
                        query.setLength(var3 && !allSelected ? Math.max(0, query.toString().trim().lastIndexOf(32) + 1) : 0);
                    }

                    allSelected = false;
                    refresh();
                    break;
                case 81:
                    selected = suggestions.isEmpty() ? 0 : (selected + 1) % suggestions.size();
                    break;
                case 82:
                    selected = suggestions.isEmpty() ? 0 : (selected + suggestions.size() - 1) % suggestions.size();
            }

            caretTime = System.currentTimeMillis();
            return true;
        }
    }

    public static boolean charTyped(CharacterEvent var0) {
        if (!focused) {
            return false;
        } else if (!var0.isAllowedChatCharacter()) {
            return true;
        } else {
            if (allSelected) {
                query.setLength(0);
            }

            allSelected = false;
            if (query.length() < 120) {
                query.append(var0.codepointAsString());
            }

            caretTime = System.currentTimeMillis();
            refresh();
            return true;
        }
    }

    public static boolean click(double var0, double var2, Tabs.Tab var4, AltarMacro var5) {
        Minecraft var6 = Minecraft.getInstance();
        int var7 = var6.getWindow().getGuiScaledWidth();
        if (focused && !suggestions.isEmpty() && var0 >= dropX && var0 < dropX + dropW && var2 >= dropY && var2 < dropY + dropH) {
            int var12 = (int)((var2 - dropY - 4.0) / 18.0);
            if (var12 >= 0 && var12 < suggestions.size()) {
                selected = var12;
                submit();
            }

            return true;
        } else {
            if (picker) {
                if (var0 < pickW()) {
                    pickClick(var0, var2, var4);
                    return true;
                }

                picker = false;
            }

            if (var2 >= 28.0 && var0 >= SIDEBAR_W) {
                if (focused && !inHomeSearch(var0, var2)) {
                    closeSearch();
                }

                return false;
            } else if (var0 < SIDEBAR_W) {
                Tabs.Tab[] var11 = sidebar(var4);

                for (int var13 = 0; var13 < var11.length; var13++) {
                    int var10 = 34 + var13 * 26;
                    if (var2 >= var10 && var2 < var10 + 24) {
                        if (overClose(var0, var2, var10)) {
                            GuiUtil.clickSound();
                            closeTab(var11[var13], var4);
                        } else {
                            GuiUtil.clickSound();
                            pressed = var11[var13];
                            pressY = var2;
                            dragging = false;
                        }

                        return true;
                    }
                }

                int var14 = var6.getWindow().getGuiScaledHeight();
                int var15 = 34 + var11.length * 26 + 4;
                if (var2 >= var15 && var2 < var15 + 20) {
                    GuiUtil.clickSound();
                    picker = true;
                    pickScroll = 0.0;
                    return true;
                } else if (var2 >= var14 - 26) {
                    GuiUtil.clickSound();
                    toggleCollapsed();
                    return true;
                } else {
                    if (focused) {
                        closeSearch();
                    }

                    return true;
                }
            } else if (var0 >= var7 - 22) {
                GuiUtil.clickSound();
                var6.gui.setScreen(null);
                return true;
            } else {
                int var8 = addressX();
                int var9 = addressW(var7);
                if (var0 >= var8 && var0 < var8 + var9) {
                    focusSearch();
                    return true;
                } else {
                    if (focused) {
                        closeSearch();
                    }

                    return true;
                }
            }
        }
    }

    private static int pickW() {
        return Math.max(SIDEBAR_W, 140);
    }

    public static int leftEdge() {
        return picker ? pickW() : SIDEBAR_W;
    }

    private static List<Tabs.PickRow> pickRows() {
        ArrayList var0 = new ArrayList();
        var0.add(new Tabs.PickRow("Hearth", null));

        for (Tabs.Tab var4 : new Tabs.Tab[]{Tabs.Tab.HOME, Tabs.Tab.MODULES, Tabs.Tab.SETTINGS, Tabs.Tab.FAILSAFES}) {
            var0.add(new Tabs.PickRow(null, var4));
        }

        for (ModulesScreen.Group var12 : ModulesScreen.GROUPS) {
            var0.add(new Tabs.PickRow(var12.name(), null));

            for (Tabs.Tab var8 : var12.tabs()) {
                var0.add(new Tabs.PickRow(null, var8));
            }
        }

        return var0;
    }

    private static int rowH(Tabs.PickRow var0) {
        return var0.tab() == null ? 16 : 20;
    }

    private static void drawPicker(GuiGraphicsExtractor var0, Font var1, Tabs.Tab var2, int var3, int var4, int var5) {
        int var6 = pickW();
        var0.nextStratum();
        var0.fill(0, 0, var6, var3, Theme.sidebar() | 0xFF000000);
        var0.fill(var6, 0, var6 + 1, var3, Theme.edge());
        boolean var7 = var4 < var6 && var5 >= 6 && var5 < 24;
        GuiUtil.roundedRect(var0, 4, 6, var6 - 8, 18, 6, var7 ? 822083583 : 419430399);
        var0.text(var1, "«  Back to tabs", 12, 11, var7 ? -593430 : -5002850, false);
        GuiUtil.roundedRect(var0, 4, 30, var6 - 8, 20, 6, Theme.active());
        var0.text(var1, "All modules", 12, 36, Theme.accent(), false);
        var0.text(var1, "Esc", var6 - 10 - var1.width("Esc"), 36, -5002850, false);
        List<Tabs.PickRow> var8 = pickRows();
        int var9 = 0;

        for (Tabs.PickRow var11 : var8) {
            var9 += rowH(var11);
        }

        int var20 = var3 - 56 - 6;
        pickScroll = Math.max(0.0, Math.min(pickScroll, (double)Math.max(0, var9 - var20)));
        var0.enableScissor(0, 56, var6, var3 - 6);
        MacroConfig var21 = AltarMacroClient.config();
        int var12 = 56 - (int)pickScroll;

        for (Tabs.PickRow var14 : var8) {
            if (var14.tab() == null) {
                var0.text(var1, var14.head().toUpperCase(Locale.ROOT), 10, var12 + 5, -8948865, false);
            } else {
                Tabs.Tab var15 = var14.tab();
                boolean var16 = ModulesScreen.visible(var15);
                boolean var17 = var4 < var6 && var5 >= var12 && var5 < var12 + 20 && var5 >= 56;
                if (var15 == var2) {
                    GuiUtil.roundedRect(var0, 4, var12, var6 - 8, 18, 5, Theme.active());
                } else if (var17) {
                    GuiUtil.roundedRect(var0, 4, var12, var6 - 8, 18, 5, 620756991);
                }

                var0.item(var15.icon, 8, var12 + 1);
                var0.text(var1, var1.plainSubstrByWidth(var15.title, var6 - 50), 28, var12 + 5, var16 ? -593430 : -5002850, false);
                boolean var18 = var21 != null && var21.closedTabs.contains(var15.name());
                String var19 = !var16 ? "off" : (var18 ? "+" : "●");
                var0.text(var1, var19, var6 - 10 - var1.width(var19), var12 + 5, !var16 ? -8948865 : (var18 ? -5002850 : Theme.accent()), false);
            }

            var12 += rowH(var14);
        }

        var0.disableScissor();
        if (var9 > var20) {
            int var22 = Math.max(16, var20 * var20 / var9);
            int var23 = 56 + (int)((var20 - var22) * pickScroll / (var9 - var20));
            GuiUtil.roundedRect(var0, var6 - 3, var23, 2, var22, 1, 1358954495);
        }
    }

    private static void pickClick(double var0, double var2, Tabs.Tab var4) {
        if (var2 >= 6.0 && var2 < 24.0) {
            GuiUtil.clickSound();
            picker = false;
        } else if (!(var2 < 56.0)) {
            int var5 = 56 - (int)pickScroll;

            for (Tabs.PickRow var7 : pickRows()) {
                int var8 = rowH(var7);
                if (var7.tab() != null && var2 >= var5 && var2 < var5 + var8) {
                    GuiUtil.clickSound();
                    Tabs.Tab var9 = var7.tab();
                    MacroConfig var10 = AltarMacroClient.config();
                    if (!ModulesScreen.visible(var9)) {
                        ModulesScreen.setModule(var10, var9, true);
                    }

                    picker = false;
                    open(var9, null);
                    return;
                }

                var5 += var8;
            }
        }
    }

    public static boolean scroll(double var0, double var2, double var4) {
        if (picker && !(var0 >= pickW())) {
            pickScroll = Math.max(0.0, pickScroll - var4 * 20.0 * 2.0);
            return true;
        } else {
            return false;
        }
    }

    public static boolean sideButton(int var0) {
        if (var0 == 3) {
            back();
            return true;
        } else if (var0 == 4) {
            forward();
            return true;
        } else {
            return false;
        }
    }

    private static boolean inHomeSearch(double var0, double var2) {
        return current == Tabs.Tab.HOME && HomeScreen.searchHit(var0, var2);
    }

    private static int addressX() {
        return SIDEBAR_W + 10;
    }

    private static int addressW(int var0) {
        return Math.max(80, var0 - addressX() - 190);
    }

    public static void drawBackground(GuiGraphicsExtractor var0, int var1, int var2) {
        var0.fill(0, 0, var1, var2, Theme.backdrop());
        Cozy.pageBackground(var0, var1, var2);
    }

    public static void drawChrome(GuiGraphicsExtractor var0, Font var1, Tabs.Tab var2, int var3, int var4, int var5, int var6) {
        Tabs.Tab[] var7 = sidebar(var2);
        boolean var8 = SIDEBAR_W == 34;
        var0.fill(0, 0, SIDEBAR_W, var4, Theme.sidebar());
        var0.fill(SIDEBAR_W, 0, SIDEBAR_W + 1, var4, Theme.edge());
        Matrix3x2fStack var9 = var0.pose();
        var0.item(Tabs.Tab.HOME.icon, var8 ? (SIDEBAR_W - 16) / 2 : 9, 7);
        if (!var8) {
            var0.text(var1, "Hearth", 30, 11, Theme.accent(), true);
        }

        var0.fill(6, 29, SIDEBAR_W - 6, 30, 419430399);
        int var10 = Arrays.asList(var7).indexOf(var2);
        if (var10 >= 0) {
            float var11 = 34 + var10 * 26;
            long var12 = System.nanoTime();
            float var14 = Math.min(0.1F, (float)(var12 - lastFrame) / 1.0E9F);
            lastFrame = var12;
            hlY = hlY < 0.0F ? var11 : hlY + (var11 - hlY) * Math.min(1.0F, var14 * 16.0F);
            if (Math.abs(var11 - hlY) < 0.3F) {
                hlY = var11;
            }

            int var15 = Math.round(hlY);
            GuiUtil.roundedRect(var0, 4, var15, SIDEBAR_W - 8, 24, 6, Theme.active());
            if (Theme.gradient()) {
                GuiUtil.accentRect(var0, 4, var15, SIDEBAR_W - 8, 24, 6, 80);
            }

            var0.fill(1, var15 + 6, 3, var15 + 24 - 6, Theme.accent());
        }

        for (int var38 = 0; var38 < var7.length; var38++) {
            Tabs.Tab var40 = var7[var38];
            int var13 = 34 + var38 * 26;
            boolean var43 = var40 == var2;
            if (dragging && var40 == pressed) {
                GuiUtil.roundedPanel(var0, 3, var13 - 1, SIDEBAR_W - 6, 26, 7, 822083583, Theme.accent());
            }

            boolean var45 = var5 >= 4 && var5 < SIDEBAR_W - 4 && var6 >= var13 && var6 < var13 + 24;
            if (!var43 && var45) {
                GuiUtil.roundedRect(var0, 4, var13, SIDEBAR_W - 8, 24, 6, 620756991);
            }

            int var16 = var8 ? (SIDEBAR_W - 16) / 2 : 10;
            var0.item(var40.icon, var16, var13 + 4);
            if (!var8) {
                var0.text(var1, var1.plainSubstrByWidth(var40.title, SIDEBAR_W - 40), 32, var13 + 8, var43 ? -593430 : -5002850, false);
                String var17 = var40 == Tabs.Tab.RECORDER && Recorder.recording()
                    ? "●"
                    : (
                        var40 == Tabs.Tab.RECORDER && Recorder.playing()
                            ? "▶"
                            : (
                                var40 == Tabs.Tab.SCHEDULER && Scheduler.running()
                                    ? "●"
                                    : (
                                        var40 == Tabs.Tab.KEYS && KeyHolder.heldCount() > 0
                                            ? String.valueOf(KeyHolder.heldCount())
                                            : (var40 == Tabs.Tab.ALTAR && AltarMacroClient.anyRunning() ? "●" : "")
                                    )
                            )
                    );
                if (!var17.isEmpty() && !var45) {
                    int var18 = var40 == Tabs.Tab.RECORDER && Recorder.recording() ? -2075061 : Theme.accent();
                    var0.text(var1, var17, SIDEBAR_W - 12 - var1.width(var17), var13 + 8, var18, false);
                }
            }

            if (var45) {
                int var48 = closeX();
                boolean var51 = overClose(var5, var6, var13);
                if (var51) {
                    GuiUtil.roundedRect(var0, var48 - 2, var13 + 5, 14, 14, 4, 1090519039);
                }

                var0.text(var1, "✕", var48 + 1, var13 + 8, var51 ? -593430 : -5002850, false);
            }

            if (var8 && var45 && !var43) {
                int var49 = var1.width(var40.title) + 10;
                GuiUtil.roundedRect(var0, SIDEBAR_W + 4, var13 + 4, var49, 16, 4, Theme.toolbar());
                var0.text(var1, var40.title, SIDEBAR_W + 9, var13 + 8, -593430, false);
            }
        }

        int var39 = 34 + var7.length * 26 + 4;
        boolean var41 = var5 < SIDEBAR_W && var6 >= var39 && var6 < var39 + 20;
        if (var41) {
            GuiUtil.roundedRect(var0, 4, var39, SIDEBAR_W - 8, 20, 6, 620756991);
        }

        var0.text(var1, var8 ? "+" : "+  All modules", var8 ? SIDEBAR_W / 2 - 3 : 12, var39 + 6, -5002850, false);
        if (!var8 && var4 - 60 > var39 + 24) {
            Cozy.candle(var0, SIDEBAR_W - 22, var4 - 52);
        }

        boolean var42 = var5 < SIDEBAR_W && var6 >= var4 - 26;
        if (var42) {
            GuiUtil.roundedRect(var0, 4, var4 - 24, SIDEBAR_W - 8, 20, 6, 620756991);
        }

        String var44 = var8 ? "»" : "«  Collapse";
        var0.text(var1, var44, var8 ? SIDEBAR_W / 2 - 3 : 12, var4 - 18, -5002850, false);
        if (picker) {
            drawPicker(var0, var1, var2, var4, var5, var6);
        }

        var0.fill(SIDEBAR_W + 1, 0, var3, 28, Theme.toolbar());
        var0.fill(SIDEBAR_W + 1, 28, var3, 29, 1073741824);
        int var46 = addressX();
        int var47 = addressW(var3);
        byte var50 = 5;
        byte var52 = 18;
        boolean var19 = var5 >= var46 && var5 < var46 + var47 && var6 >= var50 && var6 < var50 + var52;
        boolean var20 = var2 == Tabs.Tab.HOME;
        boolean var21 = focused && !var20;
        GuiUtil.roundedRect(var0, var46, var50, var47, var52, 9, var21 ? Theme.accent() : (var19 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var0, var46 + 1, var50 + 1, var47 - 2, var52 - 2, 8, Theme.field());
        Matrix3x2fStack var22 = var0.pose();
        var22.pushMatrix();
        var22.translate(var46 + 6, var50 + 2);
        var22.scale(1.6F, 1.6F);
        var0.text(var1, "⌕", 0, 0, -5002850, false);
        var22.popMatrix();
        int var23 = var46 + 22;
        if (var21) {
            drawQuery(var0, var1, var23, var50 + 5, var47 - 28, "Search pages, settings, modules or type a /command");
        } else {
            var0.text(var1, "Search", var23, var50 + 5, -2130706433, false);
        }

        boolean var24 = var5 >= var3 - 22 && var6 < 28;
        if (var24) {
            GuiUtil.roundedRect(var0, var3 - 21, var50, 18, 18, 9, -4045510);
        }

        var0.text(var1, "✕", var3 - 15, var50 + 5, var24 ? -1 : -5002850, false);
        int var25 = var3 - 28;
        Minecraft var26 = Minecraft.getInstance();
        if (var26.player != null) {
            var25 -= 14;
            PlayerFaceExtractor.extractRenderState(var0, var26.player.getSkin(), var25, var50 + 2, 14);
        }

        String var27 = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        var25 -= var1.width(var27) + 6;
        var0.text(var1, var27, var25, var50 + 5, -593430, false);
        String var28 = null;
        int var29 = -5002850;
        if (Recorder.recording()) {
            var28 = "● REC " + Recorder.clock(Recorder.recordTicks());
            var29 = -2075061;
        } else if (Recorder.playing()) {
            var28 = "▶ " + Recorder.playingName();
            var29 = Theme.accent();
        } else if (AltarMacroClient.anyRunning()) {
            var28 = "● Macro running";
            var29 = -8070750;
        } else if (KeyHolder.heldCount() > 0) {
            var28 = KeyHolder.heldCount() + " key" + (KeyHolder.heldCount() == 1 ? "" : "s") + " held";
            var29 = Theme.accent();
        }

        if (var28 != null) {
            var28 = var1.plainSubstrByWidth(var28, 96);
            int var30 = var1.width(var28) + 14;
            int var31 = var25 - 8 - var30;
            GuiUtil.roundedRect(var0, var31, var50 + 1, var30, 16, 8, 587202559);
            var0.text(var1, var28, var31 + 7, var50 + 5, var29, false);
        }

        if (focused && !suggestions.isEmpty()) {
            int var55 = anchorX >= 0 ? anchorX : var46;
            int var56 = anchorX >= 0 ? anchorY : var50 + var52 + 2;
            int var32 = anchorX >= 0 ? anchorW : var47;
            dropX = var55;
            dropY = var56;
            dropW = var32;
            dropH = suggestions.size() * 18 + 8;
            GuiUtil.roundedPanel(var0, var55, var56, var32, dropH, 8, Theme.toolbar(), Theme.edge());

            for (int var33 = 0; var33 < suggestions.size(); var33++) {
                Tabs.Suggestion var34 = suggestions.get(var33);
                int var35 = var56 + 4 + var33 * 18;
                boolean var36 = var5 >= var55 && var5 < var55 + var32 && var6 >= var35 && var6 < var35 + 18;
                if (var36) {
                    selected = var33;
                }

                if (var33 == selected) {
                    GuiUtil.roundedRect(var0, var55 + 4, var35, var32 - 8, 18, 5, Theme.accent(64));
                }

                var0.item(var34.icon(), var55 + 8, var35 + 1);
                var0.text(var1, var1.plainSubstrByWidth(var34.label(), var32 - 120), var55 + 30, var35 + 5, -593430, false);
                String var37 = var1.plainSubstrByWidth(var34.hint(), 90);
                var0.text(var1, var37, var55 + var32 - 10 - var1.width(var37), var35 + 5, -5002850, false);
            }
        } else {
            dropW = 0;
        }

        anchorX = -1;
    }

    public static void drawQuery(GuiGraphicsExtractor var0, Font var1, int var2, int var3, int var4, String var5) {
        String var6 = query.toString();
        if (var6.isEmpty()) {
            var0.text(var1, var5, var2, var3, -2130706433, false);
        }

        String var7 = var6;

        while (var1.width(var7) > var4 - 4 && !var7.isEmpty()) {
            var7 = var7.substring(1);
        }

        if (allSelected && !var6.isEmpty()) {
            var0.fill(var2 - 1, var3 - 1, var2 + var1.width(var7) + 1, var3 + 9, Theme.accent(112));
        }

        var0.text(var1, var7, var2, var3, -593430, false);
        if (focused && (System.currentTimeMillis() - caretTime) % 1000L < 550L) {
            int var8 = var2 + var1.width(var7);
            var0.fill(var8, var3 - 1, var8 + 1, var3 + 9, -593430);
        }
    }

    private record PickRow(String head, Tabs.Tab tab) {
    }

    public record Suggestion(String label, String hint, ItemStack icon, Runnable action) {
    }

    public static enum Tab {
        HOME("Home", "hearth://home", new ItemStack(Items.CAMPFIRE), "start new tab homepage cosy"),
        ALTAR("Altar", "hearth://altar", new ItemStack(Items.END_CRYSTAL), "altar dragon donate macro profit leaderboard flips"),
        CRAFT("Bazaar", "hearth://bazaar", new ItemStack(Items.CRAFTING_TABLE), "craft bazaar flipper flip flipping margin spread queue recipe buy order sell offer"),
        STATS("Stats", "hearth://stats", new ItemStack(Items.CLOCK), "stats profit hours time money coins"),
        KEYS("Key Holder", "hearth://keys", new ItemStack(Items.TRIPWIRE_HOOK), "keys keyboard sticky hold toggle wooting key holder"),
        RECORDER("Recorder", "hearth://recorder", new ItemStack(Items.REPEATER), "myom make your own macro record recorder replay play presets loader keys"),
        SCHEDULER(
            "Scheduler",
            "hearth://scheduler",
            new ItemStack(Items.BELL),
            "scheduler schedule timer plan actions after each other time queue order chain tasks repeat break disconnect rejoin"
        ),
        DUNGEONS(
            "Dungeons",
            "hearth://dungeons",
            new ItemStack(Items.WITHER_SKELETON_SKULL),
            "dungeons wardrobe swapper wd armor sets leap spirit leap menu teammates"
        ),
        FISHING("Fishing", "hearth://fishing", new ItemStack(Items.FISHING_ROD), "fishing autofish auto fish bite sea creature hyperion kill anti afk bob"),
        MINING(
            "Mining",
            "hearth://mining",
            new ItemStack(Items.DIAMOND_PICKAXE),
            "mining mithril miner mine titanium msb mining speed boost dwarven mines blue green gray"
        ),
        FORAGING(
            "Foraging",
            "hearth://foraging",
            new ItemStack(Items.DIAMOND_AXE),
            "foraging forage galatea tree trees fig mangrove log logs axe throw sweep chop wood"
        ),
        HUNTING(
            "Hunting",
            "hearth://hunting",
            new ItemStack(Items.ENDER_EYE),
            "hunting hunt mudworm lushlilac lilac azalea bush etherwarp aotv aspect of the void galatea shard warp mana"
        ),
        COMBAT("Combat", "hearth://combat", new ItemStack(Items.IRON_SWORD), "combat fight kill mobs slayer grind attack aura zombie spider sword"),
        CATCH("Auto Catch", "hearth://catch", new ItemStack(Items.LEAD), "auto catch hunting mobs lasso reel frog axolotl shard kill catch"),
        VISUALS("Visuals", "hearth://visuals", new ItemStack(Items.SPYGLASS), "visuals pack disabler resource pack fullbright brightness gamma night vision font vignette sparkles gui look"),
        BAZAAR_UNLOCKER("Bazaar Unlocker", "hearth://bazaarunlocker", new ItemStack(Items.GOLD_INGOT), "bazaar unlocker unlock bazaar coming soon"),
        RIFT("Rift", "hearth://rift", new ItemStack(Items.ENDER_PEARL), "rift motes timecharm vampire slayer wizard quest coming soon"),
        FAILSAFES(
            "Failsafes",
            "hearth://failsafes",
            new ItemStack(Items.SHIELD),
            "failsafes failsafe safety stop alert sound health death stuck inventory full restart rotation teleport disconnect"
        ),
        NPCS("NPC finder", "hearth://npcs", new ItemStack(Items.VILLAGER_SPAWN_EGG), "npc npcs finder find quest quests wiki location where walk talk accept"),
        ROTATIONS(
            "Rotations",
            "hearth://rotations",
            new ItemStack(Items.COMPASS),
            "rotations rotation multiplier speed turn smooth learn self learning curve tremor reaction walk sprint jump lookat"
        ),
        MISC("Misc", "hearth://misc", new ItemStack(Items.NAME_TAG), "misc name changer nick fake name server id hider hide streamer"),
        MODULES("Modules", "hearth://modules", new ItemStack(Items.CHEST), "modules features enable disable turn off on toggle"),
        SETTINGS(
            "Settings",
            "hearth://settings",
            new ItemStack(Items.COMPARATOR),
            "settings options delay speed colour color theme look opacity background accent hotbar order"
        );

        public final String title;
        public final String url;
        public final String keywords;
        public final ItemStack icon;

        private Tab(String nullxx, String nullxxx, ItemStack nullxxxx, String nullxxxxx) {
            this.title = nullxx;
            this.url = nullxxx;
            this.icon = nullxxxx;
            this.keywords = nullxxxxx;
        }
    }
}
