package com.ryclient.fish;

import com.ryclient.RyClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.fish.detection.DetectionBridge;
import com.ryclient.fish.fishing.BiteDetector;
import com.ryclient.fish.sound.SoundFx;
import com.ryclient.fish.stats.EventLog;
import com.ryclient.fish.stats.SessionStats;
import com.ryclient.fish.ui.BobCommand;
import com.ryclient.fish.ui.ModCommands;
import com.ryclient.fish.ui.StatusHud;
import com.ryclient.gui.Tabs;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AutoFishClient {
    public static final String MOD_ID = "ryclient";
    public static final Logger LOGGER = LoggerFactory.getLogger("ryclient-fishing");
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
        return RyClient.config() != null && RyClient.config().moduleOn("FISHING");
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
                    Tabs.open(Tabs.Tab.FISHING, RyClient.macro());
                }

                controller.tick(var0);
            }
        }
    }
}
