package com.ryclient.gui;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Settings row: an on/off switch. The whole row toggles it. */
public final class SettingSwitch extends SettingCtl {
    final BooleanSupplier get;
    final Runnable flip;

    SettingSwitch(String label, BooleanSupplier get, Runnable flip) {
        super(label);
        this.get = get;
        this.flip = flip;
    }

    @Override
    int height() {
        return 26;
    }

    @Override
    void draw(SettingsScreen s, GuiGraphicsExtractor g, int x, int y, int w) {
        g.text(s.font(), SettingsScreen.fit(s.font(), this.label, w - 40), x, y + 9, SettingsScreen.TEXT, false);
        boolean on = this.get.getAsBoolean();
        float t = s.ui.tween("sw" + System.identityHashCode(this), on, 180);
        int tx = x + w - 28;
        GuiUtil.roundedRect(g, tx, y + 6, 28, 14, 7, Ui.blend(Theme.track(), Theme.accent(), t));
        GuiUtil.roundedRectF(g, tx + 2 + 14 * t, y + 8, 10, 10, 5, 0xFFFFFFFF);
    }

    @Override
    boolean press(SettingsScreen s, double mx, double my, int x, int y, int w) {
        this.flip.run();
        GuiUtil.clickSound();
        return false;
    }
}
