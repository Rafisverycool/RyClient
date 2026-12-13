package com.altarmacro.gui.recorder;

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
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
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


import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public class RenameRecordingScreen extends Screen {
    private static final int W = 240;
    private static final int H = 92;
    private final String original;
    private final Screen parent;
    private EditBox box;
    private int x;
    private int y;
    private final long opened = System.currentTimeMillis();

    public RenameRecordingScreen(String var1, Screen var2) {
        super(Component.literal("Name recording"));
        this.original = var1;
        this.parent = var2;
    }

    @Override
    protected void init() {
        this.x = (this.width - 240) / 2;
        this.y = (this.height - 92) / 2;
        String var1 = this.box != null ? this.box.getValue() : this.original;
        this.box = new EditBox(this.font, this.x + 16, this.y + 38, 208, 12, Component.literal("Name"));
        this.box.setBordered(false);
        this.box.setMaxLength(40);
        this.box.setValue(var1);
        this.box.setHint(Component.literal(this.original));
        this.addRenderableWidget(this.box);
        this.setInitialFocus(this.box);
        this.box.moveCursorToEnd(false);
        this.box.setHighlightPos(0);
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Keep name"), var1x -> this.done(false)).bounds(this.x + 240 - 172, this.y + 92 - 28, 76, 18).build()
        );
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Save"), var1x -> this.done(true)).bounds(this.x + 240 - 90, this.y + 92 - 28, 76, 18).primary().build()
        );
    }

    private void done(boolean var1) {
        Minecraft var2 = Minecraft.getInstance();
        if (var1) {
            String var3 = Recorder.rename(this.original, this.box.getValue());
            if (var3 != null && !var3.equals(this.original) && var2.player != null) {
                var2.player.sendSystemMessage(Component.literal("Renamed to \"" + var3 + "\"."));
            }

            MyomScreen.select(var3 != null ? var3 : this.original);
        }

        var2.gui.setScreen(this.parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        float var5 = Math.min(1.0F, (float)(System.currentTimeMillis() - this.opened) / 150.0F);
        var1.fill(0, 0, this.width, this.height, Math.round(144.0F * var5) << 24);
        GuiUtil.roundedPanel(var1, this.x, this.y, 240, 92, 10, Theme.panel() | -268435456, Theme.edge());
        GuiUtil.roundedRect(var1, this.x + 12, this.y + 34, 216, 19, 6, this.box != null && this.box.isFocused() ? Theme.accent() : 822083583);
        GuiUtil.roundedRect(var1, this.x + 13, this.y + 35, 214, 17, 5, Theme.field());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        var1.text(this.font, "Name your recording", this.x + 16, this.y + 12, -724230, false);
        var1.text(this.font, "Letters, numbers, - and _", this.x + 16, this.y + 23, -6382936, false);
    }

    @Override
    public boolean keyPressed(KeyEvent var1) {
        if (var1.key() == 40 || var1.key() == 88) {
            this.done(true);
            return true;
        } else if (var1.key() == 41) {
            this.done(false);
            return true;
        } else {
            return super.keyPressed(var1);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
