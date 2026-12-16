package com.ryclient.gui;

import com.mojang.blaze3d.platform.Window;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.dashboard.DashboardScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * RyClient's own menu size, as a percentage of the game's GUI scale.
 *
 * <p>Below 100% the whole menu (frame, sidebar, top bar, everything) is laid out exactly as at 100% and then drawn
 * shrunk around the centre of the screen, with the backdrop still covering the full window. Above 100% the menu lays
 * itself out on a smaller virtual screen and is drawn enlarged, so it still fills the window. Either way
 * {@code ScreenScaleMixin} applies the drawing transform and {@code MouseScaleMixin} applies its exact inverse to the
 * mouse, so every click, drag, scroll and hover lands where it is drawn. Text, icons and rounded shapes rasterize at
 * the final device-pixel size, so they stay crisp.
 */
public final class GuiScale {
    /** The choices offered in Settings, in percent. */
    public static final int[] STEPS = {70, 80, 90, 100, 110, 125};
    /** The factor the current frame of a RyClient menu is drawn at, or 1 outside one. */
    private static float drawing = 1.0F;

    private GuiScale() {
    }

    /** The picked size, in percent (100 = same as the game). */
    public static int percent() {
        MacroConfig c = RyClient.config();
        int p = c == null || c.visuals == null ? 100 : c.visuals.uiScalePct;
        return p < 50 || p > 200 ? 100 : p;
    }

    public static float factor() {
        return percent() / 100.0F;
    }

    /** True for the screens that follow RyClient's size. */
    public static boolean ours(Screen s) {
        return s instanceof BrowserScreen || s instanceof DashboardScreen;
    }

    /** The factor the open screen is drawn at, or 1 when no RyClient menu is open. */
    public static float activeFactor() {
        return ours(Minecraft.getInstance().gui.screen()) ? factor() : 1.0F;
    }

    /** True when the menu is drawn shrunk around the screen centre (sizes below 100%). */
    public static boolean shrunk(float f) {
        return f < 1.0F;
    }

    /** Maps a game-scaled mouse coordinate into the menu's layout space ({@code extent} is the game-scaled width or height). */
    public static double toLayout(double v, int extent) {
        float f = activeFactor();
        if (f == 1.0F) {
            return v;
        }
        if (shrunk(f)) {
            // inverse of ScreenScaleMixin: x = offset + f * layout, with the same snapped offset
            float px = Minecraft.getInstance().getWindow().getGuiScale();
            double o = Math.round(extent / 2.0F * (1.0F - f) * px) / (double) px;
            return (v - o) / f;
        }
        return v / f;
    }

    /** The layout width of a RyClient menu for a game-scaled width (only enlarged menus get a smaller layout). */
    public static int layoutW(int gameW) {
        return Math.max(1, (int) Math.floor(gameW / Math.max(1.0F, factor())));
    }

    public static int layoutH(int gameH) {
        return Math.max(1, (int) Math.floor(gameH / Math.max(1.0F, factor())));
    }

    /** True while a shrunk menu is drawn: the mixin has already dimmed the whole window, so pages skip their own backdrop. */
    public static boolean backdropDone() {
        return shrunk(drawing);
    }

    /** Screen pixels per layout pixel while a RyClient menu is being drawn (the game's scale times ours). */
    public static double devicePerUnit() {
        return Minecraft.getInstance().getWindow().getGuiScale() * drawing;
    }

    public static void beginDraw(float f) {
        drawing = f;
    }

    public static void endDraw() {
        drawing = 1.0F;
    }

    /** Lays the screen out again when its size no longer matches the picked scale. */
    public static void sync(Screen s) {
        Window win = Minecraft.getInstance().getWindow();
        if (s.width != layoutW(win.getGuiScaledWidth()) || s.height != layoutH(win.getGuiScaledHeight())) {
            relayout(s);
        }
    }

    /** Re-lay out an open screen (after the size setting changed). */
    public static void relayout(Screen s) {
        Window win = Minecraft.getInstance().getWindow();
        s.resize(win.getGuiScaledWidth(), win.getGuiScaledHeight());
    }
}
