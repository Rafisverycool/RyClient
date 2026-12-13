package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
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

public class MacroConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("hearth.json");
    private static final Path OLD_PATH = FabricLoader.getInstance().getConfigDir().resolve("altarmacro.json");
    public static final int CURRENT_VERSION = 15;
    public int configVersion = 0;
    public List<String> donateItems = new ArrayList<>(List.of("Young Dragon Boots"));
    public int hotbarSlot = 0;
    public boolean altarOpensGui = true;
    public String altarGuiTitle = "Draconic Sacrifice";
    public String altarConfirmItem = "Draconic Altar";
    public int altarConfirmSlot = -1;
    public boolean closeAltarGuiAfterDonate = false;
    public int settleTicks = 20;
    public Map<String, Boolean> modules = new HashMap<>();
    public MacroConfig.MiscCfg misc = new MacroConfig.MiscCfg();
    public MacroConfig.DungeonsCfg dungeons = new MacroConfig.DungeonsCfg();
    public MacroConfig.Stats stats = new MacroConfig.Stats();
    public float themeHue = 28.0F;
    public float themeSat = 0.62F;
    public float themeVal = 0.98F;
    public float themeHue2 = 12.0F;
    public float themeSat2 = 0.7F;
    public float themeVal2 = 0.95F;
    public boolean gradient = false;
    public String style = "Hearth";
    public float bgHue = 22.0F;
    public float bgSat = 0.2F;
    public float bgLight = 1.0F;
    public String theme = null;
    public int panelOpacity = 94;
    public int lookVersion = 0;
    public boolean sidebarCollapsed = false;
    public List<String> closedTabs = new ArrayList<>();
    public List<String> tabOrder = new ArrayList<>();
    public boolean handsOff = true;
    public int ambience = 0;
    public int ambienceAmount = 36;
    public boolean ambienceEverywhere = false;
    public int glow = 60;
    public boolean glowEverywhere = true;
    public boolean flicker = true;
    public int roundness = 100;
    public boolean candle = true;
    public boolean showGlance = true;
    public boolean showTips = true;
    public boolean clock24 = true;
    public boolean clickSounds = true;
    public String nickname = "";
    public MacroConfig.RecCfg rec = new MacroConfig.RecCfg();
    public boolean npcWarp = true;
    public MacroConfig.BzFlip bzFlip = new MacroConfig.BzFlip();
    public MacroConfig.VisualsCfg visuals = new MacroConfig.VisualsCfg();
    public boolean npcAutoAccept = false;
    public boolean npcAcceptFirst = true;
    public boolean npcQuestEther = true;
    public MacroConfig.ScheduleCfg schedule = new MacroConfig.ScheduleCfg();
    public MacroConfig.KeyHolderCfg keys = new MacroConfig.KeyHolderCfg();
    public int randomDelayTicks = 3;
    public int actionDelayTicks = 6;
    public double placeClicksPerSecond = 7.5;
    public int guiTimeoutTicks = 80;
    public int maxDonations = 0;
    public boolean autoSellEnabled = true;
    public String sellPriceButton = "Best Offer -0.1";
    public List<MacroConfig.SellItem> autoSell = new ArrayList<>(
        List.of(
            MacroConfig.SellItem.of("Ritual Residue", "Combat", "The End", "Draconic Sacrifice"),
            MacroConfig.SellItem.of("Dragon Claw", "Combat", "The End", "Draconic Sacrifice"),
            MacroConfig.SellItem.of("Dragon Horn", "Combat", "The End", "Draconic Sacrifice"),
            MacroConfig.SellItem.of("Summoning Eye", "Combat", "The End")
        )
    );
    public int minFreeSlots = 2;
    public List<MacroConfig.Step> fullInventorySequence = new ArrayList<>();
    public boolean restockEnabled = true;
    public int orderWaitTicks = 6000;
    public boolean autoClaimWhenIdle = false;
    public int craftsPerRestock = 1;
    public String craftIngredient = "Young Dragon Fragment";
    public int craftIngredientPerItem = 40;
    public long bigOrderPurse = 10000000L;
    public String bigOrderButton = "Buy a thousand!";
    public String smallOrderButton = "Buy a big stack!";
    public int maxFailedRestocks = 2;
    public List<MacroConfig.Step> buyOrderSequence = new ArrayList<>(
        List.of(
            MacroConfig.Step.of("command", "bz"),
            MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
            MacroConfig.Step.of("clickItem", "Combat"),
            MacroConfig.Step.of("waitScreen", "Bazaar ➜ Combat"),
            MacroConfig.Step.of("clickItem", "The End"),
            MacroConfig.Step.of("waitScreen", "Combat ➜ The End"),
            MacroConfig.Step.of("clickItem", "Dragon Fragments"),
            MacroConfig.Step.of("waitScreen", "The End ➜ Dragon Fragments"),
            MacroConfig.Step.of("clickItem", "Young Dragon Fragment"),
            MacroConfig.Step.of("waitScreen", "Dragon Fragments ➜ Young Dragon"),
            MacroConfig.Step.of("clickItem", "Create Buy Order"),
            MacroConfig.Step.of("waitScreen", "How many do you want?"),
            MacroConfig.Step.of("clickItem", "$AMOUNT"),
            MacroConfig.Step.of("waitScreen", "How much do you want to pay?"),
            MacroConfig.Step.of("clickItem", "Top Order +0.1"),
            MacroConfig.Step.of("waitScreen", "Confirm Buy Order"),
            MacroConfig.Step.of("clickItem", "Buy Order"),
            MacroConfig.Step.of("closeScreen", "")
        )
    );
    public List<MacroConfig.Step> claimSequence = new ArrayList<>(
        List.of(
            MacroConfig.Step.of("command", "bz"),
            MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
            MacroConfig.Step.of("clickItem", "Manage Orders"),
            MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
            MacroConfig.Step.of("wait", "6"),
            MacroConfig.Step.clicks("clickItem", "$ORDER", 1),
            MacroConfig.Step.of("wait", "15"),
            MacroConfig.Step.of("checkItem", "$ORDER"),
            MacroConfig.Step.of("closeScreen", "")
        )
    );
    public List<MacroConfig.Step> craftSequence = new ArrayList<>(
        List.of(
            MacroConfig.Step.of("command", "craft"),
            MacroConfig.Step.of("waitScreen", "Craft Item"),
            MacroConfig.Step.slots("clearSlots", List.of(10, 12, 19, 21)),
            MacroConfig.Step.distribute("Young Dragon Fragment", List.of(10, 12, 19, 21), 10),
            MacroConfig.Step.of("wait", "10"),
            MacroConfig.Step.of("takeOutput", "23"),
            MacroConfig.Step.of("wait", "6"),
            MacroConfig.Step.slots("clearSlots", List.of(10, 12, 19, 21)),
            MacroConfig.Step.of("closeScreen", "")
        )
    );
    public String mode = "altar";
    public MacroConfig.CraftFlip craft = new MacroConfig.CraftFlip();
    public Map<String, Double> itemValues = new LinkedHashMap<>();
    public MacroConfig.Calc calc = new MacroConfig.Calc();
    public String sacrificeChatPrefix = "SACRIFICE!";
    public String chatRewardName = "Dragon Essence";

    public boolean moduleOn(String var1) {
        return this.modules == null || this.modules.getOrDefault(var1, true);
    }

    public List<MacroConfig.Step> sellSequence(MacroConfig.SellItem var1) {
        ArrayList var2 = new ArrayList();
        var2.add(MacroConfig.Step.of("command", "bz"));
        var2.add(MacroConfig.Step.of("waitScreen", "Bazaar ➜"));

        for (String var4 : var1.path) {
            var2.add(MacroConfig.Step.of("clickItem", var4));
            var2.add(MacroConfig.Step.of("waitScreen", "➜ " + var4));
        }

        var2.add(MacroConfig.Step.of("clickItem", var1.name));
        var2.add(MacroConfig.Step.of("clickItem", "Create Sell Offer"));
        var2.add(MacroConfig.Step.of("clickItem", this.sellPriceButton));
        var2.add(MacroConfig.Step.of("waitScreen", "Confirm"));
        var2.add(MacroConfig.Step.of("clickItem", "Sell Offer"));
        var2.add(MacroConfig.Step.of("closeScreen", ""));
        return var2;
    }

    public int jitter() {
        return this.randomDelayTicks <= 0 ? 0 : ThreadLocalRandom.current().nextInt(this.randomDelayTicks + 1);
    }

    public static MacroConfig load() {
        try {
            if (!Files.exists(PATH) && Files.exists(OLD_PATH)) {
                Files.copy(OLD_PATH, PATH);
            }

            if (Files.exists(PATH)) {
                try (BufferedReader var0 = Files.newBufferedReader(PATH)) {
                    MacroConfig var1 = (MacroConfig)GSON.fromJson(var0, MacroConfig.class);
                    if (var1 != null) {
                        if (var1.keys == null) {
                            var1.keys = new MacroConfig.KeyHolderCfg();
                        }

                        if (var1.rec == null) {
                            var1.rec = new MacroConfig.RecCfg();
                        }

                        if (var1.keys.armed == null) {
                            var1.keys.armed = new ArrayList<>();
                        }

                        if (var1.modules == null) {
                            var1.modules = new HashMap<>();
                        }

                        if (var1.dungeons == null) {
                            var1.dungeons = new MacroConfig.DungeonsCfg();
                        }

                        if (var1.dungeons.eqLook == null) {
                            var1.dungeons.eqLook = MacroConfig.MenuLook.equipment();
                        }

                        if (var1.dungeons.petLook == null) {
                            var1.dungeons.petLook = MacroConfig.MenuLook.pets();
                        }

                        if (var1.dungeons.petLists == null) {
                            var1.dungeons.petLists = new ArrayList<>();
                        }

                        if (var1.dungeons.ldBinds == null) {
                            var1.dungeons.ldBinds = new ArrayList<>();
                        }

                        var1.dungeons.ldBinds.removeIf(var0x -> var0x == null);

                        for (MacroConfig.LdBind var3 : var1.dungeons.ldBinds) {
                            if (var3.name == null) {
                                var3.name = "";
                            }
                        }

                        if (var1.dungeons.ldLook == null) {
                            var1.dungeons.ldLook = MacroConfig.MenuLook.loadouts();
                        }

                        if (var1.dungeons.customColors == null) {
                            var1.dungeons.customColors = new HashSet<>();
                        }

                        if (var1.dungeons.petHiddenButtons == null) {
                            var1.dungeons.petHiddenButtons = new ArrayList<>(List.of("Pets", "Pet Slots", "Pet Score Rewards"));
                        }

                        if (var1.dungeons.petButtons == null) {
                            var1.dungeons.petButtons = new ArrayList<>();
                        }

                        var1.dungeons.petLists.removeIf(Objects::isNull);

                        for (MacroConfig.PetList var13 : var1.dungeons.petLists) {
                            if (var13.pets == null) {
                                var13.pets = new ArrayList<>();
                            }

                            if (var13.name == null) {
                                var13.name = "List";
                            }
                        }

                        if (var1.dungeons.wardrobeBinds == null) {
                            var1.dungeons.wardrobeBinds = new ArrayList<>();
                        }

                        if (var1.dungeons.wardrobeShown == null) {
                            var1.dungeons.wardrobeShown = new ArrayList<>();
                        }

                        if (var1.closedTabs == null) {
                            var1.closedTabs = new ArrayList<>();
                        }

                        if (var1.schedule == null) {
                            var1.schedule = new MacroConfig.ScheduleCfg();
                        }

                        if (var1.schedule.items == null) {
                            var1.schedule.items = new ArrayList<>();
                        }

                        var1.schedule.items.removeIf(Objects::isNull);

                        for (MacroConfig.ScheduleItem var14 : var1.schedule.items) {
                            if (var14.arg == null) {
                                var14.arg = "";
                            }
                        }

                        if (var1.schedule.joinCommand == null) {
                            var1.schedule.joinCommand = "";
                        }

                        var1.schedule.breakAfter = Math.max(60, var1.schedule.breakAfter);
                        var1.schedule.breakFor = Math.max(10, var1.schedule.breakFor);
                        Scheduler.upgrade(var1);
                        if (var1.tabOrder == null) {
                            var1.tabOrder = new ArrayList<>();
                        }

                        if (var1.misc == null) {
                            var1.misc = new MacroConfig.MiscCfg();
                        }

                        if (var1.misc.fakeName == null) {
                            var1.misc.fakeName = "";
                        }

                        if (var1.dungeons.leapOrder == null || var1.dungeons.leapOrder.size() != 5) {
                            var1.dungeons.leapOrder = (new MacroConfig.DungeonsCfg()).leapOrder;
                        }

                        if (var1.lookVersion < 1) {
                            MacroConfig var10 = new MacroConfig();
                            if (Math.abs(var1.themeHue - 258.0F) < 0.5F) {
                                var1.themeHue = var10.themeHue;
                                var1.themeSat = var10.themeSat;
                            }

                            if (Math.abs(var1.bgHue - 258.0F) < 0.5F) {
                                var1.bgHue = var10.bgHue;
                                var1.bgSat = var10.bgSat;
                            }

                            var1.lookVersion = 1;
                            var1.save();
                        }

                        if (var1.configVersion < 15) {
                            var1.upgrade();
                        }

                        if (var1.craft != null) {
                            if (var1.craft.presets == null) {
                                var1.craft.presets = new LinkedHashMap<>();
                            }

                            var1.craft.npcSellSequence = (new MacroConfig()).craft.npcSellSequence;
                            if (var1.craft.items != null) {
                                for (MacroConfig.CraftItem var15 : var1.craft.items) {
                                    if (var15.amountMode == 0 && var15.crafts <= 0) {
                                        var15.amountMode = 1;
                                    }
                                }
                            }
                        }

                        return var1;
                    }
                }
            }
        } catch (Exception var6) {
            AltarMacroClient.LOGGER.error("Failed to read {}, using defaults", PATH, var6);
        }

        MacroConfig var7 = new MacroConfig();
        var7.lookVersion = 1;
        var7.save();
        return var7;
    }

    private void upgrade() {
        MacroConfig var1 = new MacroConfig();
        this.altarGuiTitle = var1.altarGuiTitle;
        this.altarConfirmItem = var1.altarConfirmItem;
        this.closeAltarGuiAfterDonate = var1.closeAltarGuiAfterDonate;
        this.buyOrderSequence = var1.buyOrderSequence;
        this.claimSequence = var1.claimSequence;
        this.craftSequence = var1.craftSequence;
        if (this.orderWaitTicks < var1.orderWaitTicks) {
            this.orderWaitTicks = var1.orderWaitTicks;
        }

        if (this.calc == null) {
            this.calc = var1.calc;
        }

        if (this.craft == null) {
            this.craft = var1.craft;
        }

        if (this.stats == null) {
            this.stats = var1.stats;
        }

        if (this.craft.claimSequence == null) {
            this.craft.claimSequence = var1.craft.claimSequence;
        }

        if (this.craft.sellSequence == null) {
            this.craft.sellSequence = var1.craft.sellSequence;
        }

        if (this.craft.parkSequence == null) {
            this.craft.parkSequence = var1.craft.parkSequence;
        }

        if (this.craft.parked == null) {
            this.craft.parked = new ArrayList<>();
        }

        if (this.craft.claimCoinsSequence == null) {
            this.craft.claimCoinsSequence = var1.craft.claimCoinsSequence;
        }

        this.craft.stashSequence = var1.craft.stashSequence;
        if (this.craft.npcSellSequence == null) {
            this.craft.npcSellSequence = var1.craft.npcSellSequence;
        }

        this.craft.flipSequence = var1.craft.flipSequence;
        this.craft.cancelSequence = var1.craft.cancelSequence;
        this.craft.claimSequence = var1.craft.claimSequence;
        this.craft.flipThreshold = 0;
        this.craft.craftSequence = var1.craft.craftSequence;
        if (this.craft.target != null) {
            this.craft.items = new ArrayList<>(List.of(MacroConfig.CraftItem.of(this.craft.target, 0)));
            this.craft.target = null;
        }

        if (this.craft.items != null) {
            for (MacroConfig.CraftItem var3 : this.craft.items) {
                if (var3.amount > 0) {
                    this.craft.orderSize = var3.amount;
                    var3.crafts = 0;
                    var3.amount = 0;
                }
            }
        }

        if (this.craft.defaultAmount > 100000) {
            this.craft.defaultAmount = 1000;
        }

        if (this.craft.orderSize <= 0 || this.craft.orderSize > 71680 || this.craft.orderSize == 70000) {
            this.craft.orderSize = 71680;
        }

        if (this.craft.maxOpenOrders <= 0) {
            this.craft.maxOpenOrders = 6;
        }

        if (this.craft.items == null) {
            this.craft.items = var1.craft.items;
        }

        if (this.mode == null || this.mode.equalsIgnoreCase("coal")) {
            this.mode = this.mode == null ? var1.mode : "craft";
        }

        if (this.autoSell == null || this.autoSell.isEmpty()) {
            this.autoSell = var1.autoSell;
        }

        if (this.sellPriceButton == null) {
            this.sellPriceButton = var1.sellPriceButton;
        }

        this.autoClaimWhenIdle = false;
        this.configVersion = 15;
        AltarMacroClient.LOGGER.info("Upgraded hearth.json to version {}", 15);
        this.save();
    }

    public void save() {
        try {
            Files.createDirectories(PATH.getParent());

            try (BufferedWriter var1 = Files.newBufferedWriter(PATH)) {
                GSON.toJson(this, var1);
            }
        } catch (IOException var61) {
            AltarMacroClient.LOGGER.error("Failed to write {}", PATH, var61);
        }
    }

    public static Path path() {
        return PATH;
    }

    public static class Calc {
        public double bonusChance = 0.45;
        public boolean bonusOnAllPieces = true;
        public boolean valueDropsAtSellOffer = false;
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
        public boolean packDisabler = false;
        public boolean fullbright = false;
        public int font = 0;
        public boolean vignette = true;
        public boolean sparkles = true;
        public boolean shimmer = true;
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
    }
}
