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


import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

public final class PetQuick {
    private static boolean keyWasDown;
    private static boolean holding;
    private static int closeIn = -1;
    private static final Random RANDOM = new Random();
    private static boolean keySession;
    private static boolean sawOpen;
    private static long keySentAt;

    private PetQuick() {
    }

    public static boolean keySession() {
        return keySession;
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    public static boolean holding() {
        int var0 = cfg().petMenuKey;
        return holding && var0 >= 0 && InputConstants.isKeyDown(var0);
    }

    public static void released() {
        holding = false;
    }

    public static void closeSoon() {
        if (cfg().petAutoClose) {
            closeIn = 4 + RANDOM.nextInt(4);
        }
    }

    private static boolean petsOpen(Minecraft var0) {
        if (var0.player != null && var0.gui.screen() != null && var0.player.containerMenu != var0.player.inventoryMenu) {
            String var1 = ChatFormatting.stripFormatting(var0.gui.screen().getTitle().getString());
            return var1 != null && var1.toLowerCase(Locale.ROOT).contains("pets") && !var1.toLowerCase(Locale.ROOT).contains("preview");
        } else {
            return false;
        }
    }

    public static void tick(Minecraft var0) {
        if (closeIn >= 0 && --closeIn < 0 && petsOpen(var0)) {
            var0.player.closeContainer();
        }

        if (keySession) {
            boolean var1 = petsOpen(var0);
            if (var1) {
                sawOpen = true;
            } else if (sawOpen || System.currentTimeMillis() - keySentAt > 3000L) {
                keySession = false;
            }
        }

        int var5 = cfg().petMenuKey;
        boolean var2 = var5 >= 0 && InputConstants.isKeyDown(var5);
        if (var2 && !keyWasDown && var0.gui.screen() == null && var0.player != null && var0.getConnection() != null && !HandsOff.macroRunning()) {
            var0.getConnection().sendCommand("pets");
            holding = true;
            keySession = true;
            sawOpen = false;
            keySentAt = System.currentTimeMillis();
        }

        if (!var2 && keyWasDown && holding) {
            holding = false;
            if (var0.gui.screen() instanceof AbstractContainerScreen var3 && petsOpen(var0)) {
                Slot var6 = Recorder.hoveredSlot(var3);
                if (var6 != null && !(var6.container instanceof Inventory) && PetsScreen.isPet(var6.getItem())) {
                    var0.gameMode.handleContainerInput(var3.getMenu().containerId, var6.index, 0, ContainerInput.PICKUP, var0.player);
                    GuiUtil.clickSound();
                    closeSoon();
                }
            }
        }

        keyWasDown = var2;
    }
}
