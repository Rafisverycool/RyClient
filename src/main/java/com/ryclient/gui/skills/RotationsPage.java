package com.ryclient.gui.skills;

import com.ryclient.RyClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.sound.SoundFx;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.UiText;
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

/** Rotations tab: speed, feel, self-learning, blatant, walking and etherwarp. */
public final class RotationsPage {
    private RotationsPage() {
    }

    static int rotationBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        var2 = s.toggleRow(
            var1,
            "lookDown",
            UiText.title("lookDown"),
            UiText.desc("lookDown"),
            var2,
            var3.combat.lookStraightDown,
            () -> {
                var3.combat.lookStraightDown = !var3.combat.lookStraightDown;
                SoundFx.toggled(var3.combat.lookStraightDown);
            }
        );
        ModConfig.Rotation var4 = var3.rotation;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        var2 = s.slider(
            var1,
            "rFishSpeed",
            "Fishing rotation multiplier",
            "How fast fishing turns (looking down, aiming at mobs, melee), on top of the base pace"
                + (var5 != null ? " learned from you" : "")
                + ". Now: 90° in about "
                + turn90(var6, var4.fishSpeed / 100.0)
                + " ms.",
            var2,
            () -> var4.fishSpeed,
            var1x -> var4.fishSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        int var8 = s.labelCard(
            var1,
            "Feel and self-learning",
            "Same rotation engine as everything else: curve, tremor, smoothing and learning live in the Rotations tab.",
            var2,
            90
        );
        s.ui
            .button(
                var1,
                s.font(),
                "rOpen",
                "Open",
                s.cx + s.cw - 80,
                var2 + (var8 - 16) / 2,
                70,
                16,
                s.pmx,
                s.pmy,
                true,
                () -> Tabs.open(Tabs.Tab.ROTATIONS, RyClient.macro())
            );
        return var2 + var8 + 4;
    }

    static int credit(SkillsScreen s, GuiGraphicsExtractor g, String text, int y) {
        g.text(s.font(), text, s.cx + s.cw - 8 - s.font().width(text), y, 0xFFF5A9C8, false);
        return y + 12;
    }

    static int turning(SkillsScreen s, GuiGraphicsExtractor var1, String var2, int var3, IntSupplier var4, IntConsumer var5, boolean var6, Runnable var7) {
        var3 = s.toggleRow(
            var1,
            var2 + "Bl",
            "⚠ Blatant rotations",
            "Off: turns like the Rotations tab says (curves, speed, your learned pace). On: instant, straight onto each target in one frame. High ban risk.",
            var3,
            var6,
            var7
        );
        var3 = credit(s, var1, "special thanks to ym3i <3", var3);
        return var6
            ? s.disclaimer(
                var1,
                "HIGH BAN RISK",
                "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and s makes yours obvious. Don't use it on an account you care about. You've been warned.",
                var3
            )
            : s.slider(
                var1,
                var2 + "Sp",
                "Turn speed",
                "Of the top turning speed in the Rotations tab.",
                var3,
                () -> var4.getAsInt(),
                var1x -> var5.accept((int)var1x),
                20.0,
                300.0,
                5.0,
                SkillsScreen.TIMES
            );
    }

    static int rotBlatant(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = s.disclaimer(
            var1,
            "HIGH BAN RISK",
            "Blatant rotations snap your camera straight onto each target in a single frame. No real player turns like that: it is about the easiest thing for an anticheat, or staff spectating you, to spot. Expect a much higher chance of a ban. Macros of any kind are against Hypixel's rules, and s makes yours obvious. Don't use it on an account you care about. You've been warned.",
            var2
        );
        return credit(s, var1, "special thanks to ym3i <3", s.toggleRow(
            var1,
            "rBlatOn",
            UiText.title("rBlatOn"),
            UiText.desc("rBlatOn"),
            var2,
            var4.blatant,
            () -> var4.blatant = !var4.blatant
        ));
    }

    /** Travel modes: one row per module, a tick box for each way of getting around. */
    static int rotTravel(SkillsScreen s, GuiGraphicsExtractor g, int y, ModConfig c) {
        com.ryclient.pathfinding.travel.TravelModes t = c.travel;
        for (com.ryclient.pathfinding.travel.TravelModes.Module m : com.ryclient.pathfinding.travel.TravelModes.Module.values()) {
            boolean[] on = t.get(m);
            y = s.checkRow(g, "rTravel" + m.name(), m.label,
                m.ordinal() == 0 ? "Trips over 40 blocks fly or etherwarp if allowed. Walk off: long trips use abilities when they can." : "",
                y, com.ryclient.pathfinding.travel.TravelModes.NAMES, on, i -> on[i] = !on[i]);
        }
        return y;
    }

    static int rotEther(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = s.toggleRow(
            var1,
            "rEthOn",
            UiText.title("rEthOn"),
            UiText.desc("rEthOn"),
            var2,
            var4.etherTravel,
            () -> var4.etherTravel = !var4.etherTravel
        );
        var2 = s.toggleRow(
            var1,
            "rEthDyn",
            UiText.title("rEthDyn"),
            UiText.desc("rEthDyn"),
            var2,
            var4.dynamicTravel,
            () -> var4.dynamicTravel = !var4.dynamicTravel
        );
        if (var4.dynamicTravel && !var4.etherTravel) {
            var2 = s.slider(
                var1,
                "rEthDynMin",
                UiText.title("rEthDynMin"),
                UiText.desc("rEthDynMin"),
                var2,
                () -> var4.dynamicMin,
                var1x -> var4.dynamicMin = (int)var1x,
                6.0,
                40.0,
                1.0,
                SkillsScreen.BLOCKS_U
            );
        }

        var2 = s.keyRow(
            var1,
            "rEthKey",
            UiText.title("rEthKey"),
            UiText.desc("rEthKey"),
            var2,
            var4.warpKey,
            var1x -> {
                var4.warpKey = var1x;
                SkillsScreen.save();
            }
        );
        var2 = s.slider(
            var1,
            "rEthWait",
            UiText.title("rEthWait"),
            UiText.desc("rEthWait"),
            var2,
            () -> var4.sneakTicks * 50,
            var1x -> var4.sneakTicks = (int)Math.round(var1x / 50.0),
            50.0,
            1000.0,
            50.0,
            SkillsScreen.MILLIS
        );
        var2 = s.toggleRow(
            var1,
            "rEthSwap",
            UiText.title("rEthSwap"),
            UiText.desc("rEthSwap"),
            var2,
            var4.lobbySwap,
            () -> var4.lobbySwap = !var4.lobbySwap
        );
        int var5 = s.labelCard(var1, "Commands", "/h warp (what you look at)   /h warp <x> <y> <z>   /h warp stop", var2, 10);
        var2 += var5 + 4;
        return s.slider(
            var1,
            "rEthR",
            UiText.title("rEthR"),
            UiText.desc("rEthR"),
            var2,
            () -> var3.hunt.etherRange,
            var1x -> var3.hunt.etherRange = (int)var1x,
            57.0,
            61.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
    }

    static long turn90(double var0, double var2) {
        double var4 = (70.0 + Math.max(75.0, var0) * (Math.log(23.5) / Math.log(2.0))) / Math.max(0.1, var2);
        double var6 = Math.max(60, ModConfig.get().rotation.maxSpeed) * Math.max(0.1, var2);
        return Math.round(Math.max(var4, Math.min(2500.0, 198.00000000000003 / var6 * 1000.0)));
    }

    static int rotSpeed(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        ModConfig.Profile var5 = Rotator.learned();
        double var6 = var5 != null ? var5.b : 115.0;
        String var8 = !var4.learn
            ? "Self-learning is off, so the base is the default pace"
            : (
                var5 == null
                    ? "Still learning you (" + n(Rotator.profile(false)) + "/8 flicks), so the base is the default pace for now"
                    : "Base learned from " + Rotator.profileName() + "'s own mouse"
            );
        int var9 = s.labelCard(var1, "Base pace", var8 + ": a 90° turn takes about " + turn90(var6, 1.0) + " ms.", var2, 90);
        var2 += var9 + 4;
        var2 = s.slider(
            var1,
            "rSpeed",
            "Rotation multiplier",
            "For everything except fishing, etherwarp and AOTV (those have their own). Multiplies the base pace. 1.00× = exactly the base, 2.00× = twice as fast, 0.50× = half. Now: 90° in about "
                + turn90(var6, var4.speed / 100.0)
                + " ms.",
            var2,
            () -> var4.speed,
            var1x -> var4.speed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        var2 = s.slider(
            var1,
            "rEtherSpeed",
            "Etherwarp rotation multiplier",
            "How fast it turns to aim an etherwarp (sneak + right-click), on its own, not the one above. Now: 90° in about "
                + turn90(var6, var4.etherSpeed / 100.0)
                + " ms.",
            var2,
            () -> var4.etherSpeed,
            var1x -> var4.etherSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        var2 = s.slider(
            var1,
            "rAotvSpeed",
            "AOTV rotation multiplier",
            "How fast it turns to aim an AOTV teleport (plain right-click, ground and air pathfinding), separate from etherwarp. Now: 90° in about "
                + turn90(var6, var4.aotvSpeed / 100.0)
                + " ms.",
            var2,
            () -> var4.aotvSpeed,
            var1x -> var4.aotvSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        var2 = s.slider(
            var1,
            "rAotvCps",
            "AOTV clicks per second",
            "How fast the AOTV pathfinder right-clicks. In the air it keeps clicking at this rate like spamming right-click; on the ground it's the fastest it will go.",
            var2,
            () -> var4.aotvCps,
            var1x -> var4.aotvCps = var1x,
            1.0,
            30.0,
            0.5,
            SkillScreenBase.CPS
        );
        var2 = s.slider(
            var1,
            "rAirMin",
            "Fly only past",
            "/h goto only uses the AOTV flying pathfinder when the target is at least this far away. Closer than that it walks, AOTVs or etherwarps on the ground.",
            var2,
            () -> var4.airMinBlocks,
            var1x -> var4.airMinBlocks = (int)Math.round(var1x),
            10.0,
            100.0,
            5.0,
            SkillScreenBase.BLOCKS_U
        );
        var2 = s.slider(
            var1,
            "rAotvCpsRandom",
            "AOTV click randomness",
            "How much each gap between clicks can vary, so it isn't a perfectly even rhythm. 0% = exact, 20% = each gap up to a fifth shorter or longer.",
            var2,
            () -> var4.aotvCpsRandom,
            var1x -> var4.aotvCpsRandom = (int)Math.round(var1x),
            0.0,
            50.0,
            5.0,
            SkillScreenBase.PCT
        );
        var2 = s.slider(
            var1,
            "rBase",
            "Default turn speed",
            "How long a 90° turn takes when self-learning is off (or hasn't learned you yet). Self-learning, once it has, uses your own speed instead.",
            var2,
            () -> var4.baseTurnMs,
            var1x -> var4.baseTurnMs = (int)var1x,
            150.0,
            1500.0,
            10.0,
            new SkillsScreen.Unit(1.0, " ms", 0)
        );
        var2 = s.slider(
            var1,
            "rSmooth",
            "Smoothness",
            "Evens out the camera's speed from frame to frame, so a new target mid-turn doesn't make it stop and jerk off again. 0% = off.",
            var2,
            () -> var4.smooth,
            var1x -> var4.smooth = (int)var1x,
            0.0,
            100.0,
            5.0,
            SkillsScreen.PCT
        );
        return s.slider(
            var1,
            "rMax",
            UiText.title("rMax"),
            UiText.desc("rMax"),
            var2,
            () -> var4.maxSpeed,
            var1x -> var4.maxSpeed = (int)var1x,
            120.0,
            2500.0,
            10.0,
            SkillsScreen.WHOLE
        );
    }

    static int n(ModConfig.Profile var0) {
        return var0 == null ? 0 : var0.samples;
    }

    static int rotFeel(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = s.dropdown(
            var1,
            "rShape",
            UiText.title("rShape"),
            UiText.desc("rShape"),
            var2,
            Rotator.SHAPES,
            Math.clamp(var4.curveShape, 0, 2),
            var1x -> var4.curveShape = var1x
        );
        var2 = s.slider(
            var1,
            "rCurve",
            UiText.title("rCurve"),
            UiText.desc("rCurve"),
            var2,
            () -> var4.curve,
            var1x -> var4.curve = (int)var1x,
            0.0,
            300.0,
            10.0,
            SkillsScreen.PCT
        );
        var2 = s.slider(
            var1,
            "rHuman",
            "Humanize intensity",
            "How human the turning looks in every module: curves and overshoot scale with this. 0% turns straight and clean.",
            var2,
            () -> var4.humanity,
            var1x -> var4.humanity = (int)var1x,
            0.0,
            200.0,
            10.0,
            SkillsScreen.PCT
        );
        var2 = s.slider(
            var1,
            "rOver",
            "Overshoot",
            var4.learn
                ? "Not used while self-learning knows you: it overshoots as often as you do."
                : "Chance a long turn goes a little too far and corrects back.",
            var2,
            () -> var4.overshootChance,
            var1x -> var4.overshootChance = (int)var1x,
            0.0,
            100.0,
            5.0,
            SkillsScreen.PCT
        );
        var2 = s.slider(
            var1,
            "rSmooth",
            UiText.title("rSmooth"),
            UiText.desc("rSmooth"),
            var2,
            () -> var4.smoothing,
            var1x -> var4.smoothing = (int)var1x,
            0.0,
            300.0,
            10.0,
            SkillsScreen.PCT
        );
        return s.toggleRow(
            var1,
            "rReact",
            UiText.title("rReact"),
            UiText.desc("rReact"),
            var2,
            var4.reaction,
            () -> var4.reaction = !var4.reaction
        );
    }

    static int rotLearn(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = s.toggleRow(
            var1,
            "rLearn",
            UiText.title("rLearn"),
            UiText.desc("rLearn"),
            var2,
            var4.learn,
            () -> var4.learn = !var4.learn
        );
        if (!var4.learn) {
            return var2;
        } else {
            ModConfig.Profile var5 = Rotator.profile(false);
            String var6 = Rotator.profileName();
            int var7 = n(var5);
            String var8;
            if (var7 < 8) {
                var8 = "Learning " + var6 + ": " + var7 + "/8 flicks so far. Just play and look around; until then it uses the default base.";
            } else {
                String var9 = var5.peakAt < 0.4 ? "snappy" : (var5.peakAt > 0.52 ? "smooth" : "in between");
                var8 = var6
                    + " ("
                    + var7
                    + " flicks): 90° in about "
                    + turn90(var5.b, 1.0)
                    + " ms, "
                    + var9
                    + ", overshoots "
                    + Math.round(var5.overshootRate * 100.0)
                    + "% of the time by ~"
                    + Math.round(var5.overshootSize * 100.0)
                    + "%, "
                    + (var5.curve < 0.04 ? "fairly straight" : (var5.curve < 0.09 ? "slightly curved" : "curved"))
                    + " turns.";
            }

            int var11 = s.labelCard(var1, "What it learned", var8, var2, 90);
            s.ui.button(var1, s.font(), "rReset", "Forget", s.cx + s.cw - 80, var2 + (var11 - 16) / 2, 70, 16, s.pmx, s.pmy, false, () -> {
                var4.profiles.remove(var6);
                var4.samples = 0;
                SkillsScreen.save();
            });
            return var2 + var11 + 4;
        }
    }

    static int rotWalk(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Rotation var4 = var3.rotation;
        var2 = s.toggleRow(
            var1,
            "wSprint",
            UiText.title("wSprint"),
            UiText.desc("wSprint"),
            var2,
            var4.walkSprint,
            () -> var4.walkSprint = !var4.walkSprint
        );
        var2 = s.toggleRow(
            var1,
            "wJump",
            UiText.title("wJump"),
            UiText.desc("wJump"),
            var2,
            var4.sprintJump,
            () -> var4.sprintJump = !var4.sprintJump
        );
        var2 = s.toggleRow(
            var1,
            "wAotv",
            UiText.title("wAotv"),
            UiText.desc("wAotv"),
            var2,
            var4.walkAotv,
            () -> var4.walkAotv = !var4.walkAotv
        );
        var2 = s.slider(
            var1,
            "wFall",
            UiText.title("wFall"),
            UiText.desc("wFall"),
            var2,
            () -> var4.fallHeight,
            var1x -> var4.fallHeight = (int)var1x,
            3.0,
            20.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
        return s.toggleRow(
            var1,
            "wFree",
            UiText.title("wFree"),
            UiText.desc("wFree"),
            var2,
            var4.lookAround,
            () -> var4.lookAround = !var4.lookAround
        );
    }
}
