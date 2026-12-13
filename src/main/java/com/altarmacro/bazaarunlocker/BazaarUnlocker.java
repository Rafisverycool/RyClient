package com.altarmacro.bazaarunlocker;

import net.minecraft.client.Minecraft;

/**
 * BazaarUnlocker module. Features get rolled out here one by one; for now it only has its page.
 * Hook points (tick / chat) are already wired from AltarMacroClient.
 */
public final class BazaarUnlocker {
    private BazaarUnlocker() {
    }

    public static boolean running() {
        return false;
    }

    public static void tick(Minecraft mc) {
    }

    public static void onChat(String text) {
    }
}
