package com.ryclient.bazaar.craft;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro.*;
import com.ryclient.bazaar.data.BazaarCatalog;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.bazaar.finder.FlipFinder;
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

/** Picking a craft flip automatically from your collections. */
public final class AutoFlip {
    private AutoFlip() {
    }

    static void autoFlip(CraftMacro s, Minecraft var1) {
        if (CraftSteps.startOps(s, var1, "Auto flip", "Auto flip: nothing to flip.")) {
            s.opsWaiting = true;
            AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: finding the best flip (money per week)...");
            FlipFinder.scan(false)
                .whenComplete(
                    (var2, var3) -> var1.execute(
                        () -> {
                            if (s.opsMode != null) {
                                List var2x = FlipFinder.bestWeekly(s.cfg().craft);
                                if (var2x.isEmpty()) {
                                    AltarMacro.say(var1, ChatFormatting.RED, "Auto flip: no profitable flips with s volume filter (Craft tab).");
                                    s.opsWaiting = false;
                                } else {
                                    if (s.cfg().craft.collections.isEmpty() || System.currentTimeMillis() - s.cfg().craft.collectionsAt > 1800000L) {
                                        AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: reading your collections...");
                                        s.ops.addLast(collectionsMenuOp(s));
                                    }

                                    s.ops
                                        .addLast(
                                            new CraftMacro.Op(
                                                "choosing the best unlocked flip",
                                                List.of(CraftSteps.st("wait", "1")),
                                                Map.of(),
                                                var2xxx -> chooseFlip(s, var2xxx, var2x),
                                                true
                                            )
                                        );
                                    s.opsWaiting = false;
                                }
                            }
                        }
                    )
                );
        }
    }

    static List<MacroConfig.Step> openCollections() {
        return new ArrayList<>(
            List.of(
                CraftSteps.st("closeScreen", ""),
                CraftSteps.st("useHotbar", "SkyBlock Menu"),
                CraftSteps.st("waitScreen", "SkyBlock Menu"),
                CraftSteps.st("clickItem", "Collections"),
                CraftSteps.st("waitScreen", "Collection"),
                CraftSteps.st("wait", "8")
            )
        );
    }

    static CraftMacro.Op collectionsMenuOp(CraftMacro s) {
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
                s.cfg().craft.collections.clear();
                ArrayList var7 = new ArrayList();

                for (String var10 : var2) {
                    var7.add(categoryOp(s, var10, false));
                }

                var7.add(new CraftMacro.Op("collections read", List.of(CraftSteps.st("wait", "1")), Map.of(), var1x -> {
                    s.cfg().craft.collectionsAt = System.currentTimeMillis();
                    s.cfg().save();
                    AltarMacro.say(var1x, ChatFormatting.GREEN, "Auto flip: read " + s.cfg().craft.collections.size() + " collections.");
                }, true));

                for (int var9 = var7.size() - 1; var9 >= 0; var9--) {
                    s.ops.addFirst((CraftMacro.Op)var7.get(var9));
                }
            }
        }, true);
    }

    static CraftMacro.Op categoryOp(CraftMacro s, String var1, boolean var2) {
        List var3 = openCollections();
        var3.add(CraftSteps.st("clickItem", var1));
        var3.add(CraftSteps.st("wait", "15"));
        if (var2) {
            var3.add(CraftSteps.st("clickItem", "Next Page"));
            var3.add(CraftSteps.st("wait", "15"));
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

                        Matcher var9 = CraftMacro.COLLECTION_TIER.matcher(var8);
                        if (var9.matches()) {
                            int var10 = RecipeService.roman(var9.group(2));
                            if (var10 > 0) {
                                s.cfg().craft.collections.put(var9.group(1).trim().toLowerCase(Locale.ROOT), var10);
                            }
                        }
                    }
                }
            }

            if (var3x.gui.screen() != null) {
                var3x.player.closeContainer();
            }

            if (var5 && !var2) {
                s.ops.addFirst(categoryOp(s, var1, true));
            }
        }, true);
    }

    static void chooseFlip(CraftMacro s, Minecraft var1, List<FlipFinder.Flip> var2) {
        Map var3 = s.cfg().craft.collections;
        Map var4 = s.cfg().craft.unlocked;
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
                            s.autoPick = var8.id();
                        } else {
                            s.ops.addLast(pickOp(s, var8.id()));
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
                        s.autoPick = var8.id();
                    } else {
                        s.ops.addLast(pickOp(s, var8.id()));
                    }

                    return;
                }

                if (++var6 > 12) {
                    break;
                }

                s.ops.addLast(unlockCheckOp(s, var8));
            }
        }
    }

    static CraftMacro.Op pickOp(CraftMacro s, String var1) {
        return new CraftMacro.Op("picking " + BazaarCatalog.pretty(var1), List.of(CraftSteps.st("wait", "1")), Map.of(), var2 -> {
            s.autoPick = var1;
            s.ops.clear();
        }, true);
    }

    static CraftMacro.Op unlockCheckOp(CraftMacro s, FlipFinder.Flip var1) {
        List var2 = List.of(CraftSteps.st("wait", "1"), CraftSteps.st("command", "recipe " + var1.id()), CraftSteps.st("wait", "25"));
        return new CraftMacro.Op(
            "checking if you can craft " + var1.name(),
            var2,
            Map.of(),
            var2x -> {
                boolean var3 = false;
                if (InventoryHelper.containerScreen(var2x) != null && !s.recipeLockedSeen) {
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

                s.recipeLockedSeen = false;
                if (var2x.gui.screen() != null) {
                    var2x.player.closeContainer();
                }

                s.cfg().craft.unlocked.put(var1.id(), var3);
                s.cfg().save();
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
                    s.autoPick = var1.id();
                    s.ops.clear();
                } else {
                    AltarMacro.say(var2x, ChatFormatting.GRAY, "Auto flip: " + var1.name() + " isn't unlocked for you, next...");
                }
            },
            true
        );
    }

    static void startAutoFlip(CraftMacro s, Minecraft var1, String var2) {
        MacroConfig.CraftFlip var3 = s.cfg().craft;
        MacroConfig.CraftItem var4 = MacroConfig.CraftItem.purse(var2, Math.max(1, Math.min(100, var3.autoFlipPercent)));
        var3.items.clear();
        var3.items.add(var4);
        s.cfg().mode = "craft";
        s.cfg().save();
        AltarMacro.say(var1, ChatFormatting.AQUA, "Auto flip: crafting " + BazaarCatalog.pretty(var2) + " with up to " + var4.pursePercent + "% of your purse.");
        s.start(var1, false);
    }
}
