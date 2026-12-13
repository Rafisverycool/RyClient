package com.ryclient.fish.detection;

import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.detector.CreatureListener;
import com.ryclient.fish.detector.DetectorConfig;
import com.ryclient.fish.detector.SeaCreatureDetector;
import com.ryclient.fish.detector.TrackedCreature;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;

public final class DetectionBridge {
    private static final int AFTER_REEL_TICKS = 100;
    private static SeaCreatureDetector detector;
    private static final Set<Integer> targeted = new HashSet<>();
    private static int pendingKills;
    private FishingHook lastHook;
    private int ticksSinceHook;
    private ClientLevel level;

    public void init() {
        detector = new SeaCreatureDetector(DetectorConfig.load());
        detector.addListener(new CreatureListener() {
            {
                Objects.requireNonNull(DetectionBridge.this);
                Objects.requireNonNull(DetectionBridge.this);
                Objects.requireNonNull(DetectionBridge.this);
            }

            @Override
            public void onCreatureDetected(TrackedCreature var1) {
                DetectionBridge.report("Detected " + var1.describe());
            }

            @Override
            public void onCreatureDied(TrackedCreature var1) {
                DetectionBridge.countKill(var1);
                DetectionBridge.report(var1.name() + " died");
            }

            @Override
            public void onCreatureLost(TrackedCreature var1) {
                DetectionBridge.targeted.remove(var1.entityId());
                String var2 = var1.name();
                DetectionBridge.report("Lost " + var2 + " (" + var1.healthText() + ")");
            }
        });
    }

    public static List<TrackedCreature> tracked() {
        return detector == null ? List.of() : detector.tracked();
    }

    public static void markTargeted(int var0) {
        targeted.add(var0);
    }

    public static int takeKills() {
        int var0 = pendingKills;
        pendingKills = 0;
        return var0;
    }

    private static void countKill(TrackedCreature var0) {
        if (targeted.remove(var0.entityId())) {
            Minecraft var1 = Minecraft.getInstance();
            Entity var2 = var1.level == null ? null : var1.level.getEntity(var0.entityId());
            if (var2 instanceof ArmorStand) {
                pendingKills++;
            }
        }
    }

    public void tick(Minecraft var1) {
        if (var1.level != this.level) {
            this.level = var1.level;
            this.lastHook = null;
            targeted.clear();
            pendingKills = 0;
        }

        detector.tick(var1);
        LocalPlayer var2 = var1.player;
        if (var2 != null && var1.level != null) {
            FishingHook var3 = var2.fishing;
            if (var3 != null && !var3.isRemoved()) {
                if (holdsRod(var2)) {
                    this.lastHook = var3;
                    this.ticksSinceHook = 0;
                }
            } else if (this.lastHook != null) {
                if (++this.ticksSinceHook > 100) {
                    this.lastHook = null;
                } else {
                    detector.scan(this.lastHook);
                }
            }
        }
    }

    private static boolean holdsRod(LocalPlayer var0) {
        return var0.getMainHandItem().getItem() instanceof FishingRodItem || var0.getOffhandItem().getItem() instanceof FishingRodItem;
    }

    private static void report(String var0) {
        AutoFishClient.LOGGER.info(var0);
        LocalPlayer var1 = Minecraft.getInstance().player;
        if (var1 != null) {
            Component.literal("[SeaCreature] " + var0);
        }
    }
}
