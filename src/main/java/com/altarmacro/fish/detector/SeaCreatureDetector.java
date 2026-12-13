package com.altarmacro.fish.detector;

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


import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;

public final class SeaCreatureDetector {
    private final DetectorConfig config;
    private final List<CreatureListener> listeners = new ArrayList<>();
    private final Map<Integer, TrackedCreature> tracked = new LinkedHashMap<>();
    private final Set<Integer> dead = new HashSet<>();
    private ClientLevel level;

    public SeaCreatureDetector(DetectorConfig var1) {
        this.config = var1;
    }

    public void addListener(CreatureListener var1) {
        this.listeners.add(var1);
    }

    public List<TrackedCreature> tracked() {
        return List.copyOf(this.tracked.values());
    }

    public void tick(Minecraft var1) {
        if (var1.level != this.level) {
            this.forgetAll();
            this.level = var1.level;
        }

        LocalPlayer var2 = var1.player;
        if (this.level != null && var2 != null) {
            this.updateTracked();
            FishingHook var3 = var2.fishing;
            if (var3 != null && !var3.isRemoved() && isHoldingRod(var2)) {
                this.scan(var3);
            }
        }
    }

    private static boolean isHoldingRod(LocalPlayer var0) {
        return var0.getMainHandItem().getItem() instanceof FishingRodItem || var0.getOffhandItem().getItem() instanceof FishingRodItem;
    }

    public void scan(FishingHook var1) {
        double var2 = this.config.scanRadius * this.config.scanRadius;

        for (Entity var5 : this.level.entitiesForRendering()) {
            if (!this.tracked.containsKey(var5.getId()) && !this.dead.contains(var5.getId()) && !(var5.distanceToSqr(var1) > var2)) {
                this.parse(var5).filter(var0 -> var0.health() > 0.0).ifPresent(var2x -> {
                    TrackedCreature var3 = new TrackedCreature(var5.getId(), var5.getUUID(), var2x);
                    this.tracked.put(var5.getId(), var3);
                    this.fire(var1xx -> var1xx.onCreatureDetected(var3));
                });
            }
        }
    }

    private void updateTracked() {
        ArrayList<TrackedCreature> var1 = new ArrayList<>();
        ArrayList<TrackedCreature> var2 = new ArrayList<>();
        Iterator var3 = this.tracked.values().iterator();

        while (var3.hasNext()) {
            TrackedCreature var4 = (TrackedCreature)var3.next();
            Entity var5 = this.level.getEntity(var4.entityId());
            if (var5 != null && !var5.isRemoved() && var5.getUUID().equals(var4.uuid())) {
                Optional var6 = this.parse(var5);
                if (!var6.isEmpty()) {
                    if (!((CreatureNameParser.Parsed)var6.get()).name().equals(var4.name())) {
                        var2.add(var4);
                        var3.remove();
                    } else {
                        var4.update((CreatureNameParser.Parsed)var6.get());
                        if (var4.health() <= 0.0) {
                            this.dead.add(var4.entityId());
                            var1.add(var4);
                            var3.remove();
                        }
                    }
                }
            } else {
                var2.add(var4);
                var3.remove();
            }
        }

        this.dead.removeIf(var1x -> this.level.getEntity(var1x) == null);
        var1.forEach(var1x -> this.fire(var1xxx -> var1xxx.onCreatureDied(var1x)));
        var2.forEach(var1x -> this.fire(var1xxx -> var1xxx.onCreatureLost(var1x)));
    }

    private Optional<CreatureNameParser.Parsed> parse(Entity var1) {
        Component var2 = var1.getCustomName();
        return var2 == null ? Optional.empty() : CreatureNameParser.parse(var2.getString(), this.config.creatureNames);
    }

    private void forgetAll() {
        List<TrackedCreature> var1 = List.copyOf(this.tracked.values());
        this.tracked.clear();
        this.dead.clear();
        var1.forEach(var1x -> this.fire(var1xxx -> var1xxx.onCreatureLost(var1x)));
    }

    private void fire(Consumer<CreatureListener> var1) {
        this.listeners.forEach(var1);
    }
}
