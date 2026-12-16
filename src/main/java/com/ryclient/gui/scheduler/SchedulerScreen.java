package com.ryclient.gui.scheduler;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import com.ryclient.recorder.RecordingFiles;
import com.ryclient.scheduler.Scheduler;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class SchedulerScreen extends BrowserScreen {
    private static final int ROW = 30;
    private static final int[] REPEATS = new int[]{1, 2, 3, 5, 10, 0};
    private static final List<String> REPEAT_NAMES = List.of("Once", "2 times", "3 times", "5 times", "10 times", "Forever");
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private int listTop;
    private int listBottom;
    private int scroll;
    private String editId;
    private final StringBuilder buf = new StringBuilder();
    private Consumer<String> commit;
    private List<String> menu;
    private IntConsumer menuPick;
    private int menuX;
    private int menuY;
    private int menuW;
    private int menuScroll;
    private boolean binding;
    private long clearAsked;

    public SchedulerScreen() {
        super(Component.literal("Scheduler"), Tabs.Tab.SCHEDULER);
    }

    private static MacroConfig.ScheduleCfg cfg() {
        return RyClient.config().schedule;
    }

    private static void save() {
        RyClient.config().save();
    }

    @Override
    protected void init() {
        this.w = Math.min(760, Tabs.contentW(this.width));
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.listTop = this.top + 82;
        this.listBottom = this.height - 42;
        this.menu = null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        BrowserScreen.background(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        Minecraft var5 = Minecraft.getInstance();
        List var6 = cfg().items;
        boolean var7 = Scheduler.running();
        int var8 = this.menu != null ? -1000 : var2;
        int var9 = this.menu != null ? -1000 : var3;
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        var1.text(this.font, "Scheduler", this.left + 12, this.top + 11, -724230, false);
        String var10 = var7 ? Scheduler.status() : summary(var6);
        int var11 = this.left + 22 + this.font.width("Scheduler");
        var1.text(this.font, this.font.plainSubstrByWidth(var10, this.w - (var11 - this.left) - 12), var11, this.top + 11, var7 ? -11870592 : -6382936, false);
        this.breaks(var1, var8, var9);
        GuiUtil.roundedPanel(var1, this.left, this.top + 62, this.w, this.height - this.top - 72, 9, Theme.panel(), 553648127);
        int var12 = this.left + this.w - 66;
        int var13 = var12 - 70;
        int var14 = var13 - 80;
        int var15 = Math.min(130, this.w / 4);
        int var16 = this.left + 28 + var15 + 6;
        int var17 = var14 - var16 - 8;
        var1.text(this.font, "ACTION", this.left + 28, this.top + 70, -8948865, false);
        var1.text(this.font, "RUN FOR", var14, this.top + 70, -8948865, false);
        var1.text(this.font, "THEN PAUSE", var13, this.top + 70, -8948865, false);
        var1.enableScissor(this.left, this.listTop, this.left + this.w, this.listBottom);
        this.ui.clip(this.listTop, this.listBottom);
        this.scroll = Math.clamp((long)this.scroll, 0, this.maxScroll());
        if (var6.isEmpty()) {
            var1.text(this.font, "Nothing scheduled yet. Add an action below.", this.left + 14, this.listTop + 10, -6382936, false);
        }

        for (int var18 = 0; var18 < var6.size(); var18++) {
            int var19 = this.listTop + var18 * 30 - this.scroll;
            if (var19 + 30 >= this.listTop && var19 <= this.listBottom) {
                this.row(var1, var18, var6, var19, var8, var9, var15, var16, var17, var14, var13, var12);
            }
        }

        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var21 = this.listBottom - this.listTop;
            int var23 = Math.max(20, var21 * var21 / (var6.size() * 30));
            GuiUtil.roundedRect(var1, this.left + this.w - 5, this.listTop + (var21 - var23) * this.scroll / this.maxScroll(), 3, var23, 1, 1358954495);
        }

        int var22 = this.height - 34;
        this.ui.button(var1, this.font, "add", "+ Add action", this.left + 10, var22, 90, 18, var8, var9, false, () -> {
            if (!locked()) {
                this.openMenu(this.left + 10, var22, 130, types(), var2xx -> {
                    var6.add(Scheduler.create(Scheduler.Type.values()[var2xx]));
                    this.scroll = this.maxScroll();
                });
            }
        });
        int var24 = 0;

        for (int var20 = 0; var20 < REPEATS.length; var20++) {
            if (REPEATS[var20] == cfg().repeat) {
                var24 = var20;
            }
        }

        this.ui.button(var1, this.font, "repeat", "Repeat: " + REPEAT_NAMES.get(var24) + " ▾", this.left + 106, var22, 120, 18, var8, var9, false, () -> {
            if (!locked()) {
                this.openMenu(this.left + 106, var22, 120, REPEAT_NAMES, var0 -> cfg().repeat = REPEATS[var0]);
            }
        });
        if (this.w > 470) {
            this.ui
                .button(
                    var1,
                    this.font,
                    "key",
                    this.binding ? "Press a key" : "Key: " + (key().isUnbound() ? "none" : key().getTranslatedKeyMessage().getString()),
                    this.left + 232,
                    var22,
                    76,
                    18,
                    var8,
                    var9,
                    false,
                    () -> this.binding = true
                );
        }

        if (this.w > 530) {
            this.ui
                .button(
                    var1,
                    this.font,
                    "clear",
                    System.currentTimeMillis() - this.clearAsked < 3000L ? "Sure?" : "Clear",
                    this.left + 314,
                    var22,
                    46,
                    18,
                    var8,
                    var9,
                    false,
                    () -> {
                        if (!locked()) {
                            if (System.currentTimeMillis() - this.clearAsked >= 3000L) {
                                this.clearAsked = System.currentTimeMillis();
                            } else {
                                this.clearAsked = 0L;
                                var6.clear();
                                save();
                            }
                        }
                    }
                );
        }

        if (var7) {
            this.ui.button(var1, this.font, "skip", "Next", this.left + this.w - 160, var22, 50, 18, var8, var9, false, () -> Scheduler.skip(var5));
        } else if (this.w > 700) {
            String var25 = "Times: 1h 30m, 45m, 90s. Recordings also 3x";
            var1.text(this.font, var25, this.left + this.w - 112 - this.font.width(var25), var22 + 5, -6382936, false);
        }

        this.ui.button(var1, this.font, "go", var7 ? "Stop" : "Start", this.left + this.w - 104, var22, 94, 18, var8, var9, !var7, () -> {
            if (Scheduler.running()) {
                Scheduler.stop(var5, "stopped.");
            } else {
                Scheduler.start(var5);
                var5.gui.setScreen(null);
            }
        });
        if (this.menu != null) {
            this.drawMenu(var1, var2, var3);
        }
    }

    private static KeyMapping key() {
        return RyClient.schedulerKey();
    }

    private void breaks(GuiGraphicsExtractor var1, int var2, int var3) {
        MacroConfig.ScheduleCfg var4 = cfg();
        int var5 = this.top + 34;
        int var6 = var5 + 4;
        int var7 = this.left + 12;
        GuiUtil.roundedPanel(var1, this.left, var5, this.w, 24, 9, Theme.panel(), 553648127);
        this.ui.toggle(var1, "breaks", var7, var6 + 1, var4.breaks, () -> {
            var4.breaks = !var4.breaks;
            save();
        });
        var7 = this.label(var1, "Disconnect after", var7 + 30, var6);
        this.field(var1, "brAfter", Scheduler.time(var4.breakAfter), "3h", var7, var6, 54, var2, var3, var1x -> {
            if (Scheduler.parse(var1x) >= 60) {
                var4.breakAfter = Scheduler.parse(var1x);
            }
        });
        var7 = this.label(var1, "for", var7 + 60, var6);
        this.field(var1, "brFor", Scheduler.time(var4.breakFor), "30m", var7, var6, 54, var2, var3, var1x -> {
            if (Scheduler.parse(var1x) >= 10) {
                var4.breakFor = Scheduler.parse(var1x);
            }
        });
        var7 = this.label(var1, this.w > 470 ? "then rejoin and run" : "then", var7 + 60, var6);
        this.field(
            var1,
            "brCmd",
            var4.joinCommand,
            "nothing",
            var7,
            var6,
            Math.min(150, this.left + this.w - 10 - var7),
            var2,
            var3,
            var1x -> var4.joinCommand = var1x.trim()
        );
    }

    private int label(GuiGraphicsExtractor var1, String var2, int var3, int var4) {
        var1.text(this.font, var2, var3, var4 + 4, -724230, false);
        return var3 + this.font.width(var2) + 6;
    }

    private void row(
        GuiGraphicsExtractor var1,
        int var2,
        List<MacroConfig.ScheduleItem> var3,
        int var4,
        int var5,
        int var6,
        int var7,
        int var8,
        int var9,
        int var10,
        int var11,
        int var12
    ) {
        MacroConfig.ScheduleItem var13 = var3.get(var2);
        Scheduler.Type var14 = Scheduler.type(var13);
        Ui.card(var1, this.left + 6, var4, this.w - 12, 26);
        if (Scheduler.index() == var2) {
            var1.fill(this.left + 8, var4 + 5, this.left + 10, var4 + 30 - 9, -11870592);
        }

        int var15 = var4 + 5;
        var1.text(this.font, String.valueOf(var2 + 1), this.left + 14, var15 + 4, -6382936, false);
        this.ui.button(var1, this.font, "type" + var2, var14.title + " ▾", this.left + 28, var15, var7, 16, var5, var6, false, () -> {
            if (!locked()) {
                this.openMenu(this.left + 28, var15 + 17, var7, types(), var1xx -> {
                    MacroConfig.ScheduleItem var2xx = Scheduler.create(Scheduler.Type.values()[var1xx]);
                    var13.type = var2xx.type;
                    var13.run = var2xx.run;
                    var13.pause = var2xx.pause;
                    var13.times = 0;
                    var13.arg = "";
                });
            }
        });
        // island to warp to first (Mining islands, Foraging islands...): a small button, the rest of the row after it
        List<String> isl = Scheduler.islands(var14);
        int off = 0;
        if (!isl.isEmpty() && var9 > 150) {
            int iw = 96;
            String il = var13.island == null || var13.island.isBlank() ? "Stay here" : var13.island;
            int bx = var8;
            this.ui.button(var1, this.font, "isl" + var2, this.font.plainSubstrByWidth(il, iw - 16) + " \u25be", bx, var15, iw, 16, var5, var6, false, () -> {
                if (!locked()) {
                    this.openMenu(bx, var15 + 17, 130, isl, k -> var13.island = k == 0 ? "" : isl.get(k));
                }
            });
            off = iw + 4;
        }
        final int ax = var8 + off;
        final int aw = var9 - off;
        if (var14 == Scheduler.Type.RECORDING) {
            this.ui
                .button(
                    var1, this.font, "arg" + var2, var13.arg.isEmpty() ? "Pick a recording ▾" : var13.arg, ax, var15, aw, 16, var5, var6, false, () -> {
                        List var5x = RecordingFiles.names();
                        if (!locked() && !var5x.isEmpty()) {
                            this.openMenu(ax, var15 + 17, aw, var5x, var2xx -> var13.arg = (String)var5x.get(var2xx));
                        }
                    }
                );
        } else if (var14 == Scheduler.Type.COMMAND) {
            this.field(var1, "arg" + var2, var13.arg, "/warp ...", ax, var15, aw, var5, var6, var1x -> var13.arg = var1x.trim());
        } else if (var14.module != null && RyClient.config().moduleOn(var14.module) && !Scheduler.modes(var14).isEmpty()) {
            String var17 = Scheduler.problem(var13);
            this.ui
                .button(
                    var1,
                    this.font,
                    "arg" + var2,
                    this.font.plainSubstrByWidth(var17 != null && var17.endsWith("gone") ? var17 : Scheduler.mode(var13), aw - 20) + " ▾",
                    ax,
                    var15,
                    aw,
                    16,
                    var5,
                    var6,
                    false,
                    () -> {
                        List var6x = Scheduler.modes(var14);
                        if (!locked()) {
                            this.openMenu(ax, var15 + 17, aw, var6x, var2xx -> var13.arg = var2xx == 0 ? "" : (String)var6x.get(var2xx));
                        }
                    }
                );
        } else {
            String var16 = Scheduler.problem(var13);
            if (var16 != null) {
                var1.text(this.font, this.font.plainSubstrByWidth(var16, aw), ax, var15 + 4, -495247, false);
            }
        }

        if (var14 == Scheduler.Type.COMMAND) {
            var1.text(this.font, "-", var10 + 4, var15 + 4, -6382936, false);
        } else {
            this.field(
                var1,
                "run" + var2,
                Scheduler.amount(var13),
                Scheduler.needsTime(var14)
                    ? "set a time"
                    : (var14 == Scheduler.Type.RECORDING ? "once" : (var14 == Scheduler.Type.UNPARK ? "all orders" : "until done")),
                var10,
                var15,
                74,
                var5,
                var6,
                var1x -> Scheduler.amount(var13, var1x)
            );
        }

        this.field(var1, "pause" + var2, var13.pause > 0 ? Scheduler.time(var13.pause) : "", "none", var11, var15, 64, var5, var6, var1x -> {
            int var2x = Scheduler.parse(var1x);
            if (var2x >= 0) {
                var13.pause = var2x;
            }
        });
        this.ui.button(var1, this.font, "up" + var2, "↑", var12, var15, 16, 16, var5, var6, false, () -> this.move(var2, -1));
        this.ui.button(var1, this.font, "dn" + var2, "↓", var12 + 18, var15, 16, 16, var5, var6, false, () -> this.move(var2, 1));
        this.ui.button(var1, this.font, "del" + var2, "✕", var12 + 36, var15, 16, 16, var5, var6, false, () -> {
            if (!locked()) {
                var3.remove(var13);
                save();
            }
        });
    }

    private static String summary(List<MacroConfig.ScheduleItem> var0) {
        long var1 = 0L;
        boolean var3 = false;

        for (MacroConfig.ScheduleItem var5 : var0) {
            var1 += var5.pause + var5.run;
            var3 |= var5.run <= 0 && Scheduler.type(var5) != Scheduler.Type.COMMAND;
        }

        return var0.isEmpty()
            ? "Run actions one after another, each for its own time"
            : var0.size()
                + " action"
                + (var0.size() == 1 ? "" : "s")
                + ", "
                + Scheduler.time(var1)
                + (var3 ? " plus the ones that run until done" : "")
                + " per round";
    }

    private static List<String> types() {
        return Arrays.stream(Scheduler.Type.values()).map(var0 -> var0.group + "  \u203a  " + var0.title).toList();
    }

    private static boolean locked() {
        return Scheduler.running();
    }

    private void move(int var1, int var2) {
        int var3 = var1 + var2;
        if (!locked() && var3 >= 0 && var3 < cfg().items.size()) {
            Collections.swap(cfg().items, var1, var3);
            save();
        }
    }

    private int maxScroll() {
        return Math.max(0, cfg().items.size() * 30 - (this.listBottom - this.listTop));
    }

    private void field(
        GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, int var6, int var7, int var8, int var9, Consumer<String> var10
    ) {
        boolean var11 = var2.equals(this.editId);
        GuiUtil.roundedRect(var1, var5, var6, var7, 16, 5, var11 ? Theme.accent() : (Ui.in(var8, var9, var5, var6, var7, 16) ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var5 + 1, var6 + 1, var7 - 2, 14, 4, Theme.field());
        String var12 = var11 ? this.buf.toString() : var3;
        String var13 = this.font.plainSubstrByWidth(var12, var7 - 12, var11);
        if (var12.isEmpty() && !var11) {
            var1.text(this.font, this.font.plainSubstrByWidth(var4, var7 - 8), var5 + 5, var6 + 4, -8948865, false);
        } else {
            var1.text(this.font, var13, var5 + 5, var6 + 4, -724230, false);
        }

        if (var11 && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(var5 + 6 + this.font.width(var13), var6 + 3, var5 + 7 + this.font.width(var13), var6 + 13, -724230);
        }

        this.ui.hit(var5, var6, var7, 16, () -> {
            if (!locked()) {
                this.editId = var2;
                this.commit = var10;
                this.buf.setLength(0);
                this.buf.append(var3);
                GuiUtil.textInput(this, true);
            }
        });
    }

    private void endEdit(boolean var1) {
        if (this.editId != null) {
            this.editId = null;
            GuiUtil.textInput(this, false);
            if (var1 && !locked()) {
                this.commit.accept(this.buf.toString());
                save();
            }

            this.commit = null;
        }
    }

    private void openMenu(int var1, int var2, int var3, List<String> var4, IntConsumer var5) {
        this.menu = var4;
        this.menuPick = var5;
        this.menuW = Math.max(var3, 110);
        this.menuX = var1;
        this.menuScroll = 0;
        int var6 = this.menuRows() * 15 + 6;
        this.menuY = Math.max(36, var2 + var6 > this.height - 6 ? var2 - var6 - 2 : var2);
    }

    private int menuRows() {
        return Math.min(this.menu.size(), Math.max(3, (this.height - 36 - 60) / 15));
    }

    private void drawMenu(GuiGraphicsExtractor var1, int var2, int var3) {
        var1.nextStratum();
        this.ui.hit(0, 0, this.width, this.height, () -> this.menu = null);
        int var4 = this.menuRows();
        GuiUtil.roundedPanel(var1, this.menuX, this.menuY, this.menuW, var4 * 15 + 6, 6, 0xFF000000 | Theme.toolbar() & 16777215, 1090519039);

        for (int var5 = 0; var5 < var4; var5++) {
            int var6 = var5 + this.menuScroll;
            int var7 = this.menuY + 3 + var5 * 15;
            if (Ui.in(var2, var3, this.menuX, var7, this.menuW, 15)) {
                GuiUtil.roundedRect(var1, this.menuX + 3, var7, this.menuW - 6, 15, 4, Theme.accent(80));
            }

            var1.text(this.font, this.font.plainSubstrByWidth(this.menu.get(var6), this.menuW - 14), this.menuX + 8, var7 + 4, -724230, false);
            this.ui.hit(this.menuX, var7, this.menuW, 15, () -> {
                IntConsumer var2x = this.menuPick;
                this.menu = null;
                var2x.accept(var6);
                save();
            });
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        this.endEdit(true);
        this.binding = false;
        if (this.menu == null && Tabs.click(var1.x(), var1.y(), this.tab, RyClient.macro())) {
            return true;
        } else {
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        int var9 = (int)Math.signum(var7);
        if (this.menu != null) {
            this.menuScroll = Math.clamp((long)(this.menuScroll - var9), 0, this.menu.size() - this.menuRows());
        } else {
            this.scroll = Math.clamp((long)(this.scroll - var9 * 30), 0, this.maxScroll());
        }

        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        if (this.editId == null) {
            return super.charTyped(var1);
        } else {
            if (var1.isAllowedChatCharacter() && this.buf.length() < 200) {
                this.buf.append(var1.codepointAsString());
            }

            return true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        int var2 = var1.key();
        if (this.binding) {
            this.binding = false;
            key().setKey(var2 == 41 ? InputConstants.UNKNOWN : InputConstants.getKey(var1));
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
            return true;
        } else if (this.editId == null) {
            if (this.menu != null && var2 == 41) {
                this.menu = null;
                return true;
            } else {
                return super.keyPressed(var1);
            }
        } else {
            if (var2 == 41) {
                this.endEdit(false);
            } else if (var2 == 40 || var2 == 88) {
                this.endEdit(true);
            } else if (var2 == 42) {
                this.buf.setLength(var1.hasControlDown() ? 0 : Math.max(0, this.buf.length() - 1));
            } else if (var2 == 25 && var1.hasControlDown()) {
                this.buf.append(Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\r\\n]", " "));
                if (this.buf.length() > 200) {
                    this.buf.setLength(200);
                }
            }

            return true;
        }
    }

    @Override
    public void removed() {
        this.endEdit(true);
        super.removed();
    }
}
