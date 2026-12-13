package com.altarmacro.mixin;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.core.HandsOff;
import com.altarmacro.recorder.Recorder;
import com.altarmacro.core.UserInput;
import com.altarmacro.fish.player.Rotator;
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
    private void hearth$releaseWithoutWarp(CallbackInfo var1) {
        if (HandsOff.active()) {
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
    private void hearth$stayFree(CallbackInfo var1) {
        if (HandsOff.active()) {
            var1.cancel();
        }
    }

    @Inject(
        method = {"handleAccumulatedMovement"},
        at = {@At("HEAD")}
    )
    private void hearth$rotatorFrame(CallbackInfo var1) {
        Rotator.frame();
        Recorder.frameBefore();
    }

    @Inject(
        method = {"handleAccumulatedMovement"},
        at = {@At("TAIL")}
    )
    private void hearth$recordFrame(CallbackInfo var1) {
        Recorder.frameAfter();
    }

    @Inject(
        method = {"onButton"},
        at = {@At("HEAD")}
    )
    private void hearth$userButton(long var1, MouseButtonInfo var3, int var4, CallbackInfo var5) {
        UserInput.press(var4);
        com.altarmacro.mining.MiningQol.onButton(var3.input(), var4);
    }

    @Redirect(
        method = {"turnPlayer"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"
        )}
    )
    private void hearth$learnTurn(LocalPlayer var1, double var2, double var4) {
        Rotator.learn(var2 * 0.15, var4 * 0.15);
        UserInput.turned(var2 * 0.15, var4 * 0.15);
        var1.turn(var2, var4);
    }
}
