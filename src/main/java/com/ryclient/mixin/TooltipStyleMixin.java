package com.ryclient.mixin;

import com.ryclient.visuals.Visuals;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Pack Disabler (Visuals): tooltip backgrounds from Hypixel's pack don't exist without it, so use the normal one. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class TooltipStyleMixin {
    @ModifyVariable(method = "tooltip", at = @At("HEAD"), argsOnly = true, require = 0)
    private Identifier ryclient$tooltipStyle(Identifier style) {
        return Visuals.tooltipStyle(style);
    }
}
