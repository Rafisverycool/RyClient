package com.altarmacro.misc;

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
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterBackground;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AllowKeyPress;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class StorageSearch {
    private static final Field LEFT;
    private static final Field TOP;
    private static final Field IMG_W;
    private static String query;
    private static final Map<ItemStack, String> TEXT;

    private StorageSearch() {
    }

    private static MacroConfig.MiscCfg cfg() {
        return AltarMacroClient.config().misc;
    }

    private static boolean wanted(AbstractContainerScreen<?> var0) {
        MacroConfig var1 = AltarMacroClient.config();
        if (!var1.moduleOn("MISC") || !var1.misc.storageSearch || LEFT == null) {
            return false;
        } else if (var0 instanceof InventoryScreen || var0 instanceof CreativeModeInventoryScreen) {
            return false;
        } else if (var1.misc.searchEveryChest) {
            return true;
        } else {
            String var2 = ChatFormatting.stripFormatting(var0.getTitle().getString());
            if (var2 == null) {
                return false;
            } else {
                String var3 = var2.toLowerCase(Locale.ROOT);
                return var3.contains("storage") || var3.contains("ender chest") || var3.contains("backpack");
            }
        }
    }

    private static int field(Field var0, Object var1) {
        try {
            return var0.getInt(var1);
        } catch (Exception var3) {
            return 0;
        }
    }

    public static void tick(Minecraft var0) {
        if (var0.gui.screen() == null && !query.isEmpty()) {
            query = "";
            TEXT.clear();
        }

        if (TEXT.size() > 2000) {
            TEXT.clear();
        }
    }

    public static void install() {
        ScreenEvents.AFTER_INIT.register((AfterInit)(var0, var1, var2, var3) -> {
            if (var1 instanceof AbstractContainerScreen var4 && wanted(var4)) {
                int var5 = field(LEFT, var4);
                int var6 = field(TOP, var4);
                int var7 = field(IMG_W, var4);
                EditBox var8 = new EditBox(var0.font, var5 + 4, var6 - 15, var7 - 8, 12, Component.literal("Search"));
                var8.setBordered(false);
                var8.setHint(Component.literal("Search items...").withStyle(ChatFormatting.DARK_GRAY));
                var8.setTextColor(-724230);
                var8.setMaxLength(60);
                var8.setValue(query);
                var8.setResponder(var0x -> query = var0x);
                Screens.getWidgets(var1).add(var8);
                ScreenEvents.afterBackground(var1).register((AfterBackground)(var4x, var5xx, var6xx, var7xx, var8xx) -> {
                    boolean var9 = var8.isFocused();
                    GuiUtil.roundedRect(var5xx, var5, var6 - 19, var7, 16, 7, var9 ? Theme.accent() : 1090519039);
                    GuiUtil.roundedRect(var5xx, var5 + 1, var6 - 18, var7 - 2, 14, 6, Theme.field());
                });
                ScreenEvents.afterExtract(var1).register((AfterExtract)(var3x, var4xx, var5xx, var6xx, var7x) -> highlight(var4, var4xx, var5, var6));
                ScreenKeyboardEvents.allowKeyPress(var1).register((AllowKeyPress)(var1x, var2x) -> {
                    if (!var8.isFocused()) {
                        if (var2x.hasControlDown() && var2x.key() == 9) {
                            var1x.setFocused(var8);
                            var8.setFocused(true);
                            return false;
                        } else {
                            return true;
                        }
                    } else if (var2x.key() != 41 && var2x.key() != 40) {
                        var8.keyPressed(var2x);
                        return false;
                    } else {
                        var8.setFocused(false);
                        var1x.setFocused(null);
                        return false;
                    }
                });
            }
        });
    }

    private static String text(ItemStack var0) {
        return TEXT.computeIfAbsent(var0, var0x -> {
            StringBuilder var1 = new StringBuilder(InventoryHelper.name(var0x));

            for (String var3 : InventoryHelper.lore(var0x)) {
                var1.append('\n').append(var3);
            }

            return var1.toString().toLowerCase(Locale.ROOT);
        });
    }

    private static boolean matches(ItemStack var0, String[] var1) {
        String var2 = text(var0);

        for (String var6 : var1) {
            if (!var2.contains(var6)) {
                return false;
            }
        }

        return true;
    }

    private static void highlight(AbstractContainerScreen<?> var0, GuiGraphicsExtractor var1, int var2, int var3) {
        String var4 = query.trim().toLowerCase(Locale.ROOT);
        if (!var4.isEmpty()) {
            String[] var5 = var4.split("\\s+");
            int var6 = Theme.accent();
            int var7 = 0;

            for (Slot var9 : var0.getMenu().slots) {
                int var10 = var2 + var9.x;
                int var11 = var3 + var9.y;
                ItemStack var12 = var9.getItem();
                if (!var12.isEmpty() && matches(var12, var5)) {
                    var7++;
                    var1.fill(var10 - 1, var11 - 1, var10 + 17, var11, var6);
                    var1.fill(var10 - 1, var11 + 16, var10 + 17, var11 + 17, var6);
                    var1.fill(var10 - 1, var11, var10, var11 + 16, var6);
                    var1.fill(var10 + 16, var11, var10 + 17, var11 + 16, var6);
                    var1.fill(var10, var11, var10 + 16, var11 + 16, Theme.accent(48));
                } else {
                    var1.fill(var10, var11, var10 + 16, var11 + 16, -1341124588);
                }
            }

            String var13 = var7 + " found";
            Font var14 = Minecraft.getInstance().font;
            int var15 = field(IMG_W, var0);
            var1.text(var14, var13, var2 + var15 - 6 - var14.width(var13), var3 - 15, var7 > 0 ? var6 : -6382936, false);
        }
    }

    static {
        Field var0 = null;
        Field var1 = null;
        Field var2 = null;

        try {
            var0 = AbstractContainerScreen.class.getDeclaredField("leftPos");
            var1 = AbstractContainerScreen.class.getDeclaredField("topPos");
            var2 = AbstractContainerScreen.class.getDeclaredField("imageWidth");
            var0.setAccessible(true);
            var1.setAccessible(true);
            var2.setAccessible(true);
        } catch (Exception var4) {
            AltarMacroClient.LOGGER.warn("Storage search: can't read the menu position ({})", var4.toString());
        }

        LEFT = var0;
        TOP = var1;
        IMG_W = var2;
        query = "";
        TEXT = new IdentityHashMap<>();
    }
}
