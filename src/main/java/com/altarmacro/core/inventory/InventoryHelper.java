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


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class InventoryHelper {
    public static final int MAIN_SIZE = 36;

    private InventoryHelper() {
    }

    public static String name(ItemStack var0) {
        if (var0.isEmpty()) {
            return "";
        } else {
            String var1 = ChatFormatting.stripFormatting(var0.getHoverName().getString());
            return var1 == null ? "" : var1.trim();
        }
    }

    public static boolean matches(ItemStack var0, String var1) {
        if (!var0.isEmpty() && var1 != null && !var1.isBlank()) {
            return var1.startsWith("=")
                ? name(var0).equalsIgnoreCase(var1.substring(1).trim())
                : name(var0).toLowerCase(Locale.ROOT).contains(var1.toLowerCase(Locale.ROOT));
        } else {
            return false;
        }
    }

    public static String matchAny(ItemStack var0, List<String> var1) {
        for (String var3 : var1) {
            if (matches(var0, var3)) {
                return var3;
            }
        }

        return null;
    }

    public static int find(LocalPlayer var0, String var1) {
        Inventory var2 = var0.getInventory();

        for (int var3 = 0; var3 < 36; var3++) {
            if (matches(var2.getItem(var3), var1)) {
                return var3;
            }
        }

        return -1;
    }

    public static int count(LocalPlayer var0, String var1) {
        Inventory var2 = var0.getInventory();
        int var3 = 0;

        for (int var4 = 0; var4 < 36; var4++) {
            ItemStack var5 = var2.getItem(var4);
            if (matches(var5, var1)) {
                var3 += var5.getCount();
            }
        }

        return var3;
    }

    public static int freeSlots(LocalPlayer var0) {
        Inventory var1 = var0.getInventory();
        int var2 = 0;

        for (int var3 = 9; var3 < 36; var3++) {
            if (var1.getItem(var3).isEmpty()) {
                var2++;
            }
        }

        for (int var4 = 0; var4 < 9; var4++) {
            if (var1.getItem(var4).isEmpty()) {
                var2++;
            }
        }

        return var2;
    }

    public static Map<String, Integer> snapshot(LocalPlayer var0) {
        HashMap<String, Integer> var1 = new HashMap<>();
        Inventory var2 = var0.getInventory();

        for (int var3 = 0; var3 < 36; var3++) {
            ItemStack var4 = var2.getItem(var3);
            if (!var4.isEmpty()) {
                var1.merge(name(var4), var4.getCount(), Integer::sum);
            }
        }

        return var1;
    }

    public static void swapToHotbar(Minecraft var0, int var1, int var2) {
        LocalPlayer var3 = var0.player;
        if (var3 != null && var0.gameMode != null) {
            var0.gameMode.handleContainerInput(var3.inventoryMenu.containerId, var1, var2, ContainerInput.SWAP, var3);
        }
    }

    public static AbstractContainerScreen<?> containerScreen(Minecraft var0) {
        return var0.gui.screen() instanceof AbstractContainerScreen var2 ? var2 : null;
    }

    public static boolean screenTitleContains(Minecraft var0, String var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        if (var2 == null) {
            return false;
        } else {
            String var3 = ChatFormatting.stripFormatting(var2.getTitle().getString());
            return var3 != null && var3.toLowerCase(Locale.ROOT).contains(var1.toLowerCase(Locale.ROOT));
        }
    }

    public static int findContainerSlot(Minecraft var0, String var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        if (var2 == null) {
            return -1;
        } else {
            AbstractContainerMenu var3 = var2.getMenu();

            for (int var4 = 0; var4 < var3.slots.size(); var4++) {
                Slot var5 = var3.slots.get(var4);
                if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty() && name(var5.getItem()).equalsIgnoreCase(var1.trim())) {
                    return var4;
                }
            }

            for (int var6 = 0; var6 < var3.slots.size(); var6++) {
                Slot var7 = var3.slots.get(var6);
                if (!(var7.container instanceof Inventory) && matches(var7.getItem(), var1)) {
                    return var6;
                }
            }

            return -1;
        }
    }

    public static List<String> lore(ItemStack var0) {
        ArrayList var1 = new ArrayList();
        ItemLore var2 = var0.get(DataComponents.LORE);
        if (var2 == null) {
            return var1;
        } else {
            for (Component var4 : var2.lines()) {
                String var5 = ChatFormatting.stripFormatting(var4.getString());
                if (var5 != null) {
                    var1.add(var5);
                }
            }

            return var1;
        }
    }

    public static int findContainerSlotByText(Minecraft var0, String var1) {
        int var2 = findContainerSlot(var0, var1);
        if (var2 >= 0) {
            return var2;
        } else {
            AbstractContainerScreen var3 = containerScreen(var0);
            if (var3 != null && var1 != null) {
                String var4 = var1.toLowerCase(Locale.ROOT);
                AbstractContainerMenu var5 = var3.getMenu();

                for (int var6 = 0; var6 < var5.slots.size(); var6++) {
                    Slot var7 = var5.slots.get(var6);
                    if (!(var7.container instanceof Inventory) && !var7.getItem().isEmpty()) {
                        for (String var9 : lore(var7.getItem())) {
                            if (var9.toLowerCase(Locale.ROOT).contains(var4)) {
                                return var6;
                            }
                        }
                    }
                }

                return -1;
            } else {
                return -1;
            }
        }
    }

    public static int findExactContainerSlot(Minecraft var0, String var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        if (var2 != null && var1 != null) {
            AbstractContainerMenu var3 = var2.getMenu();

            for (int var4 = 0; var4 < var3.slots.size(); var4++) {
                Slot var5 = var3.slots.get(var4);
                if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty() && name(var5.getItem()).equalsIgnoreCase(var1.trim())) {
                    return var4;
                }
            }

            return -1;
        } else {
            return -1;
        }
    }

    public static int findPlayerSlotInMenu(Minecraft var0, String var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        if (var2 == null) {
            return -1;
        } else {
            AbstractContainerMenu var3 = var2.getMenu();

            for (int var4 = 0; var4 < var3.slots.size(); var4++) {
                Slot var5 = var3.slots.get(var4);
                if (var5.container instanceof Inventory && matches(var5.getItem(), var1)) {
                    return var4;
                }
            }

            return -1;
        }
    }

    public static void click(Minecraft var0, int var1, int var2, ContainerInput var3) {
        AbstractContainerScreen var4 = containerScreen(var0);
        if (var4 != null && var0.gameMode != null && var0.player != null) {
            var0.gameMode.handleContainerInput(var4.getMenu().containerId, var1, var2, var3, var0.player);
        }
    }

    public static int menuSlotForInventory(Minecraft var0, int var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        if (var2 == null) {
            return -1;
        } else {
            AbstractContainerMenu var3 = var2.getMenu();

            for (int var4 = 0; var4 < var3.slots.size(); var4++) {
                Slot var5 = var3.slots.get(var4);
                if (var5.container instanceof Inventory && var5.getContainerSlot() == var1) {
                    return var4;
                }
            }

            return -1;
        }
    }

    public static ItemStack slotItem(Minecraft var0, int var1) {
        AbstractContainerScreen var2 = containerScreen(var0);
        return var2 != null && var1 >= 0 && var1 < var2.getMenu().slots.size() ? var2.getMenu().slots.get(var1).getItem() : ItemStack.EMPTY;
    }

    public static ItemStack carried(Minecraft var0) {
        AbstractContainerScreen var1 = containerScreen(var0);
        return var1 == null ? ItemStack.EMPTY : var1.getMenu().getCarried();
    }
}
