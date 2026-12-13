package com.altarmacro.bazaar.data;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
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


import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class BazaarCatalog {
    private static final Map<String, BazaarCatalog.Stats> STATS = new ConcurrentHashMap<>();
    private static volatile long statsAt = 0L;
    private static volatile List<BazaarCatalog.Product> products = List.of();
    private static CompletableFuture<List<BazaarCatalog.Product>> loading;

    public static BazaarCatalog.Stats stats(String var0) {
        return STATS.get(var0);
    }

    public static CompletableFuture<List<BazaarCatalog.Product>> refresh() {
        return System.currentTimeMillis() - statsAt <= 120000L && !products.isEmpty() ? CompletableFuture.completedFuture(products) : fetch();
    }

    private BazaarCatalog() {
    }

    public static List<BazaarCatalog.Product> products() {
        return products;
    }

    public static synchronized CompletableFuture<List<BazaarCatalog.Product>> load() {
        return !products.isEmpty() ? CompletableFuture.completedFuture(products) : fetch();
    }

    private static synchronized CompletableFuture<List<BazaarCatalog.Product>> fetch() {
        if (loading != null) {
            return loading;
        } else {
            HttpRequest var0 = HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/skyblock/bazaar"))
                .timeout(Duration.ofSeconds(20L))
                .header("User-Agent", "altar-macro")
                .GET()
                .build();
            loading = HttpClient.newHttpClient()
                .sendAsync(var0, BodyHandlers.ofString())
                .thenApply(
                    var0x -> {
                        ArrayList<BazaarCatalog.Product> var1 = new ArrayList<>();
                        JsonObject var2 = JsonParser.parseString(var0x.body()).getAsJsonObject().getAsJsonObject("products");

                        for (String var4 : var2.keySet()) {
                            var1.add(new BazaarCatalog.Product(var4, pretty(var4)));

                            try {
                                JsonObject var5 = var2.getAsJsonObject(var4).getAsJsonObject("quick_status");
                                BazaarCatalog.Stats var6 = new BazaarCatalog.Stats(
                                    var5.get("sellPrice").getAsDouble(),
                                    var5.get("buyPrice").getAsDouble(),
                                    var5.get("sellMovingWeek").getAsLong(),
                                    var5.get("buyMovingWeek").getAsLong()
                                );
                                STATS.put(var4, var6);
                                if (var6.instaSell() > 0.0 && var6.instaBuy() > 0.0) {
                                    PriceService.put(var4, var6.instaSell(), var6.instaBuy());
                                }
                            } catch (Exception var7) {
                            }
                        }

                        statsAt = System.currentTimeMillis();
                        var1.sort((var0xx, var1x) -> var0xx.name().compareToIgnoreCase(var1x.name()));
                        products = Collections.unmodifiableList(var1);
                        return products;
                    }
                );
            loading.whenComplete((var0x, var1) -> {
                synchronized (BazaarCatalog.class) {
                    loading = null;
                }
            });
            return loading;
        }
    }

    public static List<BazaarCatalog.Product> search(String var0, int var1) {
        String var2 = var0.trim().toLowerCase(Locale.ROOT);
        ArrayList<BazaarCatalog.Product> var3 = new ArrayList<>();
        if (var2.isEmpty()) {
            return var3;
        } else {
            for (BazaarCatalog.Product var5 : products) {
                if (var5.name().toLowerCase(Locale.ROOT).contains(var2) || var5.id().toLowerCase(Locale.ROOT).contains(var2.replace(' ', '_'))) {
                    var3.add(var5);
                }
            }

            var3.sort((var0x, var1x) -> {
                boolean var2x = var0x.id().startsWith("ENCHANTED_");
                boolean var3x = var1x.id().startsWith("ENCHANTED_");
                if (var2x != var3x) {
                    return var2x ? -1 : 1;
                } else {
                    return Integer.compare(var0x.name().length(), var1x.name().length());
                }
            });
            return (List<BazaarCatalog.Product>)(var3.size() > var1 ? var3.subList(0, var1) : var3);
        }
    }

    public static String pretty(String var0) {
        StringBuilder var1 = new StringBuilder();

        for (String var5 : var0.toLowerCase(Locale.ROOT).split("_")) {
            if (!var5.isEmpty()) {
                if (!var1.isEmpty()) {
                    var1.append(' ');
                }

                var1.append(Character.toUpperCase(var5.charAt(0))).append(var5.substring(1));
            }
        }

        return var1.toString();
    }

    public record Product(String id, String name) {
    }

    public record Stats(double instaSell, double instaBuy, long soldWeek, long boughtWeek) {
    }
}
