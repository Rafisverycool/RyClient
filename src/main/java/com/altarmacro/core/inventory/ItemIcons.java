package com.altarmacro.core.inventory;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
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
    private static final Map<String, String> LEGACY = Map.ofEntries(
        Map.entry("skull", "player_head"),
        Map.entry("reeds", "sugar_cane"),
        Map.entry("melon", "melon_slice"),
        Map.entry("speckled_melon", "glistering_melon_slice"),
        Map.entry("carrot_item", "carrot"),
        Map.entry("potato_item", "potato"),
        Map.entry("nether_stalk", "nether_wart"),
        Map.entry("snow_ball", "snowball"),
        Map.entry("web", "cobweb"),
        Map.entry("red_flower", "poppy"),
        Map.entry("yellow_flower", "dandelion"),
        Map.entry("lit_pumpkin", "jack_o_lantern"),
        Map.entry("raw_fish", "cod"),
        Map.entry("cooked_fish", "cooked_cod"),
        Map.entry("fish", "cod"),
        Map.entry("log", "oak_log"),
        Map.entry("log2", "acacia_log"),
        Map.entry("wool", "white_wool"),
        Map.entry("leaves", "oak_leaves"),
        Map.entry("sapling", "oak_sapling"),
        Map.entry("stained_clay", "terracotta"),
        Map.entry("hard_clay", "terracotta"),
        Map.entry("mycel", "mycelium"),
        Map.entry("quartz_ore", "nether_quartz_ore"),
        Map.entry("netherbrick", "nether_brick"),
        Map.entry("enchanted_book", "enchanted_book"),
        Map.entry("record_13", "music_disc_13"),
        Map.entry("ink_sack", "ink_sac"),
        Map.entry("mushroom_soup", "mushroom_stew"),
        Map.entry("grass", "grass_block"),
        Map.entry("waterlily", "lily_pad"),
        Map.entry("trap_door", "oak_trapdoor"),
        Map.entry("wooden_door", "oak_door"),
        Map.entry("boat", "oak_boat"),
        Map.entry("fireworks", "firework_rocket"),
        Map.entry("firework_charge", "firework_star"),
        Map.entry("redstone_lamp", "redstone_lamp"),
        Map.entry("golden_rail", "powered_rail"),
        Map.entry("double_plant", "sunflower")
    );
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
            .header("User-Agent", "altar-macro")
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
