package com.altarmacro.fish.player;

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
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.config.ModConfig;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class HotbarResolver {
    private HotbarResolver() {
    }

    public static int findRod(LocalPlayer var0, ModConfig var1) {
        int var2 = var0.getInventory().getSelectedSlot();
        if (var0.getInventory().getItem(var2).getItem() instanceof FishingRodItem) {
            return var2;
        } else {
            for (int var3 = 0; var3 < 9; var3++) {
                if (var0.getInventory().getItem(var3).getItem() instanceof FishingRodItem) {
                    return var3;
                }
            }

            return -1;
        }
    }

    public static int findWeapon(LocalPlayer var0, ModConfig var1) {
        return find(var0, var1.weapon, var0x -> !(var0x.getItem() instanceof FishingRodItem));
    }

    private static int find(LocalPlayer var0, ModConfig.Item var1, Predicate<ItemStack> var2) {
        boolean var3 = !var1.customDataKey.isEmpty();
        boolean var4 = !var1.nameContains.isEmpty();
        if (!var3 && !var4) {
            int var8 = var1.slot - 1;
            return usable(var0.getInventory().getItem(var8), var2) ? var8 : -1;
        } else {
            for (int var5 = 0; var5 < 9; var5++) {
                ItemStack var6 = var0.getInventory().getItem(var5);
                if (usable(var6, var2)) {
                    boolean var7 = var3
                        ? var1.customDataValue.equals(readCustomData(var6, var1.customDataKey))
                        : var6.getHoverName().getString().toLowerCase(Locale.ROOT).contains(var1.nameContains.toLowerCase(Locale.ROOT));
                    if (var7) {
                        return var5;
                    }
                }
            }

            return -1;
        }
    }

    private static boolean usable(ItemStack var0, Predicate<ItemStack> var1) {
        return !var0.isEmpty() && var1.test(var0);
    }

    private static String readCustomData(ItemStack var0, String var1) {
        CustomData var2 = var0.get(DataComponents.CUSTOM_DATA);
        if (var2 == null) {
            return null;
        } else {
            CompoundTag var3 = var2.copyTag();
            String[] var4 = var1.split("\\.");

            for (int var5 = 0; var5 < var4.length - 1; var5++) {
                var3 = var3.getCompoundOrEmpty(var4[var5]);
            }

            return var4.length == 0 ? null : var3.getString(var4[var4.length - 1]).orElse(null);
        }
    }
}
