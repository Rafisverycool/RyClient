package com.ryclient.gui.bazaar;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.bazaar.craft.CraftMacro;
import com.ryclient.bazaar.craft.CraftOrders;
import com.ryclient.bazaar.data.BazaarCatalog;
import com.ryclient.bazaar.data.RecipeService;
import com.ryclient.bazaar.finder.FlipFinder;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.ItemIcons;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.bazaar.CraftScreen.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Draws the flip list, the queue and the search box. */
public final class CraftLists {
    private CraftLists() {
    }

    /** An item name without the decorative symbols some have (gemstone icons) that the UI font can't draw. */
    static String clean(String n) {
        if (n == null) {
            return "";
        }
        String c = n.replaceAll("[^\\p{L}\\p{N}\\s'()\\[\\]\\-.,&+/:%!?#]", "").replaceAll("\\s{2,}", " ").trim();
        return c.isEmpty() ? n : c;
    }

    static List<FlipFinder.Flip> shownFlips(CraftScreen s) {
        MacroConfig.CraftFlip var1 = s.cfg().craft;
        boolean var2 = var1.flipVolume == 5;
        long var3 = var2 ? var1.flipCustomVolume : FlipFinder.VOLUMES[Math.max(0, Math.min(FlipFinder.VOLUMES.length - 1, var1.flipVolume))];
        long var5 = var2 ? var1.flipMaxCost : 0L;
        ArrayList var7 = new ArrayList();

        for (FlipFinder.Flip var9 : FlipFinder.flips()) {
            if (var9.profitPerItem() > 0.0 && var9.volume() >= var3 && (var5 <= 0L || var9.costPerItem() <= var5)) {
                var7.add(var9);
            }
        }
        Comparator var10 = switch (var1.flipSort) {
            case 1 -> Comparator.comparingDouble(FlipFinder.Flip::weekly);
            case 2 -> Comparator.comparingDouble(FlipFinder.Flip::margin);
            case 3 -> Comparator.comparingLong(FlipFinder.Flip::volume);
            default -> Comparator.comparingDouble(FlipFinder.Flip::profitPerItem);
        };
        var7.sort(var10.reversed());
        return var7;
    }

    static int rowHeight(CraftScreen s, FlipFinder.Flip var1) {
        return CraftScreen.expanded.contains(var1.id()) ? 24 + (var1.plan().ingredients().size() + 3) * 11 + 4 : 24;
    }

    static void drawSearch(CraftScreen s, GuiGraphicsExtractor var1, int var2, int var3) {
        if (s.catalogError != null) {
            var1.text(s.font(), s.catalogError, s.sx, s.resultsTop + 4, -1863536, false);
        } else if (s.query.isBlank()) {
            var1.text(s.font(), "Search any bazaar item,", s.sx + 2, s.resultsTop + 4, -5198146, false);
            var1.text(s.font(), "then click it to queue it.", s.sx + 2, s.resultsTop + 15, -5198146, false);
        } else if (s.results.isEmpty()) {
            var1.text(s.font(), BazaarCatalog.products().isEmpty() ? "Loading items…" : "No matches", s.sx, s.resultsTop + 4, -5198146, false);
        }

        int var4 = s.resultsTop;

        for (BazaarCatalog.Product var6 : s.results) {
            if (var4 + 18 > s.bottom) {
                break;
            }

            boolean var7 = var2 >= s.sx && var2 < s.sx + s.sw && var3 >= var4 && var3 < var4 + 18;
            if (var7) {
                GuiUtil.roundedRect(var1, s.sx, var4, s.sw, 18, 4, 587202559);
            }

            var1.item(ItemIcons.get(var6.id()), s.sx + 2, var4 + 1);
            var1.text(s.font(), s.font().plainSubstrByWidth(clean(var6.name()), s.sw - 34), s.sx + 22, var4 + 5, -263170, false);
            if (var7) {
                var1.text(s.font(), "+", s.sx + s.sw - 10, var4 + 5, -8070750, false);
            }

            var4 += 18;
        }
    }

    static void drawFlips(CraftScreen s, GuiGraphicsExtractor var1, int var2, int var3) {
        s.hits.clear();
        var1.text(s.font(), "Best flips", s.fx, s.colTop + 4, s.ACCENT, false);
        if (s.customBoxes != null) {
            var1.text(s.font(), "min vol/wk", s.fx, s.customY + 4, -5198146, false);
            var1.text(s.font(), "max cost", s.customBoxes[0] + 64, s.customY + 4, -5198146, false);
        }

        List<FlipFinder.Flip> var4 = shownFlips(s);
        String var5 = FlipFinder.scanning()
            ? "Looking up recipes " + FlipFinder.progress() + "…"
            : (
                FlipFinder.flips().isEmpty()
                    ? "No data yet (Refresh prices)"
                    : var4.size() + " profitable · buy orders → supercraft → sell offer · click to expand"
            );
        var1.text(s.font(), s.font().plainSubstrByWidth(var5, s.fw), s.fx, s.flipsTop - 12, -5198146, false);
        int var6 = s.flipsTop - Math.round(s.ui.ease("flipScroll", s.flipScroll));

        for (FlipFinder.Flip var8 : var4) {
            int var9 = rowHeight(s, var8);
            if (var6 >= s.bottom) {
                break;
            }

            if (var6 + var9 <= s.flipsTop) {
                var6 += var9;
            } else {
                boolean var10 = CraftScreen.expanded.contains(var8.id());
                if (var6 >= s.flipsTop && var6 + 24 <= s.bottom) {
                    boolean var11 = var2 >= s.fx - 2 && var2 < s.fx + s.fw + 2 && var3 >= var6 && var3 < var6 + 24;
                    float hv = s.ui.ease("flip:" + var8.id(), var11 ? 1.0F : 0.0F);
                    if (var10) {
                        GuiUtil.roundedRect(var1, s.fx - 4, var6, s.fw + 8, Math.min(var9, s.bottom - var6), 6, com.ryclient.gui.Theme.surf(0.2F));
                    }
                    if (hv > 0.01F) {
                        GuiUtil.roundedRect(var1, s.fx - 4, var6, s.fw + 8, 24, 6, com.ryclient.gui.Ui.blend(0x00FFFFFF, 0x14FFFFFF, hv));
                    }

                    var1.item(ItemIcons.get(var8.id()), s.fx, var6 + 3);
                    String var12 = DragonCalc.signed(var8.profitPerItem()) + "/item";
                    int var13 = s.font().width(var12);
                    var1.text(s.font(), s.font().plainSubstrByWidth(clean(var8.name()), s.fw - 30 - var13), s.fx + 20, var6 + 3, -263170, false);
                    var1.text(s.font(), var12, s.fx + s.fw - 2 - var13, var6 + 3, -8070750, false);
                    String var14 = "vol "
                        + DragonCalc.coins(var8.volume())
                        + "/wk · "
                        + DragonCalc.signed(var8.weekly())
                        + "/wk · "
                        + Math.round(var8.margin())
                        + "%";
                    var1.text(s.font(), s.font().plainSubstrByWidth(var14, s.fw - 34), s.fx + 20, var6 + 13, -5198146, false);
                    com.ryclient.gui.Ui.chevron(var1, s.fx + s.fw - 9, var6 + 13, 8, -5198146, s.ui.tween("open:" + var8.id(), var10, 200), false);
                    s.hits.add(new CraftScreen.Hit(s.fx - 2, var6, s.fw + 4, 24, var8.id(), false));
                }

                if (var10) {
                    int var17 = var6 + 24;
                    ArrayList var18 = new ArrayList();
                    ArrayList var19 = new ArrayList();
                    var18.add(
                        "Sell offer "
                            + DragonCalc.coins(var8.sellPrice())
                            + " · cost "
                            + DragonCalc.coins(var8.costPerItem())
                            + " each"
                            + (var8.plan().outputCount() > 1 ? " · makes " + var8.plan().outputCount() + " per craft" : "")
                    );
                    var19.add(-263170);

                    for (RecipeService.Ingredient var15 : var8.plan().ingredients()) {
                        BazaarCatalog.Stats var16 = BazaarCatalog.stats(var15.id());
                        var18.add(
                            String.format(Locale.ROOT, "%,dx ", var15.perCraft())
                                + var15.name()
                                + (
                                    var16 == null
                                        ? ""
                                        : " @ " + DragonCalc.coins(var16.instaSell()) + " · " + DragonCalc.coins(var16.soldWeek()) + " insta-sold/wk"
                                )
                        );
                        var19.add(-5198146);
                    }

                    var18.add(DragonCalc.coins(var8.itemBoughtWeek()) + " insta-bought/wk (fills your sell offers)");
                    var19.add(-5198146);

                    for (int var21 = 0; var21 < var18.size(); var17 += 11) {
                        if (var17 >= s.flipsTop && var17 + 11 <= s.bottom) {
                            var1.text(
                                s.font(),
                                s.font().plainSubstrByWidth((String)var18.get(var21), s.fw - 24),
                                s.fx + 20,
                                var17,
                                (Integer)var19.get(var21),
                                false
                            );
                        }

                        var21++;
                    }

                    if (var17 >= s.flipsTop && var17 + 11 <= s.bottom) {
                        String var22 = "+ Add to queue";
                        boolean var23 = var2 >= s.fx + 18 && var2 < s.fx + 22 + s.font().width(var22) && var3 >= var17 - 1 && var3 < var17 + 11;
                        var1.text(s.font(), var22, s.fx + 20, var17, var23 ? s.ACCENT : -8070750, false);
                        s.hits.add(0, new CraftScreen.Hit(s.fx + 18, var17 - 1, s.font().width(var22) + 4, 11, var8.id(), true));
                    }
                }

                var6 += var9;
            }
        }
    }

    static void drawQueue(CraftScreen s, GuiGraphicsExtractor var1, int var2, int var3) {
        if (s.pending != null) {
            RecipeService.Plan var4 = RecipeService.cached(s.pending.id());
            RecipeService.Plan var5 = RecipeService.cachedRaw(s.pending.id());
            String var6 = s.pendingError != null ? s.pendingError : "Craft " + (var4 != null ? var4.targetName() : s.pending.name()) + " from…";
            var1.text(
                s.font(), s.font().plainSubstrByWidth(var6, s.qw - 8), s.qx + 2, s.colTop + 4, s.pendingError != null ? -1863536 : -263170, true
            );
            double var7 = CraftScreen.ppi(var4);
            double var9 = CraftScreen.ppi(var5);
            if (s.askDirect != null) {
                s.askDirect.setMessage(Component.literal("Ingredients " + CraftScreen.ppiText(var7)));
            }

            if (s.askRaw != null) {
                s.askRaw.setMessage(Component.literal("Raw " + CraftScreen.ppiText(var9)));
            }

            if (!Double.isNaN(var7) && !Double.isNaN(var9)) {
                String var11 = var9 > var7
                    ? "Raw materials make " + DragonCalc.signed(var9 - var7) + " more per item"
                    : "Buying ingredients makes " + DragonCalc.signed(var7 - var9) + " more per item";
                var1.text(s.font(), s.font().plainSubstrByWidth(var11, s.qw - 6), s.qx + 2, s.colTop + 42, var9 > var7 ? -8070750 : -5198146, false);
            }
        }

        int var26 = s.queueTop - 24;
        var1.text(s.font(), "Craft queue", s.qx, var26 + 4, s.ACCENT, false);
        if (s.presetNote != null) {
            var1.text(s.font(), s.font().plainSubstrByWidth(s.presetNote, s.qw - 150), s.qx + 70, var26 + 4, -5198146, false);
        }

        List var27 = s.cfg().craft.items;
        if (var27.isEmpty()) {
            var1.text(
                s.font(), s.font().plainSubstrByWidth("Nothing queued: add from search or Best flips", s.qw), s.qx, s.queueTop + 4, -5198146, true
            );
        }

        for (int var28 = 0; var28 < var27.size(); var28++) {
            MacroConfig.CraftItem var29 = (MacroConfig.CraftItem)var27.get(var28);
            int var8 = s.queueTop + var28 * 48;
            if (var8 + 48 - 4 > s.bottom) {
                break;
            }

            GuiUtil.roundedRect(var1, s.qx - 4, var8 - 4, s.qw + 8, 44, 7, com.ryclient.gui.Theme.surf(0.2F));
            if (var29.amountMode == 2) {
                var1.text(s.font(), "%", s.qx + 200, var8 + 19, -5198146, false);
            } else if (var29.amountMode == 1) {
                var1.text(s.font(), "until broke", s.qx + 166, var8 + 19, -5198146, false);
            } else {
                var1.text(s.font(), "crafts", s.qx + 222, var8 + 19, -5198146, false);
            }

            RecipeService.Plan var30 = s.planFor(var29);
            RecipeService.Plan var10 = var29.fromRaw ? RecipeService.cached(var29.target) : RecipeService.cachedRaw(var29.target);
            String var31 = var30 != null ? var30.targetName() : BazaarCatalog.pretty(var29.target);
            var1.item(ItemIcons.get(var29.target), s.qx, var8);
            var1.text(s.font(), s.font().plainSubstrByWidth(clean(var31), s.qw - 110), s.qx + 20, var8 + 2, -263170, false);
            int var13 = -5198146;
            String var12;
            if (s.errors.containsKey(var29.target)) {
                var12 = s.errors.get(var29.target);
                var13 = -1863536;
            } else if (var30 == null) {
                var12 = "looking up recipe…";
            } else {
                int var14 = s.cfg().craft.orderSize;
                int var15 = CraftOrders.cycleCrafts(var30, var29, var14, 0);
                boolean var16 = var15 * var30.main().perCraft() >= s.cfg().craft.flipThreshold;
                double var17 = CraftScreen.ppi(var30);
                double var19 = CraftScreen.ppi(var10);
                double var21;
                String var23;
                if (var29.goal() > 0) {
                    long var24 = (long)Math.ceil((double)var29.goal() / var30.outputCount()) * var30.main().perCraft();
                    var21 = Double.isNaN(var17) ? Double.NaN : var17 * var29.goal();
                    var23 = DragonCalc.coins(var24) + " " + var30.main().name() + " in " + CraftOrders.orders(var30, var29, var14) + " order(s)";
                } else {
                    var21 = CraftMacro.estimate(var30, var15 * var30.main().perCraft());
                    var23 = "orders of "
                        + String.format(Locale.ROOT, "%,d", var15 * var30.main().perCraft())
                        + " "
                        + var30.main().name()
                        + (var29.amountMode == 2 ? " up to " + var29.pursePercent + "% of purse" : " until broke");
                }

                var12 = var23
                    + " · "
                    + (var16 ? "flip→sack" : "claim")
                    + (Double.isNaN(var21) ? "" : " · " + DragonCalc.signed(var21) + (var29.goal() > 0 ? " total" : "/order") + " · " + CraftScreen.ppiText(var17))
                    + (
                        var10 != null && var10.raw() != var30.raw() && !Double.isNaN(var19)
                            ? " (" + (var29.fromRaw ? "direct " : "raw ") + CraftScreen.ppiText(var19) + ")"
                            : ""
                    );
                if (!Double.isNaN(var21)) {
                    var13 = var21 >= 0.0 ? -8070750 : -1863536;
                }
            }

            var1.text(s.font(), s.font().plainSubstrByWidth(var12, s.qw - 24), s.qx + 20, var8 + 34, var13, false);
        }
    }
}
