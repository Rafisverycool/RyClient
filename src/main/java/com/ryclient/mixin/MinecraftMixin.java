package com.ryclient.mixin;

import com.ryclient.core.Failsafes;
import com.ryclient.core.HandsOff;
import com.ryclient.mining.Miner;
import com.ryclient.pathfinding.Routes;
import com.ryclient.scheduler.Scheduler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Minecraft.class})
public abstract class MinecraftMixin {
    @Shadow
    private long lastActiveTime;

    @Inject(
        method = {"pauseIfInactive"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void ryclient$keepRunningInBackground(CallbackInfo var1) {
        if (HandsOff.macroRunning() || Miner.keepFocus() || Scheduler.running() || com.ryclient.npc.QuestRunner.running() || com.ryclient.misc.AutoSell.busy()) {
            this.lastActiveTime = Util.getMillis();
            var1.cancel();
        }
    }

    @Inject(
        method = {"pauseGame"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void ryclient$noPauseMenu(boolean var1, CallbackInfo var2) {
        if ((HandsOff.macroRunning() || Miner.keepFocus() || Scheduler.running() || com.ryclient.npc.QuestRunner.running() || com.ryclient.misc.AutoSell.busy()) && !((Minecraft)(Object)this).isWindowActive()) {
            var2.cancel();
        }
    }

    @Inject(
        method = {"startUseItem"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void ryclient$waypoint(CallbackInfo var1) {
        if (Routes.rightClick((Minecraft)(Object)this)) {
            var1.cancel();
        } else {
            Failsafes.onUse((Minecraft)(Object)this);
        }
    }

    @Redirect(
        method = {"handleKeybinds"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/MouseHandler;isMouseGrabbed()Z"
        )}
    )
    private boolean ryclient$mineUngrabbed(MouseHandler var1) {
        return var1.isMouseGrabbed() || Miner.keepFocus();
    }
}
