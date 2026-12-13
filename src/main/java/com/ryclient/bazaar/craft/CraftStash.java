package com.ryclient.bazaar.craft;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro.*;
import com.ryclient.bazaar.data.BazaarCatalog;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.InventoryHelper;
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

/** Making inventory room: stash, sacks and selling to the NPC. */
public final class CraftStash {
    private CraftStash() {
    }

    static boolean queueRoomSells(CraftMacro s, Minecraft var1) {
        if (InventoryHelper.freeSlots(var1.player) >= 3) {
            s.roomSellAttempts = 0;
            return false;
        } else if (++s.roomSellAttempts > 2) {
            return false;
        } else {
            HashSet var2 = new HashSet();
            HashSet var3 = new HashSet();

            for (CraftMacro.Job var5 : s.jobs) {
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
                        String var10 = CraftSteps.bazaarId(var8);
                        if (var10 != null) {
                            (var3.contains(var9) ? var11 : var12).put(var8, var10);
                        }
                    }
                }
            }

            var11.putAll(var12);
            s.roomSellQueue.clear();
            var11.forEach((var1x, var2x) -> s.roomSellQueue.add(new RecipeService.Ingredient(var2x, var1x, 0)));
            if (s.roomSellQueue.isEmpty()) {
                return false;
            } else {
                AltarMacro.say(var1, ChatFormatting.AQUA, "Inventory's full: sell offering " + String.join(", ", var11.keySet()) + " before supercrafting...");
                return true;
            }
        }
    }

    static void makeRoom(CraftMacro s, Minecraft var1, CraftMacro.Job var2, String var3) {
        int var4 = 64;

        try {
            var4 = Integer.parseInt(var3.substring(var3.indexOf("NO_SPACE:") + 9).trim());
        } catch (NumberFormatException var19) {
        }

        int var5 = Math.min(30, (int)Math.ceil((double)var4 * var2.plan.outputCount() / 64.0) + 1);
        int var6 = Math.max(1, var5 - InventoryHelper.freeSlots(var1.player));
        HashSet var7 = new HashSet();
        HashMap var8 = new HashMap();

        for (CraftMacro.Job var10 : s.jobs) {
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

                s.parkQueue.add(var36);
                var29.add(var36.id());
                var28 += var36.perCraft();
            }
        }

        if (s.parkQueue.isEmpty() && s.sweeping) {
            s.sweepIndex++;
        } else if (s.parkQueue.isEmpty()) {
            s.stop(var1, "Inventory is full of crafted items and there's nothing I can park. Free a slot (e.g. put something in storage) and start again.");
        } else {
            PriceService.refresh(var29);
            StringBuilder var31 = new StringBuilder();

            for (RecipeService.Ingredient var35 : s.parkQueue) {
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
                    + Math.round(s.cfg().craft.flipMarkup * 100.0)
                    + "% (they won't sell; /ryclient unpark gets them back)."
            );
        }
    }

    static String cleanStashName(String var0) {
        String var1 = var0.replaceAll("^[\\d,]+x?\\s+", "")
            .replaceAll("\\s*[x×]\\s*[\\d,]+$", "")
            .replaceAll("\\s*\\([\\d,]+\\)$", "")
            .replaceAll("\\s+[\\d,]+x?$", "")
            .trim();
        if (CraftSteps.bazaarId(var1) != null) {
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

    static void unpark(CraftMacro s, Minecraft var1) {
        unpark(s, var1, 0);
    }

    static void unpark(CraftMacro s, Minecraft var1, int var2) {
        if (CraftSteps.startOps(s, var1, "Unpark", "Unpark done: orders handled, items crafted up / in your sacks.")) {
            MacroConfig.CraftFlip var3 = s.cfg().craft;
            s.ops
                .add(
                    new CraftMacro.Op(
                        "checking your bazaar orders",
                        CraftOrders.manageOrders(),
                        Map.of(),
                        var3xx -> {
                            List<CraftMacro.Order> var4 = CraftOrders.readOrders(var3xx);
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
                                    String var10 = CraftOrders.orderKey(var9.item(), var9.amountFmt());
                                    Long var11 = var3.orderTimes == null ? null : var3.orderTimes.get(var10);
                                    Long var12 = CraftMacro.failedOrders.get(var10);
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
                                Map var20 = CraftSteps.vars(var17.item(), var17.id(), var17.amountFmt());
                                if (var17.buy() && var17.filled()) {
                                    var14.add(new CraftMacro.Op("flipping " + var17.item(), var3.flipSequence, var20, null, true));
                                    var14.add(new CraftMacro.Op("cancelling flip of " + var17.item(), var3.cancelSequence, var20, null, true));
                                } else if (var17.buy()) {
                                    if (CraftSteps.bazaarId(var17.item()) != null && !var17.id().startsWith("ENCHANTED_")) {
                                        RecipeService.layout("ENCHANTED_" + var17.id());
                                    }

                                    var14.addAll(CraftOrders.claimThenCancel(s, var17, 0));
                                } else if (var17.filled()) {
                                    var14.add(
                                        new CraftMacro.Op(
                                            "claiming sold " + var17.item(),
                                            CraftOrders.manageOrders(
                                                MacroConfig.Step.lore("clickItem", "SELL $ITEM", "$AMOUNT_FMTx"), CraftSteps.st("wait", "15"), CraftSteps.st("closeScreen", "")
                                            ),
                                            var20,
                                            null,
                                            true
                                        )
                                    );
                                } else {
                                    var14.add(new CraftMacro.Op("cancelling sell offer " + var17.item(), var3.cancelSequence, var20, var3xxx -> {
                                        var3.parked.removeIf(var1xxx -> var1xxx.equalsIgnoreCase(var17.item()));
                                        s.cfg().save();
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
                                    List.of(CraftSteps.st("command", "viewstash material"), CraftSteps.st("wait", "20")),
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
                                            String var5x = CraftSteps.bazaarId(var4x);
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
                                s.cfg().save();
                            }

                            s.stashRounds = 0;
                            var14.addAll(stashRound(s, var3xx, var16));

                            for (int var19 = var14.size() - 1; var19 >= 0; var19--) {
                                s.ops.addFirst((CraftMacro.Op)var14.get(var19));
                            }
                        },
                        false
                    )
                );
        }
    }

    static void emptyStash(CraftMacro s, Minecraft var1) {
        if (CraftSteps.startOps(s, var1, "Empty stash", "Stash emptied: into your sacks, crafted up, the rest sold to the NPC.")) {
            LinkedHashMap var2 = new LinkedHashMap();
            s.ops
                .add(
                    new CraftMacro.Op(
                        "looking in your stash",
                        List.of(CraftSteps.st("command", "viewstash material"), CraftSteps.st("wait", "20")),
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
                                String var5 = CraftSteps.bazaarId(var4);
                                if (var5 != null) {
                                    var2.put(var4, var5);
                                }
                            }
                        },
                        true
                    )
                );
            s.stashRounds = 0;
            s.ops.addAll(stashRound(s, var1, var2));
        }
    }

    static List<CraftMacro.Op> stashRound(CraftMacro s, Minecraft var1, Map<String, String> var2) {
        s.roundProgress = false;
        s.stashEmpty = false;
        return stashToSacksThenNpc(s, 
            () -> CraftSteps.queueCraftUps(s, 
                var1, var2, () -> s.ops.addLast(new CraftMacro.Op("checking the stash again", List.of(CraftSteps.st("wait", "10")), Map.of(), var2xxx -> {
                    s.stashRounds++;
                    s.roomRetried.clear();
                    if (InventoryHelper.freeSlots(var2xxx.player) < 3) {
                        List var3 = makeRoomOps(s, var2xxx);
                        if (!var3.isEmpty()) {
                            s.roundProgress = true;
                            s.ops.addAll(var3);
                        }
                    }

                    if (s.stashEmpty) {
                        AltarMacro.say(var2xxx, ChatFormatting.GREEN, "Stash is empty.");
                    } else if (!s.roundProgress) {
                        AltarMacro.say(var2xxx, ChatFormatting.GRAY, "Nothing more moved or crafted s round, done.");
                    } else if (s.stashRounds >= 40) {
                        AltarMacro.say(var2xxx, ChatFormatting.YELLOW, "Stopping after " + s.stashRounds + " rounds.");
                    } else {
                        AltarMacro.say(var2xxx, ChatFormatting.AQUA, "Round " + (s.stashRounds + 1) + ": emptying the stash again...");
                        s.ops.addAll(stashRound(s, var2xxx, var2));
                    }
                }, true))
            )
        );
    }

    static String[] invSlots(Minecraft var0) {
        String[] var1 = new String[36];
        Inventory var2 = var0.player.getInventory();

        for (int var3 = 0; var3 < var1.length; var3++) {
            ItemStack var4 = var2.getItem(var3);
            var1[var3] = var4.isEmpty() ? "" : InventoryHelper.name(var4) + " x" + var4.getCount();
        }

        return var1;
    }

    static List<CraftMacro.Op> stashToSacksThenNpc(CraftMacro s, Runnable var1) {
        MacroConfig.CraftFlip var2 = s.cfg().craft;
        ArrayList var3 = new ArrayList();
        var3.add(new CraftMacro.Op("stash -> sacks", var2.stashSequence, Map.of(), var1x -> {
            s.invBeforePickup = invSlots(var1x);
            s.invFullSeen = false;
        }, true));
        var3.add(new CraftMacro.Op("stash -> sacks done", List.of(CraftSteps.st("wait", "2")), Map.of(), var2x -> {
            if (s.invFullSeen || InventoryHelper.freeSlots(var2x.player) < 3) {
                List var3x = makeRoomOps(s, var2x);
                if (!var3x.isEmpty()) {
                    s.roundProgress = true;

                    for (int var4 = var3x.size() - 1; var4 >= 0; var4--) {
                        s.ops.addFirst((CraftMacro.Op)var3x.get(var4));
                    }
                }
            }

            s.invFullSeen = false;
            var1.run();
        }, true));
        return var3;
    }

    static List<CraftMacro.Op> makeRoomOps(CraftMacro s, Minecraft var1) {
        LinkedHashSet<String> var2 = new LinkedHashSet<>();
        LinkedHashSet var3 = new LinkedHashSet();

        for (String var5 : s.craftedNames) {
            if (InventoryHelper.count(var1.player, var5) > 0) {
                var2.add(var5);
            }
        }

        Inventory var8 = var1.player.getInventory();

        for (int var9 = 9; var9 < 36; var9++) {
            ItemStack var6 = var8.getItem(var9);
            if (!var6.isEmpty()) {
                String var7 = InventoryHelper.name(var6);
                if (!var2.contains(var7) && CraftSteps.bazaarId(var7) != null) {
                    if (CraftSteps.isIngredientNow(s, var7)) {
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

        var2.removeIf(var1x -> s.offerQueued.contains(var1x.toLowerCase(Locale.ROOT)));
        if (!var2.isEmpty()) {
            AltarMacro.say(var1, ChatFormatting.AQUA, "Inventory's full: sell offering " + String.join(", ", var2) + " to make room...");
        }

        ArrayList var10 = new ArrayList();

        for (String var12 : var2) {
            var10.add(CraftSteps.sellOfferOp(s, var12));
        }

        return var10;
    }

    static Map<String, Integer> readStash(Minecraft var0) {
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
                        RyClient.LOGGER
                            .info("Stash slot: '{}' x{} lore={}", new Object[]{InventoryHelper.name(var5), var5.getCount(), InventoryHelper.lore(var5)});
                        if (!var7.isEmpty() && !CraftMacro.NAV.contains(var7.toLowerCase(Locale.ROOT))) {
                            int var8 = var5.getCount();

                            for (String var10 : InventoryHelper.lore(var5)) {
                                String var11 = var10.toLowerCase(Locale.ROOT);
                                if (var11.contains("amount") || var11.contains("stored")) {
                                    Matcher var12 = Pattern.compile("([\\d,]+)").matcher(var10);
                                    if (var12.find()) {
                                        var8 = (int)Math.min(2.147483647E9, CraftMacro.num(var12.group(1)));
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

    static int parkedCount(CraftMacro s) {
        return s.cfg().craft.parked.size();
    }
}
