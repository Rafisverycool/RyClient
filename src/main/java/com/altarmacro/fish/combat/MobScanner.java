package com.altarmacro.fish.combat;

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
import com.altarmacro.fish.detection.DetectionBridge;
import com.altarmacro.fish.detector.TrackedCreature;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

public final class MobScanner {
    private MobScanner() {
    }

    public static boolean anyNearby(Minecraft var0, LocalPlayer var1, ModConfig var2) {
        return !scan(var0, var1, var2).isEmpty();
    }

    public static List<LivingEntity> scan(Minecraft var0, LocalPlayer var1, ModConfig var2) {
        ArrayList<LivingEntity> var3 = new ArrayList<>();
        if (var0.level == null) {
            return GiveUp.filter(var3);
        } else {
            double var4 = var2.combat.radius * var2.combat.radius;

            for (Entity var7 : var2.combat.onlyOwnCatches ? List.<Entity>of() : var0.level.entitiesForRendering()) {
                if (var7 instanceof LivingEntity var8
                    && !(var8 instanceof Player)
                    && !(var8 instanceof ArmorStand)
                    && isAliveAndInRange(var8, var1, var4)
                    && isTarget(var8, var2.combat)) {
                    var3.add(var8);
                }
            }

            List<LivingEntity> var11 = List.copyOf(var3);

            for (TrackedCreature var13 : DetectionBridge.tracked()) {
                if (!(var13.health() <= 0.0)
                    && var0.level.getEntity(var13.entityId()) instanceof LivingEntity var10
                    && !var3.contains(var10)
                    && isAliveAndInRange(var10, var1, var4)) {
                    var3.add(var10);
                    if (var11.stream().noneMatch(var1x -> isTagOf(var10, var1x))) {
                        DetectionBridge.markTargeted(var13.entityId());
                    }
                }
            }

            return GiveUp.filter(var3);
        }
    }

    private static boolean isAliveAndInRange(LivingEntity var0, LocalPlayer var1, double var2) {
        return !var0.isRemoved() && !var0.isDeadOrDying() && var0.distanceToSqr(var1) <= CowTargets.rangeSquared(var0, var2);
    }

    private static boolean isTagOf(LivingEntity var0, LivingEntity var1) {
        double var2 = var0.getX() - var1.getX();
        double var4 = var0.getZ() - var1.getZ();
        return var2 * var2 + var4 * var4 <= 1.0 && Math.abs(var0.getY() - var1.getY()) <= 4.0;
    }

    private static boolean isTarget(LivingEntity var0, ModConfig.Combat var1) {
        String var2 = EntityType.getKey(var0.getType()).toString();
        if (var1.ignoredEntityTypes.contains(var2)) {
            return false;
        } else if (var0 instanceof Enemy || CowTargets.extraTypes(var1).contains(var2)) {
            return true;
        } else if (!var0.hasCustomName()) {
            return false;
        } else {
            String var3 = var0.getCustomName().getString();
            return var1.extraNameContains.stream().anyMatch(var1x -> var1x != null && !var1x.isEmpty() && var3.contains(var1x));
        }
    }
}
