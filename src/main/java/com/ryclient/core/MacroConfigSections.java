package com.ryclient.core;

import com.ryclient.altar.calc.DragonCalc;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.loader.api.FabricLoader;

/** The setting groups saved inside ryclient.json (one class per feature). */
public abstract class MacroConfigSections {

    public static class Calc {
        public double bonusChance = 0.45;
        public boolean bonusOnAllPieces = true;
        public Map<String, Integer> fragmentsPerPiece = new LinkedHashMap<>();
        public Map<String, Integer> essence = new LinkedHashMap<>();
        public List<MacroConfig.Drop> bonusDrops = new ArrayList<>(
            List.of(
                MacroConfig.Drop.of("FRAGMENT", 15.0, 20.0, 0.8193),
                MacroConfig.Drop.of("RITUAL_RESIDUE", 1.0, 1.0, 0.1084),
                MacroConfig.Drop.of("SUMMONING_EYE", 1.0, 1.0, 0.0482),
                MacroConfig.Drop.of("DRAGON_HORN", 1.0, 1.0, 0.0241)
            )
        );

        public Calc() {
            this.fragmentsPerPiece.put("Helmet", 50);
            this.fragmentsPerPiece.put("Chestplate", 80);
            this.fragmentsPerPiece.put("Leggings", 70);
            this.fragmentsPerPiece.put("Boots", 40);

            for (String var4 : DragonCalc.TYPES) {
                int[] var5 = switch (var4) {
                    case "Superior" -> new int[]{50, 80, 70, 40};
                    case "Holy" -> new int[]{35, 50, 45, 30};
                    default -> new int[]{25, 40, 35, 20};
                };

                for (int var6 = 0; var6 < DragonCalc.PIECES.length; var6++) {
                    this.essence.put(var4 + " " + DragonCalc.PIECES[var6], var5[var6]);
                }
            }
        }
    }

    public static class ChainTask {
        public String type = "wait";
        public String arg = "";
        public int n = 1;
        public boolean timed = false;
    }

    public static class VisualsCfg {
        /** Misc: sell the inventory when it fills up during a macro (bazaar + /trade, or the Hub Builder with no cookie). */
        public boolean autoSell = true;
        /** Key that turns the quest runner on and off (-1: none), like the fighter / hunter keys. */
        public int questKey = -1;
        public boolean packDisabler = false;
        /** Profit / rates tracker on the HUD. */
        public boolean rateTracker = false;
        /** RyClient's messages in chat. */
        public boolean chatMessages = true;
        /** Debug log files (ryclient/logs). */
        public boolean fileLogs = true;
        /** OPSEC mode: no RyClient chat, no logs, no trackers (overrides the three above). */
        public boolean opsec = false;
        public boolean fullbright = false;
        public int font = 0;
        public boolean vignette = true;
        public boolean sparkles = true;
        /** Item changer: client-side look of items. Swaps: SkyBlock id (or vanilla id) -> vanilla item id. */
        public boolean itemChanger = true;
        public Map<String, String> itemSwaps = new LinkedHashMap<>();
        /** Item changer: SkyBlock id (or vanilla id) -> custom name, with &&-colour codes. */
        public Map<String, String> itemNames = new LinkedHashMap<>();
        /** Held item (first person): size, offset (blocks) and turn (degrees). */
        public float handWidth = 1.0F;
        public float handHeight = 1.0F;
        public float handDepth = 1.0F;
        public float handX = 0.0F;
        public float handY = 0.0F;
        public float handZ = 0.0F;
        public float handPitch = 0.0F;
        public float handYaw = 0.0F;
        public float handRoll = 0.0F;
        /** Item changer: your hand never plays the swing animation (visual only, swings are still sent). */
        public boolean noSwing = false;
        /** Item changer: fixed swing animation length in ticks (vanilla is 6), ignoring Haste and Mining Fatigue. */
        public boolean customSwing = false;
        public float swingTicks = 6.0F;
        /** Mob ESP: entity type id (e.g. minecraft:zombie) -> box colour (RRGGBB). A mob is highlighted when it is in here. */
        public boolean mobEsp = false;
        public Map<String, Integer> mobEspMobs = new LinkedHashMap<>();
        public int mobEspRange = 64;
        public boolean mobEspThroughWalls = true;
        public boolean mobEspTracers = false;
        public boolean mobEspLabels = true;
        public boolean mobEspFill = true;
        public boolean mobEspHideInvisible = true;
        /** Fill opacity of the boxes, 0-255 (scaled by each mob's own opacity). */
        public int mobEspFillAlpha = 64;
        /** Outline and tracer width. */
        public float mobEspLineWidth = 2.0F;
        /** Show each picked mob's face in the menu. */
        public boolean mobEspHeads = true;
        /** UI font: "auto", "Minecraft", or a font name from config/ryclient/fonts or the computer. */
        public String uiFont = "auto";
        /** UI font size in GUI pixels (em). */
        public float uiFontSize = 9.0F;
        /** RyClient menu size in percent of the game's GUI scale. */
        public int uiScalePct = 100;
    }

    public static class BzFlip {
        public int maxOrders = 3;
        public long coinsPerOrder = 5000000L;
        public double minMargin = 3.0;
        public long minVolume = 500000L;
        public long maxPrice = 0L;
        public int fillHours = 2;
        public List<String> onlyItems = new ArrayList<>();
    }

    public static class CraftFlip {
        public List<MacroConfig.CraftItem> items = new ArrayList<>(List.of(MacroConfig.CraftItem.of("ENCHANTED_COAL", 70000)));
        public Map<String, List<MacroConfig.CraftItem>> presets = new LinkedHashMap<>();
        public Map<String, Long> orderTimes = new LinkedHashMap<>();
        public Map<String, Boolean> unlocked = new LinkedHashMap<>();
        public int autoFlipPercent = 80;
        public Map<String, Integer> collections = new LinkedHashMap<>();
        public long collectionsAt = 0L;
        public int flipThreshold = 0;
        public boolean claimCoins = true;
        public List<MacroConfig.Step> claimCoinsSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Manage Orders"),
                MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
                MacroConfig.Step.of("wait", "6"),
                MacroConfig.Step.clicks("clickItem", "Claim All Coins", 1),
                MacroConfig.Step.of("wait", "10"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public boolean sellAfterCraft = true;
        public int defaultAmount = 1000;
        public int orderSize = 71680;
        public boolean checkPurse = true;
        /** Where to walk to open the Bazaar without a Booster Cookie (x, y, z); null uses the Hub's Bazaar NPC. */
        public double[] bazaarNpc = null;
    /** While waiting for buy orders, look in Manage Orders this often (seconds; 0 = only trust chat). */
    public int fillCheckSeconds = 60;
        public int maxOpenOrders = 6;
        public String target = null;
        public int amount = 0;
        public double flipMarkup = 0.5;
        public boolean loop = true;
        public List<MacroConfig.Step> buySequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Search"),
                MacroConfig.Step.of("signInput", "$ITEM"),
                MacroConfig.Step.of("openProduct", "$ITEM"),
                MacroConfig.Step.of("clickItem", "Create Buy Order"),
                MacroConfig.Step.of("waitScreen", "How many do you want?"),
                MacroConfig.Step.of("clickItem", "Custom Amount"),
                MacroConfig.Step.of("signInput", "$AMOUNT"),
                MacroConfig.Step.of("waitScreen", "How much do you want to pay?"),
                MacroConfig.Step.of("clickItem", "Top Order +0.1"),
                MacroConfig.Step.of("waitScreen", "Confirm Buy Order"),
                MacroConfig.Step.of("clickItem", "Buy Order"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> flipSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Manage Orders"),
                MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
                MacroConfig.Step.of("wait", "6"),
                MacroConfig.Step.lore("rightClickItem", "BUY $ITEM", "$AMOUNT_FMTx"),
                MacroConfig.Step.of("waitScreen", "Order options"),
                MacroConfig.Step.of("clickItem", "Flip Order"),
                MacroConfig.Step.of("signInput", "$FLIP_PRICE"),
                MacroConfig.Step.of("wait", "20"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> sellSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Search"),
                MacroConfig.Step.of("signInput", "$TARGET_NAME"),
                MacroConfig.Step.of("openProduct", "$TARGET_NAME"),
                MacroConfig.Step.of("clickItem", "Create Sell Offer"),
                MacroConfig.Step.of("clickItem", "$SELL_PRICE"),
                MacroConfig.Step.of("waitScreen", "Confirm"),
                MacroConfig.Step.of("clickItem", "Sell Offer"),
                MacroConfig.Step.of("wait", "10"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> parkSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Search"),
                MacroConfig.Step.of("signInput", "$ITEM"),
                MacroConfig.Step.of("openProduct", "$ITEM"),
                MacroConfig.Step.of("clickItem", "Create Sell Offer"),
                MacroConfig.Step.of("clickText", "Custom Price"),
                MacroConfig.Step.of("signInput", "$FLIP_PRICE"),
                MacroConfig.Step.of("waitScreen", "Confirm"),
                MacroConfig.Step.of("clickItem", "Sell Offer"),
                MacroConfig.Step.of("wait", "10"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<String> parked = new ArrayList<>();
        public int unparkCustom = 5;
        public int flipVolume = 2;
        public int flipSort = 1;
        public long flipCustomVolume = 5000L;
        public long flipMaxCost = 0L;
        public List<MacroConfig.Step> claimSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Manage Orders"),
                MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
                MacroConfig.Step.of("wait", "6"),
                MacroConfig.Step.lore("clickItem", "BUY $ITEM", "$AMOUNT_FMTx"),
                MacroConfig.Step.of("wait", "15"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> cancelSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "bz"),
                MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
                MacroConfig.Step.of("clickItem", "Manage Orders"),
                MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
                MacroConfig.Step.of("wait", "6"),
                MacroConfig.Step.lore("rightClickItem", "SELL $ITEM", "$AMOUNT_FMTx"),
                MacroConfig.Step.of("waitScreen", "Order options"),
                MacroConfig.Step.of("clickText", "Cancel Order"),
                MacroConfig.Step.of("wait", "20"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> npcSellSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("useHotbar", "SkyBlock Menu"),
                MacroConfig.Step.of("waitScreen", "SkyBlock Menu"),
                MacroConfig.Step.of("clickItem", "Booster Cookie"),
                MacroConfig.Step.of("waitScreenNot", "SkyBlock Menu"),
                MacroConfig.Step.of("wait", "6"),
                MacroConfig.Step.of("sellSlots", "$SELL_SLOTS"),
                MacroConfig.Step.of("wait", "10"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> stashSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "viewstash material"),
                MacroConfig.Step.of("wait", "15"),
                MacroConfig.Step.clicks("clickText", "Sack", 1),
                MacroConfig.Step.of("wait", "20"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
        public List<MacroConfig.Step> craftSequence = new ArrayList<>(
            List.of(
                MacroConfig.Step.of("command", "recipe $TARGET_ID"),
                MacroConfig.Step.of("wait", "15"),
                MacroConfig.Step.supercraft("Supercraft", "$TARGET_NAME"),
                MacroConfig.Step.of("closeScreen", "")
            )
        );
    }

    public static class CraftItem {
        public String target;
        public int crafts = 1000;
        public int amount;
        public boolean fromRaw = false;
        public int amountMode = 0;
        public int pursePercent = 50;
        public double maxBuyPrice = 0.0;
        public static final int AMOUNT_CUSTOM = 0;
        public static final int AMOUNT_MAX = 1;
        public static final int AMOUNT_PURSE = 2;
        public static final String[] AMOUNT_NAMES = new String[]{"Custom amount", "Max amount", "Max (up to % of purse)"};

        public int goal() {
            return this.amountMode == 0 ? Math.max(0, this.crafts) : 0;
        }

        public MacroConfig.CraftItem copy() {
            MacroConfig.CraftItem var1 = of(this.target, this.crafts);
            var1.fromRaw = this.fromRaw;
            var1.amountMode = this.amountMode;
            var1.pursePercent = this.pursePercent;
            var1.maxBuyPrice = this.maxBuyPrice;
            return var1;
        }

        public static MacroConfig.CraftItem max(String var0) {
            MacroConfig.CraftItem var1 = of(var0, 0);
            var1.amountMode = 1;
            return var1;
        }

        public static MacroConfig.CraftItem purse(String var0, int var1) {
            MacroConfig.CraftItem var2 = of(var0, 0);
            var2.amountMode = 2;
            var2.pursePercent = var1;
            return var2;
        }

        public static MacroConfig.CraftItem of(String var0, int var1) {
            MacroConfig.CraftItem var2 = new MacroConfig.CraftItem();
            var2.target = var0;
            var2.crafts = var1;
            return var2;
        }
    }

    public static class Drop {
        public String id;
        public double min;
        public double max;
        public double share;

        static MacroConfig.Drop of(String var0, double var1, double var3, double var5) {
            MacroConfig.Drop var7 = new MacroConfig.Drop();
            var7.id = var0;
            var7.min = var1;
            var7.max = var3;
            var7.share = var5;
            return var7;
        }
    }

    public static class DungeonsCfg {
        public boolean wardrobeOn = true;
        public boolean wardrobeAutoClose = true;
        public int wardrobeMenuKey = -1;
        public List<MacroConfig.WdBind> wardrobeBinds = new ArrayList<>();
        public List<Integer> wardrobeShown = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8));
        public int wdScale = 100;
        public int wdCardW = 72;
        public int wdCardH = 132;
        public int wdRadius = 8;
        public int wdGap = 10;
        public int wdPerRow = 5;
        public boolean wdBorder = true;
        public int wdBg = -1341124588;
        public int wdCard = -534503128;
        public int wdHover = -1534900;
        public int wdEquipped = -10757750;
        public boolean eqOn = true;
        public boolean petOn = true;
        public int petMenuKey = -1;
        public boolean petAutoClose = true;
        public int petDisplay = 2;
        public boolean ldOn = false;
        public boolean ldAutoClose = true;
        public boolean ldMenuOn = true;
        public int ldLayout = 0;
        public int ldMenuKey = -1;
        public List<MacroConfig.LdBind> ldBinds = new ArrayList<>();
        public MacroConfig.MenuLook ldLook = MacroConfig.MenuLook.loadouts();
        public List<MacroConfig.PetList> petLists = new ArrayList<>();
        public List<String> petHiddenButtons = new ArrayList<>(List.of("Pets", "Pet Slots", "Pet Score Rewards"));
        public List<String> petButtons = new ArrayList<>();
        public int petList = 0;
        public MacroConfig.MenuLook eqLook = MacroConfig.MenuLook.equipment();
        public MacroConfig.MenuLook petLook = MacroConfig.MenuLook.pets();
        public Set<String> customColors = new HashSet<>();
        /** Dungeon ESP: star mobs (✯ in their name tag) and Fels, each with its own colour (ARGB, alpha = opacity). */
        public boolean starEsp = false;
        public int starColor = 0xFFFFAA00;
        public boolean felEsp = false;
        public int felColor = 0xFFFF55FF;
        public boolean dEspWalls = true;
        public boolean dEspTracers = false;
        public boolean dEspNames = true;
        public boolean dEspFill = true;
        public int dEspFillAlpha = 64;
        public int dEspLine = 2;
        public int dEspRange = 64;
        /** M7 relic swap: after a leap to a teammate, switch to this hotbar slot (1-9) after a short delay. */
        public boolean relicSwap = false;
        public int relicSlot = 9;
        public int relicDelay = 150;
        public boolean relicM7Only = true;
        public boolean leapOn = true;
        public boolean leapAutoClose = true;
        public boolean leapClassColors = true;
        public int leapScale = 100;
        public boolean leapFullColor = false;
        public int leapCardW = 180;
        public int leapCardH = 60;
        public int leapRadius = 12;
        public int leapGapX = 56;
        public int leapGapY = 16;
        public int leapFace = 32;
        public boolean leapBorder = true;
        public List<String> leapOrder = new ArrayList<>(List.of("Mage", "Archer", "Berserk", "Healer", "Tank"));
        public int leapBg = -1879048192;
        public int leapCard = -534766044;
        public int leapHover = -1534900;
    }

    public static class ItemStat {
        public String name;
        public double spent;
        public double earned;
        public long crafted;
        public long sold;
    }

    public static class KeyHolderCfg {
        public List<String> ptt = new ArrayList<>();
        public int mode = 2;
        public List<String> armed = new ArrayList<>();
        public boolean holdInMenus = false;
        public boolean rgb = true;
    }

    public static class LdBind {
        public int key = -1;
        public String name = "";
    }

    public static class MenuLook {
        public int scale = 100;
        public int cardW = 150;
        public int cardH = 72;
        public int radius = 10;
        public int gap = 12;
        public int perRow = 2;
        public boolean border = true;
        public int bg = -1341124588;
        public int card = -534503128;
        public int hover = -1534900;
        public int active = -10757750;

        static MacroConfig.MenuLook equipment() {
            return new MacroConfig.MenuLook();
        }

        static MacroConfig.MenuLook loadouts() {
            MacroConfig.MenuLook var0 = new MacroConfig.MenuLook();
            var0.cardW = 110;
            var0.cardH = 70;
            var0.radius = 10;
            var0.gap = 8;
            var0.perRow = 3;
            return var0;
        }

        static MacroConfig.MenuLook pets() {
            MacroConfig.MenuLook var0 = new MacroConfig.MenuLook();
            var0.cardW = 140;
            var0.cardH = 40;
            var0.radius = 8;
            var0.gap = 6;
            var0.perRow = 4;
            return var0;
        }
    }

    public static class MiscCfg {
        public boolean nameOn = false;
        public String fakeName = "";
        public boolean hideServerId = false;
        public boolean storageSearch = true;
        public boolean searchEveryChest = false;
        /** Quest runner: after dying, respawn and go back to the step instead of stopping. */
        public boolean questRespawn = true;
        /** Hotbar slot (1-9) for each quest job's tool; 0 = find it by name. */
        public int questWeaponSlot = 0;
        public int questPickSlot = 0;
        public int questAxeSlot = 0;
        public int questHoeSlot = 0;
    }

    public static class PetList {
        public String name = "Default";
        public int mode = 1;
        public List<String> pets = new ArrayList<>();
    }

    public static class RecCfg {
        public int countdown = 3;
        public boolean camera = true;
        public boolean hotbar = true;
        public boolean menus = true;
        public boolean chat = true;
        public boolean sameBlock = false;
        public boolean showRoute = false;
        public String quick = "";
        public List<MacroConfig.ChainTask> chain;
    }

    public static class ScheduleCfg {
        public List<MacroConfig.ScheduleItem> items = new ArrayList<>();
        public int repeat = 1;
        public boolean breaks = false;
        public int breakAfter = 10800;
        public int breakFor = 1800;
        public String joinCommand = "/skyblock";
    }

    public static class ScheduleItem {
        public String type = "WAIT";
        public String arg = "";
        /** Island to warp to before the task starts ("" = wherever you are). */
        public String island = "";
        public int run = 0;
        public int pause = 0;
        public int times = 0;
    }

    public static class SellItem {
        public String name;
        public int minCount = 3;
        public List<String> path = new ArrayList<>();

        static MacroConfig.SellItem of(String var0, String... var1) {
            MacroConfig.SellItem var2 = new MacroConfig.SellItem();
            var2.name = var0;
            var2.path = new ArrayList<>(List.of(var1));
            return var2;
        }
    }

    public static class Stats {
        public long macroMs;
        public double altarProfit;
        public Map<String, MacroConfig.ItemStat> items = new LinkedHashMap<>();

        public MacroConfig.ItemStat item(String var1, String var2) {
            MacroConfig.ItemStat var3 = this.items.computeIfAbsent(var1, var0 -> new MacroConfig.ItemStat());
            if (var2 != null) {
                var3.name = var2;
            }

            return var3;
        }

        public double craftProfit() {
            double var1 = 0.0;

            for (MacroConfig.ItemStat var4 : this.items.values()) {
                var1 += var4.earned - var4.spent;
            }

            return var1;
        }
    }

    public static class Step {
        public String type;
        public String value = "";
        public int count = 1;
        public int unit = 1;
        public String watch = "";
        public String lore = "";
        public List<Integer> slots = new ArrayList<>();
        public boolean optional = false;

        public static MacroConfig.Step of(String var0, String var1) {
            MacroConfig.Step var2 = new MacroConfig.Step();
            var2.type = var0;
            var2.value = var1;
            return var2;
        }

        static MacroConfig.Step clicks(String var0, String var1, int var2) {
            MacroConfig.Step var3 = of(var0, var1);
            var3.count = var2;
            var3.optional = true;
            return var3;
        }

        static MacroConfig.Step place(String var0, List<Integer> var1, int var2) {
            MacroConfig.Step var3 = of("place", var0);
            var3.slots = new ArrayList<>(var1);
            var3.count = var2;
            return var3;
        }

        public static MacroConfig.Step distribute(String var0, List<Integer> var1, int var2) {
            MacroConfig.Step var3 = of("distribute", var0);
            var3.slots = new ArrayList<>(var1);
            var3.unit = var2;
            var3.count = 0;
            return var3;
        }

        public static MacroConfig.Step slots(String var0, List<Integer> var1) {
            MacroConfig.Step var2 = of(var0, "");
            var2.slots = new ArrayList<>(var1);
            return var2;
        }

        public static MacroConfig.Step lore(String var0, String var1, String var2) {
            MacroConfig.Step var3 = of(var0, var1);
            var3.lore = var2;
            return var3;
        }

        static MacroConfig.Step supercraft(String var0, String var1) {
            MacroConfig.Step var2 = of("shiftClickUntilNoGain", var0);
            var2.watch = var1;
            return var2;
        }

        static MacroConfig.Step placeAuto(String var0, List<Integer> var1, int var2) {
            MacroConfig.Step var3 = place(var0, var1, 0);
            var3.unit = var2;
            return var3;
        }
    }

    public static class WdBind {
        public int key = -1;
        public int set = 1;
    }}
