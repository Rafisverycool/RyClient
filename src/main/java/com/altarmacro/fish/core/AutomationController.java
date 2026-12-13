package com.altarmacro.fish.core;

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


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.combat.AreaSweep;
import com.altarmacro.fish.combat.MobScanner;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.fishing.BiteDetector;
import com.altarmacro.fish.player.CameraControl;
import com.altarmacro.fish.player.HotbarResolver;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.ViewControl;
import com.altarmacro.fish.player.Walker;
import com.altarmacro.fish.safety.PauseCause;
import com.altarmacro.fish.safety.SafetyMonitor;
import com.altarmacro.fish.sound.SoundFx;
import com.altarmacro.fish.stats.EventLog;
import com.altarmacro.fish.stats.SessionStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;

public final class AutomationController {
    private final SessionStats stats;
    private final BiteDetector biteDetector;
    private final EventLog events;
    private final SafetyMonitor safety = new SafetyMonitor();
    private final CameraControl camera = new CameraControl();
    private final ViewControl view = new ViewControl();
    private final AreaSweep sweep;
    private boolean enabled;
    private AutomationState state = AutomationState.IDLE;
    private int ticksInState;
    private PauseCause pauseCause;
    private ClientLevel startLevel;
    private int usedAtTick = -1;
    private int selectedAtTick = -1;
    private int failuresInRow;
    private Vec3 home;

    public AutomationController(SessionStats var1, BiteDetector var2, EventLog var3) {
        this.events = var3;
        this.stats = var1;
        this.biteDetector = var2;
        this.sweep = new AreaSweep(var1, this.view);
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public AutomationState state() {
        return this.state;
    }

    public String pauseReason() {
        return this.pauseCause == null ? "" : this.pauseCause.reason();
    }

    public boolean pauseResumesAutomatically() {
        return this.pauseCause != null && this.pauseCause.autoResume();
    }

    public AutomationController.Progress progress() {
        if (!this.enabled) {
            return null;
        } else {
            ModConfig var1 = ModConfig.get();
            ModConfig.Timing var2 = var1.timing;

            return switch (this.state) {
                case IDLE -> progress("Next cast", this.ticksInState, Jitter.castDelayTicks(var2));
                case CASTING -> progress("Waiting for bobber", this.ticksInState, var2.castTimeoutTicks);
                case WAITING_FOR_BITE -> progress("Time until recast", this.ticksInState, Jitter.biteTimeoutTicks(var2));
                case REELING -> this.usedAtTick < 0
                    ? progress("Reeling soon", this.ticksInState, Jitter.reelDelayTicks(var2))
                    : progress("Picking up catch", this.ticksInState - this.usedAtTick, Jitter.pickupDelayTicks(var2));
                case COMBAT_SWEEP -> new AutomationController.Progress(
                    var1.combat.killMode == 2 ? "Next hit" : "Ability charging", this.sweep.cooldownFraction()
                );
                case RETURNING -> null;
                case PAUSED -> null;
            };
        }
    }

    private static AutomationController.Progress progress(String var0, int var1, int var2) {
        return new AutomationController.Progress(var0, var2 <= 0 ? 1.0F : Math.clamp((float)var1 / var2, 0.0F, 1.0F));
    }

    public void toggle(Minecraft var1) {
        if (this.enabled) {
            this.stop(var1, "turned off");
            SoundFx.toggled(false);
        } else {
            this.start(var1);
            if (this.enabled) {
                SoundFx.toggled(true);
            }
        }
    }

    private void start(Minecraft var1) {
        LocalPlayer var2 = var1.player;
        if (var2 != null && var1.level != null) {
            if (HotbarResolver.findRod(var2, ModConfig.get()) < 0) {
                message(var1, "No fishing rod found in your hotbar. Check the rod setting.");
            } else {
                this.enabled = true;
                this.startLevel = var1.level;
                this.failuresInRow = 0;
                this.pauseCause = null;
                this.safety.anchor(var2);
                this.home = var2.position();
                this.camera.forget();
                this.view.forget();
                this.view.anchor(var2);
                this.sweep.reset();
                this.resumeFishing(var2);
                this.events.add("Automation started");
                message(var1, "Automation is ON.");
            }
        }
    }

    public void stop(Minecraft var1, String var2) {
        if (this.enabled) {
            if (var1.level == this.startLevel) {
                this.view.restoreAfterAim(var1.player);
                this.camera.restore(var1.player);
            } else {
                this.camera.forget();
            }

            Walker.stop();
            if (var1.level != this.startLevel) {
                Rotator.release();
            }

            this.view.forget();
            this.enabled = false;
            this.pauseCause = null;
            this.startLevel = null;
            this.biteDetector.disarm();
            this.sweep.reset();
            this.transition(AutomationState.IDLE);
            Rotator.settle();
            this.events.add("Stopped: " + var2);
            message(var1, "Automation is OFF (" + var2 + ").");
        }
    }

    public void tick(Minecraft var1) {
        if (this.enabled) {
            LocalPlayer var2 = var1.player;
            if (var2 != null && var1.level != null && var1.level == this.startLevel) {
                ModConfig var3 = ModConfig.get();
                boolean var4 = this.state == AutomationState.RETURNING || this.state == AutomationState.COMBAT_SWEEP && var3.combat.killMode == 2;
                PauseCause var5 = this.safety.check(var1, var2, var3, var4);
                if (this.state == AutomationState.PAUSED) {
                    this.tickPaused(var1, var2, var5);
                } else if (var5 != null) {
                    this.pause(var1, var5);
                } else {
                    this.stats.tickActive();
                    this.sweep.tickAlways();
                    this.ticksInState++;
                    this.updateCamera(var2, var3);
                    switch (this.state) {
                        case IDLE:
                            this.tickIdle(var1, var2, var3);
                            break;
                        case CASTING:
                            this.tickCasting(var1, var2, var3);
                            break;
                        case WAITING_FOR_BITE:
                            this.tickWaiting(var1, var2, var3);
                            break;
                        case REELING:
                            this.tickReeling(var1, var2, var3);
                            break;
                        case COMBAT_SWEEP:
                            this.tickCombat(var1, var2, var3);
                            break;
                        case RETURNING:
                            this.tickReturning(var1, var2, var3);
                        case PAUSED:
                    }
                }
            } else {
                this.stop(var1, "the world changed or the connection was lost");
            }
        }
    }

    private void tickPaused(Minecraft var1, LocalPlayer var2, PauseCause var3) {
        if (this.pauseCause.autoResume()) {
            if (var3 == null) {
                if ("knocked back, checking your spot".equals(this.pauseCause.reason())) {
                    this.events.add("Spot OK, fishing again");
                }

                this.pauseCause = null;
                this.resumeFishing(var2);
            } else if (!var3.autoResume()) {
                this.pause(var1, var3);
            }
        }
    }

    private void updateCamera(LocalPlayer var1, ModConfig var2) {
        boolean var3 = var2.combat.lookStraightDown;
        if (this.state != AutomationState.RETURNING && (this.state != AutomationState.COMBAT_SWEEP || var2.combat.killMode == 1)) {
            if (var3) {
                this.camera.lookDown(var1);
            } else {
                this.camera.restore(var1);
            }
        }
    }

    private void tickIdle(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        if (var3.combat.enabled && MobScanner.anyNearby(var1, var2, var3)) {
            this.transition(var2.fishing != null ? AutomationState.REELING : AutomationState.COMBAT_SWEEP);
        } else if (this.ticksInState >= Jitter.castDelayTicks(var3.timing)) {
            this.transition(AutomationState.CASTING);
        }
    }

    private void tickCasting(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        FishingHook var4 = var2.fishing;
        if (var4 != null) {
            this.biteDetector.arm(var4);
            this.transition(AutomationState.WAITING_FOR_BITE);
        } else if (this.ticksInState > var3.timing.castTimeoutTicks) {
            this.fail(var1, var3, "the cast produced no bobber", AutomationState.IDLE);
        } else if (this.usedAtTick < 0 && !Rotator.busy() && this.holdRod(var1, var2, var3)) {
            PlayerActions.useHeldItem(var1, var2);
            this.usedAtTick = this.ticksInState;
        }
    }

    private void tickWaiting(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        FishingHook var4 = var2.fishing;
        if (var4 != null && !var4.isRemoved()) {
            boolean var5 = this.ticksInState > var3.bite.settleTicks;
            this.view.antiAfkTick(var2, var3.antiAfk, var3.combat.lookStraightDown);
            String var6 = this.biteDetector.poll(var1, var3, var5);
            if (var6 != null) {
                AutoFishClient.LOGGER.info("Bite detected via {}", var6);
                this.stats.addBite();
                this.events.add("Bite!");
                SoundFx.bite();
                this.failuresInRow = 0;
                this.transition(AutomationState.REELING);
            } else if (var5 && var3.combat.enabled && var3.combat.sweepWhileWaiting && MobScanner.anyNearby(var1, var2, var3)) {
                this.transition(AutomationState.REELING);
            } else if (this.ticksInState > Jitter.biteTimeoutTicks(var3.timing)) {
                this.fail(var1, var3, "no bite before the timeout", AutomationState.REELING);
            }
        } else {
            this.fail(var1, var3, "the bobber disappeared", AutomationState.IDLE);
        }
    }

    private void tickReeling(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        ModConfig.Timing var4 = var3.timing;
        int var5 = Jitter.reelDelayTicks(var4) + Jitter.slotSwitchDelayTicks(var4) + Jitter.pickupDelayTicks(var4) + var4.castTimeoutTicks;
        if (this.ticksInState > var5) {
            this.fail(var1, var3, "reeling in took too long", AutomationState.IDLE);
        } else if (this.usedAtTick < 0) {
            if (this.ticksInState >= Jitter.reelDelayTicks(var4)) {
                if (var2.fishing == null) {
                    this.usedAtTick = this.ticksInState;
                } else if (this.holdRod(var1, var2, var3)) {
                    PlayerActions.useHeldItem(var1, var2);
                    this.usedAtTick = this.ticksInState;
                    this.biteDetector.disarm();
                }
            }
        } else if (this.ticksInState - this.usedAtTick >= Jitter.pickupDelayTicks(var4) && var2.fishing == null) {
            boolean var6 = var3.combat.enabled && MobScanner.anyNearby(var1, var2, var3);
            this.transition(var6 ? AutomationState.COMBAT_SWEEP : AutomationState.IDLE);
        }
    }

    private void tickCombat(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        AreaSweep.Result var4 = this.sweep.tick(var1, var2, var3);
        switch (var4.status()) {
            case RUNNING:
            default:
                break;
            case CLEARED:
                this.events.add("Area cleared");
                SoundFx.areaCleared();
                Walker.stop();
                if (var3.combat.killMode == 2 && this.home != null && var2.position().distanceTo(this.home) > 0.8) {
                    this.transition(AutomationState.RETURNING);
                } else {
                    this.view.restoreAfterAim(var2);
                    int var5 = HotbarResolver.findRod(var2, var3);
                    if (var5 >= 0) {
                        PlayerActions.selectSlot(var2, var5);
                    }

                    this.transition(AutomationState.IDLE);
                }
                break;
            case FAILED:
                Walker.stop();
                this.pause(var1, PauseCause.manual(var4.reason()));
        }
    }

    private void tickReturning(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        if (this.home != null && this.ticksInState <= 400) {
            Walker.Status var4 = Walker.walkTo(var1, var2, this.home, 0.3, null);
            if (var4 == Walker.Status.FAILED) {
                this.pause(var1, PauseCause.manual("could not walk back to your fishing spot"));
            } else if (var4 == Walker.Status.ARRIVED) {
                Walker.stop();
                this.safety.reanchorHome();
                this.view.restoreAfterAim(var2);
                if (this.view.anchorYaw() != null) {
                    Rotator.lookAt(this.view.anchorYaw(), var3.combat.lookStraightDown ? 90.0F : this.view.anchorPitch());
                    Rotator.settle();
                }

                int var5 = HotbarResolver.findRod(var2, var3);
                if (var5 >= 0) {
                    PlayerActions.selectSlot(var2, var5);
                }

                this.transition(AutomationState.IDLE);
            }
        } else {
            this.pause(var1, PauseCause.manual("could not walk back to your fishing spot"));
        }
    }

    private boolean holdRod(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        int var4 = HotbarResolver.findRod(var2, var3);
        if (var4 < 0) {
            this.pause(var1, PauseCause.manual("the fishing rod is missing"));
            return false;
        } else if (var2.getInventory().getSelectedSlot() != var4) {
            PlayerActions.selectSlot(var2, var4);
            this.selectedAtTick = this.ticksInState;
            return false;
        } else {
            return this.selectedAtTick < 0 || this.ticksInState - this.selectedAtTick >= Jitter.slotSwitchDelayTicks(var3.timing);
        }
    }

    private void fail(Minecraft var1, ModConfig var2, String var3, AutomationState var4) {
        this.failuresInRow++;
        this.events.add("Error: " + var3);
        AutoFishClient.LOGGER.warn("Failure {}/{}: {}", new Object[]{this.failuresInRow, var2.timing.maxFailuresInRow, var3});
        if (this.failuresInRow >= var2.timing.maxFailuresInRow) {
            this.pause(var1, PauseCause.manual(var3 + " several times in a row"));
        } else {
            this.transition(var4);
        }
    }

    private void resumeFishing(LocalPlayer var1) {
        this.sweep.reset();
        if (var1.fishing != null) {
            this.biteDetector.arm(var1.fishing);
            this.transition(AutomationState.WAITING_FOR_BITE);
        } else {
            this.biteDetector.disarm();
            this.transition(AutomationState.IDLE);
        }
    }

    private void pause(Minecraft var1, PauseCause var2) {
        Walker.stop();
        this.pauseCause = var2;
        this.view.restoreAfterAim(var1.player);
        this.camera.restore(var1.player);
        this.biteDetector.disarm();
        this.transition(AutomationState.PAUSED);
        Rotator.settle();
        if ("knocked back, checking your spot".equals(var2.reason())) {
            this.events.add("Knocked back");
        }

        if (!var2.autoResume()) {
            this.events.add("Paused: " + var2.reason());
            message(var1, "PAUSED: " + var2.reason() + ". Press the toggle key twice to restart.");
        }
    }

    private void transition(AutomationState var1) {
        Jitter.newCycle();
        this.state = var1;
        this.ticksInState = 0;
        this.usedAtTick = -1;
        this.selectedAtTick = -1;
        if (var1 == AutomationState.COMBAT_SWEEP) {
            this.sweep.begin();
        }
    }

    private static void message(Minecraft var0, String var1) {
        if (var0.player != null) {
            Component.literal("[AutoFish] " + var1);
        }
    }

    public record Progress(String label, float fraction) {
    }
}
