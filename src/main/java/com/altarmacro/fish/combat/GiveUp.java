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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Display.TextDisplay.TextRenderState;

public final class GiveUp {
    private static final Pattern HEART = Pattern.compile("[❤♥]");
    private static final Pattern ZERO_HEALTH = Pattern.compile("(?<![\\d.,])0(\\s*/\\s*[\\d.,]+[kKmMbB]?)?\\s*[❤♥]");
    private static final Pattern COLOUR_CODES = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final Set<Integer> skipped = new HashSet<>();

    private GiveUp() {
    }

    public static void skip(LivingEntity var0) {
        skipped.add(var0.getId());
    }

    public static void forget() {
        skipped.clear();
    }

    public static List<LivingEntity> filter(List<LivingEntity> var0) {
        if (skipped.isEmpty()) {
            return var0;
        } else {
            ArrayList<LivingEntity> var1 = new ArrayList<>(var0);
            var1.removeIf(var0x -> skipped.contains(var0x.getId()));
            return var1;
        }
    }

    public static AreaSweep.Result resolve(AreaSweep.Result var0, Minecraft var1, LocalPlayer var2, ModConfig var3) {
        if ("the area weapon is missing".equals(var0.reason())) {
            return var0;
        } else if (healthBarInSight(var1, var2, var3)) {
            return var0;
        } else {
            for (LivingEntity var5 : MobScanner.scan(var1, var2, var3)) {
                skipped.add(var5.getId());
            }

            return new AreaSweep.Result(AreaSweep.Status.CLEARED, "");
        }
    }

    private static boolean healthBarInSight(Minecraft var0, LocalPlayer var1, ModConfig var2) {
        double var3 = Math.max(var2.combat.radius, 10.0) + 3.0;

        for (Entity var6 : var0.level.entitiesForRendering()) {
            if (var6 != var1 && !(var1.distanceTo(var6) > var3)) {
                if (isHealthBar(var6.getCustomName())) {
                    return true;
                }

                if (var6 instanceof TextDisplay var7) {
                    TextRenderState var8 = var7.textRenderState();
                    if (var8 != null && isHealthBar(var8.text())) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static boolean isHealthBar(Component var0) {
        return var0 != null && isHealthText(var0.getString());
    }

    public static boolean isHealthText(String var0) {
        String var1 = COLOUR_CODES.matcher(var0).replaceAll("");
        return HEART.matcher(var1).find() && !ZERO_HEALTH.matcher(var1).find();
    }
}
