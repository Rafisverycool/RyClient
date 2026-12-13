package com.ryclient.mixin;

import com.ryclient.gui.GuiFont;
import com.ryclient.gui.render.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** RyClient pages draw their text with the chosen TrueType font (every text overload ends up here). */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiTextMixin {
    @Inject(
        method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ryclient$ttfText(Font font, FormattedCharSequence seq, int x, int y, int color, boolean shadow, CallbackInfo ci) {
        if (GuiFont.active && UiText.draw((GuiGraphicsExtractor) (Object) this, font, seq, x, y, color)) {
            ci.cancel();
        }
    }
}
