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
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class PetsScreen extends ChestMenuScreen {
    private static final Pattern TITLE = Pattern.compile("(?i)^(\\(\\d+/\\d+\\)\\s*)?pets(\\s*\\(\\d+/\\d+\\))?$");
    private static final Pattern LEVEL = Pattern.compile("(?i)\\[\\s*lvl\\s*\\d+");
    private final Set<Integer> used = new HashSet<>();
    private int hoveredPet = -1;
    private boolean keyHeld = PetQuick.holding();
    private final MacroConfig.MenuLook square = new MacroConfig.MenuLook();
    private static final Pattern LEVEL_NUM = Pattern.compile("(?i)\\[\\s*lvl\\s*(\\d+)\\s*\\]\\s*");
    private final boolean byKey = PetQuick.keySession();

    public PetsScreen(AbstractContainerMenu var1, Component var2) {
        super(var1, var2);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.keyHeld && !PetQuick.holding()) {
            this.keyHeld = false;
            PetQuick.released();
            if (this.hoveredPet >= 0) {
                this.click(this.hoveredPet);
                PetQuick.closeSoon();
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (var1.key() == AltarMacroClient.config().dungeons.petMenuKey) {
            if (!this.keyHeld) {
                this.onClose();
            }

            return true;
        } else {
            return super.keyPressed(var1);
        }
    }

    @Override
    protected MacroConfig.MenuLook look() {
        MacroConfig.MenuLook var1 = MenuStyles.live("pet", AltarMacroClient.config().dungeons.petLook);
        if (AltarMacroClient.config().dungeons.petDisplay != 0) {
            return var1;
        } else {
            this.square.scale = var1.scale;
            this.square.cardH = var1.cardH;
            this.square.cardW = var1.cardH;
            this.square.radius = var1.radius;
            this.square.gap = var1.gap;
            this.square.perRow = Math.max(var1.perRow, Math.min(9, var1.perRow * 2));
            this.square.border = var1.border;
            this.square.bg = var1.bg;
            this.square.card = var1.card;
            this.square.hover = var1.hover;
            this.square.active = var1.active;
            return this.square;
        }
    }

    static String level(ItemStack var0) {
        Matcher var1 = LEVEL_NUM.matcher(name(var0));
        return var1.find() ? "Lvl " + var1.group(1) : "";
    }

    public static String rarity(ItemStack var0) {
        TextColor var1 = petName(var0).getStyle().getColor();
        if (var1 == null) {
            return "";
        } else {
            String var2 = var1.serialize();

            return switch (var2) {
                case "white" -> "Common";
                case "green" -> "Uncommon";
                case "blue" -> "Rare";
                case "dark_purple" -> "Epic";
                case "gold" -> "Legendary";
                case "light_purple" -> "Mythic";
                case "red" -> "Special";
                default -> "";
            };
        }
    }

    public static Component petName(ItemStack var0) {
        String var1 = var0.getHoverName().getString();
        Matcher var2 = LEVEL_NUM.matcher(var1);
        int var3 = var2.find() ? var2.end() : 0;
        String var4 = var1.substring(var3).trim();
        Style[] var5 = new Style[]{Style.EMPTY};
        int[] var6 = new int[]{0};
        var0.getHoverName().visit((var3xx, var4x) -> {
            if (var6[0] + var4x.length() > var3 && !var4x.isBlank() && var5[0] == Style.EMPTY) {
                var5[0] = var3xx;
            }

            var6[0] += var4x.length();
            return Optional.empty();
        }, Style.EMPTY);
        return Component.literal(var4).withStyle(var5[0]);
    }

    public static PetsScreen preview(Screen var0) {
        HashMap var1 = new HashMap();
        String[] var2 = new String[]{"Ender Dragon", "Golden Dragon", "Griffin", "Black Cat", "Bal", "Scatha", "Wolf", "Parrot"};
        Item[] var3 = new Item[]{
            Items.DRAGON_HEAD,
            Items.DRAGON_HEAD,
            Items.PHANTOM_SPAWN_EGG,
            Items.CAT_SPAWN_EGG,
            Items.MAGMA_CUBE_SPAWN_EGG,
            Items.SILVERFISH_SPAWN_EGG,
            Items.WOLF_SPAWN_EGG,
            Items.PARROT_SPAWN_EGG
        };
        ChatFormatting[] var4 = new ChatFormatting[]{
            ChatFormatting.GOLD,
            ChatFormatting.GOLD,
            ChatFormatting.DARK_PURPLE,
            ChatFormatting.GOLD,
            ChatFormatting.GOLD,
            ChatFormatting.DARK_PURPLE,
            ChatFormatting.BLUE,
            ChatFormatting.GREEN
        };
        List var5 = PetBook.pets();
        if (!var5.isEmpty()) {
            int[] var6 = new int[28];

            for (int var7 = 0; var7 < 28; var7++) {
                var6[var7] = 10 + var7 / 7 * 9 + var7 % 7;
            }

            for (int var9 = 0; var9 < Math.min(28, var5.size()); var9++) {
                var1.put(var6[var9], ((PetBook.Pet)var5.get(var9)).item().copy());
            }
        } else {
            for (int var8 = 0; var8 < var2.length; var8++) {
                var1.put(
                    10 + var8 + (var8 >= 7 ? 2 : 0),
                    named(
                        var3[var8],
                        "[Lvl " + (100 - var8 * 7) + "] " + var2[var8],
                        var4[var8],
                        new String[]{"Progress to Level " + (101 - var8 * 7) + ": 42%", var8 == 0 ? "Click to despawn!" : "Click to summon!"}
                    )
                );
            }
        }

        var1.put(49, named(Items.BARRIER, "Close", ChatFormatting.RED, new String[0]));
        var1.put(53, named(Items.ARROW, "Next Page", ChatFormatting.GREEN, new String[0]));
        return (PetsScreen)new PetsScreen(fakeMenu(var1), Component.literal("Pets (preview)")).asPreview(var0);
    }

    public static void tick(Minecraft var0) {
        MacroConfig var1 = AltarMacroClient.config();
        if (var1.moduleOn("DUNGEONS") && var1.dungeons.petOn) {
            ChestMenuScreen.replace(var0, (var0x, var1x) -> !TITLE.matcher(var1x.trim()).matches() ? null : new PetsScreen(var0x.getMenu(), var0x.getTitle()));
        }
    }

    public static boolean isPet(ItemStack var0) {
        if (!filler(var0) && !control(var0)) {
            if (LEVEL.matcher(name(var0)).find()) {
                return true;
            } else {
                for (String var2 : InventoryHelper.lore(var0)) {
                    String var3 = var2.toLowerCase(Locale.ROOT);
                    if (var3.contains("click to summon") || var3.contains("click to despawn")) {
                        return true;
                    }
                }

                return false;
            }
        } else {
            return false;
        }
    }

    static boolean summoned(ItemStack var0) {
        for (String var2 : InventoryHelper.lore(var0)) {
            if (var2.toLowerCase(Locale.ROOT).contains("despawn")) {
                return true;
            }
        }

        return false;
    }

    static String info(ItemStack var0) {
        List<String> var1 = InventoryHelper.lore(var0);

        for (String var3 : var1) {
            if (var3.toLowerCase(Locale.ROOT).contains("progress")) {
                return var3.trim();
            }
        }

        for (String var5 : var1) {
            if (!var5.isBlank()) {
                return var5.trim();
            }
        }

        return "";
    }

    private List<Integer> allPets() {
        ArrayList var1 = new ArrayList();

        for (Slot var3 : this.chest()) {
            if (isPet(var3.getItem())) {
                var1.add(var3.index);
            }
        }

        return var1;
    }

    private List<Integer> pets() {
        ArrayList var1 = new ArrayList();

        for (Slot var3 : this.chest()) {
            if (isPet(var3.getItem()) && PetBook.shown(PetBook.key(var3.getItem()))) {
                var1.add(var3.index);
            }
        }

        return var1;
    }

    private void drawLists(GuiGraphicsExtractor var1, int var2, int var3, int var4) {
        MacroConfig.DungeonsCfg var5 = AltarMacroClient.config().dungeons;
        if (!var5.petLists.isEmpty() && !this.byKey) {
            int var6 = this.font.width("None") + 16;

            for (MacroConfig.PetList var8 : var5.petLists) {
                var6 += this.font.width(var8.name) + 16 + 4;
            }

            int var16 = (this.width - var6) / 2;
            int var17 = var2 - 24;

            for (int var9 = -1; var9 < var5.petLists.size(); var9++) {
                String var10 = var9 < 0 ? "None" : var5.petLists.get(var9).name;
                int var11 = this.font.width(var10) + 16;
                boolean var12 = var9 < 0 ? var5.petList < 0 || var5.petList >= var5.petLists.size() : var9 == var5.petList;
                boolean var13 = Ui.in(var3, var4, var16, var17, var11, 16);
                float var14 = this.ui.ease("list" + var9, var12 ? 1.0F : 0.0F);
                GuiUtil.roundedRect(var1, var16, var17, var11, 16, 8, Ui.blend(var13 ? 1073741824 : 1610612736, Theme.accent(224), var14));
                var1.text(this.font, var10, var16 + 8, var17 + 4, var12 ? Theme.onAccent() : -724230, false);
                int var15 = var9;
                this.ui.hit(var16, var17, var11, 16, () -> {
                    var5.petList = var15;
                    AltarMacroClient.config().save();
                    GuiUtil.clickSound();
                });
                var16 += var11 + 4;
            }
        }
    }

    @Override
    protected boolean isCardSlot(int var1) {
        return this.used.contains(var1) || isPet(this.item(var1));
    }

    @Override
    protected boolean showButton(String var1) {
        return !AltarMacroClient.config().dungeons.petHiddenButtons.contains(var1);
    }

    @Override
    protected void seenButton(String var1) {
        List var2 = AltarMacroClient.config().dungeons.petButtons;
        if (!var1.isEmpty() && !var2.contains(var1) && !this.isPreview()) {
            var2.add(var1);
            AltarMacroClient.config().save();
        }
    }

    @Override
    protected void drawCards(GuiGraphicsExtractor var1, int var2, int var3) {
        List var4 = this.pets();
        this.used.clear();
        this.used.addAll(var4);
        MacroConfig.MenuLook var5 = this.look();
        int[] var6 = this.grid(var4.size());
        this.hoveredPet = -1;
        this.drawLists(var1, var6[1], var2, var3);
        boolean var7 = false;

        for (Slot var9 : this.chest()) {
            if (!var9.getItem().isEmpty()) {
                var7 = true;
                break;
            }
        }

        if (var4.isEmpty() && var7) {
            String var24 = "No pets in this list on this page";
            var1.text(this.font, var24, (this.width - this.font.width(var24)) / 2, var6[1] + 10, -6382936, false);
        }

        for (int var25 = 0; var25 < var4.size(); var25++) {
            int var26 = (Integer)var4.get(var25);
            ItemStack var10 = this.item(var26);
            int[] var11 = this.cardPos(var6, var25);
            boolean var12 = summoned(var10);
            float var13 = this.card(var1, "pet" + var26, var11[0], var11[1], var2, var3, var12);
            int var14 = var11[1] - Math.round(2.0F * var13);
            int var15 = AltarMacroClient.config().dungeons.petDisplay;
            if (var15 == 0) {
                int var16 = Math.max(16, Math.min(Math.min(var5.cardW, var5.cardH) - 10, 48));
                this.bigItem(var1, var10, var11[0] + (var5.cardW - var16) / 2, var14 + (var5.cardH - var16) / 2, var16 / 16.0F);
            } else {
                int var27 = Math.max(16, Math.min(var5.cardH - 10, 32));
                this.bigItem(var1, var10, var11[0] + 6, var14 + (var5.cardH - var27) / 2, var27 / 16.0F);
                int var17 = var11[0] + 6 + var27 + 6;
                int var18 = var11[0] + var5.cardW - 6 - var17;
                FormattedCharSequence var19 = Language.getInstance().getVisualOrder(this.font.substrByWidth(petName(var10), var18));
                boolean var20 = var15 == 2 && var5.cardH >= 30;
                int var21 = var14 + var5.cardH / 2 - (var20 ? 10 : 4);
                var1.text(this.font, var19, var17, var21, -724230, false);
                if (var20) {
                    String var22 = level(var10);
                    String var23 = var12 ? (var22.isEmpty() ? "Summoned" : var22 + "  ·  Summoned") : var22;
                    var1.text(this.font, this.font.plainSubstrByWidth(var23, var18), var17, var21 + 12, var12 ? var5.active : -6382936, false);
                }
            }

            if (Ui.in(var2, var3, var11[0], var11[1], var5.cardW, var5.cardH)) {
                this.hoverItem = var10;
                this.hoveredPet = var26;
            }

            this.ui.hit(var11[0], var11[1], var5.cardW, var5.cardH, () -> {
                this.click(var26);
                PetQuick.closeSoon();
            });
        }
    }
}
