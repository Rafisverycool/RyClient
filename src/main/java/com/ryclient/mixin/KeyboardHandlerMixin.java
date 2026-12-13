package com.ryclient.mixin;

import com.ryclient.core.UserInput;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardHandler.class})
public abstract class KeyboardHandlerMixin {
    @Inject(
        method = {"keyPress"},
        at = {@At("HEAD")}
    )
    private void ryclient$userKey(long var1, int var3, KeyEvent var4, CallbackInfo var5) {
        UserInput.press(var3);
    }
}
