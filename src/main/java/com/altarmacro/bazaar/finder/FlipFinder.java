package com.altarmacro.bazaar.finder;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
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


import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

public final class FlipFinder {
    public static final String[] VOLUME_NAMES = new String[]{"Any volume", "≥ 1k / week", "≥ 10k / week", "≥ 100k / week", "≥ 1m / week", "Custom…"};
    public static final long[] VOLUMES = new long[]{0L, 1000L, 10000L, 100000L, 1000000L, -1L};
    public static final int CUSTOM = 5;
    public static final String[] SORT_NAMES = new String[]{"Profit per item", "Profit per week", "Margin %", "Volume"};
    private static volatile List<FlipFinder.Flip> flips = List.of();
    private static final AtomicInteger done = new AtomicInteger();
    private static final AtomicInteger total = new AtomicInteger();
    private static volatile boolean scanning = false;
    private static volatile long scannedAt = 0L;
    private static CompletableFuture<Void> current = CompletableFuture.completedFuture(null);

    private FlipFinder() {
    }

    public static List<FlipFinder.Flip> flips() {
        return flips;
    }

    public static boolean scanning() {
        return scanning;
    }

    public static String progress() {
        return done.get() + "/" + total.get();
    }

    private static boolean candidate(String var0) {
        return var0.startsWith("ENCHANTED_")
            || var0.endsWith("_BLOCK")
            || var0.endsWith("_GEM") && (var0.startsWith("FINE_") || var0.startsWith("FLAWLESS_") || var0.startsWith("PERFECT_"));
    }

    public static synchronized CompletableFuture<Void> scan(boolean var0) {
        if (scanning) {
            return current;
        } else if (!var0 && System.currentTimeMillis() - scannedAt < 120000L && !flips.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        } else {
            scanning = true;
            CompletableFuture var1 = new CompletableFuture();
            current = var1;
            BazaarCatalog.refresh().whenComplete((var1xx, var2) -> {
                if (var2 == null && var1xx != null) {
                    ArrayList var3 = new ArrayList();

                    for (BazaarCatalog.Product var5 : var1xx) {
                        if (candidate(var5.id())) {
                            var3.add(var5.id());
                        }
                    }

                    done.set(0);
                    total.set(var3.size());
                    ArrayList<CompletableFuture<?>> var9 = new ArrayList<>();

                    for (int var10 = 0; var10 < 8; var10++) {
                        CompletableFuture var6 = CompletableFuture.completedFuture(null);

                        for (int var7 = var10; var7 < var3.size(); var7 += 8) {
                            String var8 = (String)var3.get(var7);
                            var6 = var6.thenCompose(var1xxx -> RecipeService.plan(var8).handle((var0xxx, var1xxxx) -> {
                                done.incrementAndGet();
                                return null;
                            }));
                        }

                        var9.add(var6);
                    }

                    CompletableFuture.allOf(var9.toArray(new CompletableFuture[0])).whenComplete((var2x, var3xx) -> {
                        rebuild(var3);
                        scannedAt = System.currentTimeMillis();
                        scanning = false;
                        var1.complete(null);
                    });
                } else {
                    scanning = false;
                    var1.complete(null);
                }
            });
            return var1;
        }
    }

    public static List<FlipFinder.Flip> bestWeekly(MacroConfig.CraftFlip var0) {
        boolean var1 = var0.flipVolume == 5;
        long var2 = var1 ? var0.flipCustomVolume : VOLUMES[Math.max(0, Math.min(VOLUMES.length - 1, var0.flipVolume))];
        long var4 = var1 ? var0.flipMaxCost : 0L;
        ArrayList var6 = new ArrayList();

        for (FlipFinder.Flip var8 : flips) {
            if (var8.profitPerItem() > 0.0 && var8.volume() >= var2 && (var4 <= 0L || var8.costPerItem() <= var4)) {
                var6.add(var8);
            }
        }

        var6.sort(Comparator.comparingDouble(FlipFinder.Flip::weekly).reversed());
        return var6;
    }

    public static void rebuild(List<String> var0) {
        ArrayList var1 = new ArrayList();

        for (String var3 : var0) {
            RecipeService.Plan var4 = RecipeService.cached(var3);
            BazaarCatalog.Stats var5 = BazaarCatalog.stats(var3);
            if (var4 != null && var5 != null && !(var5.instaBuy() <= 0.0)) {
                double var6 = 0.0;
                long var8 = Long.MAX_VALUE;
                boolean var10 = true;

                for (RecipeService.Ingredient var12 : var4.ingredients()) {
                    BazaarCatalog.Stats var13 = BazaarCatalog.stats(var12.id());
                    if (var13 == null || var13.instaSell() <= 0.0) {
                        var10 = false;
                        break;
                    }

                    var6 += var12.perCraft() * var13.instaSell();
                    var8 = Math.min(var8, var13.soldWeek() / Math.max(1, var12.perCraft()));
                }

                if (var10 && !var4.ingredients().isEmpty()) {
                    int var20 = Math.max(1, var4.outputCount());
                    double var21 = var6 / var20;
                    double var14 = var5.instaBuy();
                    double var16 = var14 * 0.9875 - var21;
                    long var18 = Math.min(var5.boughtWeek(), var8 * var20);
                    var1.add(new FlipFinder.Flip(var3, var4.targetName(), var4, var14, var21, var16, var18, var5.boughtWeek()));
                }
            }
        }

        flips = Collections.unmodifiableList(var1);
    }

    public record Flip(
        String id, String name, RecipeService.Plan plan, double sellPrice, double costPerItem, double profitPerItem, long volume, long itemBoughtWeek
    ) {
        public double margin() {
            return this.costPerItem <= 0.0 ? 0.0 : this.profitPerItem / this.costPerItem * 100.0;
        }

        public double weekly() {
            return this.profitPerItem * this.volume;
        }
    }
}
