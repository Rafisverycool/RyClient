package com.ryclient.gui.misc;

import com.ryclient.gui.Theme;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.Ui;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class MiscScreen extends BrowserScreen {
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;
    private EditBox nameBox;
    private boolean textOn;
    private static final String[] SECTIONS = new String[]{"Player", "Storage", "Quests"};
    private final int[] sectionY = new int[SECTIONS.length];
    private int scroll;
    private int maxScroll;

    @Override
    public void removed() {
        if (this.textOn) {
            GuiUtil.textInput(this.nameBox, false);
        }

        this.textOn = false;
        super.removed();
    }

    /** Open the Misc page scrolled to the Quests section. */
    public static void openQuests() {
        MiscScreen m = new MiscScreen();
        m.jumpQuests = true;
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(m);
    }

    private boolean jumpQuests;

    public MiscScreen() {
        super(Component.literal("Misc"), Tabs.Tab.MISC);
    }

    private static MacroConfig.MiscCfg cfg() {
        return RyClient.config().misc;
    }

    private static void save() {
        RyClient.config().save();
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
        this.nameBox = new EditBox(this.font, 0, 0, 180, 10, Component.literal("Fake name"));
        this.nameBox.setBordered(false);
        this.nameBox.setMaxLength(32);
        this.nameBox.setTextColor(-724230);
        this.nameBox.setHint(Component.literal("Fake name").withStyle(ChatFormatting.DARK_GRAY));
        this.nameBox.setValue(cfg().fakeName);
        this.nameBox.setResponder(var0 -> {
            cfg().fakeName = var0;
            save();
        });
        this.addWidget(this.nameBox);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        BrowserScreen.background(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        MacroConfig.MiscCfg var5 = cfg();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack var6 = var1.pose();
        var6.pushMatrix();
        var6.translate(this.left + 12, this.top + 9);
        var6.scale(1.4F, 1.4F);
        var1.text(this.font, "Misc", 0, 0, -724230, false);
        var6.popMatrix();
        var1.text(this.font, "Small extras", this.left + 12 + Math.round(this.font.width("Misc") * 1.4F) + 16, this.top + 11, -6382936, false);
        int var7 = this.top + 34;
        int var8 = this.height - var7 - 10;
        GuiUtil.roundedPanel(var1, this.left, var7, this.w, var8, 9, Theme.panel(), 553648127);
        int var9 = Math.min(150, this.w / 4);
        int var10 = this.left + var9 + 16;
        int var11 = this.w - var9 - 30;
        int var12 = var7 + 6;
        int var13 = var7 + var8 - 6;
        var1.text(this.font, "CATEGORIES", this.left + 12, var7 + 12, -8948865, false);
        int var14 = 0;

        for (int var15 = 1; var15 < SECTIONS.length; var15++) {
            if (this.scroll + 20 >= this.sectionY[var15] - var12) {
                var14 = var15;
            }
        }

        int var23 = var7 + 28;

        for (int var16 = 0; var16 < SECTIONS.length; var16++) {
            boolean var17 = var16 == var14;
            boolean var18 = Ui.in(var2, var3, this.left + 6, var23 - 4, var9 - 12, 16);
            float var19 = this.ui.ease("cat" + var16, var17 ? 1.0F : (var18 ? 0.5F : 0.0F));
            if (var19 > 0.01F) {
                GuiUtil.roundedRect(var1, this.left + 6, var23 - 4, var9 - 12, 16, 5, Ui.blend(16777215, 352321535, var19));
            }

            if (var17) {
                var1.fill(this.left + 6, var23 - 3, this.left + 8, var23 + 11, Theme.accent());
            }

            com.ryclient.gui.render.Icons.draw(var1, com.ryclient.gui.render.Icons.forSection(SECTIONS[var16]), this.left + 14, var23 - 1, 10, var17 ? Theme.accent() : -6382936);
            var1.text(this.font, SECTIONS[var16], this.left + 29, var23, var17 ? Theme.accent() : -724230, false);
            int var20 = var16;
            this.ui.hit(this.left + 6, var23 - 4, var9 - 12, 16, () -> this.scroll = Math.max(0, Math.min(this.maxScroll, this.sectionY[var20] - var12 - 2)));
            var23 += 18;
        }

        var1.enableScissor(var10 - 4, var12, var10 + var11 + 6, var13);
        this.ui.clip(var12, var13);
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll));
        int var24 = var12 + 4 - this.scroll;
        this.sectionY[0] = var24 + this.scroll;
        Ui.section(var1, this.font, "Player", var10, var24, var11);
        var24 += 16;
        Ui.card(var1, var10, var24, var11, 62);
        Ui.label(var1, this.font, "Name changer", "Shows another name wherever yours is drawn. Only you see it.", var10 + 10, var24 + 7, var11 - 60);
        this.ui.toggle(var1, "name", var10 + var11 - 36, var24 + 12, var5.nameOn, () -> {
            var5.nameOn = !var5.nameOn;
            save();
        });
        int var30 = var10 + 10;
        int var31 = var24 + 36;
        int var32 = Math.min(200, var11 - 20);
        boolean var33 = Ui.in(var2, var3, var30, var31, var32, 18);
        boolean var21 = this.nameBox.isFocused();
        if (var21 != this.textOn) {
            this.textOn = var21;
            GuiUtil.textInput(this.nameBox, var21);
        }

        GuiUtil.roundedRect(var1, var30, var31, var32, 18, 6, var21 ? Theme.accent() : (var33 ? 822083583 : 419430399));
        GuiUtil.roundedRect(var1, var30 + 1, var31 + 1, var32 - 2, 16, 5, Theme.field());
        this.nameBox.setX(var30 + 7);
        this.nameBox.setY(var31 + 5);
        this.nameBox.setWidth(var32 - 14);
        this.nameBox.visible = var31 >= var12 && var31 + 18 <= var13;
        if (this.nameBox.visible) {
            this.nameBox.extractRenderState(var1, var2, var3, var4);
        }

        var24 += 66;
        Ui.card(var1, var10, var24, var11, 36);
        Ui.label(var1, this.font, "Hide server ID", "Removes the server ID (m12AB) from the scoreboard and tab list.", var10 + 10, var24 + 7, var11 - 60);
        this.ui.toggle(var1, "srv", var10 + var11 - 36, var24 + 12, var5.hideServerId, () -> {
            var5.hideServerId = !var5.hideServerId;
            save();
        });
        var24 += 50;
        this.sectionY[1] = var24 + this.scroll;
        Ui.section(var1, this.font, "Storage", var10, var24, var11);
        var24 += 16;
        Ui.card(var1, var10, var24, var11, 36);
        Ui.label(
            var1, this.font, "Storage search", "Search box on ender chest and backpack menus; matches light up (Ctrl+F).", var10 + 10, var24 + 7, var11 - 60
        );
        this.ui.toggle(var1, "store", var10 + var11 - 36, var24 + 12, var5.storageSearch, () -> {
            var5.storageSearch = !var5.storageSearch;
            save();
        });
        var24 += 40;
        if (var5.storageSearch) {
            Ui.card(var1, var10, var24, var11, 36);
            Ui.label(var1, this.font, "Search in every chest", "Show the search box on all chest menus, not just storage.", var10 + 10, var24 + 7, var11 - 60);
            this.ui.toggle(var1, "storeAll", var10 + var11 - 36, var24 + 12, var5.searchEveryChest, () -> {
                var5.searchEveryChest = !var5.searchEveryChest;
                save();
            });
            var24 += 40;
        }

        var24 += 10;
        this.sectionY[2] = var24 + this.scroll;
        Ui.section(var1, this.font, "Quests", var10, var24, var11);
        var24 += 16;
        Ui.card(var1, var10, var24, var11, 36);
        Ui.label(var1, this.font, "Go back after dying", "Respawns and carries on with the step instead of stopping.", var10 + 10, var24 + 7, var11 - 60);
        this.ui.toggle(var1, "qresp", var10 + var11 - 36, var24 + 12, var5.questRespawn, () -> {
            var5.questRespawn = !var5.questRespawn;
            save();
        });
        var24 += 40;
        String[][] slots = {{"Weapon slot", "Held for kill steps."}, {"Pickaxe slot", "Held for mining steps."},
            {"Axe slot", "Held for chopping steps."}, {"Hoe slot", "Held for farming / collecting steps."}};
        for (int qi = 0; qi < slots.length; qi++) {
            final int fq = qi;
            int cur = switch (qi) { case 0 -> var5.questWeaponSlot; case 1 -> var5.questPickSlot; case 2 -> var5.questAxeSlot; default -> var5.questHoeSlot; };
            Ui.card(var1, var10, var24, var11, 36);
            Ui.label(var1, this.font, slots[qi][0], slots[qi][1] + " Click to change, Auto finds it by name.", var10 + 10, var24 + 7, var11 - 80);
            this.ui.button(var1, this.font, "qslot" + qi, cur == 0 ? "Auto" : "Slot " + cur, var10 + var11 - 64, var24 + 10, 54, 16, var2, var3, cur != 0, () -> {
                int n = (switch (fq) { case 0 -> var5.questWeaponSlot; case 1 -> var5.questPickSlot; case 2 -> var5.questAxeSlot; default -> var5.questHoeSlot; } + 1) % 10;
                switch (fq) {
                    case 0 -> var5.questWeaponSlot = n;
                    case 1 -> var5.questPickSlot = n;
                    case 2 -> var5.questAxeSlot = n;
                    default -> var5.questHoeSlot = n;
                }
                save();
            });
            var24 += 40;
        }

        int var22 = var24 + this.scroll - var12;
        this.maxScroll = Math.max(0, var22 + 10 - (var13 - var12));
        if (this.jumpQuests) {
            this.jumpQuests = false;
            this.scroll = Math.max(0, Math.min(this.maxScroll, this.sectionY[2] - var12 - 2));
        }
        this.ui.unclip();
        var1.disableScissor();
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        this.scroll = Math.max(0, Math.min(this.maxScroll, this.scroll - (int)Math.signum(var7) * 24));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, RyClient.macro())) {
            return true;
        } else if (this.nameBox.visible && this.nameBox.isMouseOver(var1.x(), var1.y())) {
            this.setFocused(this.nameBox);
            this.nameBox.setFocused(true);
            if (!this.nameBox.mouseClicked(var1, var2)) {
            }

            return true;
        } else {
            if (this.getFocused() == this.nameBox) {
                this.nameBox.setFocused(false);
                this.setFocused(null);
            }

            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (this.nameBox.isFocused()) {
            if (var1.key() != 41 && var1.key() != 40 && var1.key() != 88) {
                this.nameBox.keyPressed(var1);
                return true;
            } else {
                this.nameBox.setFocused(false);
                this.setFocused(null);
                return true;
            }
        } else {
            return super.keyPressed(var1);
        }
    }

    @Override
    public boolean charTyped(CharacterEvent var1) {
        return this.nameBox.isFocused() ? this.nameBox.charTyped(var1) : super.charTyped(var1);
    }
}
