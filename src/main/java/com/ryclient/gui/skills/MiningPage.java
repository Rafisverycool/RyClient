package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.core.Ping;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MinerLearning;
import com.ryclient.mining.MiningQol;
import com.ryclient.mining.TickGlide;
import com.ryclient.pathfinding.Routes;
import com.ryclient.rotation.Rotator;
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

/** Mining tab: overview, blocks, tick gliding, rotations, walking and QoL. */
public final class MiningPage {
    private MiningPage() {
    }

    static int mineOverview(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        boolean var5 = Miner.keepFocus() && !Forager.running();
        Ui.card(var1, s.cx, var2, s.cw, 44);
        int var6 = FishingPage.stateColor(s);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, var6);
        String var7 = Commissions.running() ? Commissions.status() : (Routes.running() ? Routes.status() : Miner.status());
        var1.text(s.font(), s.font().plainSubstrByWidth(var7 + (Miner.msbActive() ? " (MSB on)" : ""), s.cw - 140), s.cx + 23, var2 + 9, var6, false);
        var1.text(
            s.font(),
            s.font()
                .plainSubstrByWidth(
                    var5
                        ? "Keeps going until you press "
                            + (var3.mining.toggleKey >= 0 ? Ui.keyName(var3.mining.toggleKey) : "/h mine")
                            + " again, even with the mouse ungrabbed or the game in the background."
                        : "Hold your pickaxe, stand by some mithril, then start.",
                    s.cw - 140
                ),
            s.cx + 23,
            var2 + 23,
            -6382936,
            false
        );
        s.ui.button(var1, s.font(), "mToggle", var5 ? "Stop" : "Start", s.cx + s.cw - 106, var2 + 13, 96, 18, s.pmx, s.pmy, !var5, () -> {
            Forager.stop(var4, "Stopped.");
            boolean var2x = Miner.keepFocus();
            Miner.toggle(var4);
            if (!var2x && Miner.keepFocus()) {
                s.onClose();
            }
        });
        var2 += 48;
        String[] var8 = new String[]{"Mined", "Per hour", "Titanium", "Active time"};
        long var9 = Miner.activeMs() / 1000L;
        String[] var11 = new String[]{
            String.valueOf(Miner.mined()), Miner.perHour(), String.valueOf(Miner.titanium()), String.format(Locale.US, "%d:%02d", var9 / 60L, var9 % 60L)
        };
        int[] var12 = new int[]{-11870592, Theme.accent(), -1710101, -340971};
        int var13 = s.cw >= 360 ? 4 : 2;
        byte var14 = 4;
        int var15 = (s.cw - var14 * (var13 - 1)) / var13;

        for (int var16 = 0; var16 < 4; var16++) {
            int var17 = s.cx + var16 % var13 * (var15 + var14);
            int var18 = var2 + var16 / var13 * 36;
            Ui.card(var1, var17, var18, var15, 32);
            var1.fill(var17 + 6, var18 + 8, var17 + 8, var18 + 24, var12[var16]);
            var1.text(s.font(), s.font().plainSubstrByWidth(var8[var16], var15 - 18), var17 + 13, var18 + 7, -6382936, false);
            var1.text(s.font(), s.font().plainSubstrByWidth(var11[var16], var15 - 18), var17 + 13, var18 + 18, -724230, false);
        }

        var2 += 4 / var13 * 36;
        int var24 = s.labelCard(
            var1,
            "By colour",
            "Blue " + Miner.minedKind(0) + ", green " + Miner.minedKind(1) + ", gray " + Miner.minedKind(2) + ", titanium " + Miner.titanium() + ".",
            var2,
            90
        );
        s.ui
            .button(
                var1, s.font(), "mReset", "Reset stats", s.cx + s.cw - 88, var2 + (var24 - 16) / 2, 80, 16, s.pmx, s.pmy, false, Miner::resetStats
            );
        var2 += var24 + 4;
        var2 = s.dropdown(
            var1,
            "mMode",
            UiText.title("mMode"),
            UiText.desc("mMode"),
            var2,
            SkillsScreen.MODE_OPTS,
            var3.mining.mode,
            var2x -> {
                if (Miner.keepFocus()) {
                    Miner.toggle(var4);
                }

                var3.mining.mode = var2x;
            }
        );
        var2 = s.keyRow(
            var1,
            "mKey",
            UiText.title("mKey"),
            UiText.desc("mKey"),
            var2,
            var3.mining.toggleKey,
            var1x -> {
                var3.mining.toggleKey = var1x;
                SkillsScreen.save();
            }
        );
        return var2 - 4;
    }

    static int mineBlocks(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = s.dropdown(
            var1,
            "mPrio",
            UiText.title("mPrio"),
            UiText.desc("mPrio"),
            var2,
            SkillsScreen.COLOUR_OPTS,
            var4.priority,
            var1x -> var4.priority = var1x
        );
        var2 = s.dropdown(
            var1,
            "mMsb",
            UiText.title("mMsb"),
            UiText.desc("mMsb"),
            var2,
            SkillsScreen.COLOUR_OPTS,
            var4.msbPriority,
            var1x -> var4.msbPriority = var1x
        );
        var2 = s.toggleRow(
            var1,
            "mTi",
            UiText.title("mTi"),
            UiText.desc("mTi"),
            var2,
            var4.titanium,
            () -> var4.titanium = !var4.titanium
        );
        var2 = s.slider(
            var1,
            "mPrioTurn",
            UiText.title("mPrioTurn"),
            UiText.desc("mPrioTurn"),
            var2,
            () -> var4.priorityTurn,
            var1x -> var4.priorityTurn = (int)var1x,
            0.0,
            180.0,
            5.0,
            new SkillsScreen.Unit(1.0, "°", 0)
        );
        var2 = s.toggleRow(
            var1, "mSneak", UiText.title("mSneak"), UiText.desc("mSneak"), var2, var4.sneak, () -> var4.sneak = !var4.sneak
        );
        var2 = s.toggleRow(
            var1,
            "mPrecision",
            UiText.title("mPrecision"),
            UiText.desc("mPrecision"),
            var2,
            var4.precision,
            () -> var4.precision = !var4.precision
        );
        var2 = s.toggleRow(
            var1,
            "mAutoMsb",
            UiText.title("mAutoMsb"),
            UiText.desc("mAutoMsb"),
            var2,
            var4.autoMsb,
            () -> var4.autoMsb = !var4.autoMsb
        );
        var2 = s.toggleRow(
            var1,
            "mReclick",
            UiText.title("mReclick"),
            UiText.desc("mReclick"),
            var2,
            var4.reclick,
            () -> var4.reclick = !var4.reclick
        );
        return s.slider(
            var1,
            "mGiveUp",
            UiText.title("mGiveUp"),
            UiText.desc("mGiveUp"),
            var2,
            () -> var4.giveUpSec,
            var1x -> var4.giveUpSec = (int)var1x,
            3.0,
            60.0,
            1.0,
            new SkillsScreen.Unit(1.0, " s", 0)
        );
    }

    static int mineGlide(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = s.toggleRow(
            var1,
            "mGlideOn",
            UiText.title("mGlideOn"),
            UiText.desc("mGlideOn"),
            var2,
            var4.tickGlide,
            () -> var4.tickGlide = !var4.tickGlide
        );
        var2 = s.toggleRow(
            var1,
            "mInsta",
            UiText.title("mInsta"),
            UiText.desc("mInsta"),
            var2,
            var4.instaFast,
            () -> var4.instaFast = !var4.instaFast
        );
        int var5 = s.labelCard(
            var1,
            "Now",
            (Ping.measured() ? "Ping " + TickGlide.pingMs() + " ms (measured)" : "Ping: measuring (mine a block)")
                + ", TPS "
                + String.format(Locale.US, "%.1f", TickGlide.tps())
                + ": leaves "
                + TickGlide.glideTicks()
                + " tick"
                + (TickGlide.glideTicks() == 1 ? "" : "s")
                + " early. A block that turns into titanium is skipped for one block, then mined after.",
            var2,
            10
        );
        var2 += var5 + 4;
        return s.slider(
            var1,
            "mGlideOff",
            UiText.title("mGlideOff"),
            UiText.desc("mGlideOff"),
            var2,
            () -> var4.glideOffset,
            var1x -> var4.glideOffset = (int)var1x,
            -3.0,
            3.0,
            1.0,
            new SkillsScreen.Unit(1.0, " ticks", 0)
        );
    }

    /** Excavator macro (glacite powder from the Fossil Excavator with suspicious scrap, port of V5's). */
    static int mineExcavator(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining m = var3.mining;
        boolean on = com.ryclient.mining.Excavator.running();
        int h = s.labelCard(var1, "Excavator macro", "Gets glacite powder from the Fossil Excavator using suspicious scrap. Warps to Camp, walks to the excavator, opens it and digs (lime tiles first, else random dirt). "
            + (on ? "Now: " + com.ryclient.mining.Excavator.status : "Pick Excavator as the mining mode and use the mining key, or press Start. Have suspicious scrap in your inventory."), var2, 120);
        s.ui.button(var1, s.font(), "mExcToggle", on ? "Stop" : "Start", s.cx + s.cw - 106, var2 + (h - 18) / 2, 96, 18, s.pmx, s.pmy, !on,
            () -> com.ryclient.mining.Excavator.toggle(net.minecraft.client.Minecraft.getInstance()));
        var2 += h + 4;
        var2 = s.toggleRow(var1, "mExcNoDelay", "No delay", "Ignores tick delay and clicks as soon as possible.", var2, m.excavatorNoDelay,
            () -> { m.excavatorNoDelay = !m.excavatorNoDelay; SkillsScreen.save(); });
        if (!m.excavatorNoDelay) {
            var2 = s.slider(var1, "mExcDelay", "Tick delay", "Amount of ticks until the player can click again.", var2,
                () -> m.excavatorDelay, v -> m.excavatorDelay = (int) v, 1.0, 10.0, 1.0, new SkillsScreen.Unit(1.0, " ticks", 0));
        }
        return var2;
    }

    /** Nuker: how blocks get broken (off, no rotate, nuker) and its options. */
    static int mineNuke(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = s.dropdown(var1, "mNuke", "Nuker", "Mines the blocks selected in this mining macro (the list below), within normal reach. No rotate: server-side aim, only blocks you can see. Nuker: no aim, everything selected in reach.", var2, com.ryclient.core.Nuker.MODES, var4.nuke, k -> {
            var4.nuke = k;
            SkillsScreen.save();
        });
        if (var4.nuke == 2) {
            if (var4.meteor == null) var4.meteor = new ModConfig.MeteorOptions();
            var2 = MiningPage.meteorOptions(s, var1, var2, var4.meteor, "MiningPage");
        }
        if (var4.nuke == 1) {
            var2 = s.slider(
                var1,
                "mNukeTurn",
                "Max turn per tick",
                "How far the fake server aim may turn in one tick. 0 = no limit (instant snaps). Higher = faster on blocks spread around you, but riskier: real players can't flick 150° every tick. Lower = safer and barely slower, since blocks next to each other are usually only 5-20° apart.",
                var2,
                () -> var4.nukeTurn,
                v -> var4.nukeTurn = (int) v,
                0.0,
                180.0,
                1.0,
                new SkillsScreen.Unit(1.0, "°", 0)
            );
        }
        if (var4.nuke != 0) {
            var2 = s.toggleRow(
                var1,
                "mNukeLook",
                "Look at slow blocks",
                "Turns your real camera (humanized) onto blocks that take more than one hit while the nuker breaks them, so it looks like you're mining by hand. Instamine blocks never turn the camera.",
                var2,
                var4.nukeLook,
                () -> {
                    var4.nukeLook = !var4.nukeLook;
                    SkillsScreen.save();
                }
            );
            var2 = s.toggleRow(
                var1,
                "mNukeMove",
                "Move while nuking",
                "Allow travel between targets. For wheat, enable walking in Movement.",
                var2,
                var4.nukeMove,
                () -> {
                    var4.nukeMove = !var4.nukeMove;
                    SkillsScreen.save();
                }
            );
            var2 = s.toggleRow(
                var1,
                "mHubSwap",
                "Swap lobbies when nothing's left",
                "When nothing has been mined for the time below (no selected blocks left nearby, e.g. a harvested wheat field), warps to another lobby and back to get fresh blocks, then carries on.",
                var2,
                var4.hubSwap,
                () -> {
                    var4.hubSwap = !var4.hubSwap;
                    SkillsScreen.save();
                }
            );
            if (var4.hubSwap) {
                var2 = s.slider(var1, "mHubSwapSec", "Swap after", "How long without mining anything before it swaps lobbies.", var2,
                    () -> var4.hubSwapSec, v -> var4.hubSwapSec = (int) v, 5.0, 120.0, 1.0, SkillsScreen.SECS);
            }
        }
        return var2;
    }

    /** Rotations: how the camera turns between blocks (tick gliding is added under it). */
    static int mineRot(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        var2 = s.slider(
            var1,
            "mSpeed",
            "Mining rotation multiplier",
            "How fast it turns from block to block, on top of the base pace (Rotations tab). Now: 90° in about " + RotationsPage.turn90(var6, var4.speed / 100.0) + " ms.",
            var2,
            () -> var4.speed,
            var1x -> var4.speed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        var2 = s.dropdown(
            var1,
            "mStyle",
            "Mining style",
            var4.learn
                ? "Watches you mine by hand (macro off): the pause after a block breaks, how fast you turn to the next, where on a face you aim and how your hand drifts while holding. Turns still use the rotation engine's curve, tremor and smoothing."
                : "Fixed human-like defaults for the pause, turn pace, aim spread and drift.",
            var2,
            SkillsScreen.MINE_STYLES,
            var4.learn ? 0 : 1,
            var1x -> var4.learn = var1x == 0
        );
        if (var4.learn) {
            ModConfig.MineProfile var8 = MinerLearning.profile(false);
            String var9 = Rotator.profileName();
            int var10 = var8 == null ? 0 : var8.samples;
            String var11 = var10 < 10
                ? "Learning " + var9 + ": " + var10 + "/10 block switches so far. Mine some mithril yourself; until then it uses the defaults."
                : var9
                    + " ("
                    + var10
                    + " switches): waits ~"
                    + Math.round(var8.switchMs)
                    + " ms (±"
                    + Math.round(var8.switchSd)
                    + ") after a break, turns 30° in ~"
                    + Math.round(70.0 + var8.b * (Math.log(8.5) / Math.log(2.0)))
                    + " ms, aims ~"
                    + Math.round(var8.spread * 100.0)
                    + "% off centre, drifts "
                    + String.format(Locale.US, "%.2f", var8.drift)
                    + "°/tick while holding.";
            int var12 = s.labelCard(var1, "What it learned", var11, var2, 90);
            s.ui.button(var1, s.font(), "mForget", "Forget", s.cx + s.cw - 80, var2 + (var12 - 16) / 2, 70, 16, s.pmx, s.pmy, false, () -> {
                var4.profiles.remove(var9);
                SkillsScreen.save();
            });
            var2 += var12 + 4;
        }

        int var15 = s.labelCard(var1, "Feel", "Curve, tremor, overshoot and smoothing are shared with everything else in the Rotations tab.", var2, 90);

        s.ui
            .button(
                var1,
                s.font(),
                "mRotOpen",
                "Open",
                s.cx + s.cw - 80,
                var2 + (var15 - 16) / 2,
                70,
                16,
                s.pmx,
                s.pmy,
                true,
                () -> Tabs.open(Tabs.Tab.ROTATIONS, RyClient.macro())
            );
        return var2 + var15 + 4;
    }

    static int mineWalk(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = s.checkRow(
            var1,
            "mTravel",
            "Ways to move",
            "How it gets to the next vein when nothing's left in reach. Walk: the pathfinder (never digs). Etherwarp: when the vein is more than 10 blocks away and an Aspect of the Void is in your hotbar. In the Crystal Hollows it also mines through automatically when there's no walkable route at all (never through lava or bedrock).",
            var2,
            new String[]{"Walk", "Etherwarp"},
            new boolean[]{var4.travelWalk, var4.travelEther},
            k -> {
                if (k == 0) {
                    var4.travelWalk = !var4.travelWalk;
                } else {
                    var4.travelEther = !var4.travelEther;
                }
            }
        );
        var2 = s.toggleRow(
            var1,
            "mWalkOn",
            UiText.title("mWalkOn"),
            UiText.desc("mWalkOn"),
            var2,
            var4.walk,
            () -> var4.walk = !var4.walk
        );
        if (var4.walk) {
            var2 = s.slider(
                var1,
                "mRange",
                UiText.title("mRange"),
                UiText.desc("mRange"),
                var2,
                () -> var4.scanRange,
                var1x -> var4.scanRange = (int)var1x,
                8.0,
                48.0,
                1.0,
                new SkillsScreen.Unit(1.0, " bl", 0)
            );
        }
        var2 = s.toggleRow(
            var1,
            "mCloser",
            UiText.title("mCloser"),
            UiText.desc("mCloser"),
            var2,
            var4.moveCloser,
            () -> var4.moveCloser = !var4.moveCloser
        );
        if (var4.moveCloser) {
            var2 = s.slider(
                var1,
                "mCloserR",
                UiText.title("mCloserR"),
                UiText.desc("mCloserR"),
                var2,
                () -> var4.closerRadius,
                var1x -> var4.closerRadius = var1x,
                1.5,
                4.5,
                0.1,
                SkillsScreen.BL
            );
        }
        var2 = s.toggleRow(
            var1,
            "mChase",
            UiText.title("mChase"),
            UiText.desc("mChase"),
            var2,
            var4.chasePriority,
            () -> var4.chasePriority = !var4.chasePriority
        );

        return var2;
    }

    static int mineQol(SkillsScreen s, GuiGraphicsExtractor g, int y, ModConfig f) {
        ModConfig.Mining m = f.mining;
        y = s.toggleRow(
            g, "mQolMine", UiText.title("mQolMine"),
            UiText.desc("mQolMine"),
            y, m.qolAutoMine, () -> m.qolAutoMine = !m.qolAutoMine
        );
        y = s.dropdown(
            g, "mQolPreset", UiText.title("mQolPreset"),
            UiText.desc("mQolPreset"),
            y, MiningQol.PRESETS, Math.clamp((long)m.qolPreset, 0, MiningQol.PRESETS.length - 1), v -> {
                MiningQol.applyPreset(v);
                SkillsScreen.save();
            }
        );
        y = MiningListsPage.blockList(s, g, y, m.qolBlocks, "Whitelisted blocks (" + m.qolBlocks.size() + ")", "Auto mine only holds left click on these. Search and click to add, X to remove.");
        y = s.toggleRow(
            g, "mQolAbility", "Auto ability",
            "Uses your pickaxe ability (Mining Speed Boost, Pickobulus...) a moment after it's off cooldown, while you're mining with a pickaxe or drill: lets go of left click, right-clicks, then holds left click again. Now: "
                + MiningQol.ability() + (MiningQol.abilityReady() ? " ready" : " on cooldown") + ".",
            y, m.qolAutoAbility, () -> m.qolAutoAbility = !m.qolAutoAbility
        );
        if (m.qolAutoAbility) {
            y = s.rangeSlider(
                g, "mQolDelay", UiText.title("mQolDelay"),
                UiText.desc("mQolDelay"),
                y, () -> m.qolAbilityMin, () -> m.qolAbilityMax, v -> m.qolAbilityMin = (int)v, v -> m.qolAbilityMax = (int)v, 0.0, 3000.0, 50.0, SkillsScreen.MILLIS
            );
        }
        return y;
    }

    static int mineCustom(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        var2 = MiningListsPage.blockList(s, 
            var1,
            var2,
            var3.mining.customBlocks,
            "Blocks to mine",
            "Search and click to add. Top of the list = mined first. Instamine: assumed to break the moment it's hit, so it never waits and sweeps on to the next one, left-right-left, turning only as far as it must. With the Nuker on, instamine blocks get a new block every tick.",
            var3.mining.instaBlocks,
            var3.mining.blatantBlocks
        );
        var2 = s.toggleRow(
            var1,
            "mInstaWalk",
            "Walk while instamining",
            "Holds W and strafes the way it's sweeping (D sweeping right, A sweeping left), like a player insta-mining a strip. Stops stepping where there's no ground or a wall ahead.",
            var2,
            var3.mining.instaWalk,
            () -> var3.mining.instaWalk = !var3.mining.instaWalk
        );
        var2 = s.toggleRow(
            var1,
            "mRowStrafe",
            "Strafe along rows",
            "For normal blocks: when a lot of them line up beside you, it walks left or right along the row while mining, like in a strip.",
            var2,
            var3.mining.rowStrafe,
            () -> var3.mining.rowStrafe = !var3.mining.rowStrafe
        );
        return var2;
    }

    static int meteorOptions(SkillsScreen s, GuiGraphicsExtractor g, int y, ModConfig.MeteorOptions c, String id) {
        y=s.preview.draw(s,g,y,c,id);
        switch(s.preview.tab){
            case 0 -> {
                y=s.dropdown(g,id+"mode","Mode","Flatten preserves the floor. Smash targets zero-hardness blocks only.",y,
                new String[]{"All","Flatten","Smash"},c.mode,v->c.mode=v);
                y=s.dropdown(g,id+"shape","Shape","Directional boxes follow your facing direction.",y,
                new String[]{"Sphere","Uniform cube","Directional box"},c.shape,v->c.shape=v);
                y=s.dropdown(g,id+"sort","Priority","Order of eligible blocks.",y,
                new String[]{"None","Closest","Furthest","Top down"},c.sort,v->c.sort=v);
                if(c.shape!=2)y=s.slider(g,id+"range","Range","Limited by normal interaction reach.",y,()->c.range,v->c.range=(int)v,1,6,1,new SkillsScreen.Unit(1.0,"",0));
                if (c.shape==2) {
                y=s.slider(g,id+"up","Up","Distance in blocks.",y,()->c.up,v->c.up=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"down","Down","Distance in blocks.",y,()->c.down,v->c.down=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"left","Left","Distance in blocks.",y,()->c.left,v->c.left=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"right","Right","Distance in blocks.",y,()->c.right,v->c.right=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"forward","Forward","Distance in blocks.",y,()->c.forward,v->c.forward=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"back","Back","Distance in blocks.",y,()->c.back,v->c.back=(int)v,0,6,1,new SkillsScreen.Unit(1.0,"",0));
                }
                y=s.toggleRow(g,id+"suitable","Suitable tools only","Skip blocks that require a different tool.",y,c.suitable,()->c.suitable=!c.suitable);
            }
            case 1 -> {
                y=s.toggleRow(g,id+"load","Low load","One break per batch with a one-tick minimum delay. Hides in-world outlines and fade effects.",y,c.lowLoad,()->c.lowLoad=!c.lowLoad);
                y=s.slider(g,id+"delay","Delay","Ticks between batches.",y,()->c.delay,v->c.delay=(int)v,0,20,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.slider(g,id+"limit","Blocks per tick","Only instant breaks can share a tick.",y,()->c.limit,v->c.limit=(int)v,1,8,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.toggleRow(g,id+"packet","Packet mining","Sends start and stop together. Servers may reject attempts. Use only where allowed.",y,c.packets,()->c.packets=!c.packets);
                y=s.toggleRow(g,id+"rotate","Rotate to target","Turn the camera to the selected block. Limits batches to one target.",y,c.rotate,()->c.rotate=!c.rotate);
            }
            case 2 -> {
                if(c.lowLoad)y=s.sub(g,"World effects paused by Low load",y);
                y=s.toggleRow(g,id+"outline","Target outline","Highlight the current target.",y,c.outline,()->c.outline=!c.outline);
                y=s.toggleRow(g,id+"animate","Break animation","Fade a box after each break attempt.",y,c.animate,()->c.animate=!c.animate);
                if(c.animate||c.outline) y=s.slider(g,id+"hue","Highlight hue","Hue in degrees.",y,()->c.hue,v->c.hue=(int)v,0,360,1,new SkillsScreen.Unit(1.0,"",0));
                if(c.animate) y=s.slider(g,id+"fade","Fade time","Duration in ticks.",y,()->c.duration,v->c.duration=(int)v,1,40,1,new SkillsScreen.Unit(1.0,"",0));
                y=s.toggleRow(g,id+"swing","Swing hand","Play the hand animation when mining.",y,c.swing,()->c.swing=!c.swing);
            }
        }
        return y;
    }
}
