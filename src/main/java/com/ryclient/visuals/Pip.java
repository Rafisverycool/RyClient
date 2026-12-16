package com.ryclient.visuals;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;

/**
 * Picture-in-picture: shrinks the game into a small borderless window that stays on top of everything, so you can
 * keep an eye on a macro while you use the PC. Toggle again to get your old window back.
 * Idea from aether (github.com/mizly/aether); written for RyClient (SDL window calls).
 */
public final class Pip {
    private Pip() {
    }

    private static boolean on;
    private static int oldW;
    private static int oldH;
    private static int oldX;
    private static int oldY;

    public static boolean on() {
        return on;
    }

    public static void toggle(Minecraft mc) {
        long h = mc.getWindow().handle();
        ModConfig c = ModConfig.get();
        try (MemoryStack st = MemoryStack.stackPush()) {
            if (!on) {
                mc.getWindow().setFullscreen(false);
                var w = st.mallocInt(1);
                var hh = st.mallocInt(1);
                SDLVideo.SDL_GetWindowSize(h, w, hh);
                oldW = w.get(0);
                oldH = hh.get(0);
                SDLVideo.SDL_GetWindowPosition(h, w, hh);
                oldX = w.get(0);
                oldY = hh.get(0);
                SDLVideo.SDL_SetWindowBordered(h, !c.pipBorderless);
                SDLVideo.SDL_SetWindowAlwaysOnTop(h, true);
                SDLVideo.SDL_SetWindowSize(h, Math.max(160, c.pipWidth), Math.max(90, c.pipHeight));
                on = true;
            } else {
                SDLVideo.SDL_SetWindowAlwaysOnTop(h, false);
                SDLVideo.SDL_SetWindowBordered(h, true);
                if (oldW > 0) {
                    SDLVideo.SDL_SetWindowSize(h, oldW, oldH);
                    SDLVideo.SDL_SetWindowPosition(h, oldX, oldY);
                }
                on = false;
            }
        } catch (Throwable t) {
            AltarMacro.say(mc, ChatFormatting.RED, "Picture-in-picture failed: " + t.getMessage());
            return;
        }
        AltarMacro.say(mc, on ? ChatFormatting.GREEN : ChatFormatting.GRAY, "Picture-in-picture " + (on ? "on." : "off."));
    }
}
