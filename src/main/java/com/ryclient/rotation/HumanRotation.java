package com.ryclient.rotation;

import com.ryclient.fish.config.ModConfig;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Humanized turning: Fitts-style timing, lopsided Bezier paths, speed profiles, tremor, overshoot and drift. */
final class HumanRotation {
    private HumanRotation() {
    }

    static void glideGoal(float var0, float var1) {
        LocalPlayer var2 = Minecraft.getInstance().player;
        if (var2 != null) {
            var0 = var2.getYRot() + Rotator.wrap(var0 - var2.getYRot());
            if (!Rotator.active || !(Math.abs(Rotator.wrap(var0 - Rotator.goalYaw)) + Math.abs(var1 - Rotator.goalPitch) < 0.25F)) {
                boolean var3 = !Rotator.active;
                float var4 = Math.abs(Rotator.wrap(var0 - Rotator.toYaw)) + Math.abs(var1 - Rotator.toPitch);
                Rotator.goalYaw = var0;
                Rotator.goalPitch = Math.clamp(var1, -90.0F, 90.0F);
                Rotator.active = true;
                if (var3 || var4 > 45.0F && !Rotator.busy()) {
                    Rotator.freshMove = var3;
                    startMove(var2, var0, Rotator.goalPitch);
                } else {
                    Rotator.correcting = false;
                    Rotator.driftYaw = var0;
                    Rotator.driftPitch = Rotator.goalPitch;
                    Rotator.drifting = true;
                }
            }
        }
    }

    static void setGoal(float var0, float var1) {
        LocalPlayer var2 = Minecraft.getInstance().player;
        if (var2 != null) {
            var0 = var2.getYRot() + Rotator.wrap(var0 - var2.getYRot());
            boolean var3 = !Rotator.active;
            float var4 = Math.abs(Rotator.wrap(var0 - Rotator.toYaw)) + Math.abs(var1 - Rotator.toPitch);
            if (!Rotator.active || !(Math.abs(Rotator.wrap(var0 - Rotator.goalYaw)) + Math.abs(var1 - Rotator.goalPitch) < 0.25F)) {
                Rotator.goalYaw = var0;
                Rotator.goalPitch = var1;
                Rotator.active = true;
                if (var3 || var4 > 6.0F) {
                    Rotator.freshMove = var3;
                    startMove(var2, var0, var1);
                } else if (!Rotator.correcting) {
                    Rotator.driftYaw = var0;
                    Rotator.driftPitch = var1;
                    Rotator.drifting = true;
                }
            }
        }
    }

    static long capDur(ModConfig.Rotation var0, float var1) {
        double var2 = Math.max(60, var0.maxSpeed) * Rotator.multiplier(var0) / 100.0 * Math.clamp(Rotator.speedMul, 0.1F, 1.0F);
        return (long)Math.min(2500.0, var1 * 2.2 / var2 * 1000.0);
    }

    static void startMove(LocalPlayer var0, float var1, float var2) {
        ModConfig.Rotation var3 = ModConfig.get().rotation;
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        Rotator.fromYaw = var0.getYRot();
        Rotator.fromPitch = var0.getXRot();
        Rotator.toYaw = var1;
        Rotator.toPitch = var2;
        float var5 = (float)Math.hypot(Rotator.wrap(var1 - Rotator.fromYaw), var2 - Rotator.fromPitch);
        ModConfig.Profile var6 = RotationLearner.learned();
        double var7 = var6 != null ? Math.max(75.0, var6.b) : 115.0;
        double var9 = 70.0 + var7 * (Math.log(1.0 + var5 / 4.0) / Math.log(2.0));
        var9 *= 100.0 / Math.max(10, Rotator.multiplier(var3));
        var9 /= Math.max(0.1F, Rotator.speedMul);
        var9 *= 1.0 + var4.nextGaussian() * 0.12;
        Rotator.moveDur = (long)Math.max(60.0, Math.min(Rotator.speedMul < 1.0F ? 3000.0 : 1400.0, var9));
        Rotator.moveDur = Math.max(Rotator.moveDur, capDur(var3, var5));
        if (Rotator.sweep) {
            // ~340 deg/s on average, a little variation per flick, never a single-frame snap
            double avg = 340.0 * (1.0 + var4.nextGaussian() * 0.12) * Math.max(0.5, Rotator.multiplier(var3) / 100.0);
            Rotator.moveDur = (long)Math.clamp(var5 / Math.max(120.0, avg) * 1000.0 + 25.0, 70.0, 520.0);
        }
        Rotator.moveStart = System.currentTimeMillis();
        if (var3.reaction && Rotator.freshMove && !Rotator.skipReaction) {
            Rotator.moveStart = Rotator.moveStart + (long)Math.clamp(135.0 + var4.nextGaussian() * 30.0, 80.0, 220.0);
        }

        double var11 = (var6 != null ? var6.curve * 1.25 : 0.06) * var3.curve / 100.0 * var3.humanity / 100.0;
        // AOTV aims: you click while the camera is still moving, so a wide bow in the turn sends hops off course
        float var13 = (float)(var4.nextGaussian() * var11 * 1.33) * (Rotator.aim == Rotator.Aim.AOTV ? 0.35F : 1.0F);
        Rotator.c1 = var13 * (float)(0.6 + var4.nextDouble() * 0.8);
        Rotator.c2 = var4.nextDouble() < 0.82 ? var13 * (float)(0.3 + var4.nextDouble() * 0.8) : -var13 * (float)(var4.nextDouble() * 0.4);
        Rotator.u1 = (float)Math.clamp(0.38 + var4.nextGaussian() * 0.06, 0.2, 0.55);
        Rotator.u2 = (float)Math.clamp(0.8 + var4.nextGaussian() * 0.05, 0.62, 0.95);
        Rotator.drifting = false;
        double var14 = (var6 != null ? var6.overshootRate : var3.overshootChance / 100.0) * var3.humanity / 100.0;
        double var16 = var6 != null ? var6.overshootSize : 0.045;
        var14 = Math.min(var14, 0.15) * (Rotator.steering ? 0.5 : 1.0) * (Rotator.sweep ? 0.4 : 1.0);
        var16 = Math.min(var16, 0.05) * 0.6;
        Rotator.overshoot = var5 > 20.0F && var4.nextDouble() < var14 ? (float)Math.max(0.008, var16 * (0.6 + var4.nextDouble() * 0.8)) : 0.0F;
        if (Rotator.aim == Rotator.Aim.AOTV && Rotator.overshoot > 0.0F) {
            // AOTV: only ever a slight overshoot (at most ~1 degree past), hops fire mid-turn
            Rotator.overshoot = Math.min(Rotator.overshoot, 1.0F / Math.max(1.0F, var5));
        }
        Rotator.toYaw = var1 + Rotator.wrap(var1 - Rotator.fromYaw) * Rotator.overshoot;
        Rotator.toPitch = Math.clamp(var2 + (var2 - Rotator.fromPitch) * Rotator.overshoot, -90.0F, 90.0F);
        double var18 = var6 != null ? var6.peakAt : 0.5;
        Rotator.warp = (float)(Math.log(0.5) / Math.log(Math.clamp(var18, 0.25, 0.65)));
        Rotator.correcting = false;
    }

    static float bez(float var0, float var1, float var2, float var3) {
        float var4 = 1.0F - var0;
        return 3.0F * var4 * var4 * var0 * var1 + 3.0F * var4 * var0 * var0 * var2 + var0 * var0 * var0 * var3;
    }

    public static final String[] SHAPES = {"Min-jerk", "Damped", "Smoothed"};

    /**
     * Speed RotationLearner.profile of a turn. Min-jerk is the classic bell. Damped is a critically damped spring (the kind of
     * movement primitive ProDMP / ABCurves fit to real mouse data): it leaves fast and settles slowly into the target.
     * Smoothed is min-jerk run through a [1,2,3,2,1]/9 filter, the smoothing ABCurves uses on mouse deltas.
     */
    static float ease(float t, int shape) {
        switch (shape) {
            case 1: {
                double w = 7.0;
                double end = 1.0 - (1.0 + w) * Math.exp(-w);
                double x = 1.0 - (1.0 + w * t) * Math.exp(-w * t);
                return (float)Math.min(1.0, x / end);
            }
            case 2: {
                float h = 0.035F;
                float s = minJerk(Math.clamp(t - 2 * h, 0.0F, 1.0F)) + 2 * minJerk(Math.clamp(t - h, 0.0F, 1.0F)) + 3 * minJerk(t)
                    + 2 * minJerk(Math.clamp(t + h, 0.0F, 1.0F)) + minJerk(Math.clamp(t + 2 * h, 0.0F, 1.0F));
                return t >= 1.0F ? 1.0F : (t <= 0.0F ? 0.0F : s / 9.0F);
            }
            default:
                return minJerk(t);
        }
    }

    static float minJerk(float var0) {
        return var0 * var0 * var0 * (10.0F - 15.0F * var0 + 6.0F * var0 * var0);
    }

    static void applyTurn(Minecraft var0, LocalPlayer var1, float var2, float var3) {
        double var4 = var0.options.sensitivity().get() * 0.6 + 0.2;
        double var6 = var4 * var4 * var4 * 8.0 * 0.15;
        long var8 = (long)(var2 / var6);
        long var10 = (long)(var3 / var6);
        if (var8 != 0L || var10 != 0L) {
            double var12 = var4 * var4 * var4 * 8.0;
            var1.turn(var8 * var12, var10 * var12);
        }
    }

    /** One frame of a humanized turn: curves, drift, tremor, Rotator.overshoot and the final correction. */
    static void frame(Minecraft var0, LocalPlayer var1, long var2, long var4) {
        if (Rotator.trackEntity != null) {
            if (Rotator.trackEntity.isRemoved()) {
                Rotator.trackEntity = null;
            } else {
                float[] var6 = Rotator.trackAngles(Rotator.trackEntity);
                if (var6 != null) {
                    if (Rotator.glide) {
                        glideGoal(var6[0], var6[1]);
                    } else {
                        setGoal(var6[0], var6[1]);
                    }
                }
            }
        }
        
        ModConfig.Rotation var24 = ModConfig.get().rotation;
        float var7 = Math.min(1.0F, (float)(var2 - Rotator.moveStart) / (float)Math.max(1L, Rotator.moveDur));
        if (var2 >= Rotator.moveStart) {
            if (Rotator.drifting) {
                double var8 = (Rotator.glide ? 110.0 : 45.0) * var24.smoothing / 100.0;
                float var10 = var24.smoothing <= 0 ? 1.0F : (float)(1.0 - Math.exp(-var4 / var8));
                float var11 = Rotator.wrap(Rotator.driftYaw - Rotator.toYaw) * var10;
                float var12 = (Rotator.driftPitch - Rotator.toPitch) * var10;
                if (Rotator.glide) {
                    float var13 = (float)(Math.max(60, var24.maxSpeed) * Rotator.multiplier(var24) / 100.0 * 0.6 * var4 / 1000.0);
                    var11 = Math.clamp(var11, -var13, var13);
                    var12 = Math.clamp(var12, -var13, var13);
                }
        
                Rotator.toYaw += var11;
                Rotator.toPitch += var12;
                if (Math.abs(Rotator.wrap(Rotator.driftYaw - Rotator.toYaw)) < 0.01F && Math.abs(Rotator.driftPitch - Rotator.toPitch) < 0.01F) {
                    Rotator.drifting = false;
                }
            }
        
            float var26 = Rotator.correcting ? var7 : (float)Math.pow(var7, Rotator.warp);
            float var9 = Rotator.correcting ? minJerk(var26) : ease(var26, var24.curveShape);
            float var27 = Rotator.wrap(Rotator.toYaw - Rotator.fromYaw);
            float var28 = Rotator.toPitch - Rotator.fromPitch;
            float var29 = Rotator.correcting ? var9 : bez(var9, Rotator.u1, Rotator.u2, 1.0F);
            float var30 = Rotator.correcting ? 0.0F : bez(var9, Rotator.c1, Rotator.c2, 0.0F);
            float var14 = Rotator.fromYaw + var27 * var29 - var28 * var30;
            float var15 = Rotator.fromPitch + var28 * var29 + var27 * var30;
            Rotator.noisePhase += var4 / 1000.0 * 7.0;
            float var16 = 30.0F * var26 * var26 * (1.0F - var26) * (1.0F - var26) / 1.875F;
            float var17 = (float)(var24.jitter / 100.0 * var24.humanity / 100.0 * 0.25 * (0.3 + 0.9 * var16) * Math.min(1.0, Math.hypot(var27, var28) / 20.0 + 0.3));
            float var18 = var17 * (float)(Math.sin(Rotator.noisePhase * 1.7) + Math.sin(Rotator.noisePhase * 3.1 + 1.3) * 0.5);
            float var19 = var17 * (float)(Math.sin(Rotator.noisePhase * 2.3 + 0.7) + Math.sin(Rotator.noisePhase * 4.3) * 0.4) * 0.6F;
            if (var7 < 1.0F) {
                var14 += var18;
                var15 += var19;
            }
        
            double var20 = var0.options.sensitivity().get() * 0.6 + 0.2;
            float var22 = (float)Math.max(0.6, var20 * var20 * var20 * 8.0 * 0.15 * 1.5);
            if (!(var7 >= 1.0F)
                || Rotator.correcting
                || Rotator.steering
                || Rotator.glide
                || !(Math.abs(Rotator.wrap(Rotator.goalYaw - var1.getYRot())) > var22) && !(Math.abs(Rotator.goalPitch - var1.getXRot()) > var22)) {
                if (Rotator.correcting && var7 >= 1.0F) {
                    Rotator.correcting = false;
                }
        
                if (Rotator.releaseOnArrive && var7 >= 1.0F && !Rotator.correcting) {
                    Rotator.release();
                } else {
                    applyTurn(var0, var1, Rotator.wrap(var14 - var1.getYRot()), Math.clamp(var15, -90.0F, 90.0F) - var1.getXRot());
                }
            } else {
                Rotator.correcting = true;
                Rotator.fromYaw = var1.getYRot();
                Rotator.fromPitch = var1.getXRot();
                Rotator.toYaw = Rotator.goalYaw;
                Rotator.toPitch = Rotator.goalPitch;
                float var23 = (float)Math.hypot(Rotator.wrap(Rotator.goalYaw - Rotator.fromYaw), Rotator.goalPitch - Rotator.fromPitch);
                Rotator.moveDur = (long)(60.0 + 40.0 * Math.log(1.0F + var23) + ThreadLocalRandom.current().nextInt(0, 40));
                Rotator.moveDur = Math.max(Rotator.moveDur, capDur(var24, var23));
                Rotator.moveStart = var2;
                Rotator.c2 = 0.0F;
                Rotator.c1 = 0.0F;
                Rotator.drifting = false;
                Rotator.overshoot = 0.0F;
                Rotator.warp = 1.0F;
            }
        }
        
    }

}
