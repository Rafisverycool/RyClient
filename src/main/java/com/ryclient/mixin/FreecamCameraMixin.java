package com.ryclient.mixin;

import com.ryclient.visuals.Freecam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: after the camera lines up with the player, move it to the free camera instead. */
@Mixin(Camera.class)
public abstract class FreecamCameraMixin {
    @Shadow private boolean detached;

    @Shadow protected abstract void setPosition(net.minecraft.world.phys.Vec3 pos);

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void ryclient$freecam(float partial, CallbackInfo ci) {
        if (Freecam.on()) {
            this.detached = true;
            this.setRotation(Freecam.yaw(), Freecam.pitch());
            this.setPosition(Freecam.pos(partial));
        }
    }
}
