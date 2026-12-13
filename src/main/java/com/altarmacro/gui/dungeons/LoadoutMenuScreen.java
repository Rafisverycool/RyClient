package com.altarmacro.gui.dungeons;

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


import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix3x2fStack;

public class LoadoutMenuScreen extends Screen {
    private final boolean preview;
    private final Screen parent;
    private final Ui ui = new Ui();
    private final long opened = System.currentTimeMillis();
    private float drawScale = 1.0F;
    private String hovered;
    private boolean keyHeld;

    public LoadoutMenuScreen(boolean var1) {
        super(Component.literal("Loadouts"));
        this.preview = var1;
        this.parent = var1 ? Minecraft.getInstance().gui.screen() : null;
        int var2 = AltarMacroClient.config().dungeons.ldMenuKey;
        this.keyHeld = !var1 && var2 >= 0 && InputConstants.isKeyDown(var2);
    }

    private static MacroConfig.MenuLook look() {
        return MenuStyles.live("ld", AltarMacroClient.config().dungeons.ldLook);
    }

    private List<LoadoutMenuScreen.Entry> entries() {
        ArrayList var1 = new ArrayList();

        for (Loadouts.Loadout var3 : Loadouts.loadouts()) {
            var1.add(new LoadoutMenuScreen.Entry(var3.name(), var3.item()));
        }

        if (var1.isEmpty() && this.preview) {
            var1.add(new LoadoutMenuScreen.Entry("Mage", new ItemStack(Items.BLAZE_ROD)));
            var1.add(new LoadoutMenuScreen.Entry("Berserk", new ItemStack(Items.DIAMOND_SWORD)));
            var1.add(new LoadoutMenuScreen.Entry("Archer", new ItemStack(Items.BOW)));
            var1.add(new LoadoutMenuScreen.Entry("Mining", new ItemStack(Items.DIAMOND_PICKAXE)));
            var1.add(new LoadoutMenuScreen.Entry("Fishing", new ItemStack(Items.FISHING_ROD)));
        }

        return var1;
    }

    private void pick(String var1) {
        this.onClose();
        if (!this.preview) {
            Loadouts.swap(Minecraft.getInstance(), var1);
        }
    }

    private double lx(double var1) {
        return (var1 - this.width / 2.0) / this.drawScale + this.width / 2.0;
    }

    private double ly(double var1) {
        return (var1 - this.height / 2.0) / this.drawScale + this.height / 2.0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 150.0F);
        int var6 = look().bg;
        var1.fill(0, 0, this.width, this.height, Math.round((var6 >>> 24) * var5) << 24 | var6 & 16777215);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        this.ui.begin();
        MacroConfig.MenuLook var5 = look();
        float var6 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 180.0F);
        this.drawScale = Math.max(0.5F, Math.min(2.0F, var5.scale / 100.0F)) * (0.92F + 0.08F * (1.0F - (1.0F - var6) * (1.0F - var6) * (1.0F - var6)));
        int var7 = (int)this.lx(var2);
        int var8 = (int)this.ly(var3);
        Matrix3x2fStack var9 = var1.pose();
        var9.pushMatrix();
        var9.translate(this.width / 2.0F, this.height / 2.0F);
        var9.scale(this.drawScale, this.drawScale);
        var9.translate(-this.width / 2.0F, -this.height / 2.0F);
        this.hovered = null;
        List var10 = this.entries();
        if (var10.isEmpty()) {
            String var11 = "Open /loadout once so Hearth can see your loadouts.";
            var1.text(this.font, var11, (this.width - this.font.width(var11)) / 2, this.height / 2 - 4, -724230, true);
        }

        int var31 = Math.max(1, Math.min(9, var5.perRow));
        int var12 = Math.max(1, Math.min(var31, var10.size()));
        int var13 = (var10.size() + var31 - 1) / var31;
        int var14 = var12 * var5.cardW + (var12 - 1) * var5.gap;
        int var15 = var13 * var5.cardH + (var13 - 1) * var5.gap;
        int var16 = (this.width - var14) / 2;
        int var17 = (this.height - var15) / 2;

        for (int var18 = 0; var18 < var10.size(); var18++) {
            LoadoutMenuScreen.Entry var19 = (LoadoutMenuScreen.Entry)var10.get(var18);
            int var20 = var16 + var18 % var31 * (var5.cardW + var5.gap);
            int var21 = var17 + var18 / var31 * (var5.cardH + var5.gap);
            boolean var22 = Ui.in(var7, var8, var20, var21, var5.cardW, var5.cardH);
            if (var22) {
                this.hovered = var19.name();
            }

            float var23 = this.ui.ease("ld" + var18, var22 ? 1.0F : 0.0F);
            int var24 = var21 - Math.round(2.0F * var23);
            if (var5.border) {
                GuiUtil.roundedRect(var1, var20, var24, var5.cardW, var5.cardH, var5.radius, Ui.blend(822083583, var5.hover, var23));
                GuiUtil.roundedRect(var1, var20 + 2, var24 + 2, var5.cardW - 4, var5.cardH - 4, Math.max(0, var5.radius - 2), var5.card);
            } else {
                GuiUtil.roundedRect(
                    var1, var20, var24, var5.cardW, var5.cardH, var5.radius, Ui.blend(var5.card, 1610612736 | var5.hover & 16777215, var23 * 0.5F)
                );
            }

            var1.text(this.font, String.valueOf(var18 + 1), var20 + 6, var24 + 5, -6382936, false);
            int var25 = Math.max(16, Math.min(var5.cardH - 26, 32));
            GuiUtil.item(var1, var19.item(), var20 + (var5.cardW - var25) / 2, var24 + (var5.cardH - var25 - 12) / 2, var25);
            MutableComponent var26 = var19.item().getHoverName().copy();
            String var27 = ChatFormatting.stripFormatting(var26.getString());
            if (var27 == null || var27.isBlank()) {
                var26 = Component.literal(var19.name());
            }

            FormattedCharSequence var28 = Language.getInstance().getVisualOrder(this.font.substrByWidth(var26, var5.cardW - 10));
            int var29 = this.font.width(var28);
            var1.text(this.font, var28, var20 + (var5.cardW - var29) / 2, var24 + var5.cardH - 14, -724230, false);
            String var30 = var19.name();
            this.ui.hit(var20, var21, var5.cardW, var5.cardH, () -> this.pick(var30));
        }

        var9.popMatrix();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.keyHeld) {
            int var1 = AltarMacroClient.config().dungeons.ldMenuKey;
            if (var1 < 0 || !InputConstants.isKeyDown(var1)) {
                this.keyHeld = false;
                if (this.hovered != null) {
                    GuiUtil.clickSound();
                    this.pick(this.hovered);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (this.ui.click(this.lx(var1.x()), this.ly(var1.y()))) {
            return true;
        } else {
            this.onClose();
            return true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        int var2 = var1.key();
        if (var2 >= 30 && var2 <= 38) {
            int var3 = var2 - 30;
            List var4 = this.entries();
            if (var3 < var4.size()) {
                this.pick(((LoadoutMenuScreen.Entry)var4.get(var3)).name());
            }

            return true;
        } else if (var2 == AltarMacroClient.config().dungeons.ldMenuKey) {
            if (!this.keyHeld) {
                this.onClose();
            }

            return true;
        } else {
            return super.keyPressed(var1);
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Entry(String name, ItemStack item) {
    }
}
