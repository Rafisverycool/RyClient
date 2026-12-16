package com.ryclient.rotation;

import com.ryclient.combat.Fighter;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.foraging.Forager;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MinerLearning;
import com.ryclient.pathfinding.LookAt;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Turning the camera: the public API every macro uses. How it turns lives in HumanRotation, BlatantRotation and PlainRotation. */
public final class Rotator {
    static boolean active;
    static Entity trackEntity;
    static float goalYaw;
    static float goalPitch;
    static float fromYaw;
    static float fromPitch;
    static float toYaw;
    static float toPitch;
    static float overshoot;
    static float u1 = 0.33333334F;
    static float u2 = 0.6666667F;
    static float c1;
    static float c2;
    static float driftYaw;
    static float driftPitch;
    static boolean drifting;
    static boolean freshMove;
    static long moveStart;
    static long moveDur;
    static boolean correcting;
    static double remX;
    static double remY;
    static long lastFrame;
    static double noisePhase = ThreadLocalRandom.current().nextDouble(100.0);
    static boolean steering;
    static boolean releaseOnArrive;
    static float speedMul = 1.0F;
    static boolean glide;
    static double aimJit;
    static long aimRoll;
    static final double PLAIN_MS = 60.0;
    static int softMs;
    static double velYaw;
    static double velPitch;
    static double aimOffset = 0.5;
    static float warp = 1.0F;
    static boolean skipReaction;

    private Rotator() {
    }

    /** What a turn is for, so etherwarp and AOTV aiming can each have their own speed multiplier. */
    public enum Aim { NORMAL, ETHER, AOTV }

    /** What the current turn is for. */
    static Aim aim = Aim.NORMAL;
    private static Aim nextAim = Aim.NORMAL;

    /** The next lookAt is for this (used when the call goes through someone else's look helper). */
    public static void nextAim(Aim kind) {
        nextAim = kind;
    }

    public static void lookAt(Aim kind, float yaw, float pitch) {
        nextAim = kind;
        lookAt(yaw, pitch, 1.0F);
    }

    public static void lookAt(float var0, float var1) {
        lookAt(var0, var1, 1.0F);
    }

    /** Set while an insta-mine sweep is being planned: a short, fast flick with no reaction pause. */
    static boolean sweep;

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
        aim = nextAim;
        nextAim = Aim.NORMAL;
        steering = false;
        glide = false;
        trackEntity = null;
        releaseOnArrive = false;
        speedMul = var2;
        HumanRotation.setGoal(var0, Math.clamp(var1, -90.0F, 90.0F));
    }

    public static void steer(float var0, float var1) {
        aim = Aim.NORMAL;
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
                    HumanRotation.startMove(var2, var0, var1);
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
        aim = Aim.NORMAL;
        steering = false;
        if (var0 != trackEntity) {
            aimOffset = ThreadLocalRandom.current().nextDouble(0.25, 0.7);
        }

        trackEntity = var0;
        releaseOnArrive = false;
        speedMul = Commissions.running() ? MinerLearning.turnSpeed() : 1.0F;
        glide = Commissions.running();
        float[] var1 = trackAngles(var0);
        if (var1 != null) {
            if (glide) {
                HumanRotation.glideGoal(var1[0], var1[1]);
            } else {
                HumanRotation.setGoal(var1[0], var1[1]);
            }
        }
    }

    static float[] trackAngles(Entity var0) {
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

    public static boolean busy() {
        return !PlainRotation.plain && !BlatantRotation.blatant() ? active && (System.currentTimeMillis() - moveStart < moveDur || correcting) : active && !aimed(1.0F);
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

    public static void frame() {
        Minecraft var0 = Minecraft.getInstance();
        LocalPlayer var1 = var0.player;
        long var2 = System.currentTimeMillis();
        long var4 = lastFrame == 0L ? 16L : Math.min(100L, var2 - lastFrame);
        lastFrame = var2;
        RotationLearner.tick(var2);

        if (active && var1 != null) {
            if (PlainRotation.plain) {
                PlainRotation.plainFrame(var1, var4);
            } else if (BlatantRotation.blatant()) {
                if (trackEntity != null && !trackEntity.isRemoved()) {
                    float[] var25 = anglesTo(trackEntity);
                    goalYaw = var1.getYRot() + wrap(var25[0] - var1.getYRot());
                    goalPitch = Math.clamp(var25[1], -90.0F, 90.0F);
                }

                BlatantRotation.blatantFrame(var0, var1, var4);
            } else {
                HumanRotation.frame(var0, var1, var2, var4);
            }
        }
        RotLog.frame(var1, var2, var4);
    }

    /** Extra AOTV turn speed the air flight asks for during a big turn (1 = normal). */
    public static float aimBoost = 1.0F;

    public static int multiplier(ModConfig.Rotation var0) {
        // warps and AOTV hops turn 1.5x faster than the slider says: slow aiming made every warp drag
        if (aim == Aim.ETHER) {
            return Math.round(var0.etherSpeed * 1.5F);
        } else if (aim == Aim.AOTV) {
            return Math.round(var0.aotvSpeed * 1.5F * (com.ryclient.pathfinding.aotv.AirGo.running() ? aimBoost : 1.0F));
        } else if (Hunter.running()) {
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

    public static float wrap(float var0) {
        var0 %= 360.0F;
        if (var0 >= 180.0F) {
            var0 -= 360.0F;
        }

        if (var0 < -180.0F) {
            var0 += 360.0F;
        }

        return var0;
    }

    // ---- moved: kept as one-liners so callers can keep using Rotator ----
    public static void plain(boolean on) {
        PlainRotation.plain(on);
    }

    public static void soft(int ms) {
        PlainRotation.soft(ms);
    }

    public static double plainLag() {
        return PlainRotation.plainLag();
    }

    public static boolean blatant() {
        return BlatantRotation.blatant();
    }

    public static ModConfig.Profile learned() {
        return RotationLearner.learned();
    }

    public static ModConfig.Profile profile(boolean create) {
        return RotationLearner.profile(create);
    }

    public static String profileName() {
        return RotationLearner.profileName();
    }

    public static void learn(double dx, double dy) {
        RotationLearner.learn(dx, dy);
    }

    public static final String[] SHAPES = HumanRotation.SHAPES;

}
