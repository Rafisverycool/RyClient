package com.ryclient.gui.dungeons;

import com.ryclient.core.MacroConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/** Spirit Leap section. */
public final class LeapPage {
    private LeapPage() {
    }

    static int leapBody(DungeonsScreen s, GuiGraphicsExtractor var1, int var2, MacroConfig.DungeonsCfg var3) {
        int var4 = s.pmx;
        int var5 = s.pmy;
        var2 = WardrobePage.toggleKeyCard(s, 
            var1, "leapOn", "Custom leap menu", "Replaces the Spirit Leap menu with teammate cards (1-4 to leap).", var2, var3.leapOn, () -> {
                var3.leapOn = !var3.leapOn;
                DungeonsScreen.save();
            }, null, 0, null
        );
        if (!var3.leapOn) {
            return var2;
        } else {
            var2 = MenuLookPage.appearanceCard(s, 
                var1,
                "leapLook",
                var2,
                var4,
                var5,
                new String[]{"Size", "Card width", "Card height", "Corner radius", "Gap between columns", "Gap between rows", "Face size"},
                new IntSupplier[]{
                    () -> var3.leapScale,
                    () -> var3.leapCardW,
                    () -> var3.leapCardH,
                    () -> var3.leapRadius,
                    () -> var3.leapGapX,
                    () -> var3.leapGapY,
                    () -> var3.leapFace
                },
                new IntConsumer[]{
                    var1x -> var3.leapScale = var1x,
                    var1x -> var3.leapCardW = var1x,
                    var1x -> var3.leapCardH = var1x,
                    var1x -> var3.leapRadius = var1x,
                    var1x -> var3.leapGapX = var1x,
                    var1x -> var3.leapGapY = var1x,
                    var1x -> var3.leapFace = var1x
                },
                new int[][]{{50, 200, 10}, {120, 320, 10}, {40, 120, 4}, {0, 40, 2}, {0, 200, 4}, {0, 100, 2}, {16, 64, 4}},
                () -> var3.leapBorder,
                () -> var3.leapBorder = !var3.leapBorder,
                () -> {
                    MacroConfig.DungeonsCfg var1x = new MacroConfig.DungeonsCfg();
                    var3.leapScale = var1x.leapScale;
                    var3.leapCardW = var1x.leapCardW;
                    var3.leapCardH = var1x.leapCardH;
                    var3.leapRadius = var1x.leapRadius;
                    var3.leapGapX = var1x.leapGapX;
                    var3.leapGapY = var1x.leapGapY;
                    var3.leapFace = var1x.leapFace;
                    var3.leapBorder = var1x.leapBorder;
                },
                new String[]{"Background", "Card", "Hover"},
                new IntSupplier[]{() -> var3.leapBg, () -> var3.leapCard, () -> var3.leapHover},
                new IntConsumer[]{var1x -> var3.leapBg = var1x, var1x -> var3.leapCard = var1x, var1x -> var3.leapHover = var1x},
                "leap",
                "Preview & arrange",
                () -> Minecraft.getInstance().gui.setScreen(new LeapScreen(null))
            );
            return s.fold(
                    var1,
                    "leapOther",
                    "Other settings",
                    null,
                    false,
                    var2,
                    var3xx -> {
                        var3xx = s.toggleCard(
                            var1, "leapClose", "Auto close", "Close the menu as soon as you pick someone.", var3xx, var3.leapAutoClose, () -> {
                                var3.leapAutoClose = !var3.leapAutoClose;
                                DungeonsScreen.save();
                            }
                        );
                        var3xx = s.toggleCard(
                            var1, "leapCls", "Class colors", "Colour each card by the player's class.", var3xx, var3.leapClassColors, () -> {
                                var3.leapClassColors = !var3.leapClassColors;
                                DungeonsScreen.save();
                            }
                        );
                        return s.toggleCard(
                            var1, "leapFull", "Full class color cards", "Fill the whole card with the class colour.", var3xx, var3.leapFullColor, () -> {
                                var3.leapFullColor = !var3.leapFullColor;
                                DungeonsScreen.save();
                            }
                        );
                    }
                )
                + 4;
        }
    }
}
