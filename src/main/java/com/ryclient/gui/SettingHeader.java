package com.ryclient.gui;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Settings row: a section title that folds its rows away when clicked. */
public final class SettingHeader extends SettingCtl {
    SettingHeader(String label) {
        super(label);
    }

    @Override
    int height() {
        return 30;
    }

    @Override
    void draw(SettingsScreen s, GuiGraphicsExtractor g, int x, int y, int w) {
        boolean open = !SettingsScreen.COLLAPSED.contains(this.label);
        float t = s.ui.tween("hdr" + this.label, open, 200);
        boolean over = Ui.in(s.mx, s.my, x, y + 6, w, 20);
        int col = over ? Theme.accent() : Ui.blend(SettingsScreen.MUTED, Theme.accent(), 0.65F);
        Ui.chevron(g, x, y + 12, 8, col, t, true);
        String t2 = this.label.toUpperCase(Locale.ROOT);
        g.text(s.font(), t2, x + 13, y + 12, col, false);
        int tx = x + 13 + s.font().width(t2) + 8;
        if (tx < x + w) {
            GuiUtil.hairline(g, tx, x + w, y + 16, Theme.rule());
        }
    }

    @Override
    boolean press(SettingsScreen s, double mx, double my, int x, int y, int w) {
        if (!SettingsScreen.COLLAPSED.remove(this.label)) {
            SettingsScreen.COLLAPSED.add(this.label);
        }
        GuiUtil.clickSound();
        return false;
    }
}
