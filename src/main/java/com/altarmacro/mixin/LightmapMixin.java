package com.altarmacro.mixin;

import com.altarmacro.visuals.Visuals;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fullbright (Visuals): lights the world like full-strength night vision, without the effect itself. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
    private boolean hearth$wasOn;

    @Inject(method = "extract", at = @At("TAIL"))
    private void hearth$fullbright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        boolean on = Visuals.fullbright();
        if (on) {
            state.nightVisionEffectIntensity = 1.0F;
            state.nightVisionColor = LightmapRenderStateExtractor.WHITE;
            state.darknessEffectScale = 0.0F;
            state.needsUpdate = true;
        } else if (this.hearth$wasOn) {
            state.needsUpdate = true;
        }
        this.hearth$wasOn = on;
    }
}
