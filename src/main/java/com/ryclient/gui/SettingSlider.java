package com.ryclient.gui;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Settings row: slider. */
public final class SettingSlider extends SettingCtl {
    final double min;
    final double max;
    final double step;
    final DoubleSupplier get;
    final Consumer<Double> set;
    final Function<Double, String> fmt;

    SettingSlider(String var1, double var2, double var4, double var6, DoubleSupplier var8, Consumer<Double> var9, Function<Double, String> var10) {
        super(var1);
        this.min = var2;
        this.max = var4;
        this.step = var6;
        this.get = var8;
        this.set = var9;
        this.fmt = var10;
    }

    @Override
    int height() {
        return 30;
    }

    @Override
    void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
        var2.text(var1.font(), this.label, var3, var4 + 2, -724230, true);
        String var6 = this.fmt.apply(this.get.getAsDouble());
        var2.text(var1.font(), var6, var3 + var5 - var1.font().width(var6), var4 + 2, -5198146, true);
        int var7 = var4 + 16;
        double var8 = (this.get.getAsDouble() - this.min) / (this.max - this.min);
        int var10 = var3 + (int)Math.round(Math.max(0.0, Math.min(1.0, var8)) * var5);
        GuiUtil.roundedRect(var2, var3, var7, var5, 4, 2, 1090519039);
        GuiUtil.accentRect(var2, var3, var7, Math.max(4, var10 - var3), 4, 2);
        GuiUtil.roundedRect(var2, var10 - 4, var7 - 3, 9, 10, 4, -724230);
    }

    @Override
    boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
        this.drag(var2, var6, var8);
        return true;
    }

    @Override
    void drag(double var1, int var3, int var4) {
        double var5 = Math.max(0.0, Math.min(1.0, (var1 - var3) / var4));
        double var7 = this.min + var5 * (this.max - this.min);
        var7 = Math.round(var7 / this.step) * this.step;
        this.set.accept(Math.max(this.min, Math.min(this.max, var7)));
    }
}
