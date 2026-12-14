package com.ryclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ryclient.visuals.MobEsp;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * While Mob ESP tracers are on, the world is drawn without view bobbing so the tracer lines stay still. Only the world
 * call is skipped: the held item keeps bobbing as usual.
 */
@Mixin(GameRenderer.class)
public abstract class BobMixin {
    @Shadow
    private void bobView(CameraRenderState camera, PoseStack pose) {
    }

    @Redirect(
        method = "renderLevel",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V")
    )
    private void ryclient$steadyForTracers(GameRenderer self, CameraRenderState camera, PoseStack pose) {
        if (!MobEsp.tracersOn()) {
            this.bobView(camera, pose);
        }
    }
}
