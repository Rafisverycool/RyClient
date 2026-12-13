package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.altar.AltarScreen;
import com.ryclient.gui.altar.StatsScreen;
import com.ryclient.gui.bazaar.CraftScreen;
import com.ryclient.gui.bazaarunlocker.BazaarUnlockerScreen;
import com.ryclient.gui.dungeons.DungeonsScreen;
import com.ryclient.gui.keys.KeysScreen;
import com.ryclient.gui.misc.MiscScreen;
import com.ryclient.gui.npc.NpcScreen;
import com.ryclient.gui.recorder.MyomScreen;
import com.ryclient.gui.rift.RiftScreen;
import com.ryclient.gui.scheduler.SchedulerScreen;
import com.ryclient.gui.skills.SkillsScreen;
import com.ryclient.gui.visuals.VisualsScreen;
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

/** Browser-style tabs: which pages exist, opening, closing and switching them. */
public final class Tabs {
    public static final int SIDEBAR_FULL = 112;
    public static final int SIDEBAR_SLIM = 34;
    public static int SIDEBAR_W = 112;
    public static final int BAR_Y = 0;
    public static final int BAR_H = 28;
    public static final int TOP = 36;
    public static int CONTENT_X = SIDEBAR_W + 10;
    static final int TAB_H = 24;
    static final int TABS_Y = 34;
    static boolean collapsedLoaded;
    public static final int TEXT = -593430;
    public static final int MUTED = -5002850;
    public static final int HOVER = 620756991;
    static Tabs.Tab current = Tabs.Tab.HOME;
    static final Deque<Tabs.Tab> BACK = new ArrayDeque<>();
    static final Deque<Tabs.Tab> FORWARD = new ArrayDeque<>();
    static Tabs.Tab pressed;
    static float hlY = -1.0F;
    static long lastFrame = System.nanoTime();
    static double pressY;
    static boolean dragging;
    static final StringBuilder query = new StringBuilder();
    static boolean focused;
    static boolean allSelected;
    static int selected;
    static List<Tabs.Suggestion> suggestions = List.of();
    static long caretTime;
    static int anchorX = -1;
    static int anchorY;
    static int anchorW;
    static int dropX;
    static int dropY;
    static int dropW;
    static int dropH;
    static final Object SEARCH_INPUT = new Object();
    static boolean picker;
    static double pickScroll;
    static final int PICK_ROW = 20;
    static final int PICK_HEAD = 16;
    static final int PICK_TOP = 56;
    static final int ROW = 18;

    public static int centerX(int var0, int var1) {
        return CONTENT_X + Math.max(0, (var0 - CONTENT_X - 10 - var1) / 2);
    }

    public static int contentW(int var0) {
        return var0 - CONTENT_X - 10;
    }

    static void loadCollapsed() {
        if (!collapsedLoaded) {
            collapsedLoaded = true;
            MacroConfig var0 = RyClient.config();
            setCollapsed(var0 != null && var0.sidebarCollapsed);
        }
    }

    static void setCollapsed(boolean var0) {
        SIDEBAR_W = var0 ? 34 : 112;
        CONTENT_X = SIDEBAR_W + 10;
    }

    static void toggleCollapsed() {
        MacroConfig var0 = RyClient.config();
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

        MacroConfig var2 = RyClient.config();
        if (var2 != null && var2.closedTabs.remove(var0.name())) {
            var2.save();
        }

        if (var0 != current) {
            BACK.push(current);
            FORWARD.clear();
        }

        show(var0);
    }

    static void show(Tabs.Tab var0) {
        current = var0;
        TabSearch.closeSearch();
        Minecraft.getInstance().gui.setScreen(create(var0));
    }

    public static Screen create(Tabs.Tab var0) {
        loadCollapsed();
        AltarMacro var1 = RyClient.macro();

        return (Screen)(switch (var0) {
            case HOME -> new HomeScreen();
            case ALTAR -> new AltarScreen(var1);
            case CRAFT -> new CraftScreen(null, var1);
            case STATS -> new StatsScreen(var1);
            case KEYS -> new KeysScreen();
            case RECORDER -> new MyomScreen();
            case SCHEDULER -> new SchedulerScreen();
            case DUNGEONS -> new DungeonsScreen();
            case FISHING -> new SkillsScreen();
            case MINING -> new SkillsScreen(2);
            case FORAGING -> new SkillsScreen(3);
            case HUNTING -> new SkillsScreen(5);
            case COMBAT -> new SkillsScreen(7);
            case CATCH -> new SkillsScreen(5);
            case FAILSAFES -> new SkillsScreen(4);
            case NPCS -> new NpcScreen();
            case RIFT -> new RiftScreen();
            case VISUALS -> new com.ryclient.gui.visuals.VisualsScreen();
            case BAZAAR_UNLOCKER -> new com.ryclient.gui.bazaarunlocker.BazaarUnlockerScreen();
            case ROTATIONS -> new SkillsScreen(true);
            case MISC -> new MiscScreen();
            case MODULES -> new ModulesScreen();
            case SETTINGS -> new SettingsScreen(null, var1);
        });
    }

    public static Tabs.Tab[] shown() {
        MacroConfig var0 = RyClient.config();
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
                ArrayList<Tabs.Tab> var3 = new ArrayList<>(Arrays.asList(TabChrome.sidebar(var2)));
                int var4 = Math.max(0, Math.min(var3.size() - 1, (int)Math.floor((var0 - 34.0) / 26.0)));
                if (var3.indexOf(pressed) != var4) {
                    var3.remove(pressed);
                    var3.add(var4, pressed);
                    MacroConfig var5 = RyClient.config();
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
                RyClient.config().save();
            } else if (var0 != current) {
                open(var0, null);
            }
        }
    }

    static void closeTab(Tabs.Tab var0, Tabs.Tab var1) {
        MacroConfig var2 = RyClient.config();
        Tabs.Tab[] var3 = TabChrome.sidebar(var1);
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

    static boolean overClose(double var0, double var2, int var4) {
        int var5 = closeX();
        return var0 >= var5 - 2 && var0 < var5 + 12 && var2 >= var4 + 5 && var2 < var4 + 24 - 5;
    }

    static int closeX() {
        return SIDEBAR_W == 34 ? SIDEBAR_W - 12 : SIDEBAR_W - 20;
    }

    static void back() {
        if (!BACK.isEmpty()) {
            FORWARD.push(current);
            show(BACK.pop());
        }
    }

    static void forward() {
        if (!FORWARD.isEmpty()) {
            BACK.push(current);
            show(FORWARD.pop());
        }
    }

    public static boolean click(double var0, double var2, Tabs.Tab var4, AltarMacro var5) {
        Minecraft var6 = Minecraft.getInstance();
        int var7 = var6.getWindow().getGuiScaledWidth();
        if (focused && !suggestions.isEmpty() && var0 >= dropX && var0 < dropX + dropW && var2 >= dropY && var2 < dropY + dropH) {
            int var12 = (int)((var2 - dropY - 4.0) / 18.0);
            if (var12 >= 0 && var12 < suggestions.size()) {
                selected = var12;
                TabSearch.submit();
            }

            return true;
        } else {
            if (picker) {
                if (var0 < TabPicker.pickW()) {
                    TabPicker.pickClick(var0, var2, var4);
                    return true;
                }

                picker = false;
            }

            if (var2 >= 28.0 && var0 >= SIDEBAR_W) {
                if (focused && !TabSearch.inHomeSearch(var0, var2)) {
                    TabSearch.closeSearch();
                }

                return false;
            } else if (var0 < SIDEBAR_W) {
                Tabs.Tab[] var11 = TabChrome.sidebar(var4);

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
                        TabSearch.closeSearch();
                    }

                    return true;
                }
            } else if (var0 >= var7 - 22) {
                GuiUtil.clickSound();
                var6.gui.setScreen(null);
                return true;
            } else {
                int var8 = TabChrome.addressX();
                int var9 = TabChrome.addressW(var7);
                if (var0 >= var8 && var0 < var8 + var9) {
                    TabSearch.focusSearch();
                    return true;
                } else {
                    if (focused) {
                        TabSearch.closeSearch();
                    }

                    return true;
                }
            }
        }
    }

    record PickRow(String head, Tabs.Tab tab) {
    }

    public record Suggestion(String label, String hint, ItemStack icon, Runnable action) {
    }

    public static enum Tab {
        HOME("Home", "ryclient://home", new ItemStack(Items.CAMPFIRE), "start new tab homepage cosy"),
        ALTAR("Altar", "ryclient://altar", new ItemStack(Items.END_CRYSTAL), "altar dragon donate macro profit leaderboard flips"),
        CRAFT("Bazaar", "ryclient://bazaar", new ItemStack(Items.CRAFTING_TABLE), "craft bazaar flipper flip flipping margin spread queue recipe buy order sell offer"),
        STATS("Stats", "ryclient://stats", new ItemStack(Items.CLOCK), "stats profit hours time money coins"),
        KEYS("Key Holder", "ryclient://keys", new ItemStack(Items.TRIPWIRE_HOOK), "keys keyboard sticky hold toggle wooting key holder"),
        RECORDER("Recorder", "ryclient://recorder", new ItemStack(Items.REPEATER), "myom make your own macro record recorder replay play presets loader keys"),
        SCHEDULER(
            "Scheduler",
            "ryclient://scheduler",
            new ItemStack(Items.BELL),
            "scheduler schedule timer plan actions after each other time queue order chain tasks repeat break disconnect rejoin"
        ),
        DUNGEONS(
            "Dungeons",
            "ryclient://dungeons",
            new ItemStack(Items.WITHER_SKELETON_SKULL),
            "dungeons wardrobe swapper wd armor sets leap spirit leap menu teammates"
        ),
        FISHING("Fishing", "ryclient://fishing", new ItemStack(Items.FISHING_ROD), "fishing autofish auto fish bite sea creature hyperion kill anti afk bob"),
        MINING(
            "Mining",
            "ryclient://mining",
            new ItemStack(Items.DIAMOND_PICKAXE),
            "mining mithril miner mine titanium msb mining speed boost dwarven mines blue green gray"
        ),
        FORAGING(
            "Foraging",
            "ryclient://foraging",
            new ItemStack(Items.DIAMOND_AXE),
            "foraging forage galatea tree trees fig mangrove log logs axe throw sweep chop wood"
        ),
        HUNTING(
            "Hunting",
            "ryclient://hunting",
            new ItemStack(Items.ENDER_EYE),
            "hunting hunt mudworm lushlilac lilac azalea bush etherwarp aotv aspect of the void galatea shard warp mana"
        ),
        COMBAT("Combat", "ryclient://combat", new ItemStack(Items.IRON_SWORD), "combat fight kill mobs slayer grind attack aura zombie spider sword"),
        CATCH("Auto Catch", "ryclient://catch", new ItemStack(Items.LEAD), "auto catch hunting mobs lasso reel frog axolotl shard kill catch"),
        VISUALS("Visuals", "ryclient://visuals", new ItemStack(Items.SPYGLASS), "visuals pack disabler resource pack fullbright brightness gamma night vision font vignette sparkles gui look"),
        BAZAAR_UNLOCKER("Bazaar Unlocker", "ryclient://bazaarunlocker", new ItemStack(Items.GOLD_INGOT), "bazaar unlocker unlock bazaar coming soon"),
        RIFT("Rift", "ryclient://rift", new ItemStack(Items.ENDER_PEARL), "rift motes timecharm vampire slayer wizard quest coming soon"),
        FAILSAFES(
            "Failsafes",
            "ryclient://failsafes",
            new ItemStack(Items.SHIELD),
            "failsafes failsafe safety stop alert sound health death stuck inventory full restart rotation teleport disconnect"
        ),
        NPCS("NPC finder", "ryclient://npcs", new ItemStack(Items.VILLAGER_SPAWN_EGG), "npc npcs finder find quest quests wiki location where walk talk accept"),
        ROTATIONS(
            "Rotations",
            "ryclient://rotations",
            new ItemStack(Items.COMPASS),
            "rotations rotation multiplier speed turn smooth learn self learning curve tremor reaction walk sprint jump lookat"
        ),
        MISC("Misc", "ryclient://misc", new ItemStack(Items.NAME_TAG), "misc name changer nick fake name server id hider hide streamer"),
        MODULES("Modules", "ryclient://modules", new ItemStack(Items.CHEST), "modules features enable disable turn off on toggle"),
        SETTINGS(
            "Settings",
            "ryclient://settings",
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
