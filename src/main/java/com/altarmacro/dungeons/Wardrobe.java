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
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class Wardrobe {
    public static final int MAX_SLOT = 27;
    private static final Pattern PAGE = Pattern.compile("\\((\\d+)/(\\d+)\\)");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hearth-wardrobe.json");
    private static final Map<Integer, ItemStack[]> PIECES = new HashMap<>();
    private static final Map<Integer, String> STATUS = new HashMap<>();
    private static boolean loaded;
    private static boolean dirty;
    private static int target = -1;
    private static int phase;
    private static int ticks;
    private static int wait;
    private static boolean closeAfter;
    private static final Map<Integer, Boolean> WAS_DOWN = new HashMap<>();
    private static MacroConfig.WdBind linking;
    private static int linkTicks;
    private static boolean linkSawMenu;

    private Wardrobe() {
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    public static boolean active() {
        return phase != 0;
    }

    public static ItemStack[] pieces(int var0) {
        load();
        return PIECES.get(var0);
    }

    public static String status(int var0) {
        return STATUS.getOrDefault(var0, "");
    }

    public static void swap(Minecraft var0, int var1) {
        if (var0.player != null && var0.getConnection() != null) {
            if (HandsOff.macroRunning()) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Wardrobe swap skipped: a macro is running.");
            } else if (var1 >= 1 && var1 <= 27) {
                target = var1;
                phase = 1;
                ticks = 0;
                wait = 0;
                closeAfter = cfg().wardrobeAutoClose;
                if (!wardrobeOpen(var0)) {
                    var0.getConnection().sendCommand("wd");
                }
            }
        }
    }

    private static boolean wardrobeOpen(Minecraft var0) {
        AbstractContainerScreen var1 = InventoryHelper.containerScreen(var0);
        if (var1 == null) {
            return false;
        } else {
            String var2 = ChatFormatting.stripFormatting(var1.getTitle().getString());
            if (var2 == null) {
                return false;
            } else {
                String var3 = var2.toLowerCase(Locale.ROOT);
                return var3.startsWith("wardrobe") || var3.contains("armor sets");
            }
        }
    }

    public static MacroConfig.WdBind linking() {
        return linking;
    }

    public static void startLink(Minecraft var0, MacroConfig.WdBind var1) {
        if (var0.player != null && var0.getConnection() != null) {
            linking = var1;
            linkTicks = 0;
            linkSawMenu = false;
            phase = 0;
            var0.gui.setScreen(null);
            var0.getConnection().sendCommand("wd");
            AltarMacro.say(var0, ChatFormatting.GOLD, "Click the wardrobe slot to link to " + Ui.keyName(var1.key) + ".");
        }
    }

    private static void linkTick(Minecraft var0) {
        if (linking != null) {
            if (wardrobeOpen(var0)) {
                linkSawMenu = true;
            } else if (linkSawMenu || ++linkTicks > 100) {
                AltarMacro.say(var0, ChatFormatting.GRAY, linkSawMenu ? "Linking cancelled." : "Wardrobe didn't open, linking cancelled.");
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
                                    if (linking != null && wardrobeOpen(var0)) {
                                        int var7 = hoveredSet(var0, var4);
                                        String var8 = var7 > 0
                                            ? "Click to link " + Ui.keyName(linking.key) + " to slot " + var7
                                            : "Click a wardrobe slot to link it to " + Ui.keyName(linking.key);
                                        Font var9 = var0.font;
                                        int var10 = var9.width(var8) + 24;
                                        int var11 = (var2x.width - var10) / 2;
                                        byte var12 = 8;
                                        var3x.nextStratum();
                                        GuiUtil.roundedPanel(var3x, var11, var12, var10, 20, 10, -535292904, Theme.accent());
                                        var3x.text(var9, var8, var11 + 12, var12 + 6, -724230, false);
                                    }
                                }
                            );
                    }
                }
            );
    }

    private static int hoveredSet(Minecraft var0, AbstractContainerScreen<?> var1) {
        Slot var2 = Recorder.hoveredSlot(var1);
        int[] var3 = page(var0);
        return var2 != null && var3 != null && !(var2.container instanceof Inventory) && var2.index < 45 ? (var3[0] - 1) * 9 + var2.index % 9 + 1 : -1;
    }

    private static boolean linkClick(Minecraft var0, AbstractContainerScreen<?> var1) {
        if (linking != null && wardrobeOpen(var0)) {
            int var2 = hoveredSet(var0, var1);
            if (var2 < 1) {
                return false;
            } else {
                linking.set = var2;
                AltarMacroClient.config().save();
                AltarMacro.say(var0, ChatFormatting.GREEN, Ui.keyName(linking.key) + " now swaps to wardrobe slot " + var2 + ".");
                GuiUtil.clickSound();
                linking = null;
                if (var0.player != null) {
                    var0.player.closeContainer();
                }

                AltarMacroClient.openPageLater(Tabs.Tab.DUNGEONS);
                return true;
            }
        } else {
            return false;
        }
    }

    private static int[] page(Minecraft var0) {
        AbstractContainerScreen var1 = InventoryHelper.containerScreen(var0);
        if (var1 == null) {
            return null;
        } else {
            String var2 = ChatFormatting.stripFormatting(var1.getTitle().getString());
            if (var2 == null) {
                return null;
            } else {
                Matcher var3 = PAGE.matcher(var2);
                return var3.find() ? new int[]{Integer.parseInt(var3.group(1)), Integer.parseInt(var3.group(2))} : new int[]{1, 1};
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (wardrobeOpen(var0)) {
            capture(var0);
        } else if (dirty) {
            save();
        }

        linkTick(var0);
        keys(var0);
        if (phase != 0) {
            if (++ticks > 100) {
                AltarMacro.say(var0, ChatFormatting.RED, "Wardrobe didn't open, swap cancelled.");
                phase = 0;
            } else if (wait > 0) {
                wait--;
            } else if (phase == 2) {
                if (closeAfter && var0.player != null && var0.gui.screen() != null && wardrobeOpen(var0)) {
                    var0.player.closeContainer();
                }

                phase = 0;
            } else if (wardrobeOpen(var0)) {
                int[] var1 = page(var0);
                int var2 = (target - 1) / 9 + 1;
                if (var2 > var1[1]) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Wardrobe slot " + target + " isn't unlocked.");
                    phase = 0;
                } else if (var1[0] != var2) {
                    int var6 = InventoryHelper.findContainerSlot(var0, var1[0] < var2 ? "Next Page" : "Previous Page");
                    if (var6 >= 0) {
                        InventoryHelper.click(var0, var6, 0, ContainerInput.PICKUP);
                        wait = 6;
                    }
                } else {
                    int var3 = 36 + (target - 1) % 9;
                    ItemStack var4 = InventoryHelper.slotItem(var0, var3);
                    if (!var4.isEmpty()) {
                        String var5 = InventoryHelper.name(var4).toLowerCase(Locale.ROOT);
                        if (var5.contains("equipped")) {
                            AltarMacro.say(var0, ChatFormatting.GRAY, "Already wearing wardrobe slot " + target + ".");
                        } else if (!var5.contains("empty") && !var5.contains("locked")) {
                            InventoryHelper.click(var0, var3, 0, ContainerInput.PICKUP);
                        } else {
                            AltarMacro.say(var0, ChatFormatting.RED, "Wardrobe slot " + target + " is " + (var5.contains("empty") ? "empty." : "locked."));
                        }

                        phase = 2;
                        wait = 4;
                    }
                }
            }
        }
    }

    private static void keys(Minecraft var0) {
        MacroConfig var1 = AltarMacroClient.config();
        boolean var2 = var1.moduleOn("DUNGEONS") && cfg().wardrobeOn;
        boolean var3 = var0.gui.screen() == null && var0.player != null && linking == null;
        HashMap var4 = new HashMap();

        for (MacroConfig.WdBind var6 : cfg().wardrobeBinds) {
            if (var6.key >= 0 && var6.set >= 1) {
                boolean var7 = InputConstants.isKeyDown(var6.key);
                var4.put(var6.key, var7);
                if (var2 && var3 && var7 && !WAS_DOWN.getOrDefault(var6.key, false) && phase == 0) {
                    swap(var0, var6.set);
                }
            }
        }

        int var8 = cfg().wardrobeMenuKey;
        if (var8 >= 0) {
            boolean var9 = InputConstants.isKeyDown(var8);
            if (var2 && var3 && var9 && !WAS_DOWN.getOrDefault(var8, false) && phase == 0) {
                var0.gui.setScreen(new WardrobeMenuScreen(false));
            }

            var4.put(var8, var9);
        }

        WAS_DOWN.clear();
        WAS_DOWN.putAll(var4);
    }

    private static void capture(Minecraft var0) {
        AbstractContainerScreen var1 = InventoryHelper.containerScreen(var0);
        int[] var2 = page(var0);
        if (var1 != null && var2 != null) {
            NonNullList var3 = var1.getMenu().slots;
            if (var3.size() >= 45) {
                for (int var4 = 0; var4 < 9; var4++) {
                    Slot var5 = (Slot)var3.get(36 + var4);
                    if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty()) {
                        int var6 = (var2[0] - 1) * 9 + var4 + 1;
                        String var7 = InventoryHelper.name(var5.getItem());
                        String var8 = var7.contains(":") ? var7.substring(var7.indexOf(58) + 1).trim() : var7;
                        ItemStack[] var9 = new ItemStack[4];

                        for (int var10 = 0; var10 < 4; var10++) {
                            ItemStack var11 = ((Slot)var3.get(var10 * 9 + var4)).getItem();
                            boolean var12 = BuiltInRegistries.ITEM.getKey(var11.getItem()).getPath().contains("glass_pane")
                                || InventoryHelper.name(var11).toLowerCase(Locale.ROOT).contains("slot ");
                            var9[var10] = !var11.isEmpty() && !var12 ? var11.copy() : ItemStack.EMPTY;
                        }

                        ItemStack[] var13 = PIECES.get(var6);
                        if (var13 == null || !same(var13, var9) || !var8.equals(STATUS.get(var6))) {
                            dirty = true;
                        }

                        PIECES.put(var6, var9);
                        STATUS.put(var6, var8);
                    }
                }
            }
        }
    }

    private static boolean same(ItemStack[] var0, ItemStack[] var1) {
        for (int var2 = 0; var2 < 4; var2++) {
            if (!ItemStack.matches(var0[var2], var1[var2])) {
                return false;
            }
        }

        return true;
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

                    JsonObject var1 = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
                    RegistryOps<JsonElement> var2 = var0.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);

                    for (String var4 : var1.keySet()) {
                        JsonObject var5 = var1.getAsJsonObject(var4);
                        int var6 = Integer.parseInt(var4);
                        ItemStack[] var7 = new ItemStack[4];
                        JsonArray var8 = var5.getAsJsonArray("items");

                        for (int var9 = 0; var9 < 4; var9++) {
                            JsonElement var10 = var8.get(var9);
                            var7[var9] = var10.isJsonNull() ? ItemStack.EMPTY : ItemStack.CODEC.parse(var2, var10).result().orElse(ItemStack.EMPTY);
                        }

                        PIECES.putIfAbsent(var6, var7);
                        if (var5.has("status")) {
                            STATUS.putIfAbsent(var6, var5.get("status").getAsString());
                        }
                    }
                } catch (Exception var111) {
                    AltarMacroClient.LOGGER.warn("Couldn't read {}", FILE, var111);
                }
            }
        }
    }

    private static void save() {
        dirty = false;
        Minecraft var0 = Minecraft.getInstance();
        if (var0.level != null) {
            try {
                load();
                RegistryOps var1 = var0.level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
                JsonObject var2 = new JsonObject();

                for (Entry var4 : PIECES.entrySet()) {
                    JsonObject var5 = new JsonObject();
                    JsonArray var6 = new JsonArray();

                    for (ItemStack var10 : (ItemStack[])var4.getValue()) {
                        if (var10 != null && !var10.isEmpty()) {
                            var6.add((JsonElement)ItemStack.CODEC.encodeStart(var1, var10).result().orElse(JsonNull.INSTANCE));
                        } else {
                            var6.add(JsonNull.INSTANCE);
                        }
                    }

                    var5.add("items", var6);
                    var5.addProperty("status", STATUS.getOrDefault(var4.getKey(), ""));
                    var2.add(String.valueOf(var4.getKey()), var5);
                }

                Files.writeString(FILE, var2.toString());
            } catch (Exception var111) {
                AltarMacroClient.LOGGER.warn("Couldn't write {}", FILE, var111);
            }
        }
    }
}
