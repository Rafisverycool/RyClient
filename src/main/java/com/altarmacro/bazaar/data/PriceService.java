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
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class PriceService {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
    private static final Map<String, PriceService.Price> PRICES = new ConcurrentHashMap<>();
    private static volatile long fetchedAt = 0L;

    private PriceService() {
    }

    public static boolean fresh() {
        return System.currentTimeMillis() - fetchedAt < 300000L;
    }

    public static void put(String var0, double var1, double var3) {
        PRICES.put(var0, new PriceService.Price(var1, var3));
    }

    public static PriceService.Price get(String var0) {
        return PRICES.get(var0);
    }

    public static CompletableFuture<List<String>> refresh(Collection<String> var0) {
        CopyOnWriteArrayList var1 = new CopyOnWriteArrayList();
        ArrayList<CompletableFuture<?>> var2 = new ArrayList<>();

        for (String var4 : var0) {
            HttpRequest var5 = HttpRequest.newBuilder(URI.create("https://sky.coflnet.com/api/item/price/" + var4 + "/current"))
                .timeout(Duration.ofSeconds(15L))
                .header("User-Agent", "altar-macro")
                .GET()
                .build();
            var2.add(HTTP.sendAsync(var5, BodyHandlers.ofString()).thenAccept(var2x -> {
                try {
                    JsonObject var3 = JsonParser.parseString(var2x.body()).getAsJsonObject();
                    PRICES.put(var4, new PriceService.Price(var3.get("sell").getAsDouble(), var3.get("buy").getAsDouble()));
                } catch (Exception var41) {
                    var1.add(var4);
                }
            }).exceptionally(var2x -> {
                var1.add(var4);
                return null;
            }));
        }

        return CompletableFuture.allOf(var2.toArray(new CompletableFuture[0])).thenApply(var1xx -> {
            fetchedAt = System.currentTimeMillis();
            return var1;
        });
    }

    public static List<String> allIds(MacroConfig var0) {
        ArrayList var1 = new ArrayList<>(List.of("ESSENCE_DRAGON"));

        for (String var5 : DragonCalc.TYPES) {
            var1.add(DragonCalc.fragmentId(var5));
        }

        for (MacroConfig.Drop var8 : var0.calc.bonusDrops) {
            if (!var8.id.equals("FRAGMENT") && !var1.contains(var8.id)) {
                var1.add(var8.id);
            }
        }

        if (!var1.contains("DRAGON_CLAW")) {
            var1.add("DRAGON_CLAW");
        }

        if (var0.craft != null && var0.craft.items != null) {
            for (MacroConfig.CraftItem var9 : var0.craft.items) {
                if (!var1.contains(var9.target)) {
                    var1.add(var9.target);
                }
            }
        }

        return var1;
    }

    public static double valueByName(String var0, MacroConfig var1) {
        String var2 = var0.toLowerCase(Locale.ROOT);
        if (var2.contains("dragon essence")) {
            return value("ESSENCE_DRAGON", true);
        } else if (var2.contains("ritual residue")) {
            return value("RITUAL_RESIDUE", true);
        } else if (var2.contains("summoning eye")) {
            return value("SUMMONING_EYE", true);
        } else if (var2.contains("dragon horn")) {
            return value("DRAGON_HORN", true);
        } else if (var2.contains("dragon claw")) {
            return value("DRAGON_CLAW", true);
        } else {
            for (String var6 : DragonCalc.TYPES) {
                String var7 = var6.toLowerCase(Locale.ROOT) + " dragon ";
                if (var2.contains(var7)) {
                    if (var2.contains("fragment")) {
                        return value(DragonCalc.fragmentId(var6), true);
                    }

                    for (String var11 : DragonCalc.PIECES) {
                        if (var2.contains(var11.toLowerCase(Locale.ROOT))) {
                            double var12 = value(DragonCalc.fragmentId(var6), false);
                            Integer var14 = var1.calc.fragmentsPerPiece.get(var11);
                            return !(var12 < 0.0) && var14 != null ? var12 * var14.intValue() : -1.0;
                        }
                    }
                }
            }

            return -1.0;
        }
    }

    private static double value(String var0, boolean var1) {
        PriceService.Price var2 = PRICES.get(var0);
        if (var2 == null) {
            return -1.0;
        } else {
            return var1 ? var2.buy() : var2.sell();
        }
    }

    public record Price(double sell, double buy) {
    }
}
