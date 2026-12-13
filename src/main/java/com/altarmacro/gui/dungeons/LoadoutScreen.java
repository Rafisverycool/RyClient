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


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class LoadoutScreen extends ChestMenuScreen {
    private static final int EQUIP_COL = 1;
    private static final int ARMOR_COL = 2;
    private static final int PET_COL = 3;
    private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private int scroll;
    private int maxScroll;
    private int scrollStep = 1;

    public LoadoutScreen(AbstractContainerMenu var1, Component var2) {
        super(var1, var2);
    }

    @Override
    protected MacroConfig.MenuLook look() {
        return MenuStyles.live("ld", AltarMacroClient.config().dungeons.ldLook);
    }

    public static void tick(Minecraft var0) {
        MacroConfig var1 = AltarMacroClient.config();
        if (var1.moduleOn("DUNGEONS") && var1.dungeons.ldMenuOn && Loadouts.linking() == null) {
            ChestMenuScreen.replace(
                var0,
                (var0x, var1x) -> var1x.toLowerCase(Locale.ROOT).contains("loadouts") && var0x.getMenu().slots.size() >= 90
                    ? new LoadoutScreen(var0x.getMenu(), var0x.getTitle())
                    : null
            );
        }
    }

    public static LoadoutScreen preview(Screen var0) {
        HashMap var1 = new HashMap();
        var1.put(10, named(Items.ENDER_EYE, "Menacing Ender Necklace", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(37, named(Items.ENDER_PEARL, "Menacing Ender Gauntlet", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(11, named(Items.DIAMOND_HELMET, "Glacite Helmet", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(20, named(Items.DIAMOND_CHESTPLATE, "Glacite Chestplate", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(29, named(Items.DIAMOND_LEGGINGS, "Glacite Leggings", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(38, named(Items.DIAMOND_BOOTS, "Fierce Glacite Boots", ChatFormatting.DARK_PURPLE, new String[0]));
        var1.put(21, named(Items.ENDERMAN_SPAWN_EGG, "[Lvl 28] Enderman", ChatFormatting.BLUE, new String[0]));
        var1.put(18, named(Items.NETHER_STAR, "Heart of the Mountain", ChatFormatting.GREEN, new String[0]));
        var1.put(27, named(Items.DIAMOND, "Power Stone", ChatFormatting.GREEN, new String[0]));
        int[] var2 = new int[]{14, 15, 16, 23, 24, 25};

        for (int var3 = 0; var3 < var2.length; var3++) {
            var1.put(
                var2[var3],
                named(Items.ARMOR_STAND, "Loadout " + (var3 + 1), ChatFormatting.GREEN, new String[]{var3 == 0 ? "Currently selected!" : "Click to switch!"})
            );
        }

        for (int var6 : new int[]{32, 33, 34, 41, 42, 43}) {
            var1.put(var6, named(Items.REDSTONE, "Loadout Locked", ChatFormatting.RED, new String[0]));
        }

        var1.put(49, named(Items.BARRIER, "Close", ChatFormatting.RED, new String[0]));
        return (LoadoutScreen)new LoadoutScreen(fakeMenu(var1), Component.literal("Loadouts (preview)")).asPreview(var0);
    }

    private int slotAt(int var1, int var2) {
        return var1 * 9 + var2;
    }

    private static boolean empty(ItemStack var0) {
        return var0.isEmpty() || filler(var0);
    }

    private List<Integer> loadouts() {
        ArrayList var1 = new ArrayList();

        for (Slot var3 : this.chest()) {
            if (Loadouts.isLoadout(var3)) {
                var1.add(var3.index);
            }
        }

        return var1;
    }

    private boolean locked(int var1) {
        int var2 = var1 % 9;
        int var3 = var1 / 9;
        return var2 >= 5 && var2 <= 7 && var3 >= 1 && var3 <= 4 && name(this.item(var1)).toLowerCase(Locale.ROOT).contains("locked");
    }

    private static boolean selected(ItemStack var0) {
        for (String var2 : InventoryHelper.lore(var0)) {
            String var3 = var2.toLowerCase(Locale.ROOT);
            if (var3.contains("currently selected")
                || var3.contains("currently equipped")
                || var3.contains("currently active")
                || var3.equals("selected!")
                || var3.contains("this loadout is active")) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected boolean isCardSlot(int var1) {
        int var2 = var1 % 9;
        int var3 = var1 / 9;
        return var3 < 1 || var3 > 4 || var2 != 1 && var2 != 2 && var2 != 3 ? this.locked(var1) || Loadouts.isLoadout(this.menu.slots.get(var1)) : true;
    }

    @Override
    protected void drawCards(GuiGraphicsExtractor var1, int var2, int var3) {
        MacroConfig.MenuLook var4 = this.look();
        List var5 = this.loadouts();
        boolean var6 = AltarMacroClient.config().dungeons.ldLayout == 1;
        int var7 = var6 ? 1 : Math.max(1, Math.min(9, var4.perRow));
        int var8 = Math.max(1, Math.min(var7, Math.max(1, var5.size())));
        int var9 = Math.max(1, (var5.size() + var7 - 1) / var7);
        int var10 = var8 * var4.cardW + (var8 - 1) * var4.gap;
        int var11 = var9 * var4.cardH + (var9 - 1) * var4.gap;
        byte var12 = 26;
        byte var13 = 8;
        short var14 = 190;
        byte var15 = 96;
        int var16 = 14 + var12 + 14 + var15 + 14;
        int var17 = var16 + 24 + var10;
        int var18 = var4.cardH + var4.gap;
        int var19 = Math.max(1, Math.min(var9, (this.height - 70 + var4.gap) / Math.max(1, var18)));
        int var20 = var6 ? Math.min(var11, var14) : var19 * var18 - var4.gap;
        int var21 = Math.max(var14, var20);
        int var22 = (this.height - var21) / 2 - 10;
        int var23 = (this.width - var17) / 2;
        int var24 = var22 + (var21 - var14) / 2;
        if (var4.border) {
            GuiUtil.roundedPanel(var1, var23, var24, var16, var14, var4.radius + 4, var4.card, 822083583);
        } else {
            GuiUtil.roundedRect(var1, var23, var24, var16, var14, var4.radius + 4, var4.card);
        }

        var1.text(this.font, "Current", var23 + 10, var24 + 7, -6382936, false);
        int var25 = var24 + (var14 - (4 * var12 + 3 * var13)) / 2 + 6;

        for (int var26 = 0; var26 < 4; var26++) {
            int var27 = this.slotAt(var26 + 1, 1);
            ItemStack var28 = this.item(var27);
            int var29 = var23 + 14;
            int var30 = var25 + var26 * (var12 + var13);
            boolean var31 = Ui.in(var2, var3, var29, var30, var12, var12);
            GuiUtil.roundedRect(var1, var29, var30, var12, var12, 7, var31 ? 1090519039 : 1023410175);
            if (!empty(var28)) {
                this.bigItem(var1, var28, var29 + (var12 - 20) / 2, var30 + (var12 - 20) / 2, 1.25F);
                if (var31) {
                    this.hoverItem = var28;
                }
            }

            this.ui.hit(var29, var30, var12, var12, () -> this.click(var27));
        }

        int var48 = var23 + 14 + var12 + 14;
        int var49 = var24 + 20;
        int var50 = var14 - 30;
        GuiUtil.roundedRect(var1, var48, var49, var15, var50, Math.max(0, var4.radius - 2), 603979776);
        ItemStack[] var51 = new ItemStack[4];

        for (int var52 = 0; var52 < 4; var52++) {
            ItemStack var54 = this.item(this.slotAt(var52 + 1, 2));
            var51[var52] = empty(var54) ? ItemStack.EMPTY : var54;
        }

        boolean var53 = Ui.in(var2, var3, var48, var49, var15, var50);
        this.drawModel(var1, var51, var48, var49, var15, var50, var53 ? var2 : var48 + var15 / 2, var53 ? var3 : var49 + var50 / 3);
        if (var53) {
            int var55 = Math.max(0, Math.min(3, (var3 - var49) * 4 / Math.max(1, var50)));
            if (!var51[var55].isEmpty()) {
                this.hoverItem = var51[var55];
            }
        }

        for (int var56 = 0; var56 < 4; var56++) {
            int var32 = this.slotAt(var56 + 1, 2);
            int var33 = var49 + var56 * var50 / 4;
            this.ui.hit(var48, var33, var15, var50 / 4 + 1, () -> this.click(var32));
        }

        int var57 = -1;

        for (int var58 = 1; var58 <= 4 && var57 < 0; var58++) {
            if (!empty(this.item(this.slotAt(var58, 3)))) {
                var57 = this.slotAt(var58, 3);
            }
        }

        if (var57 >= 0) {
            ItemStack var59 = this.item(var57);
            int var61 = var48 + var15 - 22;
            int var34 = var49 + 4;
            boolean var35 = Ui.in(var2, var3, var61, var34, 18, 18);
            GuiUtil.roundedRect(var1, var61, var34, 18, 18, 6, var35 ? 1090519039 : 805306368);
            GuiUtil.item(var1, var59, var61 + 1, var34 + 1, 16.0F);
            if (var35) {
                this.hoverItem = var59;
            }

            int var36 = var57;
            this.ui.hit(var61, var34, 18, 18, () -> this.click(var36));
        }

        int var60 = var23 + var16 + 24;
        boolean var62 = var6 ? var11 > var20 : var9 > var19;
        this.scrollStep = var6 ? 24 : var18;
        this.maxScroll = !var62 ? 0 : (var6 ? var11 - var20 : (var9 - var19) * var18);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
        int var63 = var22 + (var21 - var20) / 2;
        int var64 = var62 ? var63 - this.scroll : var22 + (var21 - var11) / 2;
        int var65 = var63 - 3;
        int var37 = var63 + var20 + 1;
        if (var62) {
            int var38 = Math.max(20, var20 * var20 / var11);
            int var39 = var63 + (var20 - var38) * this.scroll / Math.max(1, this.maxScroll);
            int var40 = var6 ? 4 : 3;
            if (var6) {
                GuiUtil.roundedRect(var1, var60 + var10 + 8, var63, var40, var20, 2, 419430399);
            }

            GuiUtil.roundedRect(var1, var60 + var10 + 8, var39, var40, var38, 2, var6 ? 1895825407 : 1358954495);
            var1.enableScissor(var60 - 4, var65, var60 + var10 + 4, var37);
            this.ui.clip(var65, var37);
        }

        if (var5.isEmpty()) {
            var1.text(this.font, "No unlocked loadouts on this page", var60, var64 + 10, -6382936, false);
        }

        for (int var66 = 0; var66 < var5.size(); var66++) {
            int var67 = (Integer)var5.get(var66);
            ItemStack var68 = this.item(var67);
            int var41 = var60 + var66 % var7 * (var4.cardW + var4.gap);
            int var42 = var64 + var66 / var7 * (var4.cardH + var4.gap);
            boolean var43 = selected(var68);
            float var44 = this.card(var1, "lo" + var67, var41, var42, var2, var3, var43);
            int var45 = var42 - Math.round(2.0F * var44);
            int var46 = Math.max(16, Math.min(var4.cardH - 26, 32));
            this.bigItem(var1, var68, var41 + (var4.cardW - var46) / 2, var45 + (var4.cardH - var46 - 12) / 2, var46 / 16.0F);
            FormattedCharSequence var47 = Language.getInstance().getVisualOrder(this.font.substrByWidth(var68.getHoverName(), var4.cardW - 10));
            var1.text(this.font, var47, var41 + (var4.cardW - this.font.width(var47)) / 2, var45 + var4.cardH - 14, -724230, false);
            if (Ui.in(var2, var3, var41, var42, var4.cardW, var4.cardH) && (!var62 || var3 >= var65 && var3 < var37)) {
                this.hoverItem = var68;
            }

            this.ui.hit(var41, var42, var4.cardW, var4.cardH, () -> {
                this.click(var67);
                if (AltarMacroClient.config().dungeons.ldAutoClose && !this.isPreview()) {
                    Loadouts.closeSoon();
                }
            });
        }

        if (var62) {
            this.ui.unclip();
            var1.disableScissor();
        }
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        if (this.maxScroll <= 0) {
            return super.mouseScrolled(var1, var3, var5, var7);
        } else {
            this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int)Math.signum(var7) * this.scrollStep));
            return true;
        }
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

            label169: {
                try {
                    var17 = true;
                    var16 = true;

                    for (int var22 = 0; var22 < 4; var22++) {
                        var9.setItemSlot(ARMOR[var22], var2[var22]);
                    }

                    GuiUtil.entity(var1, var3, var4, var5, var6, Math.max(12, Math.min(var6 * 2 / 5, var5 * 3 / 4)), var7, var8, var9);
                    var16 = false;
                    var17 = false;
                    break label169;
                } catch (Exception var18) {
                    AltarMacroClient.LOGGER.debug("loadout preview failed", var18);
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
}
