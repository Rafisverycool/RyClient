package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.SettingsScreen;
import com.ryclient.gui.altar.AltarScreen;
import com.ryclient.gui.altar.StatsScreen;
import com.ryclient.gui.bazaar.CraftScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.AllowKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;

public final class Guard {
    private static boolean paused = false;
    private static int graceTicks = 0;

    private Guard() {
    }

    public static boolean paused() {
        return paused;
    }

    public static void install() {
        ScreenEvents.AFTER_INIT.register((AfterInit)(var0, var1, var2, var3) -> {
            if (!isOurs(var1)) {
                ScreenMouseEvents.allowMouseClick(var1).register((AllowMouseClick)(var0x, var1x) -> {
                    userInput(Minecraft.getInstance(), "you clicked in a menu");
                    return true;
                });
                ScreenKeyboardEvents.allowKeyPress(var1).register((AllowKeyPress)(var0x, var1x) -> {
                    userInput(Minecraft.getInstance(), "you pressed a key in a menu");
                    return true;
                });
            }
        });
    }

    private static boolean isOurs(Screen var0) {
        return var0 instanceof AltarScreen || var0 instanceof CraftScreen || var0 instanceof SettingsScreen || var0 instanceof StatsScreen;
    }

    public static void tick(Minecraft var0) {
        if (graceTicks > 0) {
            graceTicks--;
        } else if (!paused && RyClient.anyRunning() && var0.gui.screen() == null) {
            Options var1 = var0.options;
            KeyMapping[] var2 = new KeyMapping[]{
                var1.keyUp,
                var1.keyDown,
                var1.keyLeft,
                var1.keyRight,
                var1.keyJump,
                var1.keyAttack,
                var1.keyInventory,
                var1.keyDrop,
                var1.keyChat,
                var1.keyCommand
            };

            for (KeyMapping var6 : var2) {
                if (var6.isDown()) {
                    userInput(var0, "you pressed " + var6.getTranslatedKeyMessage().getString());
                    return;
                }
            }
        }
    }

    private static void userInput(Minecraft var0, String var1) {
        if (!paused && graceTicks <= 0 && RyClient.anyRunning()) {
            paused = true;
            GuiUtil.clickSound();
            AltarMacro.say(var0, ChatFormatting.GOLD, "Paused: " + var1 + ".");
            AltarMacro.say(var0, ChatFormatting.GRAY, "Press K (or /ryclient resume) to redo the current step, or /ryclient restart to start over.");
        }
    }

    public static void resume(Minecraft var0) {
        if (paused) {
            paused = false;
            graceTicks = 20;
            if (var0.gui.screen() != null && var0.player != null && !isOurs(var0.gui.screen())) {
                var0.player.closeContainer();
            }

            AltarMacro.say(var0, ChatFormatting.GREEN, "Resumed: redoing the current step.");
        }
    }

    public static void clear() {
        paused = false;
        graceTicks = 20;
    }
}
