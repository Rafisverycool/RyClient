package com.ryclient.fish.combat;

import com.ryclient.fish.config.ModConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

public final class CowTargets {
    public static final double COW_RANGE = 10.0;
    private static final List<String> COWS = List.of("minecraft:mooshroom", "minecraft:cow");

    private CowTargets() {
    }

    public static List<String> extraTypes(ModConfig.Combat var0) {
        ArrayList var1 = new ArrayList<>(var0.extraEntityTypes);
        var1.addAll(COWS);
        return var1;
    }

    public static double rangeSquared(LivingEntity var0, double var1) {
        return isCow(EntityType.getKey(var0.getType()).toString()) ? Math.max(var1, 100.0) : var1;
    }

    static boolean isCow(String var0) {
        return COWS.contains(var0);
    }
}
