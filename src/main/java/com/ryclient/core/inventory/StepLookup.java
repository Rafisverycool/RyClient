package com.ryclient.core.inventory;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.data.PriceService;
import com.ryclient.core.MacroConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Finding the slot a step points at (by name, lore or variable). */
public final class StepLookup {
    private StepLookup() {
    }

    static SequenceRunner var(SequenceRunner s, String var1, String var2) {
        s.vars.put(var1, var2);
        return s;
    }

    static String resolve(SequenceRunner s, Minecraft var1, String var2) {
        if (var2 == null) {
            return null;
        } else if ("$ORDER".equals(var2)) {
            return "BUY " + s.cfg.craftIngredient;
        } else if ("$FLIP_PRICE".equals(var2)) {
            String var9 = s.vars.getOrDefault("$BAZAAR_ID", "");
            PriceService.Price var10 = PriceService.get(var9);
            if (var10 != null && !(var10.buy() <= 0.0)) {
                double var12 = Math.ceil(var10.buy() * (1.0 + s.cfg.craft.flipMarkup) * 10.0) / 10.0;
                String var7 = String.format(Locale.ROOT, "%.1f", var12);
                AltarMacro.say(
                    var1,
                    ChatFormatting.GRAY,
                    "Flip price " + var7 + " (lowest sell offer " + var10.buy() + " +" + Math.round(s.cfg.craft.flipMarkup * 100.0) + "%)"
                );
                return var7;
            } else {
                s.failReason = "no Cofl price for " + var9 + " yet";
                return null;
            }
        } else if (var2.contains("$") && (s.vars.containsKey("$AMOUNT") || !"$AMOUNT".equals(var2))) {
            String var8 = var2;
            ArrayList<String> var4 = new ArrayList<>(s.vars.keySet());
            var4.sort((var0, var1x) -> var1x.length() - var0.length());

            for (String var6 : var4) {
                var8 = var8.replace(var6, s.vars.get(var6));
            }

            return var8;
        } else if (!"$AMOUNT".equals(var2)) {
            return var2;
        } else {
            if (s.resolvedAmount == null) {
                long var3 = Purse.read(var1);
                boolean var5 = var3 >= s.cfg.bigOrderPurse;
                s.resolvedAmount = var5 ? s.cfg.bigOrderButton : s.cfg.smallOrderButton;
                AltarMacro.say(var1, ChatFormatting.GRAY, "Purse " + (var3 < 0L ? "unknown" : DragonCalc.coins(var3)) + " -> \"" + s.resolvedAmount + "\"");
            }

            return s.resolvedAmount;
        }
    }

    static int findSlot(SequenceRunner s, Minecraft var1, String var2, MacroConfig.Step var3) {
        if (var3.lore != null && !var3.lore.isBlank()) {
            int var4 = findByNameAndLore(s, var1, var2, resolve(s, var1, var3.lore));
            if (var4 >= 0 || s.stepTicks <= 30) {
                return var4;
            }
        }

        int var5 = InventoryHelper.findContainerSlot(var1, var2);
        if (var5 < 0 && s.stepTicks > 10) {
            var5 = InventoryHelper.findContainerSlotByText(var1, var2);
        }

        return var5;
    }

    static int findByNameAndLore(SequenceRunner s, Minecraft var1, String var2, String var3) {
        AbstractContainerScreen var4 = InventoryHelper.containerScreen(var1);
        if (var4 == null) {
            return -1;
        } else {
            String var5 = var2.toLowerCase(Locale.ROOT);
            String var6 = var3.toLowerCase(Locale.ROOT);
            int var7 = -1;

            for (int var8 = 0; var8 < var4.getMenu().slots.size(); var8++) {
                Slot var9 = var4.getMenu().slots.get(var8);
                if (!(var9.container instanceof Inventory)
                    && !var9.getItem().isEmpty()
                    && InventoryHelper.name(var9.getItem()).toLowerCase(Locale.ROOT).contains(var5)) {
                    List<String> var10 = InventoryHelper.lore(var9.getItem());
                    boolean var11 = false;
                    boolean var12 = false;

                    for (String var14 : var10) {
                        String var15 = var14.toLowerCase(Locale.ROOT);
                        if (var15.contains(var6)) {
                            var11 = true;
                        }

                        if (var15.contains("100%")) {
                            var12 = true;
                        }
                    }

                    if (var11) {
                        if (var12) {
                            return var8;
                        }

                        if (var7 < 0) {
                            var7 = var8;
                        }
                    }
                }
            }

            return var7;
        }
    }
}
