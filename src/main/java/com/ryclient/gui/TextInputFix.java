package com.ryclient.gui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Minecraft 26.3 runs on SDL3, which only sends typed characters while text input is switched on. Vanilla switches it
 * on when one of its own text boxes gets focus. RyClient's menus draw their own search and text fields, so they turn
 * it on themselves while one of them is open, and off again when it closes.
 */
public final class TextInputFix {
    private TextInputFix() {
    }

    public static void install() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (ours(screen)) {
                mc.textInputManager().startTextInput(screen);
                ScreenEvents.remove(screen).register(s -> Minecraft.getInstance().textInputManager().stopTextInput(s));
            }
        });
        // a vanilla text box inside one of our menus takes over text input and stops it when it loses focus
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Screen s = mc.gui.screen();
            if (ours(s)) {
                mc.textInputManager().startTextInput(s);
            }
        });
    }

    private static boolean ours(Screen s) {
        return s != null && s.getClass().getName().startsWith("com.ryclient.");
    }
}
