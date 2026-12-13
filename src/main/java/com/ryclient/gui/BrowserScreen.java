package com.ryclient.gui;

import com.ryclient.RyClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public abstract class BrowserScreen extends Screen {
    protected final Tabs.Tab tab;
    private final long openedAt = System.currentTimeMillis();

    protected float intro(float var1) {
        float var2 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.openedAt) / var1);
        return 1.0F - (1.0F - var2) * (1.0F - var2) * (1.0F - var2);
    }

    protected BrowserScreen(Component var1, Tabs.Tab var2) {
        super(var1);
        this.tab = var2;
        Tabs.setCurrent(var2);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        boolean var5 = var3 < 28 || var2 < TabPicker.leftEdge();
        int var6 = var5 ? -1000 : var2;
        int var7 = var5 ? -1000 : var3;
        float var8 = this.intro(240.0F);
        Matrix3x2fStack var9 = var1.pose();
        var9.pushMatrix();
        var9.translate(0.0F, (1.0F - var8) * 12.0F);
        GuiFont.active = true;
        try {
            super.extractRenderState(var1, var6, var7, var4);
            this.extractPage(var1, var6, var7, var4);
            var9.popMatrix();
            var1.nextStratum();
            Cozy.vignette(var1, this.width, this.height);
            TabChrome.drawChrome(var1, this.font, this.tab, this.width, this.height, var2, var3);
            Cozy.shimmer(var1, this.width);
            Cozy.sparkles(var1, var2, var3);
        } finally {
            GuiFont.active = false;
        }
    }

    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        return Tabs.click(var1.x(), var1.y(), this.tab, RyClient.macro()) ? true : super.mouseClicked(var1, var2);
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        return TabSearch.keyPressed(var1, this.tab) ? true : super.keyPressed(var1);
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        return TabSearch.charTyped(var1) ? true : super.charTyped(var1);
    }

    @Override
    public void removed() {
        if (TabSearch.focused()) {
            GuiUtil.textInput(Tabs.SEARCH_INPUT, false);
        }

        super.removed();
    }

    @Override
    public void added() {
        super.added();
        if (TabSearch.focused()) {
            GuiUtil.textInput(Tabs.SEARCH_INPUT, true);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
