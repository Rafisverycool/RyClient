package com.ryclient.fish.player;

import com.ryclient.fish.core.Jitter;
import com.ryclient.mixin.KeyMappingAccessor;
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
        com.ryclient.core.Failsafes.ownUse(var1);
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
        var1.ryclient$setClickCount(var1.ryclient$getClickCount() + 1);
    }
}
