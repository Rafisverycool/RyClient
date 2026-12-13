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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class EquipmentScreen extends ChestMenuScreen {
    private static final Pattern SLOT_BUTTON = Pattern.compile("(?i)\\bslot\\s*\\d+");
    private final Set<Integer> used = new HashSet<>();

    public EquipmentScreen(AbstractContainerMenu var1, Component var2) {
        super(var1, var2);
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    @Override
    protected MacroConfig.MenuLook look() {
        return MenuStyles.live("eq", cfg().eqLook);
    }

    public static EquipmentScreen preview(Screen var0) {
        HashMap var1 = new HashMap();
        Item[] var2 = new Item[]{Items.PLAYER_HEAD, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
        String[] var3 = new String[]{"Necklace", "Cloak", "Belt", "Gloves"};

        for (int var4 = 0; var4 < 4; var4++) {
            for (int var5 = 0; var5 < 4; var5++) {
                var1.put(var5 * 9 + var4, named(var2[var5], var3[var5], ChatFormatting.LIGHT_PURPLE, new String[0]));
            }

            var1.put(
                36 + var4,
                named(
                    var4 == 1 ? Items.EMERALD : Items.CLAY_BALL,
                    "Slot " + (var4 + 1) + ": " + (var4 == 1 ? "Equipped" : "Ready"),
                    ChatFormatting.GREEN,
                    new String[0]
                )
            );
        }

        var1.put(53, named(Items.ARROW, "Next Page", ChatFormatting.GREEN, new String[0]));
        var1.put(49, named(Items.BARRIER, "Close", ChatFormatting.RED, new String[0]));
        return (EquipmentScreen)new EquipmentScreen(fakeMenu(var1), Component.literal("Equipment (preview)")).asPreview(var0);
    }

    public static void tick(Minecraft var0) {
        MacroConfig var1 = AltarMacroClient.config();
        if (var1.moduleOn("DUNGEONS") && var1.dungeons.eqOn) {
            ChestMenuScreen.replace(var0, (var0x, var1x) -> {
                if (!var1x.toLowerCase(Locale.ROOT).contains("equipment")) {
                    return null;
                } else {
                    EquipmentScreen var2 = new EquipmentScreen(var0x.getMenu(), var0x.getTitle());
                    return var2.cards().isEmpty() ? null : var2;
                }
            });
        }
    }

    private List<EquipmentScreen.Card> cards() {
        int var1 = this.rows();
        int var2 = -1;

        for (int var3 = 0; var3 < var1 && var2 < 0; var3++) {
            int var4 = 0;

            for (int var5 = 0; var5 < 9; var5++) {
                if (SLOT_BUTTON.matcher(name(this.item(var3 * 9 + var5))).find()) {
                    var4++;
                }
            }

            if (var4 >= 2) {
                var2 = var3;
            }
        }

        int var10 = var2 >= 0 ? var2 : var1;
        ArrayList var11 = new ArrayList();

        for (int var12 = 0; var12 < 9; var12++) {
            ArrayList var6 = new ArrayList();

            for (int var7 = 0; var7 < var10; var7++) {
                int var8 = var7 * 9 + var12;
                ItemStack var9 = this.item(var8);
                if (!filler(var9) && !control(var9) && !SLOT_BUTTON.matcher(name(var9)).find()) {
                    var6.add(var8);
                }
            }

            int var13 = var2 >= 0 ? var2 * 9 + var12 : -1;
            if (var13 >= 0 && filler(this.item(var13))) {
                var13 = -1;
            }

            if (!var6.isEmpty() || var13 >= 0) {
                var11.add(new EquipmentScreen.Card(var12, var6, var13));
            }
        }

        return var11;
    }

    @Override
    protected boolean isCardSlot(int var1) {
        return this.used.contains(var1);
    }

    @Override
    protected void drawCards(GuiGraphicsExtractor var1, int var2, int var3) {
        List var4 = this.cards();
        this.used.clear();
        MacroConfig.MenuLook var5 = this.look();
        int[] var6 = this.grid(var4.size());

        for (int var7 = 0; var7 < var4.size(); var7++) {
            EquipmentScreen.Card var8 = (EquipmentScreen.Card)var4.get(var7);
            int[] var9 = this.cardPos(var6, var7);
            String var10 = var8.button() >= 0 ? name(this.item(var8.button())) : "";
            String var11 = var10.toLowerCase(Locale.ROOT);
            boolean var12 = var11.contains("equipped");
            boolean var13 = var11.contains("locked");
            float var14 = this.card(var1, "eq" + var8.col(), var9[0], var9[1], var2, var3, var12);
            int var15 = var9[1] - Math.round(2.0F * var14);
            int var16 = Math.max(16, Math.min((var5.cardH - 12) / 2, 28));
            float var17 = var16 / 16.0F;
            int var18 = var9[0] + 8;
            int var19 = var15 + (var5.cardH - 2 * var16 - 2) / 2;
            if (var8.button() >= 0 && !var13) {
                this.ui.hit(var9[0], var9[1], var5.cardW, var5.cardH, () -> this.click(var8.button()));
            }

            for (int var20 = 0; var20 < 4; var20++) {
                int var21 = var18 + var20 % 2 * (var16 + 2);
                int var22 = var19 + var20 / 2 * (var16 + 2);
                if (var20 < var8.pieces().size()) {
                    int var23 = var8.pieces().get(var20);
                    this.used.add(var23);
                    this.bigItem(var1, this.item(var23), var21, var22, var17);
                    if (Ui.in(var2, var3, var21, var22, var16, var16)) {
                        this.hoverItem = this.item(var23);
                    }

                    this.ui.hit(var21, var22, var16, var16, () -> this.click(var23));
                } else {
                    GuiUtil.roundedRect(var1, var21 + var16 / 2 - 4, var22 + var16 / 2 - 2, 8, 4, 2, 553648127);
                }
            }

            String var25;
            String var26;
            if (var8.button() >= 0) {
                this.used.add(var8.button());
                int var27 = var10.indexOf(58);
                var25 = var27 > 0 ? var10.substring(0, var27).trim() : var10;
                var26 = var27 > 0 ? var10.substring(var27 + 1).trim() : "";
                if (this.hoverItem == null && Ui.in(var2, var3, var9[0], var9[1], var5.cardW, var5.cardH)) {
                    this.hoverItem = this.item(var8.button());
                }
            } else {
                var25 = name(this.item(var8.pieces().get(0)));
                var26 = var8.pieces().size() + (var8.pieces().size() == 1 ? " piece" : " pieces");
            }

            int var28 = var18 + 2 * var16 + 10;
            int var29 = var9[0] + var5.cardW - 8 - var28;
            int var24 = var15 + var5.cardH / 2 - 10;
            var1.text(this.font, this.font.plainSubstrByWidth(var25, var29), var28, var24, var12 ? var5.active : -724230, false);
            var1.text(this.font, this.font.plainSubstrByWidth(var26, var29), var28, var24 + 12, var13 ? -2079430 : -6382936, false);
            if (var8.button() >= 0) {
                this.used.add(var8.button());
            }
        }
    }

    private record Card(int col, List<Integer> pieces, int button) {
    }
}
