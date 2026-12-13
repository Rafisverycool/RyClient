package com.ryclient.gui;

/**
 * RyClient's UI font switch. While {@link #active} is set (only while a RyClient page draws), text is drawn and
 * measured with the font picked in Settings (see {@link com.ryclient.gui.render.UiFonts}); the rest of the game
 * keeps its own font.
 */
public final class GuiFont {
    private GuiFont() {
    }

    /** True while a RyClient page is being drawn. */
    public static boolean active;
}
