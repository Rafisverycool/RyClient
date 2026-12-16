package com.ryclient.mixin;

import com.ryclient.core.HandsOff;
import com.ryclient.core.UserInput;
import com.ryclient.mining.MiningQol;
import com.ryclient.recorder.Playback;
import com.ryclient.rotation.Rotator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.sdl.SDLMouse;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
public abstract class MouseHandlerMixin {
    @Shadow
    private boolean mouseGrabbed;
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(
        method = {"releaseMouse"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void ryclient$releaseWithoutWarp(CallbackInfo var1) {
        if (HandsOff.active() || com.ryclient.MouseFree.quiet) {
            if (this.mouseGrabbed) {
                this.mouseGrabbed = false;
                SDLMouse.SDL_SetWindowRelativeMouseMode(this.minecraft.getWindow().handle(), false);
            }

            var1.cancel();
        }
    }

    @Inject(
        method = {"grabMouse"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void ryclient$stayFree(CallbackInfo var1) {
        if (HandsOff.active()) {
            var1.cancel();
        }
    }

    @Inject(
        method = {"handleAccumulatedMovement"},
        at = {@At("HEAD")}
    )
    private void ryclient$rotatorFrame(CallbackInfo var1) {
        Rotator.frame();
        Playback.frameBefore();
    }

    @Inject(
        method = {"handleAccumulatedMovement"},
        at = {@At("TAIL")}
    )
    private void ryclient$recordFrame(CallbackInfo var1) {
        Playback.frameAfter();
    }

    @Inject(
        method = {"onButton"},
        at = {@At("HEAD")}
    )
    private void ryclient$userButton(long var1, MouseButtonInfo var3, int var4, CallbackInfo var5) {
        UserInput.press(var4);
        com.ryclient.mining.MiningQol.onButton(var3.input(), var4);
    }

    @Redirect(
        method = {"turnPlayer"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
        )}
    )
    private void ryclient$learnTurn(LocalPlayer var1, double var2, double var4) {
        Rotator.learn(var2 * 0.15, var4 * 0.15);
        UserInput.turned(var2 * 0.15, var4 * 0.15);
        var1.turn(var2, var4);
    }
}
