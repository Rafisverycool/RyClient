package com.altarmacro.fish;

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


import com.altarmacro.AltarMacroClient;
import com.altarmacro.gui.Tabs;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.detection.DetectionBridge;
import com.altarmacro.fish.fishing.BiteDetector;
import com.altarmacro.fish.sound.SoundFx;
import com.altarmacro.fish.stats.EventLog;
import com.altarmacro.fish.stats.SessionStats;
import com.altarmacro.fish.ui.BobCommand;
import com.altarmacro.fish.ui.ModCommands;
import com.altarmacro.fish.ui.StatusHud;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AutoFishClient {
    public static final String MOD_ID = "hearth";
    public static final Logger LOGGER = LoggerFactory.getLogger("hearth-fishing");
    private static SessionStats stats;
    private static EventLog events;
    private static AutomationController controller;
    private static StatusHud hud;
    private static final DetectionBridge bridge = new DetectionBridge();
    private static boolean toggleDown;
    private static boolean hudDown;
    private static boolean lookDown;
    private static boolean openMenu;
    private static boolean toggleSoon;

    private AutoFishClient() {
    }

    public static void init() {
        ModConfig.reload();
        stats = new SessionStats();
        events = new EventLog();
        controller = new AutomationController(stats, BiteDetector.INSTANCE, events);
        bridge.init();
        hud = new StatusHud(controller, stats, events);
        hud.register();
        ModCommands.register(controller, stats, () -> openMenu = true);
        BobCommand.register(() -> openMenu = true, () -> toggleSoon = true);
    }

    public static boolean on() {
        return AltarMacroClient.config() != null && AltarMacroClient.config().moduleOn("FISHING");
    }

    public static AutomationController controller() {
        return controller;
    }

    public static SessionStats stats() {
        return stats;
    }

    public static EventLog events() {
        return events;
    }

    public static StatusHud hud() {
        return hud;
    }

    private static boolean pressed(int var0, boolean var1, boolean var2) {
        return var2 && var0 >= 0 && !var1 && InputConstants.isKeyDown(var0);
    }

    private static boolean down(int var0) {
        return var0 >= 0 && InputConstants.isKeyDown(var0);
    }

    public static void tick(Minecraft var0) {
        if (controller != null) {
            if (!on()) {
                if (controller.isEnabled()) {
                    controller.stop(var0, "the Fishing module was turned off");
                }

                toggleSoon = false;
                openMenu = false;
            } else {
                bridge.tick(var0);
                ModConfig var1 = ModConfig.get();
                boolean var2 = var0.gui.screen() == null && var0.player != null;
                if (pressed(var1.toggleKey, toggleDown, var2) || toggleSoon) {
                    controller.toggle(var0);
                }

                toggleSoon = false;
                if (pressed(var1.hudKey, hudDown, var2)) {
                    hud.toggleVisible();
                }

                if (pressed(var1.lookDownKey, lookDown, var2)) {
                    var1.combat.lookStraightDown = !var1.combat.lookStraightDown;
                    var1.save();
                    SoundFx.toggled(var1.combat.lookStraightDown);
                    if (var0.player != null) {
                        var0.player.sendOverlayMessage(Component.literal("90° look down: " + (var1.combat.lookStraightDown ? "ON" : "OFF")));
                    }
                }

                toggleDown = down(var1.toggleKey);
                hudDown = down(var1.hudKey);
                lookDown = down(var1.lookDownKey);
                if (openMenu && var0.player != null && var0.gui.screen() == null) {
                    openMenu = false;
                    Tabs.open(Tabs.Tab.FISHING, AltarMacroClient.macro());
                }

                controller.tick(var0);
            }
        }
    }
}
