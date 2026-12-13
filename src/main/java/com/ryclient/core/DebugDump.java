package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.core.inventory.SignHelper;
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
                        RyClient.LOGGER.info("GUI \"{}\":", var8);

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
                                RyClient.LOGGER.info(var6);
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
                    RyClient.LOGGER.info("Sign line {}: {}", var2 + 1, var1[var2]);
                }
            }
        }
    }
}
