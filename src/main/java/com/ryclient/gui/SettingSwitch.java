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

/** Settings row: switch. */
public final class SettingSwitch extends SettingCtl {
    final BooleanSupplier get;
    final Runnable flip;

    SettingSwitch(String var1, BooleanSupplier var2, Runnable var3) {
        super(var1);
        this.get = var2;
        this.flip = var3;
    }

    @Override
    int height() {
        return 22;
    }

    @Override
    void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
        var2.text(var1.font(), this.label, var3, var4 + 5, -724230, true);
        boolean var6 = this.get.getAsBoolean();
        int var7 = var3 + var5 - 24;
        if (var6) {
            GuiUtil.accentRect(var2, var7, var4 + 2, 24, 13, 6);
        } else {
            GuiUtil.roundedRect(var2, var7, var4 + 2, 24, 13, 6, 1090519039);
        }

        GuiUtil.roundedRect(var2, var6 ? var7 + 12 : var7 + 1, var4 + 3, 11, 11, 5, -724230);
    }

    @Override
    boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
        this.flip.run();
        return false;
    }
}
