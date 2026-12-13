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
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public class WardrobeMenuScreen extends Screen {
    private int CW = 72;
    private int CH = 132;
    private int GAP = 10;
    private int PER_ROW = 5;
    private int RAD = 8;
    private boolean BORDER = true;
    private float drawScale = 1.0F;
    private final boolean preview;
    private final Screen parent;
    private final Ui ui = new Ui();
    private final long opened = System.currentTimeMillis();
    private int hovered = -1;
    private boolean keyHeld;
    private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private void readLayout() {
        MacroConfig.DungeonsCfg var1 = cfg();
        this.CW = Math.max(56, Math.min(160, var1.wdCardW));
        this.CH = Math.max(90, Math.min(220, var1.wdCardH));
        this.GAP = Math.max(0, Math.min(60, var1.wdGap));
        this.PER_ROW = Math.max(1, Math.min(9, var1.wdPerRow));
        this.RAD = Math.max(0, Math.min(30, var1.wdRadius));
        this.BORDER = var1.wdBorder;
    }

    private double lx(double var1) {
        return (var1 - this.width / 2.0) / this.drawScale + this.width / 2.0;
    }

    private double ly(double var1) {
        return (var1 - this.height / 2.0) / this.drawScale + this.height / 2.0;
    }

    public WardrobeMenuScreen(boolean var1) {
        super(Component.literal("Wardrobe"));
        this.preview = var1;
        this.parent = var1 ? Minecraft.getInstance().gui.screen() : null;
        int var2 = cfg().wardrobeMenuKey;
        this.keyHeld = !var1 && var2 >= 0 && InputConstants.isKeyDown(var2);
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    private List<Integer> sets() {
        ArrayList<Integer> var1 = new ArrayList<>(cfg().wardrobeShown);
        if (var1.isEmpty()) {
            for (int var2 = 1; var2 <= 8; var2++) {
                var1.add(var2);
            }
        }

        var1.sort(Integer::compare);
        return var1;
    }

    private void pick(int var1) {
        this.onClose();
        if (!this.preview) {
            Wardrobe.swap(Minecraft.getInstance(), var1);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 150.0F);
        int var6 = MenuStyles.color("wd", 0, cfg().wdBg);
        var1.fill(0, 0, this.width, this.height, Math.round((var6 >>> 24) * var5) << 24 | var6 & 16777215);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        this.readLayout();
        this.ui.begin();
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 180.0F);
        float var6 = 0.92F + 0.08F * (1.0F - (1.0F - var5) * (1.0F - var5) * (1.0F - var5));
        this.drawScale = Math.max(0.5F, Math.min(2.0F, cfg().wdScale / 100.0F)) * var6;
        int var7 = (int)this.lx(var2);
        int var8 = (int)this.ly(var3);
        Matrix3x2fStack var9 = var1.pose();
        var9.pushMatrix();
        var9.translate(this.width / 2.0F, this.height / 2.0F);
        var9.scale(this.drawScale, this.drawScale);
        var9.translate(-this.width / 2.0F, -this.height / 2.0F);
        this.hovered = -1;
        List var10 = this.sets();
        int var11 = (var10.size() + this.PER_ROW - 1) / this.PER_ROW;
        int var12 = Math.min(this.PER_ROW, var10.size());
        int var13 = var12 * this.CW + (var12 - 1) * this.GAP;
        int var14 = var11 * this.CH + (var11 - 1) * this.GAP;
        int var15 = (this.width - var13) / 2;
        int var16 = (this.height - var14) / 2;

        for (int var17 = 0; var17 < var10.size(); var17++) {
            int var18 = (Integer)var10.get(var17);
            int var19 = var15 + var17 % this.PER_ROW * (this.CW + this.GAP);
            int var20 = var16 + var17 / this.PER_ROW * (this.CH + this.GAP);
            boolean var21 = Ui.in(var7, var8, var19, var20, this.CW, this.CH);
            if (var21) {
                this.hovered = var18;
            }

            float var22 = this.ui.ease("wd" + var18, var21 ? 1.0F : 0.0F);
            boolean var23 = Wardrobe.status(var18).toLowerCase(Locale.ROOT).contains("equipped");
            int var24 = Math.round(2.0F * var22);
            int var25 = var23 ? MenuStyles.color("wd", 3, cfg().wdEquipped) : Ui.blend(822083583, MenuStyles.color("wd", 2, cfg().wdHover), var22);
            if (!this.BORDER && !var23) {
                GuiUtil.roundedRect(
                    var1,
                    var19,
                    var20 - var24,
                    this.CW,
                    this.CH,
                    this.RAD,
                    Ui.blend(MenuStyles.color("wd", 1, cfg().wdCard), MenuStyles.color("wd", 2, cfg().wdHover) & 1627389951 | 1610612736, var22 * 0.5F)
                );
            } else {
                GuiUtil.roundedRect(var1, var19, var20 - var24, this.CW, this.CH, this.RAD, var25);
                GuiUtil.roundedRect(
                    var1, var19 + 2, var20 - var24 + 2, this.CW - 4, this.CH - 4, Math.max(0, this.RAD - 2), MenuStyles.color("wd", 1, cfg().wdCard)
                );
            }

            var1.text(this.font, String.valueOf(var18), var19 + 6, var20 - var24 + 5, var23 ? MenuStyles.color("wd", 3, cfg().wdEquipped) : -724230, false);
            ItemStack[] var26 = Wardrobe.pieces(var18);
            int var27 = var20 - var24;
            int var28 = var19 + 5;
            int var29 = var27 + 16;
            int var30 = this.CW - 10;
            int var31 = this.CH - 42;
            GuiUtil.roundedRect(var1, var28, var29, var30, var31, Math.max(0, this.RAD - 2), 805306368);
            if (var26 == null) {
                var1.text(this.font, "?", var19 + this.CW / 2 - 2, var29 + var31 / 2 - 4, -6382936, false);
            } else {
                this.drawModel(var1, var26, var28, var29, var30, var31, var21 ? var7 : var28 + var30 / 2, var21 ? var8 : var29 + var31 / 3);
            }

            int var32 = var27 + this.CH - 22;
            int var33 = var19 + (this.CW - 64 - 3) / 2;

            for (int var34 = 0; var34 < 4; var34++) {
                int var35 = var33 + var34 * 17;
                if (var26 != null && var26[var34] != null && !var26[var34].isEmpty()) {
                    GuiUtil.item(var1, var26[var34], var35, var32, 16.0F);
                } else {
                    GuiUtil.roundedRect(var1, var35 + 4, var32 + 6, 8, 4, 2, 553648127);
                }
            }

            this.ui.hit(var19, var20, this.CW, this.CH, () -> this.pick(var18));
        }

        var9.popMatrix();
    }

    // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
    // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
    private void drawModel(GuiGraphicsExtractor var1, ItemStack[] var2, int var3, int var4, int var5, int var6, int var7, int var8) {
        LocalPlayer var9 = Minecraft.getInstance().player;
        if (var9 != null) {
            ItemStack[] var10 = new ItemStack[4];

            for (int var11 = 0; var11 < 4; var11++) {
                var10[var11] = var9.getItemBySlot(ARMOR[var11]);
            }

            boolean var16 = false;
            boolean var17 = false /* VF: Semaphore variable */;

            label177: {
                try {
                    var17 = true;
                    var16 = true;

                    for (int var22 = 0; var22 < 4; var22++) {
                        var9.setItemSlot(ARMOR[var22], var2[var22] == null ? ItemStack.EMPTY : var2[var22]);
                    }

                    GuiUtil.entity(var1, var3, var4, var5, var6, Math.max(12, Math.min(var6 * 2 / 5, var5 * 3 / 4)), var7, var8, var9);
                    var16 = false;
                    var17 = false;
                    break label177;
                } catch (Exception var18) {
                    AltarMacroClient.LOGGER.debug("wardrobe preview failed", var18);
                    var16 = false;
                    var17 = false;
                } finally {
                    if (var17) {
                        if (var16) {
                            for (int var13 = 0; var13 < 4; var13++) {
                                var9.setItemSlot(ARMOR[var13], var10[var13]);
                            }
                        }
                    }
                }

                if (var16) {
                    for (int var13 = 0; var13 < 4; var13++) {
                        var9.setItemSlot(ARMOR[var13], var10[var13]);
                    }
                }

                for (int var19 = 0; var19 < 4; var19++) {
                    var9.setItemSlot(ARMOR[var19], var10[var19]);
                }

                return;
            }

            if (var16) {
                for (int var13 = 0; var13 < 4; var13++) {
                    var9.setItemSlot(ARMOR[var13], var10[var13]);
                }
            }

            for (int var21 = 0; var21 < 4; var21++) {
                var9.setItemSlot(ARMOR[var21], var10[var21]);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.keyHeld) {
            int var1 = cfg().wardrobeMenuKey;
            if (var1 < 0 || !InputConstants.isKeyDown(var1)) {
                this.keyHeld = false;
                if (this.hovered > 0) {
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
            List var4 = this.sets();
            if (var3 < var4.size()) {
                this.pick((Integer)var4.get(var3));
            }

            return true;
        } else if (var2 == cfg().wardrobeMenuKey) {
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
}
