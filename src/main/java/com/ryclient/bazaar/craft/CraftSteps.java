package com.ryclient.bazaar.craft;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro.*;
import com.ryclient.bazaar.data.BazaarCatalog;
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

/** Builds the menu-click steps (buy, craft, sell offer) the SequenceRunner plays. */
public final class CraftSteps {
    private CraftSteps() {
    }

    static MacroConfig.Step st(String var0, String var1) {
        return MacroConfig.Step.of(var0, var1);
    }

    static MacroConfig.Step opt(MacroConfig.Step var0) {
        var0.optional = true;
        return var0;
    }

    static Map<String, String> vars(String var0, String var1, String var2) {
        HashMap var3 = new HashMap();
        var3.put("$ITEM", var0);
        var3.put("$BAZAAR_ID", var1);
        var3.put("$AMOUNT_FMT", var2);
        return var3;
    }

    static boolean startOps(CraftMacro s, Minecraft var1, String var2, String var3) {
        if (s.running) {
            AltarMacro.say(var1, ChatFormatting.RED, "Stop the macro first.");
            return false;
        } else {
            s.jobs.clear();
            s.ops.clear();
            s.curOp = null;
            s.opsMode = var2;
            s.opsDone = var3;
            s.craftedNames.clear();
            s.pickedBazaar.clear();
            s.offerQueued.clear();
            s.roomRetried.clear();
            s.opsWaiting = false;
            s.unparking = false;
            s.retryRunner = null;
            s.retryWait = s.retries = 0;
            s.running = true;
            s.planning = false;
            s.idleTicks = 9;
            return true;
        }
    }

    static String bazaarId(String var0) {
        for (BazaarCatalog.Product var2 : BazaarCatalog.products()) {
            if (var2.name().equalsIgnoreCase(var0)) {
                return var2.id();
            }
        }

        return null;
    }

    static void queueCraftUps(CraftMacro s, Minecraft var1, Map<String, String> var2, Runnable var3) {
        MacroConfig.CraftFlip var4 = s.cfg().craft;
        s.opsWaiting = true;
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
                        if (s.opsMode != null) {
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
                            s.craftedNames.addAll(var4x.values());
                            if (InventoryHelper.freeSlots(var1.player) < 3) {
                                var10.addAll(CraftStash.makeRoomOps(s, var1));
                            }

                            var4x.forEach((var2xxx, var3xxx) -> var10.add(craftOp(s, var2xxx, var3xxx)));
                            if (var10.isEmpty()) {
                                if (s.stashRounds == 0) {
                                    AltarMacro.say(
                                        var1,
                                        ChatFormatting.GRAY,
                                        "Nothing to supercraft: add the item to the Craft queue (e.g. Enchanted Coal) to have it crafted."
                                    );
                                }
                            } else if (s.stashRounds == 0) {
                                AltarMacro.say(
                                    var1, ChatFormatting.AQUA, "Supercrafting from your sacks / inventory: " + String.join(", ", var4x.values()) + "."
                                );
                            }

                            s.ops.addAll(var10);
                            var3.run();
                            s.opsWaiting = false;
                        }
                    }
                )
            );
    }

    static List<CraftMacro.Op> craftInInventory(CraftMacro s, Minecraft var1, String var2, String var3, int var4) {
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
                            List var8x = craftInInventory(s, var6xx, var2, var3, var4 + 1);

                            for (int var9 = var8x.size() - 1; var9 >= 0; var9--) {
                                s.ops.addFirst((CraftMacro.Op)var8x.get(var9));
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

    static void offerFirst(CraftMacro s, String var1) {
        if (s.offerQueued.add(var1.toLowerCase(Locale.ROOT))) {
            s.ops.addFirst(sellOfferOp(s, var1));
        }
    }

    static CraftMacro.Op sellOfferOp(CraftMacro s, String var1) {
        s.offerQueued.add(var1.toLowerCase(Locale.ROOT));
        HashMap var2 = new HashMap();
        var2.put("$TARGET_NAME", var1);
        var2.put("$ITEM", var1);
        String var3 = bazaarId(var1);
        if (var3 != null) {
            var2.put("$BAZAAR_ID", var3);
        }

        return new CraftMacro.Op("sell offer for " + var1, s.cfg().craft.sellSequence, var2, var2x -> {
            s.offerQueued.remove(var1.toLowerCase(Locale.ROOT));
            s.roundProgress = true;
            s.offersOut = true;
        }, true);
    }

    static CraftMacro.Op craftOp(CraftMacro s, String var1, String var2) {
        Map var3 = vars(var2, var1, "");
        var3.put("$TARGET_ID", var1);
        var3.put("$TARGET_NAME", var2);
        return new CraftMacro.Op("supercrafting " + var2, s.cfg().craft.craftSequence, var3, var2xx -> {
            if (s.lastGained > 0) {
                s.roundProgress = true;
                if (s.cfg().craft.sellAfterCraft || InventoryHelper.freeSlots(var2xx.player) < 3) {
                    offerFirst(s, var2);
                }
            }
        }, true);
    }

    static boolean isIngredientNow(CraftMacro s, String var1) {
        for (String var3 : s.craftedNames) {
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

    static CompletableFuture<RecipeService.Plan> craftsInto(String var0) {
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

    static RecipeService.Ingredient craftTarget(CraftMacro.Job var0) {
        return var0.stageIndex < var0.plan.stages().size()
            ? var0.plan.stages().get(var0.stageIndex)
            : new RecipeService.Ingredient(var0.plan.targetId(), var0.plan.targetName(), 0);
    }
}
