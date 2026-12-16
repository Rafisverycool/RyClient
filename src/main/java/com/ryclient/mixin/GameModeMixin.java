package com.ryclient.mixin;

import com.ryclient.core.BlockBounce;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every block the client breaks (by hand or by a macro): noted, to see whether it comes straight back. */
@Mixin(MultiPlayerGameMode.class)
public abstract class GameModeMixin {
    @Inject(method = "destroyBlock", at = @At("HEAD"))
    private void ryclient$broke(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            BlockBounce.broke(pos, mc.level.getBlockState(pos));
            com.ryclient.farming.FarmFailsafes.onBreak(pos, mc.level.getBlockState(pos));
        }
    }
}
