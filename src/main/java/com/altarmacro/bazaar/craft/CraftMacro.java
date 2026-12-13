package com.altarmacro.bazaar.craft;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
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


import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CraftMacro {
    private static final Pattern BUY_FILLED = Pattern.compile("Buy Order for ([\\d,]+)x (.+?) was filled");
    private static final Pattern SELL_FILLED = Pattern.compile("Sell Offer for ([\\d,]+)x (.+?) was filled");
    private final AltarMacro altar;
    private boolean running = false;
    private boolean planning = false;
    private final List<CraftMacro.Job> jobs = new ArrayList<>();
    private CraftMacro.Job cur;
    private CraftMacro.Batch curBatch;
    private RecipeService.Ingredient curIng;
    private CraftMacro.Action action;
    private SequenceRunner runner;
    private boolean coinsToClaim = false;
    private int idleTicks = 0;
    private int cycles = 0;
    private int lastGained = 0;
    private String lastFail = "";
    private SequenceRunner retryRunner;
    private int retryWait = 0;
    private int retries = 0;
    private boolean offersOut = false;
    private int lowCoinChecks = 0;
    private final List<CraftMacro.RecoverStep> recoverSteps = new ArrayList<>();
    private CraftMacro.Job recovering;
    private CraftMacro.RecoverStep recoverCur;
    private int recoverRounds = 0;
    private boolean sweeping = false;
    private int sweepIndex = 0;
    private int sweepRounds = 0;
    private static final int MAX_RECOVER_ROUNDS = 3;
    private static final int MAX_SWEEP_ROUNDS = 10;
    private String waitingNote = "starting...";
    private final List<RecipeService.Ingredient> parkQueue = new ArrayList<>();
    private final List<String> unparkQueue = new ArrayList<>();
    private boolean unparking = false;
    private boolean unparkStashed = false;
    private boolean ordersScanned = false;
    private boolean flipsStashed = false;
    private final List<RecipeService.Ingredient> flipQueue = new ArrayList<>();
    private RecipeService.Ingredient pendingCancel;
    private static final List<MacroConfig.Step> SCAN_ORDERS = List.of(
        MacroConfig.Step.of("command", "bz"),
        MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
        MacroConfig.Step.of("clickItem", "Manage Orders"),
        MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
        MacroConfig.Step.of("wait", "10")
    );
    private boolean stashTransferred = false;
    private final List<RecipeService.Ingredient> roomSellQueue = new ArrayList<>();
    private int roomSellAttempts = 0;
    private final ArrayDeque<CraftMacro.Op> ops = new ArrayDeque<>();
    private CraftMacro.Op curOp;
    private String opsMode;
    private String opsDone = "";
    private boolean opsWaiting = false;
    private static final Pattern ORDER_AMOUNT = Pattern.compile("([\\d,]+)x");
    private int stashRounds = 0;
    private boolean roundProgress = false;
    private boolean stashEmpty = false;
    private boolean invFullSeen = false;
    private static final boolean PICKUP_STASH = false;
    private final Set<String> offerQueued = new HashSet<>();
    private static final int MAX_STASH_ROUNDS = 40;
    private String[] invBeforePickup = new String[0];
    private String autoPick;
    private boolean recipeLockedSeen = false;
    private static final Pattern COLLECTION_TIER = Pattern.compile("^(.+?)\\s+([IVXLC]+)$");
    private static final long ORDER_MIN_AGE = 1800000L;
    private static final Map<String, Long> failedOrders = new ConcurrentHashMap<>();
    private boolean noSpaceToClaim = false;
    private final Set<String> craftedNames = new LinkedHashSet<>();
    private final Set<String> pickedBazaar = new LinkedHashSet<>();
    private final Set<String> roomRetried = new HashSet<>();
    private static final Set<String> NAV = Set.of(
        "close", "go back", "next page", "previous page", "pick up all", "sack", "insert into sacks", "stash", "material stash", "item stash"
    );
    private long buyBlockedUntil = 0L;
    private static final Pattern SETUP = Pattern.compile("Buy Order Setup! ([\\d,]+)x (.+?) for ([\\d,.]+) coins");
    private static final Pattern SOLD = Pattern.compile("Claimed ([\\d,.]+) coins from selling ([\\d,]+)x (.+?) at");

    public CraftMacro(AltarMacro var1) {
        this.altar = var1;
    }

    private MacroConfig cfg() {
        return this.altar.config();
    }

    public boolean running() {
        return this.running;
    }

    public int cycles() {
        return this.cycles;
    }

    public static int crafts(RecipeService.Plan var0, int var1) {
        return var0 == null ? 0 : var0.crafts(var1);
    }

    public static int amountOf(RecipeService.Plan var0, int var1, RecipeService.Ingredient var2) {
        return crafts(var0, var1) * var2.perCraft();
    }

    public static double estimate(RecipeService.Plan var0, int var1) {
        if (var0 == null) {
            return Double.NaN;
        } else {
            PriceService.Price var2 = PriceService.get(var0.targetId());
            if (var2 == null) {
                return Double.NaN;
            } else {
                double var3 = (double)crafts(var0, var1) * var0.outputCount() * var2.buy();
                double var5 = 0.0;

                for (RecipeService.Ingredient var8 : var0.ingredients()) {
                    PriceService.Price var9 = PriceService.get(var8.id());
                    if (var9 == null) {
                        return Double.NaN;
                    }

                    var5 += amountOf(var0, var1, var8) * var9.sell();
                }

                return var3 - var5;
            }
        }
    }

    public static int cycleCrafts(RecipeService.Plan var0, MacroConfig.CraftItem var1, int var2, int var3) {
        int var4 = Math.max(1, var2 / Math.max(1, var0.main().perCraft()));
        if (var1.goal() <= 0) {
            return var4;
        } else {
            int var5 = Math.max(0, var1.goal() - var3);
            int var6 = (var5 + var0.outputCount() - 1) / Math.max(1, var0.outputCount());
            return Math.min(var4, var6);
        }
    }

    public static int orders(RecipeService.Plan var0, MacroConfig.CraftItem var1, int var2) {
        if (var1.goal() <= 0) {
            return 0;
        } else {
            long var3 = (long)((var1.goal() + var0.outputCount() - 1) / Math.max(1, var0.outputCount())) * var0.main().perCraft();
            return (int)((var3 + var2 - 1L) / Math.max(1, var2));
        }
    }

    public String estimate() {
        double var1 = 0.0;
        boolean var3 = false;

        for (MacroConfig.CraftItem var5 : this.cfg().craft.items) {
            RecipeService.Plan var6 = var5.fromRaw ? RecipeService.cachedRaw(var5.target) : RecipeService.cached(var5.target);
            if (var6 != null) {
                double var7 = estimate(var6, cycleCrafts(var6, var5, this.cfg().craft.orderSize, 0) * var6.main().perCraft());
                if (!Double.isNaN(var7)) {
                    var1 += var7;
                    var3 = true;
                }
            }
        }

        return var3 ? DragonCalc.signed(var1) + " per order" : null;
    }

    public static List<String> priceIds(MacroConfig var0) {
        ArrayList var1 = new ArrayList<>(PriceService.allIds(var0));

        for (MacroConfig.CraftItem var3 : var0.craft.items) {
            for (RecipeService.Plan var7 : new RecipeService.Plan[]{RecipeService.cached(var3.target), RecipeService.cachedRaw(var3.target)}) {
                if (var7 != null) {
                    for (RecipeService.Ingredient var9 : var7.ingredients()) {
                        if (!var1.contains(var9.id())) {
                            var1.add(var9.id());
                        }
                    }
                }
            }
        }

        return var1;
    }

    private static int amountOf(CraftMacro.Batch var0, RecipeService.Ingredient var1) {
        return var0.crafts * var1.perCraft();
    }

    private boolean big(CraftMacro.Batch var1, RecipeService.Ingredient var2) {
        return amountOf(var1, var2) >= this.cfg().craft.flipThreshold;
    }

    private int openOrders() {
        int var1 = 0;

        for (CraftMacro.Job var3 : this.jobs) {
            for (CraftMacro.Batch var5 : var3.batches) {
                var1 += (int)var5.open();
            }
        }

        return var1;
    }

    public String status() {
        if (this.cfg().craft.items.isEmpty()) {
            return "Craft: queue empty (Craft tab)";
        } else if (!this.running) {
            return "Craft: " + this.cfg().craft.items.size() + " item(s) queued";
        } else if (this.planning) {
            return "Craft: looking up recipes...";
        } else if (this.action == CraftMacro.Action.OP && this.curOp != null) {
            return (this.opsMode == null ? "Craft: " : this.opsMode + ": ") + this.curOp.label();
        } else if (this.action != null && this.cur != null) {
            String var1 = this.curIng != null ? this.curIng.name() : this.cur.name();

            return switch (this.action) {
                case BUY -> "Craft: buy order " + String.format(Locale.ROOT, "%,d", amountOf(this.curBatch, this.curIng)) + "x " + var1;
                case FLIP -> "Craft: flipping " + var1;
                case CANCEL -> "Craft: cancelling flip of " + var1;
                case CLAIM -> "Craft: claiming " + var1;
                case STASH -> "Craft: stash -> sacks";
                case CRAFT -> "Craft: supercrafting " + craftTarget(this.cur).name();
                case SELL -> "Craft: sell offer for " + this.cur.name();
                case CLAIM_COINS -> "Craft: claiming coins";
                case PARK -> "Craft: parking " + var1 + " to free space";
                case UNPARK -> "Craft: cancelling parked " + var1;
                case RECOVER -> "Craft: getting back leftover " + var1;
                case SCAN -> "Craft: checking your bazaar orders";
                case SWEEP_FLIP -> "Craft: flipping filled " + var1;
                case SWEEP_CANCEL -> "Craft: cancelling flip of " + var1;
                case OP -> "Craft: " + (this.curOp != null ? this.curOp.label() : "working");
                case ROOM_SELL -> "Craft: sell offering " + var1 + " to make room";
            };
        } else {
            return "Craft: " + this.waitingNote;
        }
    }

    public void toggle(Minecraft var1) {
        if (this.running) {
            this.stop(var1, "Craft mode stopped.");
        } else {
            this.start(var1, false);
        }
    }

    public void start(Minecraft var1, boolean var2) {
        if (var1.player != null) {
            ArrayList<MacroConfig.CraftItem> var3 = new ArrayList<>(this.cfg().craft.items);
            if (var3.isEmpty()) {
                AltarMacro.say(var1, ChatFormatting.RED, "Your craft queue is empty. Add items in the Craft tab.");
            } else {
                this.running = true;
                this.planning = true;
                this.jobs.clear();
                this.action = null;
                this.runner = null;
                this.cur = null;
                this.coinsToClaim = false;
                this.retryRunner = null;
                this.retryWait = this.retries = this.lowCoinChecks = 0;
                this.recoverSteps.clear();
                this.recovering = null;
                this.recoverRounds = this.sweepIndex = this.sweepRounds = 0;
                this.sweeping = false;
                this.offersOut = false;
                AltarMacro.say(var1, ChatFormatting.GRAY, "Looking up " + var3.size() + " recipe(s)...");
                ArrayList<CompletableFuture<?>> var4 = new ArrayList<>();

                for (MacroConfig.CraftItem var6 : var3) {
                    var4.add(var6.fromRaw ? RecipeService.rawPlan(var6.target) : RecipeService.plan(var6.target));
                }

                CompletableFuture.allOf(var4.toArray(new CompletableFuture[0]))
                    .handle((var0, var1x) -> null)
                    .thenRun(
                        () -> var1.execute(
                            () -> {
                                if (this.running) {
                                    this.planning = false;
                                    int var5 = this.cfg().craft.orderSize;

                                    for (int var6x = 0; var6x < var3.size(); var6x++) {
                                        MacroConfig.CraftItem var7 = var3.get(var6x);
                                        CompletableFuture var8 = var4.get(var6x);
                                        if (var8.isCompletedExceptionally()) {
                                            AltarMacro.say(var1, ChatFormatting.RED, "Skipping " + var7.target + ": no recipe found.");
                                        } else {
                                            RecipeService.Plan var9 = (RecipeService.Plan)var8.join();
                                            CraftMacro.Job var10 = new CraftMacro.Job(var7, var9);
                                            if (var2) {
                                                CraftMacro.Batch var11 = this.newBatch(var10);
                                                if (var11 != null) {
                                                    var11.ing.replaceAll((var0, var1xxx) -> CraftMacro.Ing.ORDERED);
                                                }
                                            }

                                            this.jobs.add(var10);
                                            AltarMacro.say(
                                                var1,
                                                ChatFormatting.GREEN,
                                                var9.targetName()
                                                    + ": "
                                                    + (
                                                        var7.goal() > 0
                                                            ? String.format(Locale.ROOT, "%,d", var7.goal())
                                                                + "x in "
                                                                + orders(var9, var7, var5)
                                                                + " order(s) of up to "
                                                            : (
                                                                var7.amountMode == 2
                                                                    ? "spending up to " + var7.pursePercent + "% of your purse, orders of up to "
                                                                    : "until your purse runs out, orders of up to "
                                                            )
                                                    )
                                                    + String.format(Locale.ROOT, "%,d", var5)
                                                    + " "
                                                    + var9.main().name()
                                                    + (var9.raw() ? " (from raw, " + var9.stages().size() + " in-between crafts)" : "")
                                            );
                                        }
                                    }

                                    if (this.jobs.isEmpty()) {
                                        this.stop(var1, "Nothing in the queue can be crafted.");
                                    } else {
                                        PriceService.refresh(priceIds(this.cfg())).thenRun(() -> var1.execute(() -> {
                                            String var2xxx = this.estimate();
                                            if (var2xxx != null) {
                                                AltarMacro.say(var1, ChatFormatting.GOLD, "Estimated " + var2xxx + " (all items)");
                                            }
                                        }));
                                    }
                                }
                            }
                        )
                    );
            }
        }
    }

    public void resumeStep(Minecraft var1) {
        if (this.runner != null) {
            this.runner.restart();
        }

        this.idleTicks = 0;
    }

    private boolean queueRoomSells(Minecraft var1) {
        if (InventoryHelper.freeSlots(var1.player) >= 3) {
            this.roomSellAttempts = 0;
            return false;
        } else if (++this.roomSellAttempts > 2) {
            return false;
        } else {
            HashSet var2 = new HashSet();
            HashSet var3 = new HashSet();

            for (CraftMacro.Job var5 : this.jobs) {
                var3.add(var5.name().toLowerCase(Locale.ROOT));

                for (RecipeService.Ingredient var7 : var5.plan.stages()) {
                    var3.add(var7.name().toLowerCase(Locale.ROOT));
                }

                for (RecipeService.Ingredient var15 : var5.plan.ingredients()) {
                    var2.add(var15.name().toLowerCase(Locale.ROOT));
                }
            }

            LinkedHashMap<String, String> var11 = new LinkedHashMap<>();
            LinkedHashMap<String, String> var12 = new LinkedHashMap<>();

            for (int var14 = 9; var14 < 36; var14++) {
                ItemStack var16 = var1.player.getInventory().getItem(var14);
                if (!var16.isEmpty()) {
                    String var8 = InventoryHelper.name(var16);
                    String var9 = var8.toLowerCase(Locale.ROOT);
                    if (!var2.contains(var9) && !var11.containsKey(var8) && !var12.containsKey(var8)) {
                        String var10 = bazaarId(var8);
                        if (var10 != null) {
                            (var3.contains(var9) ? var11 : var12).put(var8, var10);
                        }
                    }
                }
            }

            var11.putAll(var12);
            this.roomSellQueue.clear();
            var11.forEach((var1x, var2x) -> this.roomSellQueue.add(new RecipeService.Ingredient(var2x, var1x, 0)));
            if (this.roomSellQueue.isEmpty()) {
                return false;
            } else {
                AltarMacro.say(var1, ChatFormatting.AQUA, "Inventory's full: sell offering " + String.join(", ", var11.keySet()) + " before supercrafting...");
                return true;
            }
        }
    }

    private void makeRoom(Minecraft var1, CraftMacro.Job var2, String var3) {
        int var4 = 64;

        try {
            var4 = Integer.parseInt(var3.substring(var3.indexOf("NO_SPACE:") + 9).trim());
        } catch (NumberFormatException var19) {
        }

        int var5 = Math.min(30, (int)Math.ceil((double)var4 * var2.plan.outputCount() / 64.0) + 1);
        int var6 = Math.max(1, var5 - InventoryHelper.freeSlots(var1.player));
        HashSet var7 = new HashSet();
        HashMap var8 = new HashMap();

        for (CraftMacro.Job var10 : this.jobs) {
            var7.add(var10.name().toLowerCase(Locale.ROOT));

            for (RecipeService.Ingredient var12 : var10.plan.ingredients()) {
                var8.put(var12.name().toLowerCase(Locale.ROOT), var12.id());
            }

            for (RecipeService.Ingredient var26 : var10.plan.stages()) {
                var7.add(var26.name().toLowerCase(Locale.ROOT));
            }
        }

        LinkedHashMap<String, Integer> var20 = new LinkedHashMap<>();

        for (int var21 = 0; var21 < 36; var21++) {
            ItemStack var24 = var1.player.getInventory().getItem(var21);
            if (!var24.isEmpty()) {
                var20.merge(InventoryHelper.name(var24), 1, Integer::sum);
            }
        }

        ArrayList<RecipeService.Ingredient> var22 = new ArrayList<>();
        ArrayList<RecipeService.Ingredient> var25 = new ArrayList<>();

        for (Entry var13 : var20.entrySet()) {
            String var14 = ((String)var13.getKey()).toLowerCase(Locale.ROOT);
            if (!var7.contains(var14) && !var14.contains("skyblock menu")) {
                String var15 = (String)var8.get(var14);
                boolean var16 = var15 != null;
                if (var15 == null) {
                    for (BazaarCatalog.Product var18 : BazaarCatalog.products()) {
                        if (var18.name().equalsIgnoreCase((String)var13.getKey())) {
                            var15 = var18.id();
                            break;
                        }
                    }
                }

                if (var15 != null) {
                    (var16 ? var25 : var22).add(new RecipeService.Ingredient(var15, (String)var13.getKey(), (Integer)var13.getValue()));
                }
            }
        }

        var22.sort((var0, var1x) -> Integer.compare(var1x.perCraft(), var0.perCraft()));
        var25.sort((var0, var1x) -> Integer.compare(var1x.perCraft(), var0.perCraft()));
        int var28 = 0;
        ArrayList var29 = new ArrayList();

        for (List<RecipeService.Ingredient> var32 : List.of(var22)) {
            for (RecipeService.Ingredient var36 : var32) {
                if (var28 >= var6) {
                    break;
                }

                this.parkQueue.add(var36);
                var29.add(var36.id());
                var28 += var36.perCraft();
            }
        }

        if (this.parkQueue.isEmpty() && this.sweeping) {
            this.sweepIndex++;
        } else if (this.parkQueue.isEmpty()) {
            this.stop(var1, "Inventory is full of crafted items and there's nothing I can park. Free a slot (e.g. put something in storage) and start again.");
        } else {
            PriceService.refresh(var29);
            StringBuilder var31 = new StringBuilder();

            for (RecipeService.Ingredient var35 : this.parkQueue) {
                var31.append(var31.isEmpty() ? "" : ", ").append(var35.name());
            }

            AltarMacro.say(
                var1,
                ChatFormatting.GOLD,
                "Not enough inventory space for "
                    + var4
                    + " crafts. Parking "
                    + var31
                    + " as sell offers at +"
                    + Math.round(this.cfg().craft.flipMarkup * 100.0)
                    + "% (they won't sell; /hearth unpark gets them back)."
            );
        }
    }

    private static MacroConfig.Step st(String var0, String var1) {
        return MacroConfig.Step.of(var0, var1);
    }

    private static MacroConfig.Step opt(MacroConfig.Step var0) {
        var0.optional = true;
        return var0;
    }

    private static List<MacroConfig.Step> manageOrders(MacroConfig.Step... var0) {
        ArrayList var1 = new ArrayList<>(
            List.of(
                st("command", "bz"), st("waitScreen", "Bazaar ➜"), st("clickItem", "Manage Orders"), st("waitScreen", "Your Bazaar Orders"), st("wait", "6")
            )
        );
        var1.addAll(List.of(var0));
        return var1;
    }

    private static Map<String, String> vars(String var0, String var1, String var2) {
        HashMap var3 = new HashMap();
        var3.put("$ITEM", var0);
        var3.put("$BAZAAR_ID", var1);
        var3.put("$AMOUNT_FMT", var2);
        return var3;
    }

    private boolean startOps(Minecraft var1, String var2, String var3) {
        if (this.running) {
            AltarMacro.say(var1, ChatFormatting.RED, "Stop the macro first.");
            return false;
        } else {
            this.jobs.clear();
            this.ops.clear();
            this.curOp = null;
            this.opsMode = var2;
            this.opsDone = var3;
            this.craftedNames.clear();
            this.pickedBazaar.clear();
            this.offerQueued.clear();
            this.roomRetried.clear();
            this.opsWaiting = false;
            this.unparking = false;
            this.retryRunner = null;
            this.retryWait = this.retries = 0;
            this.running = true;
            this.planning = false;
            this.idleTicks = 9;
            return true;
        }
    }

    private static String bazaarId(String var0) {
        for (BazaarCatalog.Product var2 : BazaarCatalog.products()) {
            if (var2.name().equalsIgnoreCase(var0)) {
                return var2.id();
            }
        }

        return null;
    }

    private static String cleanStashName(String var0) {
        String var1 = var0.replaceAll("^[\\d,]+x?\\s+", "")
            .replaceAll("\\s*[x×]\\s*[\\d,]+$", "")
            .replaceAll("\\s*\\([\\d,]+\\)$", "")
            .replaceAll("\\s+[\\d,]+x?$", "")
            .trim();
        if (bazaarId(var1) != null) {
            return var1;
        } else {
            String var2 = null;

            for (BazaarCatalog.Product var4 : BazaarCatalog.products()) {
                if (var1.toLowerCase(Locale.ROOT).contains(var4.name().toLowerCase(Locale.ROOT)) && (var2 == null || var4.name().length() > var2.length())) {
                    var2 = var4.name();
                }
            }

            return var2 != null ? var2 : var1;
        }
    }

    private static List<CraftMacro.Order> readOrders(Minecraft var0) {
        ArrayList var1 = new ArrayList();
        AbstractContainerScreen var2 = InventoryHelper.containerScreen(var0);
        if (var2 == null) {
            return var1;
        } else {
            for (Slot var4 : var2.getMenu().slots) {
                if (!(var4.container instanceof Inventory) && !var4.getItem().isEmpty()) {
                    String var5 = InventoryHelper.name(var4.getItem());
                    boolean var6 = var5.startsWith("BUY ");
                    boolean var7 = var5.startsWith("SELL ");
                    if (var6 || var7) {
                        String var8 = var5.substring(var6 ? 4 : 5).trim();
                        boolean var9 = false;
                        String var10 = "";

                        for (String var12 : InventoryHelper.lore(var4.getItem())) {
                            if (var12.contains("100%")) {
                                var9 = true;
                            }

                            if (var10.isEmpty() && var12.toLowerCase(Locale.ROOT).contains("amount")) {
                                Matcher var13 = ORDER_AMOUNT.matcher(var12);
                                if (var13.find()) {
                                    var10 = var13.group(1);
                                }
                            }
                        }

                        String var14 = bazaarId(var8);
                        var1.add(new CraftMacro.Order(var6, var8, var14 != null ? var14 : var8.toUpperCase(Locale.ROOT).replace(' ', '_'), var10, var9));
                    }
                }
            }

            return var1;
        }
    }

    public void unpark(Minecraft var1) {
        this.unpark(var1, 0);
    }

    public void unpark(Minecraft var1, int var2) {
        if (this.startOps(var1, "Unpark", "Unpark done: orders handled, items crafted up / in your sacks.")) {
            MacroConfig.CraftFlip var3 = this.cfg().craft;
            this.ops
                .add(
                    new CraftMacro.Op(
                        "checking your bazaar orders",
                        manageOrders(),
                        Map.of(),
                        var3xx -> {
                            List<CraftMacro.Order> var4 = readOrders(var3xx);
                            if (var3xx.gui.screen() != null) {
                                var3xx.player.closeContainer();
                            }

                            ArrayList<CraftMacro.Order> var5 = new ArrayList<>(var4);
                            var5.sort(
                                Comparator.comparingInt(
                                    var1xx -> var1xx.filled()
                                        ? 0
                                        : (!var1xx.buy() && var3.parked.stream().anyMatch(var1xxxx -> var1xxxx.equalsIgnoreCase(var1xx.item())) ? 1 : 2)
                                )
                            );
                            int var6 = 0;
                            int var7 = 0;
                            Iterator var8 = var5.iterator();

                            while (var8.hasNext()) {
                                CraftMacro.Order var9 = (CraftMacro.Order)var8.next();
                                if (var9.buy() && !var9.filled()) {
                                    String var10 = orderKey(var9.item(), var9.amountFmt());
                                    Long var11 = var3.orderTimes == null ? null : var3.orderTimes.get(var10);
                                    Long var12 = failedOrders.get(var10);
                                    if (var12 != null && System.currentTimeMillis() - var12 < 600000L) {
                                        var8.remove();
                                        var7++;
                                    } else if (var11 != null && System.currentTimeMillis() - var11 < 1800000L) {
                                        var8.remove();
                                        var6++;
                                    }
                                }
                            }

                            if (var6 > 0) {
                                AltarMacro.say(var3xx, ChatFormatting.GRAY, "Leaving " + var6 + " buy order(s) alone: placed less than 30 min ago.");
                            }

                            if (var7 > 0) {
                                AltarMacro.say(var3xx, ChatFormatting.GRAY, "Skipping " + var7 + " buy order(s) that couldn't be cancelled a moment ago.");
                            }

                            int var13 = var2 <= 0 ? var5.size() : Math.min(var2, var5.size());
                            if (var13 == 0) {
                                AltarMacro.say(var3xx, ChatFormatting.GRAY, "No bazaar orders to unpark.");
                            } else {
                                AltarMacro.say(var3xx, ChatFormatting.AQUA, "Unparking " + var13 + " of " + var4.size() + " order(s)...");
                                PriceService.refresh(var5.stream().map(CraftMacro.Order::id).toList());
                            }

                            ArrayList var14 = new ArrayList();

                            for (CraftMacro.Order var17 : var5.subList(0, var13)) {
                                Map var20 = vars(var17.item(), var17.id(), var17.amountFmt());
                                if (var17.buy() && var17.filled()) {
                                    var14.add(new CraftMacro.Op("flipping " + var17.item(), var3.flipSequence, var20, null, true));
                                    var14.add(new CraftMacro.Op("cancelling flip of " + var17.item(), var3.cancelSequence, var20, null, true));
                                } else if (var17.buy()) {
                                    if (bazaarId(var17.item()) != null && !var17.id().startsWith("ENCHANTED_")) {
                                        RecipeService.layout("ENCHANTED_" + var17.id());
                                    }

                                    var14.addAll(this.claimThenCancel(var17, 0));
                                } else if (var17.filled()) {
                                    var14.add(
                                        new CraftMacro.Op(
                                            "claiming sold " + var17.item(),
                                            manageOrders(
                                                MacroConfig.Step.lore("clickItem", "SELL $ITEM", "$AMOUNT_FMTx"), st("wait", "15"), st("closeScreen", "")
                                            ),
                                            var20,
                                            null,
                                            true
                                        )
                                    );
                                } else {
                                    var14.add(new CraftMacro.Op("cancelling sell offer " + var17.item(), var3.cancelSequence, var20, var3xxx -> {
                                        var3.parked.removeIf(var1xxx -> var1xxx.equalsIgnoreCase(var17.item()));
                                        this.cfg().save();
                                    }, true));
                                }
                            }

                            LinkedHashMap var16 = new LinkedHashMap();

                            for (CraftMacro.Order var21 : var5.subList(0, var13)) {
                                if (var21.buy() || !var21.filled()) {
                                    var16.put(var21.item(), var21.id());
                                }
                            }

                            var14.add(
                                new CraftMacro.Op(
                                    "looking in your stash",
                                    List.of(st("command", "viewstash material"), st("wait", "20")),
                                    Map.of(),
                                    var1xx -> {
                                        Map<String, Integer> var2xx = readStash(var1xx);
                                        if (!var2xx.isEmpty()) {
                                            AltarMacro.say(
                                                var1xx,
                                                ChatFormatting.GRAY,
                                                "Stash: "
                                                    + var2xx.entrySet()
                                                        .stream()
                                                        .map(var0x -> String.format(Locale.ROOT, "%,dx %s", var0x.getValue(), var0x.getKey()))
                                                        .collect(Collectors.joining(", "))
                                            );
                                        }

                                        for (String var4x : var2xx.keySet()) {
                                            String var5x = bazaarId(var4x);
                                            if (var5x != null) {
                                                var16.putIfAbsent(var4x, var5x);
                                            }
                                        }

                                        if (var1xx.gui.screen() != null) {
                                            var1xx.player.closeContainer();
                                        }
                                    },
                                    true
                                )
                            );
                            if (var2 <= 0) {
                                var3.parked.clear();
                                this.cfg().save();
                            }

                            this.stashRounds = 0;
                            var14.addAll(this.stashRound(var3xx, var16));

                            for (int var19 = var14.size() - 1; var19 >= 0; var19--) {
                                this.ops.addFirst((CraftMacro.Op)var14.get(var19));
                            }
                        },
                        false
                    )
                );
        }
    }

    public void emptyStash(Minecraft var1) {
        if (this.startOps(var1, "Empty stash", "Stash emptied: into your sacks, crafted up, the rest sold to the NPC.")) {
            LinkedHashMap var2 = new LinkedHashMap();
            this.ops
                .add(
                    new CraftMacro.Op(
                        "looking in your stash",
                        List.of(st("command", "viewstash material"), st("wait", "20")),
                        Map.of(),
                        var1x -> {
                            Map<String, Integer> var2x = readStash(var1x);
                            if (var1x.gui.screen() != null) {
                                var1x.player.closeContainer();
                            }

                            if (!var2x.isEmpty()) {
                                AltarMacro.say(
                                    var1x,
                                    ChatFormatting.AQUA,
                                    "Stash: "
                                        + var2x.entrySet()
                                            .stream()
                                            .map(var0x -> String.format(Locale.ROOT, "%,dx %s", var0x.getValue(), var0x.getKey()))
                                            .collect(Collectors.joining(", "))
                                );
                            }

                            for (String var4 : var2x.keySet()) {
                                String var5 = bazaarId(var4);
                                if (var5 != null) {
                                    var2.put(var4, var5);
                                }
                            }
                        },
                        true
                    )
                );
            this.stashRounds = 0;
            this.ops.addAll(this.stashRound(var1, var2));
        }
    }

    private List<CraftMacro.Op> stashRound(Minecraft var1, Map<String, String> var2) {
        this.roundProgress = false;
        this.stashEmpty = false;
        return this.stashToSacksThenNpc(
            () -> this.queueCraftUps(
                var1, var2, () -> this.ops.addLast(new CraftMacro.Op("checking the stash again", List.of(st("wait", "10")), Map.of(), var2xxx -> {
                    this.stashRounds++;
                    this.roomRetried.clear();
                    if (InventoryHelper.freeSlots(var2xxx.player) < 3) {
                        List var3 = this.makeRoomOps(var2xxx);
                        if (!var3.isEmpty()) {
                            this.roundProgress = true;
                            this.ops.addAll(var3);
                        }
                    }

                    if (this.stashEmpty) {
                        AltarMacro.say(var2xxx, ChatFormatting.GREEN, "Stash is empty.");
                    } else if (!this.roundProgress) {
                        AltarMacro.say(var2xxx, ChatFormatting.GRAY, "Nothing more moved or crafted this round, done.");
                    } else if (this.stashRounds >= 40) {
                        AltarMacro.say(var2xxx, ChatFormatting.YELLOW, "Stopping after " + this.stashRounds + " rounds.");
                    } else {
                        AltarMacro.say(var2xxx, ChatFormatting.AQUA, "Round " + (this.stashRounds + 1) + ": emptying the stash again...");
                        this.ops.addAll(this.stashRound(var2xxx, var2));
                    }
                }, true))
            )
        );
    }

    private static String[] invSlots(Minecraft var0) {
        String[] var1 = new String[36];
        Inventory var2 = var0.player.getInventory();

        for (int var3 = 0; var3 < var1.length; var3++) {
            ItemStack var4 = var2.getItem(var3);
            var1[var3] = var4.isEmpty() ? "" : InventoryHelper.name(var4) + " x" + var4.getCount();
        }

        return var1;
    }

    private List<CraftMacro.Op> stashToSacksThenNpc(Runnable var1) {
        MacroConfig.CraftFlip var2 = this.cfg().craft;
        ArrayList var3 = new ArrayList();
        var3.add(new CraftMacro.Op("stash -> sacks", var2.stashSequence, Map.of(), var1x -> {
            this.invBeforePickup = invSlots(var1x);
            this.invFullSeen = false;
        }, true));
        var3.add(new CraftMacro.Op("stash -> sacks done", List.of(st("wait", "2")), Map.of(), var2x -> {
            if (this.invFullSeen || InventoryHelper.freeSlots(var2x.player) < 3) {
                List var3x = this.makeRoomOps(var2x);
                if (!var3x.isEmpty()) {
                    this.roundProgress = true;

                    for (int var4 = var3x.size() - 1; var4 >= 0; var4--) {
                        this.ops.addFirst((CraftMacro.Op)var3x.get(var4));
                    }
                }
            }

            this.invFullSeen = false;
            var1.run();
        }, true));
        return var3;
    }

    private void queueCraftUps(Minecraft var1, Map<String, String> var2, Runnable var3) {
        MacroConfig.CraftFlip var4 = this.cfg().craft;
        this.opsWaiting = true;
        ArrayList<CompletableFuture<?>> var5 = new ArrayList<>();

        for (MacroConfig.CraftItem var7 : var4.items) {
            if (var7.target != null && !var7.target.isBlank()) {
                CompletableFuture<RecipeService.Plan> var8 = var7.fromRaw ? RecipeService.rawPlan(var7.target) : RecipeService.plan(var7.target);
                var5.add(var8.handle((var0, var1x) -> {
                    if (var0 == null) {
                        return List.of();
                    } else {
                        ArrayList var2x = new ArrayList<>(var0.stages());
                        var2x.add(new RecipeService.Ingredient(var0.targetId(), var0.targetName(), 0));
                        return var2x;
                    }
                }));
            }
        }

        CompletableFuture.allOf(var5.toArray(new CompletableFuture[0]))
            .handle((var0, var1x) -> null)
            .thenRun(
                () -> var1.execute(
                    () -> {
                        if (this.opsMode != null) {
                            LinkedHashMap<String, String> var4x = new LinkedHashMap<>();

                            for (CompletableFuture var6 : var5) {
                                List<RecipeService.Ingredient> var7x = (List<RecipeService.Ingredient>)var6.getNow(null);
                                if (var7x != null) {
                                    for (RecipeService.Ingredient var9 : var7x) {
                                        var4x.putIfAbsent(var9.id(), var9.name());
                                    }
                                }
                            }

                            ArrayList var10 = new ArrayList();
                            this.craftedNames.addAll(var4x.values());
                            if (InventoryHelper.freeSlots(var1.player) < 3) {
                                var10.addAll(this.makeRoomOps(var1));
                            }

                            var4x.forEach((var2xxx, var3xxx) -> var10.add(this.craftOp(var2xxx, var3xxx)));
                            if (var10.isEmpty()) {
                                if (this.stashRounds == 0) {
                                    AltarMacro.say(
                                        var1,
                                        ChatFormatting.GRAY,
                                        "Nothing to supercraft: add the item to the Craft queue (e.g. Enchanted Coal) to have it crafted."
                                    );
                                }
                            } else if (this.stashRounds == 0) {
                                AltarMacro.say(
                                    var1, ChatFormatting.AQUA, "Supercrafting from your sacks / inventory: " + String.join(", ", var4x.values()) + "."
                                );
                            }

                            this.ops.addAll(var10);
                            var3.run();
                            this.opsWaiting = false;
                        }
                    }
                )
            );
    }

    public void autoFlip(Minecraft var1) {
        if (this.startOps(var1, "Auto flip", "Auto flip: nothing to flip.")) {
            this.opsWaiting = true;
            AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: finding the best flip (money per week)...");
            FlipFinder.scan(false)
                .whenComplete(
                    (var2, var3) -> var1.execute(
                        () -> {
                            if (this.opsMode != null) {
                                List var2x = FlipFinder.bestWeekly(this.cfg().craft);
                                if (var2x.isEmpty()) {
                                    AltarMacro.say(var1, ChatFormatting.RED, "Auto flip: no profitable flips with this volume filter (Craft tab).");
                                    this.opsWaiting = false;
                                } else {
                                    if (this.cfg().craft.collections.isEmpty() || System.currentTimeMillis() - this.cfg().craft.collectionsAt > 1800000L) {
                                        AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: reading your collections...");
                                        this.ops.addLast(this.collectionsMenuOp());
                                    }

                                    this.ops
                                        .addLast(
                                            new CraftMacro.Op(
                                                "choosing the best unlocked flip",
                                                List.of(st("wait", "1")),
                                                Map.of(),
                                                var2xxx -> this.chooseFlip(var2xxx, var2x),
                                                true
                                            )
                                        );
                                    this.opsWaiting = false;
                                }
                            }
                        }
                    )
                );
        }
    }

    private static List<MacroConfig.Step> openCollections() {
        return new ArrayList<>(
            List.of(
                st("closeScreen", ""),
                st("useHotbar", "SkyBlock Menu"),
                st("waitScreen", "SkyBlock Menu"),
                st("clickItem", "Collections"),
                st("waitScreen", "Collection"),
                st("wait", "8")
            )
        );
    }

    private CraftMacro.Op collectionsMenuOp() {
        return new CraftMacro.Op("opening your collections", openCollections(), Map.of(), var1 -> {
            ArrayList<String> var2 = new ArrayList<>();
            AbstractContainerScreen var3 = InventoryHelper.containerScreen(var1);
            if (var3 != null) {
                for (Slot var5 : var3.getMenu().slots) {
                    if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty()) {
                        String var6 = InventoryHelper.name(var5.getItem());
                        if (var6.toLowerCase(Locale.ROOT).endsWith("collection") || var6.toLowerCase(Locale.ROOT).endsWith("collections")) {
                            var2.add(var6);
                        }
                    }
                }
            }

            if (var1.gui.screen() != null) {
                var1.player.closeContainer();
            }

            if (var2.isEmpty()) {
                AltarMacro.say(var1, ChatFormatting.YELLOW, "Auto flip: couldn't find the collection categories, checking recipes in /recipe instead.");
            } else {
                this.cfg().craft.collections.clear();
                ArrayList var7 = new ArrayList();

                for (String var10 : var2) {
                    var7.add(this.categoryOp(var10, false));
                }

                var7.add(new CraftMacro.Op("collections read", List.of(st("wait", "1")), Map.of(), var1x -> {
                    this.cfg().craft.collectionsAt = System.currentTimeMillis();
                    this.cfg().save();
                    AltarMacro.say(var1x, ChatFormatting.GREEN, "Auto flip: read " + this.cfg().craft.collections.size() + " collections.");
                }, true));

                for (int var9 = var7.size() - 1; var9 >= 0; var9--) {
                    this.ops.addFirst((CraftMacro.Op)var7.get(var9));
                }
            }
        }, true);
    }

    private CraftMacro.Op categoryOp(String var1, boolean var2) {
        List var3 = openCollections();
        var3.add(st("clickItem", var1));
        var3.add(st("wait", "15"));
        if (var2) {
            var3.add(st("clickItem", "Next Page"));
            var3.add(st("wait", "15"));
        }

        return new CraftMacro.Op("reading " + var1 + (var2 ? " (page 2)" : ""), var3, Map.of(), var3x -> {
            AbstractContainerScreen var4 = InventoryHelper.containerScreen(var3x);
            boolean var5 = false;
            if (var4 != null) {
                for (Slot var7 : var4.getMenu().slots) {
                    if (!(var7.container instanceof Inventory) && !var7.getItem().isEmpty()) {
                        String var8 = InventoryHelper.name(var7.getItem());
                        if (var8.equalsIgnoreCase("Next Page")) {
                            var5 = true;
                        }

                        Matcher var9 = COLLECTION_TIER.matcher(var8);
                        if (var9.matches()) {
                            int var10 = RecipeService.roman(var9.group(2));
                            if (var10 > 0) {
                                this.cfg().craft.collections.put(var9.group(1).trim().toLowerCase(Locale.ROOT), var10);
                            }
                        }
                    }
                }
            }

            if (var3x.gui.screen() != null) {
                var3x.player.closeContainer();
            }

            if (var5 && !var2) {
                this.ops.addFirst(this.categoryOp(var1, true));
            }
        }, true);
    }

    private void chooseFlip(Minecraft var1, List<FlipFinder.Flip> var2) {
        Map var3 = this.cfg().craft.collections;
        Map var4 = this.cfg().craft.unlocked;
        int var5 = 0;
        int var6 = 0;

        for (FlipFinder.Flip var8 : var2) {
            RecipeService.Requirement var9 = RecipeService.requirement(var8.id());
            if (var9 != null && !var3.isEmpty()) {
                Integer var10 = var9.collection().isEmpty() ? Integer.MAX_VALUE : (Integer)var3.get(var9.collection().toLowerCase(Locale.ROOT));
                if (var10 != null) {
                    if (var10 >= var9.tier()) {
                        AltarMacro.say(
                            var1,
                            ChatFormatting.GREEN,
                            "Auto flip: "
                                + var8.name()
                                + (var9.collection().isEmpty() ? "" : " (" + var9.collection() + " " + var9.tier() + ")")
                                + " is unlocked, "
                                + DragonCalc.signed(var8.weekly())
                                + "/week ("
                                + DragonCalc.signed(var8.profitPerItem())
                                + "/item)."
                        );
                        if (var6 == 0) {
                            this.autoPick = var8.id();
                        } else {
                            this.ops.addLast(this.pickOp(var8.id()));
                        }

                        return;
                    }

                    if (var5++ < 3) {
                        AltarMacro.say(
                            var1,
                            ChatFormatting.GRAY,
                            "Auto flip: " + var8.name() + " needs " + var9.collection() + " " + var9.tier() + " (you have " + var10 + ")."
                        );
                    }
                    continue;
                }

                if (var3.size() > 5 && !var9.collection().isEmpty()) {
                    if (var5++ < 3) {
                        AltarMacro.say(var1, ChatFormatting.GRAY, "Auto flip: " + var8.name() + " needs " + var9.collection() + " " + var9.tier() + ".");
                    }
                    continue;
                }
            }

            Boolean var11 = (Boolean)var4.get(var8.id());
            if (!Boolean.FALSE.equals(var11)) {
                if (Boolean.TRUE.equals(var11)) {
                    if (var6 == 0) {
                        this.autoPick = var8.id();
                    } else {
                        this.ops.addLast(this.pickOp(var8.id()));
                    }

                    return;
                }

                if (++var6 > 12) {
                    break;
                }

                this.ops.addLast(this.unlockCheckOp(var8));
            }
        }
    }

    private CraftMacro.Op pickOp(String var1) {
        return new CraftMacro.Op("picking " + BazaarCatalog.pretty(var1), List.of(st("wait", "1")), Map.of(), var2 -> {
            this.autoPick = var1;
            this.ops.clear();
        }, true);
    }

    private CraftMacro.Op unlockCheckOp(FlipFinder.Flip var1) {
        List var2 = List.of(st("wait", "1"), st("command", "recipe " + var1.id()), st("wait", "25"));
        return new CraftMacro.Op(
            "checking if you can craft " + var1.name(),
            var2,
            Map.of(),
            var2x -> {
                boolean var3 = false;
                if (InventoryHelper.containerScreen(var2x) != null && !this.recipeLockedSeen) {
                    int var4 = InventoryHelper.findContainerSlotByText(var2x, "Supercraft");
                    if (var4 >= 0) {
                        var3 = true;

                        for (String var6 : InventoryHelper.lore(InventoryHelper.slotItem(var2x, var4))) {
                            String var7 = var6.toLowerCase(Locale.ROOT);
                            if (var7.contains("locked") || var7.contains("requires") || var7.contains("collection")) {
                                var3 = false;
                            }
                        }
                    }
                }

                this.recipeLockedSeen = false;
                if (var2x.gui.screen() != null) {
                    var2x.player.closeContainer();
                }

                this.cfg().craft.unlocked.put(var1.id(), var3);
                this.cfg().save();
                if (var3) {
                    AltarMacro.say(
                        var2x,
                        ChatFormatting.GREEN,
                        "Auto flip: "
                            + var1.name()
                            + " is unlocked, "
                            + DragonCalc.signed(var1.weekly())
                            + "/week ("
                            + DragonCalc.signed(var1.profitPerItem())
                            + "/item)."
                    );
                    this.autoPick = var1.id();
                    this.ops.clear();
                } else {
                    AltarMacro.say(var2x, ChatFormatting.GRAY, "Auto flip: " + var1.name() + " isn't unlocked for you, next...");
                }
            },
            true
        );
    }

    private void startAutoFlip(Minecraft var1, String var2) {
        MacroConfig.CraftFlip var3 = this.cfg().craft;
        MacroConfig.CraftItem var4 = MacroConfig.CraftItem.purse(var2, Math.max(1, Math.min(100, var3.autoFlipPercent)));
        var3.items.clear();
        var3.items.add(var4);
        this.cfg().mode = "craft";
        this.cfg().save();
        AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: crafting " + BazaarCatalog.pretty(var2) + " with up to " + var4.pursePercent + "% of your purse.");
        this.start(var1, false);
    }

    private static String orderKey(String var0, String var1) {
        return (var0 + "|" + var1).toLowerCase(Locale.ROOT);
    }

    private List<CraftMacro.Op> claimThenCancel(CraftMacro.Order var1, int var2) {
        Map var3 = vars(var1.item(), var1.id(), var1.amountFmt());
        String var4 = orderKey(var1.item(), var1.amountFmt());
        var3.put("$ORDER_KEY", var4);
        ArrayList var5 = new ArrayList();
        var5.add(new CraftMacro.Op("getting ready to claim " + var1.item(), List.of(st("wait", "1")), Map.of(), var1x -> this.noSpaceToClaim = false, true));
        var5.add(
            new CraftMacro.Op(
                "claiming buy order " + var1.item(),
                manageOrders(MacroConfig.Step.lore("clickItem", "BUY $ITEM", "$AMOUNT_FMTx"), st("wait", "15"), st("closeScreen", "")),
                var3,
                var5x -> {
                    ArrayList var6 = new ArrayList<>(this.craftInInventory(var5x, var1.item(), var1.id(), 0));
                    if (this.noSpaceToClaim) {
                        if (var2 >= 3) {
                            failedOrders.put(var4, System.currentTimeMillis());
                            AltarMacro.say(var5x, ChatFormatting.YELLOW, "Still no room to claim the " + var1.item() + " order, skipping it for now.");
                            return;
                        }

                        AltarMacro.say(var5x, ChatFormatting.AQUA, "No room to claim the " + var1.item() + ": crafting what's in the inventory first...");
                        var6.addAll(this.claimThenCancel(var1, var2 + 1));
                    } else {
                        var6.add(
                            new CraftMacro.Op(
                                "cancelling buy order " + var1.item(),
                                manageOrders(
                                    MacroConfig.Step.lore("rightClickItem", "BUY $ITEM", "$AMOUNT_FMTx"),
                                    st("waitScreen", "Order options"),
                                    st("clickText", "Cancel Order"),
                                    st("wait", "20"),
                                    st("closeScreen", "")
                                ),
                                var3,
                                var2xx -> {
                                    if (this.cfg().craft.orderTimes != null) {
                                        this.cfg().craft.orderTimes.remove(var4);
                                    }

                                    this.cfg().save();
                                },
                                true
                            )
                        );
                    }

                    for (int var7 = var6.size() - 1; var7 >= 0; var7--) {
                        this.ops.addFirst((CraftMacro.Op)var6.get(var7));
                    }
                },
                true
            )
        );
        return var5;
    }

    private List<CraftMacro.Op> craftInInventory(Minecraft var1, String var2, String var3, int var4) {
        if (var3 != null && !var3.startsWith("ENCHANTED_") && var4 < 20) {
            RecipeService.Layout var5 = RecipeService.cachedLayout("ENCHANTED_" + var3);
            if (var5 != null && var5.ingredientId().equalsIgnoreCase(var3)) {
                String var6 = "=" + var2;
                int var7 = InventoryHelper.count(var1.player, var6);
                if (var7 < var5.perSlot() * var5.slots().size()) {
                    return List.of();
                } else {
                    List var8 = List.of(
                        st("command", "craft"),
                        st("waitScreen", "Craft Item"),
                        MacroConfig.Step.slots("clearSlots", var5.slots()),
                        MacroConfig.Step.distribute(var6, var5.slots(), var5.perSlot()),
                        st("wait", "10"),
                        st("takeOutput", "23"),
                        st("wait", "6"),
                        MacroConfig.Step.slots("clearSlots", var5.slots()),
                        st("closeScreen", "")
                    );
                    if (var4 == 0) {
                        AltarMacro.say(var1, ChatFormatting.AQUA, "Crafting the " + var2 + " in your inventory in /craft...");
                    }

                    return List.of(new CraftMacro.Op("crafting " + var2 + " in /craft", var8, Map.of(), var6xx -> {
                        int var7x = InventoryHelper.count(var6xx.player, var6);
                        if (var7x < var7) {
                            List var8x = this.craftInInventory(var6xx, var2, var3, var4 + 1);

                            for (int var9 = var8x.size() - 1; var9 >= 0; var9--) {
                                this.ops.addFirst((CraftMacro.Op)var8x.get(var9));
                            }
                        }
                    }, true));
                }
            } else {
                return List.of();
            }
        } else {
            return List.of();
        }
    }

    private void offerFirst(String var1) {
        if (this.offerQueued.add(var1.toLowerCase(Locale.ROOT))) {
            this.ops.addFirst(this.sellOfferOp(var1));
        }
    }

    private CraftMacro.Op sellOfferOp(String var1) {
        this.offerQueued.add(var1.toLowerCase(Locale.ROOT));
        HashMap var2 = new HashMap();
        var2.put("$TARGET_NAME", var1);
        var2.put("$ITEM", var1);
        String var3 = bazaarId(var1);
        if (var3 != null) {
            var2.put("$BAZAAR_ID", var3);
        }

        return new CraftMacro.Op("sell offer for " + var1, this.cfg().craft.sellSequence, var2, var2x -> {
            this.offerQueued.remove(var1.toLowerCase(Locale.ROOT));
            this.roundProgress = true;
            this.offersOut = true;
        }, true);
    }

    private CraftMacro.Op craftOp(String var1, String var2) {
        Map var3 = vars(var2, var1, "");
        var3.put("$TARGET_ID", var1);
        var3.put("$TARGET_NAME", var2);
        return new CraftMacro.Op("supercrafting " + var2, this.cfg().craft.craftSequence, var3, var2xx -> {
            if (this.lastGained > 0) {
                this.roundProgress = true;
                if (this.cfg().craft.sellAfterCraft || InventoryHelper.freeSlots(var2xx.player) < 3) {
                    this.offerFirst(var2);
                }
            }
        }, true);
    }

    private List<CraftMacro.Op> makeRoomOps(Minecraft var1) {
        LinkedHashSet<String> var2 = new LinkedHashSet<>();
        LinkedHashSet var3 = new LinkedHashSet();

        for (String var5 : this.craftedNames) {
            if (InventoryHelper.count(var1.player, var5) > 0) {
                var2.add(var5);
            }
        }

        Inventory var8 = var1.player.getInventory();

        for (int var9 = 9; var9 < 36; var9++) {
            ItemStack var6 = var8.getItem(var9);
            if (!var6.isEmpty()) {
                String var7 = InventoryHelper.name(var6);
                if (!var2.contains(var7) && bazaarId(var7) != null) {
                    if (this.isIngredientNow(var7)) {
                        var3.add(var7);
                    } else {
                        var2.add(var7);
                    }
                }
            }
        }

        if (var2.isEmpty()) {
            var2.addAll(var3);
        }

        var2.removeIf(var1x -> this.offerQueued.contains(var1x.toLowerCase(Locale.ROOT)));
        if (!var2.isEmpty()) {
            AltarMacro.say(var1, ChatFormatting.AQUA, "Inventory's full: sell offering " + String.join(", ", var2) + " to make room...");
        }

        ArrayList var10 = new ArrayList();

        for (String var12 : var2) {
            var10.add(this.sellOfferOp(var12));
        }

        return var10;
    }

    private boolean isIngredientNow(String var1) {
        for (String var3 : this.craftedNames) {
            String var4 = bazaarId(var3);
            RecipeService.Plan var5 = var4 == null ? null : RecipeService.cached(var4);
            if (var5 != null) {
                for (RecipeService.Ingredient var7 : var5.ingredients()) {
                    if (var7.name().equalsIgnoreCase(var1)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static CompletableFuture<RecipeService.Plan> craftsInto(String var0) {
        if (var0.startsWith("ENCHANTED_")) {
            return CompletableFuture.completedFuture(null);
        } else {
            List<String> var1 = List.of("ENCHANTED_" + var0);
            CompletableFuture var2 = CompletableFuture.completedFuture(null);

            for (String var4 : var1) {
                var2 = var2.thenCompose(
                    var2x -> var2x != null
                        ? CompletableFuture.completedFuture(var2x)
                        : RecipeService.plan(var4)
                            .handle(
                                (var1xx, var2xx) -> (RecipeService.Plan)(var2xx == null
                                        && var1xx.ingredients().size() == 1
                                        && var1xx.main().id().equalsIgnoreCase(var0)
                                    ? var1xx
                                    : null)
                            )
                );
            }

            return var2;
        }
    }

    private static Map<String, Integer> readStash(Minecraft var0) {
        LinkedHashMap<String, Integer> var1 = new LinkedHashMap<>();
        AbstractContainerScreen var2 = InventoryHelper.containerScreen(var0);
        if (var2 == null) {
            return var1;
        } else {
            for (Slot var4 : var2.getMenu().slots) {
                if (!(var4.container instanceof Inventory) && !var4.getItem().isEmpty()) {
                    ItemStack var5 = var4.getItem();
                    String var6 = BuiltInRegistries.ITEM.getKey(var5.getItem()).getPath();
                    if (!var6.contains("glass_pane") && !var6.equals("barrier") && !var6.equals("arrow")) {
                        String var7 = cleanStashName(InventoryHelper.name(var5));
                        AltarMacroClient.LOGGER
                            .info("Stash slot: '{}' x{} lore={}", new Object[]{InventoryHelper.name(var5), var5.getCount(), InventoryHelper.lore(var5)});
                        if (!var7.isEmpty() && !NAV.contains(var7.toLowerCase(Locale.ROOT))) {
                            int var8 = var5.getCount();

                            for (String var10 : InventoryHelper.lore(var5)) {
                                String var11 = var10.toLowerCase(Locale.ROOT);
                                if (var11.contains("amount") || var11.contains("stored")) {
                                    Matcher var12 = Pattern.compile("([\\d,]+)").matcher(var10);
                                    if (var12.find()) {
                                        var8 = (int)Math.min(2.147483647E9, num(var12.group(1)));
                                        break;
                                    }
                                }
                            }

                            var1.merge(var7, var8, Integer::sum);
                        }
                    }
                }
            }

            return var1;
        }
    }

    public int parkedCount() {
        return this.cfg().craft.parked.size();
    }

    public void stop(Minecraft var1, String var2) {
        Guard.clear();
        this.parkQueue.clear();
        this.roomSellQueue.clear();
        this.roomSellAttempts = 0;
        boolean var3 = this.opsMode != null;
        this.ops.clear();
        this.curOp = null;
        this.opsMode = null;
        this.opsWaiting = false;
        if (this.unparking) {
            this.unparking = false;
            this.unparkQueue.clear();
        } else if (!var3 && !this.cfg().craft.parked.isEmpty()) {
            AltarMacro.say(
                var1,
                ChatFormatting.GRAY,
                this.cfg().craft.parked.size()
                    + " item(s) still parked as sell offers: "
                    + String.join(", ", this.cfg().craft.parked)
                    + ". /hearth unpark (or the Craft tab) gets them back."
            );
        }

        this.running = false;
        this.planning = false;
        this.runner = null;
        this.action = null;
        this.cur = null;
        AltarMacro.say(var1, ChatFormatting.YELLOW, var2 + " (" + this.cycles + " orders crafted)");
    }

    private CraftMacro.Batch newBatch(CraftMacro.Job var1) {
        int var2 = var1.craftsLeftToSchedule();
        if (var2 <= 0) {
            return null;
        } else {
            int var3 = Math.max(1, this.cfg().craft.orderSize / Math.max(1, var1.plan.main().perCraft()));
            int var4 = Math.min(var3, var2);
            if (var1.budget >= 0L) {
                double var5 = 0.0;
                double var7 = 0.0;

                for (RecipeService.Ingredient var10 : var1.plan.ingredients()) {
                    PriceService.Price var11 = PriceService.get(var10.id());
                    if (var11 != null) {
                        var5 += var10.perCraft() * var11.sell();
                    }
                }

                for (CraftMacro.Batch var17 : var1.batches) {
                    for (Entry var12 : var17.ing.entrySet()) {
                        if (var12.getValue() == CraftMacro.Ing.NEED_BUY) {
                            PriceService.Price var13 = PriceService.get((String)var12.getKey());
                            if (var13 != null) {
                                var7 += amountOf(var17, var1.ingredient((String)var12.getKey())) * var13.sell();
                            }
                        }
                    }
                }

                double var16 = var1.budget - var1.spent - var7;
                int var19 = var5 <= 0.0 ? var4 : (int)Math.floor(var16 / var5);
                if (var19 < 1) {
                    var1.budgetDone = true;
                    return null;
                }

                var4 = Math.min(var4, var19);
            }

            CraftMacro.Batch var14 = new CraftMacro.Batch(var1.plan, var4);
            var1.scheduledCrafts = var1.scheduledCrafts + var14.crafts;
            var1.batches.add(var14);
            return var14;
        }
    }

    public void tick(Minecraft var1) {
        if (this.running && !this.planning && !Guard.paused()) {
            if (var1.player == null || var1.gameMode == null) {
                this.running = false;
            } else if (this.runner != null && this.action == CraftMacro.Action.STASH && this.stashTransferred) {
                this.stashTransferred = false;
                this.runner = null;
                if (var1.gui.screen() != null) {
                    var1.player.closeContainer();
                }

                this.afterAction(var1);
            } else if (this.retryWait > 0) {
                if (--this.retryWait == 0 && this.retryRunner != null) {
                    this.runner = this.retryRunner;
                    this.retryRunner = null;
                    this.runner.restart();
                }
            } else if (this.runner != null) {
                SequenceRunner.Result var2 = this.runner.tick(var1);
                if (var2 != SequenceRunner.Result.RUNNING) {
                    this.lastFail = this.runner.failReason();
                    this.lastGained = this.runner.gained();
                    SequenceRunner var3 = this.runner;
                    this.runner = null;
                    if (var2 == SequenceRunner.Result.FAILED) {
                        if (var1.gui.screen() != null) {
                            var1.player.closeContainer();
                        }

                        if (this.action == CraftMacro.Action.OP && this.curOp != null) {
                            if (!this.curOp.optional() && this.retries < 2) {
                                this.retries++;
                                this.retryRunner = var3;
                                this.retryWait = 60;
                            } else {
                                this.retries = 0;
                                if (this.curOp.label().startsWith("supercrafting ")
                                    && this.lastFail.contains("NO_SPACE")
                                    && this.roomRetried.add(this.curOp.label())) {
                                    String var7 = this.curOp.vars().get("$TARGET_NAME");
                                    List var5 = this.makeRoomOps(var1);
                                    if (this.lastGained > 0 || InventoryHelper.count(var1.player, var7) > 0) {
                                        var5.add(0, this.sellOfferOp(var7));
                                    }

                                    if (!var5.isEmpty()) {
                                        this.ops.addFirst(this.craftOp(this.curOp.vars().get("$TARGET_ID"), var7));

                                        for (int var10 = var5.size() - 1; var10 >= 0; var10--) {
                                            this.ops.addFirst((CraftMacro.Op)var5.get(var10));
                                        }

                                        this.action = null;
                                        this.curOp = null;
                                        return;
                                    }
                                }

                                String var8 = this.curOp.vars().get("$ORDER_KEY");
                                if (var8 != null) {
                                    failedOrders.put(var8, System.currentTimeMillis());
                                }

                                if (this.curOp.label().startsWith("sell offer for ")) {
                                    this.offerQueued.remove(this.curOp.label().substring("sell offer for ".length()).toLowerCase(Locale.ROOT));
                                }

                                AltarMacro.say(var1, ChatFormatting.YELLOW, "Couldn't finish " + this.curOp.label() + " (" + this.lastFail + "), skipping it.");
                                CraftMacro.Op var9 = this.curOp;
                                this.action = null;
                                this.curOp = null;
                                boolean var6 = var9.label().contains("stash");
                                if (var6 && var9.done() != null) {
                                    var9.done().accept(var1);
                                }
                            }
                        } else if (this.action == CraftMacro.Action.CRAFT && this.sweeping) {
                            this.action = null;
                            this.sweepIndex++;
                        } else if (this.action == CraftMacro.Action.RECOVER) {
                            this.action = null;
                            this.recoverCur = null;
                        } else if (this.action == CraftMacro.Action.STASH && this.cur != null && this.cur == this.recovering) {
                            this.recovering = null;
                            this.cur.stashPending = false;
                            this.cur.stageIndex = 0;
                            this.begin(CraftMacro.Action.CRAFT, this.cur, null, null, this.cfg().craft.craftSequence, "supercraft");
                        } else if (this.action == CraftMacro.Action.CLAIM_COINS) {
                            this.coinsToClaim = false;
                            this.action = null;
                        } else if (this.action == CraftMacro.Action.CRAFT && this.lastFail.contains("NO_SPACE:")) {
                            this.cur.crafted = this.cur.crafted + this.lastGained;
                            this.action = null;
                            if (!this.queueRoomSells(var1)) {
                                this.makeRoom(var1, this.cur, this.lastFail);
                            }
                        } else if (this.action == CraftMacro.Action.BUY && this.lastFail.startsWith("CANT_AFFORD")) {
                            this.cantAfford(var1, this.lastFail);
                            this.action = null;
                        } else if (this.action == CraftMacro.Action.ROOM_SELL) {
                            if (!this.roomSellQueue.isEmpty()) {
                                this.roomSellQueue.remove(0);
                            }

                            this.action = null;
                        } else {
                            int var4 = this.action == CraftMacro.Action.BUY ? 1 : 3;
                            if (this.retries < var4 && this.lastGained <= 0) {
                                this.retries++;
                                this.retryRunner = var3;
                                this.retryWait = 60;
                                AltarMacro.say(
                                    var1,
                                    ChatFormatting.YELLOW,
                                    "Craft "
                                        + this.action.name().toLowerCase(Locale.ROOT)
                                        + " hiccup ("
                                        + this.lastFail
                                        + "), trying again in 3s ("
                                        + this.retries
                                        + "/"
                                        + var4
                                        + ")..."
                                );
                            } else {
                                this.retries = 0;
                                switch (this.action) {
                                    case SCAN:
                                        this.ordersScanned = true;
                                        this.action = null;
                                        return;
                                    case SWEEP_FLIP:
                                        AltarMacro.say(
                                            var1, ChatFormatting.YELLOW, "Couldn't flip " + this.curIng.name() + " (" + this.lastFail + "), skipping it."
                                        );
                                        this.flipQueue.remove(0);
                                        this.action = null;
                                        return;
                                    case SWEEP_CANCEL:
                                        AltarMacro.say(
                                            var1,
                                            ChatFormatting.YELLOW,
                                            "Couldn't cancel the " + this.curIng.name() + " flip (" + this.lastFail + "); cancel it in /bz."
                                        );
                                        this.pendingCancel = null;
                                        this.action = null;
                                        return;
                                    default:
                                        this.stop(var1, "Craft " + this.action.name().toLowerCase(Locale.ROOT) + " failed: " + this.lastFail);
                                }
                            }
                        }
                    } else {
                        this.retries = 0;
                        this.afterAction(var1);
                    }
                }
            } else if (++this.idleTicks >= 10) {
                this.idleTicks = 0;
                this.schedule(var1);
            }
        }
    }

    private void schedule(Minecraft var1) {
        MacroConfig.CraftFlip var2 = this.cfg().craft;
        if (this.opsMode != null) {
            if (!this.opsWaiting) {
                if (this.ops.isEmpty()) {
                    String var22 = this.autoPick;
                    this.autoPick = null;
                    this.stop(var1, this.opsDone);
                    if (var22 != null) {
                        this.startAutoFlip(var1, var22);
                    }
                } else {
                    CraftMacro.Op var21 = this.ops.pollFirst();
                    this.curOp = var21;
                    this.action = CraftMacro.Action.OP;
                    this.cur = null;
                    this.runner = new SequenceRunner("craft " + var21.label(), var21.steps(), this.cfg()).var("$SELL_PRICE", this.cfg().sellPriceButton);
                    var21.vars().forEach(this.runner::var);
                }
            }
        } else if (this.unparking) {
            if (!this.ordersScanned) {
                this.begin(CraftMacro.Action.SCAN, null, null, null, SCAN_ORDERS, "scan orders");
            } else if (this.pendingCancel != null) {
                this.begin(CraftMacro.Action.SWEEP_CANCEL, null, null, this.pendingCancel, var2.cancelSequence, "cancel flip");
            } else if (!this.flipQueue.isEmpty()) {
                if (!PriceService.fresh()) {
                    PriceService.refresh(this.flipQueue.stream().map(RecipeService.Ingredient::id).toList());
                }

                this.begin(CraftMacro.Action.SWEEP_FLIP, null, null, this.flipQueue.get(0), var2.flipSequence, "flip");
            } else if (!this.flipsStashed) {
                this.flipsStashed = true;
                this.begin(CraftMacro.Action.STASH, null, null, null, var2.stashSequence, "stash");
            } else if (!this.unparkQueue.isEmpty()) {
                String var20 = this.unparkQueue.get(0);
                this.begin(CraftMacro.Action.UNPARK, null, null, new RecipeService.Ingredient("", var20, 0), var2.cancelSequence, "unpark");
            } else if (!this.unparkStashed) {
                this.begin(CraftMacro.Action.STASH, null, null, null, var2.stashSequence, "stash");
            } else {
                this.stop(var1, "Unpark done: filled orders flipped and parked offers cancelled; items are in your sacks.");
            }
        } else {
            for (CraftMacro.Job var4 : this.jobs) {
                for (CraftMacro.Batch var6 : var4.batches) {
                    for (Entry var8 : var6.ing.entrySet()) {
                        if (var8.getValue() == CraftMacro.Ing.FILLED) {
                            RecipeService.Ingredient var9 = var4.ingredient((String)var8.getKey());
                            if (this.big(var6, var9)) {
                                AltarMacro.say(
                                    var1,
                                    ChatFormatting.AQUA,
                                    var9.name() + " filled! Flipping it at +" + Math.round(var2.flipMarkup * 100.0) + "% to move it into your sack..."
                                );
                                if (!PriceService.fresh()) {
                                    PriceService.refresh(priceIds(this.cfg()));
                                }

                                this.begin(CraftMacro.Action.FLIP, var4, var6, var9, var2.flipSequence, "flip");
                            } else {
                                AltarMacro.say(var1, ChatFormatting.AQUA, var9.name() + " filled! Claiming it...");
                                this.begin(CraftMacro.Action.CLAIM, var4, var6, var9, var2.claimSequence, "claim");
                            }

                            return;
                        }
                    }
                }
            }

            if (this.recovering != null) {
                if (!this.recoverSteps.isEmpty()) {
                    this.recoverCur = this.recoverSteps.remove(0);
                    this.begin(CraftMacro.Action.RECOVER, this.recovering, null, this.recoverCur.ing(), this.recoverCur.steps(), this.recoverCur.label());
                } else {
                    this.begin(CraftMacro.Action.STASH, this.recovering, null, null, var2.stashSequence, "stash");
                }
            } else if (!this.roomSellQueue.isEmpty()) {
                this.begin(CraftMacro.Action.ROOM_SELL, null, null, this.roomSellQueue.get(0), var2.sellSequence, "sell offer");
            } else if (!this.parkQueue.isEmpty()) {
                this.begin(CraftMacro.Action.PARK, null, null, this.parkQueue.get(0), var2.parkSequence, "park");
            } else if (this.coinsToClaim) {
                this.begin(CraftMacro.Action.CLAIM_COINS, null, null, null, var2.claimCoinsSequence, "claim coins");
            } else {
                for (CraftMacro.Job var23 : this.jobs) {
                    if (var23.craftPending) {
                        if (var23.stashPending) {
                            this.begin(CraftMacro.Action.STASH, var23, null, null, var2.stashSequence, "stash");
                        } else {
                            if (this.queueRoomSells(var1)) {
                                return;
                            }

                            var23.stageIndex = 0;
                            this.begin(CraftMacro.Action.CRAFT, var23, null, null, var2.craftSequence, "supercraft");
                        }

                        return;
                    }
                }

                long var19 = var2.checkPurse ? Purse.read(var1) : -1L;

                for (CraftMacro.Job var26 : this.jobs) {
                    if (var26.budget == -2L) {
                        if (var26.ci.amountMode != 2) {
                            var26.budget = -1L;
                        } else {
                            long var27 = var19 >= 0L ? var19 : Purse.read(var1);
                            int var33 = Math.max(1, Math.min(100, var26.ci.pursePercent));
                            if (var27 > 0L) {
                                var26.budget = var27 * var33 / 100L;
                                AltarMacro.say(
                                    var1,
                                    ChatFormatting.GOLD,
                                    var26.name() + ": spending up to " + DragonCalc.coins(var26.budget) + " (" + var33 + "% of your purse)."
                                );
                            } else {
                                var26.budget = -1L;
                                AltarMacro.say(var1, ChatFormatting.YELLOW, var26.name() + ": couldn't read your purse, so there's no " + var33 + "% limit.");
                            }
                        }
                    }
                }

                double var25 = Double.MAX_VALUE;
                int var28 = this.openOrders();
                if (System.currentTimeMillis() < this.buyBlockedUntil) {
                    for (CraftMacro.Job var36 : this.jobs) {
                        if (!var36.finished) {
                            var36.waitingCoins = true;
                        }
                    }
                } else if (var28 < var2.maxOpenOrders) {
                    for (CraftMacro.Job var34 : this.jobs) {
                        if (!var34.finished) {
                            for (CraftMacro.Batch var11 : var34.batches) {
                                for (Entry var13 : var11.ing.entrySet()) {
                                    if (var13.getValue() == CraftMacro.Ing.NEED_BUY) {
                                        RecipeService.Ingredient var14 = var34.ingredient((String)var13.getKey());
                                        PriceService.Price var15 = PriceService.get(var14.id());
                                        double var16 = var15 == null ? 0.0 : amountOf(var11, var14) * var15.sell();
                                        if (var19 < 0L || !(var16 > var19)) {
                                            var34.waitingCoins = false;
                                            var34.spent += var16;
                                            this.begin(CraftMacro.Action.BUY, var34, var11, var14, var2.buySequence, "buy order");
                                            return;
                                        }

                                        var34.waitingCoins = true;
                                        var25 = Math.min(var25, var16);
                                    }
                                }
                            }
                        }
                    }

                    CraftMacro.Job var30 = null;

                    for (CraftMacro.Job var38 : this.jobs) {
                        if (!var38.finished
                            && var38.craftsLeftToSchedule() > 0
                            && !var38.batches.stream().anyMatch(var0 -> var0.ing.containsValue(CraftMacro.Ing.NEED_BUY))) {
                            long var40 = var38.batches.stream().filter(var0 -> !var0.done()).count();
                            if (var30 == null || var40 < var30.batches.stream().filter(var0 -> !var0.done()).count()) {
                                var30 = var38;
                            }
                        }
                    }

                    if (var30 != null) {
                        this.newBatch(var30);
                        this.idleTicks = 9;
                        return;
                    }
                }

                boolean var32 = false;
                boolean var37 = false;

                for (CraftMacro.Job var41 : this.jobs) {
                    if (!var41.finished) {
                        if (var41.batches.isEmpty() && var41.craftsLeftToSchedule() <= 0) {
                            var41.finished = true;
                            AltarMacro.say(var1, ChatFormatting.GREEN, var41.name() + " done: made " + String.format(Locale.ROOT, "%,d", var41.crafted) + ".");
                        } else {
                            var37 = true;
                            var32 |= var41.waitingCoins;
                        }
                    }
                }

                if (!var37) {
                    if (this.sweepIndex < this.jobs.size() && this.sweepRounds < 10) {
                        this.sweeping = true;
                        this.sweepRounds++;
                        this.startRecovery(var1, this.jobs.get(this.sweepIndex), "Queue done, checking for leftover ingredients");
                    } else {
                        this.stop(var1, "Craft queue done.");
                    }
                } else if (var28 == 0 && var32 && !this.coinsToClaim && this.offersOut && var2.claimCoins) {
                    if (++this.lowCoinChecks % 120 == 1) {
                        this.coinsToClaim = true;
                    }

                    this.waitingNote = "low on coins, waiting for sell offers to sell";
                } else if (var28 == 0 && var32 && !this.coinsToClaim) {
                    this.stop(var1, "Not enough coins: purse " + DragonCalc.coins(var19) + ", next order costs " + DragonCalc.coins(var25) + ".");
                } else {
                    this.waitingNote = "waiting for " + var28 + " order(s) to fill" + (var32 ? " (low on coins)" : "");
                }
            }
        }
    }

    private void cantAfford(Minecraft var1, String var2) {
        CraftMacro.Job var3 = this.cur;
        CraftMacro.Batch var4 = this.curBatch;
        RecipeService.Ingredient var5 = this.curIng;
        if (var1.gui.screen() != null) {
            var1.player.closeContainer();
        }

        if (var3 != null && var4 != null && var5 != null) {
            double var6 = 0.0;

            try {
                var6 = Double.parseDouble(var2.substring(var2.indexOf(58) + 1));
            } catch (Exception var16) {
            }

            PriceService.Price var8 = PriceService.get(var5.id());
            if (var6 <= 0.0 && var8 != null) {
                var6 = var8.sell() + 0.1;
            }

            var3.spent = var3.spent - (var8 == null ? 0.0 : amountOf(var4, var5) * var8.sell());
            long var9 = Purse.read(var1);
            double var11 = var6 * var5.perCraft();

            for (RecipeService.Ingredient var14 : var3.plan.ingredients()) {
                if (!var14.id().equals(var5.id()) && var4.ing.get(var14.id()) == CraftMacro.Ing.NEED_BUY) {
                    PriceService.Price var15 = PriceService.get(var14.id());
                    if (var15 != null) {
                        var11 += var15.sell() * var14.perCraft();
                    }
                }
            }

            boolean var17 = var4.ing.values().stream().allMatch(var0 -> var0 == CraftMacro.Ing.NEED_BUY);
            int var18 = var9 > 0L && var11 > 0.0 ? (int)(var9 * 0.97 / var11) : 0;
            if (var17 && var18 >= 1 && var18 < var4.crafts) {
                AltarMacro.say(
                    var1,
                    ChatFormatting.YELLOW,
                    "Can't afford "
                        + String.format(Locale.ROOT, "%,d", amountOf(var4, var5))
                        + "x "
                        + var5.name()
                        + " (purse "
                        + DragonCalc.coins(var9)
                        + "), ordering "
                        + String.format(Locale.ROOT, "%,d", var18 * var5.perCraft())
                        + " instead."
                );
                var3.scheduledCrafts = var3.scheduledCrafts - (var4.crafts - var18);
                var4.crafts = var18;
            } else {
                this.buyBlockedUntil = System.currentTimeMillis() + 60000L;
                var3.waitingCoins = true;
                AltarMacro.say(
                    var1,
                    ChatFormatting.YELLOW,
                    "Can't afford the "
                        + var5.name()
                        + " buy order"
                        + (var9 > 0L ? " (purse " + DragonCalc.coins(var9) + ")" : "")
                        + ". No new orders for a minute, waiting for coins..."
                );
            }
        }
    }

    private void begin(
        CraftMacro.Action var1, CraftMacro.Job var2, CraftMacro.Batch var3, RecipeService.Ingredient var4, List<MacroConfig.Step> var5, String var6
    ) {
        this.action = var1;
        this.cur = var2;
        this.curBatch = var3;
        this.curIng = var4;
        if (var1 == CraftMacro.Action.BUY) {
            ArrayList var7 = new ArrayList();

            for (MacroConfig.Step var9 : var5) {
                if ("clickItem".equalsIgnoreCase(var9.type) && var9.value != null && var9.value.toLowerCase(Locale.ROOT).contains("top order")) {
                    var7.add(MacroConfig.Step.of("buyPriceCapped", var9.value));
                } else {
                    var7.add(var9);
                }
            }

            var5 = var7;
        }

        this.runner = new SequenceRunner("craft " + var6, var5, this.cfg()).var("$SELL_PRICE", this.cfg().sellPriceButton);
        if (var1 == CraftMacro.Action.BUY && var2 != null && var4 != null && var2.ci.maxBuyPrice > 0.0 && var4.id().equals(var2.plan.main().id())) {
            this.runner.var("$MAX_PRICE", String.valueOf(var2.ci.maxBuyPrice));
        }

        if (var1 == CraftMacro.Action.BUY && var4 != null) {
            boolean var12 = false;

            for (CraftMacro.Job var16 : this.jobs) {
                for (CraftMacro.Batch var11 : var16.batches) {
                    if (var11.ing.get(var4.id()) == CraftMacro.Ing.ORDERED) {
                        var12 = true;
                    }
                }
            }

            if (var12) {
                this.runner.var("$MATCH_TOP", "1");
            }
        }

        if (var2 == null && var4 != null) {
            this.runner
                .var("$ITEM", var4.name())
                .var("$BAZAAR_ID", var4.id())
                .var("$AMOUNT_FMT", "")
                .var("$TARGET_NAME", var4.name())
                .var("$TARGET_ID", var4.id());
        }

        if (var2 != null) {
            RecipeService.Ingredient var13 = var4 != null ? var4 : var2.plan.main();
            RecipeService.Ingredient var15 = craftTarget(var2);
            this.runner
                .var("$ITEM", var13.name())
                .var("$AMOUNT", String.valueOf(var3 != null ? amountOf(var3, var13) : 0))
                .var("$AMOUNT_FMT", String.format(Locale.ROOT, "%,d", var3 != null ? amountOf(var3, var13) : 0))
                .var("$BAZAAR_ID", var13.id())
                .var("$TARGET_ID", var15.id())
                .var("$TARGET_NAME", var15.name());
        }
    }

    private static RecipeService.Ingredient craftTarget(CraftMacro.Job var0) {
        return var0.stageIndex < var0.plan.stages().size()
            ? var0.plan.stages().get(var0.stageIndex)
            : new RecipeService.Ingredient(var0.plan.targetId(), var0.plan.targetName(), 0);
    }

    private void batchLanded(CraftMacro.Job var1, CraftMacro.Batch var2) {
        if (var2.done()) {
            var1.craftPending = true;
            if (var2.flipped) {
                var1.stashPending = true;
            }
        }
    }

    private void afterAction(Minecraft var1) {
        MacroConfig.CraftFlip var2 = this.cfg().craft;
        CraftMacro.Job var3 = this.cur;
        CraftMacro.Batch var4 = this.curBatch;
        CraftMacro.Action var5 = this.action;
        this.action = null;
        switch (var5) {
            case BUY:
                var4.ing.put(this.curIng.id(), CraftMacro.Ing.ORDERED);
                Map<String, Long> var8 = this.cfg().craft.orderTimes;
                if (var8 == null) {
                    this.cfg().craft.orderTimes = var8 = new LinkedHashMap<>();
                }

                var8.values().removeIf(var0 -> System.currentTimeMillis() - var0 > 259200000L);
                var8.put(orderKey(this.curIng.name(), String.format(Locale.ROOT, "%,d", amountOf(var4, this.curIng))), System.currentTimeMillis());
                this.cfg().save();
                AltarMacro.say(
                    var1,
                    ChatFormatting.AQUA,
                    "Buy order placed: "
                        + String.format(Locale.ROOT, "%,d", amountOf(var4, this.curIng))
                        + "x "
                        + this.curIng.name()
                        + " (for "
                        + var3.name()
                        + ", "
                        + this.openOrders()
                        + " open)"
                );
                break;
            case FLIP:
                AltarMacro.say(var1, ChatFormatting.AQUA, "Flipped. Cancelling it so the " + this.curIng.name() + " goes to your sack...");
                this.begin(CraftMacro.Action.CANCEL, var3, var4, this.curIng, var2.cancelSequence, "cancel");
                break;
            case CANCEL:
                var4.ing.put(this.curIng.id(), CraftMacro.Ing.DONE);
                var4.flipped = true;
                this.batchLanded(var3, var4);
                break;
            case CLAIM:
                var4.ing.put(this.curIng.id(), CraftMacro.Ing.DONE);
                this.batchLanded(var3, var4);
                break;
            case STASH:
                if (var3 == null) {
                    if (this.unparkQueue.isEmpty()) {
                        this.unparkStashed = true;
                    }

                    return;
                }

                if (var3 == this.recovering) {
                    this.recovering = null;
                }

                var3.stashPending = false;
                var3.stageIndex = 0;
                if (this.queueRoomSells(var1)) {
                    return;
                }

                this.begin(CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                break;
            case CRAFT:
                if (var3.stageIndex < var3.plan.stages().size()) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Made " + craftTarget(var3).name() + ", next stage...");
                    var3.stageIndex++;
                    this.begin(CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                    return;
                }

                var3.crafted = var3.crafted + this.lastGained;
                MacroConfig.ItemStat var10000 = this.cfg().stats.item(var3.plan.targetId(), var3.name());
                var10000.crafted = var10000.crafted + this.lastGained;
                this.cfg().save();
                boolean var7 = InventoryHelper.count(var1.player, var3.name()) > 0;
                var3.craftEndedFull = InventoryHelper.freeSlots(var1.player) < 2;
                if (var2.sellAfterCraft && var7) {
                    AltarMacro.say(
                        var1,
                        ChatFormatting.AQUA,
                        (var3.craftEndedFull ? "Inventory full, " : "Crafted, ") + "putting up a sell offer for " + var3.name() + "..."
                    );
                    this.begin(CraftMacro.Action.SELL, var3, null, null, var2.sellSequence, "sell offer");
                    return;
                }

                if (var3.craftEndedFull) {
                    this.stop(var1, "Inventory full (turn on Sell offer crafted items to keep going).");
                    return;
                }

                this.craftedBatches(var1, var3);
                break;
            case SELL:
                this.offersOut = true;
                if (var3.craftEndedFull) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Sold off, crafting the rest of " + var3.name() + "...");
                    var3.stageIndex = var3.plan.stages().size();
                    this.begin(CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                    return;
                }

                this.craftedBatches(var1, var3);
                break;
            case CLAIM_COINS:
                this.coinsToClaim = false;
                break;
            case PARK:
                this.parkQueue.remove(0);
                if (!this.cfg().craft.parked.contains(this.curIng.name())) {
                    this.cfg().craft.parked.add(this.curIng.name());
                }

                this.cfg().save();
                if (this.parkQueue.isEmpty()) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Space made. Supercrafting again...");
                }
                break;
            case UNPARK:
                this.unparkQueue.remove(0);
                this.cfg().craft.parked.remove(this.curIng.name());
                this.cfg().save();
                break;
            case RECOVER:
                if (this.recoverCur != null && this.recoverCur.unpark()) {
                    this.cfg().craft.parked.remove(this.recoverCur.ing().name());
                    this.cfg().save();
                }

                this.recoverCur = null;
                break;
            case SCAN:
                this.ordersScanned = true;
                this.scanFilledOrders(var1);
                if (var1.gui.screen() != null) {
                    var1.player.closeContainer();
                }
                break;
            case SWEEP_FLIP:
                this.pendingCancel = this.flipQueue.remove(0);
                AltarMacro.say(var1, ChatFormatting.AQUA, "Flipped " + this.pendingCancel.name() + ", cancelling it so it goes to your sack...");
                break;
            case SWEEP_CANCEL:
                this.pendingCancel = null;
                break;
            case OP:
                CraftMacro.Op var6 = this.curOp;
                this.curOp = null;
                if (var6 != null && var6.done() != null) {
                    var6.done().accept(var1);
                }
                break;
            case ROOM_SELL:
                this.offersOut = true;
                if (!this.roomSellQueue.isEmpty()) {
                    this.roomSellQueue.remove(0);
                }
        }
    }

    private void craftedBatches(Minecraft var1, CraftMacro.Job var2) {
        if (this.sweeping) {
            if (this.lastGained <= 0) {
                this.sweepIndex++;
            } else {
                AltarMacro.say(
                    var1, ChatFormatting.AQUA, "Made " + String.format(Locale.ROOT, "%,d", this.lastGained) + " more " + var2.name() + " from leftovers."
                );
            }

            var2.craftPending = false;
        } else if (this.lastGained <= 0 && var2.batches.stream().anyMatch(CraftMacro.Batch::done) && this.recoverRounds < 3) {
            this.recoverRounds++;
            this.startRecovery(var1, var2, "Supercraft made nothing for " + var2.name() + ", fetching the ingredients (try " + this.recoverRounds + "/3)");
        } else {
            if (this.lastGained > 0) {
                this.recoverRounds = 0;
            }

            if (this.lastGained <= 0 && var2.batches.stream().anyMatch(CraftMacro.Batch::done) && var2.crafted == 0) {
                String var5 = this.lastFail.contains("missing ingredients")
                    ? this.lastFail.substring(this.lastFail.indexOf("missing ingredients"))
                    : "the ingredients didn't arrive";
                this.stop(
                    var1,
                    "Supercraft made nothing for "
                        + var2.name()
                        + " ("
                        + var5
                        + "). "
                        + (
                            this.cfg().craft.parked.isEmpty()
                                ? "Check /bz Manage Orders and your sacks, then start again."
                                : "Some items are parked: /hearth unpark first, then start again."
                        )
                );
            } else {
                int var3 = 0;
                Iterator var4 = var2.batches.iterator();

                while (var4.hasNext()) {
                    if (((CraftMacro.Batch)var4.next()).done()) {
                        var4.remove();
                        var3++;
                    }
                }

                this.cycles += var3;
                var2.craftPending = false;
                AltarMacro.say(
                    var1,
                    ChatFormatting.AQUA,
                    var2.name()
                        + ": "
                        + String.format(Locale.ROOT, "%,d", var2.crafted)
                        + (var2.ci.goal() > 0 ? "/" + String.format(Locale.ROOT, "%,d", var2.ci.goal()) : "")
                        + " made."
                );
            }
        }
    }

    private void scanFilledOrders(Minecraft var1) {
        AbstractContainerScreen var2 = InventoryHelper.containerScreen(var1);
        if (var2 != null) {
            LinkedHashSet<String> var3 = new LinkedHashSet<>();

            for (Slot var5 : var2.getMenu().slots) {
                if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty()) {
                    String var6 = InventoryHelper.name(var5.getItem());
                    if (var6.startsWith("BUY ")) {
                        boolean var7 = false;

                        for (String var9 : InventoryHelper.lore(var5.getItem())) {
                            if (var9.contains("100%")) {
                                var7 = true;
                            }
                        }

                        if (var7) {
                            var3.add(var6.substring(4).trim());
                        }
                    }
                }
            }

            for (String var11 : var3) {
                String var12 = null;

                for (BazaarCatalog.Product var14 : BazaarCatalog.products()) {
                    if (var14.name().equalsIgnoreCase(var11)) {
                        var12 = var14.id();
                        break;
                    }
                }

                if (var12 == null) {
                    var12 = var11.toUpperCase(Locale.ROOT).replace(' ', '_');
                }

                this.flipQueue.add(new RecipeService.Ingredient(var12, var11, 0));
            }

            if (this.flipQueue.isEmpty()) {
                AltarMacro.say(var1, ChatFormatting.GRAY, "No filled buy orders to flip.");
            } else {
                AltarMacro.say(
                    var1, ChatFormatting.AQUA, "Flipping " + this.flipQueue.size() + " filled order(s) into your sacks: " + String.join(", ", var3) + "."
                );
                PriceService.refresh(this.flipQueue.stream().map(RecipeService.Ingredient::id).toList());
            }
        }
    }

    private void startRecovery(Minecraft var1, CraftMacro.Job var2, String var3) {
        MacroConfig.CraftFlip var4 = this.cfg().craft;
        this.recoverSteps.clear();
        this.recovering = var2;

        for (RecipeService.Ingredient var6 : var2.plan.ingredients()) {
            this.recoverSteps.add(new CraftMacro.RecoverStep(var6, var4.claimSequence, "claim leftovers", false));
        }

        boolean var10 = this.sweeping ? this.sweepRounds > 1 : this.recoverRounds > 1;
        if (var10) {
            for (RecipeService.Ingredient var7 : var2.plan.ingredients()) {
                for (String var9 : new ArrayList<>(var4.parked)) {
                    if (var9.equalsIgnoreCase(var7.name())) {
                        this.recoverSteps
                            .add(new CraftMacro.RecoverStep(new RecipeService.Ingredient(var7.id(), var9, 0), var4.cancelSequence, "unpark", true));
                    }
                }
            }
        }

        AltarMacro.say(var1, ChatFormatting.GOLD, var3 + "...");
        this.idleTicks = 9;
    }

    private static double num(String var0) {
        return Double.parseDouble(var0.replace(",", ""));
    }

    public void onChat(Minecraft var1, Component var2) {
        if (this.running) {
            if (this.action != CraftMacro.Action.STASH) {
                this.stashTransferred = false;
            }

            String var3 = ChatFormatting.stripFormatting(var2.getString());
            if (var3 != null) {
                String var4 = var3.toLowerCase(Locale.ROOT);
                if (!var3.startsWith("[Hearth]")) {
                    if (var4.contains("inventory is full")) {
                        this.invFullSeen = true;
                    }

                    if (var4.contains("space required to claim")) {
                        this.noSpaceToClaim = true;
                    }

                    if (!var4.contains("recipe") || !var4.contains("haven't unlocked") && !var4.contains("have not unlocked") && !var4.contains("locked")) {
                        if (var4.contains("stash") && (var4.contains("empty") || var4.contains("don't have any") || var4.contains("nothing"))) {
                            this.stashEmpty = true;
                        }
                    } else {
                        this.recipeLockedSeen = true;
                    }

                    if (var4.contains("transferred") && var4.contains("sack")) {
                        this.roundProgress = true;
                    }

                    if (var3.contains("transferred your items from this stash to your sacks")) {
                        if (this.action == CraftMacro.Action.STASH) {
                            this.stashTransferred = true;
                        }
                    } else {
                        Matcher var5 = SETUP.matcher(var3);
                        if (var5.find()) {
                            String var15 = var5.group(2).trim();
                            CraftMacro.Job var17 = this.action == CraftMacro.Action.BUY && this.cur != null ? this.cur : null;
                            if (var17 == null) {
                                for (CraftMacro.Job var21 : this.jobs) {
                                    for (RecipeService.Ingredient var24 : var21.plan.ingredients()) {
                                        if (var24.name().equalsIgnoreCase(var15)) {
                                            var17 = var21;
                                        }
                                    }

                                    if (var17 != null) {
                                        break;
                                    }
                                }
                            }

                            if (var17 != null) {
                                MacroConfig.ItemStat var10000 = this.cfg().stats.item(var17.plan.targetId(), var17.name());
                                var10000.spent = var10000.spent + num(var5.group(3));
                                this.cfg().save();
                            }
                        } else {
                            Matcher var6 = SOLD.matcher(var3);
                            if (var6.find()) {
                                String var16 = var6.group(3).trim();

                                for (CraftMacro.Job var20 : this.jobs) {
                                    if (var20.name().equalsIgnoreCase(var16)) {
                                        MacroConfig.ItemStat var22 = this.cfg().stats.item(var20.plan.targetId(), var20.name());
                                        var22.earned = var22.earned + num(var6.group(1));
                                        var22.sold = var22.sold + (long)num(var6.group(2));
                                        this.cfg().save();
                                        break;
                                    }
                                }
                            } else {
                                Matcher var7 = BUY_FILLED.matcher(var3);
                                if (!var7.find()) {
                                    if (this.cfg().craft.claimCoins && SELL_FILLED.matcher(var3).find()) {
                                        this.coinsToClaim = true;
                                    }
                                } else {
                                    String var8 = var7.group(2).trim();

                                    for (CraftMacro.Job var10 : this.jobs) {
                                        for (CraftMacro.Batch var12 : var10.batches) {
                                            for (Entry var14 : var12.ing.entrySet()) {
                                                if (var14.getValue() == CraftMacro.Ing.ORDERED
                                                    && var10.ingredient((String)var14.getKey()).name().equalsIgnoreCase(var8)) {
                                                    var14.setValue(CraftMacro.Ing.FILLED);
                                                    return;
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static enum Action {
        BUY,
        FLIP,
        CANCEL,
        CLAIM,
        STASH,
        CRAFT,
        SELL,
        CLAIM_COINS,
        PARK,
        UNPARK,
        RECOVER,
        SCAN,
        SWEEP_FLIP,
        SWEEP_CANCEL,
        OP,
        ROOM_SELL;
    }

    private static final class Batch {
        int crafts;
        final Map<String, CraftMacro.Ing> ing = new LinkedHashMap<>();
        boolean flipped;

        Batch(RecipeService.Plan var1, int var2) {
            this.crafts = var2;

            for (RecipeService.Ingredient var4 : var1.ingredients()) {
                this.ing.put(var4.id(), CraftMacro.Ing.NEED_BUY);
            }
        }

        boolean done() {
            return this.ing.values().stream().allMatch(var0 -> var0 == CraftMacro.Ing.DONE);
        }

        long open() {
            return this.ing.values().stream().filter(var0 -> var0 == CraftMacro.Ing.ORDERED || var0 == CraftMacro.Ing.FILLED).count();
        }
    }

    private static enum Ing {
        NEED_BUY,
        ORDERED,
        FILLED,
        DONE;
    }

    private static final class Job {
        final MacroConfig.CraftItem ci;
        final RecipeService.Plan plan;
        final List<CraftMacro.Batch> batches = new ArrayList<>();
        int scheduledCrafts;
        int crafted;
        boolean stashPending;
        boolean craftPending;
        boolean waitingCoins;
        boolean finished;
        boolean craftEndedFull;
        long budget = -2L;
        double spent;
        boolean budgetDone;
        int stageIndex;

        Job(MacroConfig.CraftItem var1, RecipeService.Plan var2) {
            this.ci = var1;
            this.plan = var2;
        }

        RecipeService.Ingredient ingredient(String var1) {
            for (RecipeService.Ingredient var3 : this.plan.ingredients()) {
                if (var3.id().equals(var1)) {
                    return var3;
                }
            }

            return this.plan.main();
        }

        String name() {
            return this.plan.targetName();
        }

        int craftsLeftToSchedule() {
            if (this.budgetDone) {
                return 0;
            } else if (this.ci.goal() <= 0) {
                return Integer.MAX_VALUE;
            } else {
                int var1 = (this.ci.goal() + this.plan.outputCount() - 1) / Math.max(1, this.plan.outputCount());
                return Math.max(0, var1 - this.scheduledCrafts);
            }
        }
    }

    private record Op(String label, List<MacroConfig.Step> steps, Map<String, String> vars, Consumer<Minecraft> done, boolean optional) {
    }

    private record Order(boolean buy, String item, String id, String amountFmt, boolean filled) {
    }

    private record RecoverStep(RecipeService.Ingredient ing, List<MacroConfig.Step> steps, String label, boolean unpark) {
    }
}
