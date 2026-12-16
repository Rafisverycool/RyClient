package com.ryclient.gui;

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

    /** 0..1 hover glow, eased per frame. */
    private float hover;
    private long lastFrame;

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        boolean hov = this.isHovered() && this.active;
        long now = System.nanoTime();
        float dt = this.lastFrame == 0L ? 1.0F : Math.min(0.1F, (now - this.lastFrame) / 1.0E9F);
        this.lastFrame = now;
        this.hover += ((hov ? 1.0F : 0.0F) - this.hover) * Math.min(1.0F, dt * 16.0F);
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();
        int r = Math.min(7, h / 2);
        if (!this.active) {
            GuiUtil.roundedRect(g, x, y, w, h, r, Theme.well());
        } else if (this.primary) {
            GuiUtil.accentRect(g, x, y, w, h, r, Math.round(215 + 40 * this.hover));
        } else {
            GuiUtil.roundedRect(g, x, y, w, h, r, Ui.blend(Theme.chip(), Theme.chipHover(), this.hover));
        }

        Font font = Minecraft.getInstance().font;
        String msg = this.getMessage().getString();
        // a trailing "\u25BE" (menu) or "\u203A" (go to page) is drawn as an icon: not every UI font has those glyphs
        String icon = null;
        if (msg.endsWith(" \u25BE")) {
            icon = "chevronDown";
            msg = msg.substring(0, msg.length() - 2);
        } else if (msg.endsWith(" \u203A")) {
            icon = "chevronRight";
            msg = msg.substring(0, msg.length() - 2);
        }
        int iconW = icon == null ? 0 : 11;
        String text = font.plainSubstrByWidth(msg, w - 8 - iconW);
        int col = this.primary && this.active ? Theme.onAccent() : (this.active ? Ui.blend(0xFFD5DAE5, 0xFFFFFFFF, this.hover) : 0xFF8E95A4);
        int tw = font.width(text) + iconW;
        int tx = x + (w - tw) / 2;
        int ty = y + (h - 8) / 2;
        g.text(font, text, tx, ty, col, false);
        if (icon != null) {
            com.ryclient.gui.render.Icons.draw(g, icon, tx + tw - 8, ty, 8, col);
        }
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
