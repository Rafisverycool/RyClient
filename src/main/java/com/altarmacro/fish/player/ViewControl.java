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


import com.altarmacro.fish.config.ModConfig;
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
