package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.scheduler.Scheduler;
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

public class MacroConfig extends MacroConfigSections {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("ryclient.json");
    static final Path OLD_PATH = FabricLoader.getInstance().getConfigDir().resolve("altarmacro.json");
    public static final int CURRENT_VERSION = 15;
    public int configVersion = 0;
    public List<String> donateItems = new ArrayList<>(List.of("Young Dragon Boots"));
    public int hotbarSlot = 0;
    public boolean altarOpensGui = true;
    /** The welcome window shows the first time the menu is ever opened; once closed it never shows again. */
    public boolean welcomeSeen = false;
    public String altarGuiTitle = "Draconic Sacrifice";
    public String altarConfirmItem = "Draconic Altar";
    public int altarConfirmSlot = -1;
    public boolean closeAltarGuiAfterDonate = false;
    public int settleTicks = 20;
    public Map<String, Boolean> modules = new HashMap<>();
    public MacroConfig.MiscCfg misc = new MacroConfig.MiscCfg();
    public MacroConfig.DungeonsCfg dungeons = new MacroConfig.DungeonsCfg();
    public MacroConfig.Stats stats = new MacroConfig.Stats();
    public float themeHue = 228.0F;
    public float themeSat = 0.565F;
    public float themeVal = 1.0F;
    public float themeHue2 = 12.0F;
    public float themeSat2 = 0.7F;
    public float themeVal2 = 0.95F;
    public boolean gradient = false;
    public String style = "RyClient";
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

                        if (var1.lookVersion < 2) {
                            // the new dashboard look: its blue accent replaces the old cosy theme colours
                            var1.themeHue = 228.0F;
                            var1.themeSat = 0.565F;
                            var1.themeVal = 1.0F;
                            var1.gradient = false;
                            var1.lookVersion = 2;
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
            RyClient.LOGGER.error("Failed to read {}, using defaults", PATH, var6);
        }

        MacroConfig var7 = new MacroConfig();
        var7.lookVersion = 1;
        var7.save();
        return var7;
    }

    void upgrade() {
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
        RyClient.LOGGER.info("Upgraded ryclient.json to version {}", 15);
        this.save();
    }

    public void save() {
        try {
            Files.createDirectories(PATH.getParent());

            try (BufferedWriter var1 = Files.newBufferedWriter(PATH)) {
                GSON.toJson(this, var1);
            }
        } catch (IOException var61) {
            RyClient.LOGGER.error("Failed to write {}", PATH, var61);
        }
    }

    public static Path path() {
        return PATH;
    }
}
