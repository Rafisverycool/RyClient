package com.altarmacro.gui.scheduler;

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
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

public class BreakScreen extends Screen {
    public BreakScreen() {
        super(Component.literal("Scheduler break"));
    }

    @Override
    protected void init() {
        int var1 = this.width / 2;
        int var2 = this.height / 2 + 14;
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Join now"), var0 -> Scheduler.join(Minecraft.getInstance()))
                .bounds(var1 - 106, var2, 100, 20)
                .primary()
                .build()
        );
        this.addRenderableWidget(FlatButton.builder(Component.literal("Stop scheduler"), var0 -> {
            Minecraft var1x = Minecraft.getInstance();
            Scheduler.stop(var1x, null);
            var1x.gui.setScreen(new TitleScreen());
        }).bounds(var1 + 6, var2, 100, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        String var5 = "Scheduler";
        String var6 = Scheduler.status();
        var1.text(this.font, var5, (this.width - this.font.width(var5)) / 2, this.height / 2 - 24, -724230, true);
        var1.text(this.font, var6, (this.width - this.font.width(var6)) / 2, this.height / 2 - 8, -6382936, true);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
