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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.joml.Matrix3x2fStack;

public class LeapScreen extends Screen {
    private static final Pattern CLASS = Pattern.compile("\\((Archer|Berserk|Healer|Mage|Tank|DEAD|EMPTY)\\b");
    private int CW = 180;
    private int CH = 60;
    private int HGAP = 56;
    private int VGAP = 16;
    private int RAD = 12;
    private int FS = 32;
    private boolean BORDER = true;
    private final AbstractContainerMenu menu;
    private final Screen parent;
    private final Ui ui = new Ui();
    private final long opened = System.currentTimeMillis();
    private boolean clicked;
    private static final Map<String, ItemStack> CLASS_ICONS = new HashMap<>();
    private static final String[] PREVIEW_NAMES = new String[]{"Alex", "Steve", "Noor", "Kai", "Zoe"};
    private int x0;
    private int y0;
    private int dragFrom = -1;
    private int grabDx;
    private int grabDy;
    private int dropFor = -1;
    private static final String[] CLASSES = new String[]{"Archer", "Berserk", "Healer", "Mage", "Tank"};
    private static final int ROW_H = 16;

    private void readLayout() {
        MacroConfig.DungeonsCfg var1 = cfg();
        this.CW = Math.max(120, Math.min(320, var1.leapCardW));
        this.CH = Math.max(40, Math.min(120, var1.leapCardH));
        this.HGAP = Math.max(0, Math.min(200, var1.leapGapX));
        this.VGAP = Math.max(0, Math.min(100, var1.leapGapY));
        this.RAD = Math.max(0, Math.min(40, var1.leapRadius));
        this.FS = Math.max(16, Math.min(this.CH - 8, var1.leapFace));
        this.BORDER = var1.leapBorder;
    }

    public LeapScreen(AbstractContainerMenu var1) {
        super(Component.literal("Spirit Leap"));
        this.menu = var1;
        this.parent = var1 == null ? Minecraft.getInstance().gui.screen() : null;
    }

    private static MacroConfig.DungeonsCfg cfg() {
        return AltarMacroClient.config().dungeons;
    }

    public static void tick(Minecraft var0) {
        MacroConfig var1 = AltarMacroClient.config();
        if (var1.moduleOn("DUNGEONS") && var1.dungeons.leapOn && !HandsOff.macroRunning() && var0.gui.screen() instanceof AbstractContainerScreen var2) {
            String var4 = ChatFormatting.stripFormatting(var2.getTitle().getString());
            if (var4 != null && var4.contains("Spirit Leap")) {
                var0.gui.setScreen(new LeapScreen(var2.getMenu()));
            }
        }
    }

    public static int classColor(String var0) {
        return switch (var0) {
            case "Archer" -> -22016;
            case "Berserk" -> -2079430;
            case "Healer" -> -37889;
            case "Mage" -> -11147521;
            case "Tank" -> -12595366;
            default -> -7697770;
        };
    }

    private static ItemStack classIcon(String var0) {
        return CLASS_ICONS.computeIfAbsent(var0, var0x -> {
            return switch (var0x) {
                case "Mage" -> new ItemStack(Items.BLAZE_ROD);
                case "Archer" -> new ItemStack(Items.BOW);
                case "Berserk" -> new ItemStack(Items.IRON_SWORD);
                case "Healer" -> new ItemStack(Items.GLISTERING_MELON_SLICE);
                case "Tank" -> new ItemStack(Items.IRON_CHESTPLATE);
                default -> null;
            };
        });
    }

    private List<LeapScreen.Mate> arranged() {
        List<String> var1 = cfg().leapOrder;
        if (this.menu == null) {
            ArrayList var11 = new ArrayList();

            for (int var12 = 0; var12 < 4; var12++) {
                var11.add(new LeapScreen.Mate(PREVIEW_NAMES[var12], var1.get(var12), false, ItemStack.EMPTY, -1));
            }

            return var11;
        } else {
            List<LeapScreen.Mate> var2 = this.mates();
            int var3 = Math.max(4, var2.size());
            LeapScreen.Mate[] var4 = new LeapScreen.Mate[var3];
            ArrayList<LeapScreen.Mate> var5 = new ArrayList<>();

            for (LeapScreen.Mate var7 : var2) {
                int var8 = var1.indexOf(var7.cls());
                if (var8 >= 0 && var8 < 4 && var4[var8] == null) {
                    var4[var8] = var7;
                } else {
                    var5.add(var7);
                }
            }

            var5.sort(Comparator.comparingInt(var1xx -> {
                int var2x = var1.indexOf(var1xx.cls());
                return var2x < 0 ? 99 : var2x;
            }));

            for (LeapScreen.Mate var15 : var5) {
                for (int var17 = 0; var17 < var3; var17++) {
                    if (var4[var17] == null) {
                        var4[var17] = var15;
                        break;
                    }
                }
            }

            ArrayList var14 = new ArrayList();

            for (LeapScreen.Mate var10 : var4) {
                var14.add(var10);
            }

            return var14;
        }
    }

    private List<LeapScreen.Mate> mates() {
        ArrayList var1 = new ArrayList();
        List<String> var2 = this.tabLines();

        for (int var3 = 0; var3 < this.menu.slots.size(); var3++) {
            Slot var4 = this.menu.slots.get(var3);
            if (!(var4.container instanceof Inventory)) {
                ItemStack var5 = var4.getItem();
                if (var5.is(Items.PLAYER_HEAD)) {
                    String var6 = InventoryHelper.name(var5).trim();
                    if (!var6.isEmpty()) {
                        String var7 = "";
                        boolean var8 = false;

                        for (String var10 : var2) {
                            if (var10.contains(var6)) {
                                Matcher var11 = CLASS.matcher(var10);
                                if (var11.find()) {
                                    if (var11.group(1).equals("DEAD")) {
                                        var8 = true;
                                    } else {
                                        var7 = var11.group(1);
                                    }
                                }
                            }
                        }

                        if (var7.isEmpty()) {
                            for (String var13 : InventoryHelper.lore(var5)) {
                                Matcher var14 = Pattern.compile("(Archer|Berserk|Healer|Mage|Tank)").matcher(var13);
                                if (var14.find()) {
                                    var7 = var14.group(1);
                                    break;
                                }
                            }
                        }

                        var1.add(new LeapScreen.Mate(var6, var7, var8, var5, var3));
                    }
                }
            }
        }

        return var1;
    }

    private List<String> tabLines() {
        ArrayList var1 = new ArrayList();
        ClientPacketListener var2 = Minecraft.getInstance().getConnection();
        if (var2 == null) {
            return var1;
        } else {
            for (PlayerInfo var4 : var2.getListedOnlinePlayers()) {
                Component var5 = var4.getTabListDisplayName();
                if (var5 != null) {
                    String var6 = ChatFormatting.stripFormatting(var5.getString());
                    if (var6 != null) {
                        var1.add(var6);
                    }
                }
            }

            return var1;
        }
    }

    private void leap(LeapScreen.Mate var1) {
        if (!this.clicked) {
            Minecraft var2 = Minecraft.getInstance();
            if (this.menu != null && var2.player != null && var2.gameMode != null) {
                var2.gameMode.handleContainerInput(this.menu.containerId, var1.slot(), 0, ContainerInput.PICKUP, var2.player);
                this.clicked = true;
                if (cfg().leapAutoClose) {
                    var2.player.closeContainer();
                }
            } else {
                this.onClose();
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 120.0F);
        int var6 = MenuStyles.color("leap", 0, cfg().leapBg);
        var1.fill(0, 0, this.width, this.height, Math.round((var6 >>> 24) * var5) << 24 | var6 & 16777215);
    }

    private int[] classRow(int var1) {
        int[] var2 = this.cardPos(var1);
        return new int[]{var2[0] + 16 + this.FS + 8, var2[1] + this.CH / 2 - 2, 84, 18};
    }

    private int[] dropBox(int var1) {
        int[] var2 = this.classRow(var1);
        return new int[]{var2[0], var2[1] + var2[3] + 2, var2[2], CLASSES.length * 16 + 6};
    }

    private void setClass(int var1, String var2) {
        List var3 = cfg().leapOrder;
        int var4 = var3.indexOf(var2);
        if (var4 >= 0 && var4 != var1) {
            var3.set(var4, (String)var3.get(var1));
            var3.set(var1, var2);
            AltarMacroClient.config().save();
        }
    }

    private float scale() {
        return Math.max(0.5F, Math.min(2.0F, cfg().leapScale / 100.0F));
    }

    private double lx(double var1) {
        return (var1 - this.width / 2.0) / this.scale() + this.width / 2.0;
    }

    private double ly(double var1) {
        return (var1 - this.height / 2.0) / this.scale() + this.height / 2.0;
    }

    private int[] cardPos(int var1) {
        return new int[]{this.x0 + var1 % 2 * (this.CW + this.HGAP), this.y0 + var1 / 2 * (this.CH + this.VGAP)};
    }

    private int cardAt(double var1, double var3, int var5) {
        for (int var6 = 0; var6 < var5; var6++) {
            int[] var7 = this.cardPos(var6);
            if (var1 >= var7[0] && var1 < var7[0] + this.CW && var3 >= var7[1] && var3 < var7[1] + this.CH) {
                return var6;
            }
        }

        return -1;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        this.readLayout();
        this.ui.begin();
        List var5 = this.arranged();
        int var6 = Math.max(1, (var5.size() + 1) / 2);
        int var7 = 2 * this.CW + this.HGAP;
        int var8 = var6 * this.CH + (var6 - 1) * this.VGAP;
        this.x0 = (this.width - var7) / 2;
        this.y0 = (this.height - var8) / 2;
        if (this.menu != null && var5.stream().allMatch(Objects::isNull)) {
            String var21 = "Waiting for teammates...";
            var1.text(this.font, var21, (this.width - this.font.width(var21)) / 2, this.height / 2 - 4, -6382936, true);
        } else {
            int var9 = (int)this.lx(var2);
            int var10 = (int)this.ly(var3);
            Matrix3x2fStack var11 = var1.pose();
            var11.pushMatrix();
            float var12 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 180.0F);
            float var13 = this.scale() * (0.92F + 0.08F * (1.0F - (1.0F - var12) * (1.0F - var12) * (1.0F - var12)));
            var11.translate(this.width / 2.0F, this.height / 2.0F);
            var11.scale(var13, var13);
            var11.translate(-this.width / 2.0F, -this.height / 2.0F);

            for (int var14 = 0; var14 < var5.size(); var14++) {
                int[] var15 = this.cardPos(var14);
                LeapScreen.Mate var16 = (LeapScreen.Mate)var5.get(var14);
                if (var14 == this.dragFrom) {
                    GuiUtil.roundedPanel(var1, var15[0], var15[1], this.CW, this.CH, this.RAD, 285212671, 1090519039);
                } else if (var16 == null) {
                    GuiUtil.roundedPanel(var1, var15[0], var15[1], this.CW, this.CH, this.RAD, 536870912, 419430399);
                } else {
                    boolean var17 = this.dragFrom >= 0 && this.cardAt(var9, var10, var5.size()) == var14;
                    boolean var18 = !var16.dead() && (this.dragFrom < 0 && Ui.in(var9, var10, var15[0], var15[1], this.CW, this.CH) || var17);
                    this.drawCard(var1, var16, var15[0], var15[1], this.ui.ease("leap" + var14, var18 ? 1.0F : 0.0F), String.valueOf(var14 + 1));
                    if (this.menu == null) {
                        int[] var19 = this.classRow(var14);
                        boolean var20 = this.dragFrom < 0 && Ui.in(var9, var10, var19[0], var19[1], var19[2], var19[3]);
                        if (var20 || this.dropFor == var14) {
                            GuiUtil.roundedRect(var1, var19[0], var19[1], var19[2], var19[3], 6, 822083583);
                        }

                        var1.text(this.font, "▾", var19[0] + var19[2] - 10, var19[1] + 5, -724230, false);
                    }

                    if (!var16.dead() && this.menu != null) {
                        this.ui.hit(var15[0], var15[1], this.CW, this.CH, () -> this.leap(var16));
                    }
                }
            }

            if (this.dropFor >= 0) {
                var1.nextStratum();
                int[] var22 = this.dropBox(this.dropFor);
                GuiUtil.roundedPanel(var1, var22[0], var22[1], var22[2], var22[3], 8, -266857448, 1090519039);
                String var23 = cfg().leapOrder.get(this.dropFor);

                for (int var24 = 0; var24 < CLASSES.length; var24++) {
                    int var25 = var22[1] + 3 + var24 * 16;
                    boolean var26 = Ui.in(var9, var10, var22[0], var25, var22[2], 16);
                    if (var26 || CLASSES[var24].equals(var23)) {
                        GuiUtil.roundedRect(var1, var22[0] + 3, var25, var22[2] - 6, 16, 5, CLASSES[var24].equals(var23) ? Theme.accent(80) : 620756991);
                    }

                    ItemStack var27 = classIcon(CLASSES[var24]);
                    var11.pushMatrix();
                    var11.translate(var22[0] + 6, var25 + 2);
                    var11.scale(0.75F, 0.75F);
                    if (var27 != null) {
                        GuiUtil.item(var1, var27, 0, 0, 16.0F);
                    }

                    var11.popMatrix();
                    var1.text(this.font, CLASSES[var24], var22[0] + 22, var25 + 4, classColor(CLASSES[var24]), false);
                }
            }

            if (this.dragFrom >= 0 && this.dragFrom < var5.size() && var5.get(this.dragFrom) != null) {
                var1.nextStratum();
                this.drawCard(var1, (LeapScreen.Mate)var5.get(this.dragFrom), var9 - this.grabDx, var10 - this.grabDy - 2, 1.0F, "");
            }

            var11.popMatrix();
        }
    }

    private void drawFace(GuiGraphicsExtractor var1, LeapScreen.Mate var2, int var3, int var4, int var5) {
        Minecraft var6 = Minecraft.getInstance();
        if (this.menu == null) {
            if (var6.player != null) {
                PlayerFaceExtractor.extractRenderState(var1, var6.player.getSkin(), var3, var4, var5);
            }
        } else {
            ResolvableProfile var7 = var2.head().get(DataComponents.PROFILE);
            if (var7 != null) {
                PlayerFaceExtractor.extractRenderState(var1, var7, var3, var4, var5);
            } else {
                GuiUtil.item(var1, var2.head(), var3 + var5 / 2 - 8, var4 + var5 / 2 - 8, 16.0F);
            }
        }
    }

    private void drawCard(GuiGraphicsExtractor var1, LeapScreen.Mate var2, int var3, int var4, float var5, String var6) {
        MacroConfig.DungeonsCfg var7 = cfg();
        int var8 = MenuStyles.color("leap", 2, var7.leapHover);
        int var9 = MenuStyles.color("leap", 1, var7.leapCard);
        int var10 = var2.dead() ? -11184811 : (var7.leapClassColors ? classColor(var2.cls()) : var8);
        boolean var11 = var7.leapFullColor && !var2.dead();
        int var12 = var11 ? -805306368 | var10 & 16777215 : var9;
        int var13 = Ui.blend(var11 ? 1090519039 : 687865855, var8, var5);
        if (!this.BORDER && !(var5 > 0.01F)) {
            GuiUtil.roundedRect(var1, var3, var4, this.CW, this.CH, this.RAD, var12);
        } else {
            GuiUtil.roundedPanel(var1, var3, var4, this.CW, this.CH, this.RAD, var12, this.BORDER ? var13 : Ui.blend(var12, var8, var5));
        }

        if (var5 > 0.01F) {
            GuiUtil.roundedRect(
                var1,
                var3 + 1,
                var4 + 1,
                this.CW - 2,
                this.CH - 2,
                Math.max(0, this.RAD - 1),
                Math.round(48.0F * var5) << 24 | (var11 ? 16777215 : var8 & 16777215)
            );
        }

        int var14 = this.FS;
        this.drawFace(var1, var2, var3 + 16, var4 + (this.CH - var14) / 2, var14);
        int var15 = var3 + 16 + var14 + 10;
        Matrix3x2fStack var16 = var1.pose();
        var16.pushMatrix();
        var16.translate(var15, var4 + this.CH / 2 - 15);
        var16.scale(1.25F, 1.25F);
        var1.text(
            this.font, this.font.plainSubstrByWidth(var2.name(), (int)((this.CW - (var15 - var3) - 12) / 1.25F)), 0, 0, var2.dead() ? -8355712 : -724230, true
        );
        var16.popMatrix();
        ItemStack var17 = classIcon(var2.cls());
        int var18 = var15;
        if (var17 != null && !var2.dead()) {
            GuiUtil.item(var1, var17, var15 - 1, var4 + this.CH / 2, 16.0F);
            var18 = var15 + 18;
        }

        String var19 = var2.dead() ? "DEAD" : (var2.cls().isEmpty() ? "?" : var2.cls());
        var1.text(this.font, var19, var18, var4 + this.CH / 2 + 4, var2.dead() ? -2079430 : (var11 ? -1 : var10), var11);
        if (!var6.isEmpty()) {
            var1.text(this.font, var6, var3 + this.CW - 12 - this.font.width(var6), var4 + 8, var11 ? -1056964609 : -6382936, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        double var3 = this.lx(var1.x());
        double var5 = this.ly(var1.y());
        if (this.menu != null) {
            this.ui.click(var3, var5);
            return true;
        } else if (this.dropFor >= 0) {
            int[] var11 = this.dropBox(this.dropFor);
            int var14 = (int)Math.floor((var5 - var11[1] - 3.0) / 16.0);
            if (var3 >= var11[0] && var3 < var11[0] + var11[2] && var14 >= 0 && var14 < CLASSES.length) {
                this.setClass(this.dropFor, CLASSES[var14]);
                GuiUtil.clickSound();
            }

            this.dropFor = -1;
            return true;
        } else {
            for (int var7 = 0; var7 < 4; var7++) {
                int[] var8 = this.classRow(var7);
                if (var3 >= var8[0] && var3 < var8[0] + var8[2] && var5 >= var8[1] && var5 < var8[1] + var8[3]) {
                    this.dropFor = var7;
                    GuiUtil.clickSound();
                    return true;
                }
            }

            int var10 = this.cardAt(var3, var5, 4);
            if (var10 >= 0 && var1.button() == 1) {
                List var13 = cfg().leapOrder;
                String var9 = (String)var13.get(var10);
                var13.set(var10, (String)var13.get(4));
                var13.set(4, var9);
                AltarMacroClient.config().save();
                GuiUtil.clickSound();
            } else if (var10 >= 0) {
                int[] var12 = this.cardPos(var10);
                this.dragFrom = var10;
                this.grabDx = (int)var3 - var12[0];
                this.grabDy = (int)var5 - var12[1];
                GuiUtil.clickSound();
            } else {
                this.onClose();
            }

            return true;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent var1) {
        if (this.dragFrom >= 0) {
            int var2 = this.cardAt(this.lx(var1.x()), this.ly(var1.y()), 4);
            if (var2 >= 0 && var2 != this.dragFrom) {
                List var3 = cfg().leapOrder;
                String var4 = (String)var3.get(this.dragFrom);
                var3.set(this.dragFrom, (String)var3.get(var2));
                var3.set(var2, var4);
                AltarMacroClient.config().save();
                GuiUtil.clickSound();
            }

            this.dragFrom = -1;
            return true;
        } else {
            return super.mouseReleased(var1);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        int var2 = var1.key();
        if (this.dropFor >= 0 && var2 == 41) {
            this.dropFor = -1;
            return true;
        } else if (var2 < 30 || var2 > 38) {
            return super.keyPressed(var1);
        } else if (this.menu == null) {
            return true;
        } else {
            List var3 = this.arranged();
            int var4 = var2 - 30;
            if (var4 < var3.size() && var3.get(var4) != null && !((LeapScreen.Mate)var3.get(var4)).dead()) {
                this.leap((LeapScreen.Mate)var3.get(var4));
            }

            return true;
        }
    }

    @Override
    public void onClose() {
        Minecraft var1 = Minecraft.getInstance();
        if (this.menu != null && var1.player != null) {
            var1.player.closeContainer();
        } else {
            var1.gui.setScreen(this.parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public record Mate(String name, String cls, boolean dead, ItemStack head, int slot) {
    }
}
