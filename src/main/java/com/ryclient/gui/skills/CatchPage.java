package com.ryclient.gui.skills;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.hunting.Catcher;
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

/** Auto Catch tab sections. */
public final class CatchPage {
    private CatchPage() {
    }

    static int catchOverview(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Catching var5 = var3.katch;
        boolean var6 = Catcher.running();
        Ui.card(var1, s.cx, var2, s.cw, 44);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, FishingPage.stateColor(s));
        var1.text(s.font(), s.font().plainSubstrByWidth(var6 ? Catcher.status() : "Off", s.cw - 140), s.cx + 23, var2 + 9, FishingPage.stateColor(s), false);
        var1.text(s.font(), "This run: " + Catcher.caught() + " caught", s.cx + 23, var2 + 23, -6382936, false);
        s.ui.button(var1, s.font(), "cGo", var6 ? "Stop" : "Start", s.cx + s.cw - 106, var2 + 13, 96, 18, s.pmx, s.pmy, !var6, () -> {
            if (Catcher.running()) {
                Catcher.stop(var4, "Stopped.");
            } else {
                Catcher.start(var4);
                s.onClose();
            }
        });
        var2 += 48;
        return s.keyRow(var1, "cKey", UiText.title("cKey"), UiText.desc("cKey"), var2, var5.key, var1x -> {
            var5.key = var1x;
            SkillsScreen.save();
        }) - 4;
    }

    static int catchMobs(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        int var4 = s.labelCard(
            var1,
            "Your list",
            "A mob counts when the name over its head contains the name here. Kill: hits it until it dies. Lasso: right-click to hook it, right-click again when REEL shows.",
            var2,
            10
        );
        var2 += var4 + 4;

        for (int var5 = 0; var5 < var3.targets.size(); var5++) {
            ModConfig.CatchTarget var6 = var3.targets.get(var5);
            byte var7 = 26;
            Ui.card(var1, s.cx, var2, s.cw, var7);
            var1.text(s.font(), s.font().plainSubstrByWidth(var6.name, s.cw - 200), s.cx + 10, var2 + 9, var6.on ? -724230 : -6382936, false);
            int var8 = var5;
            s.ui
                .button(
                    var1, s.font(), "cM" + var5, Catcher.METHODS[var6.method], s.cx + s.cw - 150, var2 + 5, 60, 16, s.pmx, s.pmy, false, () -> {
                        var6.method = (var6.method + 1) % Catcher.METHODS.length;
                        SkillsScreen.save();
                    }
                );
            s.ui.toggle(var1, "cOn" + var5, s.cx + s.cw - 80, var2 + 7, var6.on, () -> {
                var6.on = !var6.on;
                SkillsScreen.save();
            });
            s.ui.button(var1, s.font(), "cDel" + var5, "✕", s.cx + s.cw - 30, var2 + 5, 20, 16, s.pmx, s.pmy, false, () -> {
                var3.targets.remove(var8);
                SkillsScreen.save();
            });
            var2 += var7 + 3;
        }

        var2 = s.textRow(var1, "cAdd", UiText.title("cAdd"), UiText.desc("cAdd"), var2 + 1, "", "name", 32, var1x -> {
            String var2x = var1x.trim();
            if (!var2x.isEmpty()) {
                var3.targets.add(new ModConfig.CatchTarget(var2x, 0));
            }
        });
        List var12 = Catcher.nearby(Minecraft.getInstance());
        var2 = s.sub(var1, "Around you now", var2);
        if (var12.isEmpty()) {
            int var14 = s.labelCard(
                var1, "No named mobs nearby", "Go where they are and open s again: the ones around you show up here to add with one click.", var2, 10
            );
            return var2 + var14 + 4;
        } else {
            for (int var13 = 0; var13 < var12.size(); var13++) {
                String var15 = (String)var12.get(var13);
                boolean var16 = var3.targets.stream().anyMatch(var1x -> var15.toLowerCase(Locale.ROOT).contains(var1x.name.toLowerCase(Locale.ROOT)));
                Ui.card(var1, s.cx, var2, s.cw, 22);
                var1.text(s.font(), s.font().plainSubstrByWidth(var15, s.cw - 90), s.cx + 10, var2 + 7, var16 ? -6382936 : -724230, false);
                if (!var16) {
                    s.ui.button(var1, s.font(), "cNear" + var13, "+ Add", s.cx + s.cw - 60, var2 + 3, 50, 16, s.pmx, s.pmy, false, () -> {
                        var3.targets.add(new ModConfig.CatchTarget(var15, 0));
                        SkillsScreen.save();
                    });
                } else {
                    var1.text(s.font(), "on the list", s.cx + s.cw - 10 - s.font().width("on the list"), var2 + 7, -6382936, false);
                }

                var2 += 25;
            }

            return var2;
        }
    }

    static int catchHow(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        var2 = s.slider(
            var1,
            "cRange",
            UiText.title("cRange"),
            UiText.desc("cRange"),
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            8.0,
            64.0,
            2.0,
            SkillsScreen.BLOCKS_U
        );
        var2 = s.slider(
            var1,
            "cSlot",
            UiText.title("cSlot"),
            UiText.desc("cSlot"),
            var2,
            () -> var3.weaponSlot,
            var1x -> var3.weaponSlot = (int)var1x,
            0.0,
            9.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.slider(
            var1, "cReach", UiText.title("cReach"), UiText.desc("cReach"), var2, () -> var3.reach, var1x -> var3.reach = var1x, 2.0, 4.5, 0.1, SkillsScreen.BL1
        );
        var2 = s.slider(var1, "cCps", UiText.title("cCps"), UiText.desc("cCps"), var2, () -> var3.cps, var1x -> var3.cps = (int)var1x, 2.0, 15.0, 1.0, SkillsScreen.WHOLE);
        var2 = s.slider(
            var1,
            "cLasso",
            UiText.title("cLasso"),
            UiText.desc("cLasso"),
            var2,
            () -> var3.lassoRange,
            var1x -> var3.lassoRange = var1x,
            3.0,
            16.0,
            0.5,
            SkillsScreen.BL1
        );
        return s.slider(
            var1,
            "cReel",
            UiText.title("cReel"),
            UiText.desc("cReel"),
            var2,
            () -> var3.reelWait,
            var1x -> var3.reelWait = (int)var1x,
            3.0,
            20.0,
            1.0,
            SkillsScreen.SECS
        );
    }

    static int catchHelp(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Catching var3) {
        return s.toggleRow(
            var1,
            "cAutoReel",
            UiText.title("cAutoReel"),
            UiText.desc("cAutoReel"),
            var2,
            var3.autoReel,
            () -> var3.autoReel = !var3.autoReel
        );
    }
}
