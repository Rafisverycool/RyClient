package com.ryclient.fish.player;

import com.ryclient.rotation.Rotator;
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
