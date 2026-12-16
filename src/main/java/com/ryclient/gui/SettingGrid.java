package com.ryclient.gui;

import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Settings row: a label over an even grid of buttons, one of which may be selected (the font picker). */
public final class SettingGrid extends SettingCtl {
    static final int COLS = 3;
    static final int CELL_H = 20;
    static final int GAP = 4;
    final String[] options;
    final IntSupplier get;
    final Consumer<Integer> set;

    SettingGrid(String label, String[] options, IntSupplier get, Consumer<Integer> set) {
        super(label);
        this.options = options;
        this.get = get;
        this.set = set;
    }

    int rows() {
        return (this.options.length + COLS - 1) / COLS;
    }

    @Override
    int height() {
        return 22 + this.rows() * (CELL_H + GAP) + 4;
    }

    int cellW(int w) {
        return (w - GAP * (COLS - 1)) / COLS;
    }

    @Override
    void draw(SettingsScreen s, GuiGraphicsExtractor g, int x, int y, int w) {
        g.text(s.font(), this.label, x, y + 8, SettingsScreen.TEXT, false);
        int cw = this.cellW(w);
        int sel = this.get.getAsInt();
        for (int i = 0; i < this.options.length; i++) {
            int cx = x + (i % COLS) * (cw + GAP);
            int cy = y + 22 + (i / COLS) * (CELL_H + GAP);
            boolean on = i == sel;
            boolean over = Ui.in(s.mx, s.my, cx, cy, cw, CELL_H);
            String key = "grid" + System.identityHashCode(this) + ":" + i;
            float t = s.ui.tween(key, on, 160);
            float hv = s.ui.ease(key + "h", over ? 1.0F : 0.0F);
            GuiUtil.roundedRect(g, cx, cy, cw, CELL_H, 6, Ui.blend(Theme.well(), Theme.chip(), hv));
            if (t > 0.01F) {
                GuiUtil.roundedRect(g, cx, cy, cw, CELL_H, 6, Theme.accent(Math.round(255 * t)));
            }
            String o = SettingsScreen.fit(s.font(), this.options[i], cw - 10);
            int col = Ui.blend(Ui.blend(SettingsScreen.MUTED, SettingsScreen.TEXT, hv), Theme.onAccent(), t);
            g.text(s.font(), o, cx + (cw - s.font().width(o)) / 2, cy + 6, col, false);
        }
    }

    @Override
    boolean press(SettingsScreen s, double mx, double my, int x, int y, int w) {
        int cw = this.cellW(w);
        for (int i = 0; i < this.options.length; i++) {
            int cx = x + (i % COLS) * (cw + GAP);
            int cy = y + 22 + (i / COLS) * (CELL_H + GAP);
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + CELL_H) {
                this.set.accept(i);
                return false;
            }
        }
        return false;
    }
}
