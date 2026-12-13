package com.altarmacro.gui;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class SettingsScreen extends BrowserScreen {
    private static final int TEXT = -724230;
    private static final int MUTED = -5198146;
    private static final int TRACK = 1090519039;
    private static final int ROW_SLIDER = 30;
    private static final int ROW_SWITCH = 22;
    private static final int ROW_HEADER = 22;
    private static final Set<String> COLLAPSED = new HashSet<>();
    private static List<String[]> index;
    private static String focusLabel;
    private static long flashUntil;
    private static boolean pendingScroll;
    private static String page = "General";
    private static final String[] PAGES = new String[]{"General", "GUI"};
    private static int lookTarget = 0;
    private final Screen parent;
    private final AltarMacro macro;
    private final List<SettingsScreen.Ctl> ctls = new ArrayList<>();
    private final List<SettingsScreen.Ctl> lookCtls = new ArrayList<>();
    private int left;
    private int top;
    private int w;
    private int h;
    private int listX;
    private int listW;
    private int listTop;
    private int listBottom;
    private int scroll;
    private int lookX;
    private int lookW;
    private int wheelCx;
    private int wheelCy;
    private int wheelR;
    private SettingsScreen.Ctl dragging;
    private int dragX;
    private int dragW;
    private boolean draggingWheel;
    private String section = "General";
    private EditBox hexBox;
    private int[] hexBg;
    private boolean hexDirty = false;
    private boolean resetArmed = false;

    public static List<String[]> searchIndex() {
        if (index != null) {
            return index;
        } else {
            Tabs.Tab var0 = Tabs.current();
            SettingsScreen var1 = new SettingsScreen(null, AltarMacroClient.macro());
            Tabs.setCurrent(var0);
            ArrayList var2 = new ArrayList();

            for (SettingsScreen.Ctl var4 : var1.ctls) {
                if (!(var4 instanceof SettingsScreen.Header) && !var4.label.isEmpty()) {
                    var2.add(new String[]{var4.label, var4.section});
                }
            }

            for (SettingsScreen.Ctl var6 : var1.lookCtls) {
                if (!var6.label.isEmpty()) {
                    var2.add(new String[]{var6.label, "Look"});
                }
            }

            index = var2;
            return var2;
        }
    }

    public static void focusSetting(String var0, String var1) {
        page = !var1.equals("GUI") && !var1.equals("Look") ? "General" : "GUI";
        COLLAPSED.remove(var1);
        focusLabel = var0;
        flashUntil = System.currentTimeMillis() + 1600L;
        pendingScroll = true;
    }

    public SettingsScreen(Screen var1, AltarMacro var2) {
        super(Component.literal("Settings"), Tabs.Tab.SETTINGS);
        this.parent = var1;
        this.macro = var2;
        this.build();
    }

    private MacroConfig.VisualsCfg vis() {
        if (this.cfg().visuals == null) {
            this.cfg().visuals = new MacroConfig.VisualsCfg();
        }
        return this.cfg().visuals;
    }

    private MacroConfig cfg() {
        return this.macro.config();
    }

    private static String ms(double var0) {
        return Math.round(var0 * 50.0) + " ms";
    }

    private static String num(double var0) {
        return String.format(Locale.ROOT, "%,d", Math.round(var0));
    }

    private void add(SettingsScreen.Ctl var1) {
        if (var1 instanceof SettingsScreen.Header) {
            this.section = var1.label;
        }

        var1.section = this.section;
        this.ctls.add(var1);
    }

    private void build() {
        this.add(new SettingsScreen.Header("General"));
        this.add(
            new SettingsScreen.Choice(
                "Start key runs",
                new String[]{"Altar", "Craft"},
                () -> "craft".equalsIgnoreCase(this.cfg().mode) ? 1 : 0,
                var1x -> this.cfg().mode = var1x == 1 ? "craft" : "altar"
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Menu click delay",
                1.0,
                20.0,
                1.0,
                () -> this.cfg().actionDelayTicks,
                var1x -> this.cfg().actionDelayTicks = (int)Math.round(var1x),
                SettingsScreen::ms
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Random extra delay",
                0.0,
                10.0,
                1.0,
                () -> this.cfg().randomDelayTicks,
                var1x -> this.cfg().randomDelayTicks = (int)Math.round(var1x),
                var0 -> "0-" + ms(var0)
            )
        );
        this.add(new SettingsScreen.Switch("Leave my mouse alone while running", () -> this.cfg().handsOff, () -> this.cfg().handsOff = !this.cfg().handsOff));
        this.add(
            new SettingsScreen.Slider(
                "Crafting grid speed",
                1.0,
                20.0,
                0.5,
                () -> this.cfg().placeClicksPerSecond,
                var1x -> this.cfg().placeClicksPerSecond = var1x,
                var0 -> String.format(Locale.ROOT, "%.1f clicks/s", var0)
            )
        );
        this.add(new SettingsScreen.Header("Craft"));
        this.add(
            new SettingsScreen.Slider(
                "Biggest buy order",
                1600.0,
                71680.0,
                160.0,
                () -> this.cfg().craft.orderSize,
                var1x -> this.cfg().craft.orderSize = (int)Math.round(var1x),
                SettingsScreen::num
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Open buy orders at once",
                1.0,
                14.0,
                1.0,
                () -> this.cfg().craft.maxOpenOrders,
                var1x -> this.cfg().craft.maxOpenOrders = (int)Math.round(var1x),
                var0 -> String.valueOf(Math.round(var0))
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Flip into sacks from",
                0.0,
                50000.0,
                500.0,
                () -> this.cfg().craft.flipThreshold,
                var1x -> this.cfg().craft.flipThreshold = (int)Math.round(var1x),
                var0 -> var0 < 1.0 ? "Always" : num(var0) + " items"
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Flip price markup",
                10.0,
                300.0,
                10.0,
                () -> this.cfg().craft.flipMarkup * 100.0,
                var1x -> this.cfg().craft.flipMarkup = var1x / 100.0,
                var0 -> "+" + Math.round(var0) + "%"
            )
        );
        this.add(
            new SettingsScreen.Switch(
                "Sell offer crafted items", () -> this.cfg().craft.sellAfterCraft, () -> this.cfg().craft.sellAfterCraft = !this.cfg().craft.sellAfterCraft
            )
        );
        this.add(
            new SettingsScreen.Switch(
                "Check purse before buying", () -> this.cfg().craft.checkPurse, () -> this.cfg().craft.checkPurse = !this.cfg().craft.checkPurse
            )
        );
        this.add(
            new SettingsScreen.Switch(
                "Claim coins from sold offers", () -> this.cfg().craft.claimCoins, () -> this.cfg().craft.claimCoins = !this.cfg().craft.claimCoins
            )
        );
        this.add(new SettingsScreen.Header("GUI"));

        for (int var1 = 0; var1 * 3 < Cozy.PRESETS.length; var1++) {
            int var2 = var1 * 3;
            String[] var3 = Arrays.copyOfRange(Cozy.PRESETS, var2, Math.min(Cozy.PRESETS.length, var2 + 3));
            this.add(new SettingsScreen.Choice(var1 == 0 ? "Style" : "", var3, () -> {
                int var2x = Cozy.currentPreset();
                return var2x >= var2 && var2x < var2 + var3.length ? var2x - var2 : -1;
            }, var2xx -> {
                Cozy.applyPreset(var2 + var2xx);
                GuiUtil.clickSound();
                this.hexDirty = true;
            }));
        }

        this.add(new SettingsScreen.Switch("Gradient accents", () -> this.cfg().gradient, () -> this.cfg().gradient = !this.cfg().gradient));
        this.add(new SettingsScreen.Choice("Font", new String[]{"Minecraft", "Unifont", "Bold"}, () -> {
            int f = this.vis().font;
            return f <= 2 ? f : -1;
        }, var1x -> this.vis().font = var1x));
        this.add(new SettingsScreen.Choice("", new String[]{"Unifont bold", "Italic"}, () -> {
            int f = this.vis().font;
            return f >= 3 ? f - 3 : -1;
        }, var1x -> this.vis().font = var1x + 3));
        this.add(new SettingsScreen.Choice("Ambience", new String[]{"Embers", "Snow", "Fireflies"}, () -> {
            int a = this.cfg().ambience;
            return a <= 2 ? a : -1;
        }, var1x -> this.cfg().ambience = var1x));
        this.add(new SettingsScreen.Choice("", new String[]{"Petals", "Stars", "None"}, () -> {
            int a = this.cfg().ambience;
            return a == 4 ? 0 : (a == 5 ? 1 : (a == 3 ? 2 : -1));
        }, var1x -> this.cfg().ambience = var1x == 0 ? 4 : (var1x == 1 ? 5 : 3)));
        this.add(new SettingsScreen.Switch("Soft vignette", () -> this.vis().vignette, () -> this.vis().vignette = !this.vis().vignette));
        this.add(new SettingsScreen.Switch("Sparkles behind your cursor", () -> this.vis().sparkles, () -> this.vis().sparkles = !this.vis().sparkles));
        this.add(new SettingsScreen.Switch("Shimmering top bar", () -> this.vis().shimmer, () -> this.vis().shimmer = !this.vis().shimmer));
        this.add(
            new SettingsScreen.Slider(
                "How many",
                0.0,
                150.0,
                1.0,
                () -> this.cfg().ambienceAmount,
                var1x -> this.cfg().ambienceAmount = (int)Math.round(var1x),
                var0 -> String.valueOf(Math.round(var0))
            )
        );
        this.add(
            new SettingsScreen.Switch(
                "Ambience on every page", () -> this.cfg().ambienceEverywhere, () -> this.cfg().ambienceEverywhere = !this.cfg().ambienceEverywhere
            )
        );
        this.add(
            new SettingsScreen.Slider(
                "Firelight glow", 0.0, 100.0, 1.0, () -> this.cfg().glow, var1x -> this.cfg().glow = (int)Math.round(var1x), var0 -> Math.round(var0) + "%"
            )
        );
        this.add(new SettingsScreen.Switch("Glow on every page", () -> this.cfg().glowEverywhere, () -> this.cfg().glowEverywhere = !this.cfg().glowEverywhere));
        this.add(new SettingsScreen.Switch("Flickering firelight", () -> this.cfg().flicker, () -> this.cfg().flicker = !this.cfg().flicker));
        this.add(
            new SettingsScreen.Slider(
                "Corner roundness",
                0.0,
                200.0,
                5.0,
                () -> this.cfg().roundness,
                var1x -> this.cfg().roundness = (int)Math.round(var1x),
                var0 -> Math.round(var0) + "%"
            )
        );
        this.add(new SettingsScreen.Switch("Candle in the sidebar", () -> this.cfg().candle, () -> this.cfg().candle = !this.cfg().candle));
        this.add(new SettingsScreen.Switch("At-a-glance cards on Home", () -> this.cfg().showGlance, () -> this.cfg().showGlance = !this.cfg().showGlance));
        this.add(new SettingsScreen.Switch("Little tips under the greeting", () -> this.cfg().showTips, () -> this.cfg().showTips = !this.cfg().showTips));
        this.add(new SettingsScreen.Choice("Clock", new String[]{"24h", "12h"}, () -> this.cfg().clock24 ? 0 : 1, var1x -> this.cfg().clock24 = var1x == 0));
        this.add(new SettingsScreen.Switch("Click sounds", () -> this.cfg().clickSounds, () -> this.cfg().clickSounds = !this.cfg().clickSounds));
        this.lookCtls.add(new SettingsScreen.Choice("", new String[]{"Main", "2nd", "Panels"}, () -> lookTarget, var1x -> {
            lookTarget = var1x;
            GuiUtil.clickSound();
            this.hexDirty = true;
        }));
        this.lookCtls
            .add(
                new SettingsScreen.Slider(
                    "Brightness",
                    20.0,
                    100.0,
                    1.0,
                    () -> lookTarget == 0 ? this.cfg().themeVal * 100.0F : (lookTarget == 1 ? this.cfg().themeVal2 * 100.0F : this.cfg().bgLight * 50.0F),
                    var1x -> {
                        if (lookTarget == 0) {
                            this.cfg().themeVal = (float)(var1x / 100.0);
                        } else if (lookTarget == 1) {
                            this.cfg().themeVal2 = (float)(var1x / 100.0);
                        } else {
                            this.cfg().bgLight = (float)(var1x / 50.0);
                        }

                        this.hexDirty = true;
                    },
                    var0 -> Math.round(var0) + "%"
                )
            );
        this.lookCtls
            .add(
                new SettingsScreen.Slider(
                    "Panel opacity",
                    30.0,
                    100.0,
                    1.0,
                    () -> this.cfg().panelOpacity,
                    var1x -> this.cfg().panelOpacity = (int)Math.round(var1x),
                    var0 -> Math.round(var0) + "%"
                )
            );
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.h = this.height - 36 - 10;
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.lookW = Math.max(120, Math.min(170, this.w / 3));
        this.lookX = this.left + this.w - this.lookW - 12;
        this.listX = this.left + 14;
        this.listW = this.lookX - this.listX - 24;
        this.listTop = this.top + 36;
        this.listBottom = this.top + this.h - 12;
        this.wheelR = Math.min(52, (this.lookW - 20) / 2);
        this.wheelCx = this.lookX + this.lookW / 2;
        this.wheelCy = this.listTop + 22 + this.wheelR;
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        int var1 = this.wheelCy + this.wheelR + 16;

        for (SettingsScreen.Ctl var3 : this.lookCtls) {
            var1 += var3.height();
        }

        this.hexBox = new EditBox(this.font, this.lookX + 16, var1 + 8, 46, 10, Component.literal("Hex"));
        this.hexBox.setBordered(false);
        this.hexBox.setMaxLength(7);
        this.hexBox.setValue(String.format(Locale.ROOT, "%06X", this.currentRgb()));
        this.hexBox.setResponder(var1x -> {
            String var2 = var1x.replace("#", "").trim();
            if (var2.matches("[0-9a-fA-F]{6}")) {
                this.setCurrentRgb(Integer.parseInt(var2, 16));
                this.cfg().save();
            }
        });
        this.addRenderableWidget(this.hexBox);
        this.hexBg = new int[]{this.lookX + 6, var1 + 4, 56, 16};
    }

    private int currentRgb() {
        return switch (lookTarget) {
            case 0 -> Theme.accentRgb();
            case 1 -> Theme.accent2Rgb();
            default -> Theme.panel() & 16777215;
        };
    }

    private void setCurrentRgb(int var1) {
        float[] var2 = Theme.rgbToHsv(var1);
        MacroConfig var3 = this.cfg();
        switch (lookTarget) {
            case 0:
                var3.themeHue = var2[0];
                var3.themeSat = var2[1];
                var3.themeVal = var2[2];
                break;
            case 1:
                var3.themeHue2 = var2[0];
                var3.themeSat2 = var2[1];
                var3.themeVal2 = var2[2];
                break;
            default:
                var3.bgHue = var2[0];
                var3.bgSat = var2[1];
                var3.bgLight = Math.max(0.4F, Math.min(2.0F, var2[2] / 0.16862746F));
        }
    }

    private List<SettingsScreen.Ctl> visible() {
        ArrayList var1 = new ArrayList();

        for (SettingsScreen.Ctl var3 : this.ctls) {
            boolean var4 = var3.section.equals("General") || var3.section.equals("Craft");
            if ((page.equals("General") ? var4 : var3.section.equals(page)) && (var3 instanceof SettingsScreen.Header || !COLLAPSED.contains(var3.section))) {
                var1.add(var3);
            }
        }

        return var1;
    }

    private int contentHeight() {
        int var1 = 0;

        for (SettingsScreen.Ctl var3 : this.visible()) {
            var1 += var3.height();
        }

        return var1;
    }

    private int maxScroll() {
        return Math.max(0, this.contentHeight() - (this.listBottom - this.listTop));
    }

    private int pageX() {
        return this.left + 12 + this.font.width("Settings") + 14;
    }

    private void drawPageSwitch(GuiGraphicsExtractor var1) {
        String[] var2 = PAGES;
        byte var3 = 50;
        int var4 = this.pageX();
        GuiUtil.roundedRect(var1, var4, this.top + 7, var3 * var2.length, 16, 7, 1090519039);

        for (int var5 = 0; var5 < var2.length; var5++) {
            boolean var6 = var2[var5].equals(page);
            if (var6) {
                GuiUtil.accentRect(var1, var4 + var5 * var3, this.top + 7, var3, 16, 7);
            }

            var1.text(
                this.font, var2[var5], var4 + var5 * var3 + (var3 - this.font.width(var2[var5])) / 2, this.top + 11, var6 ? Theme.onAccent() : -724230, !var6
            );
        }
    }

    private void resetToDefaults() {
        MacroConfig var1 = this.cfg();
        MacroConfig var2 = new MacroConfig();
        List var3 = var1.craft.items;

        try {
            for (Field var7 : MacroConfig.class.getFields()) {
                if (!Modifier.isStatic(var7.getModifiers())) {
                    var7.set(var1, var7.get(var2));
                }
            }
        } catch (IllegalAccessException var8) {
            AltarMacroClient.LOGGER.error("Reset failed", var8);
        }

        var1.craft.items = var3;
        var1.configVersion = 15;
        var1.save();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), Tabs.Tab.SETTINGS, this.macro)) {
            return true;
        } else {
            double var3 = var1.x();
            double var5 = var1.y();
            if (var5 >= this.top + 6 && var5 < this.top + 24) {
                int var7 = this.pageX();
                if (var3 >= var7 && var3 < var7 + 50 * PAGES.length) {
                    String var16 = PAGES[(int)Math.min((double)(PAGES.length - 1), (var3 - var7) / 50.0)];
                    if (!var16.equals(page)) {
                        page = var16;
                        this.scroll = 0;
                        GuiUtil.clickSound();
                    }

                    return true;
                }

                String var8 = this.resetArmed ? "Click again to reset" : "Reset to defaults";
                int var9 = this.font.width(var8) + 16;
                int var10 = this.left + this.w - 10 - var9;
                if (var3 >= var10 && var3 < var10 + var9) {
                    GuiUtil.clickSound();
                    if (this.resetArmed) {
                        this.resetToDefaults();
                        this.resetArmed = false;
                    } else {
                        this.resetArmed = true;
                    }

                    return true;
                }
            }

            this.resetArmed = false;
            double var15 = var3 - this.wheelCx;
            double var17 = var5 - this.wheelCy;
            if (var15 * var15 + var17 * var17 <= (this.wheelR + 3) * (this.wheelR + 3)) {
                this.draggingWheel = true;
                this.pickColour(var3, var5);
                return true;
            } else {
                int var11 = this.wheelCy + this.wheelR + 16;

                for (SettingsScreen.Ctl var13 : this.lookCtls) {
                    if (var5 >= var11 && var5 < var11 + var13.height() && var3 >= this.lookX && var3 < this.lookX + this.lookW) {
                        if (var13.press(this, var3, var5, this.lookX + 6, var11, this.lookW - 12)) {
                            this.startDrag(var13, this.lookX + 6, this.lookW - 12);
                        }

                        this.cfg().save();
                        return true;
                    }

                    var11 += var13.height();
                }

                if (var3 >= this.listX && var3 < this.listX + this.listW && var5 >= this.listTop && var5 < this.listBottom) {
                    int var18 = this.listTop - this.scroll;

                    for (SettingsScreen.Ctl var14 : this.visible()) {
                        if (var5 >= var18 && var5 < var18 + var14.height()) {
                            if (var14.press(this, var3, var5, this.listX, var18, this.listW)) {
                                this.startDrag(var14, this.listX, this.listW);
                            }

                            this.cfg().save();
                            return true;
                        }

                        var18 += var14.height();
                    }
                }

                return super.mouseClicked(var1, var2);
            }
        }
    }

    private void startDrag(SettingsScreen.Ctl var1, int var2, int var3) {
        this.dragging = var1;
        this.dragX = var2;
        this.dragW = var3;
    }

    private void pickColour(double var1, double var3) {
        double var5 = var1 - this.wheelCx;
        double var7 = var3 - this.wheelCy;
        double var9 = Math.min(1.0, Math.sqrt(var5 * var5 + var7 * var7) / this.wheelR);
        float var11 = ((float)Math.toDegrees(Math.atan2(var7, var5)) + 360.0F) % 360.0F;
        this.hexDirty = true;
        if (lookTarget == 0) {
            this.cfg().themeHue = var11;
            this.cfg().themeSat = (float)var9;
        } else if (lookTarget == 1) {
            this.cfg().themeHue2 = var11;
            this.cfg().themeSat2 = (float)var9;
        } else {
            this.cfg().bgHue = var11;
            this.cfg().bgSat = (float)var9;
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(var7) * 20));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
        if (this.dragging != null) {
            this.dragging.drag(var1.x(), this.dragX, this.dragW);
            return true;
        } else if (this.draggingWheel) {
            this.pickColour(var1.x(), var1.y());
            return true;
        } else {
            return super.mouseDragged(var1, var2, var4);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        if (this.dragging == null && !this.draggingWheel) {
            return super.mouseReleased(var1);
        } else {
            this.dragging = null;
            this.draggingWheel = false;
            this.cfg().save();
            return true;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, this.h, 8, Theme.panel(), Theme.edge());
        GuiUtil.roundedRect(var1, this.lookX - 6, this.listTop - 4, this.lookW + 12, this.h - 40, 8, 352321535);
        if (this.hexBg != null) {
            GuiUtil.roundedRect(var1, this.hexBg[0], this.hexBg[1], this.hexBg[2], this.hexBg[3], 6, Theme.field());
        }
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        GuiUtil.roundedRect(var1, this.left + 4, this.top + 4, this.w - 8, 22, 6, Theme.header());
        var1.text(this.font, "Settings", this.left + 12, this.top + 11, Theme.accent(), true);
        this.drawPageSwitch(var1);
        String var5 = this.resetArmed ? "Click again to reset" : "Reset to defaults";
        int var6 = this.font.width(var5) + 16;
        int var7 = this.left + this.w - 10 - var6;
        boolean var8 = var2 >= var7 && var2 < var7 + var6 && var3 >= this.top + 6 && var3 < this.top + 24;
        GuiUtil.roundedRect(var1, var7, this.top + 7, var6, 16, 6, this.resetArmed ? -1059037088 : (var8 ? Theme.accent(85) : 687865855));
        var1.text(this.font, var5, var7 + 8, this.top + 11, -724230, true);
        var1.enableScissor(this.listX - 2, this.listTop, this.listX + this.listW + 2, this.listBottom);
        if (pendingScroll && focusLabel != null) {
            int var9 = 0;

            for (SettingsScreen.Ctl var11 : this.visible()) {
                if (var11.label.equals(focusLabel)) {
                    this.scroll = var9 - 30;
                    break;
                }

                var9 += var11.height();
            }

            pendingScroll = false;
        }

        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        int var15 = this.listTop - this.scroll;
        long var16 = System.currentTimeMillis();

        for (SettingsScreen.Ctl var13 : this.visible()) {
            if (var16 < flashUntil && var13.label.equals(focusLabel) && !(var13 instanceof SettingsScreen.Header)) {
                float var14 = (float)(flashUntil - var16) / 1600.0F;
                GuiUtil.roundedRect(var1, this.listX - 2, var15, this.listW + 4, var13.height(), 6, Theme.accent(Math.round(112.0F * var14)));
            }

            if (var15 + var13.height() > this.listTop - 30 && var15 < this.listBottom) {
                var13.draw(this, var1, this.listX, var15, this.listW);
            }

            var15 += var13.height();
        }

        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var17 = this.listBottom - this.listTop;
            int var19 = Math.max(20, var17 * var17 / this.contentHeight());
            int var22 = this.listTop + (var17 - var19) * this.scroll / this.maxScroll();
            GuiUtil.roundedRect(var1, this.listX + this.listW + 8, var22, 3, var19, 1, 1358954495);
        }

        var1.text(this.font, "LOOK", this.lookX, this.listTop + 4, Theme.accent(), true);
        this.drawWheel(var1);
        int var18 = this.wheelCy + this.wheelR + 16;

        for (SettingsScreen.Ctl var23 : this.lookCtls) {
            var23.draw(this, var1, this.lookX + 6, var18, this.lookW - 12);
            var18 += var23.height();
        }

        var1.text(this.font, "#", this.lookX + 8, var18 + 9, -5198146, false);
        GuiUtil.roundedRect(var1, this.lookX + 64, var18 + 5, 16, 14, 4, 0xFF000000 | this.currentRgb());
        if (this.hexDirty && this.hexBox != null && !this.hexBox.isFocused()) {
            this.hexBox.setValue(String.format(Locale.ROOT, "%06X", this.currentRgb()));
            this.hexDirty = false;
        }

        GuiUtil.accentRect(var1, this.lookX + 6, var18 + 26, this.lookW - 12, 16, 8);
        String var21 = Cozy.currentPreset() >= 0 ? Cozy.PRESETS[Cozy.currentPreset()] : "Custom";
        var1.text(this.font, var21, this.lookX + 6 + (this.lookW - 12 - this.font.width(var21)) / 2, var18 + 30, Theme.onAccent(), false);
    }

    private void drawWheel(GuiGraphicsExtractor var1) {
        int var2 = this.wheelR;
        float var3 = lookTarget == 0 ? Theme.val() : (lookTarget == 1 ? this.cfg().themeVal2 : Math.max(0.35F, Math.min(1.0F, Theme.bgLight() * 0.6F)));
        byte var4 = 2;

        for (int var5 = -var2; var5 <= var2; var5 += var4) {
            for (int var6 = -var2; var6 <= var2; var6 += var4) {
                double var7 = Math.sqrt(var6 * var6 + var5 * var5);
                if (!(var7 > var2)) {
                    float var9 = (float)Math.toDegrees(Math.atan2(var5, var6));
                    int var10 = Theme.hsv(var9, (float)(var7 / var2), var3);
                    var1.fill(this.wheelCx + var6, this.wheelCy + var5, this.wheelCx + var6 + var4, this.wheelCy + var5 + var4, 0xFF000000 | var10);
                }
            }
        }

        double var11 = Math.toRadians(lookTarget == 0 ? Theme.hue() : (lookTarget == 1 ? this.cfg().themeHue2 : Theme.bgHue()));
        float var12 = lookTarget == 0 ? Theme.sat() : (lookTarget == 1 ? this.cfg().themeSat2 : Theme.bgSat());
        int var8 = this.wheelCx + (int)Math.round(Math.cos(var11) * var12 * var2);
        int var13 = this.wheelCy + (int)Math.round(Math.sin(var11) * var12 * var2);
        GuiUtil.roundedRect(var1, var8 - 4, var13 - 4, 9, 9, 4, -1);
        GuiUtil.roundedRect(var1, var8 - 2, var13 - 2, 5, 5, 2, 0xFF000000 | this.currentRgb());
    }

    @Override
    public void onClose() {
        this.cfg().save();
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private static final class Choice extends SettingsScreen.Ctl {
        final String[] options;
        final IntSupplier get;
        final Consumer<Integer> set;

        Choice(String var1, String[] var2, IntSupplier var3, Consumer<Integer> var4) {
            super(var1);
            this.options = var2;
            this.get = var3;
            this.set = var4;
        }

        @Override
        int height() {
            return 22;
        }

        private int segW(SettingsScreen var1) {
            int var2 = 0;

            for (String var6 : this.options) {
                var2 = Math.max(var2, var1.font.width(var6) + 14);
            }

            return var2;
        }

        @Override
        void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
            var2.text(var1.font, this.label, var3, var4 + 5, -724230, true);
            int var6 = this.segW(var1);
            int var7 = var6 * this.options.length;
            int var8 = var3 + var5 - var7;
            GuiUtil.roundedRect(var2, var8, var4 + 1, var7, 15, 7, 1090519039);
            int var9 = this.get.getAsInt();
            if (var9 >= 0) {
                GuiUtil.accentRect(var2, var8 + var9 * var6, var4 + 1, var6, 15, 7);
            }

            for (int var10 = 0; var10 < this.options.length; var10++) {
                String var11 = this.options[var10];
                var2.text(
                    var1.font,
                    var11,
                    var8 + var10 * var6 + (var6 - var1.font.width(var11)) / 2,
                    var4 + 5,
                    var10 == var9 ? Theme.onAccent() : -724230,
                    var10 != var9
                );
            }
        }

        @Override
        boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
            int var9 = this.segW(var1);
            int var10 = var6 + var8 - var9 * this.options.length;
            int var11 = (int)Math.floor((var2 - var10) / var9);
            if (var2 >= var10 && var11 >= 0 && var11 < this.options.length) {
                this.set.accept(var11);
            }

            return false;
        }
    }

    private abstract static class Ctl {
        final String label;
        String section = "General";

        Ctl(String var1) {
            this.label = var1;
        }

        abstract int height();

        abstract void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5);

        boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
            return false;
        }

        void drag(double var1, int var3, int var4) {
        }
    }

    private static final class Header extends SettingsScreen.Ctl {
        Header(String var1) {
            super(var1);
        }

        @Override
        int height() {
            return 22;
        }

        @Override
        void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
            boolean var6 = !SettingsScreen.COLLAPSED.contains(this.label);
            String var7 = (var6 ? "▾ " : "▸ ") + this.label.toUpperCase(Locale.ROOT);
            var2.text(var1.font, var7, var3, var4 + 9, Theme.accent(), true);
            var2.fill(var3 + var1.font.width(var7) + 6, var4 + 13, var3 + var5, var4 + 14, 553648127);
        }

        @Override
        boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
            if (!SettingsScreen.COLLAPSED.remove(this.label)) {
                SettingsScreen.COLLAPSED.add(this.label);
            }

            GuiUtil.clickSound();
            return false;
        }
    }

    private static final class Slider extends SettingsScreen.Ctl {
        final double min;
        final double max;
        final double step;
        final DoubleSupplier get;
        final Consumer<Double> set;
        final Function<Double, String> fmt;

        Slider(String var1, double var2, double var4, double var6, DoubleSupplier var8, Consumer<Double> var9, Function<Double, String> var10) {
            super(var1);
            this.min = var2;
            this.max = var4;
            this.step = var6;
            this.get = var8;
            this.set = var9;
            this.fmt = var10;
        }

        @Override
        int height() {
            return 30;
        }

        @Override
        void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
            var2.text(var1.font, this.label, var3, var4 + 2, -724230, true);
            String var6 = this.fmt.apply(this.get.getAsDouble());
            var2.text(var1.font, var6, var3 + var5 - var1.font.width(var6), var4 + 2, -5198146, true);
            int var7 = var4 + 16;
            double var8 = (this.get.getAsDouble() - this.min) / (this.max - this.min);
            int var10 = var3 + (int)Math.round(Math.max(0.0, Math.min(1.0, var8)) * var5);
            GuiUtil.roundedRect(var2, var3, var7, var5, 4, 2, 1090519039);
            GuiUtil.accentRect(var2, var3, var7, Math.max(4, var10 - var3), 4, 2);
            GuiUtil.roundedRect(var2, var10 - 4, var7 - 3, 9, 10, 4, -724230);
        }

        @Override
        boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
            this.drag(var2, var6, var8);
            return true;
        }

        @Override
        void drag(double var1, int var3, int var4) {
            double var5 = Math.max(0.0, Math.min(1.0, (var1 - var3) / var4));
            double var7 = this.min + var5 * (this.max - this.min);
            var7 = Math.round(var7 / this.step) * this.step;
            this.set.accept(Math.max(this.min, Math.min(this.max, var7)));
        }
    }

    private static final class Switch extends SettingsScreen.Ctl {
        final BooleanSupplier get;
        final Runnable flip;

        Switch(String var1, BooleanSupplier var2, Runnable var3) {
            super(var1);
            this.get = var2;
            this.flip = var3;
        }

        @Override
        int height() {
            return 22;
        }

        @Override
        void draw(SettingsScreen var1, GuiGraphicsExtractor var2, int var3, int var4, int var5) {
            var2.text(var1.font, this.label, var3, var4 + 5, -724230, true);
            boolean var6 = this.get.getAsBoolean();
            int var7 = var3 + var5 - 24;
            if (var6) {
                GuiUtil.accentRect(var2, var7, var4 + 2, 24, 13, 6);
            } else {
                GuiUtil.roundedRect(var2, var7, var4 + 2, 24, 13, 6, 1090519039);
            }

            GuiUtil.roundedRect(var2, var6 ? var7 + 12 : var7 + 1, var4 + 3, 11, 11, 5, -724230);
        }

        @Override
        boolean press(SettingsScreen var1, double var2, double var4, int var6, int var7, int var8) {
            this.flip.run();
            return false;
        }
    }
}
