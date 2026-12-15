package com.ryclient.gui.skills;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager;
import com.ryclient.foraging.ForagerRender;
import com.ryclient.foraging.ForagerRoute;
import com.ryclient.foraging.TreeWhitelist;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.pathfinding.RouteLoader;
import com.ryclient.pathfinding.Routes;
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

/** Foraging tab sections. */
public final class ForagingPage {
    private ForagingPage() {
    }

    static int forageOverview(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        boolean var5 = Forager.running();
        Ui.card(var1, s.cx, var2, s.cw, 44);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, FishingPage.stateColor(s));
        var1.text(s.font(), s.font().plainSubstrByWidth(Forager.status(), s.cw - 140), s.cx + 23, var2 + 9, FishingPage.stateColor(s), false);
        var1.text(
            s.font(),
            s.font().plainSubstrByWidth("This run: " + Forager.logsCut() + " logs, " + Forager.treesDone() + " trees", s.cw - 140),
            s.cx + 23,
            var2 + 23,
            -6382936,
            false
        );
        s.ui.button(var1, s.font(), "foGo", var5 ? "Stop" : "Start", s.cx + s.cw - 106, var2 + 13, 96, 18, s.pmx, s.pmy, !var5, () -> {
            if (Forager.running()) {
                Forager.stop(var4, "Stopped.");
            } else {
                Forager.start(var4);
                s.onClose();
            }
        });
        var2 += 48;
        return s.keyRow(var1, "foKey", UiText.title("foKey"), UiText.desc("foKey"), var2, var3.forageKey, var1x -> {
            var3.forageKey = var1x;
            SkillsScreen.save();
        }) - 4;
    }

    static int forageRoute(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        Minecraft var4 = Minecraft.getInstance();
        ArrayList<String> var5 = new ArrayList<>(var3.routes.keySet());
        ArrayList<String> var6 = new ArrayList<>(var5);
        var6.add(0, "None");
        var2 = s.dropdown(
            var1,
            "foRouteSel",
            "Custom route",
            var3.route.isEmpty()
                ? "None: chops whatever trees are nearby. Pick a saved route to load it."
                : "Start runs s route in a loop. Its waypoints are drawn in the world.",
            var2,
            var6.toArray(new String[0]),
            var5.indexOf(var3.route) + 1,
            var3xx -> {
                Routes.FORAGING.halt(var4);
                var3.route = var3xx == 0 ? "" : var5.get(var3xx - 1);
                if (var3xx > 0) {
                    var3.showRoute = true;
                }
            }
        );
        ModConfig.Route var7 = Routes.FORAGING.current();
        if (var7 != null) {
            int var8 = s.labelCard(
                var1,
                var3.route + ": " + var7.steps.size() + " step" + (var7.steps.size() == 1 ? "" : "s"),
                "Runs the steps in order and loops. Warps need an Aspect of the Void in your hotbar.",
                var2,
                150
            );
            int var9 = var2 + (var8 - 16) / 2;
            s.ui
                .button(var1, s.font(), "foRtShow", var3.showRoute ? "Hide" : "Show", s.cx + s.cw - 70, var9, 60, 16, s.pmx, s.pmy, false, () -> {
                    var3.showRoute = !var3.showRoute;
                    SkillsScreen.save();
                });
            s.ui
                .button(
                    var1,
                    s.font(),
                    "foRtDel",
                    "Delete",
                    s.cx + s.cw - 136,
                    var9,
                    60,
                    16,
                    s.pmx,
                    s.pmy,
                    false,
                    () -> RouteLoader.delete(var4, Routes.FORAGING, var3.route)
                );
            var2 = MiningListsPage.routeSteps(s, var1, var2 + var8 + 4, "foRtX", Routes.FORAGING, var7, ForagerRoute.routeIndex());
        }

        var2 = s.textRow(
            var1, "foRtNew", UiText.title("foRtNew"), UiText.desc("foRtNew"), var2, "", "name", 24, var1x -> {
                String var2x = var1x.trim().replaceAll("\\s+", "_");
                if (!var2x.isEmpty()) {
                    RouteLoader.create(var4, Routes.FORAGING, var2x);
                }
            }
        );
        var2 = s.toggleRow(
            var1,
            "foRtEdit",
            UiText.title("foRtEdit"),
            UiText.desc("foRtEdit"),
            var2,
            var3.routeEdit,
            () -> var3.routeEdit = !var3.routeEdit
        );
        var2 = s.toggleRow(
            var1,
            "foRtIgn",
            UiText.title("foRtIgn"),
            UiText.desc("foRtIgn"),
            var2,
            var3.ignoreRoute,
            () -> var3.ignoreRoute = !var3.ignoreRoute
        );
        var2 = s.slider(
            var1,
            "foRtRange",
            UiText.title("foRtRange"),
            UiText.desc("foRtRange"),
            var2,
            () -> var3.routeRange,
            var1x -> var3.routeRange = (int)var1x,
            4.0,
            32.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
        int var15 = s.labelCard(
            var1,
            "Commands",
            "/h foraging add walk | warp   /h foraging route new | load | unload | delete <name>   /h foraging route start | stop | list | remove [n|last] | clear | show | hide",
            var2,
            10
        );
        return var2 + var15 + 4;
    }

    static int forageLists(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = s.dropdown(
            var1,
            "foLists",
            UiText.title("foLists"),
            UiText.desc("foLists"),
            var2,
            Forager.TREE_MODES,
            var3.treeMode,
            var1x -> var3.treeMode = var1x
        );
        var2 = s.toggleRow(
            var1,
            "foOutl",
            UiText.title("foOutl"),
            UiText.desc("foOutl"),
            var2,
            var3.treeOutline,
            () -> var3.treeOutline = !var3.treeOutline
        );

        for (int var4 = 0; var4 < var3.treeMarks.size(); var4++) {
            ModConfig.TreeMark var5 = var3.treeMarks.get(var4);
            Ui.card(var1, s.cx, var2, s.cw, 18);
            var1.text(s.font(), "Tree " + (var4 + 1) + ", " + TreeWhitelist.away(Minecraft.getInstance(), var5), s.cx + 8, var2 + 5, ForagerRender.treeColor(), false);
            s.ui.button(var1, s.font(), "foMkX" + var4, "✕", s.cx + s.cw - 26, var2 + 1, 20, 16, s.pmx, s.pmy, false, () -> {
                var3.treeMarks.remove(var5);
                SkillsScreen.save();
            });
            var2 += 20;
        }

        int var8 = s.labelCard(
            var1,
            "Select a tree",
            "Look at any part of it in game, leaves count too, and use /h foraging add tree. Unselect it with /h foraging tree remove.",
            var2,
            10
        );
        return var2 + var8 + 4;
    }

    static int forageTrees(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        Minecraft var4 = Minecraft.getInstance();
        var2 = s.dropdown(var1, "foTrees", UiText.title("foTrees"), UiText.desc("foTrees"), var2, Forager.TREES, var3.trees, var2x -> {
            Forager.stop(var4, "Trees changed.");
            var3.trees = var2x;
        });
        if (var3.trees == 3) {
            var2 = MiningListsPage.blockList(s, var1, var2, var3.blocks, "Your own list", "Search and click to add the logs to chop.");
        }

        if (var3.trees == 4) {
            var2 = s.sub(var1, "Trees to chop", var2);

            for (String var6 : Forager.KINDS.keySet()) {
                boolean var7 = var3.kinds.contains(var6);
                var2 = s.toggleRow(var1, "foKind" + var6, var6, String.join(", ", Forager.KINDS.get(var6)).replace("minecraft:", ""), var2, var7, () -> {
                    if (!var3.kinds.remove(var6)) {
                        var3.kinds.add(var6);
                    }

                    Forager.stop(var4, "Trees changed.");
                });
            }
        }

        var2 = s.slider(
            var1,
            "foOpen",
            UiText.title("foOpen"),
            UiText.desc("foOpen"),
            var2,
            () -> var3.preferOpen,
            var1x -> var3.preferOpen = (int)var1x,
            0.0,
            200.0,
            10.0,
            SkillsScreen.PCT
        );
        var2 = s.toggleRow(
            var1,
            "foRegrow",
            "Skip trees that are growing back",
            "When a tree is regenerating, go chop a different one instead of waiting next to it. Off: wait for it to grow back.",
            var2,
            var3.leaveRegrowing,
            () -> var3.leaveRegrowing = !var3.leaveRegrowing
        );
        var2 = s.toggleRow(
            var1,
            "foHuman",
            "Humanized turning",
            "Turn like the other modules (curves, wobble, overshoot; see Humanize intensity on the Rotations page). Off: the old plain, even turning.",
            var2,
            var3.humanTurn,
            () -> var3.humanTurn = !var3.humanTurn
        );
        var2 = s.checkRow(
            var1,
            "foBranch",
            UiText.title("foBranch"),
            "Which tree sizes to warp up onto the branches of (by height, see Tree sizes).",
            var2,
            new String[]{"Small", "Medium", "Large"},
            var3.branchSizes,
            i -> var3.branchSizes[i] = !var3.branchSizes[i]
        );
        var2 = s.dropdown(
            var1,
            "foOrder",
            UiText.title("foOrder"),
            UiText.desc("foOrder"),
            var2,
            Forager.ORDERS,
            var3.order,
            var1x -> var3.order = var1x
        );
        var2 = s.toggleRow(
            var1,
            "foEasy",
            UiText.title("foEasy"),
            UiText.desc("foEasy"),
            var2,
            var3.easyWay,
            () -> var3.easyWay = !var3.easyWay
        );
        var2 = s.toggleRow(
            var1,
            "foGift",
            UiText.title("foGift"),
            UiText.desc("foGift"),
            var2,
            var3.untilGift,
            () -> var3.untilGift = !var3.untilGift
        );
        var2 = s.slider(
            var1,
            "foRange",
            UiText.title("foRange"),
            UiText.desc("foRange"),
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            8.0,
            96.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
        var2 = s.slider(
            var1,
            "foMin",
            UiText.title("foMin"),
            UiText.desc("foMin"),
            var2,
            () -> var3.minLogs,
            var1x -> var3.minLogs = (int)var1x,
            1.0,
            50.0,
            1.0,
            SkillsScreen.WHOLE
        );
        var2 = s.sub(var1, "Tree sizes", var2);
        int var25 = s.labelCard(
            var1,
            "Small, medium, large",
            "Only for Fig and Mangrove, by how many logs the tree has; other trees are chopped whatever their size (/h forage tree size tells you for the tree you look at). Honey trees (honeycomb or bee nests on them) are protected and never chopped, whatever you pick: cutting one only gets you fined.",
            var2,
            10
        );
        var2 += var25 + 4;
        var2 = s.toggleRow(var1, "foSzS", "Small trees", "Up to 150 logs, about 10 blocks tall.", var2, var3.chopSmall, () -> var3.chopSmall = !var3.chopSmall);
        var2 = s.toggleRow(
            var1,
            "foSzM",
            "Medium trees",
            "151 to 225 logs, about 15 blocks tall.",
            var2,
            var3.chopMedium,
            () -> var3.chopMedium = !var3.chopMedium
        );
        var2 = s.toggleRow(var1, "foSzL", "Large trees", "More than 225 logs, about 18 blocks tall and up.", var2, var3.chopLarge, () -> var3.chopLarge = !var3.chopLarge);
        var2 = s.slider(
            var1,
            "foHigh",
            "Height limit",
            var3.untilGift
                ? "Logs higher than s above the bottom come later. 0 = no limit."
                : "Leaves logs higher than s above the bottom of the tree. 0 = the whole tree.",
            var2,
            () -> var3.maxHeight,
            var1x -> var3.maxHeight = (int)var1x,
            0.0,
            40.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
        var2 = s.toggleRow(
            var1,
            "foReclick",
            UiText.title("foReclick"),
            UiText.desc("foReclick"),
            var2,
            var3.reclick,
            () -> var3.reclick = !var3.reclick
        );
        return s.slider(
            var1,
            "foGive",
            UiText.title("foGive"),
            UiText.desc("foGive"),
            var2,
            () -> var3.giveUpSec,
            var1x -> var3.giveUpSec = (int)var1x,
            3.0,
            60.0,
            1.0,
            SkillsScreen.SECS
        );
    }

    static int forageThrow(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = s.toggleRow(
            var1,
            "foThrow",
            UiText.title("foThrow"),
            UiText.desc("foThrow"),
            var2,
            var3.throwAxe,
            () -> var3.throwAxe = !var3.throwAxe
        );
        if (var3.throwAxe) {
            var2 = s.slider(
                var1,
                "foThrowL",
                UiText.title("foThrowL"),
                UiText.desc("foThrowL"),
                var2,
                () -> var3.throwLeft,
                var1x -> var3.throwLeft = (int)var1x,
                0.0,
                50.0,
                1.0,
                SkillsScreen.WHOLE
            );
        }

        var2 = s.slider(
            var1,
            "foTries",
            UiText.title("foTries"),
            UiText.desc("foTries"),
            var2,
            () -> var3.tries,
            var1x -> var3.tries = (int)var1x,
            1.0,
            20.0,
            1.0,
            SkillsScreen.WHOLE
        );
        if (!var3.throwAxe) {
            return var2;
        } else {
            var2 = s.toggleRow(
                var1,
                "foThrowF",
                UiText.title("foThrowF"),
                UiText.desc("foThrowF"),
                var2,
                var3.throwEarly,
                () -> var3.throwEarly = !var3.throwEarly
            );
            var2 = s.slider(
                var1,
                "foThrowT",
                UiText.title("foThrowT"),
                UiText.desc("foThrowT"),
                var2,
                () -> var3.throwTurnMs,
                var1x -> var3.throwTurnMs = (int)var1x,
                100.0,
                1500.0,
                50.0,
                SkillsScreen.MILLIS
            );
            var2 = s.slider(
                var1,
                "foThrowR",
                UiText.title("foThrowR"),
                UiText.desc("foThrowR"),
                var2,
                () -> var3.throwRange,
                var1x -> var3.throwRange = (int)var1x,
                5.0,
                30.0,
                1.0,
                SkillsScreen.BLOCKS_U
            );
            var2 = s.slider(
                var1,
                "foThrowC",
                UiText.title("foThrowC"),
                UiText.desc("foThrowC"),
                var2,
                () -> var3.throwCooldownMs,
                var1x -> var3.throwCooldownMs = (int)var1x,
                250.0,
                5000.0,
                50.0,
                SkillsScreen.MILLIS
            );
            return s.slider(
                var1,
                "foThrowN",
                UiText.title("foThrowN"),
                UiText.desc("foThrowN"),
                var2,
                () -> var3.throwTries,
                var1x -> var3.throwTries = (int)var1x,
                1.0,
                10.0,
                1.0,
                SkillsScreen.WHOLE
            );
        }
    }

    static int forageMove(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        var2 = s.dropdown(var1, "foNuke", "Nuker", "Breaks the blocks around you without turning your camera, like RDBT's nuker. No rotate: the server is told you look at each log (only blocks you can see, and the aim turns a limited amount per tick). Nuker: no aim at all, anything in reach, through walls too; easiest for anticheat to spot. While it's breaking, the macro doesn't walk, teleport or turn.", var2, com.ryclient.core.Nuker.MODES, var3.nuke, k -> {
            var3.nuke = k;
            SkillsScreen.save();
        });
        if (var3.nuke == 1) {
            var2 = s.slider(
                var1,
                "foNukeTurn",
                "Max turn per tick",
                "How far the fake server aim may turn in one tick. 0 = no limit (instant snaps). Higher = faster on blocks spread around you, but riskier: real players can't flick 150° every tick. Lower = safer and barely slower, since blocks next to each other are usually only 5-20° apart.",
                var2,
                () -> var3.nukeTurn,
                v -> var3.nukeTurn = (int) v,
                0.0,
                180.0,
                1.0,
                new SkillsScreen.Unit(1.0, "°", 0)
            );
        }
        if (var3.nuke != 0) {
            var2 = s.toggleRow(
                var1,
                "foNukeLook",
                "Look at slow blocks",
                "Turns your real camera (humanized) onto blocks that take more than one hit while the nuker breaks them, so it looks like you're mining by hand. Instamine blocks never turn the camera.",
                var2,
                var3.nukeLook,
                () -> {
                    var3.nukeLook = !var3.nukeLook;
                    SkillsScreen.save();
                }
            );
            var2 = s.toggleRow(
                var1,
                "foNukeMove",
                "Move while nuking",
                "Off: you stand still and it only breaks the logs around you. On: when no log is left in reach, the macro walks to the next tree as usual (with your real rotation), then stops and nukes again. It keeps walking while it breaks what it passes (it pauses only to look at a slow block).",
                var2,
                var3.nukeMove,
                () -> {
                    var3.nukeMove = !var3.nukeMove;
                    SkillsScreen.save();
                }
            );
        }
        var2 = s.toggleRow(
            var1,
            "foMove",
            UiText.title("foMove"),
            UiText.desc("foMove"),
            var2,
            var3.chopMoving,
            () -> var3.chopMoving = !var3.chopMoving
        );
        var2 = s.toggleRow(
            var1,
            "foJump",
            UiText.title("foJump"),
            UiText.desc("foJump"),
            var2,
            var3.jump,
            () -> var3.jump = !var3.jump
        );
        var2 = s.slider(
            var1,
            "foTurn",
            UiText.title("foTurn"),
            UiText.desc("foTurn"),
            var2,
            () -> var3.turnSpeed,
            var1x -> var3.turnSpeed = (int)var1x,
            20.0,
            300.0,
            5.0,
            SkillsScreen.TIMES
        );
        return s.toggleRow(
            var1, "foAxe", UiText.title("foAxe"), UiText.desc("foAxe"), var2, var3.autoAxe, () -> var3.autoAxe = !var3.autoAxe
        );
    }

    static int forageStop(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Foraging var3) {
        int var4 = s.labelCard(var1, "No trees left", "Looks around up to 48 blocks away, then stops if there are none.", var2, 10);
        var2 += var4 + 4;
        return s.slider(
            var1, "foTime", UiText.title("foTime"), UiText.desc("foTime"), var2, () -> var3.stopAfterMin, var1x -> var3.stopAfterMin = (int)var1x, 0.0, 600.0, 5.0, SkillsScreen.MINS
        );
    }
}
