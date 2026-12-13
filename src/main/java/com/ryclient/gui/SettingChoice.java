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

/** Settings row: choice. */
public final class SettingChoice extends SettingCtl {
    final String[] options;
    final IntSupplier get;
    final Consumer<Integer> set;

    SettingChoice(String var1, String[] var2, IntSupplier var3, Consumer<Integer> var4) {
        super(var1);
        this.options = var2;
        this.get = var3;
        this.set = var4;
    }

    @Override
    int height() {
        return 22;
    }

    int segW(SettingsScreen var1) {
        int var2 = 0;

        for (String var6 : this.options) {
            var2 = Math.max(var2, var1.font().width(var6) + 14);
        }

        return var2;
    }

    @Override
    void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
        var2.text(var1.font(), this.label, var3, var4 + 5, -724230, true);
        int var6 = this.segW(var1);
        int var7 = var6 * this.options.length;
        int var8 = var3 + var5 - var7;
        GuiUtil.roundedRect(var2, var8, var4 + 1, var7, 15, 7, 1090519039);
        int var9 = this.get.getAsInt();
        if (var9 >= 0) {
            GuiUtil.accentRect(var2, var8 + var9 * var6, var4 + 1, var6, 15, 7);
        }

        for (int var10 = 0; var10 < this.options.length; var10++) {
            String var11 = this.options[var10];
            var2.text(
                var1.font(),
                var11,
                var8 + var10 * var6 + (var6 - var1.font().width(var11)) / 2,
                var4 + 5,
                var10 == var9 ? Theme.onAccent() : -724230,
                var10 != var9
            );
        }
    }

    @Override
    boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
        int var9 = this.segW(var1);
        int var10 = var6 + var8 - var9 * this.options.length;
        int var11 = (int)Math.floor((var2 - var10) / var9);
        if (var2 >= var10 && var11 >= 0 && var11 < this.options.length) {
            this.set.accept(var11);
        }

        return false;
    }
}
