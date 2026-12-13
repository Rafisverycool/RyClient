package com.ryclient.mixin;

import com.ryclient.core.Ping;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockStatePredictionHandler.class})
public abstract class PingMixin {
    @Shadow
    private int currentSequenceNr;

    @Inject(
        method = {"startPredicting"},
        at = {@At("RETURN")}
    )
    private void ryclient$sent(CallbackInfoReturnable<BlockStatePredictionHandler> var1) {
        Ping.sent(this.currentSequenceNr);
    }
}
