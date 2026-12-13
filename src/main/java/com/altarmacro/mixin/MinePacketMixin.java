package com.altarmacro.mixin;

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


import com.altarmacro.core.Failsafes;
import com.altarmacro.mining.Miner;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class MinePacketMixin {
    private static final String ENSURE = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

    @Inject(
        method = {"handleParticleEvent"},
        at = {@At("TAIL")}
    )
    private void hearth$particle(ClientboundLevelParticlesPacket var1, CallbackInfo var2) {
        Miner.onParticle(var1.particle(), var1.x(), var1.y(), var1.z());
    }

    @Inject(
        method = {"handleSetTime"},
        at = {@At("TAIL")}
    )
    private void hearth$time(ClientboundSetTimePacket var1, CallbackInfo var2) {
        Miner.onServerTime(var1.gameTime());
    }

    @Inject(
        method = {"handleMovePlayer"},
        at = {@At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
            shift = Shift.AFTER
        )}
    )
    private void hearth$beforeMove(ClientboundPlayerPositionPacket var1, CallbackInfo var2) {
        Failsafes.beforeServerMove();
    }

    @Inject(
        method = {"handleMovePlayer"},
        at = {@At("TAIL")}
    )
    private void hearth$afterMove(ClientboundPlayerPositionPacket var1, CallbackInfo var2) {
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
    private void hearth$beforeRotate(ClientboundPlayerRotationPacket var1, CallbackInfo var2) {
        Failsafes.beforeServerMove();
    }

    @Inject(
        method = {"handleRotatePlayer"},
        at = {@At("TAIL")}
    )
    private void hearth$afterRotate(ClientboundPlayerRotationPacket var1, CallbackInfo var2) {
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
    private void hearth$motion(ClientboundSetEntityMotionPacket var1, CallbackInfo var2) {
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
    private void hearth$slot(ClientboundSetHeldSlotPacket var1, CallbackInfo var2) {
        Failsafes.onServerSlot(var1.slot());
    }

    @Inject(
        method = {"sendCommand"},
        at = {@At("HEAD")}
    )
    private void hearth$command(String var1, CallbackInfo var2) {
        Failsafes.onCommand(var1);
    }
}
