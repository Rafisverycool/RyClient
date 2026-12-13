package com.altarmacro.core.travel;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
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
import com.altarmacro.fish.player.PlayerActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SilentAim {
    private static boolean aiming;
    private static float yaw;
    private static float pitch;
    private static boolean sent;
    private static float sentYaw;
    private static float sentPitch;
    private static boolean swapped;
    private static float cameraYaw;
    private static float cameraPitch;

    private SilentAim() {
    }

    public static boolean enabled() {
        return ModConfig.get().hunt.noRotate && Hunter.running();
    }

    private static boolean active() {
        if (!enabled()) {
            aiming = false;
            sent = false;
            return false;
        } else {
            return aiming;
        }
    }

    public static void look(LocalPlayer player, float wantYaw, float wantPitch) {
        float base = aiming ? yaw : player.getYRot();
        yaw = base + Mth.wrapDegrees(wantYaw - base);
        pitch = Mth.clamp(wantPitch, -90.0F, 90.0F);
        aiming = true;
    }

    public static float yaw(LocalPlayer player) {
        return active() && sent ? sentYaw : player.getYRot();
    }

    public static float pitch(LocalPlayer player) {
        return active() && sent ? sentPitch : player.getXRot();
    }

    public static boolean using() {
        return active() && sent;
    }

    public static HitResult blockHit(Minecraft client, LocalPlayer player) {
        if (using() && client.level != null) {
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(EtherPlan.dir(sentYaw, sentPitch).scale(player.blockInteractionRange()));
            return client.level.clip(new ClipContext(eye, end, Block.OUTLINE, Fluid.NONE, player));
        } else {
            return client.hitResult;
        }
    }

    public static void useItem(Minecraft client, LocalPlayer player) {
        if (using() && client.gameMode != null) {
            swapIn(player);

            try {
                client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
            } finally {
                swapOut(player);
            }
        } else {
            PlayerActions.useHeldItem(client, player);
        }
    }

    public static void beforeSend(LocalPlayer player) {
        if (active()) {
            sentYaw = yaw;
            sentPitch = pitch;
            sent = true;
            swapIn(player);
        }
    }

    public static void afterSend(LocalPlayer player) {
        swapOut(player);
    }

    private static void swapIn(LocalPlayer player) {
        if (!swapped) {
            cameraYaw = player.getYRot();
            cameraPitch = player.getXRot();
            player.setYRot(sentYaw);
            player.setXRot(sentPitch);
            swapped = true;
        }
    }

    private static void swapOut(LocalPlayer player) {
        if (swapped) {
            player.setYRot(cameraYaw);
            player.setXRot(cameraPitch);
            swapped = false;
        }
    }
}
