package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.core.Failsafes;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.sound.SoundFx;
import com.ryclient.fish.ui.HudEditScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Hud;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.joml.Matrix3x2fStack;

/** Failsafes, HUD and sounds sections. */
public final class SafetyPage {
    private SafetyPage() {
    }

    static int failsafes(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Failsafe var4 = var3.failsafe;
        s.sectionY[0] = var2 + s.scroll;
        var2 = s.sub(var1, "When one goes off", var2);
        var2 = s.dropdown(
            var1,
            "fsThen",
            "After stopping",
            "Failsafes always stop everything first." + (Failsafes.last().isEmpty() ? "" : " Last one: " + Failsafes.last() + "."),
            var2,
            Failsafes.THEN,
            var4.then,
            var1x -> var4.then = var1x
        );
        var2 = s.toggleRow(
            var1,
            "fsFlash",
            UiText.title("fsFlash"),
            UiText.desc("fsFlash"),
            var2,
            var4.flash,
            () -> var4.flash = !var4.flash
        );
        var2 = s.toggleRow(
            var1, "fsSound", UiText.title("fsSound"), UiText.desc("fsSound"), var2, var4.sound, () -> var4.sound = !var4.sound
        );
        var2 = s.toggleRow(var1, "fsTabIn", UiText.title("fsTabIn"), UiText.desc("fsTabIn"), var2, var4.tabIn, () -> var4.tabIn = !var4.tabIn);
        var2 = s.toggleRow(var1, "fsNotify", UiText.title("fsNotify"), UiText.desc("fsNotify"), var2, var4.notify, () -> var4.notify = !var4.notify);
        s.sectionY[1] = var2 + s.scroll;
        var2 = s.sub(var1, "You", var2);
        var2 = s.toggleRow(var1, "fsDeath", UiText.title("fsDeath"), UiText.desc("fsDeath"), var2, var4.death, () -> var4.death = !var4.death);
        var2 = s.slider(
            var1,
            "fsHealth",
            UiText.title("fsHealth"),
            UiText.desc("fsHealth"),
            var2,
            () -> var4.health,
            var1x -> var4.health = (int)var1x,
            0.0,
            90.0,
            5.0,
            new SkillsScreen.Unit(1.0, "%", 0)
        );
        var2 = s.toggleRow(
            var1,
            "fsInv",
            UiText.title("fsInv"),
            UiText.desc("fsInv"),
            var2,
            var4.inventory,
            () -> var4.inventory = !var4.inventory
        );
        var2 = s.toggleRow(
            var1,
            "fsHand",
            UiText.title("fsHand"),
            UiText.desc("fsHand"),
            var2,
            var4.emptyHand,
            () -> var4.emptyHand = !var4.emptyHand
        );
        s.sectionY[2] = var2 + s.scroll;
        var2 = s.sub(var1, "Macro", var2);
        var2 = s.slider(
            var1,
            "fsStuck",
            UiText.title("fsStuck"),
            UiText.desc("fsStuck"),
            var2,
            () -> var4.stuckSec,
            var1x -> var4.stuckSec = (int)var1x,
            0.0,
            600.0,
            5.0,
            SkillsScreen.SECS
        );
        var2 = s.slider(
            var1,
            "fsHours",
            UiText.title("fsHours"),
            UiText.desc("fsHours"),
            var2,
            () -> var4.hours,
            var1x -> var4.hours = (int)var1x,
            0.0,
            24.0,
            1.0,
            new SkillsScreen.Unit(1.0, " h", 0)
        );
        s.sectionY[3] = var2 + s.scroll;
        var2 = s.sub(var1, "Server", var2);
        var2 = s.toggleRow(
            var1, "fsRestart", UiText.title("fsRestart"), UiText.desc("fsRestart"), var2, var4.restart, () -> var4.restart = !var4.restart
        );
        var2 = s.toggleRow(
            var1,
            "fsRot",
            UiText.title("fsRot"),
            UiText.desc("fsRot"),
            var2,
            var4.rotation,
            () -> var4.rotation = !var4.rotation
        );
        var2 = s.toggleRow(
            var1,
            "fsTp",
            UiText.title("fsTp"),
            UiText.desc("fsTp"),
            var2,
            var4.teleport,
            () -> var4.teleport = !var4.teleport
        );
        var2 = s.toggleRow(
            var1,
            "fsVel",
            UiText.title("fsVel"),
            UiText.desc("fsVel"),
            var2,
            var4.velocity,
            () -> var4.velocity = !var4.velocity
        );
        if (var4.velocity) {
            var2 = s.slider(
                var1,
                "fsVelMin",
                UiText.title("fsVelMin"),
                UiText.desc("fsVelMin"),
                var2,
                () -> var4.velocityMin,
                var1x -> var4.velocityMin = var1x,
                0.1,
                3.0,
                0.05,
                new SkillsScreen.Unit(1.0, "", 2)
            );
        }

        var2 = s.toggleRow(
            var1, "fsSlot", UiText.title("fsSlot"), UiText.desc("fsSlot"), var2, var4.slot, () -> var4.slot = !var4.slot
        );
        var2 = s.toggleRow(var1, "fsMenu", UiText.title("fsMenu"), UiText.desc("fsMenu"), var2, var4.menu, () -> var4.menu = !var4.menu);
        s.sectionY[4] = var2 + s.scroll;
        var2 = s.sub(var1, "Players", var2);
        var2 = s.toggleRow(
            var1,
            "fsInside",
            UiText.title("fsInside"),
            UiText.desc("fsInside"),
            var2,
            var4.inside,
            () -> var4.inside = !var4.inside
        );
        var2 = s.toggleRow(
            var1,
            "fsNear",
            UiText.title("fsNear"),
            UiText.desc("fsNear"),
            var2,
            var4.players,
            () -> var4.players = !var4.players
        );
        if (var4.players) {
            var2 = s.slider(
                var1,
                "fsNearD",
                UiText.title("fsNearD"),
                UiText.desc("fsNearD"),
                var2,
                () -> var4.playerDist,
                var1x -> var4.playerDist = (int)var1x,
                1.0,
                10.0,
                1.0,
                SkillsScreen.BLOCKS_U
            );
            var2 = s.slider(
                var1,
                "fsNearSec",
                UiText.title("fsNearSec"),
                UiText.desc("fsNearSec"),
                var2,
                () -> var4.playerSec,
                var1x -> var4.playerSec = (int)var1x,
                0.0,
                30.0,
                1.0,
                SkillsScreen.SECS
            );
        }

        var2 = s.toggleRow(var1, "fsInvis", UiText.title("fsInvis"), UiText.desc("fsInvis"), var2, var4.invisible, () -> var4.invisible = !var4.invisible);
        if (var4.invisible) {
            var2 = s.slider(
                var1,
                "fsInvisD",
                UiText.title("fsInvisD"),
                UiText.desc("fsInvisD"),
                var2,
                () -> var4.invisDist,
                var1x -> var4.invisDist = (int)var1x,
                2.0,
                32.0,
                1.0,
                SkillsScreen.BLOCKS_U
            );
        }
        var2 = s.toggleRow(var1, "fsBlocks", UiText.title("fsBlocks"), UiText.desc("fsBlocks"), var2, var4.blocks, () -> var4.blocks = !var4.blocks);

        var2 = s.textRow(
            var1,
            "fsWl",
            UiText.title("fsWl"),
            UiText.desc("fsWl"),
            var2,
            var4.playerWhitelist,
            "names",
            200,
            var1x -> var4.playerWhitelist = var1x.trim()
        );
        s.sectionY[5] = var2 + s.scroll;
        var2 = s.sub(var1, "Chat", var2);
        var2 = s.toggleRow(
            var1,
            "fsWords",
            UiText.title("fsWords"),
            UiText.desc("fsWords"),
            var2,
            var4.words,
            () -> var4.words = !var4.words
        );
        if (var4.words) {
            var2 = s.textRow(var1, "fsWordList", UiText.title("fsWordList"), UiText.desc("fsWordList"), var2, var4.wordList, "words", 300, var1x -> var4.wordList = var1x.trim());
        }

        var2 = s.toggleRow(
            var1,
            "fsMsg",
            UiText.title("fsMsg"),
            UiText.desc("fsMsg"),
            var2,
            var4.messages,
            () -> var4.messages = !var4.messages
        );
        var2 = s.sub(var1, "Macro guards", var2);
        var2 = s.toggleRow(var1, "gBounce", UiText.title("gBounce"), UiText.desc("gBounce"), var2, var4.bounce, () -> var4.bounce = !var4.bounce);
        var2 = s.toggleRow(var1, "gLag", UiText.title("gLag"), UiText.desc("gLag"), var2, var4.guardLag, () -> var4.guardLag = !var4.guardLag);
        var2 = s.toggleRow(var1, "gSettle", UiText.title("gSettle"), UiText.desc("gSettle"), var2, var4.guardSettle, () -> var4.guardSettle = !var4.guardSettle);
        var2 = s.toggleRow(var1, "gMenuKeys", UiText.title("gMenuKeys"), UiText.desc("gMenuKeys"), var2, var4.guardMenuKeys, () -> var4.guardMenuKeys = !var4.guardMenuKeys);
        return var2;
    }

    static int safetyBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Safety var4 = var3.safety;
        var2 = healthCard(s, var1, var2, var4);
        var2 = s.sub(var1, "Pause rules", var2);
        var2 = s.slider(
            var1,
            "minHealth",
            UiText.title("minHealth"),
            UiText.desc("minHealth"),
            var2,
            () -> var4.minHealth,
            var1x -> var4.minHealth = var1x,
            1.0,
            20.0,
            1.0,
            SkillsScreen.HEART
        );
        var2 = s.slider(
            var1,
            "drift",
            UiText.title("drift"),
            UiText.desc("drift"),
            var2,
            () -> var4.maxDriftBlocks,
            var1x -> var4.maxDriftBlocks = var1x,
            0.5,
            5.0,
            0.25,
            SkillsScreen.BL
        );
        var2 = s.slider(
            var1,
            "errors",
            UiText.title("errors"),
            UiText.desc("errors"),
            var2,
            () -> var3.timing.maxFailuresInRow,
            var1x -> var3.timing.maxFailuresInRow = (int)var1x,
            1.0,
            10.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.toggleRow(
            var1,
            "fullInv",
            UiText.title("fullInv"),
            UiText.desc("fullInv"),
            var2,
            var4.pauseOnFullInventory,
            () -> var4.pauseOnFullInventory = !var4.pauseOnFullInventory
        );
        var2 = s.toggleRow(
            var1,
            "kb",
            UiText.title("kb"),
            UiText.desc("kb"),
            var2,
            var4.knockbackCheck,
            () -> var4.knockbackCheck = !var4.knockbackCheck
        );
        var2 = s.slider(
            var1,
            "spot",
            UiText.title("spot"),
            UiText.desc("spot"),
            var2,
            () -> var4.knockbackRangeBlocks,
            var1x -> var4.knockbackRangeBlocks = var1x,
            1.0,
            6.0,
            0.5,
            SkillsScreen.BL
        );
        var2 = s.sub(var1, "Anti-AFK", var2);
        return s.toggleRow(
            var1,
            "afk",
            UiText.title("afk"),
            UiText.desc("afk"),
            var2,
            var3.antiAfk.enabled,
            () -> var3.antiAfk.enabled = !var3.antiAfk.enabled
        );
    }

    static int healthCard(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Safety var3) {
        LocalPlayer var4 = Minecraft.getInstance().player;
        List<String> var5 = s.wrap(
            "Menus and chat pause fishing; it picks up again when you close them. Other pauses need a restart (start/stop key twice).", s.cw - 20
        );
        int var6 = 32 + var5.size() * 10 + 6;
        Ui.card(var1, s.cx, var2, s.cw, var6);
        if (var4 != null) {
            float var7 = var4.getHealth();
            float var8 = Math.max(1.0F, var4.getMaxHealth());
            boolean var9 = var7 <= var3.minHealth;
            var1.text(s.font(), String.format(Locale.US, "Health %.0f / %.0f", var7, var8), s.cx + 10, var2 + 8, -724230, false);
            int var10 = s.cw - 20;
            GuiUtil.roundedRect(var1, s.cx + 10, var2 + 20, var10, 4, 2, 687865855);
            int var11 = Math.round(var10 * Math.min(1.0F, var7 / var8));
            if (var11 > 0) {
                GuiUtil.roundedRect(var1, s.cx + 10, var2 + 20, var11, 4, 2, var9 ? -495247 : -11870592);
            }

            int var12 = s.cx + 10 + Math.round(var10 * (float)Math.min(1.0, var3.minHealth / var8));
            var1.fill(var12, var2 + 18, var12 + 1, var2 + 26, -1056964609);
        } else {
            var1.text(s.font(), "Health shows here in game.", s.cx + 10, var2 + 8, -6382936, false);
        }

        int var13 = var2 + 32;

        for (String var15 : var5) {
            var1.text(s.font(), var15, s.cx + 10, var13, -6382936, false);
            var13 += 10;
        }

        return var2 + var6 + 4;
    }

    static int hudBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Hud var4 = var3.hud;
        var2 = s.toggleRow(var1, "showHud", UiText.title("showHud"), UiText.desc("showHud"), var2, var3.showHud, () -> var3.showHud = !var3.showHud);
        var2 = s.toggleRow(var1, "compact", UiText.title("compact"), UiText.desc("compact"), var2, var4.compact, () -> var4.compact = !var4.compact);
        var2 = s.toggleRow(
            var1,
            "progress",
            UiText.title("progress"),
            UiText.desc("progress"),
            var2,
            var4.showProgress,
            () -> var4.showProgress = !var4.showProgress
        );
        var2 = s.toggleRow(
            var1, "health", UiText.title("health"), UiText.desc("health"), var2, var4.showHealth, () -> var4.showHealth = !var4.showHealth
        );
        var2 = s.toggleRow(
            var1, "feed", UiText.title("feed"), UiText.desc("feed"), var2, var4.showEvents, () -> var4.showEvents = !var4.showEvents
        );
        var2 = s.sub(var1, "Position", var2);
        ModConfig.Corner[] var5 = ModConfig.Corner.values();
        Ui.card(var1, s.cx, var2, s.cw, 36);
        Ui.label(var1, s.font(), "Corner", null, s.cx + 10, var2 + 14, 80);
        int var6 = s.cx + 70;
        int var7 = s.cw - 80;
        int var8 = var7 / var5.length;
        GuiUtil.roundedRect(var1, var6, var2 + 9, var8 * var5.length, 18, 6, 419430399);

        for (int var9 = 0; var9 < var5.length; var9++) {
            ModConfig.Corner var10 = var5[var9];
            boolean var11 = var4.corner == var10;
            boolean var12 = Ui.in(s.pmx, s.pmy, var6 + var9 * var8, var2 + 9, var8, 18);
            if (var11) {
                GuiUtil.roundedRect(var1, var6 + var9 * var8 + 1, var2 + 10, var8 - 2, 16, 5, Theme.accent(144));
            } else if (var12) {
                GuiUtil.roundedRect(var1, var6 + var9 * var8 + 1, var2 + 10, var8 - 2, 16, 5, 352321535);
            }

            String var13 = s.font().plainSubstrByWidth(var10.label(), var8 - 6);
            var1.text(s.font(), var13, var6 + var9 * var8 + (var8 - s.font().width(var13)) / 2, var2 + 14, var11 ? -724230 : -6382936, false);
            s.ui.hit(var6 + var9 * var8, var2 + 9, var8, 18, () -> {
                var4.corner = var10;
                SkillsScreen.save();
            });
        }

        var2 += 40;
        var2 = s.slider(
            var1,
            "opacity",
            UiText.title("opacity"),
            UiText.desc("opacity"),
            var2,
            () -> var4.opacityPercent,
            var1x -> var4.opacityPercent = (int)var1x,
            20.0,
            100.0,
            5.0,
            SkillsScreen.PCT
        );
        Ui.card(var1, s.cx, var2, s.cw, 36);
        Ui.label(var1, s.font(), "Move the HUD", "Drag it anywhere on screen (sets the corner to Custom).", s.cx + 10, var2 + 7, s.cw - 110);
        s.ui.button(var1, s.font(), "dragHud", "Drag HUD", s.cx + s.cw - 90, var2 + 10, 80, 16, s.pmx, s.pmy, true, () -> {
            var3.showHud = true;
            SkillsScreen.save();
            if (AutoFishClient.hud() != null) {
                Minecraft.getInstance().gui.setScreen(new HudEditScreen(s, AutoFishClient.hud()));
            }
        });
        return var2 + 40;
    }

    static int soundsBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Sounds var4 = var3.sounds;
        var2 = s.sub(var1, "Play when", var2);
        var2 = s.toggleRow(
            var1,
            "sToggle",
            UiText.title("sToggle"),
            UiText.desc("sToggle"),
            var2,
            var4.onToggle,
            () -> var4.onToggle = !var4.onToggle
        );
        var2 = s.toggleRow(var1, "sBite", UiText.title("sBite"), UiText.desc("sBite"), var2, var4.onBite, () -> var4.onBite = !var4.onBite);
        var2 = s.toggleRow(
            var1, "sSweep", UiText.title("sSweep"), UiText.desc("sSweep"), var2, var4.onSweep, () -> var4.onSweep = !var4.onSweep
        );
        var2 = s.sub(var1, "Sound effect", var2);
        Ui.card(var1, s.cx, var2, s.cw, 36);
        Ui.label(var1, s.font(), "Effect", "Click the arrows to pick one; it plays so you can hear it.", s.cx + 10, var2 + 7, s.cw - 200);
        ModConfig.Effect[] var5 = ModConfig.Effect.values();
        int var6 = s.cx + s.cw - 180;
        s.ui.button(var1, s.font(), "fxPrev", "‹", var6, var2 + 10, 16, 16, s.pmx, s.pmy, false, () -> {
            var4.effect = var5[(var4.effect.ordinal() + var5.length - 1) % var5.length];
            SkillsScreen.save();
            SoundFx.play(1.0F);
        });
        GuiUtil.roundedRect(var1, var6 + 20, var2 + 10, 76, 16, 5, Theme.field());
        String var7 = s.font().plainSubstrByWidth(var4.effect.label(), 72);
        var1.text(s.font(), var7, var6 + 20 + (76 - s.font().width(var7)) / 2, var2 + 14, -724230, false);
        s.ui.button(var1, s.font(), "fxNext", "›", var6 + 100, var2 + 10, 16, 16, s.pmx, s.pmy, false, () -> {
            var4.effect = var4.effect.next();
            SkillsScreen.save();
            SoundFx.play(1.0F);
        });
        s.ui.button(var1, s.font(), "fxTest", "Test", var6 + 122, var2 + 10, 48, 16, s.pmx, s.pmy, true, () -> SoundFx.play(1.0F));
        var2 += 40;
        return s.slider(
            var1,
            "volume",
            UiText.title("volume"),
            UiText.desc("volume"),
            var2,
            () -> var4.volumePercent,
            var1x -> var4.volumePercent = (int)var1x,
            0.0,
            400.0,
            10.0,
            SkillsScreen.PCT
        );
    }
}
