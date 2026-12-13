package com.ryclient.mixin;

import com.ryclient.fish.fishing.BiteDetector;
import com.ryclient.fish.safety.SafetyMonitor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class FishPacketMixin {
    @Inject(
        method = {"handleSoundEvent"},
        at = {@At("TAIL")}
    )
    private void autofish$onSound(ClientboundSoundPacket var1, CallbackInfo var2) {
        BiteDetector.INSTANCE.onSound(var1);
    }

    @Inject(
        method = {"handleMovePlayer"},
        at = {@At("TAIL")}
    )
    private void autofish$onServerMove(ClientboundPlayerPositionPacket var1, CallbackInfo var2) {
        SafetyMonitor.onServerMovedPlayer();
    }

    @Inject(
        method = {"setTitleText"},
        at = {@At("TAIL")}
    )
    private void autofish$onTitle(ClientboundSetTitleTextPacket var1, CallbackInfo var2) {
        BiteDetector.INSTANCE.onTitle(var1.text());
    }

    @Inject(
        method = {"setSubtitleText"},
        at = {@At("TAIL")}
    )
    private void autofish$onSubtitle(ClientboundSetSubtitleTextPacket var1, CallbackInfo var2) {
        BiteDetector.INSTANCE.onTitle(var1.text());
    }
}
