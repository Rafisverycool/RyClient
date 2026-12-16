package com.ryclient;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.craft.CraftMacro;
import com.ryclient.bazaar.flipper.BazaarFlipper;
import com.ryclient.combat.Fighter;
import com.ryclient.core.Guard;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.Migrate;
import com.ryclient.dungeons.Loadouts;
import com.ryclient.dungeons.Wardrobe;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.Tabs;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.keys.KeyHolder;
import com.ryclient.misc.StorageSearch;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.recorder.Recorder;
import com.ryclient.recorder.RecordingFiles;
import com.ryclient.render.BigItemRenderer;
import com.ryclient.scheduler.Scheduler;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.BeforeKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseScroll;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseDrag;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseRelease;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RyClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("ryclient");
    static MacroConfig config;
    static AltarMacro macro;
    static CraftMacro craft;
    static Category category;
    static KeyMapping keysKey;
    static KeyMapping recordKey;
    static KeyMapping panicKey;
    static KeyMapping playKey;
    static KeyMapping chainKey;
    static KeyMapping toggleKey;
    static KeyMapping guiKey;
    static boolean openGui = false;
    static Tabs.Tab openPage = null;
    static int statTicks = 0;
    static KeyMapping ungrabKey;
    public static KeyMapping freecamBind;
    public static KeyMapping pipBind;
    public static KeyMapping freecamFaster;
    public static KeyMapping freecamSlower;
    static boolean mouseFree = false;

    public static MacroConfig config() {
        return macro == null ? config : macro.config();
    }

    public static CraftMacro craft() {
        return craft;
    }

    public static AltarMacro macro() {
        return macro;
    }

    static LiteralArgumentBuilder<FabricClientCommandSource> scheduler(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        openPage = Tabs.Tab.SCHEDULER;
                        return 1;
                    }))
                .then(ClientCommands.literal("start").executes(var0x -> {
                    Scheduler.start(Minecraft.getInstance());
                    return 1;
                })))
            .then(ClientCommands.literal("stop").executes(var0x -> {
                Scheduler.stop(Minecraft.getInstance(), "stopped.");
                return 1;
            }));
    }

    public static List<Entry<String, KeyMapping>> myomKeys() {
        return List.of(Map.entry("Start / stop recording", recordKey), Map.entry("Quick play", playKey), Map.entry("Stop everything", panicKey));
    }

    public static KeyMapping schedulerKey() {
        return chainKey;
    }

    public static boolean isOwnMapping(KeyMapping var0) {
        return var0.getCategory() == category;
    }

    public static boolean isOwnKey(Key var0) {
        for (KeyMapping var4 : new KeyMapping[]{toggleKey, guiKey, ungrabKey, keysKey, recordKey, panicKey, playKey, chainKey}) {
            if (var4 != null && var4.matches(var0)) {
                return true;
            }
        }

        return false;
    }

    public static void panic(Minecraft var0) {
        boolean var1 = Recorder.recording() || Recorder.playing() || Recorder.countingDown() || KeyHolder.heldCount() > 0;
        AutomationController var2 = AutoFishClient.controller();
        if (var2 != null && var2.isEnabled()) {
            var1 = true;
            var2.stop(var0, "panic key");
        }

        if (Scheduler.running()) {
            var1 = true;
            Scheduler.stop(var0, "stopped.");
        }

        if (NpcFinder.running()) {
            var1 = true;
            NpcFinder.stop(var0, "stopped.");
        }

        if (Forager.running()) {
            var1 = true;
            Forager.stop(var0, "panic key.");
        }

        if (Hunter.running()) {
            var1 = true;
            Hunter.stop(var0, "panic key.");
        }

        if (Catcher.running()) {
            var1 = true;
            Catcher.stop(var0, "panic key.");
        }

        if (Fighter.running()) {
            var1 = true;
            Fighter.stop(var0, "panic key.");
        }

        if (WarpTo.running()) {
            var1 = true;
            WarpTo.stop(var0, "panic key.");
        }

        if (BazaarFlipper.running()) {
            var1 = true;
            BazaarFlipper.stop(var0, "panic key.");
        }

        if (NpcQuest.running()) {
            var1 = true;
            NpcQuest.stop(var0, "panic key.");
        }

        Recorder.stopAll(var0);
        KeyHolder.releaseAll();
        if (var1) {
            AltarMacro.say(var0, ChatFormatting.YELLOW, "Stopped the scheduler, recorder / playback and released held keys.");
        }
    }

    public static void toggleSelected(Minecraft var0) {
        if (Guard.paused() && anyRunning()) {
            Guard.resume(var0);
            if (macro.running()) {
                macro.resumeStep(var0);
            }

            if (craft.running()) {
                craft.resumeStep(var0);
            }
        } else if (macro.running()) {
            macro.stop(var0, "Stopped.");
        } else if (craft.running()) {
            craft.stop(var0, "Craft mode stopped.");
        } else if ("craft".equalsIgnoreCase(macro.config().mode)) {
            craft.start(var0, false);
        } else {
            macro.start(var0);
        }
    }

    public static void openPage(Tabs.Tab var0) {
        openPage = var0;
    }

    /** Stops whatever macro is running (craft, bazaar, altar), and lets go of walking and looking. */
    public static void stopAll(Minecraft mc) {
        if (macro.running()) {
            macro.stop(mc, "Stopped.");
        }
        if (craft.running()) {
            craft.stop(mc, "Craft mode stopped.");
        }
        com.ryclient.pathfinding.Walker.stop();
        com.ryclient.rotation.Rotator.settle();
    }

    public static boolean anyRunning() {
        return macro.running() || craft.running();
    }

    public static void openPageLater(Tabs.Tab var0) {
        openPage = var0;
    }

    static void listRecordings(Minecraft var0) {
        List<Recorder.Info> var1 = RecordingFiles.list();
        if (var1.isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No recordings yet. /ryclient record <name> to make one.");
        } else {
            AltarMacro.say(var0, ChatFormatting.GOLD, var1.size() + " recording" + (var1.size() == 1 ? "" : "s") + ":");

            for (Recorder.Info var3 : var1) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "  " + var3.name() + "  (" + Recorder.clock(var3.ticks()) + ")");
            }
        }
    }

    public void onInitializeClient() {
        // UI icons are drawn with Java2D: keep AWT off-screen so it never opens a window or toolkit
        if (System.getProperty("java.awt.headless") == null) {
            System.setProperty("java.awt.headless", "true");
        }
        Migrate.fromHearth();
        config = MacroConfig.load();
        com.ryclient.visuals.SkyblockItems.load();
        Guard.install();
        Wardrobe.install();
        Loadouts.install();
        AutoFishClient.init();
        PictureInPictureRendererRegistry.register(var0 -> new BigItemRenderer());
        RyEvents.register();
        StorageSearch.install();
        com.ryclient.misc.DiscordRpc.start();
        com.ryclient.gui.TextInputFix.install();
        com.ryclient.dungeons.RelicSwap.install();
        com.ryclient.visuals.MobEsp.install();
        macro = new AltarMacro(config);
        craft = new CraftMacro(macro);
        category = Category.register(Identifier.fromNamespaceAndPath("ryclient", "main"));
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.toggle", Type.KEYBOARD, 14, category));
        ungrabKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.ungrab", Type.KEYBOARD, 24, category));
        guiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.gui", Type.KEYBOARD, 15, category));
        keysKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.keys", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.record", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        panicKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.panic", Type.KEYBOARD, 77, category));
        playKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.play", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        chainKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.chain", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        freecamBind = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.freecam", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        pipBind = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.pip", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        freecamFaster = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.freecam_faster", Type.KEYBOARD, 334, category)); // keypad +
        freecamSlower = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.ryclient.freecam_slower", Type.KEYBOARD, 333, category)); // keypad -
        RyTicks.register();
        RyCommands.register();
    }

    /** /h files: opens the ryclient folder (recordings, logs...) in your file browser. */
    public static void openFiles() {
        java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("ryclient");
        try {
            java.nio.file.Files.createDirectories(dir);
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            String path = dir.toAbsolutePath().toString();
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", path).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", path).start();
            } else {
                new ProcessBuilder("xdg-open", path).start();
            }
            AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Opened " + path);
        } catch (Exception e) {
            AltarMacro.say(Minecraft.getInstance(), ChatFormatting.RED, "Couldn't open the ryclient folder: " + e.getMessage());
        }
    }
}
