package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.ColorPicker;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.MenuStyles;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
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

/** Shared state and widgets for the Dungeons screen. */
public abstract class DungeonsScreenBase extends BrowserScreen {
    DungeonsScreenBase(Component title, Tabs.Tab tab) {
        super(title, tab);
    }

    final Ui ui = new Ui();
    int left;
    int top;
    int w;
    int h;
    int catW;
    int cx;
    int cw;
    int viewTop;
    int viewBottom;
    int scroll;
    int contentH;
    static final String[] SECTIONS = new String[]{"Wardrobe Swapper", "Loadout Swapper", "Leap Menu", "Equipment Menu", "Pets Menu", "Dungeon ESP", "M7"};
    static final String[] FEATURES = new String[]{"fWd", "fLd", "fLeap", "fEq", "fPet", "fDEsp", "fM7"};
    final int[] sectionY = new int[SECTIONS.length];
    int pmx;
    int pmy;
    int clipTop;
    int clipBot;
    final Map<String, Integer> foldH = new HashMap<>();
    MacroConfig.LdBind ldAfterKey;
    String[] segModes;
    String segLabel;
    IntSupplier segGet;
    IntConsumer segSet;
    int dragX;
    int dragW;
    int[] dragRange;
    IntConsumer dragSet;
    String editId;
    final StringBuilder editBuf = new StringBuilder();
    IntConsumer editSet;
    int[] editRange;
    double clickX;
    boolean textOn;
    Consumer<String> editText;
    boolean listDrop;
    ColorPicker picker;
    static final Set<String> OPEN = new HashSet<>();
    String listening;
    IntConsumer listenSet;
    MacroConfig.WdBind linkAfterKey;
    String copiedNote;
    long copiedAt;

    int fold(GuiGraphicsExtractor var1, String var2, String var3, String var4, boolean var5, int var6, DungeonsScreen.Body var7) {
        float var8 = this.ui.ease("dd:" + var2, OPEN.contains(var2) ? 1.0F : 0.0F);
        int var9 = this.foldH.getOrDefault(var2, 0);
        int var10 = 26 + Math.round((var9 + 4) * var8);
        Ui.card(var1, this.cx, var6, this.cw, var10);
        MenuLookPage.dropHeader((DungeonsScreen) this, var1, var2, var3, var6, this.pmx, this.pmy);
        if (var4 != null) {
            int var11 = this.font.width(var4) + 10;
            int var12 = this.cx + this.cw - 26 - var11;
            GuiUtil.roundedRect(var1, var12, var6 + 6, var11, 14, 7, var5 ? Theme.accent(96) : 419430399);
            var1.text(this.font, var4, var12 + 5, var6 + 9, var5 ? -724230 : -6382936, false);
        }

        if (var8 < 0.01F) {
            return var6 + var10;
        } else {
            int var16 = this.clipTop;
            int var17 = this.clipBot;
            this.clipTop = Math.max(var16, var6 + 26);
            this.clipBot = Math.max(this.clipTop, Math.min(var17, var6 + var10));
            var1.enableScissor(this.cx, this.clipTop, this.cx + this.cw, this.clipBot);
            this.ui.clip(this.clipTop, this.clipBot);
            int var13 = this.cx;
            int var14 = this.cw;
            this.cx += 8;
            this.cw -= 16;
            int var15 = var7.draw(var6 + 28);
            this.cx = var13;
            this.cw = var14;
            this.foldH.put(var2, var15 - (var6 + 28));
            var1.disableScissor();
            this.clipTop = var16;
            this.clipBot = var17;
            this.ui.clip(var16, var17);
            return var6 + var10;
        }
    }

    static int snap(int[] var0, double var1) {
        var1 = Math.max(0.0, Math.min(1.0, var1));
        int var3 = var0[0] + (int)Math.round(var1 * (var0[1] - var0[0]) / var0[2]) * var0[2];
        return Math.max(var0[0], Math.min(var0[1], var3));
    }

    void dragTo(double var1) {
        if (this.dragSet != null) {
            this.dragSet.accept(snap(this.dragRange, (var1 - this.dragX) / Math.max(1, this.dragW)));
        }
    }

    void commitEdit() {
        if (this.editId != null) {
            if (this.editText != null) {
                String var3 = this.editBuf.toString().trim();
                if (!var3.isEmpty()) {
                    this.editText.accept(var3);
                }

                save();
                this.editId = null;
                this.editText = null;
            } else {
                try {
                    int var1 = Integer.parseInt(this.editBuf.toString().trim());
                    this.editSet.accept(Math.max(this.editRange[0], Math.min(this.editRange[1], var1)));
                    save();
                } catch (NumberFormatException var2) {
                }

                this.editId = null;
            }
        }
    }

    void slider(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, IntSupplier var6, IntConsumer var7, int[] var8, String var9) {
        int var10 = var6.getAsInt();
        int var11 = this.cx + Math.max(120, this.cw * 2 / 5);
        int var12 = this.cx + this.cw - 64 - var11;
        float var13 = (float)(var10 - var8[0]) / Math.max(1, var8[1] - var8[0]);
        boolean var14 = this.dragSet == var7;
        boolean var15 = Ui.in(var4, var5, var11 - 4, var3, var12 + 8, 15) || var14;
        float var16 = this.ui.ease(var2 + "h", var15 ? 1.0F : 0.0F);
        GuiUtil.roundedRect(var1, var11, var3 + 6, var12, 4, 2, 687865855);
        int var17 = var11 + Math.round(var13 * var12);
        if (var17 > var11) {
            GuiUtil.roundedRect(var1, var11, var3 + 6, var17 - var11, 4, 2, Theme.accent());
        }

        int var18 = 4 + Math.round(var16);
        GuiUtil.roundedRect(var1, var17 - var18, var3 + 8 - var18, var18 * 2, var18 * 2, var18, -724488);
        this.ui.hit(var11 - 4, var3, var12 + 8, 15, () -> {
            this.dragX = var11;
            this.dragW = var12;
            this.dragRange = var8;
            this.dragSet = var7;
            this.dragTo(this.clickX);
        });
        int var19 = this.cx + this.cw - 52;
        byte var20 = 42;
        boolean var21 = var2.equals(this.editId);
        boolean var22 = Ui.in(var4, var5, var19, var3, var20, 15);
        GuiUtil.roundedRect(var1, var19, var3, var20, 15, 5, var21 ? Theme.accent() : (var22 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var19 + 1, var3 + 1, var20 - 2, 13, 4, Theme.field());
        String var23 = var21 ? this.editBuf.toString() : var10 + var9;
        int var24 = this.font.width(var23);
        int var25 = var19 + (var20 - var24) / 2;
        var1.text(this.font, var23, var25, var3 + 4, -724230, false);
        if (var21 && System.currentTimeMillis() / 500L % 2L == 0L) {
            var1.fill(var25 + var24 + 1, var3 + 3, var25 + var24 + 2, var3 + 12, -724230);
        }

        this.ui.hit(var19, var3, var20, 15, () -> {
            this.editId = var2;
            this.editBuf.setLength(0);
            this.editBuf.append(var10);
            this.editSet = var7;
            this.editRange = var8;
            this.editText = null;
        });
    }

    static int shown(String var0, int var1, IntSupplier var2) {
        return MenuStyles.color(var0, var1, var2.getAsInt());
    }

    static MacroConfig cfgAll() {
        return RyClient.config();
    }

    static MacroConfig.DungeonsCfg cfg() {
        return cfgAll().dungeons;
    }

    static void save() {
        cfgAll().save();
    }

    int maxScroll() {
        return Math.max(0, this.contentH + 10 - (this.viewBottom - this.viewTop));
    }

    int toggleCard(GuiGraphicsExtractor var1, String var2, String var3, String var4, int var5, boolean var6, Runnable var7) {
        Ui.card(var1, this.cx, var5, this.cw, 36);
        Ui.label(var1, this.font, var3, var4, this.cx + 10, var5 + 7, this.cw - 60);
        this.ui.toggle(var1, var2, this.cx + this.cw - 36, var5 + 12, var6, var7);
        return var5 + 40;
    }

    void copyPaste(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5) {
        boolean var6 = MenuStyles.canPaste(var2);
        int var7 = this.cx + this.cw - 86;
        int var8 = var7 - 80;
        this.ui.button(var1, this.font, var2 + "Copy", "Copy look", var8, var3 + 8, 74, 16, var4, var5, false, () -> {
            MenuStyles.copyLook(var2);
            this.copiedNote = var2;
            this.copiedAt = System.currentTimeMillis();
        });
        if (var6) {
            this.ui.button(var1, this.font, var2 + "Paste", "Paste look", var7, var3 + 8, 76, 16, var4, var5, true, () -> {
                MenuStyles.pasteLook(var2);
                this.copiedNote = var2;
                this.copiedAt = System.currentTimeMillis();
            });
            if (Ui.in(var4, var5, var7, var3 + 8, 76, 16)) {
                String var9 = "from the " + MenuStyles.name(MenuStyles.copiedFrom());
                var1.text(this.font, var9, var7 + 76 - this.font.width(var9), var3 + 26, -6382936, false);
            }
        }

        if (var2.equals(this.copiedNote) && System.currentTimeMillis() - this.copiedAt < 1500L) {
            String var10 = MenuStyles.copiedFrom() != null && !MenuStyles.copiedFrom().equals(var2) ? "Pasted" : "Copied";
            var1.text(this.font, var10, var8 - 8 - this.font.width(var10), var3 + 12, Theme.accent(), false);
        }
    }

    void openPicker(String var1, int var2, int var3, IntSupplier var4, IntConsumer var5) {
        int var6 = Math.min(var2, this.width - 150 - 12);
        int var7 = Math.min(var3, this.height - 196 - 12);
        this.picker = new ColorPicker(var1, var6, var7, var4, var5);
    }

    void dropUnfinished() {
        if (this.linkAfterKey != null && this.linkAfterKey.key < 0 && this.linkAfterKey.set < 1) {
            cfg().wardrobeBinds.remove(this.linkAfterKey);
            save();
        }

        this.linkAfterKey = null;
        if (this.ldAfterKey != null && this.ldAfterKey.key < 0 && this.ldAfterKey.name.isEmpty()) {
            cfg().ldBinds.remove(this.ldAfterKey);
            save();
        }

        this.ldAfterKey = null;
    }

    void keyButton(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, int var6, int var7, IntConsumer var8) {
        boolean var9 = var2.equals(this.listening);
        String var10 = var9 ? "Press a key..." : Ui.keyName(var3);
        if (var9) {
            GuiUtil.roundedPanel(var1, var4, var5, 80, 16, 5, 805306368, Theme.accent());
        }

        this.ui.button(var1, this.font, "key" + var2, var9 ? "" : var10, var4, var5, 80, 16, var6, var7, false, () -> {
            this.listening = var2;
            this.listenSet = var8;
        });
        if (var9) {
            var1.text(this.font, var10, var4 + (80 - this.font.width(var10)) / 2, var5 + 4, Theme.accent(), false);
        }
    }

    List<String> wrap(String var1, int var2) {
        ArrayList var3 = new ArrayList();
        StringBuilder var4 = new StringBuilder();

        for (String var8 : var1.split(" ")) {
            if (!var4.isEmpty() && this.font.width(var4 + " " + var8) > var2) {
                var3.add(var4.toString());
                var4.setLength(0);
            }

            if (!var4.isEmpty()) {
                var4.append(' ');
            }

            var4.append(var8);
        }

        if (!var4.isEmpty()) {
            var3.add(var4.toString());
        }

        return var3;
    }

    interface Body {
        int draw(int var1);
    }

    net.minecraft.client.gui.Font font() {
        return this.font;
    }

    net.minecraft.client.Minecraft minecraft() {
        return this.minecraft;
    }}
