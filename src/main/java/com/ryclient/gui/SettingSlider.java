package com.ryclient.gui;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Settings row: a label, its value, and a slider underneath. */
public final class SettingSlider extends SettingCtl {
    final double min;
    final double max;
    final double step;
    final DoubleSupplier get;
    final Consumer<Double> set;
    final Function<Double, String> fmt;

    SettingSlider(String label, double min, double max, double step, DoubleSupplier get, Consumer<Double> set, Function<Double, String> fmt) {
        super(label);
        this.min = min;
        this.max = max;
        this.step = step;
        this.get = get;
        this.set = set;
        this.fmt = fmt;
    }

    @Override
    int height() {
        return 36;
    }

    @Override
    void draw(SettingsScreen s, GuiGraphicsExtractor g, int x, int y, int w) {
        String v = this.fmt.apply(this.get.getAsDouble());
        int vw = s.font().width(v) + 12;
        g.text(s.font(), SettingsScreen.fit(s.font(), this.label, w - vw - 8), x, y + 7, SettingsScreen.TEXT, false);
        GuiUtil.roundedRect(g, x + w - vw, y + 3, vw, 15, 7, Theme.well());
        g.text(s.font(), v, x + w - vw + 6, y + 7, SettingsScreen.MUTED, false);
        int ty = y + 26;
        double f = Math.max(0.0, Math.min(1.0, (this.get.getAsDouble() - this.min) / (this.max - this.min)));
        String key = "sl" + System.identityHashCode(this);
        boolean active = s.dragging == this;
        float pos = s.ui.ease(key, (float) f);
        if (active) {
            pos = (float) f;
        }
        // the knob stays inside the track
        float kx = x + 6 + pos * (w - 12);
        boolean over = active || Ui.in(s.mx, s.my, x - 2, ty - 7, w + 4, 18);
        float hv = s.ui.ease(key + "h", over ? 1.0F : 0.0F);
        GuiUtil.roundedRect(g, x, ty, w, 4, 2, Theme.track());
        GuiUtil.roundedRectF(g, x, ty, Math.max(4.0F, kx - x), 4, 2, Theme.accent());
        float k = 5.0F + 1.0F * hv;
        if (hv > 0.01F) {
            GuiUtil.roundedRectF(g, kx - k - 3, ty + 2 - k - 3, (k + 3) * 2, (k + 3) * 2, k + 3, Theme.accent(Math.round(55 * hv)));
        }
        GuiUtil.roundedRectF(g, kx - k, ty + 2 - k, k * 2, k * 2, k, 0xFFFFFFFF);
    }

    /** Only the slider line grabs the mouse, so the row label can't jump the value. */
    @Override
    boolean press(SettingsScreen s, double mx, double my, int x, int y, int w) {
        if (my < y + 17) {
            return false;
        }
        this.drag(mx, x, w);
        return true;
    }

    @Override
    void drag(double mx, int x, int w) {
        double f = Math.max(0.0, Math.min(1.0, (mx - x - 6) / Math.max(1, w - 12)));
        double v = this.min + f * (this.max - this.min);
        v = Math.round(v / this.step) * this.step;
        this.set.accept(Math.max(this.min, Math.min(this.max, v)));
    }
}
