package com.altarmacro.fish.ui;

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


import com.altarmacro.gui.skills.FishingScreen;
import com.altarmacro.gui.Ui;
import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.core.AutomationState;
import com.altarmacro.fish.stats.EventLog;
import com.altarmacro.fish.stats.SessionStats;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class StatusHud {
    private static final int MARGIN = 7;
    private static final int PADDING = 7;
    private static final int MIN_WIDTH = 158;
    private static final int ROW = 11;
    private static final int HEADER = 22;
    private static final int STATE_HEIGHT = 14;
    private static final int PROGRESS_HEIGHT = 20;
    private static final int TILE = 23;
    private static final int TILES_HEIGHT = 52;
    private static final int HEALTH_HEIGHT = 20;
    private static final int KEY_ROW = 13;
    private final AutomationController controller;
    private final SessionStats stats;
    private final EventLog events;
    private int lastX;
    private int lastY;
    private int lastWidth;
    private int lastHeight;

    public StatusHud(AutomationController var1, SessionStats var2, EventLog var3) {
        this.controller = var1;
        this.stats = var2;
        this.events = var3;
    }

    public void toggleVisible() {
        ModConfig.reload();
        ModConfig var1 = ModConfig.get();
        var1.showHud = !var1.showHud;
        var1.save();
    }

    int x() {
        return this.lastX;
    }

    int y() {
        return this.lastY;
    }

    int width() {
        return this.lastWidth;
    }

    int height() {
        return this.lastHeight;
    }

    boolean contains(double var1, double var3) {
        return var1 >= this.lastX && var1 < this.lastX + this.lastWidth && var3 >= this.lastY && var3 < this.lastY + this.lastHeight;
    }

    public void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("hearth", "fishing_status"), (var1, var2) -> this.draw(var1));
    }

    private void draw(GuiGraphicsExtractor var1) {
        Minecraft var2 = Minecraft.getInstance();
        ModConfig var3 = ModConfig.get();
        if (var3.showHud && var2.player != null && !var2.gui.hud.isHidden() && !(var2.gui.screen() instanceof FishingScreen) && AutoFishClient.on()) {
            ModConfig.Hud var4 = var3.hud;
            Font var5 = var2.font;
            boolean var6 = this.controller.isEnabled();
            boolean var7 = var6 && this.controller.state() == AutomationState.PAUSED;
            boolean var8 = var6 && !var4.compact;
            int var9 = Theme.stateColor(var6, this.controller.state());
            String var10 = Ui.keyName(var3.toggleKey);
            String var11 = "/autofish menu";
            String var12 = var6 ? "Stop" : "Start";
            boolean var13 = !var4.compact;
            int var14 = Math.max(158, Math.max(keyWidth(var5, var10, var12), keyWidth(var5, var11, "Menu")) + 14);
            int var15 = var14 - 14;
            List<FormattedCharSequence> var16 = var7 ? var5.split(Component.literal(Theme.capitalize(this.controller.pauseReason())), var15) : List.of();
            String var17 = !var7
                ? ""
                : (
                    !this.controller.pauseResumesAutomatically()
                        ? "Press " + var10 + " twice"
                        : ("knocked back, checking your spot".equals(this.controller.pauseReason()) ? "Resumes if spot is OK" : "Resumes when closed")
                );
            AutomationController.Progress var18 = var8 && var4.showProgress ? this.controller.progress() : null;
            boolean var19 = var8 && var4.showHealth;
            List var20 = var8 && var4.showEvents ? this.events.latest(3) : List.of();
            int var21 = 27;
            if (var6) {
                var21 += 14;
            }

            if (var7) {
                var21 += (var16.size() + 1) * 11 + 3;
            }

            if (var18 != null) {
                var21 += 20;
            }

            if (var8) {
                var21 += 52;
            }

            if (var19) {
                var21 += 20;
            }

            if (!var20.isEmpty()) {
                var21 += 5 + var20.size() * 11;
            }

            if (var13) {
                var21 += 31;
            }

            boolean var22 = var4.corner == ModConfig.Corner.TOP_RIGHT || var4.corner == ModConfig.Corner.BOTTOM_RIGHT;
            boolean var23 = var4.corner == ModConfig.Corner.BOTTOM_LEFT || var4.corner == ModConfig.Corner.BOTTOM_RIGHT;
            int var24 = var22 ? var1.guiWidth() - var14 - 7 : 7;
            int var25 = var23 ? var1.guiHeight() - var21 - 7 : 7;
            if (var4.corner == ModConfig.Corner.CUSTOM) {
                var24 = (int)Math.round(var4.customX * Math.max(0, var1.guiWidth() - var14));
                var25 = (int)Math.round(var4.customY * Math.max(0, var1.guiHeight() - var21));
            }

            this.lastX = var24;
            this.lastY = var25;
            this.lastWidth = var14;
            this.lastHeight = var21;
            int var26 = var24 + 7;
            int var27 = var24 + var14 - 7;
            Theme.shadow(var1, var24, var25, var14, var21);
            Theme.panel(var1, var24, var25, var14, var21, Theme.alpha(987929, var4.opacityPercent * 255 / 100));
            var1.fillGradient(var24 + 1, var25 + 2, var24 + var14 - 1, var25 + 22, Theme.alpha(var9, 72), Theme.alpha(var9, 8));
            var1.fill(var24 + 1, var25, var24 + var14 - 1, var25 + 2, var9);
            Theme.border(var1, var24, var25, var14, var21, 654311423);
            var1.fakeItem(new ItemStack(Items.FISHING_ROD), var26 - 1, var25 + 4);
            var1.text(var5, "AutoFish", var26 + 19, var25 + 8, -854793);
            Theme.badge(var1, var5, !var6 ? "OFF" : (var7 ? "PAUSED" : "ACTIVE"), var27, var25 + 5, var9);
            int var28 = var25 + 22 + 5;
            if (var6) {
                int var29 = var7 ? 96 : 32 + (int)(80.0 * (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 260.0)));
                Theme.panel(var1, var26 - 1, var28, 9, 9, Theme.alpha(var9, var29));
                Theme.panel(var1, var26 + 1, var28 + 2, 5, 5, var9);
                var1.text(var5, this.controller.state().label(), var26 + 12, var28 + 1, -854793);
                var28 += 14;
            }

            if (var7) {
                for (FormattedCharSequence var30 : var16) {
                    var1.text(var5, var30, var26, var28, -290244);
                    var28 += 11;
                }

                var1.text(var5, var17, var26, var28, -7497819, false);
                var28 += 14;
            }

            if (var18 != null) {
                labelled(var1, var5, var18.label(), Math.round(var18.fraction() * 100.0F) + "%", var26, var27, var28);
                Theme.bar(var1, var26, var28 + 11 + 1, var15, var18.fraction(), var9);
                var28 += 20;
            }

            if (var8) {
                int var36 = (var15 - 3) / 2;
                int var39 = var27 - var36;
                var28 += 3;
                Theme.tile(var1, var5, var26, var28, var36, 22, "Catches", Integer.toString(this.stats.bites()), -11870592);
                Theme.tile(var1, var5, var39, var28, var36, 22, "Per hour", this.stats.bitesPerHour(), -13058568);
                Theme.tile(var1, var5, var26, var28 + 23, var36, 22, "Defeated", Integer.toString(this.stats.kills()), -495247);
                Theme.tile(var1, var5, var39, var28 + 23, var36, 22, "Time", this.stats.activeTime(), -340971);
                var28 += 49;
            }

            if (var19) {
                float var37 = var2.player.getHealth();
                float var40 = var2.player.getMaxHealth();
                boolean var31 = var37 <= var3.safety.minHealth;
                labelled(var1, var5, "Health", String.format(Locale.US, "%.0f / %.0f", var37, var40), var26, var27, var28);
                Theme.bar(var1, var26, var28 + 11 + 1, var15, var37 / var40, var31 ? -495247 : -11870592);
                int var32 = var26 + Math.round(var15 * (float)Math.clamp(var3.safety.minHealth / var40, 0.0, 1.0));
                var1.fill(var32, var28 + 11, var32 + 1, var28 + 11 + 6, -854793);
                var28 += 20;
            }

            if (!var20.isEmpty()) {
                var28 = divider(var1, var26, var27, var28);

                for (int var38 = var20.size() - 1; var38 >= 0; var38--) {
                    boolean var41 = var38 == var20.size() - 1;
                    var1.fill(var26 + 1, var28 + 3, var26 + 3, var28 + 5, var41 ? var9 : -9735038);
                    var1.text(var5, Theme.fit(var5, ((EventLog.Entry)var20.get(var38)).text(), var15 - 7), var26 + 7, var28, var41 ? -854793 : -7497819, false);
                    var28 += 11;
                }
            }

            if (var13) {
                var28 = divider(var1, var26, var27, var28);
                key(var1, var5, var10, var12, var26, var28);
                key(var1, var5, var11, "Menu", var26, var28 + 13);
            }
        }
    }

    private static void labelled(GuiGraphicsExtractor var0, Font var1, String var2, String var3, int var4, int var5, int var6) {
        var0.text(var1, var2, var4, var6, -7497819, false);
        var0.text(var1, var3, var5 - var1.width(var3), var6, -854793, false);
    }

    private static int keyWidth(Font var0, String var1, String var2) {
        return var0.width(var1) + var0.width(var2) + 14;
    }

    private static void key(GuiGraphicsExtractor var0, Font var1, String var2, String var3, int var4, int var5) {
        int var6 = var1.width(var2) + 8;
        Theme.panel(var0, var4, var5, var6, 12, -601213370);
        var0.fill(var4 + 1, var5 + 11, var4 + var6 - 1, var5 + 12, 654311423);
        var0.text(var1, var2, var4 + 4, var5 + 2, -854793, false);
        var0.text(var1, var3, var4 + var6 + 5, var5 + 2, -7497819, false);
    }

    private static int divider(GuiGraphicsExtractor var0, int var1, int var2, int var3) {
        var0.fill(var1, var3, var2, var3 + 1, 520093695);
        return var3 + 5;
    }
}
