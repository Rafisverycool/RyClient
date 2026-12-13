package com.altarmacro.mixin;

import com.altarmacro.visuals.Visuals;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pack Disabler (Visuals): answer Hypixel's SkyBlock pack as "loaded" without ever downloading or applying it. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class PackPushMixin {
    @Shadow
    @Final
    protected Connection connection;

    @Inject(method = "handleResourcePackPush", at = @At("HEAD"), cancellable = true)
    private void hearth$skipSkyblockPack(ClientboundResourcePackPushPacket packet, CallbackInfo ci) {
        if (!Visuals.packDisabler() || !Visuals.isSkyblockPack(packet.url())) {
            return;
        }
        this.connection.send(new ServerboundResourcePackPacket(packet.id(), ServerboundResourcePackPacket.Action.ACCEPTED));
        this.connection.send(new ServerboundResourcePackPacket(packet.id(), ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED));
        Visuals.blocked++;
        ci.cancel();
    }
}
