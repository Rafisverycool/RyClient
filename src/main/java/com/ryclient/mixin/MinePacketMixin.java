package com.ryclient.mixin;

import com.ryclient.core.Failsafes;
import com.ryclient.mining.MiningSpeedBoost;
import com.ryclient.mining.TickGlide;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class MinePacketMixin {
    private static final String ENSURE = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

    @Inject(
        method = {"handleParticleEvent"},
        at = {@At("TAIL")}
    )
    private void ryclient$particle(ClientboundLevelParticlesPacket var1, CallbackInfo var2) {
        MiningSpeedBoost.onParticle(var1.particle(), var1.x(), var1.y(), var1.z());
    }

    @Inject(
        method = {"handleSetTime"},
        at = {@At("TAIL")}
    )
    private void ryclient$time(ClientboundSetTimePacket var1, CallbackInfo var2) {
        TickGlide.onServerTime(var1.gameTime());
        com.ryclient.core.LagGuard.onServerTime(var1.gameTime());
    }

    @Inject(
        method = {"handleMovePlayer"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = Shift.AFTER
        )}
    )
    private void ryclient$beforeMove(ClientboundPlayerPositionPacket var1, CallbackInfo var2) {
        Failsafes.beforeServerMove();
    }

    @Inject(
        method = {"handleMovePlayer"},
        at = {@At("TAIL")}
    )
    private void ryclient$afterMove(ClientboundPlayerPositionPacket var1, CallbackInfo var2) {
        Failsafes.afterServerMove();
    }

    @Inject(
        method = {"handleRotatePlayer"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = Shift.AFTER
        )}
    )
    private void ryclient$beforeRotate(ClientboundPlayerRotationPacket var1, CallbackInfo var2) {
        Failsafes.beforeServerMove();
    }

    @Inject(
        method = {"handleRotatePlayer"},
        at = {@At("TAIL")}
    )
    private void ryclient$afterRotate(ClientboundPlayerRotationPacket var1, CallbackInfo var2) {
        Failsafes.afterServerMove();
    }

    @Inject(
        method = {"handleSetEntityMotion"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = Shift.AFTER
        )}
    )
    private void ryclient$motion(ClientboundSetEntityMotionPacket var1, CallbackInfo var2) {
        Failsafes.onServerPush(var1.id(), var1.movement());
    }

    @Inject(
        method = {"handleSetHeldSlot"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = Shift.AFTER
        )}
    )
    private void ryclient$slot(ClientboundSetHeldSlotPacket var1, CallbackInfo var2) {
        Failsafes.onServerSlot(var1.slot());
    }

    @Inject(
        method = {"sendCommand"},
        at = {@At("HEAD")}
    )
    private void ryclient$command(String var1, CallbackInfo var2) {
        Failsafes.onCommand(var1);
    }
}
