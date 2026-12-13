package com.altarmacro.fish.safety;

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


public final class KnockbackCheck {
    private static final double STILL = 0.02;
    private final int settleTicks;
    private final int timeoutTicks;
    private double spotX;
    private double spotY;
    private double spotZ;
    private double restX;
    private double restY;
    private double restZ;
    private double lastX;
    private double lastY;
    private double lastZ;
    private boolean checking;
    private int checkedFor;
    private int stillFor;
    private KnockbackCheck.Verdict failure;

    public KnockbackCheck(int var1, int var2) {
        this.settleTicks = var1;
        this.timeoutTicks = var2;
    }

    public void reset(double var1, double var3, double var5) {
        this.spotX = this.restX = this.lastX = var1;
        this.spotY = this.restY = this.lastY = var3;
        this.spotZ = this.restZ = this.lastZ = var5;
        this.checking = false;
        this.failure = null;
    }

    public KnockbackCheck.Verdict update(double var1, double var3, double var5, boolean var7, boolean var8, boolean var9, double var10, double var12) {
        double var14 = distance(var1, var3, var5, this.lastX, this.lastY, this.lastZ);
        this.lastX = var1;
        this.lastY = var3;
        this.lastZ = var5;
        if (this.failure != null) {
            return this.failure;
        } else {
            if (!this.checking) {
                if (distance(var1, var3, var5, this.restX, this.restY, this.restZ) <= var10) {
                    return KnockbackCheck.Verdict.OK;
                }

                if (!var8 || var9) {
                    return this.failure = KnockbackCheck.Verdict.MOVED;
                }

                this.checking = true;
                this.checkedFor = 0;
                this.stillFor = 0;
            }

            if (var9) {
                return this.failure = KnockbackCheck.Verdict.MOVED;
            } else if (distance(var1, var3, var5, this.spotX, this.spotY, this.spotZ) > var12) {
                return this.failure = KnockbackCheck.Verdict.TOO_FAR;
            } else if (++this.checkedFor > this.timeoutTicks) {
                return this.failure = KnockbackCheck.Verdict.NOT_SETTLED;
            } else {
                this.stillFor = var7 && var14 < 0.02 ? this.stillFor + 1 : 0;
                if (this.stillFor < this.settleTicks) {
                    return KnockbackCheck.Verdict.CHECKING;
                } else {
                    this.checking = false;
                    this.restX = var1;
                    this.restY = var3;
                    this.restZ = var5;
                    return KnockbackCheck.Verdict.OK;
                }
            }
        }
    }

    private static double distance(double var0, double var2, double var4, double var6, double var8, double var10) {
        return Math.sqrt((var0 - var6) * (var0 - var6) + (var2 - var8) * (var2 - var8) + (var4 - var10) * (var4 - var10));
    }

    public static enum Verdict {
        OK,
        CHECKING,
        MOVED,
        TOO_FAR,
        NOT_SETTLED;

        private static KnockbackCheck.Verdict[] $values() {
            return new KnockbackCheck.Verdict[]{OK, CHECKING, MOVED, TOO_FAR, NOT_SETTLED};
        }
    }
}
