package com.ryclient.mixin;

import com.ryclient.gui.GuiScale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws RyClient menus (background, page, widgets and tooltips) at the menu size picked in Settings. */
@Mixin(Screen.class)
public abstract class ScreenScaleMixin {
    @Unique
    private boolean ryclient$scaled;

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"))
    private void ryclient$scaleBegin(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        this.ryclient$scaled = GuiScale.ours(self);
        if (this.ryclient$scaled) {
            com.ryclient.gui.Ui.palette();
        }
        if (this.ryclient$scaled) {
            GuiScale.sync(self);
            float f = GuiScale.factor();
            g.pose().pushMatrix();
            if (GuiScale.shrunk(f)) {
                // dim the whole window, then draw the menu shrunk around the centre
                g.fill(0, 0, self.width, self.height, com.ryclient.gui.Theme.backdrop());
                // offset = centre * (1 - f), snapped to whole screen pixels so text and edges stay sharp
                float px = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
                float ox = Math.round(self.width / 2.0F * (1.0F - f) * px) / px;
                float oy = Math.round(self.height / 2.0F * (1.0F - f) * px) / px;
                g.pose().translate(ox, oy);
                g.pose().scale(f, f);
            } else {
                g.pose().scale(f, f);
            }
            GuiScale.beginDraw(f);
        }
    }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("RETURN"))
    private void ryclient$scaleEnd(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
        if (this.ryclient$scaled) {
            this.ryclient$scaled = false;
            g.pose().popMatrix();
            GuiScale.endDraw();
        }
    }
}
