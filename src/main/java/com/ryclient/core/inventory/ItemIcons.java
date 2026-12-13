package com.ryclient.core.inventory;

import com.ryclient.core.data.Sheet;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemIcons {
    private static final String BASE = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
    private static final Map<String, ItemStack> ICONS = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> LOADING = new ConcurrentHashMap<>();
    private static final ItemStack PLACEHOLDER = new ItemStack(Items.PAPER);
    private static final Pattern MODEL = Pattern.compile("ItemModel:\"([a-z0-9_:./-]+)\"");
    private static final Map<String, String> LEGACY = com.ryclient.core.data.Sheet.map("item_aliases");
    private static final String[] DYES = new String[]{
        "ink_sac",
        "red_dye",
        "green_dye",
        "cocoa_beans",
        "lapis_lazuli",
        "purple_dye",
        "cyan_dye",
        "light_gray_dye",
        "gray_dye",
        "pink_dye",
        "lime_dye",
        "yellow_dye",
        "light_blue_dye",
        "magenta_dye",
        "orange_dye",
        "bone_meal"
    };

    private ItemIcons() {
    }

    public static ItemStack get(String var0) {
        ItemStack var1 = ICONS.get(var0);
        if (var1 != null) {
            return var1;
        } else {
            if (LOADING.putIfAbsent(var0, true) == null) {
                load(var0);
            }

            return PLACEHOLDER;
        }
    }

    private static void load(String var0) {
        HttpRequest var1 = HttpRequest.newBuilder(
                URI.create("https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/" + var0 + ".json")
            )
            .timeout(Duration.ofSeconds(15L))
            .header("User-Agent", "RyClient")
            .GET()
            .build();
        HTTP.sendAsync(var1, BodyHandlers.ofString()).thenAccept(var1x -> {
            if (var1x.statusCode() == 200) {
                JsonObject var2 = JsonParser.parseString(var1x.body()).getAsJsonObject();
                String var3 = var2.has("nbttag") ? var2.get("nbttag").getAsString() : "";
                Item var4 = null;
                Matcher var5 = MODEL.matcher(var3);
                if (var5.find()) {
                    var4 = lookup(var5.group(1));
                }

                if (var4 == null && var2.has("itemid")) {
                    String var6 = var2.get("itemid").getAsString().replace("minecraft:", "");
                    int var7 = var2.has("damage") ? var2.get("damage").getAsInt() : 0;
                    if (var6.equals("dye") && var7 >= 0 && var7 < DYES.length) {
                        var6 = DYES[var7];
                    } else if (var6.equals("coal") && var7 == 1) {
                        var6 = "charcoal";
                    } else {
                        var6 = LEGACY.getOrDefault(var6, var6);
                    }

                    var4 = lookup(var6);
                }

                if (var4 == null) {
                    var4 = Items.PAPER;
                }

                ItemStack var9 = new ItemStack(var4);
                if (var3.contains("ench:")) {
                    var9.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                }

                ICONS.put(var0, var9);
            }
        }).exceptionally(var0x -> null);
    }

    private static Item lookup(String var0) {
        Identifier var1 = Identifier.tryParse(var0.contains(":") ? var0 : "minecraft:" + var0);
        if (var1 != null && BuiltInRegistries.ITEM.containsKey(var1)) {
            Item var2 = BuiltInRegistries.ITEM.getValue(var1);
            return var2 == Items.AIR ? null : var2;
        } else {
            return null;
        }
    }
}
