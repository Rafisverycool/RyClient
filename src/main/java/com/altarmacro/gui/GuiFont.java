package com.altarmacro.gui;

import com.altarmacro.AltarMacroClient;
import com.altarmacro.core.MacroConfig;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** The Hearth GUI's font (GUI style): only Hearth's own pages use it, the rest of the game keeps its font. */
public final class GuiFont {
    private GuiFont() {
    }

    public static final String[] NAMES = {"Minecraft", "Unifont", "Bold", "Unifont bold", "Italic"};
    private static final FontDescription UNIFORM = new FontDescription.Resource(Identifier.withDefaultNamespace("uniform"));

    /** True while a Hearth page is being drawn. */
    public static boolean active;

    public static int choice() {
        MacroConfig c = AltarMacroClient.config();
        if (c == null || c.visuals == null) {
            return 0;
        }
        return Math.max(0, Math.min(NAMES.length - 1, c.visuals.font));
    }

    private static Style restyle(Style s, int f) {
        return switch (f) {
            case 1 -> s.withFont(UNIFORM);
            case 2 -> s.withBold(true);
            case 3 -> s.withFont(UNIFORM).withBold(true);
            case 4 -> s.withItalic(true);
            default -> s;
        };
    }

    public static FormattedCharSequence apply(FormattedCharSequence seq) {
        if (!active || seq == null) {
            return seq;
        }
        int f = choice();
        if (f == 0) {
            return seq;
        }
        return sink -> seq.accept((i, style, cp) -> sink.accept(i, restyle(style, f), cp));
    }
}
