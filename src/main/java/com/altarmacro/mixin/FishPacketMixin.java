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


import com.altarmacro.fish.fishing.BiteDetector;
import com.altarmacro.fish.safety.SafetyMonitor;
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
