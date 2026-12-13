package com.ryclient.fish.player;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.rotation.Rotator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class ViewControl {
    private Float anchorYaw;
    private Float anchorPitch;
    private int nextWobbleIn;
    private Float savedYaw;
    private Float savedPitch;

    public void anchor(LocalPlayer var1) {
        this.anchorYaw = var1.getYRot();
        this.anchorPitch = var1.getXRot();
        this.nextWobbleIn = 0;
    }

    public void forget() {
        this.anchorYaw = null;
        this.anchorPitch = null;
        this.savedYaw = null;
        this.savedPitch = null;
    }

    public Float anchorYaw() {
        return this.anchorYaw;
    }

    public Float anchorPitch() {
        return this.anchorPitch;
    }

    public void antiAfkTick(LocalPlayer var1, ModConfig.AntiAfk var2, boolean var3) {
        if (var2.enabled) {
            if (this.anchorYaw == null) {
                this.anchor(var1);
            }

            ThreadLocalRandom var4 = ThreadLocalRandom.current();
            if (--this.nextWobbleIn <= 0) {
                float var5 = this.anchorYaw + (float)var4.nextDouble(-var2.yawRange, var2.yawRange + 1.0E-6);
                float var6 = var3 ? 90.0F : Math.clamp(this.anchorPitch + (float)var4.nextDouble(-var2.pitchRange, var2.pitchRange + 1.0E-6), -90.0F, 90.0F);
                this.nextWobbleIn = var4.nextInt(var2.minIntervalTicks, var2.maxIntervalTicks + 1);
                Rotator.lookAt(var5, var6, 0.35F);
                Rotator.settle();
            }
        }
    }

    public boolean aimAt(LocalPlayer var1, LivingEntity var2) {
        if (this.savedYaw == null) {
            this.savedYaw = var1.getYRot();
            this.savedPitch = var1.getXRot();
        }

        Rotator.track(var2);
        return Rotator.aimed(4.0F);
    }

    public void restoreAfterAim(LocalPlayer var1) {
        if (this.savedYaw != null && var1 != null) {
            Rotator.lookAt(this.savedYaw, this.savedPitch);
            Rotator.settle();
        }

        this.savedYaw = null;
        this.savedPitch = null;
    }
}
