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


import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

public class ModulesScreen extends BrowserScreen {
    public static final ModulesScreen.Group[] GROUPS = new ModulesScreen.Group[]{
        new ModulesScreen.Group("Skills", Tabs.Tab.FISHING, Tabs.Tab.MINING, Tabs.Tab.FORAGING, Tabs.Tab.HUNTING, Tabs.Tab.RIFT),
        new ModulesScreen.Group("Money", Tabs.Tab.ALTAR, Tabs.Tab.CRAFT, Tabs.Tab.BAZAAR_UNLOCKER, Tabs.Tab.STATS),
        new ModulesScreen.Group("Combat", Tabs.Tab.COMBAT, Tabs.Tab.DUNGEONS),
        new ModulesScreen.Group("Automation", Tabs.Tab.RECORDER, Tabs.Tab.SCHEDULER, Tabs.Tab.KEYS, Tabs.Tab.NPCS, Tabs.Tab.ROTATIONS),
        new ModulesScreen.Group("Misc", Tabs.Tab.VISUALS, Tabs.Tab.MISC)
    };
    public static final Tabs.Tab[] MODULES = Arrays.stream(GROUPS).flatMap(var0 -> Arrays.stream(var0.tabs())).toArray(Tabs.Tab[]::new);
    private static final Set<String> SHUT = new HashSet<>();
    private static double scroll;
    private int contentH;
    private final Ui ui = new Ui();
    private int left;
    private int top;
    private int w;

    private static String desc(Tabs.Tab var0) {
        return switch (var0) {
            case ALTAR -> "Draconic altar donate macro and flips.";
            case CRAFT -> "Bazaar flipper, craft flips (buy orders, crafting) and the auto flipper.";
            case STATS -> "Profit and time stats.";
            case KEYS -> "Hold or toggle keys for you.";
            case RECORDER -> "Record what you do and replay it.";
            case SCHEDULER -> "Runs your macros one after another, with breaks.";
            case DUNGEONS -> "Wardrobe swapper and custom leap menu.";
            case FISHING -> "Auto fishing with sea creature auto-kill.";
            case MINING -> "Mithril miner, commissions, and Mining QoL (auto mine, auto ability).";
            case FORAGING -> "Chops Galatea trees: custom routes, axe throwing and jumping.";
            case HUNTING -> "Mudworm and Lushlilac etherwarp macros, and Auto Catch.";
            case CATCH -> "Catches the mobs on your list: kill or Lasso.";
            case COMBAT -> "Finds the mobs around you and kills them.";
            case NPCS -> "NPC finder, auto accept dialogue and auto goto quest NPC.";
            case RIFT -> "Rift macros. Not available yet.";
            case VISUALS -> "Pack Disabler, Fullbright and how the GUI looks.";
            case BAZAAR_UNLOCKER -> "Bazaar Unlocker. Features coming one by one.";
            case ROTATIONS -> "Rotation multiplier, feel, self-learning and walking.";
            case MISC -> "Client-side name changer and server ID hider.";
            default -> "";
        };
    }

    public ModulesScreen() {
        super(Component.literal("Modules"), Tabs.Tab.MODULES);
    }

    public static boolean visible(Tabs.Tab var0) {
        MacroConfig var1 = AltarMacroClient.config();
        return var0 == Tabs.Tab.CATCH ? false : var1 == null || var1.moduleOn(var0.name());
    }

    @Override
    protected void init() {
        this.w = Tabs.contentW(this.width);
        this.left = Tabs.centerX(this.width, this.w);
        this.top = 36;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        Tabs.drawBackground(var1, this.width, this.height);
    }

    @Override
    protected void extractPage(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        this.ui.begin();
        MacroConfig var5 = AltarMacroClient.config();
        GuiUtil.roundedPanel(var1, this.left, this.top, this.w, 30, 9, Theme.panel(), 553648127);
        Matrix3x2fStack var6 = var1.pose();
        var6.pushMatrix();
        var6.translate(this.left + 12, this.top + 9);
        var6.scale(1.4F, 1.4F);
        var1.text(this.font, "Modules", 0, 0, -724230, false);
        var6.popMatrix();
        int var7 = this.left + 12 + Math.round(this.font.width("Modules") * 1.4F) + 8;
        var1.fill(var7, this.top + 9, var7 + 1, this.top + 21, 822083583);
        var1.text(this.font, "Click a group to fold it, a card to open it", var7 + 8, this.top + 11, -6382936, false);
        int var8 = this.w >= 480 ? 3 : 2;
        byte var9 = 8;
        int var10 = (this.w - (var8 - 1) * var9) / var8;
        byte var11 = 54;
        int var12 = this.top + 36;
        int var13 = this.height - 8;
        scroll = Math.max(0.0, Math.min(scroll, (double)Math.max(0, this.contentH - (var13 - var12))));
        var1.enableScissor(this.left - 2, var12, this.left + this.w + 2, var13);
        this.ui.clip(var12, var13);
        int var14 = var12 + 4 - (int)scroll;
        int var15 = 0;

        for (ModulesScreen.Group var19 : GROUPS) {
            boolean var20 = !SHUT.contains(var19.name());
            long var21 = Arrays.stream(var19.tabs()).filter(var1x -> var5.moduleOn(var1x.name())).count();
            boolean var23 = Ui.in(var2, var3, this.left, var14, this.w, 22);
            GuiUtil.roundedRect(var1, this.left, var14, this.w, 22, 7, var23 ? 620756991 : 352321535);
            var1.text(this.font, (var20 ? "▾ " : "▸ ") + var19.name(), this.left + 10, var14 + 7, -724230, false);
            String var24 = var21 + " / " + var19.tabs().length + " on";
            var1.text(this.font, var24, this.left + this.w - 10 - this.font.width(var24), var14 + 7, var21 > 0L ? Theme.accent() : -6382936, false);
            this.ui.hit(this.left, var14, this.w, 22, () -> {
                if (!SHUT.remove(var19.name())) {
                    SHUT.add(var19.name());
                }
            });
            var14 += 26;
            if (var20) {
                Tabs.Tab[] var25 = var19.tabs();

                for (int var26 = 0; var26 < var25.length; var26++) {
                    Tabs.Tab var27 = var25[var26];
                    int var28 = this.left + var26 % var8 * (var10 + var9);
                    int var29 = var14 + var26 / var8 * (var11 + var9);
                    boolean var30 = var5.moduleOn(var27.name());
                    boolean var31 = Ui.in(var2, var3, var28, var29, var10, var11);
                    int var32 = var15++;
                    float var33 = this.ui.ease("hov" + var27.name(), var31 ? 1.0F : 0.0F);
                    float var34 = this.ui.ease("on" + var27.name(), var30 ? 1.0F : 0.0F);
                    GuiUtil.roundedPanel(var1, var28, var29, var10, var11, 9, Theme.panel(), Ui.blend(553648127, Theme.accent(192), var33 * 0.6F));
                    if (var34 > 0.01F) {
                        var1.fill(var28 + 1, var29 + 10, var28 + 3, var29 + var11 - 10, Theme.accent(Math.round(255.0F * var34)));
                    }

                    var1.item(var27.icon, var28 + 12, var29 + 10);
                    var1.text(this.font, var27.title, var28 + 34, var29 + 11, var30 ? -724230 : -6382936, false);
                    var1.text(this.font, var30 ? "ON" : "OFF", var28 + 34, var29 + 22, var30 ? Theme.accent() : -8948865, false);
                    var1.text(this.font, this.font.plainSubstrByWidth(desc(var27), var10 - 20), var28 + 12, var29 + 40, -6382936, false);
                    this.ui.hit(var28, var29, var10 - 44, var11, () -> {
                        if (!var5.moduleOn(var27.name())) {
                            setModule(var5, var27, true);
                        }

                        Tabs.open(var27, null);
                    });
                    this.ui.toggle(var1, "m" + var32, var28 + var10 - 36, var29 + 12, var30, () -> setModule(var5, var27, !var5.moduleOn(var27.name())));
                }

                var14 += (var25.length + var8 - 1) / var8 * (var11 + var9) + 4;
            }
        }

        var1.text(this.font, "Off modules don't load: no tab, no keybinds, nothing running.", this.left + 2, var14 + 2, -6382936, false);
        this.contentH = var14 + 16 + (int)scroll - var12;
        this.ui.unclip();
        var1.disableScissor();
    }

    @Override
    public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
        scroll = Math.max(0.0, scroll - var7 * 24.0);
        return true;
    }

    public static void setModule(MacroConfig var0, Tabs.Tab var1, boolean var2) {
        var0.modules.put(var1.name(), var2);
        var0.save();
        Minecraft var3 = Minecraft.getInstance();
        if (!var2) {
            switch (var1) {
                case ALTAR:
                    if (AltarMacroClient.macro().running()) {
                        AltarMacroClient.macro().stop(var3, "Altar module turned off.");
                    }
                    break;
                case CRAFT:
                    if (AltarMacroClient.craft().running()) {
                        AltarMacroClient.craft().stop(var3, "Bazaar module turned off.");
                        BazaarFlipper.stop(var3, "Bazaar module turned off.");
                    }
                case STATS:
                case DUNGEONS:
                case FISHING:
                default:
                    break;
                case KEYS:
                    KeyHolder.releaseAll();
                    break;
                case RECORDER:
                    if (Recorder.recording() || Recorder.playing() || Recorder.countingDown()) {
                        Recorder.stopAll(var3);
                    }
                    break;
                case SCHEDULER:
                    Scheduler.stop(var3, "module turned off.");
                    break;
                case MINING:
                    Miner.stop(var3, "Mining module turned off.");
                    MiningQol.stop(var3);
                    break;
                case FORAGING:
                    Forager.stop(var3, "Foraging module turned off.");
                    break;
                case HUNTING:
                    Hunter.stop(var3, "Hunting module turned off.");
                    Catcher.stop(var3, "Hunting module turned off.");
                    break;
                case CATCH:
                    Catcher.stop(var3, "Auto Catch module turned off.");
                    break;
                case COMBAT:
                    Fighter.stop(var3, "Combat module turned off.");
                    break;
                case NPCS:
                    NpcFinder.stop(var3, "module turned off.");
                    NpcQuest.stop(var3, "module turned off.");
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
        if (Tabs.click(var1.x(), var1.y(), this.tab, AltarMacroClient.macro())) {
            return true;
        } else {
            return this.ui.click(var1.x(), var1.y()) ? true : super.mouseClicked(var1, var2);
        }
    }

    public record Group(String name, Tabs.Tab... tabs) {
    }
}
