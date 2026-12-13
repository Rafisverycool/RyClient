package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.combat.Fighter;
import com.ryclient.core.Failsafes;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.fish.core.AutomationState;
import com.ryclient.fish.player.HotbarResolver;
import com.ryclient.fish.stats.EventLog;
import com.ryclient.fish.stats.SessionStats;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.mining.Miner;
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

/** Fishing tab sections. */
public final class FishingPage {
    private FishingPage() {
    }

    static int stateColor(SkillsScreen s) {
        if (s.fight) {
            return Fighter.running() ? -11870592 : -7699308;
        } else if (s.hunt) {
            return Hunter.running() ? -11870592 : -7699308;
        } else if (s.katch) {
            return Catcher.running() ? -11870592 : -7699308;
        } else if (s.safe) {
            return Failsafes.watching() ? -11870592 : -7699308;
        } else if (s.forage) {
            return Forager.running() ? -11870592 : -7699308;
        } else if (s.mine) {
            return !Miner.running() ? -7699308 : (Miner.msbActive() ? -290244 : -11870592);
        } else if (s.rot) {
            return Theme.accent();
        } else {
            AutomationController var1 = SkillsScreen.ctl();
            if (var1 != null && var1.isEnabled()) {
                return switch (var1.state()) {
                    case PAUSED -> var1.pauseResumesAutomatically() ? -340971 : -495247;
                    case COMBAT_SWEEP -> -290244;
                    case WAITING_FOR_BITE -> Theme.accent();
                    default -> -11870592;
                };
            } else {
                return -7699308;
            }
        }
    }

    static int overview(SkillsScreen s, GuiGraphicsExtractor var1, int var2) {
        int var3 = s.pmx;
        int var4 = s.pmy;
        AutomationController var5 = SkillsScreen.ctl();
        Minecraft var6 = Minecraft.getInstance();
        boolean var7 = var5 != null && var5.isEnabled();
        boolean var8 = var7 && var5.state() == AutomationState.PAUSED && !var5.pauseResumesAutomatically();
        Ui.card(var1, s.cx, var2, s.cw, 44);
        String var9 = !var7
            ? "Ready when you are"
            : (
                var5.state() != AutomationState.PAUSED
                    ? var5.state().label()
                    : (var5.pauseResumesAutomatically() ? "Paused while a menu is open" : "Paused: " + var5.pauseReason())
            );
        int var10 = stateColor(s);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, var10);
        int var11 = var8 ? 128 : 96;
        var1.text(s.font(), s.font().plainSubstrByWidth(var9, s.cw - var11 - 40), s.cx + 23, var2 + 9, var10, false);
        AutomationController.Progress var12 = var7 ? var5.progress() : null;
        if (var12 != null) {
            int var13 = s.cw - var11 - 42;
            var1.text(s.font(), s.font().plainSubstrByWidth(var12.label(), var13), s.cx + 23, var2 + 22, -6382936, false);
            GuiUtil.roundedRect(var1, s.cx + 23, var2 + 33, var13, 3, 1, 687865855);
            int var14 = Math.round(var13 * var12.fraction());
            if (var14 > 0) {
                GuiUtil.roundedRect(var1, s.cx + 23, var2 + 33, var14, 3, 1, var10);
            }
        } else if (!var7) {
            var1.text(s.font(), "Hold your rod in the hotbar, face the water, then start.", s.cx + 23, var2 + 23, -6382936, false);
        }

        int var33 = s.cx + s.cw - 10 - var11;
        if (var8) {
            s.ui.button(var1, s.font(), "fRestart", "Restart", var33, var2 + 13, 62, 18, var3, var4, true, () -> {
                var5.stop(var6, "restart");
                var5.toggle(var6);
                if (var5.isEnabled()) {
                    s.onClose();
                }
            });
            s.ui.button(var1, s.font(), "fStop", "Stop", var33 + 66, var2 + 13, 62, 18, var3, var4, false, () -> var5.toggle(var6));
        } else if (var5 != null) {
            s.ui.button(var1, s.font(), "fToggle", var7 ? "Stop" : "Start", var33, var2 + 13, var11, 18, var3, var4, !var7, () -> {
                var5.toggle(var6);
                if (var5.isEnabled()) {
                    s.onClose();
                }
            });
        }

        var2 += 48;
        SessionStats var34 = AutoFishClient.stats();
        String[] var15 = new String[]{"Catches", "Per hour", "Defeated (est.)", "Active time"};
        String[] var16 = var34 == null
            ? new String[]{"0", "0", "0", "0:00"}
            : new String[]{String.valueOf(var34.bites()), var34.bitesPerHour(), String.valueOf(var34.kills()), var34.activeTime()};
        int[] var17 = new int[]{-11870592, Theme.accent(), -495247, -340971};
        int var18 = s.cw >= 360 ? 4 : 2;
        byte var19 = 4;
        int var20 = (s.cw - var19 * (var18 - 1)) / var18;

        for (int var21 = 0; var21 < 4; var21++) {
            int var22 = s.cx + var21 % var18 * (var20 + var19);
            int var23 = var2 + var21 / var18 * 36;
            Ui.card(var1, var22, var23, var20, 32);
            var1.fill(var22 + 6, var23 + 8, var22 + 8, var23 + 24, var17[var21]);
            var1.text(s.font(), s.font().plainSubstrByWidth(var15[var21], var20 - 18), var22 + 13, var23 + 7, -6382936, false);
            var1.text(s.font(), s.font().plainSubstrByWidth(var16[var21], var20 - 18), var22 + 13, var23 + 18, -724230, false);
        }

        var2 += 4 / var18 * 36;
        List var35 = AutoFishClient.events() == null ? List.of() : AutoFishClient.events().latest(5);
        int var36 = 26 + Math.max(1, var35.size()) * 11 + 6;
        Ui.card(var1, s.cx, var2, s.cw, var36);
        var1.text(s.font(), "Recent activity", s.cx + 10, var2 + 9, -724230, false);
        if (var34 != null) {
            s.ui.button(var1, s.font(), "fReset", "Reset stats", s.cx + s.cw - 82, var2 + 5, 74, 16, var3, var4, false, var34::reset);
        }

        if (var35.isEmpty()) {
            var1.text(s.font(), "Nothing yet.", s.cx + 10, var2 + 26, -6382936, false);
        }

        for (int var37 = 0; var37 < var35.size(); var37++) {
            EventLog.Entry var24 = (EventLog.Entry)var35.get(var35.size() - 1 - var37);
            int var25 = var2 + 26 + var37 * 11;
            var1.text(s.font(), var24.time(), s.cx + 10, var25, -8948865, false);
            int var26 = s.cx + 16 + s.font().width(var24.time());
            var1.text(
                s.font(), s.font().plainSubstrByWidth(var24.text(), s.cx + s.cw - 10 - var26), var26, var25, var37 == 0 ? -724230 : -6382936, false
            );
        }

        var2 += var36 + 4;
        ModConfig var38 = SkillsScreen.cfg();
        var2 = s.keyRow(
            var1, "kToggle", UiText.title("kToggle"), UiText.desc("kToggle"), var2, var38.toggleKey, var1x -> {
                var38.toggleKey = var1x;
                SkillsScreen.save();
            }
        );
        var2 = s.keyRow(var1, "kLook", UiText.title("kLook"), UiText.desc("kLook"), var2, var38.lookDownKey, var1x -> {
            var38.lookDownKey = var1x;
            SkillsScreen.save();
        });
        var2 = s.keyRow(var1, "kHud", UiText.title("kHud"), UiText.desc("kHud"), var2, var38.hudKey, var1x -> {
            var38.hudKey = var1x;
            SkillsScreen.save();
        });
        return var2 - 4;
    }

    static int fishingBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Timing var4 = var3.timing;
        ModConfig.Bite var5 = var3.bite;
        var2 = s.sub(var1, "Timing", var2);
        var2 = rodCard(s, var1, var2);
        var2 = s.rangeSlider(
            var1,
            "recast",
            UiText.title("recast"),
            UiText.desc("recast"),
            var2,
            () -> var4.castDelayTicks,
            () -> var4.castDelayMaxTicks,
            var1x -> var4.castDelayTicks = (int)var1x,
            var1x -> var4.castDelayMaxTicks = (int)var1x,
            5.0,
            100.0,
            1.0,
            SkillsScreen.MS
        );
        var2 = s.rangeSlider(
            var1,
            "reel",
            UiText.title("reel"),
            UiText.desc("reel"),
            var2,
            () -> var4.reelDelayTicks,
            () -> var4.reelDelayMaxTicks,
            var1x -> var4.reelDelayTicks = (int)var1x,
            var1x -> var4.reelDelayMaxTicks = (int)var1x,
            0.0,
            40.0,
            1.0,
            SkillsScreen.MS
        );
        var2 = s.slider(
            var1,
            "pickup",
            UiText.title("pickup"),
            UiText.desc("pickup"),
            var2,
            () -> var4.pickupDelayTicks,
            var1x -> var4.pickupDelayTicks = (int)var1x,
            5.0,
            100.0,
            1.0,
            SkillsScreen.MS
        );
        var2 = s.slider(
            var1,
            "castDelay",
            UiText.title("castDelay"),
            UiText.desc("castDelay"),
            var2,
            () -> var4.slotSwitchDelayTicks,
            var1x -> var4.slotSwitchDelayTicks = (int)var1x,
            1.0,
            20.0,
            1.0,
            SkillsScreen.MS
        );
        var2 = s.slider(
            var1,
            "biteTimeout",
            UiText.title("biteTimeout"),
            UiText.desc("biteTimeout"),
            var2,
            () -> var4.biteTimeoutTicks,
            var1x -> var4.biteTimeoutTicks = (int)var1x,
            100.0,
            2400.0,
            20.0,
            SkillsScreen.SEC
        );
        var2 = s.sub(var1, "Bite detection", var2);
        var2 = s.dropdown(
            var1,
            "biteMode",
            UiText.title("biteMode"),
            UiText.desc("biteMode"),
            var2,
            SkillsScreen.BITE_MODES,
            var5.mode,
            var1x -> var5.mode = var1x
        );
        if (var5.mode != 0) {
            if (var5.mode != 1) {
                var2 = s.slider(
                    var1,
                    "landing",
                    "Landing",
                    "Ignore bites s long after casting, while the bobber lands.",
                    var2,
                    () -> var5.settleTicks,
                    var1x -> var5.settleTicks = (int)var1x,
                    0.0,
                    100.0,
                    1.0,
                    SkillsScreen.MS
                );
            }

            return var2;
        } else {
            var2 = s.toggleRow(
                var1,
                "marker",
                UiText.title("marker"),
                UiText.desc("marker"),
                var2,
                var5.useMarker,
                () -> var5.useMarker = !var5.useMarker
            );
            var2 = s.slider(
                var1,
                "agree",
                UiText.title("agree"),
                UiText.desc("agree"),
                var2,
                () -> var5.signalsNeeded,
                var1x -> var5.signalsNeeded = (int)var1x,
                1.0,
                3.0,
                1.0,
                SkillsScreen.WHOLE
            );
            var2 = s.toggleRow(
                var1,
                "flag",
                UiText.title("flag"),
                UiText.desc("flag"),
                var2,
                var5.useBitingFlag,
                () -> var5.useBitingFlag = !var5.useBitingFlag
            );
            var2 = s.toggleRow(
                var1,
                "splash",
                UiText.title("splash"),
                UiText.desc("splash"),
                var2,
                var5.useSound,
                () -> var5.useSound = !var5.useSound
            );
            var2 = s.toggleRow(
                var1,
                "motion",
                UiText.title("motion"),
                UiText.desc("motion"),
                var2,
                var5.useMotion,
                () -> var5.useMotion = !var5.useMotion
            );
            return s.slider(
                var1,
                "landing",
                "Landing",
                "While landing, only the \"!\" counts.",
                var2,
                () -> var5.settleTicks,
                var1x -> var5.settleTicks = (int)var1x,
                0.0,
                100.0,
                1.0,
                SkillsScreen.MS
            );
        }
    }

    static int rodCard(SkillsScreen s, GuiGraphicsExtractor var1, int var2) {
        LocalPlayer var3 = Minecraft.getInstance().player;
        int var4 = var3 == null ? -1 : HotbarResolver.findRod(var3, SkillsScreen.cfg());
        String var5 = var3 == null
            ? "Picks the fishing rod from your hotbar by itself."
            : (
                var4 < 0
                    ? "No fishing rod in your hotbar right now."
                    : "Found: " + var3.getInventory().getItem(var4).getHoverName().getString() + " (slot " + (var4 + 1) + ")."
            );
        int var6 = s.labelCard(var1, "Rod", var5, var2, 30);
        if (var3 != null && var4 >= 0) {
            GuiUtil.item(var1, var3.getInventory().getItem(var4), s.cx + s.cw - 26, var2 + (var6 - 16) / 2, 16.0F);
        }

        return var2 + var6 + 4;
    }
}
