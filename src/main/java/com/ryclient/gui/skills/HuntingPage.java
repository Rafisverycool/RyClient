package com.ryclient.gui.skills;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Ui;
import com.ryclient.gui.UiText;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.hunting.Hunter;
import com.ryclient.hunting.LushEsp;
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

/** Hunting tab sections. */
public final class HuntingPage {
    private HuntingPage() {
    }

    static int huntOverview(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig var3) {
        Minecraft var4 = Minecraft.getInstance();
        ModConfig.Hunting var5 = var3.hunt;
        boolean var6 = Hunter.running();
        Ui.card(var1, s.cx, var2, s.cw, 60);
        GuiUtil.roundedRect(var1, s.cx + 10, var2 + 10, 7, 7, 3, FishingPage.stateColor(s));
        var1.text(
            s.font(),
            s.font().plainSubstrByWidth(var6 ? Hunter.status() : "Off: " + Hunter.MODES[var5.mode] + " selected", s.cw - 140),
            s.cx + 23,
            var2 + 9,
            FishingPage.stateColor(s),
            false
        );
        String var7 = var5.mode == 0 ? Hunter.clicks() + " clicks, " + Hunter.shards() + " shards" : HuntWarps.forestWhisperStats();
        var1.text(s.font(), s.font().plainSubstrByWidth("This run: " + var7, s.cw - 30), s.cx + 23, var2 + 31, -6382936, false);
        s.ui.button(var1, s.font(), "hGo", var6 ? "Stop" : "Start", s.cx + s.cw - 106, var2 + 6, 96, 18, s.pmx, s.pmy, !var6, () -> {
            if (Hunter.running()) {
                Hunter.stop(var4, "Stopped.");
            } else {
                Hunter.start(var4);
                s.onClose();
            }
        });
        var1.text(s.font(), s.font().plainSubstrByWidth("Warps: " + HuntWarps.warpStats(), s.cw - 30), s.cx + 23, var2 + 45, -6382936, false);
        var2 += 64;
        var2 = s.dropdown(
            var1,
            "hMode",
            UiText.title("hMode"),
            UiText.desc("hMode"),
            var2,
            Hunter.MODES,
            var5.mode,
            var2x -> {
                Hunter.stop(var4, null);
                var5.mode = var2x;
            }
        );
        var2 = s.dropdown(
            var1,
            "hRewarp",
            UiText.title("hRewarp"),
            UiText.desc("hRewarp"),
            var2,
            Hunter.REWARP,
            var5.rewarp,
            var1x -> var5.rewarp = var1x
        );
        return s.keyRow(var1, "hKey", UiText.title("hKey"), UiText.desc("hKey"), var2, var5.key, var1x -> {
            var5.key = var1x;
            SkillsScreen.save();
        }) - 4;
    }

    static int huntMud(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = s.labelCard(
            var1,
            "How it works",
            "Finds the mudworm spots (the floating items at y 80 and up), closest first, etherwarps onto the block under one, looks straight down and left-clicks once. Counts shards from the Mudworm Shard messages.",
            var2,
            10
        );
        var2 += var4 + 4;
        var2 = s.slider(
            var1,
            "hMudR",
            UiText.title("hMudR"),
            UiText.desc("hMudR"),
            var2,
            () -> var3.range,
            var1x -> var3.range = (int)var1x,
            16.0,
            160.0,
            4.0,
            SkillsScreen.BLOCKS_U
        );
        return s.slider(
            var1,
            "hMudT",
            UiText.title("hMudT"),
            UiText.desc("hMudT"),
            var2,
            () -> var3.timeoutSec,
            var1x -> var3.timeoutSec = (int)var1x,
            2.0,
            20.0,
            1.0,
            SkillsScreen.SECS
        );
    }

    static int huntLilac(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = s.labelCard(
            var1,
            "How it works",
            "Finds the flowering azaleas around Galatea's Lushlilac area, breaks every one in reach with left click (looking at each), then etherwarps next to the closest one left. A bush it couldn't break is left for 5 s. Out of mana (below 100): rewarps.",
            var2,
            10
        );
        var2 += var4 + 4;
        return lushEsp(s, var1, var2, var3);
    }

    static int noRotateRow(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        return RotationsPage.credit(s, var1, "special thanks to ym3i <3", s.toggleRow(
            var1,
            "hNoRot",
            UiText.title("hNoRot"),
            UiText.desc("hNoRot"),
            var2,
            var3.noRotate,
            () -> var3.noRotate = !var3.noRotate
        ));
    }

    static int lushEsp(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        var2 = s.sub(var1, "ESP", var2);
        var2 = s.toggleRow(
            var1,
            "hEspOn",
            "Lushlilac ESP",
            "Draws a box around every flowering azalea in range" + (var3.espOn ? " (" + LushEsp.count() + " seen)." : "."),
            var2,
            var3.espOn,
            () -> var3.espOn = !var3.espOn
        );
        if (!var3.espOn) {
            return var2;
        } else {
            var2 = s.toggleRow(
                var1,
                "hEspHunt",
                UiText.title("hEspHunt"),
                UiText.desc("hEspHunt"),
                var2,
                var3.espOnlyHunting,
                () -> var3.espOnlyHunting = !var3.espOnlyHunting
            );
            var2 = s.toggleRow(
                var1,
                "hEspWalls",
                UiText.title("hEspWalls"),
                UiText.desc("hEspWalls"),
                var2,
                var3.espThroughWalls,
                () -> var3.espThroughWalls = !var3.espThroughWalls
            );
            var2 = s.toggleRow(
                var1,
                "hEspLabel",
                UiText.title("hEspLabel"),
                UiText.desc("hEspLabel"),
                var2,
                var3.espLabels,
                () -> var3.espLabels = !var3.espLabels
            );
            var2 = s.toggleRow(
                var1, "hEspTrace", UiText.title("hEspTrace"), UiText.desc("hEspTrace"), var2, var3.espTracers, () -> var3.espTracers = !var3.espTracers
            );
            int card = s.labelCard(var1, "Colour", "Fill, border, label and tracer colour.", var2, 154);

            for (int i = 0; i < SkillsScreen.SWATCHES.length; i++) {
                int x = s.cx + s.cw - 10 - (SkillsScreen.SWATCHES.length - i) * 18;
                int y = var2 + (card - 14) / 2;
                boolean picked = (var3.espColor & 16777215) == SkillsScreen.SWATCHES[i];
                GuiUtil.roundedRect(var1, x - 1, y - 1, 16, 16, 4, picked ? -1 : 822083583);
                GuiUtil.roundedRect(var1, x, y, 14, 14, 3, 0xFF000000 | SkillsScreen.SWATCHES[i]);
                int swatch = SkillsScreen.SWATCHES[i];
                s.ui.hit(x, y, 14, 14, () -> {
                    var3.espColor = swatch;
                    SkillsScreen.save();
                });
            }

            var2 += card + 4;
            var2 = s.textRow(
                var1, "hEspHex", UiText.title("hEspHex"), UiText.desc("hEspHex"), var2, String.format("%06X", var3.espColor & 16777215), "RRGGBB", 7, text -> {
                    try {
                        var3.espColor = Integer.parseInt(text.replace("#", "").trim(), 16) & 16777215;
                    } catch (NumberFormatException var31) {
                    }
                }
            );
            var2 = s.slider(
                var1,
                "hEspFill",
                UiText.title("hEspFill"),
                UiText.desc("hEspFill"),
                var2,
                () -> var3.espFill,
                v -> var3.espFill = (int)v,
                0.0,
                100.0,
                1.0,
                SkillsScreen.PCT
            );
            var2 = s.slider(
                var1,
                "hEspBorder",
                UiText.title("hEspBorder"),
                UiText.desc("hEspBorder"),
                var2,
                () -> var3.espBorder,
                v -> var3.espBorder = (int)v,
                0.0,
                100.0,
                1.0,
                SkillsScreen.PCT
            );
            var2 = s.slider(
                var1,
                "hEspWidth",
                UiText.title("hEspWidth"),
                UiText.desc("hEspWidth"),
                var2,
                () -> var3.espWidth,
                v -> var3.espWidth = (float)v,
                0.5,
                6.0,
                0.5,
                SkillsScreen.PX_1
            );
            return s.slider(
                var1,
                "hEspRange",
                UiText.title("hEspRange"),
                UiText.desc("hEspRange"),
                var2,
                () -> var3.espRange,
                v -> var3.espRange = (int)v,
                16.0,
                160.0,
                4.0,
                SkillsScreen.BLOCKS_U
            );
        }
    }

    static int huntRoute(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        Minecraft var4 = Minecraft.getInstance();
        var2 = s.toggleRow(
            var1,
            "hRtOn",
            UiText.title("hRtOn"),
            UiText.desc("hRtOn"),
            var2,
            var3.useRoute,
            () -> {
                Hunter.stop(var4, null);
                var3.useRoute = !var3.useRoute;
            }
        );
        if (!var3.useRoute) {
            return var2;
        } else {
            ArrayList<String> var5 = new ArrayList<>(var3.routes.keySet());
            ArrayList<String> var6 = new ArrayList<>(var5);
            var6.add(0, "None");
            var2 = s.dropdown(
                var1,
                "hRtSel",
                UiText.title("hRtSel"),
                UiText.desc("hRtSel"),
                var2,
                var6.toArray(new String[0]),
                var5.indexOf(var3.route) + 1,
                var3xx -> {
                    Routes.HUNTING.halt(var4);
                    var3.route = var3xx == 0 ? "" : var5.get(var3xx - 1);
                    if (var3xx > 0) {
                        var3.showRoute = true;
                    }
                }
            );
            ModConfig.Route var7 = Routes.HUNTING.current();
            if (var7 != null) {
                int var8 = s.labelCard(
                    var1,
                    var3.route + ": " + var7.steps.size() + " step" + (var7.steps.size() == 1 ? "" : "s"),
                    "Each step is a block to etherwarp onto. Add one: look at a block and type /h hunting add warp.",
                    var2,
                    150
                );
                int var9 = var2 + (var8 - 16) / 2;
                s.ui
                    .button(
                        var1, s.font(), "hRtShow", var3.showRoute ? "Hide" : "Show", s.cx + s.cw - 70, var9, 60, 16, s.pmx, s.pmy, false, () -> {
                            var3.showRoute = !var3.showRoute;
                            SkillsScreen.save();
                        }
                    );
                s.ui
                    .button(
                        var1,
                        s.font(),
                        "hRtDel",
                        "Delete",
                        s.cx + s.cw - 136,
                        var9,
                        60,
                        16,
                        s.pmx,
                        s.pmy,
                        false,
                        () -> RouteLoader.delete(var4, Routes.HUNTING, var3.route)
                    );
                var2 = MiningListsPage.routeSteps(s, var1, var2 + var8 + 4, "hRtX", Routes.HUNTING, var7, -1);
            }

            var2 = s.textRow(
                var1,
                "hRtNew",
                UiText.title("hRtNew"),
                UiText.desc("hRtNew"),
                var2,
                "",
                "name",
                24,
                var1x -> {
                    String var2x = var1x.trim().replaceAll("\\s+", "_");
                    if (!var2x.isEmpty()) {
                        RouteLoader.create(var4, Routes.HUNTING, var2x);
                    }
                }
            );
            var2 = s.toggleRow(
                var1,
                "hRtEdit",
                UiText.title("hRtEdit"),
                UiText.desc("hRtEdit"),
                var2,
                var3.routeEdit,
                () -> var3.routeEdit = !var3.routeEdit
            );
            var2 = s.slider(
                var1,
                "hRtRange",
                UiText.title("hRtRange"),
                UiText.desc("hRtRange"),
                var2,
                () -> var3.routeRange,
                var1x -> var3.routeRange = (int)var1x,
                3.0,
                16.0,
                1.0,
                SkillsScreen.BLOCKS_U
            );
            int var15 = s.labelCard(
                var1,
                "Commands",
                "/h hunting add warp   /h hunting route new | load | unload | delete <name>   /h hunting route list | remove [n|last] | clear | show | hide",
                var2,
                10
            );
            return var2 + var15 + 4;
        }
    }

    static int huntEther(SkillsScreen s, GuiGraphicsExtractor var1, int var2, ModConfig.Hunting var3) {
        int var4 = s.labelCard(
            var1,
            "Etherwarp",
            "Uses the Aspect of the Void in your hotbar (or the Aspect of the End): holds sneak, turns to the block and right-clicks, all with your own keys. Too far or out of sight: hops over blocks it can see.",
            var2,
            10
        );
        var2 += var4 + 4;
        var2 = s.toggleRow(
            var1,
            "hAlwaysCrouched",
            UiText.title("hAlwaysCrouched"),
            UiText.desc("hAlwaysCrouched"),
            var2,
            var3.alwaysCrouched,
            () -> {
                var3.alwaysCrouched = !var3.alwaysCrouched;
                SkillsScreen.save();
            }
        );
        return s.slider(
            var1,
            "hEthR",
            UiText.title("hEthR"),
            UiText.desc("hEthR"),
            var2,
            () -> var3.etherRange,
            var1x -> var3.etherRange = (int)var1x,
            57.0,
            61.0,
            1.0,
            SkillsScreen.BLOCKS_U
        );
    }
}
