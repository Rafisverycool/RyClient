package com.ryclient.core.inventory;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.SequenceRunner.*;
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

/** Bazaar-specific steps: opening a product and price-capped buying. */
public final class BazaarSteps {
    private BazaarSteps() {
    }

    static SequenceRunner.StepResult openProduct(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.findContainerSlot(var1, "Create Buy Order") >= 0) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            String var3 = StepLookup.resolve(s, var1, var2.value);
            if (s.repeatsDone < 4 && s.stepTicks <= s.cfg.guiTimeoutTicks * 2) {
                int var4 = InventoryHelper.findExactContainerSlot(var1, var3);
                if (var4 < 0) {
                    return SequenceRunner.StepResult.WAIT;
                } else {
                    InventoryHelper.click(var1, var4, 0, ContainerInput.PICKUP);
                    s.repeatsDone++;
                    s.cooldown = s.cfg.actionDelayTicks + 6 + s.cfg.jitter();
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                s.failReason = "couldn't open the bazaar page for \"" + var3 + "\"";
                return SequenceRunner.StepResult.FAIL;
            }
        }
    }

    static SequenceRunner.StepResult buyPriceCapped(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        double var3 = 0.0;

        try {
            var3 = Double.parseDouble(s.vars.getOrDefault("$MAX_PRICE", "0").replace(",", ""));
        } catch (NumberFormatException var15) {
        }

        boolean var5 = "1".equals(s.vars.get("$MATCH_TOP"));
        if (s.capPhase == 1) {
            if (!SignHelper.isOpen(var1)) {
                if (s.stepTicks > s.cfg.guiTimeoutTicks) {
                    s.failReason = "the custom price sign never opened";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                double var16 = Math.round(s.customPrice * 10.0) / 10.0;
                SignHelper.submit(var1, var16 == Math.floor(var16) ? String.valueOf((long)var16) : String.format(Locale.ROOT, "%.1f", var16));
                s.capPhase = 0;
                return SequenceRunner.StepResult.NEXT;
            }
        } else {
            String var6 = StepLookup.resolve(s, var1, var2.value);
            int var7 = StepLookup.findSlot(s, var1, var6, var2);
            if (var7 < 0) {
                if (s.stepTicks > s.cfg.guiTimeoutTicks / 2) {
                    s.failReason = "no item \"" + var6 + "\" in GUI";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                int var8 = var5 ? InventoryHelper.findContainerSlot(var1, "Same as Top Order") : -1;
                int var9 = var8 >= 0 ? var8 : var7;
                double var10 = unitPrice(var1, var9);
                boolean var12 = false;
                if (var5 && var8 < 0) {
                    if (var10 < 0.0) {
                        InventoryHelper.click(var1, var7, 0, ContainerInput.PICKUP);
                        return SequenceRunner.StepResult.NEXT;
                    }

                    var10 -= 0.1;
                    var12 = true;
                }

                if (var3 > 0.0 && (var10 < 0.0 || var10 > var3)) {
                    AltarMacro.say(
                        var1,
                        ChatFormatting.YELLOW,
                        (var10 < 0.0 ? "Couldn't read the top order price" : "Top order price is " + DragonCalc.coins(var10))
                            + ", ordering at your max "
                            + DragonCalc.coins(var3)
                            + " instead."
                    );
                    var10 = var3;
                    var12 = true;
                }

                if (!var12) {
                    for (String var14 : InventoryHelper.lore(InventoryHelper.slotItem(var1, var9))) {
                        if (var14.toLowerCase(Locale.ROOT).contains("afford")) {
                            s.failReason = "CANT_AFFORD:" + (var10 < 0.0 ? 0.0 : var10);
                            return SequenceRunner.StepResult.FAIL;
                        }
                    }

                    InventoryHelper.click(var1, var9, 0, ContainerInput.PICKUP);
                    return SequenceRunner.StepResult.NEXT;
                } else {
                    int var13 = InventoryHelper.findContainerSlot(var1, "Custom Price");
                    if (var13 < 0) {
                        s.failReason = "no \"Custom Price\" button";
                        return SequenceRunner.StepResult.FAIL;
                    } else {
                        s.customPrice = var10;
                        InventoryHelper.click(var1, var13, 0, ContainerInput.PICKUP);
                        s.capPhase = 1;
                        return SequenceRunner.StepResult.WAIT;
                    }
                }
            }
        }
    }

    static double unitPrice(Minecraft var0, int var1) {
        Pattern var2 = Pattern.compile("([0-9,]+(?:[.][0-9]+)?)[ ]*coins");

        for (String var4 : InventoryHelper.lore(InventoryHelper.slotItem(var0, var1))) {
            if (var4.toLowerCase(Locale.ROOT).contains("unit")) {
                Matcher var5 = var2.matcher(var4);
                if (var5.find()) {
                    return Double.parseDouble(var5.group(1).replace(",", ""));
                }
            }
        }

        return -1.0;
    }
}
