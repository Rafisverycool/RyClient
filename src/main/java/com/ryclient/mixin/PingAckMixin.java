package com.ryclient.mixin;

import com.ryclient.core.Ping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockChangedAckPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class PingAckMixin {
    @Inject(
        method = {"handleBlockChangedAck"},
        at = {@At("HEAD")}
    )
    private void ryclient$acked(ClientboundBlockChangedAckPacket var1, CallbackInfo var2) {
        if (!Minecraft.getInstance().isSameThread()) {
            Ping.arrived(var1.sequence());
        }
    }
}
