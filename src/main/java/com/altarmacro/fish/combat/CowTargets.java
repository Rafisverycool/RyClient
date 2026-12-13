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
