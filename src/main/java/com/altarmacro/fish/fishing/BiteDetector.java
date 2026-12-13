package com.altarmacro.fish.fishing;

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


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.mixin.FishingHookAccessor;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.projectile.FishingHook;

public final class BiteDetector {
    public static final BiteDetector INSTANCE = new BiteDetector();
    private static final int MAX_LOGGED_TEXTS = 12;
    private static final int AGREE_WINDOW = 10;
    private FishingHook hook;
    private boolean soundHeard;
    private boolean titleSeen;
    private final BiteVote vote = new BiteVote(10);
    private int ticks;
    private final Set<Integer> ignoredMarkers = new HashSet<>();
    private final Set<String> loggedTexts = new HashSet<>();

    private BiteDetector() {
    }

    public void arm(FishingHook var1) {
        this.hook = var1;
        this.soundHeard = false;
        this.titleSeen = false;
        this.vote.clear();
        this.ticks = 0;
        this.ignoredMarkers.clear();
        this.loggedTexts.clear();
        this.rememberExistingMarkers(Minecraft.getInstance());
    }

    public void disarm() {
        this.hook = null;
        this.soundHeard = false;
        this.titleSeen = false;
        this.vote.clear();
    }

    private void rememberExistingMarkers(Minecraft var1) {
        String var2 = ModConfig.get().bite.markerText;
        if (var1.level != null) {
            for (Entity var4 : var1.level.entitiesForRendering()) {
                if (MarkerText.matches(textOf(var4), var2)) {
                    this.ignoredMarkers.add(var4.getId());
                }
            }
        }
    }

    public void onTitle(Component var1) {
        ModConfig.Bite var2 = ModConfig.get().bite;
        if (this.hook != null && var2.marker()) {
            String var3 = var1.getString();
            this.log("title", var3);
            if (MarkerText.matches(var3, var2.markerText)) {
                this.titleSeen = true;
            }
        }
    }

    public void onSound(ClientboundSoundPacket var1) {
        ModConfig.Bite var2 = ModConfig.get().bite;
        if (this.hook != null && var2.sound()) {
            String var3 = var1.getSound().value().location().toString();
            if (var2.soundIds.contains(var3)
                && this.hook.position().distanceToSqr(var1.getX(), var1.getY(), var1.getZ()) <= var2.soundRadius * var2.soundRadius) {
                this.soundHeard = true;
            }
        }
    }

    public String poll(Minecraft var1, ModConfig var2, boolean var3) {
        if (this.hook != null && var1.level != null) {
            this.ticks++;
            ModConfig.Bite var4 = var2.bite;
            if (var4.marker()) {
                if (this.titleSeen) {
                    return "\"!\" title";
                }

                if (this.hasMarker(var1, var4)) {
                    return "\"!\" near bobber";
                }
            }

            if (!var3) {
                this.soundHeard = false;
                this.vote.clear();
                return null;
            } else {
                if (var4.flag() && ((FishingHookAccessor)this.hook).autofish$isBiting()) {
                    this.vote.record(BiteVote.Signal.FLAG, this.ticks);
                }

                if (var4.sound() && this.soundHeard) {
                    this.vote.record(BiteVote.Signal.SOUND, this.ticks);
                    this.soundHeard = false;
                }

                if (var4.motion() && (this.hook.isInWater() || this.hook.isInLava()) && this.hook.getDeltaMovement().y < -var4.motionThreshold) {
                    this.vote.record(BiteVote.Signal.MOTION, this.ticks);
                }

                int var5 = (var4.flag() ? 1 : 0) + (var4.sound() ? 1 : 0) + (var4.motion() ? 1 : 0);
                return this.vote.result(this.ticks, var4.needed(), var5);
            }
        } else {
            return null;
        }
    }

    private boolean hasMarker(Minecraft var1, ModConfig.Bite var2) {
        boolean var3 = false;

        for (Entity var5 : var1.level.entitiesForRendering()) {
            if (this.isNearHook(var5, var2)) {
                String var6 = textOf(var5);
                if (var6 != null) {
                    this.log(var5.getType().toShortString(), var6);
                    if (!this.ignoredMarkers.contains(var5.getId()) && MarkerText.matches(var6, var2.markerText)) {
                        var3 = true;
                    }
                }
            }
        }

        return var3;
    }

    private boolean isNearHook(Entity var1, ModConfig.Bite var2) {
        double var3 = var1.getX() - this.hook.getX();
        double var5 = var1.getY() - this.hook.getY();
        double var7 = var1.getZ() - this.hook.getZ();
        double var9 = var2.markerRange;
        return var1 != this.hook && var3 * var3 + var7 * var7 <= var9 * var9 && var5 >= -var9 && var5 <= var9 + var2.markerExtraHeight;
    }

    private static String textOf(Entity var0) {
        if (var0 instanceof TextDisplay var1) {
            Component var3 = var1.getText();
            return var3 == null ? null : var3.getString();
        } else {
            Component var2 = var0.getCustomName();
            return var2 == null ? null : var2.getString();
        }
    }

    private void log(String var1, String var2) {
        String var3 = MarkerText.clean(var2);
        if (!var3.isEmpty() && this.loggedTexts.size() < 12 && this.loggedTexts.add(var1 + ":" + var3)) {
            AutoFishClient.LOGGER.info("Text while fishing ({}): \"{}\"", var1, var3);
        }
    }
}
