package com.ryclient.mixin;

import com.ryclient.pathfinding.SilentAim;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LocalPlayer.class})
public abstract class SilentRotationMixin {
    @Inject(
        method = {"sendPosition"},
        at = {@At("HEAD")}
    )
    private void ryclient$silentBefore(CallbackInfo ci) {
        SilentAim.beforeSend((LocalPlayer)(Object)this);
    }

    @Inject(
        method = {"sendPosition"},
        at = {@At("RETURN")}
    )
    private void ryclient$silentAfter(CallbackInfo ci) {
        SilentAim.afterSend((LocalPlayer)(Object)this);
    }
}
