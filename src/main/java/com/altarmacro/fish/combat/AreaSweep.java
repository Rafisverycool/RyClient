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
import com.altarmacro.fish.core.Jitter;
import com.altarmacro.fish.detection.DetectionBridge;
import com.altarmacro.fish.player.HotbarResolver;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.ViewControl;
import com.altarmacro.fish.player.Walker;
import com.altarmacro.fish.stats.SessionStats;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class AreaSweep {
    private final SessionStats stats;
    private final ViewControl view;
    private final Set<LivingEntity> engaged = new HashSet<>();
    private double cooldownLeft;
    private double lastGap = 20.0;
    private int ticks;
    private int selectedAtTick = -1;
    private int activations;
    private int emptyTicks;
    private int burstLeft;

    public AreaSweep(SessionStats var1, ViewControl var2) {
        this.stats = var1;
        this.view = var2;
    }

    public void begin() {
        Jitter.newSweep();
        this.ticks = 0;
        this.selectedAtTick = -1;
        this.activations = 0;
        this.emptyTicks = 0;
        this.burstLeft = 0;
    }

    public void reset() {
        GiveUp.forget();
        this.begin();
        this.engaged.clear();
    }

    public float cooldownFraction() {
        return 1.0F - (float)Math.min(1.0, Math.max(0.0, this.cooldownLeft) / Math.max(1.0, this.lastGap));
    }

    public void tickAlways() {
        if (this.cooldownLeft > 0.0) {
            this.cooldownLeft--;
        }

        Iterator var1 = this.engaged.iterator();

        while (var1.hasNext()) {
            LivingEntity var2 = (LivingEntity)var1.next();
            if (var2.isDeadOrDying()) {
                this.stats.addKill();
                var1.remove();
            } else if (var2.isRemoved()) {
                var1.remove();
            }
        }

        for (int var3 = DetectionBridge.takeKills(); var3 > 0; var3--) {
            this.stats.addKill();
        }
    }

    public AreaSweep.Result tick(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        ModConfig.Combat var4 = var3.combat;
        boolean var5 = var4.killMode == 2;
        if (++this.ticks > var4.timeoutTicks) {
            Walker.stop();
            return GiveUp.resolve(AreaSweep.Result.failed("the mob sweep timed out"), var1, var2, var3);
        } else {
            List<LivingEntity> var6 = MobScanner.scan(var1, var2, var3);
            if (var6.isEmpty()) {
                Walker.halt();
                return ++this.emptyTicks >= Jitter.clearConfirmTicks(var4) ? AreaSweep.Result.CLEARED : AreaSweep.Result.RUNNING;
            } else {
                this.emptyTicks = 0;
                int var7 = HotbarResolver.findWeapon(var2, var3);
                if (var7 < 0) {
                    Walker.stop();
                    return GiveUp.resolve(AreaSweep.Result.failed("the area weapon is missing"), var1, var2, var3);
                } else if (var2.getInventory().getSelectedSlot() != var7) {
                    PlayerActions.selectSlot(var2, var7);
                    this.selectedAtTick = this.ticks;
                    return AreaSweep.Result.RUNNING;
                } else if (this.selectedAtTick >= 0 && this.ticks - this.selectedAtTick < Jitter.slotSwitchDelayTicks(var3.timing)) {
                    return AreaSweep.Result.RUNNING;
                } else {
                    LivingEntity var8 = var6.stream().min(Comparator.comparingDouble(var2::distanceToSqr)).orElseThrow();
                    if (var5) {
                        return this.melee(var1, var2, var4, var6, var8);
                    } else {
                        boolean var9 = var4.killMode != 0 || this.view.aimAt(var2, var8);
                        if (this.cooldownLeft > 0.0 || var2.getCooldowns().isOnCooldown(var2.getInventory().getItem(var7)) || !var9) {
                            return AreaSweep.Result.RUNNING;
                        } else if (this.activations >= var4.maxActivations) {
                            return GiveUp.resolve(AreaSweep.Result.failed("mobs remain after " + this.activations + " uses"), var1, var2, var3);
                        } else {
                            this.engaged.addAll(var6);
                            PlayerActions.useHeldItem(var1, var2);
                            this.activations++;
                            this.nextClick(var4);
                            return AreaSweep.Result.RUNNING;
                        }
                    }
                }
            }
        }
    }

    private AreaSweep.Result melee(Minecraft var1, LocalPlayer var2, ModConfig.Combat var3, List<LivingEntity> var4, LivingEntity var5) {
        this.view.aimAt(var2, var5);
        Vec3 var6 = var2.getEyePosition();
        AABB var7 = var5.getBoundingBox();
        double var8 = var6.distanceTo(
            new Vec3(Math.clamp(var6.x, var7.minX, var7.maxX), Math.clamp(var6.y, var7.minY, var7.maxY), Math.clamp(var6.z, var7.minZ, var7.maxZ))
        );
        if (var8 > var3.meleeReach) {
            Walker.Status var10 = Walker.walkTo(var1, var2, var5.position(), Math.max(1.0, var3.meleeReach - 0.8), var5);
            if (var10 == Walker.Status.FAILED) {
                Walker.stop();
                GiveUp.skip(var5);
                return AreaSweep.Result.RUNNING;
            }
        } else {
            Walker.halt();
        }

        if (this.cooldownLeft > 0.0) {
            return AreaSweep.Result.RUNNING;
        } else {
            if (var1.hitResult instanceof EntityHitResult var13 && var13.getEntity() instanceof LivingEntity var11 && var4.contains(var11)) {
                this.engaged.add(var11);
                PlayerActions.attack(var1);
                this.nextClick(var3);
            }

            return AreaSweep.Result.RUNNING;
        }
    }

    private void nextClick(ModConfig.Combat var1) {
        ThreadLocalRandom var2 = ThreadLocalRandom.current();
        double var3 = 20.0 / Math.max(0.5, var1.cps) * Math.clamp(1.0 + var2.nextGaussian() * 0.16, 0.65, 1.45);
        this.lastGap = var3;
        this.cooldownLeft = Math.max(0.0, this.cooldownLeft) + var3;
    }

    public record Result(AreaSweep.Status status, String reason) {
        private static final AreaSweep.Result RUNNING = new AreaSweep.Result(AreaSweep.Status.RUNNING, "");
        private static final AreaSweep.Result CLEARED = new AreaSweep.Result(AreaSweep.Status.CLEARED, "");

        private static AreaSweep.Result failed(String var0) {
            return new AreaSweep.Result(AreaSweep.Status.FAILED, var0);
        }
    }

    public static enum Status {
        RUNNING,
        CLEARED,
        FAILED;

        private static AreaSweep.Status[] $values() {
            return new AreaSweep.Status[]{RUNNING, CLEARED, FAILED};
        }
    }
}
