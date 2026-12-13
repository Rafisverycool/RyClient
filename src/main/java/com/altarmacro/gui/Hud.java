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


import com.altarmacro.fish.config.ModConfig;
import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Hud {
    private Hud() {
    }

    public static void draw(GuiGraphicsExtractor var0, Minecraft var1) {
        if (var1.player != null) {
            Font var2 = var1.font;
            ArrayList var3 = new ArrayList();
            long var5 = System.currentTimeMillis();
            int var4;
            if (Recorder.countingDown()) {
                var3.add("Recording in " + Recorder.countdownSeconds() + "…");
                var4 = -2075061;
            } else if (Recorder.recording()) {
                var3.add((var5 / 500L % 2L == 0L ? "●" : "○") + " REC " + Recorder.clock(Recorder.recordTicks()));
                var4 = -2075061;
            } else if (Recorder.playing()) {
                var3.add(
                    "▶ "
                        + Recorder.playingName()
                        + "  "
                        + Recorder.clock(Recorder.playPos())
                        + " / "
                        + Recorder.clock(Recorder.playLength())
                        + (Recorder.looping() ? "  ⟳" : "")
                );
                var4 = Theme.accent();
            } else {
                var4 = Theme.accent();
            }

            if (Hunter.running() && ModConfig.get().hunt.mode == 1) {
                var3.add(Hunter.forestWhisperStats());
            }

            if (NpcFinder.running()) {
                var3.add(NpcFinder.status());
            }

            if (Scheduler.running()) {
                var3.add("Schedule " + Scheduler.status());
            }

            if (KeyHolder.heldCount() > 0) {
                ArrayList var7 = new ArrayList();

                for (String var9 : KeyHolder.active()) {
                    Key var10 = KeyHolder.key(var9);
                    if (var10 != null) {
                        var7.add(var10.getDisplayName().getString());
                    }

                    if (var7.size() == 4) {
                        break;
                    }
                }

                String var12 = KeyHolder.heldCount() > 4 ? " +" + (KeyHolder.heldCount() - 4) : "";
                var3.add("Holding " + String.join(" ", var7) + var12);
            }

            if (!var3.isEmpty()) {
                String var11 = String.join("   •   ", var3);
                int var13 = var2.width(var11) + 16;
                int var14 = (var0.guiWidth() - var13) / 2;
                byte var15 = 4;
                GuiUtil.roundedRect(var0, var14, var15, var13, 15, 7, -1340861936);
                GuiUtil.roundedRect(var0, var14, var15 + 13, var13, 2, 1, var4 & 16777215 | -1879048192);
                var0.text(var2, var11, var14 + 8, var15 + 4, -593430, false);
            }
        }
    }
}
