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


import com.altarmacro.fish.config.ModConfig;
import java.util.concurrent.ThreadLocalRandom;

public final class Jitter {
    private static final double SPREAD = 0.15;
    private static final Jitter.Delay CAST = new Jitter.Delay(true);
    private static final Jitter.Delay SLOT = new Jitter.Delay(false);
    private static final Jitter.Delay REEL = new Jitter.Delay(false);
    private static final Jitter.Delay PICKUP = new Jitter.Delay(false);
    private static final Jitter.Delay BITE_TIMEOUT = new Jitter.Delay(false);
    private static final Jitter.Delay CLEAR_CONFIRM = new Jitter.Delay(false);
    private static final Jitter.Delay COOLDOWN = new Jitter.Delay(false);

    private Jitter() {
    }

    public static void newCycle() {
        CAST.expire();
        REEL.expire();
        PICKUP.expire();
        BITE_TIMEOUT.expire();
    }

    public static void newSlotSwitch() {
        SLOT.expire();
    }

    public static void newSweep() {
        CLEAR_CONFIRM.expire();
    }

    public static int castDelayTicks(ModConfig.Timing var0) {
        return CAST.range(var0.castDelayTicks, var0.castDelayMaxTicks);
    }

    public static int slotSwitchDelayTicks(ModConfig.Timing var0) {
        return SLOT.get(var0.slotSwitchDelayTicks);
    }

    public static int reelDelayTicks(ModConfig.Timing var0) {
        return REEL.range(var0.reelDelayTicks, var0.reelDelayMaxTicks);
    }

    public static int pickupDelayTicks(ModConfig.Timing var0) {
        return PICKUP.get(var0.pickupDelayTicks);
    }

    public static int biteTimeoutTicks(ModConfig.Timing var0) {
        return BITE_TIMEOUT.get(var0.biteTimeoutTicks);
    }

    public static int clearConfirmTicks(ModConfig.Combat var0) {
        return CLEAR_CONFIRM.get(var0.clearConfirmTicks);
    }

    public static int nextCooldown(ModConfig.Combat var0) {
        COOLDOWN.expire();
        return COOLDOWN.get(var0.abilityCooldownTicks);
    }

    public static int shownCooldown(ModConfig.Combat var0) {
        return COOLDOWN.get(var0.abilityCooldownTicks);
    }

    private static final class Delay {
        private final boolean noRepeat;
        private int base;
        private int value;
        private int previous = -1;
        private boolean stale = true;

        Delay(boolean var1) {
            this.noRepeat = var1;
        }

        int range(int var1, int var2) {
            int var3 = var1 * 100000 + var2;
            if (this.stale || var3 != this.base) {
                this.base = var3;
                ThreadLocalRandom var4 = ThreadLocalRandom.current();
                this.value = var2 <= var1 ? var1 : var4.nextInt(var1, var2 + 1);

                for (int var5 = 0; this.noRepeat && var2 > var1 && var5 < 16 && this.value == this.previous; var5++) {
                    this.value = var4.nextInt(var1, var2 + 1);
                }

                this.previous = this.value;
                this.stale = false;
            }

            return this.value;
        }

        void expire() {
            this.stale = true;
        }

        int get(int var1) {
            if (this.stale || var1 != this.base) {
                this.base = var1;
                this.value = roll(var1);

                for (int var2 = 0; this.noRepeat && var2 < 16 && this.value == this.previous; var2++) {
                    this.value = roll(var1);
                }

                this.previous = this.value;
                this.stale = false;
            }

            return this.value;
        }

        private static int roll(int var0) {
            if (var0 <= 0) {
                return var0;
            } else {
                ThreadLocalRandom var1 = ThreadLocalRandom.current();
                double var2 = var0 * (1.0 + var1.nextDouble(-0.15, 0.15));
                return Math.max(1, (int)Math.floor(var2 + var1.nextDouble()));
            }
        }
    }
}
