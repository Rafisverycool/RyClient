package com.ryclient.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.mixin.KeyMappingAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Freecam: the camera leaves your body and flies around (WASD, space, shift; sprint for faster). Your player stays
 * where it is and keeps doing whatever a macro tells it, so you can watch a farm or mine from anywhere. Your own keys
 * and mouse only move the camera. Idea from aether (github.com/mizly/aether); written for RyClient.
 */
public final class Freecam {
    private Freecam() {
    }

    private static boolean on;
    private static Vec3 pos = Vec3.ZERO;
    private static Vec3 prev = Vec3.ZERO;
    private static float yaw;
    private static float pitch;

    public static boolean on() {
        return on && Minecraft.getInstance().player != null;
    }

    public static void toggle(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        on = !on;
        if (on) {
            pos = prev = p.getEyePosition();
            yaw = p.getYRot();
            pitch = p.getXRot();
        }
        AltarMacro.say(mc, on ? ChatFormatting.GREEN : ChatFormatting.GRAY, "Freecam " + (on ? "on." : "off."));
    }

    public static void off() {
        on = false;
    }

    /** Your mouse turns the camera, not the player (from the Entity.turn mixin). */
    public static boolean turn(double dy, double dx) {
        if (!on()) {
            return false;
        }
        yaw += (float) dy * 0.15F;
        pitch = Mth.clamp(pitch + (float) dx * 0.15F, -90F, 90F);
        return true;
    }

    private static boolean held(KeyMapping k) {
        InputConstants.Key key = ((KeyMappingAccessor) k).ryclient$getKey();
        return key.getType() == InputConstants.Type.KEYBOARD && key.getValue() >= 0 && InputConstants.isKeyDown(key.getValue());
    }

    private static boolean fcWas;
    private static boolean pipWas;

    /** Hotkeys for freecam and picture-in-picture (Visuals page). */
    public static void keys(Minecraft mc) {
        var c = com.ryclient.fish.config.ModConfig.get();
        boolean free = mc.gui.screen() == null && mc.player != null;
        boolean f = c.freecamKey >= 0 && InputConstants.isKeyDown(c.freecamKey);
        if (free && f && !fcWas) {
            toggle(mc);
        }
        // the Controls-menu binds (Options > Controls > RyClient)
        while (com.ryclient.RyClient.freecamBind.consumeClick()) {
            if (free) {
                toggle(mc);
            }
        }
        while (com.ryclient.RyClient.pipBind.consumeClick()) {
            Pip.toggle(mc);
        }
        while (com.ryclient.RyClient.freecamFaster.consumeClick()) {
            setSpeed(mc, c.freecamSpeed * 1.25);
        }
        while (com.ryclient.RyClient.freecamSlower.consumeClick()) {
            setSpeed(mc, c.freecamSpeed / 1.25);
        }
        fcWas = f;
        boolean p = c.pipKey >= 0 && InputConstants.isKeyDown(c.pipKey);
        if (p && !pipWas) {
            Pip.toggle(mc);
        }
        pipWas = p;
    }

    /** Freecam speed in blocks a tick (0.05 - 10), saved. */
    public static void setSpeed(Minecraft mc, double s) {
        var c = com.ryclient.fish.config.ModConfig.get();
        c.freecamSpeed = Math.round(Math.max(0.05, Math.min(10.0, s)) * 100.0) / 100.0;
        c.save();
        if (on()) {
            if (mc.player != null) mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Freecam speed " + c.freecamSpeed));
        } else {
            com.ryclient.altar.macro.AltarMacro.say(mc, net.minecraft.ChatFormatting.GRAY, "Freecam speed set to " + c.freecamSpeed + ".");
        }
    }

    public static void tick(Minecraft mc) {
        keys(mc);
        if (!on) {
            return;
        }
        if (mc.player == null || mc.level == null) {
            on = false;
            return;
        }
        prev = pos;
        if (mc.gui.screen() != null) {
            return;
        }
        var o = mc.options;
        double f = (held(o.keyUp) ? 1 : 0) - (held(o.keyDown) ? 1 : 0);
        double s = (held(o.keyLeft) ? 1 : 0) - (held(o.keyRight) ? 1 : 0);
        double u = (held(o.keyJump) ? 1 : 0) - (held(o.keyShift) ? 1 : 0);
        double speed = com.ryclient.fish.config.ModConfig.get().freecamSpeed * (held(o.keySprint) ? 2.5 : 1.0);
        double r = Math.toRadians(yaw);
        Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r));
        Vec3 left = new Vec3(Math.cos(r), 0, Math.sin(r));
        Vec3 move = fwd.scale(f).add(left.scale(s)).add(0, u, 0);
        if (move.lengthSqr() > 0) {
            pos = pos.add(move.normalize().scale(speed));
        }
    }

    public static Vec3 pos(float partial) {
        return prev.lerp(pos, partial);
    }

    public static float yaw() {
        return yaw;
    }

    public static float pitch() {
        return pitch;
    }
}
