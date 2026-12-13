package com.altarmacro.mixin;

import com.altarmacro.gui.GuiFont;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** GUI style -> Font: Hearth pages draw their text in the chosen font. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiTextMixin {
    @ModifyVariable(
        method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0
    )
    private FormattedCharSequence hearth$guiFont(FormattedCharSequence seq) {
        return GuiFont.apply(seq);
    }
}
