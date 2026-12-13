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


import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;

public final class RecipeService {
    private static final String BASE = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
    private static final Map<String, CompletableFuture<RecipeService.Plan>> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, RecipeService.Requirement> REQUIREMENTS = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<RecipeService.Layout>> LAYOUTS = new ConcurrentHashMap<>();
    private static final String[] KEYS = new String[]{"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"};
    private static final int[] GRID = new int[]{10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final Map<String, CompletableFuture<RecipeService.Plan>> RAW_CACHE = new ConcurrentHashMap<>();

    private RecipeService() {
    }

    public static CompletableFuture<RecipeService.Plan> plan(String var0) {
        String var1 = var0.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        CompletableFuture var2 = CACHE.computeIfAbsent(var1, RecipeService::load);
        var2.whenComplete((var2xx, var3) -> {
            if (var3 != null) {
                CACHE.remove(var1, var2);
            }
        });
        return var2;
    }

    public static RecipeService.Plan cached(String var0) {
        CompletableFuture var1 = CACHE.get(var0.trim().toUpperCase(Locale.ROOT));
        return var1 != null && var1.isDone() && !var1.isCompletedExceptionally() ? (RecipeService.Plan)var1.join() : null;
    }

    public static RecipeService.Requirement requirement(String var0) {
        return REQUIREMENTS.get(var0.trim().toUpperCase(Locale.ROOT));
    }

    private static void storeRequirement(String var0, JsonObject var1) {
        String var2 = var1.has("crafttext") ? var1.get("crafttext").getAsString() : "";
        Matcher var3 = Pattern.compile("Requires:?\\s*(.+?)\\s+([IVXLC]+)\\s*$").matcher(var2.trim());
        REQUIREMENTS.put(var0, var3.find() ? new RecipeService.Requirement(var3.group(1).trim(), roman(var3.group(2))) : new RecipeService.Requirement("", 0));
    }

    public static int roman(String var0) {
        int var1 = 0;
        int var2 = 0;

        for (int var3 = var0.length() - 1; var3 >= 0; var3--) {
            byte var4 = switch (var0.charAt(var3)) {
                case 'C' -> 100;
                case 'I' -> 1;
                case 'L' -> 50;
                case 'V' -> 5;
                case 'X' -> 10;
                default -> -1;
            };
            if (var4 < 0) {
                return 0;
            }

            var1 += var4 < var2 ? -var4 : var4;
            var2 = Math.max(var2, var4);
        }

        return var1;
    }

    private static CompletableFuture<RecipeService.Plan> load(String var0) {
        return fetch(var0)
            .thenCompose(
                var1 -> {
                    storeRequirement(var0, var1);
                    JsonObject var2 = craftingRecipe(var1);
                    if (var2 == null) {
                        throw new IllegalStateException("no crafting recipe for " + var0);
                    } else {
                        LinkedHashMap<String, Integer> var3 = new LinkedHashMap<>();

                        for (String var7 : new String[]{"A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3"}) {
                            JsonElement var8 = var2.get(var7);
                            if (var8 != null && !var8.getAsString().isBlank()) {
                                String[] var9 = var8.getAsString().split(":");
                                int var10 = var9.length > 1 ? (int)Double.parseDouble(var9[1]) : 1;
                                var3.merge(var9[0], var10, Integer::sum);
                            }
                        }

                        int var11 = var2.has("count") ? var2.get("count").getAsInt() : 1;
                        String var12 = clean(var1.get("displayname").getAsString());
                        ArrayList<CompletableFuture<?>> var13 = new ArrayList<>();
                        var3.forEach(
                            (var1x, var2x) -> var13.add(
                                fetch(var1x)
                                    .handle(
                                        (var2xxx, var3x) -> new RecipeService.Ingredient(
                                            var1x, var3x == null ? clean(var2xxx.get("displayname").getAsString()) : pretty(var1x), var2x
                                        )
                                    )
                            )
                        );
                        return CompletableFuture.allOf(var13.toArray(new CompletableFuture[0])).thenApply(var4 -> {
                            ArrayList<RecipeService.Ingredient> var5 = new ArrayList<>();

                            for (CompletableFuture var7x : var13) {
                                var5.add((RecipeService.Ingredient)var7x.join());
                            }

                            var5.sort((var0xxx, var1xx) -> Integer.compare(var1xx.perCraft(), var0xxx.perCraft()));
                            return new RecipeService.Plan(var0, var12, var11, var5, List.of());
                        });
                    }
                }
            );
    }

    public static CompletableFuture<RecipeService.Layout> layout(String var0) {
        String var1 = var0.trim().toUpperCase(Locale.ROOT);
        return LAYOUTS.computeIfAbsent(var1, var0x -> fetch(var0x).handle((var0xx, var1x) -> {
            if (var1x != null) {
                return null;
            } else {
                JsonObject var2 = craftingRecipe(var0xx);
                if (var2 == null) {
                    return null;
                } else {
                    String var3 = null;
                    int var4 = -1;
                    ArrayList var5 = new ArrayList();

                    for (int var6 = 0; var6 < KEYS.length; var6++) {
                        JsonElement var7 = var2.get(KEYS[var6]);
                        if (var7 != null && !var7.getAsString().isBlank()) {
                            String[] var8 = var7.getAsString().split(":");
                            int var9 = var8.length > 1 ? (int)Double.parseDouble(var8[1]) : 1;
                            if (var3 != null && (!var3.equals(var8[0]) || var9 != var4)) {
                                return null;
                            }

                            var3 = var8[0];
                            var4 = var9;
                            var5.add(GRID[var6]);
                        }
                    }

                    return var3 == null ? null : new RecipeService.Layout(var3, var4, var5);
                }
            }
        }));
    }

    public static RecipeService.Layout cachedLayout(String var0) {
        CompletableFuture var1 = LAYOUTS.get(var0.trim().toUpperCase(Locale.ROOT));
        return var1 != null && var1.isDone() ? (RecipeService.Layout)var1.getNow(null) : null;
    }

    public static CompletableFuture<RecipeService.Plan> rawPlan(String var0) {
        String var1 = var0.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
        CompletableFuture var2 = RAW_CACHE.computeIfAbsent(var1, RecipeService::loadRaw);
        var2.whenComplete((var2xx, var3) -> {
            if (var3 != null) {
                RAW_CACHE.remove(var1, var2);
            }
        });
        return var2;
    }

    public static RecipeService.Plan cachedRaw(String var0) {
        CompletableFuture var1 = RAW_CACHE.get(var0.trim().toUpperCase(Locale.ROOT));
        return var1 != null && var1.isDone() && !var1.isCompletedExceptionally() ? (RecipeService.Plan)var1.join() : null;
    }

    private static CompletableFuture<RecipeService.Plan> loadRaw(String var0) {
        return plan(var0).thenCompose(var1 -> {
            ConcurrentHashMap<String, Integer> var2 = new ConcurrentHashMap<>();
            ConcurrentHashMap<String, String> var3 = new ConcurrentHashMap<>();
            List var4 = Collections.synchronizedList(new ArrayList());
            ArrayList<CompletableFuture<?>> var5 = new ArrayList<>();

            for (RecipeService.Ingredient var7 : var1.ingredients()) {
                var5.add(expand(var7, var7.perCraft(), 0, List.of(var0), var2, var3, var4));
            }

            return CompletableFuture.allOf(var5.toArray(new CompletableFuture[0])).thenApply(var4xx -> {
                ArrayList<RecipeService.Ingredient> var5x = new ArrayList<>();
                var2.forEach((var2xx, var3xxx) -> var5x.add(new RecipeService.Ingredient(var2xx, var3.getOrDefault(var2xx, pretty(var2xx)), var3xxx)));
                var5x.sort((var0xxx, var1xx) -> Integer.compare(var1xx.perCraft(), var0xxx.perCraft()));
                return new RecipeService.Plan(var1.targetId(), var1.targetName(), var1.outputCount(), var5x, List.copyOf(var4));
            });
        });
    }

    private static CompletableFuture<Void> expand(
        RecipeService.Ingredient var0,
        int var1,
        int var2,
        List<String> var3,
        Map<String, Integer> var4,
        Map<String, String> var5,
        List<RecipeService.Ingredient> var6
    ) {
        var5.put(var0.id(), var0.name());
        if (var2 >= 4) {
            var4.merge(var0.id(), var1, Integer::sum);
            return CompletableFuture.completedFuture(null);
        } else {
            return plan(var0.id())
                .handle((var0x, var1x) -> (RecipeService.Plan)var0x)
                .thenCompose(
                    var7 -> {
                        boolean var8 = var7 != null
                            && var7.outputCount() == 1
                            && var7.ingredients().stream().noneMatch(var2xx -> var3.contains(var2xx.id()) || var2xx.id().equals(var0.id()));
                        if (!var8) {
                            var4.merge(var0.id(), var1, Integer::sum);
                            return CompletableFuture.completedFuture(null);
                        } else {
                            ArrayList var9 = new ArrayList<>(var3);
                            var9.add(var0.id());
                            ArrayList<CompletableFuture<?>> var10 = new ArrayList<>();

                            for (RecipeService.Ingredient var12 : var7.ingredients()) {
                                var10.add(expand(var12, var1 * var12.perCraft(), var2 + 1, var9, var4, var5, var6));
                            }

                            return CompletableFuture.allOf(var10.toArray(new CompletableFuture[0])).thenRun(() -> {
                                synchronized (var6) {
                                    if (var6.stream().noneMatch(var1xxx -> var1xxx.id().equals(var0.id()))) {
                                        var6.add(new RecipeService.Ingredient(var0.id(), var0.name(), 0));
                                    }
                                }
                            });
                        }
                    }
                );
        }
    }

    private static JsonObject craftingRecipe(JsonObject var0) {
        if (var0.has("recipe") && var0.get("recipe").isJsonObject()) {
            return var0.getAsJsonObject("recipe");
        } else {
            if (var0.has("recipes")) {
                for (JsonElement var2 : var0.getAsJsonArray("recipes")) {
                    JsonObject var3 = var2.getAsJsonObject();
                    if (!var3.has("type") || "crafting".equals(var3.get("type").getAsString())) {
                        return var3;
                    }
                }
            }

            return null;
        }
    }

    private static CompletableFuture<JsonObject> fetch(String var0) {
        HttpRequest var1 = HttpRequest.newBuilder(
                URI.create("https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/" + var0 + ".json")
            )
            .timeout(Duration.ofSeconds(15L))
            .header("User-Agent", "altar-macro")
            .GET()
            .build();
        return HTTP.sendAsync(var1, BodyHandlers.ofString()).thenApply(var1x -> {
            if (var1x.statusCode() != 200) {
                throw new IllegalStateException("unknown item id " + var0);
            } else {
                return JsonParser.parseString(var1x.body()).getAsJsonObject();
            }
        });
    }

    private static String clean(String var0) {
        String var1 = ChatFormatting.stripFormatting(var0);
        return var1 == null ? var0 : var1.trim();
    }

    private static String pretty(String var0) {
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

    public record Ingredient(String id, String name, int perCraft) {
    }

    public record Layout(String ingredientId, int perSlot, List<Integer> slots) {
    }

    public record Plan(String targetId, String targetName, int outputCount, List<RecipeService.Ingredient> ingredients, List<RecipeService.Ingredient> stages) {
        public boolean raw() {
            return !this.stages.isEmpty();
        }

        public RecipeService.Ingredient main() {
            return this.ingredients.get(0);
        }

        public int crafts(int var1) {
            return var1 / Math.max(1, this.main().perCraft());
        }
    }

    public record Requirement(String collection, int tier) {
    }
}
