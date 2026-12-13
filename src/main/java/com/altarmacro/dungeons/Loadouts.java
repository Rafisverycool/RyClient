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
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class Loadouts {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hearth-loadouts.json");
    private static final Map<String, Loadouts.Loadout> SEEN = new LinkedHashMap<>();
    private static final Random RANDOM = new Random();
    private static boolean loaded;
    private static boolean dirty;
    private static String target;
    private static int ticks;
    private static int wait;
    private static int pages;
    private static int phase;
    private static boolean found;
    private static MacroConfig.LdBind linking;
    private static int linkTicks;
    private static boolean linkSawMenu;
    private static final Map<Integer, Boolean> WAS_DOWN = new HashMap<>();
    private static int closeIn = -1;

    private Loadouts() {
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    public static List<Loadouts.Loadout> loadouts() {
        load();
        ArrayList var0 = new ArrayList<>(SEEN.values());
        var0.sort(Comparator.comparingInt(Loadouts.Loadout::order));
        return var0;
    }

    public static ItemStack icon(String var0) {
        load();
        Loadouts.Loadout var1 = SEEN.get(var0);
        return var1 == null ? ItemStack.EMPTY : var1.item();
    }

    public static boolean busy() {
        return phase != 0;
    }

    public static MacroConfig.LdBind linking() {
        return linking;
    }

    static boolean menuOpen(Minecraft var0) {
        if (var0.player != null && var0.gui.screen() != null && var0.player.containerMenu != var0.player.inventoryMenu) {
            String var1 = ChatFormatting.stripFormatting(var0.gui.screen().getTitle().getString());
            if (var1 == null) {
                return false;
            } else {
                String var2 = var1.toLowerCase(Locale.ROOT);
                return var2.contains("loadout") && !var2.contains("preview");
            }
        } else {
            return false;
        }
    }

    public static void closeSoon() {
        closeIn = 4 + RANDOM.nextInt(4);
    }

    private static String strip(ItemStack var0) {
        String var1 = ChatFormatting.stripFormatting(var0.getHoverName().getString());
        return var1 == null ? "" : var1.trim();
    }

    public static boolean isLoadout(Slot var0) {
        if (var0.container instanceof Inventory) {
            return false;
        } else {
            int var1 = var0.index % 9;
            int var2 = var0.index / 9;
            return var1 >= 5 && var1 <= 7 && var2 >= 1 && var2 <= 4 ? isLoadout(var0.getItem()) : false;
        }
    }

    private static boolean isLoadout(ItemStack var0) {
        if (var0.isEmpty()) {
            return false;
        } else if (strip(var0).toLowerCase(Locale.ROOT).contains("locked")) {
            return false;
        } else {
            String var1 = BuiltInRegistries.ITEM.getKey(var0.getItem()).getPath();
            if (!var1.contains("glass_pane") && !var1.equals("barrier") && !var1.equals("arrow")) {
                String var2 = strip(var0).toLowerCase(Locale.ROOT);
                return !var2.isEmpty()
                    && !var2.contains("next page")
                    && !var2.contains("previous page")
                    && !var2.equals("close")
                    && !var2.contains("go back")
                    && !var2.startsWith("back");
            } else {
                return false;
            }
        }
    }

    public static void swap(Minecraft var0, String var1) {
        if (var0.player != null && var0.getConnection() != null && var1 != null && !var1.isEmpty()) {
            if (HandsOff.macroRunning()) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Loadout swap skipped: a macro is running.");
            } else {
                target = var1;
                phase = 1;
                ticks = 0;
                wait = 0;
                pages = 0;
                found = false;
                if (!menuOpen(var0)) {
                    var0.getConnection().sendCommand("loadout");
                }
            }
        }
    }

    private static void step(Minecraft var0) {
        if (++ticks > 120) {
            AltarMacro.say(var0, ChatFormatting.RED, "Couldn't find loadout " + target + ".");
            phase = 0;
        } else if (wait > 0) {
            wait--;
        } else if (phase == 2) {
            if (cfg().ldAutoClose && menuOpen(var0)) {
                var0.player.closeContainer();
            }

            phase = 0;
        } else if (menuOpen(var0)) {
            AbstractContainerMenu var1 = var0.player.containerMenu;
            int var2 = -1;
            boolean var3 = true;

            for (Slot var5 : var1.slots) {
                if (!(var5.container instanceof Inventory)) {
                    ItemStack var6 = var5.getItem();
                    if (!var6.isEmpty()) {
                        var3 = false;
                    }

                    String var7 = strip(var6);
                    if (var7.toLowerCase(Locale.ROOT).contains("next page")) {
                        var2 = var5.index;
                    }

                    if (isLoadout(var5) && var7.equals(target)) {
                        if (!found) {
                            found = true;
                            wait = 2 + RANDOM.nextInt(3);
                            return;
                        }

                        var0.gameMode.handleContainerInput(var1.containerId, var5.index, 0, ContainerInput.PICKUP, var0.player);
                        GuiUtil.clickSound();
                        phase = 2;
                        wait = 4 + RANDOM.nextInt(4);
                        return;
                    }
                }
            }

            if (!var3) {
                if (var2 >= 0 && pages < 5) {
                    var0.gameMode.handleContainerInput(var1.containerId, var2, 0, ContainerInput.PICKUP, var0.player);
                    pages++;
                    found = false;
                    wait = 6 + RANDOM.nextInt(3);
                } else {
                    AltarMacro.say(var0, ChatFormatting.RED, "Couldn't find loadout " + target + " in /loadout.");
                    phase = 0;
                }
            }
        }
    }

    public static void startLink(Minecraft var0, MacroConfig.LdBind var1) {
        if (var0.player != null && var0.getConnection() != null) {
            linking = var1;
            linkTicks = 0;
            linkSawMenu = false;
            phase = 0;
            var0.gui.setScreen(null);
            var0.getConnection().sendCommand("loadout");
            AltarMacro.say(var0, ChatFormatting.GOLD, "Click the loadout to link to " + Ui.keyName(var1.key) + ".");
        }
    }

    private static void linkTick(Minecraft var0) {
        if (linking != null) {
            if (menuOpen(var0)) {
                linkSawMenu = true;
            } else if (linkSawMenu || ++linkTicks > 100) {
                AltarMacro.say(var0, ChatFormatting.GRAY, linkSawMenu ? "Linking cancelled." : "/loadout didn't open, linking cancelled.");
                linking = null;
                AltarMacroClient.openPageLater(Tabs.Tab.DUNGEONS);
            }
        }
    }

    public static void install() {
        ScreenEvents.AFTER_INIT
            .register(
                (AfterInit)(var0, var1, var2, var3) -> {
                    if (var1 instanceof AbstractContainerScreen var4) {
                        ScreenMouseEvents.allowMouseClick(var1).register((AllowMouseClick)(var2x, var3x) -> !linkClick(var0, var4));
                        ScreenEvents.afterExtract(var1)
                            .register(
                                (AfterExtract)(var2x, var3x, var4xx, var5, var6) -> {
                                    if (linking != null && menuOpen(var0)) {
                                        Slot var7 = Recorder.hoveredSlot(var4);
                                        boolean var8 = var7 != null && !(var7.container instanceof Inventory) && isLoadout(var7);
                                        String var9 = var8
                                            ? "Click to link " + Ui.keyName(linking.key) + " to " + strip(var7.getItem())
                                            : "Click a loadout to link it to " + Ui.keyName(linking.key);
                                        Font var10 = var0.font;
                                        int var11 = var10.width(var9) + 24;
                                        int var12 = (var2x.width - var11) / 2;
                                        byte var13 = 8;
                                        var3x.nextStratum();
                                        GuiUtil.roundedPanel(var3x, var12, var13, var11, 20, 10, -535292904, Theme.accent());
                                        var3x.text(var10, var9, var12 + 12, var13 + 6, -724230, false);
                                    }
                                }
                            );
                    }
                }
            );
    }

    private static boolean linkClick(Minecraft var0, AbstractContainerScreen<?> var1) {
        if (linking != null && menuOpen(var0)) {
            Slot var2 = Recorder.hoveredSlot(var1);
            if (var2 != null && !(var2.container instanceof Inventory) && isLoadout(var2)) {
                String var3 = strip(var2.getItem());
                if (!var3.toLowerCase(Locale.ROOT).contains("next page") && !var3.toLowerCase(Locale.ROOT).contains("previous page")) {
                    linking.name = var3;
                    AltarMacroClient.config().save();
                    AltarMacro.say(var0, ChatFormatting.GREEN, Ui.keyName(linking.key) + " now swaps to loadout " + var3 + ".");
                    GuiUtil.clickSound();
                    linking = null;
                    if (var0.player != null) {
                        var0.player.closeContainer();
                    }

                    AltarMacroClient.openPageLater(Tabs.Tab.DUNGEONS);
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static void tick(Minecraft var0) {
        if (closeIn >= 0 && --closeIn < 0 && menuOpen(var0)) {
            var0.player.closeContainer();
        }

        if (menuOpen(var0)) {
            capture(var0);
        } else if (dirty) {
            save();
        }

        linkTick(var0);
        keys(var0);
        if (phase != 0) {
            step(var0);
        }
    }

    private static void keys(Minecraft var0) {
        boolean var1 = AltarMacroClient.config().moduleOn("DUNGEONS") && cfg().ldOn;
        boolean var2 = var0.gui.screen() == null && var0.player != null && linking == null && phase == 0 && !Wardrobe.active();
        HashMap var3 = new HashMap();

        for (MacroConfig.LdBind var5 : cfg().ldBinds) {
            if (var5.key >= 0 && !var5.name.isEmpty()) {
                boolean var6 = InputConstants.isKeyDown(var5.key);
                var3.put(var5.key, var6);
                if (var1 && var2 && var6 && !WAS_DOWN.getOrDefault(var5.key, false)) {
                    swap(var0, var5.name);
                }
            }
        }

        int var7 = cfg().ldMenuKey;
        if (var7 >= 0) {
            boolean var8 = InputConstants.isKeyDown(var7);
            if (var1 && var2 && var8 && !WAS_DOWN.getOrDefault(var7, false)) {
                var0.gui.setScreen(new LoadoutMenuScreen(false));
            }

            var3.put(var7, var8);
        }

        WAS_DOWN.clear();
        WAS_DOWN.putAll(var3);
    }

    private static void capture(Minecraft var0) {
        load();

        for (Slot var2 : var0.player.containerMenu.slots) {
            if (!(var2.container instanceof Inventory)) {
                ItemStack var3 = var2.getItem();
                if (isLoadout(var2)) {
                    String var4 = strip(var3);
                    Loadouts.Loadout var5 = SEEN.get(var4);
                    if (var5 == null || var5.order() != var2.index || !ItemStack.matches(var5.item(), var3)) {
                        SEEN.put(var4, new Loadouts.Loadout(var4, var3.copy(), var2.index));
                        dirty = true;
                    }
                }
            }
        }
    }

    public static void forget() {
        SEEN.clear();
        dirty = true;
        save();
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
                    if (!var2.has("loadouts")) {
                        return;
                    }

                    for (JsonElement var4 : var2.getAsJsonArray("loadouts")) {
                        JsonObject var5 = var4.getAsJsonObject();
                        ItemStack var6 = ItemStack.CODEC.parse(var1, var5.get("item")).result().orElse(ItemStack.EMPTY);
                        if (!var6.isEmpty()) {
                            String var7 = var5.get("name").getAsString();
                            int var8 = var5.get("order").getAsInt();
                            if (var8 % 9 >= 5 && var8 % 9 <= 7 && !var7.toLowerCase(Locale.ROOT).contains("locked")) {
                                SEEN.putIfAbsent(var7, new Loadouts.Loadout(var7, var6, var5.get("order").getAsInt()));
                            } else {
                                dirty = true;
                            }
                        }
                    }
                } catch (Exception var91) {
                    AltarMacroClient.LOGGER.warn("Couldn't read {}", FILE, var91);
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

                for (Loadouts.Loadout var4 : SEEN.values()) {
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
                var8.add("loadouts", var2);
                Files.writeString(FILE, var8.toString());
            } catch (Exception var71) {
                AltarMacroClient.LOGGER.warn("Couldn't write {}", FILE, var71);
            }
        }
    }

    public record Loadout(String name, ItemStack item, int order) {
    }
}
