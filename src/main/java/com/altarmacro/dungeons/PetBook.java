package com.altarmacro.dungeons;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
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


import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class PetBook {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hearth-pets.json");
    private static final Pattern PAGE = Pattern.compile("\\((\\d+)/(\\d+)\\)");
    private static final Map<String, PetBook.Pet> PETS = new LinkedHashMap<>();
    private static boolean loaded;
    private static boolean dirty;

    private PetBook() {
    }

    public static List<PetBook.Pet> pets() {
        load();
        ArrayList var0 = new ArrayList<>(PETS.values());
        var0.sort(Comparator.comparingInt(PetBook.Pet::order));
        return var0;
    }

    public static String key(ItemStack var0) {
        String var1 = PetsScreen.petName(var0).getString().trim();
        String var2 = PetsScreen.rarity(var0);
        return !var2.isEmpty() && !var1.isEmpty() ? var2 + " " + var1 : var1;
    }

    public static boolean shown(String var0) {
        MacroConfig.DungeonsCfg var1 = AltarMacroClient.config().dungeons;
        if (!var1.petLists.isEmpty() && var1.petList >= 0) {
            MacroConfig.PetList var2 = var1.petLists.get(Math.min(var1.petLists.size() - 1, var1.petList));

            return switch (var2.mode) {
                case 1 -> var2.pets.contains(var0);
                case 2 -> !var2.pets.contains(var0);
                default -> true;
            };
        } else {
            return true;
        }
    }

    public static void tick(Minecraft var0) {
        if (var0.player != null && var0.gui.screen() != null && var0.player.containerMenu != var0.player.inventoryMenu) {
            String var1 = ChatFormatting.stripFormatting(var0.gui.screen().getTitle().getString());
            if (var1 != null) {
                String var2 = var1.toLowerCase(Locale.ROOT);
                if (var2.contains("pets") && !var2.contains("preview")) {
                    load();
                    Matcher var3 = PAGE.matcher(var1);
                    int var4 = var3.find() ? Integer.parseInt(var3.group(1)) : 1;

                    for (Slot var6 : var0.player.containerMenu.slots) {
                        if (!(var6.container instanceof Inventory)) {
                            ItemStack var7 = var6.getItem();
                            if (PetsScreen.isPet(var7)) {
                                String var8 = key(var7);
                                if (!var8.isEmpty()) {
                                    int var9 = var4 * 1000 + var6.index;
                                    PetBook.Pet var10 = PETS.get(var8);
                                    if (var10 == null || var10.order() != var9 || !ItemStack.matches(var10.item(), var7)) {
                                        PETS.put(var8, new PetBook.Pet(var8, var7.copy(), var9));
                                        dirty = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (dirty) {
            save();
        }
    }

    private static void load() {
        if (!loaded) {
            Minecraft var0 = Minecraft.getInstance();
            if (var0.level != null) {
                loaded = true;

                try {
                    if (!Files.exists(FILE)) {
                        return;
                    }

                    RegistryOps<JsonElement> var1 = var0.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                    JsonObject var2 = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
                    if (!var2.has("pets")) {
                        return;
                    }

                    for (JsonElement var4 : var2.getAsJsonArray("pets")) {
                        JsonObject var5 = var4.getAsJsonObject();
                        ItemStack var6 = ItemStack.CODEC.parse(var1, var5.get("item")).result().orElse(ItemStack.EMPTY);
                        if (!var6.isEmpty()) {
                            String var7 = key(var6);
                            if (!var7.isEmpty()) {
                                if (!var5.get("name").getAsString().equals(var7)) {
                                    dirty = true;
                                }

                                PETS.putIfAbsent(var7, new PetBook.Pet(var7, var6, var5.get("order").getAsInt()));
                            }
                        }
                    }
                } catch (Exception var81) {
                    AltarMacroClient.LOGGER.warn("Couldn't read {}", FILE, var81);
                }
            }
        }
    }

    private static void save() {
        dirty = false;
        Minecraft var0 = Minecraft.getInstance();
        if (var0.level != null) {
            try {
                RegistryOps var1 = var0.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                JsonArray var2 = new JsonArray();

                for (PetBook.Pet var4 : PETS.values()) {
                    JsonElement var5 = (JsonElement)ItemStack.CODEC.encodeStart(var1, var4.item()).result().orElse(null);
                    if (var5 != null) {
                        JsonObject var6 = new JsonObject();
                        var6.addProperty("name", var4.name());
                        var6.addProperty("order", var4.order());
                        var6.add("item", var5);
                        var2.add(var6);
                    }
                }

                JsonObject var8 = new JsonObject();
                var8.add("pets", var2);
                Files.writeString(FILE, var8.toString());
            } catch (Exception var71) {
                AltarMacroClient.LOGGER.warn("Couldn't write {}", FILE, var71);
            }
        }
    }

    public static void forget() {
        PETS.clear();
        dirty = true;
        save();
    }

    public record Pet(String name, ItemStack item, int order) {
    }
}
