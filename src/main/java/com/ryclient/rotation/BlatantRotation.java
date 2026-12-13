package com.ryclient.rotation;

import com.ryclient.combat.Fighter;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Blatant turning: straight onto the goal in one frame. Kept apart from the humanized code on purpose. */
final class BlatantRotation {
    private BlatantRotation() {
    }

    public static boolean blatant() {
        ModConfig var0 = ModConfig.get();
        return var0.rotation.blatant
            || Hunter.running() && var0.hunt.blatant
            || Catcher.running() && var0.katch.blatant
            || Fighter.running() && var0.fight.blatant;
    }

    static void blatantFrame(Minecraft var0, LocalPlayer var1, long var2) {
        float var4 = Rotator.wrap(Rotator.goalYaw - var1.getYRot());
        float var5 = Rotator.goalPitch - var1.getXRot();
        double var6 = Math.hypot(var4, var5);
        if (var6 < 0.05) {
            if (Rotator.releaseOnArrive) {
                Rotator.release();
            }
        } else {
            var1.turn(var4 / 0.15, var5 / 0.15);
        }
    }
}
