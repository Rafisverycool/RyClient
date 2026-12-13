package com.altarmacro.fish.ui;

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
import com.altarmacro.gui.*;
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


import com.altarmacro.fish.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class HudEditScreen extends Screen {
    private final Screen parent;
    private final StatusHud hud;
    private boolean dragging;
    private double grabX;
    private double grabY;

    public HudEditScreen(Screen var1, StatusHud var2) {
        super(Component.literal("Move HUD"));
        this.parent = var1;
        this.hud = var2;
    }

    @Override
    protected void init() {
        this.addRenderableWidget(
            Button.builder(Component.literal("Done"), var1 -> this.onClose()).bounds(this.width / 2 - 40, this.height / 2 + 8, 80, 20).build()
        );
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        String var5 = "Drag the HUD with the mouse";
        int var6 = this.font.width(var5);
        Theme.panel(var1, (this.width - var6) / 2 - 6, this.height / 2 - 14, var6 + 12, 16, -1275068416);
        var1.text(this.font, var5, (this.width - var6) / 2, this.height / 2 - 10, -854793);
        Theme.border(var1, this.hud.x() - 2, this.hud.y() - 2, this.hud.width() + 4, this.hud.height() + 4, -13058568);
        super.extractRenderState(var1, var2, var3, var4);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (super.mouseClicked(var1, var2)) {
            return true;
        } else if (this.hud.contains(var1.x(), var1.y())) {
            this.dragging = true;
            this.grabX = var1.x() - this.hud.x();
            this.grabY = var1.y() - this.hud.y();
            return true;
        } else {
            return false;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
        if (!this.dragging) {
            return super.mouseDragged(var1, var2, var4);
        } else {
            ModConfig.Hud var6 = ModConfig.get().hud;
            var6.corner = ModConfig.Corner.CUSTOM;
            var6.customX = fraction(var1.x() - this.grabX, this.width - this.hud.width());
            var6.customY = fraction(var1.y() - this.grabY, this.height - this.hud.height());
            return true;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        this.dragging = false;
        return super.mouseReleased(var1);
    }

    private static double fraction(double var0, int var2) {
        return var2 <= 0 ? 0.0 : Math.clamp(var0 / var2, 0.0, 1.0);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void removed() {
        ModConfig.get().save();
        super.removed();
    }
}
