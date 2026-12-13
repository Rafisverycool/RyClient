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


import com.altarmacro.hunting.Catcher;
import com.altarmacro.mining.Commissions;
import com.altarmacro.combat.Fighter;
import com.altarmacro.foraging.Forager;
import com.altarmacro.hunting.Hunter;
import com.altarmacro.core.travel.LookAt;
import com.altarmacro.mining.Miner;
import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Rotator {
    private static boolean active;
    private static Entity trackEntity;
    private static float goalYaw;
    private static float goalPitch;
    private static float fromYaw;
    private static float fromPitch;
    private static float toYaw;
    private static float toPitch;
    private static float overshoot;
    private static float u1 = 0.33333334F;
    private static float u2 = 0.6666667F;
    private static float c1;
    private static float c2;
    private static float driftYaw;
    private static float driftPitch;
    private static boolean drifting;
    private static boolean freshMove;
    private static long moveStart;
    private static long moveDur;
    private static boolean correcting;
    private static double remX;
    private static double remY;
    private static long lastFrame;
    private static double noisePhase = ThreadLocalRandom.current().nextDouble(100.0);
    private static boolean steering;
    private static boolean releaseOnArrive;
    private static float speedMul = 1.0F;
    private static boolean glide;
    private static double aimJit;
    private static long aimRoll;
    private static boolean plain;
    private static final double PLAIN_MS = 60.0;
    private static int softMs;
    private static double velYaw;
    private static double velPitch;
    private static double aimOffset = 0.5;
    private static float warp = 1.0F;
    private static final int SEG_MAX = 600;
    private static final float[] segT = new float[600];
    private static final float[] segX = new float[600];
    private static final float[] segY = new float[600];
    private static int segN;
    private static long segStart;
    private static long segLast;
    private static boolean skipReaction;

    private Rotator() {
    }

    public static void lookAt(float var0, float var1) {
        lookAt(var0, var1, 1.0F);
    }

    /** Set while an insta-mine sweep is being planned: a short, fast flick with no reaction pause. */
    private static boolean sweep;

    /**
     * Insta-mine sweep: the fast flick you do between blocks that break in a tick or two. Modelled on a recording of
     * real insta-mining: about 17 degrees a tick on average (peaks near twice that mid-flick), pitch barely moving.
     */
    public static void sweepTo(float yaw, float pitch) {
        sweep = true;
        skipReaction = true;
        try {
            lookAt(yaw, pitch, 1.0F);
        } finally {
            sweep = false;
            skipReaction = false;
        }
    }

    public static void lookAtNow(float yaw, float pitch) {
        skipReaction = true;

        try {
            lookAt(yaw, pitch);
        } finally {
            skipReaction = false;
        }
    }

    public static void lookAt(float var0, float var1, float var2) {
        steering = false;
        glide = false;
        trackEntity = null;
        releaseOnArrive = false;
        speedMul = var2;
        setGoal(var0, Math.clamp(var1, -90.0F, 90.0F));
    }

    public static void steer(float var0, float var1) {
        trackEntity = null;
        releaseOnArrive = false;
        speedMul = 1.0F;
        steering = true;
        glide = false;
        LocalPlayer var2 = Minecraft.getInstance().player;
        if (var2 != null) {
            var0 = var2.getYRot() + wrap(var0 - var2.getYRot());
            if (!active || !(Math.abs(wrap(var0 - goalYaw)) + Math.abs(var1 - goalPitch) < 0.25F)) {
                boolean var3 = !active;
                float var4 = Math.abs(wrap(var0 - toYaw)) + Math.abs(var1 - toPitch);
                goalYaw = var0;
                goalPitch = var1;
                active = true;
                if (var3 || var4 > 30.0F && !busy()) {
                    freshMove = var3;
                    startMove(var2, var0, var1);
                } else {
                    correcting = false;
                    driftYaw = var0;
                    driftPitch = var1;
                    drifting = true;
                }
            }
        }
    }

    public static void settle() {
        if (active) {
            releaseOnArrive = true;
        }
    }

    public static void track(Entity var0) {
        steering = false;
        if (var0 != trackEntity) {
            aimOffset = ThreadLocalRandom.current().nextDouble(0.25, 0.7);
        }

        trackEntity = var0;
        releaseOnArrive = false;
        speedMul = Commissions.running() ? Miner.turnSpeed() : 1.0F;
        glide = Commissions.running();
        float[] var1 = trackAngles(var0);
        if (var1 != null) {
            if (glide) {
                glideGoal(var1[0], var1[1]);
            } else {
                setGoal(var1[0], var1[1]);
            }
        }
    }

    private static void glideGoal(float var0, float var1) {
        LocalPlayer var2 = Minecraft.getInstance().player;
        if (var2 != null) {
            var0 = var2.getYRot() + wrap(var0 - var2.getYRot());
            if (!active || !(Math.abs(wrap(var0 - goalYaw)) + Math.abs(var1 - goalPitch) < 0.25F)) {
                boolean var3 = !active;
                float var4 = Math.abs(wrap(var0 - toYaw)) + Math.abs(var1 - toPitch);
                goalYaw = var0;
                goalPitch = Math.clamp(var1, -90.0F, 90.0F);
                active = true;
                if (var3 || var4 > 45.0F && !busy()) {
                    freshMove = var3;
                    startMove(var2, var0, goalPitch);
                } else {
                    correcting = false;
                    driftYaw = var0;
                    driftPitch = goalPitch;
                    drifting = true;
                }
            }
        }
    }

    private static float[] trackAngles(Entity var0) {
        if (!Commissions.running()) {
            return anglesTo(var0);
        } else {
            LocalPlayer var1 = Minecraft.getInstance().player;
            Vec3 var2 = var1.getEyePosition();
            AABB var3 = var0.getBoundingBox();
            long var4 = System.currentTimeMillis();
            ThreadLocalRandom var6 = ThreadLocalRandom.current();
            if (var4 > aimRoll) {
                aimJit = Math.clamp(var6.nextGaussian() * 0.16 - 0.05, -0.35, 0.3);
                aimRoll = var4 + var6.nextLong(700L, 1900L);
            }

            double var7 = var3.maxY - var3.minY;
            double var9 = var3.minY + var7 * 0.45;
            double var11 = Math.max(var9, var3.maxY - Math.min(0.12, var7 * 0.1));
            Vec3 var13 = new Vec3(var3.getCenter().x, Math.clamp(var2.y + aimJit, var9, var11), var3.getCenter().z);
            float[] var14 = anglesTo(var2, var13);
            double var15 = Math.hypot(var13.x - var2.x, var13.z - var2.z);
            if (active) {
                float var17 = Math.abs(wrap(var14[0] - goalYaw));
                boolean var18 = !var1.onGround() && !var1.isInWater() && !var1.onClimbable();
                float var19 = var18 ? 40.0F : (var15 < 1.2 ? (float)(15.0 + 50.0 * Math.max(0.0, var15 - 0.4) / 0.8) : 999.0F);
                if (var17 > var19) {
                    if (var18 || var15 < 0.5) {
                        return null;
                    }

                    var14[0] = goalYaw;
                }
            }

            return var14;
        }
    }

    public static void release() {
        active = false;
        glide = false;
        trackEntity = null;
        releaseOnArrive = false;
        correcting = false;
    }

    public static boolean active() {
        return active;
    }

    public static void plain(boolean var0) {
        plain = var0;
        softMs = 0;
        velPitch = 0.0;
        velYaw = 0.0;
    }

    public static void soft(int var0) {
        softMs = var0;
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

    private static void plainFrame(LocalPlayer var0, long var1) {
        ModConfig.Rotation var3 = ModConfig.get().rotation;
        float var4 = wrap(goalYaw - var0.getYRot());
        float var5 = goalPitch - var0.getXRot();
        double var6 = Math.hypot(var4, var5);
        double var8 = Math.max(60, var3.maxSpeed) * multiplier(var3) / 100.0;
        double var10 = var1 / 1000.0;
        if (!(var10 <= 0.0)) {
            if (softMs > 0) {
                double var16 = Math.min(1.0, var8 * Math.E * softMs / 6000.0 / Math.max(var6, 0.01));
                double[] var14 = softStep(var4 * var16, velYaw, softMs, var10);
                double[] var15 = softStep(var5 * var16, velPitch, softMs, var10);
                velYaw = var14[1];
                velPitch = var15[1];
                var0.turn(var14[0] / 0.15, var15[0] / 0.15);
            } else if (var6 < 0.01) {
                velPitch = 0.0;
                velYaw = 0.0;
            } else {
                double var12 = Math.min(var6 * (1.0 - Math.exp(-var1 / 60.0)), var8 * var10);
                velYaw = var4 * var12 / var6 / var10;
                velPitch = var5 * var12 / var6 / var10;
                var0.turn(var4 * var12 / var6 / 0.15, var5 * var12 / var6 / 0.15);
            }
        }
    }

    public static boolean blatant() {
        ModConfig var0 = ModConfig.get();
        return var0.rotation.blatant
            || Hunter.running() && var0.hunt.blatant
            || Catcher.running() && var0.katch.blatant
            || Fighter.running() && var0.fight.blatant;
    }

    private static void blatantFrame(Minecraft var0, LocalPlayer var1, long var2) {
        float var4 = wrap(goalYaw - var1.getYRot());
        float var5 = goalPitch - var1.getXRot();
        double var6 = Math.hypot(var4, var5);
        if (var6 < 0.05) {
            if (releaseOnArrive) {
                release();
            }
        } else {
            var1.turn(var4 / 0.15, var5 / 0.15);
        }
    }

    public static boolean busy() {
        return !plain && !blatant() ? active && (System.currentTimeMillis() - moveStart < moveDur || correcting) : active && !aimed(1.0F);
    }

    public static boolean aimed(float var0) {
        LocalPlayer var1 = Minecraft.getInstance().player;
        return var1 != null && active ? Math.abs(wrap(goalYaw - var1.getYRot())) < var0 && Math.abs(goalPitch - var1.getXRot()) < var0 : false;
    }

    public static boolean near(float var0) {
        LocalPlayer var1 = Minecraft.getInstance().player;
        if (var1 != null && active) {
            double var2 = wrap(goalYaw - var1.getYRot()) * Math.cos(Math.toRadians((goalPitch + var1.getXRot()) / 2.0F));
            return Math.hypot(var2, goalPitch - var1.getXRot()) < var0;
        } else {
            return false;
        }
    }

    public static float goalYaw() {
        return goalYaw;
    }

    public static float[] anglesTo(Entity var0) {
        LocalPlayer var1 = Minecraft.getInstance().player;
        Vec3 var2 = var1.getEyePosition();
        AABB var3 = var0.getBoundingBox();
        Vec3 var4 = new Vec3(var3.getCenter().x, var3.minY + (var3.maxY - var3.minY) * aimOffset, var3.getCenter().z);
        return anglesTo(var2, var4);
    }

    public static float[] anglesTo(Vec3 var0, Vec3 var1) {
        double var2 = var1.x - var0.x;
        double var4 = var1.y - var0.y;
        double var6 = var1.z - var0.z;
        double var8 = Math.sqrt(var2 * var2 + var6 * var6);
        float var10 = (float)(Math.toDegrees(Math.atan2(var6, var2)) - 90.0);
        float var11 = (float)(-Math.toDegrees(Math.atan2(var4, var8)));
        return new float[]{var10, var11};
    }

    private static void setGoal(float var0, float var1) {
        LocalPlayer var2 = Minecraft.getInstance().player;
        if (var2 != null) {
            var0 = var2.getYRot() + wrap(var0 - var2.getYRot());
            boolean var3 = !active;
            float var4 = Math.abs(wrap(var0 - toYaw)) + Math.abs(var1 - toPitch);
            if (!active || !(Math.abs(wrap(var0 - goalYaw)) + Math.abs(var1 - goalPitch) < 0.25F)) {
                goalYaw = var0;
                goalPitch = var1;
                active = true;
                if (var3 || var4 > 6.0F) {
                    freshMove = var3;
                    startMove(var2, var0, var1);
                } else if (!correcting) {
                    driftYaw = var0;
                    driftPitch = var1;
                    drifting = true;
                }
            }
        }
    }

    private static long capDur(ModConfig.Rotation var0, float var1) {
        double var2 = Math.max(60, var0.maxSpeed) * multiplier(var0) / 100.0 * Math.clamp(speedMul, 0.1F, 1.0F);
        return (long)Math.min(2500.0, var1 * 2.2 / var2 * 1000.0);
    }

    private static void startMove(LocalPlayer var0, float var1, float var2) {
        ModConfig.Rotation var3 = ModConfig.get().rotation;
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        fromYaw = var0.getYRot();
        fromPitch = var0.getXRot();
        toYaw = var1;
        toPitch = var2;
        float var5 = (float)Math.hypot(wrap(var1 - fromYaw), var2 - fromPitch);
        ModConfig.Profile var6 = learned();
        double var7 = var6 != null ? Math.max(75.0, var6.b) : 115.0;
        double var9 = 70.0 + var7 * (Math.log(1.0 + var5 / 4.0) / Math.log(2.0));
        var9 *= 100.0 / Math.max(10, multiplier(var3));
        var9 /= Math.max(0.1F, speedMul);
        var9 *= 1.0 + var4.nextGaussian() * 0.12;
        moveDur = (long)Math.max(60.0, Math.min(speedMul < 1.0F ? 3000.0 : 1400.0, var9));
        moveDur = Math.max(moveDur, capDur(var3, var5));
        if (sweep) {
            // ~340 deg/s on average, a little variation per flick, never a single-frame snap
            double avg = 340.0 * (1.0 + var4.nextGaussian() * 0.12) * Math.max(0.5, multiplier(var3) / 100.0);
            moveDur = (long)Math.clamp(var5 / Math.max(120.0, avg) * 1000.0 + 25.0, 70.0, 520.0);
        }
        moveStart = System.currentTimeMillis();
        if (var3.reaction && freshMove && !skipReaction) {
            moveStart = moveStart + (long)Math.clamp(135.0 + var4.nextGaussian() * 30.0, 80.0, 220.0);
        }

        double var11 = (var6 != null ? var6.curve * 1.25 : 0.06) * var3.curve / 100.0;
        float var13 = (float)(var4.nextGaussian() * var11 * 1.33);
        c1 = var13 * (float)(0.6 + var4.nextDouble() * 0.8);
        c2 = var4.nextDouble() < 0.82 ? var13 * (float)(0.3 + var4.nextDouble() * 0.8) : -var13 * (float)(var4.nextDouble() * 0.4);
        u1 = (float)Math.clamp(0.38 + var4.nextGaussian() * 0.06, 0.2, 0.55);
        u2 = (float)Math.clamp(0.8 + var4.nextGaussian() * 0.05, 0.62, 0.95);
        drifting = false;
        double var14 = var6 != null ? var6.overshootRate : var3.overshootChance / 100.0;
        double var16 = var6 != null ? var6.overshootSize : 0.045;
        var14 = Math.min(var14, 0.15) * (steering ? 0.5 : 1.0) * (sweep ? 0.4 : 1.0);
        var16 = Math.min(var16, 0.05) * 0.6;
        overshoot = var5 > 20.0F && var4.nextDouble() < var14 ? (float)Math.max(0.008, var16 * (0.6 + var4.nextDouble() * 0.8)) : 0.0F;
        toYaw = var1 + wrap(var1 - fromYaw) * overshoot;
        toPitch = Math.clamp(var2 + (var2 - fromPitch) * overshoot, -90.0F, 90.0F);
        double var18 = var6 != null ? var6.peakAt : 0.5;
        warp = (float)(Math.log(0.5) / Math.log(Math.clamp(var18, 0.25, 0.65)));
        correcting = false;
    }

    public static void frame() {
        Minecraft var0 = Minecraft.getInstance();
        LocalPlayer var1 = var0.player;
        long var2 = System.currentTimeMillis();
        long var4 = lastFrame == 0L ? 16L : Math.min(100L, var2 - lastFrame);
        lastFrame = var2;
        if (segN > 0 && var2 - segLast > 90L) {
            endSegment();
        }

        if (active && var1 != null) {
            if (plain) {
                plainFrame(var1, var4);
            } else if (blatant()) {
                if (trackEntity != null && !trackEntity.isRemoved()) {
                    float[] var25 = anglesTo(trackEntity);
                    goalYaw = var1.getYRot() + wrap(var25[0] - var1.getYRot());
                    goalPitch = Math.clamp(var25[1], -90.0F, 90.0F);
                }

                blatantFrame(var0, var1, var4);
            } else {
                if (trackEntity != null) {
                    if (trackEntity.isRemoved()) {
                        trackEntity = null;
                    } else {
                        float[] var6 = trackAngles(trackEntity);
                        if (var6 != null) {
                            if (glide) {
                                glideGoal(var6[0], var6[1]);
                            } else {
                                setGoal(var6[0], var6[1]);
                            }
                        }
                    }
                }

                ModConfig.Rotation var24 = ModConfig.get().rotation;
                float var7 = Math.min(1.0F, (float)(var2 - moveStart) / (float)Math.max(1L, moveDur));
                if (var2 >= moveStart) {
                    if (drifting) {
                        double var8 = (glide ? 110.0 : 45.0) * var24.smoothing / 100.0;
                        float var10 = var24.smoothing <= 0 ? 1.0F : (float)(1.0 - Math.exp(-var4 / var8));
                        float var11 = wrap(driftYaw - toYaw) * var10;
                        float var12 = (driftPitch - toPitch) * var10;
                        if (glide) {
                            float var13 = (float)(Math.max(60, var24.maxSpeed) * multiplier(var24) / 100.0 * 0.6 * var4 / 1000.0);
                            var11 = Math.clamp(var11, -var13, var13);
                            var12 = Math.clamp(var12, -var13, var13);
                        }

                        toYaw += var11;
                        toPitch += var12;
                        if (Math.abs(wrap(driftYaw - toYaw)) < 0.01F && Math.abs(driftPitch - toPitch) < 0.01F) {
                            drifting = false;
                        }
                    }

                    float var26 = correcting ? var7 : (float)Math.pow(var7, warp);
                    float var9 = correcting ? minJerk(var26) : ease(var26, var24.curveShape);
                    float var27 = wrap(toYaw - fromYaw);
                    float var28 = toPitch - fromPitch;
                    float var29 = correcting ? var9 : bez(var9, u1, u2, 1.0F);
                    float var30 = correcting ? 0.0F : bez(var9, c1, c2, 0.0F);
                    float var14 = fromYaw + var27 * var29 - var28 * var30;
                    float var15 = fromPitch + var28 * var29 + var27 * var30;
                    noisePhase += var4 / 1000.0 * 7.0;
                    float var16 = 30.0F * var26 * var26 * (1.0F - var26) * (1.0F - var26) / 1.875F;
                    float var17 = (float)(var24.jitter / 100.0 * 0.25 * (0.3 + 0.9 * var16) * Math.min(1.0, Math.hypot(var27, var28) / 20.0 + 0.3));
                    float var18 = var17 * (float)(Math.sin(noisePhase * 1.7) + Math.sin(noisePhase * 3.1 + 1.3) * 0.5);
                    float var19 = var17 * (float)(Math.sin(noisePhase * 2.3 + 0.7) + Math.sin(noisePhase * 4.3) * 0.4) * 0.6F;
                    if (var7 < 1.0F) {
                        var14 += var18;
                        var15 += var19;
                    }

                    double var20 = var0.options.sensitivity().get() * 0.6 + 0.2;
                    float var22 = (float)Math.max(0.6, var20 * var20 * var20 * 8.0 * 0.15 * 1.5);
                    if (!(var7 >= 1.0F)
                        || correcting
                        || steering
                        || glide
                        || !(Math.abs(wrap(goalYaw - var1.getYRot())) > var22) && !(Math.abs(goalPitch - var1.getXRot()) > var22)) {
                        if (correcting && var7 >= 1.0F) {
                            correcting = false;
                        }

                        if (releaseOnArrive && var7 >= 1.0F && !correcting) {
                            release();
                        } else {
                            applyTurn(var0, var1, wrap(var14 - var1.getYRot()), Math.clamp(var15, -90.0F, 90.0F) - var1.getXRot());
                        }
                    } else {
                        correcting = true;
                        fromYaw = var1.getYRot();
                        fromPitch = var1.getXRot();
                        toYaw = goalYaw;
                        toPitch = goalPitch;
                        float var23 = (float)Math.hypot(wrap(goalYaw - fromYaw), goalPitch - fromPitch);
                        moveDur = (long)(60.0 + 40.0 * Math.log(1.0F + var23) + ThreadLocalRandom.current().nextInt(0, 40));
                        moveDur = Math.max(moveDur, capDur(var24, var23));
                        moveStart = var2;
                        c2 = 0.0F;
                        c1 = 0.0F;
                        drifting = false;
                        overshoot = 0.0F;
                        warp = 1.0F;
                    }
                }
            }
        }
    }

    public static int multiplier(ModConfig.Rotation var0) {
        if (Hunter.running()) {
            return ModConfig.get().hunt.turnSpeed;
        } else if (Catcher.running()) {
            return ModConfig.get().katch.turnSpeed;
        } else if (Fighter.running()) {
            return ModConfig.get().fight.turnSpeed;
        } else if (Forager.running()) {
            return ModConfig.get().forage.turnSpeed;
        } else if (!Miner.running() && !Commissions.running()) {
            AutomationController var1 = AutoFishClient.controller();
            boolean var2 = var1 != null && var1.isEnabled() && !LookAt.running();
            return var2 ? var0.fishSpeed : var0.speed;
        } else {
            return ModConfig.get().mining.speed;
        }
    }

    private static float bez(float var0, float var1, float var2, float var3) {
        float var4 = 1.0F - var0;
        return 3.0F * var4 * var4 * var0 * var1 + 3.0F * var4 * var0 * var0 * var2 + var0 * var0 * var0 * var3;
    }

    public static final String[] SHAPES = {"Min-jerk", "Damped", "Smoothed"};

    /**
     * Speed profile of a turn. Min-jerk is the classic bell. Damped is a critically damped spring (the kind of
     * movement primitive ProDMP / ABCurves fit to real mouse data): it leaves fast and settles slowly into the target.
     * Smoothed is min-jerk run through a [1,2,3,2,1]/9 filter, the smoothing ABCurves uses on mouse deltas.
     */
    private static float ease(float t, int shape) {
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

    private static float minJerk(float var0) {
        return var0 * var0 * var0 * (10.0F - 15.0F * var0 + 6.0F * var0 * var0);
    }

    private static void applyTurn(Minecraft var0, LocalPlayer var1, float var2, float var3) {
        double var4 = var0.options.sensitivity().get() * 0.6 + 0.2;
        double var6 = var4 * var4 * var4 * 8.0 * 0.15;
        long var8 = (long)(var2 / var6);
        long var10 = (long)(var3 / var6);
        if (var8 != 0L || var10 != 0L) {
            double var12 = var4 * var4 * var4 * 8.0;
            var1.turn(var8 * var12, var10 * var12);
        }
    }

    static float wrap(float var0) {
        var0 %= 360.0F;
        if (var0 >= 180.0F) {
            var0 -= 360.0F;
        }

        if (var0 < -180.0F) {
            var0 += 360.0F;
        }

        return var0;
    }

    public static ModConfig.Profile learned() {
        ModConfig.Rotation var0 = ModConfig.get().rotation;
        if (!var0.learn) {
            return null;
        } else {
            ModConfig.Profile var1 = profile(false);
            return var1 != null && var1.samples >= 8 ? var1 : null;
        }
    }

    public static ModConfig.Profile profile(boolean var0) {
        Minecraft var1 = Minecraft.getInstance();
        ModConfig.Rotation var2 = ModConfig.get().rotation;
        String var3 = var1.getUser() != null ? var1.getUser().getName() : "default";
        ModConfig.Profile var4 = var2.profiles.get(var3);
        if (var4 == null && var0) {
            var4 = new ModConfig.Profile();
            if (var2.profiles.isEmpty() && var2.samples > 0) {
                var4.b = var2.learnedB;
                var4.samples = var2.samples;
            }

            var2.profiles.put(var3, var4);
        }

        return var4;
    }

    public static String profileName() {
        Minecraft var0 = Minecraft.getInstance();
        return var0.getUser() != null ? var0.getUser().getName() : "default";
    }

    public static void learn(double var0, double var2) {
        ModConfig.Rotation var4 = ModConfig.get().rotation;
        if (var4.learn && !active && Minecraft.getInstance().gui.screen() == null) {
            long var5 = System.nanoTime() / 1000000L;
            if (!(Math.hypot(var0, var2) < 0.02)) {
                if (segN == 0) {
                    segStart = var5;
                }

                if (segN < 600) {
                    segT[segN] = (float)(var5 - segStart);
                    segX[segN] = (float)var0;
                    segY[segN] = (float)var2;
                    segN++;
                }

                segLast = System.currentTimeMillis();
            }
        } else {
            segN = 0;
        }
    }

    private static void endSegment() {
        int var0 = segN;
        segN = 0;
        if (var0 >= 4) {
            float var1 = 0.0F;
            float var2 = 0.0F;
            float[] var3 = new float[var0];
            float[] var4 = new float[var0];

            for (int var5 = 0; var5 < var0; var5++) {
                var1 += segX[var5];
                var2 += segY[var5];
                var3[var5] = var1;
                var4[var5] = var2;
            }

            double var32 = Math.hypot(var1, var2);
            double var7 = segT[var0 - 1] + 8.0F;
            if (!(var32 < 8.0) && !(var32 > 270.0) && !(var7 < 40.0) && !(var7 > 1500.0)) {
                double var9 = var1 / var32;
                double var11 = var2 / var32;
                double var13 = -1.0;
                float var15 = 0.0F;

                for (int var16 = 1; var16 < var0; var16++) {
                    double var17 = Math.max(1.0F, segT[var16] - segT[var16 - 1]);
                    double var19 = Math.hypot(segX[var16], segY[var16]) / var17;
                    if (var19 > var13) {
                        var13 = var19;
                        var15 = segT[var16];
                    }
                }

                double var33 = Math.clamp(var15 / var7, 0.1, 0.9);
                double var18 = 0.0;
                double var20 = 0.0;

                for (int var22 = 0; var22 < var0; var22++) {
                    double var23 = var3[var22] * var9 + var4[var22] * var11;
                    double var25 = Math.abs(var3[var22] * var11 - var4[var22] * var9);
                    if (var22 < var0 - 1) {
                        var18 = Math.max(var18, var23);
                    }

                    var20 = Math.max(var20, var25);
                }

                boolean var34 = var18 > var32 * 1.015;
                double var35 = var34 ? Math.min(0.2, (var18 - var32) / var32) : 0.0;
                double var36 = Math.min(0.3, var20 / var32);
                double var27 = Math.clamp((var7 - 70.0) / (Math.log(1.0 + var32 / 4.0) / Math.log(2.0)), 30.0, 400.0);
                ModConfig.Profile var29 = profile(true);
                double var30 = Math.max(0.04, 1.0 / (var29.samples + 1));
                if (var29.samples == 0) {
                    var29.b = var27;
                    var29.peakAt = var33;
                    var29.curve = var36;
                } else {
                    var29.b = var29.b + (var27 - var29.b) * var30;
                    var29.peakAt = var29.peakAt + (var33 - var29.peakAt) * var30;
                    var29.curve = var29.curve + (var36 - var29.curve) * var30;
                }

                var29.overshootRate = var29.overshootRate + ((var34 ? 1 : 0) - var29.overshootRate) * Math.max(var30, 0.05);
                if (var34) {
                    var29.overshootSize = var29.overshootSize + (var35 - var29.overshootSize) * Math.max(var30, 0.08);
                }

                var29.samples++;
                if (var29.samples % 20 == 0 || var29.samples == 8) {
                    ModConfig.get().save();
                }
            }
        }
    }
}
