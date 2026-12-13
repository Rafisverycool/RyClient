package com.altarmacro.gui;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class FlatButton extends AbstractWidget {
    private final FlatButton.OnPress onPress;
    private final boolean primary;

    protected FlatButton(int var1, int var2, int var3, int var4, Component var5, FlatButton.OnPress var6, boolean var7) {
        super(var1, var2, var3, var4, var5);
        this.onPress = var6;
        this.primary = var7;
    }

    public static FlatButton.Builder builder(Component var0, FlatButton.OnPress var1) {
        return new FlatButton.Builder(var0, var1);
    }

    @Override
    public void onClick(MouseButtonEvent var1, boolean var2) {
        if (this.active) {
            this.onPress.onPress(this);
        }
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        boolean var5 = this.isHovered() && this.active;
        int var6;
        if (!this.active) {
            var6 = 822083583;
        } else if (this.primary) {
            var6 = Theme.accent(var5 ? 255 : 208);
        } else {
            var6 = var5 ? Theme.accent(85) : 687865855;
        }

        if (this.primary && this.active) {
            GuiUtil.accentRect(var1, this.getX(), this.getY(), this.getWidth(), this.getHeight(), Math.min(6, this.getHeight() / 2), var5 ? 255 : 224);
        } else {
            GuiUtil.roundedRect(var1, this.getX(), this.getY(), this.getWidth(), this.getHeight(), Math.min(6, this.getHeight() / 2), var6);
        }

        Font var7 = Minecraft.getInstance().font;
        String var8 = var7.plainSubstrByWidth(this.getMessage().getString(), this.getWidth() - 6);
        int var9 = this.primary && this.active ? Theme.onAccent() : (this.active ? -724230 : -7435360);
        var1.text(var7, var8, this.getX() + (this.getWidth() - var7.width(var8)) / 2, this.getY() + (this.getHeight() - 8) / 2, var9, !this.primary);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput var1) {
        this.defaultButtonNarrationText(var1);
    }

    public static class Builder {
        private final Component msg;
        private final FlatButton.OnPress onPress;
        private int x;
        private int y;
        private int w = 100;
        private int h = 18;
        private boolean primary;

        Builder(Component var1, FlatButton.OnPress var2) {
            this.msg = var1;
            this.onPress = var2;
        }

        public FlatButton.Builder bounds(int var1, int var2, int var3, int var4) {
            this.x = var1;
            this.y = var2;
            this.w = var3;
            this.h = var4;
            return this;
        }

        public FlatButton.Builder primary() {
            this.primary = true;
            return this;
        }

        public FlatButton build() {
            return new FlatButton(this.x, this.y, this.w, this.h, this.msg, this.onPress, this.primary);
        }
    }

    public interface OnPress {
        void onPress(FlatButton var1);
    }
}
