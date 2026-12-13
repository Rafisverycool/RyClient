package com.ryclient.rotation;

import com.ryclient.fish.config.ModConfig;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Learns how you turn (timing, peak, curve, overshoot) from your own mouse flicks, per account. */
final class RotationLearner {
    private RotationLearner() {
    }

    static final int SEG_MAX = 600;
    static final float[] segT = new float[600];
    static final float[] segX = new float[600];
    static final float[] segY = new float[600];
    static int segN;
    static long segStart;
    static long segLast;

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
        if (var4.learn && !Rotator.active && Minecraft.getInstance().gui.screen() == null) {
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

    static void endSegment() {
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

    /** A drag of your own that paused for 90 ms is one finished flick: learn from it. */
    static void tick(long now) {
        if (segN > 0 && now - segLast > 90L) {
            endSegment();
        }
    }

}
