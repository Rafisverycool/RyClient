package com.ryclient.mixin;

import com.ryclient.visuals.ItemChanger;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Item changer swing options, for your own player only and purely visual: the swing (punch) packet is sent by the
 * caller whatever the animation does, so the server sees exactly the same swings.
 */
@Mixin(LivingEntity.class)
public abstract class SwingMixin {
    /** Custom swing speed: a fixed animation length, so Haste and Mining Fatigue no longer change it. */
    @Inject(method = "getModifiedSwingDuration", at = @At("HEAD"), cancellable = true)
    private void ryclient$swingSpeed(SwingAnimation anim, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof LocalPlayer) {
            int ticks = ItemChanger.swingTicks();
            if (ticks > 0) {
                cir.setReturnValue(ticks);
            }
        }
    }

    /** No swing: the arm and held item never move for a swing. */
    @Inject(method = "getSwingAnimation", at = @At("HEAD"), cancellable = true)
    private void ryclient$noSwing(float partialTick, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof LocalPlayer && ItemChanger.noSwing()) {
            cir.setReturnValue(0.0F);
        }
    }
}
