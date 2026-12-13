package com.ryclient.gui;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.gui.altar.AltarScreen;
import com.ryclient.gui.altar.StatsScreen;
import com.ryclient.gui.bazaar.CraftScreen;
import com.ryclient.gui.bazaarunlocker.BazaarUnlockerScreen;
import com.ryclient.gui.dashboard.DashboardScreen;
import com.ryclient.gui.dungeons.DungeonsScreen;
import com.ryclient.gui.keys.KeysScreen;
import com.ryclient.gui.misc.MiscScreen;
import com.ryclient.gui.npc.NpcScreen;
import com.ryclient.gui.recorder.MyomScreen;
import com.ryclient.gui.rift.RiftScreen;
import com.ryclient.gui.scheduler.SchedulerScreen;
import com.ryclient.gui.skills.SkillsScreen;
import com.ryclient.gui.visuals.VisualsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Every RyClient page and how to open it. The main menu is {@link DashboardScreen}; each module's settings page draws
 * a slim bar on top (see {@link BrowserScreen}) with a button back to the menu.
 */
public final class Tabs {
    /** Height of the bar above a settings page. */
    public static final int BAR_H = 28;
    /** Where page content starts. */
    public static final int TOP = 36;
    /** No sidebar any more: kept at 0 for the page effects that used to start after it. */
    public static final int SIDEBAR_W = 0;
    public static final int CONTENT_X = 10;
    private static Tabs.Tab current = Tabs.Tab.HOME;

    private Tabs() {
    }

    public static int centerX(int width, int w) {
        return CONTENT_X + Math.max(0, (width - CONTENT_X - 10 - w) / 2);
    }

    public static int contentW(int width) {
        return width - CONTENT_X - 10;
    }

    public static Tabs.Tab current() {
        return current;
    }

    public static void setCurrent(Tabs.Tab tab) {
        current = tab;
    }

    /** Opens a page (Home and Modules are the dashboard). */
    public static void open(Tabs.Tab tab, AltarMacro macro) {
        Minecraft.getInstance().gui.setScreen(create(tab));
    }

    /** Back to the main menu. */
    public static void menu() {
        GuiUtil.clickSound();
        Minecraft.getInstance().gui.setScreen(new DashboardScreen());
    }

    public static Screen create(Tabs.Tab tab) {
        AltarMacro macro = RyClient.macro();
        if (tab != Tabs.Tab.HOME && tab != Tabs.Tab.MODULES) {
            current = tab;
        }
        return switch (tab) {
            case HOME, MODULES -> new DashboardScreen();
            case ALTAR -> new AltarScreen(macro);
            case CRAFT -> new CraftScreen(null, macro);
            case STATS -> new StatsScreen(macro);
            case KEYS -> new KeysScreen();
            case RECORDER -> new MyomScreen();
            case SCHEDULER -> new SchedulerScreen();
            case DUNGEONS -> new DungeonsScreen();
            case FISHING -> new SkillsScreen();
            case MINING -> new SkillsScreen(2);
            case FORAGING -> new SkillsScreen(3);
            case HUNTING, CATCH -> new SkillsScreen(5);
            case COMBAT -> new SkillsScreen(7);
            case FAILSAFES -> new SkillsScreen(4);
            case NPCS -> new NpcScreen();
            case RIFT -> new RiftScreen();
            case VISUALS -> new VisualsScreen();
            case BAZAAR_UNLOCKER -> new BazaarUnlockerScreen();
            case ROTATIONS -> new SkillsScreen(true);
            case MISC -> new MiscScreen();
            case SETTINGS -> new SettingsScreen(null, macro);
        };
    }

    /** Clicks on the bar above a settings page: the menu button and the close button. */
    public static boolean click(double x, double y, Tabs.Tab tab, AltarMacro macro) {
        if (y >= BAR_H) {
            return false;
        }
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        if (x >= BrowserScreen.MENU_X && x < BrowserScreen.MENU_X + BrowserScreen.MENU_W) {
            menu();
        } else if (x >= width - 26) {
            GuiUtil.clickSound();
            Minecraft.getInstance().gui.setScreen(null);
        }
        return true;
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
