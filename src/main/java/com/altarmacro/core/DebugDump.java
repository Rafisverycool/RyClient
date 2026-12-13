package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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


import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class DebugDump {
    private static boolean enabled = false;
    private static Object lastScreen = null;
    private static int ticksOpen = 0;

    private DebugDump() {
    }

    public static void toggle(Minecraft var0) {
        enabled = !enabled;
        lastScreen = null;
        AltarMacro.say(var0, ChatFormatting.YELLOW, "GUI dump " + (enabled ? "ON - open a menu to inspect it." : "OFF"));
    }

    public static void tick(Minecraft var0) {
        if (enabled) {
            if (!SignHelper.isOpen(var0)) {
                AbstractContainerScreen var7 = InventoryHelper.containerScreen(var0);
                if (var7 == null) {
                    lastScreen = null;
                } else {
                    if (var7 != lastScreen) {
                        lastScreen = var7;
                        ticksOpen = 0;
                    }

                    if (++ticksOpen == 10) {
                        String var8 = ChatFormatting.stripFormatting(var7.getTitle().getString());
                        AltarMacro.say(var0, ChatFormatting.GOLD, "GUI \"" + var8 + "\":");
                        AltarMacroClient.LOGGER.info("GUI \"{}\":", var8);

                        for (int var3 = 0; var3 < var7.getMenu().slots.size(); var3++) {
                            Slot var4 = var7.getMenu().slots.get(var3);
                            if (!var4.getItem().isEmpty()) {
                                boolean var5 = var4.container instanceof Inventory;
                                String var6 = "  "
                                    + var3
                                    + (var5 ? " (your inv)" : "")
                                    + ": "
                                    + var4.getItem().getCount()
                                    + "x "
                                    + InventoryHelper.name(var4.getItem());
                                AltarMacroClient.LOGGER.info(var6);
                                if (!var5) {
                                    AltarMacro.say(var0, ChatFormatting.GRAY, var6);
                                }
                            }
                        }
                    }
                }
            } else if (var0.gui.screen() != lastScreen) {
                lastScreen = var0.gui.screen();
                String[] var1 = SignHelper.lines(var0);
                AltarMacro.say(var0, ChatFormatting.GOLD, "Sign input:");

                for (int var2 = 0; var2 < var1.length; var2++) {
                    AltarMacro.say(var0, ChatFormatting.GRAY, "  line " + (var2 + 1) + ": " + var1[var2]);
                    AltarMacroClient.LOGGER.info("Sign line {}: {}", var2 + 1, var1[var2]);
                }
            }
        }
    }
}
