package com.ryclient.bazaar.craft;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro.*;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.core.inventory.Purse;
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

/** Plans each batch: what to buy, craft and sell next, and recovery after a failure. */
public final class CraftPlanner {
    private CraftPlanner() {
    }

    static CraftMacro.Batch newBatch(CraftMacro s, CraftMacro.Job var1) {
        int var2 = var1.craftsLeftToSchedule();
        if (var2 <= 0) {
            return null;
        } else {
            int var3 = Math.max(1, s.cfg().craft.orderSize / Math.max(1, var1.plan.main().perCraft()));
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
                                var7 += CraftOrders.amountOf(var17, var1.ingredient((String)var12.getKey())) * var13.sell();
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

    static void schedule(CraftMacro s, Minecraft var1) {
        MacroConfig.CraftFlip var2 = s.cfg().craft;
        if (s.opsMode != null) {
            if (!s.opsWaiting) {
                if (s.ops.isEmpty()) {
                    String var22 = s.autoPick;
                    s.autoPick = null;
                    s.stop(var1, s.opsDone);
                    if (var22 != null) {
                        AutoFlip.startAutoFlip(s, var1, var22);
                    }
                } else {
                    CraftMacro.Op var21 = s.ops.pollFirst();
                    s.curOp = var21;
                    s.action = CraftMacro.Action.OP;
                    s.cur = null;
                    s.runner = new SequenceRunner("craft " + var21.label(), var21.steps(), s.cfg()).var("$SELL_PRICE", s.cfg().sellPriceButton);
                    var21.vars().forEach(s.runner::var);
                }
            }
        } else if (s.unparking) {
            if (!s.ordersScanned) {
                begin(s, CraftMacro.Action.SCAN, null, null, null, CraftMacro.SCAN_ORDERS, "scan orders");
            } else if (s.pendingCancel != null) {
                begin(s, CraftMacro.Action.SWEEP_CANCEL, null, null, s.pendingCancel, var2.cancelSequence, "cancel flip");
            } else if (!s.flipQueue.isEmpty()) {
                if (!PriceService.fresh()) {
                    PriceService.refresh(s.flipQueue.stream().map(RecipeService.Ingredient::id).toList());
                }

                begin(s, CraftMacro.Action.SWEEP_FLIP, null, null, s.flipQueue.get(0), var2.flipSequence, "flip");
            } else if (!s.flipsStashed) {
                s.flipsStashed = true;
                begin(s, CraftMacro.Action.STASH, null, null, null, var2.stashSequence, "stash");
            } else if (!s.unparkQueue.isEmpty()) {
                String var20 = s.unparkQueue.get(0);
                begin(s, CraftMacro.Action.UNPARK, null, null, new RecipeService.Ingredient("", var20, 0), var2.cancelSequence, "unpark");
            } else if (!s.unparkStashed) {
                begin(s, CraftMacro.Action.STASH, null, null, null, var2.stashSequence, "stash");
            } else {
                s.stop(var1, "Unpark done: filled orders flipped and parked offers cancelled; items are in your sacks.");
            }
        } else {
            for (CraftMacro.Job var4 : s.jobs) {
                for (CraftMacro.Batch var6 : var4.batches) {
                    for (Entry var8 : var6.ing.entrySet()) {
                        if (var8.getValue() == CraftMacro.Ing.FILLED) {
                            RecipeService.Ingredient var9 = var4.ingredient((String)var8.getKey());
                            if (s.big(var6, var9)) {
                                AltarMacro.say(
                                    var1,
                                    ChatFormatting.AQUA,
                                    var9.name() + " filled! Flipping it at +" + Math.round(var2.flipMarkup * 100.0) + "% to move it into your sack..."
                                );
                                if (!PriceService.fresh()) {
                                    PriceService.refresh(CraftOrders.priceIds(s.cfg()));
                                }

                                begin(s, CraftMacro.Action.FLIP, var4, var6, var9, var2.flipSequence, "flip");
                            } else {
                                AltarMacro.say(var1, ChatFormatting.AQUA, var9.name() + " filled! Claiming it...");
                                begin(s, CraftMacro.Action.CLAIM, var4, var6, var9, var2.claimSequence, "claim");
                            }

                            return;
                        }
                    }
                }
            }

            if (s.recovering != null) {
                if (!s.recoverSteps.isEmpty()) {
                    s.recoverCur = s.recoverSteps.remove(0);
                    begin(s, CraftMacro.Action.RECOVER, s.recovering, null, s.recoverCur.ing(), s.recoverCur.steps(), s.recoverCur.label());
                } else {
                    begin(s, CraftMacro.Action.STASH, s.recovering, null, null, var2.stashSequence, "stash");
                }
            } else if (!s.roomSellQueue.isEmpty()) {
                begin(s, CraftMacro.Action.ROOM_SELL, null, null, s.roomSellQueue.get(0), var2.sellSequence, "sell offer");
            } else if (!s.parkQueue.isEmpty()) {
                begin(s, CraftMacro.Action.PARK, null, null, s.parkQueue.get(0), var2.parkSequence, "park");
            } else if (s.coinsToClaim) {
                begin(s, CraftMacro.Action.CLAIM_COINS, null, null, null, var2.claimCoinsSequence, "claim coins");
            } else {
                for (CraftMacro.Job var23 : s.jobs) {
                    if (var23.craftPending) {
                        if (var23.stashPending) {
                            begin(s, CraftMacro.Action.STASH, var23, null, null, var2.stashSequence, "stash");
                        } else {
                            if (CraftStash.queueRoomSells(s, var1)) {
                                return;
                            }

                            var23.stageIndex = 0;
                            begin(s, CraftMacro.Action.CRAFT, var23, null, null, var2.craftSequence, "supercraft");
                        }

                        return;
                    }
                }

                long var19 = var2.checkPurse ? Purse.read(var1) : -1L;

                for (CraftMacro.Job var26 : s.jobs) {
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
                int var28 = CraftOrders.openOrders(s);
                if (System.currentTimeMillis() < s.buyBlockedUntil) {
                    for (CraftMacro.Job var36 : s.jobs) {
                        if (!var36.finished) {
                            var36.waitingCoins = true;
                        }
                    }
                } else if (var28 < var2.maxOpenOrders) {
                    for (CraftMacro.Job var34 : s.jobs) {
                        if (!var34.finished) {
                            for (CraftMacro.Batch var11 : var34.batches) {
                                for (Entry var13 : var11.ing.entrySet()) {
                                    if (var13.getValue() == CraftMacro.Ing.NEED_BUY) {
                                        RecipeService.Ingredient var14 = var34.ingredient((String)var13.getKey());
                                        PriceService.Price var15 = PriceService.get(var14.id());
                                        double var16 = var15 == null ? 0.0 : CraftOrders.amountOf(var11, var14) * var15.sell();
                                        if (var19 < 0L || !(var16 > var19)) {
                                            var34.waitingCoins = false;
                                            var34.spent += var16;
                                            begin(s, CraftMacro.Action.BUY, var34, var11, var14, var2.buySequence, "buy order");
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

                    for (CraftMacro.Job var38 : s.jobs) {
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
                        newBatch(s, var30);
                        s.idleTicks = 9;
                        return;
                    }
                }

                boolean var32 = false;
                boolean var37 = false;

                for (CraftMacro.Job var41 : s.jobs) {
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
                    if (s.sweepIndex < s.jobs.size() && s.sweepRounds < 10) {
                        s.sweeping = true;
                        s.sweepRounds++;
                        startRecovery(s, var1, s.jobs.get(s.sweepIndex), "Queue done, checking for leftover ingredients");
                    } else {
                        s.stop(var1, "Craft queue done.");
                    }
                } else if (var28 == 0 && var32 && !s.coinsToClaim && s.offersOut && var2.claimCoins) {
                    if (++s.lowCoinChecks % 120 == 1) {
                        s.coinsToClaim = true;
                    }

                    s.waitingNote = "low on coins, waiting for sell offers to sell";
                } else if (var28 == 0 && var32 && !s.coinsToClaim) {
                    s.stop(var1, "Not enough coins: purse " + DragonCalc.coins(var19) + ", next order costs " + DragonCalc.coins(var25) + ".");
                } else {
                    if (var28 > 0 && pollFills(s)) {
                        return;
                    }
                    s.waitingNote = "waiting for " + var28 + " order(s) to fill" + (var32 ? " (low on coins)" : "")
                        + (s.nextFillCheck > 0L ? ", checking in " + Math.max(0L, (s.nextFillCheck - System.currentTimeMillis()) / 1000L) + "s" : "");
                }
            }
        }
    }

    /** Every fillCheckSeconds while orders are open, opens Manage Orders to see which ones filled. */
    static boolean pollFills(CraftMacro s) {
        int every = s.cfg().craft.fillCheckSeconds;
        long now = System.currentTimeMillis();
        if (every <= 0) {
            return false;
        }
        if (s.nextFillCheck == 0L) {
            s.nextFillCheck = now + every * 1000L;
            return false;
        }
        if (now < s.nextFillCheck) {
            return false;
        }
        s.nextFillCheck = now + every * 1000L;
        s.fillPoll = true;
        begin(s, CraftMacro.Action.SCAN, null, null, null, CraftMacro.SCAN_ORDERS, "check orders");
        return true;
    }

    /** Marks ingredients whose buy order shows 100% in Manage Orders as filled, so they get claimed. */
    static void markFilled(CraftMacro s, Minecraft mc) {
        int n = 0;
        for (CraftMacro.Order o : CraftOrders.readOrders(mc)) {
            if (!o.buy() || !o.filled()) {
                continue;
            }
            found:
            for (CraftMacro.Job j : s.jobs) {
                for (CraftMacro.Batch b : j.batches) {
                    for (java.util.Map.Entry<String, CraftMacro.Ing> e : b.ing.entrySet()) {
                        if (e.getValue() == CraftMacro.Ing.ORDERED && j.ingredient(e.getKey()).name().equalsIgnoreCase(o.item())) {
                            e.setValue(CraftMacro.Ing.FILLED);
                            n++;
                            break found;
                        }
                    }
                }
            }
        }
        if (n > 0) {
            AltarMacro.say(mc, ChatFormatting.GREEN, "Order check: " + n + " buy order" + (n == 1 ? "" : "s") + " filled, claiming.");
        }
    }

    static void cantAfford(CraftMacro s, Minecraft var1, String var2) {
        CraftMacro.Job var3 = s.cur;
        CraftMacro.Batch var4 = s.curBatch;
        RecipeService.Ingredient var5 = s.curIng;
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

            var3.spent = var3.spent - (var8 == null ? 0.0 : CraftOrders.amountOf(var4, var5) * var8.sell());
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
                        + String.format(Locale.ROOT, "%,d", CraftOrders.amountOf(var4, var5))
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
                s.buyBlockedUntil = System.currentTimeMillis() + 60000L;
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

    static void begin(CraftMacro s, 
        CraftMacro.Action var1, CraftMacro.Job var2, CraftMacro.Batch var3, RecipeService.Ingredient var4, List<MacroConfig.Step> var5, String var6
    ) {
        s.action = var1;
        s.cur = var2;
        s.curBatch = var3;
        s.curIng = var4;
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

        s.runner = new SequenceRunner("craft " + var6, var5, s.cfg()).var("$SELL_PRICE", s.cfg().sellPriceButton);
        if (var1 == CraftMacro.Action.BUY && var2 != null && var4 != null && var2.ci.maxBuyPrice > 0.0 && var4.id().equals(var2.plan.main().id())) {
            s.runner.var("$MAX_PRICE", String.valueOf(var2.ci.maxBuyPrice));
        }

        if (var1 == CraftMacro.Action.BUY && var4 != null) {
            boolean var12 = false;

            for (CraftMacro.Job var16 : s.jobs) {
                for (CraftMacro.Batch var11 : var16.batches) {
                    if (var11.ing.get(var4.id()) == CraftMacro.Ing.ORDERED) {
                        var12 = true;
                    }
                }
            }

            if (var12) {
                s.runner.var("$MATCH_TOP", "1");
            }
        }

        if (var2 == null && var4 != null) {
            s.runner
                .var("$ITEM", var4.name())
                .var("$BAZAAR_ID", var4.id())
                .var("$AMOUNT_FMT", "")
                .var("$TARGET_NAME", var4.name())
                .var("$TARGET_ID", var4.id());
        }

        if (var2 != null) {
            RecipeService.Ingredient var13 = var4 != null ? var4 : var2.plan.main();
            RecipeService.Ingredient var15 = CraftSteps.craftTarget(var2);
            s.runner
                .var("$ITEM", var13.name())
                .var("$AMOUNT", String.valueOf(var3 != null ? CraftOrders.amountOf(var3, var13) : 0))
                .var("$AMOUNT_FMT", String.format(Locale.ROOT, "%,d", var3 != null ? CraftOrders.amountOf(var3, var13) : 0))
                .var("$BAZAAR_ID", var13.id())
                .var("$TARGET_ID", var15.id())
                .var("$TARGET_NAME", var15.name());
        }
    }

    static void batchLanded(CraftMacro s, CraftMacro.Job var1, CraftMacro.Batch var2) {
        if (var2.done()) {
            var1.craftPending = true;
            if (var2.flipped) {
                var1.stashPending = true;
            }
        }
    }

    static void afterAction(CraftMacro s, Minecraft var1) {
        MacroConfig.CraftFlip var2 = s.cfg().craft;
        CraftMacro.Job var3 = s.cur;
        CraftMacro.Batch var4 = s.curBatch;
        CraftMacro.Action var5 = s.action;
        s.action = null;
        switch (var5) {
            case BUY:
                var4.ing.put(s.curIng.id(), CraftMacro.Ing.ORDERED);
                Map<String, Long> var8 = s.cfg().craft.orderTimes;
                if (var8 == null) {
                    s.cfg().craft.orderTimes = var8 = new LinkedHashMap<>();
                }

                var8.values().removeIf(var0 -> System.currentTimeMillis() - var0 > 259200000L);
                var8.put(CraftOrders.orderKey(s.curIng.name(), String.format(Locale.ROOT, "%,d", CraftOrders.amountOf(var4, s.curIng))), System.currentTimeMillis());
                s.cfg().save();
                AltarMacro.say(
                    var1,
                    ChatFormatting.AQUA,
                    "Buy order placed: "
                        + String.format(Locale.ROOT, "%,d", CraftOrders.amountOf(var4, s.curIng))
                        + "x "
                        + s.curIng.name()
                        + " (for "
                        + var3.name()
                        + ", "
                        + CraftOrders.openOrders(s)
                        + " open)"
                );
                break;
            case FLIP:
                AltarMacro.say(var1, ChatFormatting.AQUA, "Flipped. Cancelling it so the " + s.curIng.name() + " goes to your sack...");
                begin(s, CraftMacro.Action.CANCEL, var3, var4, s.curIng, var2.cancelSequence, "cancel");
                break;
            case CANCEL:
                var4.ing.put(s.curIng.id(), CraftMacro.Ing.DONE);
                var4.flipped = true;
                batchLanded(s, var3, var4);
                break;
            case CLAIM:
                var4.ing.put(s.curIng.id(), CraftMacro.Ing.DONE);
                batchLanded(s, var3, var4);
                break;
            case STASH:
                if (var3 == null) {
                    if (s.unparkQueue.isEmpty()) {
                        s.unparkStashed = true;
                    }

                    return;
                }

                if (var3 == s.recovering) {
                    s.recovering = null;
                }

                var3.stashPending = false;
                var3.stageIndex = 0;
                if (CraftStash.queueRoomSells(s, var1)) {
                    return;
                }

                begin(s, CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                break;
            case CRAFT:
                if (var3.stageIndex < var3.plan.stages().size()) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Made " + CraftSteps.craftTarget(var3).name() + ", next stage...");
                    var3.stageIndex++;
                    begin(s, CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                    return;
                }

                var3.crafted = var3.crafted + s.lastGained;
                MacroConfig.ItemStat var10000 = s.cfg().stats.item(var3.plan.targetId(), var3.name());
                var10000.crafted = var10000.crafted + s.lastGained;
                s.cfg().save();
                boolean var7 = InventoryHelper.count(var1.player, var3.name()) > 0;
                var3.craftEndedFull = InventoryHelper.freeSlots(var1.player) < 2;
                if (var2.sellAfterCraft && var7) {
                    AltarMacro.say(
                        var1,
                        ChatFormatting.AQUA,
                        (var3.craftEndedFull ? "Inventory full, " : "Crafted, ") + "putting up a sell offer for " + var3.name() + "..."
                    );
                    begin(s, CraftMacro.Action.SELL, var3, null, null, var2.sellSequence, "sell offer");
                    return;
                }

                if (var3.craftEndedFull) {
                    s.stop(var1, "Inventory full (turn on Sell offer crafted items to keep going).");
                    return;
                }

                craftedBatches(s, var1, var3);
                break;
            case SELL:
                s.offersOut = true;
                if (var3.craftEndedFull) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Sold off, crafting the rest of " + var3.name() + "...");
                    var3.stageIndex = var3.plan.stages().size();
                    begin(s, CraftMacro.Action.CRAFT, var3, null, null, var2.craftSequence, "supercraft");
                    return;
                }

                craftedBatches(s, var1, var3);
                break;
            case CLAIM_COINS:
                s.coinsToClaim = false;
                break;
            case PARK:
                s.parkQueue.remove(0);
                if (!s.cfg().craft.parked.contains(s.curIng.name())) {
                    s.cfg().craft.parked.add(s.curIng.name());
                }

                s.cfg().save();
                if (s.parkQueue.isEmpty()) {
                    AltarMacro.say(var1, ChatFormatting.AQUA, "Space made. Supercrafting again...");
                }
                break;
            case UNPARK:
                s.unparkQueue.remove(0);
                s.cfg().craft.parked.remove(s.curIng.name());
                s.cfg().save();
                break;
            case RECOVER:
                if (s.recoverCur != null && s.recoverCur.unpark()) {
                    s.cfg().craft.parked.remove(s.recoverCur.ing().name());
                    s.cfg().save();
                }

                s.recoverCur = null;
                break;
            case SCAN:
                if (s.fillPoll) {
                    s.fillPoll = false;
                    markFilled(s, var1);
                    if (var1.gui.screen() != null) {
                        var1.player.closeContainer();
                    }
                    break;
                }
                s.ordersScanned = true;
                CraftOrders.scanFilledOrders(s, var1);
                if (var1.gui.screen() != null) {
                    var1.player.closeContainer();
                }
                break;
            case SWEEP_FLIP:
                s.pendingCancel = s.flipQueue.remove(0);
                AltarMacro.say(var1, ChatFormatting.AQUA, "Flipped " + s.pendingCancel.name() + ", cancelling it so it goes to your sack...");
                break;
            case SWEEP_CANCEL:
                s.pendingCancel = null;
                break;
            case OP:
                CraftMacro.Op var6 = s.curOp;
                s.curOp = null;
                if (var6 != null && var6.done() != null) {
                    var6.done().accept(var1);
                }
                break;
            case ROOM_SELL:
                s.offersOut = true;
                if (!s.roomSellQueue.isEmpty()) {
                    s.roomSellQueue.remove(0);
                }
        }
    }

    static void craftedBatches(CraftMacro s, Minecraft var1, CraftMacro.Job var2) {
        if (s.sweeping) {
            if (s.lastGained <= 0) {
                s.sweepIndex++;
            } else {
                AltarMacro.say(
                    var1, ChatFormatting.AQUA, "Made " + String.format(Locale.ROOT, "%,d", s.lastGained) + " more " + var2.name() + " from leftovers."
                );
            }

            var2.craftPending = false;
        } else if (s.lastGained <= 0 && var2.batches.stream().anyMatch(CraftMacro.Batch::done) && s.recoverRounds < 3) {
            s.recoverRounds++;
            startRecovery(s, var1, var2, "Supercraft made nothing for " + var2.name() + ", fetching the ingredients (try " + s.recoverRounds + "/3)");
        } else {
            if (s.lastGained > 0) {
                s.recoverRounds = 0;
            }

            if (s.lastGained <= 0 && var2.batches.stream().anyMatch(CraftMacro.Batch::done) && var2.crafted == 0) {
                String var5 = s.lastFail.contains("missing ingredients")
                    ? s.lastFail.substring(s.lastFail.indexOf("missing ingredients"))
                    : "the ingredients didn't arrive";
                s.stop(
                    var1,
                    "Supercraft made nothing for "
                        + var2.name()
                        + " ("
                        + var5
                        + "). "
                        + (
                            s.cfg().craft.parked.isEmpty()
                                ? "Check /bz Manage Orders and your sacks, then start again."
                                : "Some items are parked: /ryclient unpark first, then start again."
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

                s.cycles += var3;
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

    static void startRecovery(CraftMacro s, Minecraft var1, CraftMacro.Job var2, String var3) {
        MacroConfig.CraftFlip var4 = s.cfg().craft;
        s.recoverSteps.clear();
        s.recovering = var2;

        for (RecipeService.Ingredient var6 : var2.plan.ingredients()) {
            s.recoverSteps.add(new CraftMacro.RecoverStep(var6, var4.claimSequence, "claim leftovers", false));
        }

        boolean var10 = s.sweeping ? s.sweepRounds > 1 : s.recoverRounds > 1;
        if (var10) {
            for (RecipeService.Ingredient var7 : var2.plan.ingredients()) {
                for (String var9 : new ArrayList<>(var4.parked)) {
                    if (var9.equalsIgnoreCase(var7.name())) {
                        s.recoverSteps
                            .add(new CraftMacro.RecoverStep(new RecipeService.Ingredient(var7.id(), var9, 0), var4.cancelSequence, "unpark", true));
                    }
                }
            }
        }

        AltarMacro.say(var1, ChatFormatting.GOLD, var3 + "...");
        s.idleTicks = 9;
    }
}
