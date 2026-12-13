package com.ryclient.rotation;

import com.ryclient.fish.config.ModConfig;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Plain turning: a capped-speed exponential follow (used by foraging), optionally spring-softened. */
final class PlainRotation {
    private PlainRotation() {
    }

    static boolean plain;

    public static void plain(boolean var0) {
        plain = var0;
        Rotator.softMs = 0;
        Rotator.velPitch = 0.0;
        Rotator.velYaw = 0.0;
    }

    public static void soft(int var0) {
        Rotator.softMs = var0;
    }

    static double[] softStep(double var0, double var2, double var4, double var6) {
        double var8 = 6000.0 / var4;
        double var10 = var2 - var8 * var0;
        double var12 = Math.exp(-var8 * var6);
        return new double[]{var0 + (-var0 + var10 * var6) * var12, (var2 - var8 * var10 * var6) * var12};
    }

    public static double plainLag() {
        return 1.2;
    }

    static void plainFrame(LocalPlayer var0, long var1) {
        ModConfig.Rotation var3 = ModConfig.get().rotation;
        float var4 = Rotator.wrap(Rotator.goalYaw - var0.getYRot());
        float var5 = Rotator.goalPitch - var0.getXRot();
        double var6 = Math.hypot(var4, var5);
        double var8 = Math.max(60, var3.maxSpeed) * Rotator.multiplier(var3) / 100.0;
        double var10 = var1 / 1000.0;
        if (!(var10 <= 0.0)) {
            if (Rotator.softMs > 0) {
                double var16 = Math.min(1.0, var8 * Math.E * Rotator.softMs / 6000.0 / Math.max(var6, 0.01));
                double[] var14 = softStep(var4 * var16, Rotator.velYaw, Rotator.softMs, var10);
                double[] var15 = softStep(var5 * var16, Rotator.velPitch, Rotator.softMs, var10);
                Rotator.velYaw = var14[1];
                Rotator.velPitch = var15[1];
                var0.turn(var14[0] / 0.15, var15[0] / 0.15);
            } else if (var6 < 0.01) {
                Rotator.velPitch = 0.0;
                Rotator.velYaw = 0.0;
            } else {
                double var12 = Math.min(var6 * (1.0 - Math.exp(-var1 / 60.0)), var8 * var10);
                Rotator.velYaw = var4 * var12 / var6 / var10;
                Rotator.velPitch = var5 * var12 / var6 / var10;
                var0.turn(var4 * var12 / var6 / 0.15, var5 * var12 / var6 / 0.15);
            }
        }
    }
}
