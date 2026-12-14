package com.ryclient.gui.skills;

import com.ryclient.combat.Fighter;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.GuiUtil;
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

/** Combat tab sections. */
public final class CombatPage {
    private CombatPage() {
    }

    static int combatBody(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        ModConfig.Combat var4 = var3.combat;
        var2 = s.toggleRow(
            var1, "autoKill", UiText.title("autoKill"), UiText.desc("autoKill"), var2, var4.enabled, () -> var4.enabled = !var4.enabled
        );

        var2 = s.dropdown(var1, "killMode", "Killing mode", switch (var4.killMode) {
            case 0 -> "Turns to the mob (using Rotations), then uses the weapon's ability.";
            case 1 -> "Uses the ability without aiming (Hyperion / wither impact hits all around you).";
            default -> "Walks up to the mob (pathfinding), looks at it and hits it, then walks back to your spot.";
        }, var2, SkillsScreen.KILL_MODES, var4.killMode, var1x -> var4.killMode = var1x);
        boolean var5 = var4.killMode == 2;
        var2 = s.sub(var1, "Behavior", var2);
        var2 = s.toggleRow(
            var1,
            "interrupt",
            UiText.title("interrupt"),
            UiText.desc("interrupt"),
            var2,
            var4.sweepWhileWaiting,
            () -> var4.sweepWhileWaiting = !var4.sweepWhileWaiting
        );
        var2 = s.slider(
            var1,
            "radius",
            var5 ? "Chase range" : "Radius",
            var5 ? "How far from you a mob can be and still get chased." : "Do not set s larger than your weapon's reach.",
            var2,
            () -> var4.radius,
            var1x -> var4.radius = var1x,
            1.0,
            16.0,
            0.5,
            SkillsScreen.BL
        );
        if (var5) {
            var2 = s.slider(
                var1,
                "reach",
                UiText.title("reach"),
                UiText.desc("reach"),
                var2,
                () -> var4.meleeReach,
                var1x -> var4.meleeReach = var1x,
                1.5,
                3.0,
                0.1,
                SkillsScreen.BL
            );
        }

        var2 = s.slider(
            var1,
            "cps",
            var5 ? "CPS" : "Uses per second",
            "Clicks per second. Every gap between clicks is randomised a little, like a real finger.",
            var2,
            () -> var4.cps,
            var1x -> var4.cps = var1x,
            0.5,
            20.0,
            0.5,
            SkillsScreen.CPS
        );
        if (!var5) {
            var2 = s.slider(
                var1,
                "maxUses",
                UiText.title("maxUses"),
                UiText.desc("maxUses"),
                var2,
                () -> var4.maxActivations,
                var1x -> var4.maxActivations = (int)var1x,
                1.0,
                30.0,
                1.0,
                SkillsScreen.WHOLE
            );
        }

        var2 = s.slider(
            var1,
            "clear",
            UiText.title("clear"),
            UiText.desc("clear"),
            var2,
            () -> var4.clearConfirmTicks,
            var1x -> var4.clearConfirmTicks = (int)var1x,
            1.0,
            60.0,
            1.0,
            SkillsScreen.MS
        );
        var2 = s.toggleRow(
            var1,
            "own",
            UiText.title("own"),
            UiText.desc("own"),
            var2,
            var4.onlyOwnCatches,
            () -> var4.onlyOwnCatches = !var4.onlyOwnCatches
        );
        var2 = s.sub(var1, "Weapon", var2);
        var2 = s.slider(
            var1,
            "weaponSlot",
            UiText.title("weaponSlot"),
            UiText.desc("weaponSlot"),
            var2,
            () -> var3.weapon.slot,
            var1x -> var3.weapon.slot = (int)var1x,
            1.0,
            9.0,
            1.0,
            SkillsScreen.WHOLE
        );
        return s.textRow(
            var1,
            "weaponName",
            UiText.title("weaponName"),
            UiText.desc("weaponName"),
            var2,
            var3.weapon.nameContains,
            "Use slot",
            64,
            var1x -> var3.weapon.nameContains = var1x
        );
    }

    static int fightOverview(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Fighting var5 = var3.fight;
        boolean var6 = Fighter.running();
        Ui.card(var1, s.cx, var2, s.cw, 44);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, FishingPage.stateColor(s));
        var1.text(s.font(), s.font().plainSubstrByWidth(var6 ? Fighter.status() : "Off", s.cw - 140), s.cx + 23, var2 + 9, FishingPage.stateColor(s), false);
        var1.text(s.font(), "This run: " + Fighter.kills() + " killed", s.cx + 23, var2 + 23, -6382936, false);
        s.ui.button(var1, s.font(), "kGo", var6 ? "Stop" : "Start", s.cx + s.cw - 106, var2 + 13, 96, 18, s.pmx, s.pmy, !var6, () -> {
            if (Fighter.running()) {
                Fighter.stop(var4, "Stopped.");
            } else {
                Fighter.start(var4);
                s.onClose();
            }
        });
        var2 += 48;
        return s.keyRow(var1, "kKey", UiText.title("kKey"), UiText.desc("kKey"), var2, var5.key, var1x -> {
            var5.key = var1x;
            SkillsScreen.save();
        }) - 4;
    }

    static int fightWhich(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Fighting var3) {
        var2 = s.toggleRow(
            var1,
            "kHostile",
            UiText.title("kHostile"),
            UiText.desc("kHostile"),
            var2,
            var3.hostileOnly,
            () -> var3.hostileOnly = !var3.hostileOnly
        );
        var2 = s.toggleRow(
            var1,
            "kPlayers",
            UiText.title("kPlayers"),
            UiText.desc("kPlayers"),
            var2,
            var3.players,
            () -> var3.players = !var3.players
        );
        var2 = s.textRow(
            var1,
            "kNames",
            UiText.title("kNames"),
            UiText.desc("kNames"),
            var2,
            var3.names,
            "any",
            120,
            var1x -> var3.names = var1x.trim()
        );
        var2 = s.textRow(
            var1,
            "kIgnore",
            UiText.title("kIgnore"),
            UiText.desc("kIgnore"),
            var2,
            var3.ignore,
            "none",
            120,
            var1x -> var3.ignore = var1x.trim()
        );
        List var4 = Fighter.around(Minecraft.getInstance());
        int var5 = s.labelCard(var1, "It would fight now", var4.isEmpty() ? "Nothing around you that fits." : String.join(", ", var4), var2, 10);
        return var2 + var5 + 4;
    }

    static int fightHow(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Fighting var3) {
        var2 = s.dropdown(
            var1, "kMode", UiText.title("kMode"), UiText.desc("kMode"), var2,
            new String[]{"Melee (left click)", "Ability: look at mob", "AOE ability: look down"}, var3.mode, i -> var3.mode = i
        );
        if (var3.mode != 0) {
            var2 = s.slider(
                var1, "kAbRange", UiText.title("kAbRange"), UiText.desc("kAbRange"), var2,
                () -> var3.abilityRange, v -> var3.abilityRange = v, 2.0, 30.0, 0.5, SkillsScreen.BL1
            );
            var2 = s.slider(
                var1, "kAbGap", UiText.title("kAbGap"), UiText.desc("kAbGap"), var2,
                () -> var3.abilityGapMs, v -> var3.abilityGapMs = (int) v, 50.0, 3000.0, 50.0, SkillsScreen.WHOLE
            );
        }
        var2 = s.toggleRow(
            var1, "kWalk", UiText.title("kWalk"), UiText.desc("kWalk"), var2, var3.walk, () -> var3.walk = !var3.walk
        );
        var2 = s.slider(
            var1,
            "kRange",
            UiText.title("kRange"),
            UiText.desc("kRange"),
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            4.0,
            96.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
        var2 = s.toggleRow(
            var1,
            "kUseLeash",
            UiText.title("kUseLeash"),
            UiText.desc("kUseLeash"),
            var2,
            var3.useLeash,
            () -> var3.useLeash = !var3.useLeash
        );
        if (var3.useLeash) {
            var2 = s.slider(
                var1,
                "kLeash",
                UiText.title("kLeash"),
                UiText.desc("kLeash"),
                var2,
                () -> var3.leash,
                var1x -> var3.leash = (int)var1x,
                4.0,
                250.0,
                2.0,
                SkillsScreen.BLOCKS_U
            );
        }
        var2 = s.slider(
            var1,
            "kSlot",
            UiText.title("kSlot"),
            UiText.desc("kSlot"),
            var2,
            () -> var3.weaponSlot,
            var1x -> var3.weaponSlot = (int)var1x,
            0.0,
            9.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.slider(
            var1, "kReach", UiText.title("kReach"), UiText.desc("kReach"), var2, () -> var3.reach, var1x -> var3.reach = var1x, 2.0, 4.5, 0.1, SkillsScreen.BL1
        );
        return s.slider(var1, "kCps", UiText.title("kCps"), UiText.desc("kCps"), var2, () -> var3.cps, var1x -> var3.cps = (int)var1x, 2.0, 15.0, 1.0, SkillsScreen.WHOLE);
    }
}
