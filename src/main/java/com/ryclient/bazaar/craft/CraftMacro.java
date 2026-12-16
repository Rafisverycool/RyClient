package com.ryclient.bazaar.craft;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.core.Guard;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.core.inventory.SequenceRunner;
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
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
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

/** Craft macro: state, start/stop, tick and chat. The planning, orders, stash and steps are in their own files. */
public class CraftMacro {
    static final Pattern BUY_FILLED = Pattern.compile("Buy Order for ([\\d,]+)x (.+?) was filled");
    static final Pattern SELL_FILLED = Pattern.compile("Sell Offer for ([\\d,]+)x (.+?) was filled");
    final AltarMacro altar;
    boolean running = false;
    boolean planning = false;
    final List<CraftMacro.Job> jobs = new ArrayList<>();
    CraftMacro.Job cur;
    CraftMacro.Batch curBatch;
    RecipeService.Ingredient curIng;
    CraftMacro.Action action;
    SequenceRunner runner;
    boolean coinsToClaim = false;
    int idleTicks = 0;
    int cycles = 0;
    int lastGained = 0;
    String lastFail = "";
    SequenceRunner retryRunner;
    int retryWait = 0;
    int retries = 0;
    boolean offersOut = false;
    int lowCoinChecks = 0;
    final List<CraftMacro.RecoverStep> recoverSteps = new ArrayList<>();
    CraftMacro.Job recovering;
    CraftMacro.RecoverStep recoverCur;
    int recoverRounds = 0;
    boolean sweeping = false;
    int sweepIndex = 0;
    int sweepRounds = 0;
    static final int MAX_RECOVER_ROUNDS = 3;
    static final int MAX_SWEEP_ROUNDS = 10;
    String waitingNote = "starting...";
    final List<RecipeService.Ingredient> parkQueue = new ArrayList<>();
    final List<String> unparkQueue = new ArrayList<>();
    boolean unparking = false;
    boolean unparkStashed = false;
    boolean ordersScanned = false;
    /** A Manage Orders check while waiting, in case a "was filled" chat message was missed. */
    boolean fillPoll = false;
    long nextFillCheck = 0L;
    boolean flipsStashed = false;
    final List<RecipeService.Ingredient> flipQueue = new ArrayList<>();
    RecipeService.Ingredient pendingCancel;
    static final List<MacroConfig.Step> SCAN_ORDERS = List.of(
        MacroConfig.Step.of("command", "bz"),
        MacroConfig.Step.of("waitScreen", "Bazaar ➜"),
        MacroConfig.Step.of("clickItem", "Manage Orders"),
        MacroConfig.Step.of("waitScreen", "Your Bazaar Orders"),
        MacroConfig.Step.of("wait", "10")
    );
    boolean stashTransferred = false;
    final List<RecipeService.Ingredient> roomSellQueue = new ArrayList<>();
    int roomSellAttempts = 0;
    final ArrayDeque<CraftMacro.Op> ops = new ArrayDeque<>();
    CraftMacro.Op curOp;
    String opsMode;
    String opsDone = "";
    boolean opsWaiting = false;
    static final Pattern ORDER_AMOUNT = Pattern.compile("([\\d,]+)x");
    int stashRounds = 0;
    boolean roundProgress = false;
    boolean stashEmpty = false;
    boolean invFullSeen = false;
    static final boolean PICKUP_STASH = false;
    final Set<String> offerQueued = new HashSet<>();
    static final int MAX_STASH_ROUNDS = 40;
    String[] invBeforePickup = new String[0];
    String autoPick;
    boolean recipeLockedSeen = false;
    static final Pattern COLLECTION_TIER = Pattern.compile("^(.+?)\\s+([IVXLC]+)$");
    static final long ORDER_MIN_AGE = 1800000L;
    static final Map<String, Long> failedOrders = new ConcurrentHashMap<>();
    boolean noSpaceToClaim = false;
    final Set<String> craftedNames = new LinkedHashSet<>();
    final Set<String> pickedBazaar = new LinkedHashSet<>();
    final Set<String> roomRetried = new HashSet<>();
    static final Set<String> NAV = Set.of(
        "close", "go back", "next page", "previous page", "pick up all", "sack", "insert into sacks", "stash", "material stash", "item stash"
    );
    long buyBlockedUntil = 0L;
    static final Pattern SETUP = Pattern.compile("Buy Order Setup! ([\\d,]+)x (.+?) for ([\\d,.]+) coins");
    static final Pattern SOLD = Pattern.compile("Claimed ([\\d,.]+) coins from selling ([\\d,]+)x (.+?) at");

    public CraftMacro(AltarMacro var1) {
        this.altar = var1;
    }

    MacroConfig cfg() {
        return this.altar.config();
    }

    public boolean running() {
        return this.running;
    }

    public int cycles() {
        return this.cycles;
    }

    public static double estimate(RecipeService.Plan var0, int var1) {
        if (var0 == null) {
            return Double.NaN;
        } else {
            PriceService.Price var2 = PriceService.get(var0.targetId());
            if (var2 == null) {
                return Double.NaN;
            } else {
                double var3 = (double)CraftOrders.crafts(var0, var1) * var0.outputCount() * var2.buy();
                double var5 = 0.0;

                for (RecipeService.Ingredient var8 : var0.ingredients()) {
                    PriceService.Price var9 = PriceService.get(var8.id());
                    if (var9 == null) {
                        return Double.NaN;
                    }

                    var5 += CraftOrders.amountOf(var0, var1, var8) * var9.sell();
                }

                return var3 - var5;
            }
        }
    }

    public String estimate() {
        double var1 = 0.0;
        boolean var3 = false;

        for (MacroConfig.CraftItem var5 : this.cfg().craft.items) {
            RecipeService.Plan var6 = var5.fromRaw ? RecipeService.cachedRaw(var5.target) : RecipeService.cached(var5.target);
            if (var6 != null) {
                double var7 = estimate(var6, CraftOrders.cycleCrafts(var6, var5, this.cfg().craft.orderSize, 0) * var6.main().perCraft());
                if (!Double.isNaN(var7)) {
                    var1 += var7;
                    var3 = true;
                }
            }
        }

        return var3 ? DragonCalc.signed(var1) + " per order" : null;
    }

    boolean big(CraftMacro.Batch var1, RecipeService.Ingredient var2) {
        return CraftOrders.amountOf(var1, var2) >= this.cfg().craft.flipThreshold;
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
                case BUY -> "Craft: buy order " + String.format(Locale.ROOT, "%,d", CraftOrders.amountOf(this.curBatch, this.curIng)) + "x " + var1;
                case FLIP -> "Craft: flipping " + var1;
                case CANCEL -> "Craft: cancelling flip of " + var1;
                case CLAIM -> "Craft: claiming " + var1;
                case STASH -> "Craft: stash -> sacks";
                case CRAFT -> "Craft: supercrafting " + CraftSteps.craftTarget(this.cur).name();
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
                this.nextFillCheck = 0L;
                this.fillPoll = false;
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
                                                CraftMacro.Batch var11 = CraftPlanner.newBatch(this, var10);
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
                                                                + CraftOrders.orders(var9, var7, var5)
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
                                        PriceService.refresh(CraftOrders.priceIds(this.cfg())).thenRun(() -> var1.execute(() -> {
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
                    + ". /ryclient unpark (or the Craft tab) gets them back."
            );
        }

        this.running = false;
        this.planning = false;
        this.runner = null;
        this.action = null;
        this.cur = null;
        AltarMacro.say(var1, ChatFormatting.YELLOW, var2 + " (" + this.cycles + " orders crafted)");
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

                CraftPlanner.afterAction(this, var1);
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
                                    List var5 = CraftStash.makeRoomOps(this, var1);
                                    if (this.lastGained > 0 || InventoryHelper.count(var1.player, var7) > 0) {
                                        var5.add(0, CraftSteps.sellOfferOp(this, var7));
                                    }

                                    if (!var5.isEmpty()) {
                                        this.ops.addFirst(CraftSteps.craftOp(this, this.curOp.vars().get("$TARGET_ID"), var7));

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
                            CraftPlanner.begin(this, CraftMacro.Action.CRAFT, this.cur, null, null, this.cfg().craft.craftSequence, "supercraft");
                        } else if (this.action == CraftMacro.Action.CLAIM_COINS) {
                            this.coinsToClaim = false;
                            this.action = null;
                        } else if (this.action == CraftMacro.Action.CRAFT && this.lastFail.contains("NO_SPACE:")) {
                            this.cur.crafted = this.cur.crafted + this.lastGained;
                            this.action = null;
                            if (!CraftStash.queueRoomSells(this, var1)) {
                                CraftStash.makeRoom(this, var1, this.cur, this.lastFail);
                            }
                        } else if (this.action == CraftMacro.Action.BUY && this.lastFail.startsWith("CANT_AFFORD")) {
                            CraftPlanner.cantAfford(this, var1, this.lastFail);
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
                                        if (this.fillPoll) {
                                            this.fillPoll = false;
                                        } else {
                                            this.ordersScanned = true;
                                        }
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
                        CraftPlanner.afterAction(this, var1);
                    }
                }
            } else if (++this.idleTicks >= 10) {
                this.idleTicks = 0;
                CraftPlanner.schedule(this, var1);
            }
        }
    }

    static double num(String var0) {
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
                if (!var3.startsWith("[RyClient]")) {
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

    static enum Action {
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

    static final class Batch {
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

    static enum Ing {
        NEED_BUY,
        ORDERED,
        FILLED,
        DONE;
    }

    static final class Job {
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

    record Op(String label, List<MacroConfig.Step> steps, Map<String, String> vars, Consumer<Minecraft> done, boolean optional) {
    }

    record Order(boolean buy, String item, String id, String amountFmt, boolean filled) {
    }

    record RecoverStep(RecipeService.Ingredient ing, List<MacroConfig.Step> steps, String label, boolean unpark) {
    }

    // ---- moved out; kept here so other files can still call them ----
    public void unpark(Minecraft var1) {
        CraftStash.unpark(this, var1);
    }

    public void unpark(Minecraft var1, int var2) {
        CraftStash.unpark(this, var1, var2);
    }

    public void emptyStash(Minecraft var1) {
        CraftStash.emptyStash(this, var1);
    }

    public int parkedCount() {
        return CraftStash.parkedCount(this);
    }

    public void autoFlip(Minecraft var1) {
        AutoFlip.autoFlip(this, var1);
    }
}
