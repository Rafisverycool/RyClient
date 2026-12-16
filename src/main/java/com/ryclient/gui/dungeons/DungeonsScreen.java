package com.ryclient.gui.dungeons;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.dungeons.Loadouts;
import com.ryclient.dungeons.Wardrobe;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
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

/** Dungeons screen. Each section is drawn by its own *Page class; widgets are in DungeonsScreenBase. */
public class DungeonsScreen extends DungeonsScreenBase {

    public DungeonsScreen() {
        super(Component.literal("Dungeons"), Tabs.Tab.DUNGEONS);
    }

    @Override
    protected void init() {
        this.left = Tabs.CONTENT_X;
        this.top = 36;
        this.w = Tabs.contentW(this.width);
        this.h = this.height - this.top - 10;
        this.catW = Math.min(150, this.w / 4);
        this.cx = this.left + this.catW + 16;
        this.cw = this.w - this.catW - 30;
        this.viewTop = this.top + 40;
        this.viewBottom = this.top + this.h - 6;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        BrowserScreen.background(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack var5 = var1.pose();
        var5.pushMatrix();
        var5.translate(this.left + 12, this.top + 9);
        var5.scale(1.4F, 1.4F);
        var1.text(this.font, "Dungeons", 0, 0, -724230, false);
        var5.popMatrix();
        int var6 = this.left + 12 + Math.round(this.font.width("Dungeons") * 1.4F) + 8;
        var1.text(this.font, "Wardrobe, leap, menus, ESP & M7", var6 + 8, this.top + 11, -6382936, false);
        GuiUtil.roundedPanel(var1, this.left, this.top + 34, this.w, this.h - 34, 9, Theme.panel(), 553648127);
        var1.text(this.font, "Dungeons", this.left + 12, this.top + 46, -724230, false);
        int var7 = this.top + 60;

        for (String var9 : this.wrap("Swap armor sets with a key and leap to teammates from a cleaner menu.", this.catW - 24)) {
            var1.text(this.font, var9, this.left + 12, var7, -6382936, false);
            var7 += 10;
        }

        var7 += 8;
        var7 += 8;
        var1.text(this.font, "CATEGORIES", this.left + 12, var7, -8948865, false);
        var7 += 14;
        int var18 = 0;

        for (int var19 = 1; var19 < SECTIONS.length; var19++) {
            if (this.scroll + 20 >= this.sectionY[var19] - this.viewTop) {
                var18 = var19;
            }
        }

        for (int var20 = 0; var20 < SECTIONS.length; var20++) {
            boolean var10 = var20 == var18;
            boolean var11 = Ui.in(var2, var3, this.left + 6, var7 - 4, this.catW - 12, 16);
            float var12 = this.ui.ease("cat" + var20, var10 ? 1.0F : (var11 ? 0.5F : 0.0F));
            if (var12 > 0.01F) {
                GuiUtil.roundedRect(var1, this.left + 6, var7 - 4, this.catW - 12, 16, 5, Ui.blend(16777215, 352321535, var12));
            }

            if (var10) {
                var1.fill(this.left + 6, var7 - 3, this.left + 8, var7 + 11, Theme.accent());
            }

            com.ryclient.gui.render.Icons.draw(var1, com.ryclient.gui.render.Icons.forSection(SECTIONS[var20]), this.left + 14, var7 - 1, 10, var10 ? Theme.accent() : -6382936);
            var1.text(this.font, SECTIONS[var20], this.left + 29, var7, var10 ? Theme.accent() : -724230, false);
            final int fi = var20;
            this.ui.hit(this.left + 6, var7 - 4, this.catW - 12, 16, () -> {
                OPEN.add(FEATURES[fi]);
                this.scroll = Math.max(0, Math.min(this.maxScroll(), this.sectionY[fi] - this.viewTop - 2));
            });
            var7 += 18;
        }

        var1.enableScissor(this.cx - 4, this.viewTop, this.cx + this.cw + 6, this.viewBottom);
        this.ui.clip(this.viewTop, this.viewBottom);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
        int var21 = this.viewTop + 4 - this.scroll;
        MacroConfig.DungeonsCfg var22 = cfg();
        this.pmx = var2;
        this.pmy = var3;
        if (this.editId != null != this.textOn) {
            this.textOn = this.editId != null;
            GuiUtil.textInput(this, this.textOn);
        }

        this.clipTop = this.viewTop;
        this.clipBot = this.viewBottom;
        boolean[] var23 = new boolean[]{var22.wardrobeOn, var22.ldOn, var22.leapOn, var22.eqOn, var22.petOn, var22.starEsp || var22.felEsp, var22.relicSwap};

        for (int var24 = 0; var24 < SECTIONS.length; var24++) {
            this.sectionY[var24] = var21 + this.scroll;
            int var13 = var24;
            var21 = this.fold(var1, FEATURES[var24], SECTIONS[var24], var23[var24] ? "On" : "Off", var23[var24], var21, var4x -> {
                return switch (var13) {
                    case 0 -> WardrobePage.wardrobeBody(this, var1, var4x, var22);
                    case 1 -> LoadoutPage.loadoutBody(this, var1, var4x, var22);
                    case 2 -> LeapPage.leapBody(this, var1, var4x, var22);
                    case 3 -> PetsPage.eqBody(this, var1, var4x, var22);
                    case 4 -> PetsPage.petBody(this, var1, var4x, var22);
                    case 5 -> DungeonExtrasPage.espBody(this, var1, var4x, var22);
                    default -> DungeonExtrasPage.m7Body(this, var1, var4x, var22);
                };
            }) + 6;
        }

        this.contentH = var21 + this.scroll - this.viewTop;
        this.ui.unclip();
        var1.disableScissor();
        if (this.maxScroll() > 0) {
            int var25 = this.viewBottom - this.viewTop;
            int var26 = Math.max(20, var25 * var25 / (this.contentH + 10));
            int var14 = this.viewTop + (var25 - var26) * this.scroll / this.maxScroll();
            GuiUtil.roundedRect(var1, this.cx + this.cw + 3, var14, 3, var26, 1, 1358954495);
        }

        if (this.picker != null) {
            var1.nextStratum();
            this.picker.draw(var1, this.font);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, RyClient.macro())) {
            return true;
        } else if (this.picker != null) {
            if (!this.picker.press(var1.x(), var1.y())) {
                this.picker = null;
                save();
            }

            return true;
        } else {
            if (this.listening != null) {
                this.listening = null;
                this.listenSet = null;
                this.dropUnfinished();
            }

            this.commitEdit();
            this.clickX = var1.x();
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.dragTo(var1.x(), var1.y());
            return true;
        } else if (this.dragSet != null) {
            this.dragTo(var1.x());
            return true;
        } else {
            return super.mouseDragged(var1, var2, var4);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        if (this.picker != null && this.picker.dragging()) {
            this.picker.release();
            save();
            return true;
        } else if (this.dragSet != null) {
            this.dragSet = null;
            save();
            return true;
        } else {
            return super.mouseReleased(var1);
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        if (this.picker != null) {
            return true;
        } else {
            this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(var7) * 24));
            return true;
        }
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        if (this.editId != null) {
            int var2 = var1.codepoint();
            if (this.editText != null) {
                if (var1.isAllowedChatCharacter() && this.editBuf.length() < 20) {
                    this.editBuf.append(var1.codepointAsString());
                }
            } else if (var2 >= 48 && var2 <= 57 && this.editBuf.length() < 4) {
                this.editBuf.append((char)var2);
            }

            return true;
        } else {
            return super.charTyped(var1);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (this.editId != null) {
            int var6 = var1.key();
            if (var6 == 40 || var6 == 88 || var6 == 43) {
                this.commitEdit();
            } else if (var6 == 41) {
                this.editId = null;
                this.editText = null;
            } else if (var6 == 42 && !this.editBuf.isEmpty()) {
                this.editBuf.setLength(this.editBuf.length() - 1);
            }

            return true;
        } else if (this.listening == null) {
            if (this.picker != null && var1.key() == 41) {
                this.picker = null;
                save();
                return true;
            } else {
                return super.keyPressed(var1);
            }
        } else {
            int var2 = var1.key();
            boolean var3 = false;
            if (var2 != 41) {
                if (var2 != 42 && var2 != 76) {
                    this.listenSet.accept(var2);
                    var3 = true;
                } else {
                    this.listenSet.accept(-1);
                }
            }

            this.listening = null;
            this.listenSet = null;
            MacroConfig.WdBind var4 = this.linkAfterKey;
            MacroConfig.LdBind var5 = this.ldAfterKey;
            if (var3 && var4 != null) {
                this.linkAfterKey = null;
                Wardrobe.startLink(Minecraft.getInstance(), var4);
            } else if (var3 && var5 != null) {
                this.ldAfterKey = null;
                Loadouts.startLink(Minecraft.getInstance(), var5);
            } else {
                this.dropUnfinished();
            }

            return true;
        }
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public void removed() {
        this.commitEdit();
        if (this.textOn) {
            GuiUtil.textInput(this, false);
        }

        this.textOn = false;
        super.removed();
    }
}
