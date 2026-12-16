package com.ryclient.gui;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Settings row: a label and a segmented control; -1 from {@code get} means nothing is selected (action buttons). */
public final class SettingChoice extends SettingCtl {
    final String[] options;
    final IntSupplier get;
    final Consumer<Integer> set;

    SettingChoice(String label, String[] options, IntSupplier get, Consumer<Integer> set) {
        super(label);
        this.options = options;
        this.get = get;
        this.set = set;
    }

    @Override
    int height() {
        return 26;
    }

    int segW(SettingsScreen s, int w) {
        int m = 40;
        for (String o : this.options) {
            m = Math.max(m, s.font().width(o) + 18);
        }
        int lw = this.label.isEmpty() ? 0 : s.font().width(this.label) + 16;
        return Math.max(24, Math.min(m, (w - lw) / this.options.length));
    }

    @Override
    void draw(SettingsScreen s, GuiGraphicsExtractor g, int x, int y, int w) {
        int sw = this.segW(s, w);
        int tw = sw * this.options.length;
        int sx = x + w - tw;
        g.text(s.font(), SettingsScreen.fit(s.font(), this.label, sx - x - 10), x, y + 9, SettingsScreen.TEXT, false);
        GuiUtil.roundedRect(g, sx, y + 4, tw, 18, 9, Theme.well());
        int sel = this.get.getAsInt();
        String key = "ch" + System.identityHashCode(this);
        float vis = s.ui.ease(key + "v", sel >= 0 ? 1.0F : 0.0F);
        float at = s.ui.ease(key, Math.max(0, sel));
        for (int i = 0; i < this.options.length; i++) {
            int ox = sx + i * sw;
            boolean over = Ui.in(s.mx, s.my, ox, y + 4, sw, 18);
            float hv = s.ui.ease(key + "h" + i, over ? 1.0F : 0.0F);
            if (hv > 0.01F && i != sel) {
                GuiUtil.roundedRect(g, ox, y + 4, sw, 18, 9, SettingsScreen.alpha(Theme.chip(), hv));
            }
        }
        if (vis > 0.01F) {
            GuiUtil.roundedRectF(g, sx + at * sw, y + 4, sw, 18, 9, Theme.accent(Math.round(255 * vis)));
        }
        for (int i = 0; i < this.options.length; i++) {
            int ox = sx + i * sw;
            float hv = s.ui.ease(key + "h" + i, Ui.in(s.mx, s.my, ox, y + 4, sw, 18) ? 1.0F : 0.0F);
            float on = sel < 0 ? 0.0F : Math.max(0.0F, 1.0F - Math.abs(at - i)) * vis;
            int col = Ui.blend(Ui.blend(SettingsScreen.MUTED, SettingsScreen.TEXT, hv), Theme.onAccent(), on);
            String o = SettingsScreen.fit(s.font(), this.options[i], sw - 8);
            g.text(s.font(), o, ox + (sw - s.font().width(o)) / 2, y + 9, col, false);
        }
    }

    @Override
    boolean press(SettingsScreen s, double mx, double my, int x, int y, int w) {
        int sw = this.segW(s, w);
        int sx = x + w - sw * this.options.length;
        int i = (int) Math.floor((mx - sx) / sw);
        if (mx >= sx && i >= 0 && i < this.options.length && my >= y + 2 && my < y + 24) {
            this.set.accept(i);
        }
        return false;
    }
}
