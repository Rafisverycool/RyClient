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

/** Settings row: header. */
public final class SettingHeader extends SettingCtl {
    SettingHeader(String var1) {
        super(var1);
    }

    @Override
    int height() {
        return 22;
    }

    @Override
    void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
        boolean var6 = !SettingsScreen.COLLAPSED.contains(this.label);
        String var7 = (var6 ? "▾ " : "▸ ") + this.label.toUpperCase(Locale.ROOT);
        var2.text(var1.font(), var7, var3, var4 + 9, Theme.accent(), true);
        var2.fill(var3 + var1.font().width(var7) + 6, var4 + 13, var3 + var5, var4 + 14, 553648127);
    }

    @Override
    boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
        if (!SettingsScreen.COLLAPSED.remove(this.label)) {
            SettingsScreen.COLLAPSED.add(this.label);
        }

        GuiUtil.clickSound();
        return false;
    }
}
