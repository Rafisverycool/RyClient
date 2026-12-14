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

    static int mineRot(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Mining var4 = var3.mining;
        var2 = s.dropdown(var1, "mNuke", "Nuker", "Breaks the blocks around you without turning your camera, like RDBT's nuker. No rotate: the server is told you look at each block (only blocks you can see, and the aim turns a limited amount per tick). Nuker: no aim at all, anything in reach, through walls too; easiest for anticheat to spot. While it's breaking, the macro doesn't walk, teleport or turn.", var2, com.ryclient.core.Nuker.MODES, var4.nuke, k -> {
            var4.nuke = k;
            SkillsScreen.save();
        });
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
                "Off: you stand still and it only breaks the blocks around you. On: when nothing is left in reach, it goes to the next vein (Movement section). With No rotate the etherwarp is aimed server-side only too; walking always uses your real rotation. It keeps walking while it breaks what it passes (it pauses only to look at a slow block).",
                var2,
                var4.nukeMove,
                () -> {
                    var4.nukeMove = !var4.nukeMove;
                    SkillsScreen.save();
                }
            );
        }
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
            "Mining mode",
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
}
