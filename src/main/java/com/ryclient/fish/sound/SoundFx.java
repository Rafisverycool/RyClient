package com.ryclient.fish.sound;

import com.ryclient.fish.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class SoundFx {
    private SoundFx() {
    }

    public static void toggled(boolean var0) {
        if (ModConfig.get().sounds.onToggle) {
            play(var0 ? 1.25F : 0.8F);
        }
    }

    public static void bite() {
        if (ModConfig.get().sounds.onBite) {
            play(1.0F);
        }
    }

    public static void areaCleared() {
        if (ModConfig.get().sounds.onSweep) {
            play(1.6F);
        }
    }

    public static void play(float var0) {
        ModConfig.Sounds var1 = ModConfig.get().sounds;
        SoundEvent var2 = event(var1.effect);

        for (int var3 = var1.volumePercent; var3 > 0; var3 -= 100) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(var2, var0, Math.min(var3, 100) / 100.0F));
        }
    }

    private static SoundEvent event(ModConfig.Effect var0) {
        return switch (var0) {
            case PLING -> (SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value();
            case BELL -> (SoundEvent)SoundEvents.NOTE_BLOCK_BELL.value();
            case CHIME -> (SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value();
            case XP_ORB -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case CLICK -> (SoundEvent)SoundEvents.UI_BUTTON_CLICK.value();
            case LEVEL_UP -> SoundEvents.PLAYER_LEVELUP;
            case DING -> SoundEvents.ARROW_HIT_PLAYER;
            case CHURCH_BELL -> SoundEvents.BELL_BLOCK;
            case ANVIL -> SoundEvents.ANVIL_LAND;
            case FANFARE -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
            case THUNDER -> (SoundEvent)SoundEvents.TRIDENT_THUNDER.value();
            case RAID_HORN -> (SoundEvent)SoundEvents.RAID_HORN.value();
        };
    }
}
