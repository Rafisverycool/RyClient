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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class Jump {
    private static final double[] seen = new double[3];
    private static int count;
    private static boolean rising;
    private static boolean wasGround;
    private static double base;
    private static double lastY;
    private static double expected;

    private Jump() {
    }

    static double gravity(LocalPlayer var0) {
        return var0.getAttributeValue(Attributes.GRAVITY);
    }

    static double speed(LocalPlayer var0) {
        return stats(var0) * Math.sqrt(ratio());
    }

    private static double stats(LocalPlayer var0) {
        MobEffectInstance var1 = var0.getEffect(MobEffects.JUMP_BOOST);
        return var0.getAttributeValue(Attributes.JUMP_STRENGTH) + (var1 == null ? 0.0 : 0.1 * (var1.getAmplifier() + 1));
    }

    public static double height(LocalPlayer var0) {
        return peak(stats(var0), gravity(var0)) * ratio();
    }

    static double peak(double var0, double var2) {
        double var4 = 0.0;

        for (int var6 = 0; var6 < 200 && var0 > 0.0; var6++) {
            var4 += var0;
            var0 = (var0 - var2) * 0.98;
        }

        return var4;
    }

    static double ratio() {
        if (count == 0) {
            return 1.0;
        } else {
            double var0 = 0.0;

            for (int var2 = 0; var2 < Math.min(count, seen.length); var2++) {
                var0 = Math.max(var0, seen[var2]);
            }

            return Math.abs(var0 - 1.0) < 0.03 ? 1.0 : var0;
        }
    }

    static void learn(double var0, double var2) {
        double var4 = var2 < 0.1 ? 0.0 : var0 / var2;
        if (!(var4 < 0.5) && !(var4 > 1.5)) {
            seen[count++ % seen.length] = var4;
        }
    }

    public static void tick(LocalPlayer var0) {
        if (var0 == null) {
            wasGround = false;
            rising = false;
            count = 0;
        } else {
            double var1 = var0.getY();
            boolean var3 = var0.isInWater() || var0.isInLava() || var0.onClimbable() || var0.isPassenger() || var0.getAbilities().flying || var0.isFallFlying();
            if (!var3 && (!var0.verticalCollision || var0.onGround())) {
                if (rising) {
                    if (var1 <= lastY) {
                        learn(lastY - base, expected);
                        rising = false;
                    }
                } else if (wasGround && !var0.onGround()) {
                    double var4 = stats(var0);
                    double var6 = var1 - lastY;
                    if (var4 > 0.1 && var6 > var4 * 0.6 && var6 < var4 * 1.4) {
                        rising = true;
                        base = lastY;
                        expected = peak(var4, gravity(var0));
                    }
                }
            } else {
                rising = false;
            }

            wasGround = var0.onGround();
            lastY = var1;
        }
    }
}
