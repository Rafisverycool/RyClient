package com.ryclient.gui.dungeons;

import com.ryclient.core.MacroConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Dungeon ESP (star mobs and Fels) and the M7 section (relic swap). */
public final class DungeonExtrasPage {
    private DungeonExtrasPage() {
    }

    /** A toggle card with a colour + opacity swatch that opens the picker. */
    private static int colourToggle(DungeonsScreen s, GuiGraphicsExtractor g, String id, String title, String desc, int y, boolean on,
        Runnable flip, IntSupplier get, IntConsumer set) {
        Ui.card(g, s.cx, y, s.cw, 36);
        Ui.label(g, s.font(), title, desc, s.cx + 10, y + 7, s.cw - 110);
        int sx = s.cx + s.cw - 84;
        boolean hov = Ui.in(s.pmx, s.pmy, sx - 4, y + 8, 40, 20);
        if (hov) {
            GuiUtil.roundedRect(g, sx - 4, y + 8, 40, 20, 5, 318767103);
        }
        Ui.swatch(g, sx, y + 12, 32, 12, get.getAsInt());
        s.ui.hit(sx - 4, y + 8, 40, 20, () -> s.openPicker(title + " colour", sx, y + 28, get, c -> {
            set.accept(c);
            DungeonsScreen.save();
        }));
        s.ui.toggle(g, id, s.cx + s.cw - 36, y + 12, on, flip);
        return y + 40;
    }

    private static int sliderRow(DungeonsScreen s, GuiGraphicsExtractor g, String id, String label, int y, IntSupplier get, IntConsumer set, int lo, int hi,
        String unit) {
        Ui.card(g, s.cx, y, s.cw, 24);
        g.text(s.font(), label, s.cx + 10, y + 8, -724230, false);
        s.slider(g, id, y + 4, s.pmx, s.pmy, get, v -> {
            set.accept(v);
            DungeonsScreen.save();
        }, new int[]{lo, hi}, unit);
        return y + 28;
    }

    static int espBody(DungeonsScreen s, GuiGraphicsExtractor g, int y, MacroConfig.DungeonsCfg d) {
        y = colourToggle(s, g, "dStar", "Star mobs", "Boxes mobs with a \u272F in their name tag. Click the colour to change it and its opacity.", y,
            d.starEsp, () -> {
                d.starEsp = !d.starEsp;
                DungeonsScreen.save();
            }, () -> d.starColor, c -> d.starColor = c);
        y = colourToggle(s, g, "dFel", "Fels", "Boxes Fels (the Endermen in dungeons), also before they wake up.", y,
            d.felEsp, () -> {
                d.felEsp = !d.felEsp;
                DungeonsScreen.save();
            }, () -> d.felColor, c -> d.felColor = c);
        y = s.toggleCard(g, "dWalls", "Through walls", "Boxes show through blocks.", y, d.dEspWalls, () -> {
            d.dEspWalls = !d.dEspWalls;
            DungeonsScreen.save();
        });
        y = s.toggleCard(g, "dTracers", "Tracers", "A line from your crosshair to each one. The view stops bobbing while this is on.", y, d.dEspTracers, () -> {
            d.dEspTracers = !d.dEspTracers;
            DungeonsScreen.save();
        });
        y = s.toggleCard(g, "dNames", "Names", "Their name tag and distance above the box.", y, d.dEspNames, () -> {
            d.dEspNames = !d.dEspNames;
            DungeonsScreen.save();
        });
        y = s.toggleCard(g, "dFill", "Fill", "Tint the inside of the box.", y, d.dEspFill, () -> {
            d.dEspFill = !d.dEspFill;
            DungeonsScreen.save();
        });
        if (d.dEspFill) {
            y = sliderRow(s, g, "dFillA", "Fill opacity", y, () -> Math.round(d.dEspFillAlpha * 100 / 255.0F),
                v -> d.dEspFillAlpha = Math.round(v * 255 / 100.0F), 0, 100, "%");
        }
        y = sliderRow(s, g, "dLine", "Line width", y, () -> d.dEspLine, v -> d.dEspLine = v, 1, 6, "px");
        return sliderRow(s, g, "dRange", "Range", y, () -> d.dEspRange, v -> d.dEspRange = v, 8, 128, "m");
    }

    static int m7Body(DungeonsScreen s, GuiGraphicsExtractor g, int y, MacroConfig.DungeonsCfg d) {
        y = s.toggleCard(g, "relic", "Relic swap", "After you leap to a teammate, switches to your relic slot after a short delay.", y, d.relicSwap, () -> {
            d.relicSwap = !d.relicSwap;
            DungeonsScreen.save();
        });
        if (!d.relicSwap) {
            return y;
        }
        y = sliderRow(s, g, "relicSlot", "Hotbar slot", y, () -> d.relicSlot, v -> d.relicSlot = v, 1, 9, "");
        y = sliderRow(s, g, "relicDelay", "Delay", y, () -> d.relicDelay, v -> d.relicDelay = v, 0, 1000, "ms");
        return s.toggleCard(g, "relicM7", "Only in M7", "Off: swaps after any leap, on any floor.", y, d.relicM7Only, () -> {
            d.relicM7Only = !d.relicM7Only;
            DungeonsScreen.save();
        });
    }
}
