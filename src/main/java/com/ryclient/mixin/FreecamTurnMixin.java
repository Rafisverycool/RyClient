package com.ryclient.mixin;

import com.ryclient.visuals.Freecam;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: the mouse turns the free camera, not your player (macros still turn the player themselves). */
@Mixin(Entity.class)
public abstract class FreecamTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void ryclient$freecamTurn(double dy, double dx, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && Freecam.turn(dy, dx)) {
            ci.cancel();
        }
    }
}
