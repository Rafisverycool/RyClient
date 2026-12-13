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


import com.altarmacro.fish.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class SafetyMonitor {
    public static final String CHECKING_KNOCKBACK = "knocked back, checking your spot";
    private static final int HIT_WINDOW = 30;
    private static final int SERVER_MOVE_WINDOW = 30;
    private static final int SETTLE_TICKS = 8;
    private static final int SETTLE_TIMEOUT = 100;
    private static final int NEVER = -1000;
    private static boolean serverMovedPlayer;
    private final KnockbackCheck knockback = new KnockbackCheck(8, 100);
    private int ticks;
    private int lastHit = -1000;
    private int lastServerMove = -1000;
    private double homeX;
    private double homeY;
    private double homeZ;

    public static void onServerMovedPlayer() {
        serverMovedPlayer = true;
    }

    public void reanchorHome() {
        this.knockback.reset(this.homeX, this.homeY, this.homeZ);
        this.lastHit = -1000;
        this.lastServerMove = -1000;
    }

    public void anchor(LocalPlayer var1) {
        this.homeX = var1.getX();
        this.homeY = var1.getY();
        this.homeZ = var1.getZ();
        this.knockback.reset(var1.getX(), var1.getY(), var1.getZ());
        this.ticks = 0;
        this.lastHit = -1000;
        this.lastServerMove = -1000;
        serverMovedPlayer = false;
    }

    public PauseCause check(Minecraft var1, LocalPlayer var2, ModConfig var3) {
        return this.check(var1, var2, var3, false);
    }

    public PauseCause check(Minecraft var1, LocalPlayer var2, ModConfig var3, boolean var4) {
        this.ticks++;
        if (var2.hurtTime > 0) {
            this.lastHit = this.ticks;
        }

        if (serverMovedPlayer) {
            serverMovedPlayer = false;
            this.lastServerMove = this.ticks;
        }

        if (var2.isDeadOrDying()) {
            return PauseCause.manual("you died");
        } else if (var2.getHealth() <= var3.safety.minHealth) {
            return PauseCause.manual("low health");
        } else {
            PauseCause var5;
            if (var4) {
                double var6 = var2.getX() - this.homeX;
                double var8 = var2.getZ() - this.homeZ;
                double var10 = var3.combat.radius + 8.0;
                var5 = var6 * var6 + var8 * var8 > var10 * var10 ? PauseCause.manual("chased too far from your fishing spot") : null;
            } else {
                var5 = this.checkPosition(var2, var3.safety);
            }

            if (var5 != null) {
                return var5;
            } else if (var3.safety.pauseOnFullInventory && var2.getInventory().getFreeSlot() < 0) {
                return PauseCause.manual("inventory is full");
            } else {
                return var1.gui.screen() == null && var1.gui.overlay() == null ? null : PauseCause.temporary("a menu, chat, or inventory is open");
            }
        }
    }

    private PauseCause checkPosition(LocalPlayer var1, ModConfig.Safety var2) {
        KnockbackCheck.Verdict var3 = this.knockback
            .update(
                var1.getX(),
                var1.getY(),
                var1.getZ(),
                var1.onGround() || var1.isInWater(),
                var2.knockbackCheck && this.ticks - this.lastHit <= 30,
                this.ticks - this.lastServerMove <= 30,
                var2.maxDriftBlocks,
                var2.knockbackRangeBlocks
            );
        if (var3 != KnockbackCheck.Verdict.OK && var1.isInLava()) {
            return PauseCause.manual("knocked into lava");
        } else {
            return switch (var3) {
                case OK -> null;
                case CHECKING -> PauseCause.temporary("knocked back, checking your spot");
                case MOVED -> PauseCause.manual("unexpected movement");
                case TOO_FAR -> PauseCause.manual("knocked too far from your fishing spot");
                case NOT_SETTLED -> PauseCause.manual("you did not settle after a knockback");
            };
        }
    }
}
