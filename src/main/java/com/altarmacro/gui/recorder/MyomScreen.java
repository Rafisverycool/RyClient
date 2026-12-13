package com.altarmacro.gui.recorder;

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
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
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


import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class MyomScreen extends BrowserScreen {
    private static final int TEXT = -593430;
    private static final int MUTED = -5002850;
    private static final int DIM = -8489361;
    private static final int REC = -2075061;
    private static final int GOOD = -7350620;
    private static final int LROW = 30;
    private static final int OPT_H = 16;
    private static final String[] VIEWS = new String[]{"Library", "Settings"};
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);
    private static int view = 0;
    private static String selected;
    private final Ui ui = new Ui();
    private FlatButton moreBtn;
    private static int libScroll;
    private int left;
    private int top;
    private int w;
    private int h;
    private int bodyTop;
    private int bodyBottom;
    private int listX;
    private int listW;
    private EditBox nameBox;
    private FlatButton recordBtn;
    private FlatButton playBtn;
    private FlatButton deleteBtn;
    private boolean deleteArmed;
    private Recorder.Recording roll;
    private String rollName;
    private KeyMapping binding;
    private final List<int[]> fields = new ArrayList<>();
    private List<String> menuOptions;
    private IntConsumer menuPick;
    private int menuX;
    private int menuY;
    private int menuW;
    private int menuCurrent = -1;

    public static void select(String var0) {
        selected = var0;
    }

    public static String routeName() {
        if (selected != null) {
            return selected;
        } else {
            MacroConfig var0 = AltarMacroClient.config();
            return var0 == null ? null : var0.rec.quick;
        }
    }

    public MyomScreen() {
        super(Component.literal("Recorder"), Tabs.Tab.RECORDER);
    }

    private static MacroConfig cfg() {
        return AltarMacroClient.config();
    }

    private static MacroConfig.RecCfg rc() {
        return cfg().rec;
    }

    private int viewX() {
        return this.left + this.w - VIEWS.length * 64 - 10;
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.h = this.height - 36 - 10;
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.bodyTop = this.top + 34;
        this.bodyBottom = this.top + this.h - 8;
        this.fields.clear();
        this.menuOptions = null;
        switch (view) {
            case 0:
                this.initLibrary();
                break;
            default:
                this.initSettings();
        }
    }

    private void setView(int var1) {
        if (var1 != view) {
            view = var1;
            this.binding = null;
            GuiUtil.clickSound();
            this.rebuildWidgets();
        }
    }

    private void openMenu(FlatButton var1, List<String> var2, int var3, IntConsumer var4) {
        this.menuOptions = var2;
        this.menuPick = var4;
        this.menuCurrent = var3;
        this.menuW = Math.max(var1.getWidth(), 140);

        for (String var6 : var2) {
            this.menuW = Math.max(this.menuW, this.font.width(var6) + 24);
        }

        this.menuX = Math.min(var1.getX(), this.left + this.w - this.menuW - 4);
        int var7 = var2.size() * 16 + 6;
        this.menuY = var1.getY() + var1.getHeight() + 2;
        if (this.menuY + var7 > this.height - 4) {
            this.menuY = Math.max(36, var1.getY() - var7 - 2);
        }
    }

    private EditBox field(int var1, int var2, int var3, String var4, String var5, int var6) {
        EditBox var7 = new EditBox(this.font, var1 + 5, var2 + 4, var3 - 8, 10, Component.literal(var4));
        var7.setBordered(false);
        var7.setHint(Component.literal(var4));
        var7.setMaxLength(var6);
        var7.setValue(var5);
        this.fields.add(new int[]{var1, var2, var3, 17});
        return this.addRenderableWidget(var7);
    }

    private void initLibrary() {
        this.listX = this.left + 10;
        this.listW = Math.max(160, Math.min(250, this.w * 2 / 5));
        this.nameBox = this.field(this.listX, this.bodyTop + 4, this.listW - 82, "name (optional)", "", 40);
        this.recordBtn = this.addRenderableWidget(
            FlatButton.builder(Component.literal(""), var1x -> this.toggleRecord())
                .bounds(this.listX + this.listW - 76, this.bodyTop + 3, 76, 19)
                .primary()
                .build()
        );
        int var1 = this.listX + this.listW + 16;
        int var2 = this.bodyTop + 42;
        this.playBtn = this.addRenderableWidget(
            FlatButton.builder(Component.literal("▶ Play"), var1x -> this.play(false)).bounds(var1, var2, 64, 18).primary().build()
        );
        this.addRenderableWidget(FlatButton.builder(Component.literal("⟳ Loop"), var1x -> this.play(true)).bounds(var1 + 68, var2, 64, 18).build());
        this.moreBtn = this.addRenderableWidget(FlatButton.builder(Component.literal("More ▾"), var1x -> {
            if (selected != null) {
                boolean var2x = selected.equals(rc().quick);
                this.openMenu(var1x, List.of("Rename", "Add to scheduler", var2x ? "Remove quick play" : "Set as quick play", "Delete"), -1, var2xxx -> {
                    Minecraft var3 = Minecraft.getInstance();
                    switch (var2xxx) {
                        case 0:
                            var3.gui.setScreen(new RenameRecordingScreen(selected, this));
                            break;
                        case 1:
                            if (Scheduler.running()) {
                                return;
                            }

                            MacroConfig.ScheduleItem var4 = Scheduler.create(Scheduler.Type.RECORDING);
                            var4.arg = selected;
                            cfg().schedule.items.add(var4);
                            cfg().save();
                            Tabs.open(Tabs.Tab.SCHEDULER, AltarMacroClient.macro());
                            break;
                        case 2:
                            rc().quick = var2x ? "" : selected;
                            break;
                        default:
                            this.deleteArmed = true;
                    }
                });
            }
        }).bounds(var1 + 136, var2, 64, 18).build());
        this.deleteBtn = this.addRenderableWidget(FlatButton.builder(Component.literal("Delete it"), var1x -> {
            this.deleteArmed = true;
            this.delete();
        }).bounds(var1 + 204, var2, 70, 18).build());
    }

    private void toggleRecord() {
        Minecraft var1 = Minecraft.getInstance();
        if (!Recorder.recording() && !Recorder.countingDown()) {
            String var2 = this.nameBox.getValue().isBlank() ? Recorder.autoName() : this.nameBox.getValue();
            var1.gui.setScreen(null);
            Recorder.startCountdown(var1, var2);
        } else {
            Recorder.stopAll(var1);
        }
    }

    private void play(boolean var1) {
        Minecraft var2 = Minecraft.getInstance();
        if (Recorder.playing()) {
            Recorder.stopPlayback(var2, true);
        } else if (selected != null) {
            var2.gui.setScreen(null);
            Recorder.play(var2, selected, var1);
        }
    }

    private void delete() {
        if (selected != null) {
            Recorder.delete(selected);
            if (selected.equals(rc().quick)) {
                rc().quick = "";
            }

            selected = null;
            this.roll = null;
            this.deleteArmed = false;
        }
    }

    private int colW() {
        return (this.w - 36) / 2;
    }

    private void initSettings() {
        int var1 = this.left + 12;
        int var2 = this.left + 24 + this.colW();
        int var3 = this.colW();
        int var4 = this.bodyTop + 26;
        this.addRenderableWidget(FlatButton.builder(Component.literal("−"), var0 -> {
            rc().countdown = Math.max(0, rc().countdown - 1);
            cfg().save();
        }).bounds(var1 + var3 - 74, var4, 18, 18).build());
        this.addRenderableWidget(FlatButton.builder(Component.literal("+"), var0 -> {
            rc().countdown = Math.min(10, rc().countdown + 1);
            cfg().save();
        }).bounds(var1 + var3 - 22, var4, 18, 18).build());
        var4 += 26;
        this.toggle(var1 + var3 - 50, var4, () -> rc().camera, () -> rc().camera = !rc().camera);
        this.toggle(var1 + var3 - 50, var4 + 26, () -> rc().hotbar, () -> rc().hotbar = !rc().hotbar);
        this.toggle(var1 + var3 - 50, var4 + 52, () -> rc().menus, () -> rc().menus = !rc().menus);
        this.toggle(var1 + var3 - 50, var4 + 78, () -> rc().chat, () -> rc().chat = !rc().chat);
        int var5 = this.bodyTop + 26;

        for (Entry var7 : AltarMacroClient.myomKeys()) {
            KeyMapping var8 = (KeyMapping)var7.getValue();
            this.addRenderableWidget(FlatButton.builder(Component.literal(this.keyLabel(var8)), var2x -> {
                this.binding = this.binding == var8 ? null : var8;
                this.rebuildWidgets();
            }).bounds(var2 + var3 - 104, var5, 100, 18).build());
            var5 += 26;
        }

        this.addRenderableWidget(
            FlatButton.builder(
                    Component.literal(this.font.plainSubstrByWidth(rc().quick.isBlank() ? "None" : rc().quick, 110) + " ▾"),
                    var1x -> {
                        ArrayList var2x = new ArrayList();
                        var2x.add("None");
                        var2x.addAll(Recorder.names());
                        this.openMenu(
                            var1x,
                            var2x,
                            rc().quick.isBlank() ? 0 : var2x.indexOf(rc().quick),
                            var1xx -> rc().quick = var1xx == 0 ? "" : (String)var2x.get(var1xx)
                        );
                    }
                )
                .bounds(var2 + var3 - 134, var5 + 10, 130, 18)
                .build()
        );
    }

    private String keyLabel(KeyMapping var1) {
        if (this.binding == var1) {
            return "> press a key <";
        } else {
            return var1.isUnbound() ? "Not bound" : var1.getTranslatedKeyMessage().getString();
        }
    }

    private void toggle(int var1, int var2, BooleanSupplier var3, Runnable var4) {
        this.addRenderableWidget(FlatButton.builder(Component.literal(var3.getAsBoolean() ? "On" : "Off"), var2x -> {
            var4.run();
            cfg().save();
            var2x.setMessage(Component.literal(var3.getAsBoolean() ? "On" : "Off"));
        }).bounds(var1, var2, 46, 18).build());
    }

    private void bind(Key var1) {
        KeyMapping var2 = this.binding;
        this.binding = null;
        var2.setKey(var1);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        GuiUtil.clickSound();
        this.rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            double var3 = var1.x();
            double var5 = var1.y();
            if (this.menuOptions == null) {
                if (this.binding != null) {
                    if (var1.button() != 1 && var1.button() != 3) {
                        this.bind(Type.MOUSE.getOrCreate(var1.button()));
                        return true;
                    } else {
                        if (!super.mouseClicked(var1, var2)) {
                            this.binding = null;
                            this.rebuildWidgets();
                        }

                        return true;
                    }
                } else {
                    if (var5 >= this.top + 6 && var5 < this.top + 24) {
                        int var11 = this.viewX();
                        if (var3 >= var11 && var3 < var11 + VIEWS.length * 64) {
                            this.setView((int)((var3 - var11) / 64.0));
                            return true;
                        }
                    }

                    if (view == 0) {
                        if (this.ui.click(var3, var5)) {
                            return true;
                        }

                        if (this.deleteBtn != null && !this.deleteBtn.isMouseOver(var3, var5)) {
                            this.deleteArmed = false;
                        }

                        int var12 = this.bodyTop + 30;
                        if (var3 >= this.listX && var3 < this.listX + this.listW && var5 >= var12 && var5 < this.bodyBottom) {
                            List var13 = Recorder.list();
                            int var14 = (int)((var5 - var12 + libScroll) / 30.0);
                            if (var14 >= 0 && var14 < var13.size()) {
                                GuiUtil.clickSound();
                                selected = ((Recorder.Info)var13.get(var14)).name();
                                if (var2) {
                                    this.play(false);
                                }

                                return true;
                            }
                        }
                    }

                    return super.mouseClicked(var1, var2);
                }
            } else {
                int var7 = (int)((var5 - this.menuY - 3.0) / 16.0);
                boolean var8 = var3 >= this.menuX && var3 < this.menuX + this.menuW && var5 >= this.menuY + 3 && var7 >= 0 && var7 < this.menuOptions.size();
                List var9 = this.menuOptions;
                IntConsumer var10 = this.menuPick;
                this.menuOptions = null;
                if (var8) {
                    GuiUtil.clickSound();
                    var10.accept(var7);
                    cfg().save();
                    this.rebuildWidgets();
                }

                return true;
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (this.binding != null) {
            if (var1.key() == 41) {
                this.bind(InputConstants.UNKNOWN);
            } else {
                this.bind(InputConstants.getKey(var1));
            }

            return true;
        } else if (this.menuOptions != null && var1.key() == 41) {
            this.menuOptions = null;
            return true;
        } else {
            return super.keyPressed(var1);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        if (view == 0) {
            int var9 = Math.max(0, Recorder.list().size() * 30 - (this.bodyBottom - this.bodyTop - 30));
            libScroll = Math.max(0, Math.min(var9, libScroll - (int)Math.signum(var7) * 30));
            return true;
        } else {
            return super.mouseScrolled(var1, var3, var5, var7);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, this.h, 8, Theme.panel(), Theme.edge());
        if (view == 0) {
            GuiUtil.roundedRect(var1, this.listX - 4, this.bodyTop, this.listW + 8, this.bodyBottom - this.bodyTop, 8, 352321535);
        }

        if (view == 1) {
            GuiUtil.roundedRect(var1, this.left + 8, this.bodyTop, this.colW() + 8, this.bodyBottom - this.bodyTop, 8, 352321535);
            GuiUtil.roundedRect(var1, this.left + 20 + this.colW(), this.bodyTop, this.colW() + 8, this.bodyBottom - this.bodyTop, 8, 352321535);
        }

        for (int[] var6 : this.fields) {
            GuiUtil.roundedRect(var1, var6[0], var6[1], var6[2], var6[3], 6, Theme.field());
        }
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        GuiUtil.roundedRect(var1, this.left + 4, this.top + 4, this.w - 8, 22, 6, Theme.header());
        Matrix3x2fStack var5 = var1.pose();
        var5.pushMatrix();
        var5.translate(this.left + 12, this.top + 9);
        var5.scale(1.25F, 1.25F);
        var1.text(this.font, "Recorder", 0, 0, Theme.accent(), true);
        var5.popMatrix();
        int var6 = this.left + 20 + Math.round(this.font.width("Recorder") * 1.25F);
        var1.text(this.font, "record and replay", var6, this.top + 11, -5002850, true);
        String var7 = Recorder.countingDown()
            ? "● starting in " + Recorder.countdownSeconds()
            : (Recorder.recording() ? "● REC " + Recorder.clock(Recorder.recordTicks()) : (Recorder.playing() ? "▶ " + Recorder.playingName() : ""));
        if (!var7.isEmpty()) {
            int var8 = var6 + 8 + this.font.width("record and replay");
            int var9 = this.font.width(var7) + 12;
            boolean var10 = Recorder.recording() || Recorder.countingDown();
            GuiUtil.roundedRect(var1, var8, this.top + 8, var9, 14, 7, var10 ? 1356879435 : Theme.accent(64));
            var1.text(this.font, var7, var8 + 6, this.top + 11, var10 ? -2075061 : -593430, false);
        }

        int var12 = this.viewX();
        GuiUtil.roundedRect(var1, var12, this.top + 7, VIEWS.length * 64, 16, 7, 822083583);

        for (int var13 = 0; var13 < VIEWS.length; var13++) {
            boolean var14 = var13 == view;
            boolean var11 = !var14 && var2 >= var12 + var13 * 64 && var2 < var12 + (var13 + 1) * 64 && var3 >= this.top + 7 && var3 < this.top + 23;
            if (var14) {
                GuiUtil.accentRect(var1, var12 + var13 * 64, this.top + 7, 64, 16, 7);
            } else if (var11) {
                GuiUtil.roundedRect(var1, var12 + var13 * 64, this.top + 7, 64, 16, 7, 553648127);
            }

            var1.text(
                this.font,
                VIEWS[var13],
                var12 + var13 * 64 + (64 - this.font.width(VIEWS[var13])) / 2,
                this.top + 11,
                var14 ? Theme.onAccent() : -593430,
                !var14
            );
        }

        this.ui.begin();
        switch (view) {
            case 0:
                this.drawLibrary(var1, var2, var3);
                break;
            default:
                this.drawSettings(var1, var2, var3);
        }

        this.drawMenu(var1, var2, var3);
    }

    private void drawLibrary(GuiGraphicsExtractor var1, int var2, int var3) {
        List<Recorder.Info> var4 = Recorder.list();
        if (selected == null && !var4.isEmpty()) {
            selected = var4.get(0).name();
        }

        Recorder.Info var5 = null;

        for (Recorder.Info var7 : var4) {
            if (var7.name().equals(selected)) {
                var5 = var7;
            }
        }

        if (var5 == null) {
            selected = null;
        }

        boolean var20 = Recorder.recording() || Recorder.countingDown();
        this.recordBtn.setMessage(Component.literal(var20 ? "■ Stop" : "● Record"));
        this.playBtn.setMessage(Component.literal(Recorder.playing() ? "■ Stop" : "▶ Play"));
        this.deleteBtn.visible = this.deleteArmed && selected != null;
        this.deleteBtn.setMessage(Component.literal("Delete it?"));
        this.moreBtn.visible = this.playBtn.visible = selected != null;
        int var21 = this.bodyTop + 30;
        if (var4.isEmpty()) {
            var1.textWithWordWrap(
                this.font,
                Component.literal("No recordings yet. Hit Record, do your thing, then press your record key or End to stop."),
                this.listX + 4,
                var21 + 6,
                this.listW - 8,
                -5002850,
                true
            );
        }

        var1.enableScissor(this.listX - 4, var21, this.listX + this.listW + 4, this.bodyBottom);
        int var8 = var21 - libScroll;

        for (Recorder.Info var10 : var4) {
            if (var8 + 30 > var21 && var8 < this.bodyBottom) {
                boolean var11 = var10.name().equals(selected);
                boolean var12 = var2 >= this.listX && var2 < this.listX + this.listW && var3 >= var8 && var3 < var8 + 30 && var3 >= var21;
                if (var11) {
                    GuiUtil.roundedRect(var1, this.listX, var8 + 1, this.listW, 27, 7, Theme.active());
                } else if (var12) {
                    GuiUtil.roundedRect(var1, this.listX, var8 + 1, this.listW, 27, 7, 419430399);
                }

                if (var11) {
                    var1.fill(this.listX, var8 + 7, this.listX + 2, var8 + 30 - 8, Theme.accent());
                }

                boolean var13 = Recorder.playing() && Recorder.playingName().equals(var10.name());
                boolean var14 = var10.name().equals(rc().quick);
                GuiUtil.roundedRect(var1, this.listX + 6, var8 + 6, 16, 16, 5, var13 ? Theme.accent() : 587202559);
                var1.text(this.font, var13 ? "▶" : "♪", this.listX + 11, var8 + 10, var13 ? Theme.onAccent() : -5002850, false);
                var1.text(this.font, this.font.plainSubstrByWidth(var10.name(), this.listW - 70), this.listX + 28, var8 + 5, -593430, true);
                String var15 = var10.created() > 0L ? DATE.format(Instant.ofEpochMilli(var10.created()).atZone(ZoneId.systemDefault())) : "";
                var1.text(this.font, (var14 ? "★ " : "") + var15, this.listX + 28, var8 + 16, var14 ? Theme.accent() : -8489361, false);
                String var16 = Recorder.clock(var10.ticks());
                var1.text(this.font, var16, this.listX + this.listW - 6 - this.font.width(var16), var8 + 10, -5002850, false);
            }

            var8 += 30;
        }

        var1.disableScissor();
        int var22 = this.listX + this.listW + 16;
        int var23 = this.left + this.w - 12 - var22;
        if (var5 == null) {
            var1.text(this.font, "Pick a recording on the left, or record a new one.", var22, this.bodyTop + 6, -5002850, true);
        } else {
            Matrix3x2fStack var24 = var1.pose();
            var24.pushMatrix();
            var24.translate(var22, this.bodyTop + 4);
            var24.scale(1.5F, 1.5F);
            var1.text(this.font, this.font.plainSubstrByWidth(var5.name(), (int)(var23 / 1.5F)), 0, 0, -593430, true);
            var24.popMatrix();
            ArrayList<String> var25 = new ArrayList<>();
            var25.add(Recorder.clock(var5.ticks()));
            if (var5.presses() > 0) {
                var25.add(var5.presses() + " presses");
            }

            if (var5.menuClicks() > 0) {
                var25.add(var5.menuClicks() + " menu clicks");
            }

            if (var5.messages() > 0) {
                var25.add(var5.messages() + " messages");
            }

            if (var5.name().equals(rc().quick)) {
                var25.add("★ quick play");
            }

            int var26 = var22;

            for (String var29 : var25) {
                int var31 = this.font.width(var29) + 10;
                if (var26 + var31 > var22 + var23) {
                    break;
                }

                GuiUtil.roundedRect(var1, var26, this.bodyTop + 21, var31, 13, 6, var29.startsWith("★") ? Theme.accent(80) : 486539263);
                var1.text(this.font, var29, var26 + 5, this.bodyTop + 24, var29.startsWith("★") ? -593430 : -5002850, false);
                var26 += var31 + 4;
            }

            int var28 = this.bodyTop + 70;
            this.ui.toggle(var1, "same", var22, var28, rc().sameBlock, () -> {
                rc().sameBlock = !rc().sameBlock;
                cfg().save();
            });
            var1.text(this.font, "Start from same block", var22 + 30, var28 + 3, -593430, false);
            int var30 = var22 + 30 + this.font.width("Start from same block") + 18;
            if (var30 + 110 > var22 + var23) {
                var30 = var22;
                var28 += 18;
            }

            int var32 = var30 == var22 ? var28 : this.bodyTop + 70;
            this.ui.toggle(var1, "route", var30, var32, rc().showRoute, () -> {
                rc().showRoute = !rc().showRoute;
                cfg().save();
            });
            var1.text(this.font, "Show route", var30 + 30, var32 + 3, -593430, false);
            int var17 = Math.max(var28, var32) + 18;
            String var18 = rc().sameBlock
                ? "Walks to where you started recording, then plays."
                : (rc().showRoute ? "The route is drawn from where you stand." : "");
            if (rc().showRoute && var5 != null) {
                Recorder.Recording var19 = var5.name().equals(this.rollName) ? this.roll : null;
                if (var19 != null && !var19.hasStart) {
                    var18 = "Recorded before routes were saved: record it again to see its route.";
                }
            }

            if (!var18.isEmpty()) {
                var1.text(this.font, this.font.plainSubstrByWidth(var18, var23), var22, var17, -8489361, false);
            }

            this.drawRoll(var1, var5, var22, var17 + 16, var23, this.bodyBottom - (var17 + 16));
        }
    }

    private void drawRoll(GuiGraphicsExtractor var1, Recorder.Info var2, int var3, int var4, int var5, int var6) {
        if (var6 >= 40) {
            if (!var2.name().equals(this.rollName)) {
                this.roll = Recorder.load(var2.name());
                this.rollName = var2.name();
            }

            GuiUtil.roundedRect(var1, var3, var4, var5, var6, 8, 352321535);
            var1.text(this.font, "TIMELINE", var3 + 8, var4 + 6, Theme.accent(), true);
            if (this.roll != null && !this.roll.frames.isEmpty() && !this.roll.keys.isEmpty()) {
                byte var7 = 70;
                int var8 = Math.min(this.roll.keys.size(), Math.max(1, (var6 - 24) / 11));
                int var9 = Math.max(6, Math.min(12, (var6 - 24) / var8));
                int var10 = var3 + 8 + var7;
                int var11 = var5 - 16 - var7;
                int var12 = this.roll.frames.size();

                for (int var13 = 0; var13 < var8; var13++) {
                    int var14 = var4 + 20 + var13 * var9;
                    var1.text(
                        this.font,
                        this.font.plainSubstrByWidth(Component.translatable(this.roll.keys.get(var13)).getString(), var7 - 4),
                        var3 + 8,
                        var14 + (var9 - 8) / 2,
                        -5002850,
                        false
                    );
                    var1.fill(var10, var14 + var9 / 2, var10 + var11, var14 + var9 / 2 + 1, 352321535);
                    int var15 = Theme.hsvArgb(Theme.hue() + var13 * 47.0F, 0.55F, 0.95F);
                    int var16 = -1;

                    for (int var17 = 0; var17 <= var12; var17++) {
                        boolean var18 = false;
                        if (var17 < var12) {
                            int[] var19 = this.roll.frames.get(var17).d;
                            if (var19 != null) {
                                for (int var23 : var19) {
                                    if (var23 == var13) {
                                        var18 = true;
                                        break;
                                    }
                                }
                            }
                        }

                        if (var18 && var16 < 0) {
                            var16 = var17;
                        }

                        if (!var18 && var16 >= 0) {
                            int var26 = var10 + (int)((long)var16 * var11 / var12);
                            int var28 = Math.max(var26 + 1, var10 + (int)((long)var17 * var11 / var12));
                            var1.fill(var26, var14 + 2, var28, var14 + var9 - 2, var15);
                            var16 = -1;
                        }

                        if (var17 < var12 && this.roll.frames.get(var17).c != null) {
                            for (int var31 : this.roll.frames.get(var17).c) {
                                if (var31 == var13) {
                                    int var32 = var10 + (int)((long)var17 * var11 / var12);
                                    var1.fill(var32, var14, var32 + 1, var14 + var9, -1);
                                }
                            }
                        }
                    }
                }

                if (this.roll.keys.size() > var8) {
                    var1.text(this.font, "+" + (this.roll.keys.size() - var8) + " more", var3 + 8, var4 + var6 - 11, -5002850, false);
                }

                if (Recorder.playing() && Recorder.playingName().equals(var2.name())) {
                    int var24 = var10 + (int)((long)Recorder.playPos() * var11 / Math.max(1, var12));
                    var1.fill(var24, var4 + 18, var24 + 1, var4 + var6 - 4, -2075061);
                }

                String var25 = Recorder.clock(var12);
                var1.text(this.font, "0:00", var10, var4 + 6, -8489361, false);
                var1.text(this.font, var25, var10 + var11 - this.font.width(var25), var4 + 6, -8489361, false);
            } else {
                var1.text(this.font, "Nothing held in this one.", var3 + 8, var4 + 20, -5002850, false);
            }
        }
    }

    private void drawSettings(GuiGraphicsExtractor var1, int var2, int var3) {
        int var4 = this.left + 14;
        int var5 = this.left + 26 + this.colW();
        int var6 = this.colW();
        var1.text(this.font, "RECORDING", var4, this.bodyTop + 8, Theme.accent(), true);
        int var7 = this.bodyTop + 26;
        var1.text(this.font, "Countdown before recording", var4, var7 + 5, -593430, true);
        String var8 = rc().countdown == 0 ? "none" : rc().countdown + "s";
        var1.text(this.font, var8, this.left + 12 + var6 - 39 - this.font.width(var8) / 2, var7 + 5, Theme.accent(), true);
        var7 += 26;
        String[][] var9 = new String[][]{
            {"Camera (where you look)", "turn off to replay keys only, keeping your own aim"},
            {"Hotbar slot", "which slot you're holding"},
            {"Menu clicks", "clicks in chests / GUIs"},
            {"Chat & commands", "what you type"}
        };

        for (String[] var13 : var9) {
            var1.text(this.font, var13[0], var4, var7 + 1, -593430, true);
            var1.text(this.font, this.font.plainSubstrByWidth(var13[1], var6 - 62), var4, var7 + 11, -8489361, false);
            var7 += 26;
        }

        var1.textWithWordWrap(
            this.font,
            Component.literal("These apply to new recordings. Old ones replay the way they were recorded."),
            var4,
            var7 + 6,
            var6 - 8,
            -8489361,
            false
        );
        var1.text(this.font, "KEYS", var5, this.bodyTop + 8, Theme.accent(), true);
        int var15 = this.bodyTop + 26;

        for (Entry var18 : AltarMacroClient.myomKeys()) {
            var1.text(this.font, (String)var18.getKey(), var5, var15 + 5, this.binding == var18.getValue() ? Theme.accent() : -593430, true);
            var15 += 26;
        }

        var1.text(this.font, "Quick play plays", var5, var15 + 15, -593430, true);
        String var17 = this.binding != null
            ? "Press a key or a side mouse button. Esc unbinds it, a click cancels."
            : "Click a key to change it. They're the same as in Options → Controls.";
        var1.textWithWordWrap(this.font, Component.literal(var17), var5, var15 + 40, var6 - 8, this.binding != null ? Theme.accent() : -8489361, false);
    }

    private void drawMenu(GuiGraphicsExtractor var1, int var2, int var3) {
        if (this.menuOptions != null) {
            var1.nextStratum();
            int var4 = this.menuOptions.size() * 16 + 6;
            GuiUtil.roundedPanel(var1, this.menuX, this.menuY, this.menuW, var4, 6, Theme.toolbar(), Theme.edge());

            for (int var5 = 0; var5 < this.menuOptions.size(); var5++) {
                int var6 = this.menuY + 3 + var5 * 16;
                boolean var7 = var2 >= this.menuX && var2 < this.menuX + this.menuW && var3 >= var6 && var3 < var6 + 16;
                if (var7) {
                    GuiUtil.roundedRect(var1, this.menuX + 3, var6, this.menuW - 6, 16, 4, Theme.accent(64));
                }

                String var8 = (var5 == this.menuCurrent ? "✓ " : "") + this.menuOptions.get(var5);
                var1.text(
                    this.font,
                    this.font.plainSubstrByWidth(var8, this.menuW - 14),
                    this.menuX + 8,
                    var6 + 4,
                    var5 == this.menuCurrent ? Theme.accent() : -593430,
                    false
                );
            }
        }
    }
}
