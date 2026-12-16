package com.ryclient.mixin;

import com.mojang.blaze3d.platform.Window;
import com.ryclient.gui.GuiScale;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every mouse position the game hands to a screen (clicks, drags, scrolls, hover while drawing) goes through these
 * two methods; inside a RyClient menu they are mapped through the inverse of the menu's drawing transform so they match what is drawn.
 */
@Mixin(MouseHandler.class)
public abstract class MouseScaleMixin {
    @Inject(method = "getScaledXPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), cancellable = true)
    private static void ryclient$scaleX(Window w, double x, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(GuiScale.toLayout(cir.getReturnValue(), w.getGuiScaledWidth()));
    }

    @Inject(method = "getScaledYPos(Lcom/mojang/blaze3d/platform/Window;D)D", at = @At("RETURN"), cancellable = true)
    private static void ryclient$scaleY(Window w, double y, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(GuiScale.toLayout(cir.getReturnValue(), w.getGuiScaledHeight()));
    }
}
