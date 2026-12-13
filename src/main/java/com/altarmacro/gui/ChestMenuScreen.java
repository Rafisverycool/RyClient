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


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.joml.Matrix3x2fStack;

public abstract class ChestMenuScreen extends Screen {
    protected final AbstractContainerMenu menu;
    private final Component original;
    protected final Ui ui = new Ui();
    private final Ui chrome = new Ui();
    private final long opened = System.currentTimeMillis();
    private float drawScale = 1.0F;
    protected Screen previewParent;
    private boolean preview;
    private static boolean suppressed;
    protected ItemStack hoverItem;
    private final Map<Integer, ItemStack> barItems = new HashMap<>();
    private boolean hudWasHidden;
    private boolean hudHidden;

    protected boolean isPreview() {
        return this.preview;
    }

    public ChestMenuScreen asPreview(Screen var1) {
        this.preview = true;
        this.previewParent = var1;
        return this;
    }

    protected static AbstractContainerMenu fakeMenu(Map<Integer, ItemStack> var0) {
        Minecraft var1 = Minecraft.getInstance();
        SimpleContainer var2 = new SimpleContainer(54);
        var0.forEach(var2::setItem);
        return ChestMenu.sixRows(-1, var1.player.getInventory(), var2);
    }

    protected static ItemStack named(Item var0, String var1, ChatFormatting var2, String... var3) {
        ItemStack var4 = new ItemStack(var0);
        var4.set(DataComponents.CUSTOM_NAME, Component.literal(var1).withStyle(var2));
        if (var3.length > 0) {
            ArrayList var5 = new ArrayList();

            for (String var9 : var3) {
                var5.add(Component.literal(var9).withStyle(ChatFormatting.GRAY));
            }

            var4.set(DataComponents.LORE, new ItemLore(var5));
        }

        return var4;
    }

    protected ChestMenuScreen(AbstractContainerMenu var1, Component var2) {
        super(var2);
        this.menu = var1;
        this.original = var2;
    }

    protected abstract MacroConfig.MenuLook look();

    protected abstract void drawCards(GuiGraphicsExtractor var1, int var2, int var3);

    protected abstract boolean isCardSlot(int var1);

    public static void replace(Minecraft var0, BiFunction<AbstractContainerScreen<?>, String, ChestMenuScreen> var1) {
        if (var0.gui.screen() instanceof AbstractContainerScreen var2 && !HandsOff.macroRunning() && !suppressed) {
            String var5 = ChatFormatting.stripFormatting(var2.getTitle().getString());
            if (var5 != null) {
                ChestMenuScreen var4 = var1.apply(var2, var5);
                if (var4 != null) {
                    var0.gui.setScreen(var4);
                }
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (suppressed && var0.gui.screen() == null) {
            suppressed = false;
        }
    }

    protected List<Slot> chest() {
        ArrayList var1 = new ArrayList();

        for (Slot var3 : this.menu.slots) {
            if (!(var3.container instanceof Inventory)) {
                var1.add(var3);
            }
        }

        return var1;
    }

    protected int rows() {
        return Math.max(1, this.chest().size() / 9);
    }

    protected ItemStack item(int var1) {
        return var1 >= 0 && var1 < this.menu.slots.size() ? this.menu.slots.get(var1).getItem() : ItemStack.EMPTY;
    }

    protected static String name(ItemStack var0) {
        return InventoryHelper.name(var0).trim();
    }

    protected static String lower(ItemStack var0) {
        return name(var0).toLowerCase(Locale.ROOT);
    }

    protected static boolean filler(ItemStack var0) {
        if (var0.isEmpty()) {
            return true;
        } else {
            String var1 = BuiltInRegistries.ITEM.getKey(var0.getItem()).getPath();
            return var1.contains("glass_pane") || name(var0).isBlank();
        }
    }

    protected static boolean control(ItemStack var0) {
        String var1 = lower(var0);
        return var1.contains("next page")
            || var1.contains("previous page")
            || var1.equals("close")
            || var1.contains("go back")
            || var1.startsWith("back")
            || var1.contains("menu");
    }

    protected void click(int var1) {
        Minecraft var2 = Minecraft.getInstance();
        if (this.preview) {
            GuiUtil.clickSound();
        } else if (var2.player != null && var2.gameMode != null && var1 >= 0) {
            var2.gameMode.handleContainerInput(this.menu.containerId, var1, 0, ContainerInput.PICKUP, var2.player);
            GuiUtil.clickSound();
        }
    }

    protected int[] grid(int var1) {
        MacroConfig.MenuLook var2 = this.look();
        int var3 = Math.max(1, Math.min(9, var2.perRow));
        int var4 = Math.max(1, Math.min(var3, var1));
        int var5 = Math.max(1, (var1 + var3 - 1) / var3);
        int var6 = var4 * var2.cardW + (var4 - 1) * var2.gap;
        int var7 = var5 * var2.cardH + (var5 - 1) * var2.gap;
        return new int[]{(this.width - var6) / 2, (this.height - var7) / 2 - 10, var3};
    }

    protected int[] cardPos(int[] var1, int var2) {
        MacroConfig.MenuLook var3 = this.look();
        return new int[]{var1[0] + var2 % var1[2] * (var3.cardW + var3.gap), var1[1] + var2 / var1[2] * (var3.cardH + var3.gap)};
    }

    protected float card(GuiGraphicsExtractor var1, String var2, int var3, int var4, int var5, int var6, boolean var7) {
        MacroConfig.MenuLook var8 = this.look();
        boolean var9 = Ui.in(var5, var6, var3, var4, var8.cardW, var8.cardH);
        float var10 = this.ui.ease(var2, var9 ? 1.0F : 0.0F);
        int var11 = var7 ? var8.active : Ui.blend(822083583, var8.hover, var10);
        if (!var8.border && !var7) {
            GuiUtil.roundedRect(
                var1,
                var3,
                var4 - Math.round(2.0F * var10),
                var8.cardW,
                var8.cardH,
                var8.radius,
                Ui.blend(var8.card, 1610612736 | var8.hover & 16777215, var10 * 0.5F)
            );
        } else {
            GuiUtil.roundedPanel(var1, var3, var4 - Math.round(2.0F * var10), var8.cardW, var8.cardH, var8.radius, var8.card, var11);
        }

        return var10;
    }

    protected void bigItem(GuiGraphicsExtractor var1, ItemStack var2, int var3, int var4, float var5) {
        GuiUtil.item(var1, var2, var3, var4, 16.0F * var5);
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
        int var6 = this.look().bg;
        var1.fill(0, 0, this.width, this.height, Math.round((var6 >>> 24) * var5) << 24 | var6 & 16777215);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        this.ui.begin();
        this.chrome.begin();
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 180.0F);
        this.drawScale = Math.max(0.5F, Math.min(2.0F, this.look().scale / 100.0F)) * (0.92F + 0.08F * (1.0F - (1.0F - var5) * (1.0F - var5) * (1.0F - var5)));
        Matrix3x2fStack var6 = var1.pose();
        var6.pushMatrix();
        var6.translate(this.width / 2.0F, this.height / 2.0F);
        var6.scale(this.drawScale, this.drawScale);
        var6.translate(-this.width / 2.0F, -this.height / 2.0F);
        this.drawCards(var1, (int)this.lx(var2), (int)this.ly(var3));
        var6.popMatrix();
        this.drawBar(var1, var2, var3);
        if (this.hoverItem != null && !this.hoverItem.isEmpty()) {
            var1.setTooltipForNextFrame(this.font, this.hoverItem, var2, var3);
        }

        this.hoverItem = null;
    }

    protected static String buttonName(ItemStack var0) {
        return name(var0).replaceAll("[+-]?\\d[\\d,.]*", "").replaceAll("\\s+", " ").trim();
    }

    protected boolean showButton(String var1) {
        return true;
    }

    protected void seenButton(String var1) {
    }

    private void drawBar(GuiGraphicsExtractor var1, int var2, int var3) {
        String var4 = this.original.getString();
        var1.text(this.font, this.original, (this.width - this.font.width(var4)) / 2, 10, -724230, true);
        ArrayList<int[]> var5 = new ArrayList<>();

        for (Slot var7 : this.chest()) {
            ItemStack var8 = var7.getItem();
            if (this.isCardSlot(var7.index)) {
                this.barItems.remove(var7.index);
            } else {
                if (filler(var8)) {
                    if (!this.barItems.containsKey(var7.index)) {
                        continue;
                    }
                } else {
                    this.barItems.put(var7.index, var8.copy());
                }

                this.seenButton(buttonName(this.barItems.get(var7.index)));
                if (this.showButton(buttonName(this.barItems.get(var7.index)))) {
                    var5.add(new int[]{var7.index});
                }
            }
        }

        ArrayList<String> var16 = new ArrayList<>();

        for (int[] var19 : var5) {
            var16.add(this.font.plainSubstrByWidth(name(this.barItems.get(var19[0])), 110));
        }

        var16.add("Original menu");
        int var18 = 0;

        for (String var9 : var16) {
            var18 += this.font.width(var9) + 30;
        }

        int var21 = (this.width - var18 + 6) / 2;
        int var22 = this.height - 26;

        for (int var10 = 0; var10 < var16.size(); var10++) {
            String var11 = var16.get(var10);
            int var12 = this.font.width(var11) + 24;
            int var13 = var10;
            boolean var14 = var10 == var16.size() - 1;
            if (!var14) {
                ItemStack var15 = this.barItems.get(var5.get(var10)[0]);
                if (Ui.in(var2, var3, var21, var22, var12, 18)) {
                    this.hoverItem = var15;
                }
            }

            this.chrome.button(var1, this.font, "bar" + var10, var14 ? var11 : "  " + var11, var21, var22, var12, 18, var2, var3, false, () -> {
                if (var14) {
                    this.showOriginal();
                } else {
                    this.click(var5.get(var13)[0]);
                }
            });
            if (!var14) {
                this.bigItem(var1, this.barItems.get(var5.get(var10)[0]), var21 + 4, var22 + 3, 0.75F);
            }

            var21 += var12 + 6;
        }
    }

    private void showOriginal() {
        Minecraft var1 = Minecraft.getInstance();
        if (!this.preview) {
            suppressed = true;
            if (this.menu instanceof ChestMenu var2 && var1.player != null) {
                var1.gui.setScreen(new ContainerScreen(var2, var1.player.getInventory(), this.original));
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (this.chrome.click(var1.x(), var1.y())) {
            return true;
        } else {
            this.ui.click(this.lx(var1.x()), this.ly(var1.y()));
            return true;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        Minecraft var2 = Minecraft.getInstance();
        if (var1.key() != 41 && !var2.options.keyInventory.matches(var1)) {
            return super.keyPressed(var1);
        } else {
            this.onClose();
            return true;
        }
    }

    @Override
    public void onClose() {
        Minecraft var1 = Minecraft.getInstance();
        if (this.preview) {
            var1.gui.setScreen(this.previewParent);
        } else if (var1.player != null) {
            var1.player.closeContainer();
        } else {
            var1.gui.setScreen(null);
        }
    }

    @Override
    public void added() {
        super.added();
        net.minecraft.client.gui.Hud var1 = Minecraft.getInstance().gui.hud;
        this.hudWasHidden = var1.isHidden();
        if (!this.hudWasHidden) {
            var1.toggle();
        }

        this.hudHidden = true;
    }

    @Override
    public void removed() {
        net.minecraft.client.gui.Hud var1 = Minecraft.getInstance().gui.hud;
        if (this.hudHidden && !this.hudWasHidden && var1.isHidden()) {
            var1.toggle();
        }

        this.hudHidden = false;
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
