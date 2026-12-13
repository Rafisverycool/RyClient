package com.altarmacro.fish.player;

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


import net.minecraft.client.player.LocalPlayer;

public final class CameraControl {
    private Float savedPitch;

    public void lookDown(LocalPlayer var1) {
        if (this.savedPitch == null) {
            this.savedPitch = var1.getXRot();
        }

        if (Math.abs(var1.getXRot() - 90.0F) > 0.5F && !Rotator.busy()) {
            Rotator.lookAt(Rotator.active() ? Rotator.goalYaw() : var1.getYRot(), 90.0F);
            Rotator.settle();
        }
    }

    public void restore(LocalPlayer var1) {
        if (this.savedPitch != null && var1 != null) {
            Rotator.lookAt(Rotator.active() ? Rotator.goalYaw() : var1.getYRot(), this.savedPitch);
            Rotator.settle();
        }

        this.savedPitch = null;
    }

    public void forget() {
        this.savedPitch = null;
    }
}
