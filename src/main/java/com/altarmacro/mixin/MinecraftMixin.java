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


import com.altarmacro.core.Failsafes;
import com.altarmacro.core.HandsOff;
import com.altarmacro.mining.Miner;
import com.altarmacro.core.travel.Routes;
import com.altarmacro.scheduler.Scheduler;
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
    private void hearth$keepRunningInBackground(CallbackInfo var1) {
        if (HandsOff.macroRunning() || Miner.keepFocus() || Scheduler.running()) {
            this.lastActiveTime = Util.getMillis();
            var1.cancel();
        }
    }

    @Inject(
        method = {"pauseGame"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void hearth$noPauseMenu(boolean var1, CallbackInfo var2) {
        if ((HandsOff.macroRunning() || Miner.keepFocus() || Scheduler.running()) && !((Minecraft)(Object)this).isWindowActive()) {
            var2.cancel();
        }
    }

    @Inject(
        method = {"startUseItem"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void hearth$waypoint(CallbackInfo var1) {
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
    private boolean hearth$mineUngrabbed(MouseHandler var1) {
        return var1.isMouseGrabbed() || Miner.keepFocus();
    }
}
