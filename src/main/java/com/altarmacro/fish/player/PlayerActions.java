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


import com.altarmacro.fish.core.Jitter;
import com.altarmacro.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class PlayerActions {
    private PlayerActions() {
    }

    public static void selectSlot(LocalPlayer var0, int var1) {
        Jitter.newSlotSwitch();
        var0.getInventory().setSelectedSlot(var1);
    }

    public static void useHeldItem(Minecraft var0, LocalPlayer var1) {
        click(var0.options.keyUse);
    }

    public static void sneak(Minecraft var0, boolean var1) {
        KeyMapping var2 = var0.options.keyShift;
        if (var2.isDown() != var1) {
            if (var0.options.toggleCrouch().get()) {
                var2.setDown(true);
            } else {
                var2.setDown(var1);
            }
        }
    }

    public static void attack(Minecraft var0) {
        click(var0.options.keyAttack);
    }

    private static void click(KeyMapping var0) {
        KeyMappingAccessor var1 = (KeyMappingAccessor)var0;
        var1.hearth$setClickCount(var1.hearth$getClickCount() + 1);
    }
}
