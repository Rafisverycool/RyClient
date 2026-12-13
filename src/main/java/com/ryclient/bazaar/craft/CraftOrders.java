package com.ryclient.bazaar.craft;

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

/** Reading and managing your bazaar orders. */
public final class CraftOrders {
    private CraftOrders() {
    }

    public static int crafts(RecipeService.Plan var0, int var1) {
        return var0 == null ? 0 : var0.crafts(var1);
    }

    public static int amountOf(RecipeService.Plan var0, int var1, RecipeService.Ingredient var2) {
        return crafts(var0, var1) * var2.perCraft();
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

    static int amountOf(CraftMacro.Batch var0, RecipeService.Ingredient var1) {
        return var0.crafts * var1.perCraft();
    }

    static int openOrders(CraftMacro s) {
        int var1 = 0;

        for (CraftMacro.Job var3 : s.jobs) {
            for (CraftMacro.Batch var5 : var3.batches) {
                var1 += (int)var5.open();
            }
        }

        return var1;
    }

    static List<MacroConfig.Step> manageOrders(MacroConfig.Step... var0) {
        ArrayList var1 = new ArrayList<>(
            List.of(
                CraftSteps.st("command", "bz"), CraftSteps.st("waitScreen", "Bazaar ➜"), CraftSteps.st("clickItem", "Manage Orders"), CraftSteps.st("waitScreen", "Your Bazaar Orders"), CraftSteps.st("wait", "6")
            )
        );
        var1.addAll(List.of(var0));
        return var1;
    }

    static List<CraftMacro.Order> readOrders(Minecraft var0) {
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
                                Matcher var13 = CraftMacro.ORDER_AMOUNT.matcher(var12);
                                if (var13.find()) {
                                    var10 = var13.group(1);
                                }
                            }
                        }

                        String var14 = CraftSteps.bazaarId(var8);
                        var1.add(new CraftMacro.Order(var6, var8, var14 != null ? var14 : var8.toUpperCase(Locale.ROOT).replace(' ', '_'), var10, var9));
                    }
                }
            }

            return var1;
        }
    }

    static String orderKey(String var0, String var1) {
        return (var0 + "|" + var1).toLowerCase(Locale.ROOT);
    }

    static List<CraftMacro.Op> claimThenCancel(CraftMacro s, CraftMacro.Order var1, int var2) {
        Map var3 = CraftSteps.vars(var1.item(), var1.id(), var1.amountFmt());
        String var4 = orderKey(var1.item(), var1.amountFmt());
        var3.put("$ORDER_KEY", var4);
        ArrayList var5 = new ArrayList();
        var5.add(new CraftMacro.Op("getting ready to claim " + var1.item(), List.of(CraftSteps.st("wait", "1")), Map.of(), var1x -> s.noSpaceToClaim = false, true));
        var5.add(
            new CraftMacro.Op(
                "claiming buy order " + var1.item(),
                manageOrders(MacroConfig.Step.lore("clickItem", "BUY $ITEM", "$AMOUNT_FMTx"), CraftSteps.st("wait", "15"), CraftSteps.st("closeScreen", "")),
                var3,
                var5x -> {
                    ArrayList var6 = new ArrayList<>(CraftSteps.craftInInventory(s, var5x, var1.item(), var1.id(), 0));
                    if (s.noSpaceToClaim) {
                        if (var2 >= 3) {
                            CraftMacro.failedOrders.put(var4, System.currentTimeMillis());
                            AltarMacro.say(var5x, ChatFormatting.YELLOW, "Still no room to claim the " + var1.item() + " order, skipping it for now.");
                            return;
                        }

                        AltarMacro.say(var5x, ChatFormatting.AQUA, "No room to claim the " + var1.item() + ": crafting what's in the inventory first...");
                        var6.addAll(claimThenCancel(s, var1, var2 + 1));
                    } else {
                        var6.add(
                            new CraftMacro.Op(
                                "cancelling buy order " + var1.item(),
                                manageOrders(
                                    MacroConfig.Step.lore("rightClickItem", "BUY $ITEM", "$AMOUNT_FMTx"),
                                    CraftSteps.st("waitScreen", "Order options"),
                                    CraftSteps.st("clickText", "Cancel Order"),
                                    CraftSteps.st("wait", "20"),
                                    CraftSteps.st("closeScreen", "")
                                ),
                                var3,
                                var2xx -> {
                                    if (s.cfg().craft.orderTimes != null) {
                                        s.cfg().craft.orderTimes.remove(var4);
                                    }

                                    s.cfg().save();
                                },
                                true
                            )
                        );
                    }

                    for (int var7 = var6.size() - 1; var7 >= 0; var7--) {
                        s.ops.addFirst((CraftMacro.Op)var6.get(var7));
                    }
                },
                true
            )
        );
        return var5;
    }

    static void scanFilledOrders(CraftMacro s, Minecraft var1) {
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

                s.flipQueue.add(new RecipeService.Ingredient(var12, var11, 0));
            }

            if (s.flipQueue.isEmpty()) {
                AltarMacro.say(var1, ChatFormatting.GRAY, "No filled buy orders to flip.");
            } else {
                AltarMacro.say(
                    var1, ChatFormatting.AQUA, "Flipping " + s.flipQueue.size() + " filled order(s) into your sacks: " + String.join(", ", var3) + "."
                );
                PriceService.refresh(s.flipQueue.stream().map(RecipeService.Ingredient::id).toList());
            }
        }
    }
}
