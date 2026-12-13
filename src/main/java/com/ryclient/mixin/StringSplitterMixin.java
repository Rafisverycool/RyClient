package com.ryclient.mixin;

import com.ryclient.gui.render.UiText;
import net.minecraft.client.StringSplitter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While a RyClient page draws with a TrueType font, text is measured with that font too, so widths, truncation and
 * wrapping match what is drawn. Everything else keeps the game's measurements.
 */
@Mixin(StringSplitter.class)
public abstract class StringSplitterMixin {
    @Mutable
    @Final
    @Shadow
    private StringSplitter.WidthProvider widthProvider;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ryclient$wrapWidths(StringSplitter.WidthProvider original, CallbackInfo ci) {
        this.widthProvider = (cp, style) -> {
            if (UiText.on()) {
                float w = UiText.advance(cp, style);
                if (!Float.isNaN(w)) {
                    return w;
                }
            }
            return original.getWidth(cp, style);
        };
    }
}
