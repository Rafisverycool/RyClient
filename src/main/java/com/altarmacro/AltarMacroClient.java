package com.altarmacro;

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


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.player.Jump;
import com.altarmacro.render.BigItemRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.BeforeKeyPress;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseScroll;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseClick;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseDrag;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.BeforeMouseRelease;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.gizmos.Gizmos.TemporaryCollection;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AltarMacroClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("hearth");
    private static MacroConfig config;
    private static AltarMacro macro;
    private static CraftMacro craft;
    private static Category category;
    private static KeyMapping keysKey;
    private static KeyMapping recordKey;
    private static KeyMapping panicKey;
    private static KeyMapping playKey;
    private static KeyMapping chainKey;
    private static KeyMapping toggleKey;
    private static KeyMapping guiKey;
    private static boolean openGui = false;
    private static Tabs.Tab openPage = null;
    private static int statTicks = 0;
    private static KeyMapping ungrabKey;
    private static boolean mouseFree = false;

    public static MacroConfig config() {
        return macro == null ? config : macro.config();
    }

    public static CraftMacro craft() {
        return craft;
    }

    public static AltarMacro macro() {
        return macro;
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> scheduler(String var0) {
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

    public static boolean anyRunning() {
        return macro.running() || craft.running();
    }

    public static void openPageLater(Tabs.Tab var0) {
        openPage = var0;
    }

    private static void listRecordings(Minecraft var0) {
        List<Recorder.Info> var1 = Recorder.list();
        if (var1.isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No recordings yet. /hearth record <name> to make one.");
        } else {
            AltarMacro.say(var0, ChatFormatting.GOLD, var1.size() + " recording" + (var1.size() == 1 ? "" : "s") + ":");

            for (Recorder.Info var3 : var1) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "  " + var3.name() + "  (" + Recorder.clock(var3.ticks()) + ")");
            }
        }
    }

    public void onInitializeClient() {
        config = MacroConfig.load();
        Guard.install();
        Wardrobe.install();
        Loadouts.install();
        AutoFishClient.init();
        PictureInPictureRendererRegistry.register(var0 -> new BigItemRenderer());
        ScreenEvents.AFTER_INIT.register((AfterInit)(var0, var1, var2, var3) -> {
            if (var1 instanceof AbstractContainerScreen) {
                var0.schedule(() -> {
                    if (var0.gui.screen() == var1 && config.moduleOn("DUNGEONS")) {
                        PetsScreen.tick(var0);
                        LoadoutScreen.tick(var0);
                    }
                });
            }
        });
        StorageSearch.install();
        macro = new AltarMacro(config);
        craft = new CraftMacro(macro);
        category = Category.register(Identifier.fromNamespaceAndPath("hearth", "main"));
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.toggle", Type.KEYBOARD, 14, category));
        ungrabKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.ungrab", Type.KEYBOARD, 24, category));
        guiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.gui", Type.KEYBOARD, 15, category));
        keysKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.keys", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        recordKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.record", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        panicKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.panic", Type.KEYBOARD, 77, category));
        playKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.play", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        chainKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.hearth.chain", Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        ClientTickEvents.START_CLIENT_TICK.register((StartTick)var0 -> {
            if (config.moduleOn("RECORDER")) {
                Recorder.tick(var0);
            }

            if (config.moduleOn("KEYS")) {
                KeyHolder.tick(var0);
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("hearth", "status"), (var0, var1) -> {
            Minecraft var2 = Minecraft.getInstance();
            if (config.moduleOn("KEYS")) {
                KeyHolder.frame(var2);
            }

            Hud.draw(var0, var2);
        });
        ScreenEvents.AFTER_INIT.register((AfterInit)(var0, var1, var2, var3) -> {
            if (var1 instanceof BrowserScreen) {
                ScreenMouseEvents.beforeMouseDrag(var1).register((BeforeMouseDrag)(var0x, var1x, var2x, var4) -> Tabs.drag(var1x.y()));
                ScreenMouseEvents.beforeMouseRelease(var1).register((BeforeMouseRelease)(var0x, var1x) -> Tabs.release());
                ScreenMouseEvents.allowMouseScroll(var1).register((AllowMouseScroll)(var0x, var1x, var3x, var5, var7) -> !Tabs.scroll(var1x, var3x, var7));
                ScreenMouseEvents.allowMouseClick(var1).register((AllowMouseClick)(var0x, var1x) -> !Tabs.sideButton(var1x.button()));
            }
        });
        ScreenEvents.AFTER_INIT.register((AfterInit)(var0, var1, var2, var3) -> {
            if (var1 instanceof AbstractContainerScreen var4) {
                ScreenMouseEvents.beforeMouseClick(var1).register((BeforeMouseClick)(var1x, var2x) -> {
                    if (config.moduleOn("RECORDER")) {
                        Recorder.onSlotClick(var4, var2x);
                    }
                });
                ScreenKeyboardEvents.beforeKeyPress(var1).register((BeforeKeyPress)(var1x, var2x) -> {
                    if (config.moduleOn("RECORDER")) {
                        Recorder.onSlotKey(var4, var2x);
                    }
                });
            }
        });
        ClientSendMessageEvents.COMMAND.register(Recorder::onCommand);
        ClientSendMessageEvents.CHAT.register(Recorder::onChat);
        ClientTickEvents.END_CLIENT_TICK
            .register(
                (EndTick)var0 -> {
                    while (toggleKey.consumeClick()) {
                        String var1 = "craft".equalsIgnoreCase(config.mode) ? "CRAFT" : "ALTAR";
                        if (!anyRunning() && !Guard.paused() && !config.moduleOn(var1)) {
                            AltarMacro.say(var0, ChatFormatting.GRAY, (var1.equals("CRAFT") ? "Bazaar" : "Altar") + " module is off (Hearth -> Modules).");
                        } else {
                            toggleSelected(var0);
                        }
                    }

                    while (guiKey.consumeClick()) {
                        openGui = true;
                    }

                    while (keysKey.consumeClick()) {
                        if (config.moduleOn("KEYS")) {
                            openPage = Tabs.Tab.KEYS;
                        }
                    }

                    while (panicKey.consumeClick()) {
                        panic(var0);
                    }

                    boolean var7 = config.moduleOn("RECORDER");

                    while (playKey.consumeClick()) {
                        if (Recorder.playing()) {
                            Recorder.stopPlayback(var0, true);
                        } else if (!var7) {
                            AltarMacro.say(var0, ChatFormatting.GRAY, "Recorder module is off (Hearth -> Modules).");
                        } else if (config().rec.quick != null && !config().rec.quick.isBlank()) {
                            Recorder.play(var0, config().rec.quick, false);
                        } else {
                            AltarMacro.say(var0, ChatFormatting.GRAY, "No quick play recording set (Recorder -> Settings).");
                        }
                    }

                    while (chainKey.consumeClick()) {
                        Scheduler.toggle(var0);
                    }

                    ChestMenuScreen.tick(var0);
                    StorageSearch.tick(var0);
                    LookAt.tick(var0);
                    GoTo.tick(var0);
                    NpcFinder.tick(var0);
                    NpcQuest.tick(var0);
                    NpcDialogue.tick(var0);
                    MiningQol.tick(var0);
                    if (config.moduleOn("MINING") || Miner.keepFocus()) {
                        Miner.tick(var0);
                    }

                    Commissions.tick(var0);
                    Routes.tick(var0);
                    Forager.tick(var0);
                    Hunter.tick(var0);
                    LushEsp.tick(var0);
                    Catcher.tick(var0);
                    Fighter.tick(var0);
                    WarpTo.tick(var0);
                    LobbySwap.tick(var0);
                    Jump.tick(var0.player);
                    Failsafes.tick(var0);
                    Log.tick(var0);
                    Scheduler.tick(var0);

                    try (TemporaryCollection var2 = var0.collectPerTickGizmos()) {
                        GoTo.draw();
                        NpcFinder.draw();
                        Miner.draw();
                        Commissions.draw();
                        Routes.draw();
                        Forager.draw();
                        LushEsp.draw();
                        Hunter.draw();
                        Catcher.draw();
                        Fighter.draw();
                        WarpTo.draw();
                    }

                    AutoFishClient.tick(var0);
                    if (config.moduleOn("DUNGEONS")) {
                        Wardrobe.tick(var0);
                        LeapScreen.tick(var0);
                        EquipmentScreen.tick(var0);
                        PetsScreen.tick(var0);
                        LoadoutScreen.tick(var0);
                        PetQuick.tick(var0);
                        PetBook.tick(var0);
                        Loadouts.tick(var0);
                    }

                    while (recordKey.consumeClick()) {
                        if (Recorder.recording() || Recorder.countingDown()) {
                            Recorder.stopAll(var0);
                        } else if (!var7) {
                            AltarMacro.say(var0, ChatFormatting.GRAY, "Recorder module is off (Hearth -> Modules).");
                        } else {
                            Recorder.startCountdown(var0, Recorder.autoName());
                        }
                    }

                    for (;
                        ungrabKey.consumeClick();
                        AltarMacro.say(var0, ChatFormatting.YELLOW, mouseFree ? "Mouse released (press again to grab it back)." : "Mouse grabbed.")
                    ) {
                        mouseFree = !mouseFree;
                        if (mouseFree) {
                            var0.mouseHandler.releaseMouse();
                        } else if (var0.gui.screen() == null) {
                            var0.mouseHandler.grabMouse();
                        }
                    }

                    if (mouseFree && var0.gui.screen() == null && var0.mouseHandler.isMouseGrabbed()) {
                        var0.mouseHandler.releaseMouse();
                    }

                    if ((openGui || openPage != null) && var0.gui.screen() == null) {
                        Tabs.Tab var8 = openPage != null ? openPage : Tabs.current();
                        openGui = false;
                        openPage = null;
                        var0.gui.setScreen(Tabs.create(var8));
                        GuiUtil.clickSound();
                    }

                    if (config.moduleOn("ALTAR") || macro.running()) {
                        macro.tick(var0);
                    }

                    if (anyRunning()) {
                        MacroConfig var9 = macro.config();
                        var9.stats.macroMs += 50L;
                        if (++statTicks >= 1200) {
                            statTicks = 0;
                            if (macro.running()) {
                                macro.bankProfit();
                            } else {
                                var9.save();
                            }
                        }
                    }

                    if (config.moduleOn("CRAFT") || craft.running()) {
                        craft.tick(var0);
                    }

                    BazaarFlipper.tick(var0);
                    com.altarmacro.bazaarunlocker.BazaarUnlocker.tick(var0);

                    DebugDump.tick(var0);
                    Guard.tick(var0);
                }
            );
        ClientReceiveMessageEvents.GAME.register((Game)(var0, var1) -> {
            if (var1) {
                Hunter.onOverlay(var0.getString());
            }

            if (!var1) {
                if (Failsafes.watching()) {
                    Log.log("chat", var0.getString());
                }

                Hunter.onChat(var0.getString());
                Miner.onChat(var0.getString());
                MiningQol.onChat(var0.getString());
                NpcDialogue.onChat(var0);
                BazaarFlipper.onChat(var0);
                Forager.onChat(var0.getString());
                Failsafes.onChat(Minecraft.getInstance(), var0.getString());
                Commissions.onChat(var0.getString());
                if (config.moduleOn("ALTAR")) {
                    macro.onChat(Minecraft.getInstance(), var0);
                }

                if (config.moduleOn("CRAFT")) {
                    craft.onChat(Minecraft.getInstance(), var0);
                }
            }
        });
        ClientCommandRegistrationCallback.EVENT
            .register(
                (ClientCommandRegistrationCallback)(var0, var1) -> {
                    SuggestionProvider var2 = (var0x, var1x) -> {
                        for (String var3x : Recorder.names()) {
                            if (var3x.toLowerCase(Locale.ROOT).startsWith(var1x.getRemaining().toLowerCase(Locale.ROOT))) {
                                var1x.suggest(var3x);
                            }
                        }

                        return var1x.buildFuture();
                    };
                    LiteralCommandNode var3 = var0.register(
                        (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                                                                            "hearth"
                                                                                                                                                                                                                        )
                                                                                                                                                                                                                        .executes(
                                                                                                                                                                                                                            var0x -> {
                                                                                                                                                                                                                                openGui = true;
                                                                                                                                                                                                                                return 1;
                                                                                                                                                                                                                            }
                                                                                                                                                                                                                        ))
                                                                                                                                                                                                                    .then(
                                                                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                                                                "home"
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                            .executes(
                                                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                                                    openPage = Tabs.Tab.HOME;
                                                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                                                }
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                    ))
                                                                                                                                                                                                                .then(
                                                                                                                                                                                                                    ((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                                                                                "name"
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                            .executes(
                                                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                                                    config()
                                                                                                                                                                                                                                        .nickname = "";
                                                                                                                                                                                                                                    config()
                                                                                                                                                                                                                                        .save();
                                                                                                                                                                                                                                    AltarMacro.say(
                                                                                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                                                                                        ChatFormatting.GRAY,
                                                                                                                                                                                                                                        "Home will greet you by your Minecraft name."
                                                                                                                                                                                                                                    );
                                                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                                                }
                                                                                                                                                                                                                            ))
                                                                                                                                                                                                                        .then(
                                                                                                                                                                                                                            ClientCommands.argument(
                                                                                                                                                                                                                                    "nickname",
                                                                                                                                                                                                                                    StringArgumentType.greedyString()
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                                .executes(
                                                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                                                        String var1x = StringArgumentType.getString(
                                                                                                                                                                                                                                                var0x,
                                                                                                                                                                                                                                                "nickname"
                                                                                                                                                                                                                                            )
                                                                                                                                                                                                                                            .trim();
                                                                                                                                                                                                                                        config()
                                                                                                                                                                                                                                            .nickname = var1x.length()
                                                                                                                                                                                                                                                > 24
                                                                                                                                                                                                                                            ? var1x.substring(
                                                                                                                                                                                                                                                0,
                                                                                                                                                                                                                                                24
                                                                                                                                                                                                                                            )
                                                                                                                                                                                                                                            : var1x;
                                                                                                                                                                                                                                        config()
                                                                                                                                                                                                                                            .save();
                                                                                                                                                                                                                                        AltarMacro.say(
                                                                                                                                                                                                                                            Minecraft.getInstance(),
                                                                                                                                                                                                                                            ChatFormatting.GOLD,
                                                                                                                                                                                                                                            "Hi, "
                                                                                                                                                                                                                                                + config()
                                                                                                                                                                                                                                                    .nickname
                                                                                                                                                                                                                                                + "!"
                                                                                                                                                                                                                                        );
                                                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                                                    }
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                        )
                                                                                                                                                                                                                ))
                                                                                                                                                                                                            .then(
                                                                                                                                                                                                                ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                                                                                "keys"
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                            .executes(
                                                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                                                    openPage = Tabs.Tab.KEYS;
                                                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                                                }
                                                                                                                                                                                                                            ))
                                                                                                                                                                                                                        .then(
                                                                                                                                                                                                                            ClientCommands.literal(
                                                                                                                                                                                                                                    "release"
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                                .executes(
                                                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                                                        KeyHolder.releaseAll();
                                                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                                                    }
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                        ))
                                                                                                                                                                                                                    .then(
                                                                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                                                                "debug"
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                            .executes(
                                                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                                                    KeyHolder.debug(
                                                                                                                                                                                                                                        Minecraft.getInstance()
                                                                                                                                                                                                                                    );
                                                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                                                }
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                    )
                                                                                                                                                                                                            ))
                                                                                                                                                                                                        .then(
                                                                                                                                                                                                            ClientCommands.literal(
                                                                                                                                                                                                                    "recorder"
                                                                                                                                                                                                                )
                                                                                                                                                                                                                .executes(
                                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                                        openPage = Tabs.Tab.RECORDER;
                                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                                    }
                                                                                                                                                                                                                )
                                                                                                                                                                                                        ))
                                                                                                                                                                                                    .then(
                                                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                                                "myom"
                                                                                                                                                                                                            )
                                                                                                                                                                                                            .executes(
                                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                                    openPage = Tabs.Tab.RECORDER;
                                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                                }
                                                                                                                                                                                                            )
                                                                                                                                                                                                    ))
                                                                                                                                                                                                .then(
                                                                                                                                                                                                    ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                                                                        "record"
                                                                                                                                                                                                                    )
                                                                                                                                                                                                                    .executes(
                                                                                                                                                                                                                        var0x -> {
                                                                                                                                                                                                                            Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                                                                                            if (Recorder.recording()
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                             {
                                                                                                                                                                                                                                Recorder.stopRecording(
                                                                                                                                                                                                                                    var1x
                                                                                                                                                                                                                                );
                                                                                                                                                                                                                            } else {
                                                                                                                                                                                                                                Recorder.startRecording(
                                                                                                                                                                                                                                    var1x,
                                                                                                                                                                                                                                    Recorder.autoName()
                                                                                                                                                                                                                                );
                                                                                                                                                                                                                            }

                                                                                                                                                                                                                            return 1;
                                                                                                                                                                                                                        }
                                                                                                                                                                                                                    ))
                                                                                                                                                                                                                .then(
                                                                                                                                                                                                                    ClientCommands.literal(
                                                                                                                                                                                                                            "stop"
                                                                                                                                                                                                                        )
                                                                                                                                                                                                                        .executes(
                                                                                                                                                                                                                            var0x -> {
                                                                                                                                                                                                                                Recorder.stopAll(
                                                                                                                                                                                                                                    Minecraft.getInstance()
                                                                                                                                                                                                                                );
                                                                                                                                                                                                                                return 1;
                                                                                                                                                                                                                            }
                                                                                                                                                                                                                        )
                                                                                                                                                                                                                ))
                                                                                                                                                                                                            .then(
                                                                                                                                                                                                                ClientCommands.literal(
                                                                                                                                                                                                                        "list"
                                                                                                                                                                                                                    )
                                                                                                                                                                                                                    .executes(
                                                                                                                                                                                                                        var0x -> {
                                                                                                                                                                                                                            listRecordings(
                                                                                                                                                                                                                                Minecraft.getInstance()
                                                                                                                                                                                                                            );
                                                                                                                                                                                                                            return 1;
                                                                                                                                                                                                                        }
                                                                                                                                                                                                                    )
                                                                                                                                                                                                            ))
                                                                                                                                                                                                        .then(
                                                                                                                                                                                                            ClientCommands.argument(
                                                                                                                                                                                                                    "name",
                                                                                                                                                                                                                    StringArgumentType.word()
                                                                                                                                                                                                                )
                                                                                                                                                                                                                .suggests(
                                                                                                                                                                                                                    var2
                                                                                                                                                                                                                )
                                                                                                                                                                                                                .executes(
                                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                                        Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                                                                                        if (Recorder.recording()
                                                                                                                                                                                                                            )
                                                                                                                                                                                                                         {
                                                                                                                                                                                                                            Recorder.stopRecording(
                                                                                                                                                                                                                                var1x
                                                                                                                                                                                                                            );
                                                                                                                                                                                                                        } else {
                                                                                                                                                                                                                            Recorder.startRecording(
                                                                                                                                                                                                                                var1x,
                                                                                                                                                                                                                                StringArgumentType.getString(
                                                                                                                                                                                                                                    var0x,
                                                                                                                                                                                                                                    "name"
                                                                                                                                                                                                                                )
                                                                                                                                                                                                                            );
                                                                                                                                                                                                                        }

                                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                                    }
                                                                                                                                                                                                                )
                                                                                                                                                                                                        )
                                                                                                                                                                                                ))
                                                                                                                                                                                            .then(
                                                                                                                                                                                                ClientCommands.literal(
                                                                                                                                                                                                        "play"
                                                                                                                                                                                                    )
                                                                                                                                                                                                    .then(
                                                                                                                                                                                                        ((RequiredArgumentBuilder)ClientCommands.argument(
                                                                                                                                                                                                                    "name",
                                                                                                                                                                                                                    StringArgumentType.word()
                                                                                                                                                                                                                )
                                                                                                                                                                                                                .suggests(
                                                                                                                                                                                                                    var2
                                                                                                                                                                                                                )
                                                                                                                                                                                                                .executes(
                                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                                        Recorder.play(
                                                                                                                                                                                                                            Minecraft.getInstance(),
                                                                                                                                                                                                                            StringArgumentType.getString(
                                                                                                                                                                                                                                var0x,
                                                                                                                                                                                                                                "name"
                                                                                                                                                                                                                            ),
                                                                                                                                                                                                                            false
                                                                                                                                                                                                                        );
                                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                                    }
                                                                                                                                                                                                                ))
                                                                                                                                                                                                            .then(
                                                                                                                                                                                                                ClientCommands.literal(
                                                                                                                                                                                                                        "loop"
                                                                                                                                                                                                                    )
                                                                                                                                                                                                                    .executes(
                                                                                                                                                                                                                        var0x -> {
                                                                                                                                                                                                                            Recorder.play(
                                                                                                                                                                                                                                Minecraft.getInstance(),
                                                                                                                                                                                                                                StringArgumentType.getString(
                                                                                                                                                                                                                                    var0x,
                                                                                                                                                                                                                                    "name"
                                                                                                                                                                                                                                ),
                                                                                                                                                                                                                                true
                                                                                                                                                                                                                            );
                                                                                                                                                                                                                            return 1;
                                                                                                                                                                                                                        }
                                                                                                                                                                                                                    )
                                                                                                                                                                                                            )
                                                                                                                                                                                                    )
                                                                                                                                                                                            ))
                                                                                                                                                                                        .then(
                                                                                                                                                                                            ClientCommands.literal(
                                                                                                                                                                                                    "loop"
                                                                                                                                                                                                )
                                                                                                                                                                                                .then(
                                                                                                                                                                                                    ClientCommands.argument(
                                                                                                                                                                                                            "name",
                                                                                                                                                                                                            StringArgumentType.word()
                                                                                                                                                                                                        )
                                                                                                                                                                                                        .suggests(
                                                                                                                                                                                                            var2
                                                                                                                                                                                                        )
                                                                                                                                                                                                        .executes(
                                                                                                                                                                                                            var0x -> {
                                                                                                                                                                                                                Recorder.play(
                                                                                                                                                                                                                    Minecraft.getInstance(),
                                                                                                                                                                                                                    StringArgumentType.getString(
                                                                                                                                                                                                                        var0x,
                                                                                                                                                                                                                        "name"
                                                                                                                                                                                                                    ),
                                                                                                                                                                                                                    true
                                                                                                                                                                                                                );
                                                                                                                                                                                                                return 1;
                                                                                                                                                                                                            }
                                                                                                                                                                                                        )
                                                                                                                                                                                                )
                                                                                                                                                                                        ))
                                                                                                                                                                                    .then(
                                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                                "recordings"
                                                                                                                                                                                            )
                                                                                                                                                                                            .executes(
                                                                                                                                                                                                var0x -> {
                                                                                                                                                                                                    listRecordings(
                                                                                                                                                                                                        Minecraft.getInstance()
                                                                                                                                                                                                    );
                                                                                                                                                                                                    return 1;
                                                                                                                                                                                                }
                                                                                                                                                                                            )
                                                                                                                                                                                    ))
                                                                                                                                                                                .then(
                                                                                                                                                                                    ClientCommands.literal(
                                                                                                                                                                                            "delete"
                                                                                                                                                                                        )
                                                                                                                                                                                        .then(
                                                                                                                                                                                            ClientCommands.argument(
                                                                                                                                                                                                    "name",
                                                                                                                                                                                                    StringArgumentType.word()
                                                                                                                                                                                                )
                                                                                                                                                                                                .suggests(
                                                                                                                                                                                                    var2
                                                                                                                                                                                                )
                                                                                                                                                                                                .executes(
                                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                                        Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                                                                        String var2x = StringArgumentType.getString(
                                                                                                                                                                                                            var0x,
                                                                                                                                                                                                            "name"
                                                                                                                                                                                                        );
                                                                                                                                                                                                        AltarMacro.say(
                                                                                                                                                                                                            var1x,
                                                                                                                                                                                                            ChatFormatting.GRAY,
                                                                                                                                                                                                            Recorder.delete(
                                                                                                                                                                                                                    var2x
                                                                                                                                                                                                                )
                                                                                                                                                                                                                ? "Deleted \""
                                                                                                                                                                                                                    + var2x
                                                                                                                                                                                                                    + "\"."
                                                                                                                                                                                                                : "No recording called \""
                                                                                                                                                                                                                    + var2x
                                                                                                                                                                                                                    + "\"."
                                                                                                                                                                                                        );
                                                                                                                                                                                                        return 1;
                                                                                                                                                                                                    }
                                                                                                                                                                                                )
                                                                                                                                                                                        )
                                                                                                                                                                                ))
                                                                                                                                                                            .then(
                                                                                                                                                                                ClientCommands.literal(
                                                                                                                                                                                        "halt"
                                                                                                                                                                                    )
                                                                                                                                                                                    .executes(
                                                                                                                                                                                        var0x -> {
                                                                                                                                                                                            panic(
                                                                                                                                                                                                Minecraft.getInstance()
                                                                                                                                                                                            );
                                                                                                                                                                                            return 1;
                                                                                                                                                                                        }
                                                                                                                                                                                    )
                                                                                                                                                                            ))
                                                                                                                                                                        .then(
                                                                                                                                                                            ClientCommands.literal(
                                                                                                                                                                                    "gui"
                                                                                                                                                                                )
                                                                                                                                                                                .executes(
                                                                                                                                                                                    var0x -> {
                                                                                                                                                                                        openGui = true;
                                                                                                                                                                                        return 1;
                                                                                                                                                                                    }
                                                                                                                                                                                )
                                                                                                                                                                        ))
                                                                                                                                                                    .then(
                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                "start"
                                                                                                                                                                            )
                                                                                                                                                                            .executes(
                                                                                                                                                                                var0x -> {
                                                                                                                                                                                    macro.start(
                                                                                                                                                                                        Minecraft.getInstance()
                                                                                                                                                                                    );
                                                                                                                                                                                    return 1;
                                                                                                                                                                                }
                                                                                                                                                                            )
                                                                                                                                                                    ))
                                                                                                                                                                .then(
                                                                                                                                                                    ClientCommands.literal(
                                                                                                                                                                            "stop"
                                                                                                                                                                        )
                                                                                                                                                                        .executes(
                                                                                                                                                                            var0x -> {
                                                                                                                                                                                if (macro.running()
                                                                                                                                                                                    )
                                                                                                                                                                                 {
                                                                                                                                                                                    macro.stop(
                                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                                        "Stopped."
                                                                                                                                                                                    );
                                                                                                                                                                                }

                                                                                                                                                                                return 1;
                                                                                                                                                                            }
                                                                                                                                                                        )
                                                                                                                                                                ))
                                                                                                                                                            .then(
                                                                                                                                                                ((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                            "calc"
                                                                                                                                                                        )
                                                                                                                                                                        .executes(
                                                                                                                                                                            var0x -> {
                                                                                                                                                                                DragonCalc.run(
                                                                                                                                                                                    Minecraft.getInstance(),
                                                                                                                                                                                    config,
                                                                                                                                                                                    null
                                                                                                                                                                                );
                                                                                                                                                                                return 1;
                                                                                                                                                                            }
                                                                                                                                                                        ))
                                                                                                                                                                    .then(
                                                                                                                                                                        ClientCommands.argument(
                                                                                                                                                                                "type",
                                                                                                                                                                                StringArgumentType.word()
                                                                                                                                                                            )
                                                                                                                                                                            .executes(
                                                                                                                                                                                var0x -> {
                                                                                                                                                                                    DragonCalc.run(
                                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                                        config,
                                                                                                                                                                                        StringArgumentType.getString(
                                                                                                                                                                                            var0x,
                                                                                                                                                                                            "type"
                                                                                                                                                                                        )
                                                                                                                                                                                    );
                                                                                                                                                                                    return 1;
                                                                                                                                                                                }
                                                                                                                                                                            )
                                                                                                                                                                    )
                                                                                                                                                            ))
                                                                                                                                                        .then(
                                                                                                                                                            ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                            "craft"
                                                                                                                                                                        )
                                                                                                                                                                        .executes(
                                                                                                                                                                            var0x -> {
                                                                                                                                                                                craft.toggle(
                                                                                                                                                                                    Minecraft.getInstance()
                                                                                                                                                                                );
                                                                                                                                                                                return 1;
                                                                                                                                                                            }
                                                                                                                                                                        ))
                                                                                                                                                                    .then(
                                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                                "wait"
                                                                                                                                                                            )
                                                                                                                                                                            .executes(
                                                                                                                                                                                var0x -> {
                                                                                                                                                                                    craft.start(
                                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                                        true
                                                                                                                                                                                    );
                                                                                                                                                                                    return 1;
                                                                                                                                                                                }
                                                                                                                                                                            )
                                                                                                                                                                    ))
                                                                                                                                                                .then(
                                                                                                                                                                    ClientCommands.literal(
                                                                                                                                                                            "stop"
                                                                                                                                                                        )
                                                                                                                                                                        .executes(
                                                                                                                                                                            var0x -> {
                                                                                                                                                                                if (craft.running()
                                                                                                                                                                                    )
                                                                                                                                                                                 {
                                                                                                                                                                                    craft.stop(
                                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                                        "Craft mode stopped."
                                                                                                                                                                                    );
                                                                                                                                                                                }

                                                                                                                                                                                return 1;
                                                                                                                                                                            }
                                                                                                                                                                        )
                                                                                                                                                                )
                                                                                                                                                        ))
                                                                                                                                                    .then(
                                                                                                                                                        ClientCommands.literal(
                                                                                                                                                                "resume"
                                                                                                                                                            )
                                                                                                                                                            .executes(
                                                                                                                                                                var0x -> {
                                                                                                                                                                    Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                                    if (!Guard.paused()
                                                                                                                                                                        )
                                                                                                                                                                     {
                                                                                                                                                                        AltarMacro.say(
                                                                                                                                                                            var1x,
                                                                                                                                                                            ChatFormatting.GRAY,
                                                                                                                                                                            "Nothing is paused."
                                                                                                                                                                        );
                                                                                                                                                                        return 1;
                                                                                                                                                                    } else {
                                                                                                                                                                        toggleSelected(
                                                                                                                                                                            var1x
                                                                                                                                                                        );
                                                                                                                                                                        return 1;
                                                                                                                                                                    }
                                                                                                                                                                }
                                                                                                                                                            )
                                                                                                                                                    ))
                                                                                                                                                .then(
                                                                                                                                                    ClientCommands.literal(
                                                                                                                                                            "restart"
                                                                                                                                                        )
                                                                                                                                                        .executes(
                                                                                                                                                            var0x -> {
                                                                                                                                                                Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                                boolean var2x = craft.running()
                                                                                                                                                                    || "craft"
                                                                                                                                                                        .equalsIgnoreCase(
                                                                                                                                                                            macro.config()
                                                                                                                                                                                .mode
                                                                                                                                                                        );
                                                                                                                                                                if (macro.running()
                                                                                                                                                                    )
                                                                                                                                                                 {
                                                                                                                                                                    macro.stop(
                                                                                                                                                                        var1x,
                                                                                                                                                                        "Restarting..."
                                                                                                                                                                    );
                                                                                                                                                                }

                                                                                                                                                                if (craft.running()
                                                                                                                                                                    )
                                                                                                                                                                 {
                                                                                                                                                                    craft.stop(
                                                                                                                                                                        var1x,
                                                                                                                                                                        "Restarting..."
                                                                                                                                                                    );
                                                                                                                                                                }

                                                                                                                                                                Guard.clear();
                                                                                                                                                                if (var2x
                                                                                                                                                                    )
                                                                                                                                                                 {
                                                                                                                                                                    craft.start(
                                                                                                                                                                        var1x,
                                                                                                                                                                        false
                                                                                                                                                                    );
                                                                                                                                                                } else {
                                                                                                                                                                    macro.start(
                                                                                                                                                                        var1x
                                                                                                                                                                    );
                                                                                                                                                                }

                                                                                                                                                                return 1;
                                                                                                                                                            }
                                                                                                                                                        )
                                                                                                                                                ))
                                                                                                                                            .then(
                                                                                                                                                ((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                                                "unpark"
                                                                                                                                                            )
                                                                                                                                                            .executes(
                                                                                                                                                                var0x -> {
                                                                                                                                                                    craft.unpark(
                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                        0
                                                                                                                                                                    );
                                                                                                                                                                    return 1;
                                                                                                                                                                }
                                                                                                                                                            ))
                                                                                                                                                        .then(
                                                                                                                                                            ClientCommands.literal(
                                                                                                                                                                    "all"
                                                                                                                                                                )
                                                                                                                                                                .executes(
                                                                                                                                                                    var0x -> {
                                                                                                                                                                        craft.unpark(
                                                                                                                                                                            Minecraft.getInstance(),
                                                                                                                                                                            0
                                                                                                                                                                        );
                                                                                                                                                                        return 1;
                                                                                                                                                                    }
                                                                                                                                                                )
                                                                                                                                                        ))
                                                                                                                                                    .then(
                                                                                                                                                        ClientCommands.argument(
                                                                                                                                                                "orders",
                                                                                                                                                                IntegerArgumentType.integer(
                                                                                                                                                                    1,
                                                                                                                                                                    99
                                                                                                                                                                )
                                                                                                                                                            )
                                                                                                                                                            .executes(
                                                                                                                                                                var0x -> {
                                                                                                                                                                    craft.unpark(
                                                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                                                        IntegerArgumentType.getInteger(
                                                                                                                                                                            var0x,
                                                                                                                                                                            "orders"
                                                                                                                                                                        )
                                                                                                                                                                    );
                                                                                                                                                                    return 1;
                                                                                                                                                                }
                                                                                                                                                            )
                                                                                                                                                    )
                                                                                                                                            ))
                                                                                                                                        .then(
                                                                                                                                            ClientCommands.literal(
                                                                                                                                                    "emptystash"
                                                                                                                                                )
                                                                                                                                                .executes(
                                                                                                                                                    var0x -> {
                                                                                                                                                        craft.emptyStash(
                                                                                                                                                            Minecraft.getInstance()
                                                                                                                                                        );
                                                                                                                                                        return 1;
                                                                                                                                                    }
                                                                                                                                                )
                                                                                                                                        ))
                                                                                                                                    .then(
                                                                                                                                        ClientCommands.literal(
                                                                                                                                                "autoflip"
                                                                                                                                            )
                                                                                                                                            .executes(
                                                                                                                                                var0x -> {
                                                                                                                                                    craft.autoFlip(
                                                                                                                                                        Minecraft.getInstance()
                                                                                                                                                    );
                                                                                                                                                    return 1;
                                                                                                                                                }
                                                                                                                                            )
                                                                                                                                    ))
                                                                                                                                .then(
                                                                                                                                    ClientCommands.literal(
                                                                                                                                            "purse"
                                                                                                                                        )
                                                                                                                                        .executes(
                                                                                                                                            var0x -> {
                                                                                                                                                Minecraft var1x = Minecraft.getInstance();
                                                                                                                                                String var2x = Purse.rawLine(
                                                                                                                                                    var1x
                                                                                                                                                );
                                                                                                                                                StringBuilder var3x = new StringBuilder();
                                                                                                                                                if (var2x
                                                                                                                                                    != null) {
                                                                                                                                                    for (char var7 : var2x.toCharArray()) {
                                                                                                                                                        if (var7
                                                                                                                                                            > '~'
                                                                                                                                                            )
                                                                                                                                                         {
                                                                                                                                                            var3x.append(
                                                                                                                                                                String.format(
                                                                                                                                                                    "U+%04X ",
                                                                                                                                                                    Integer.valueOf(
                                                                                                                                                                        var7
                                                                                                                                                                    )
                                                                                                                                                                )
                                                                                                                                                            );
                                                                                                                                                        }
                                                                                                                                                    }
                                                                                                                                                }

                                                                                                                                                AltarMacro.say(
                                                                                                                                                    var1x,
                                                                                                                                                    ChatFormatting.GRAY,
                                                                                                                                                    "Sidebar: "
                                                                                                                                                        + (
                                                                                                                                                            var2x
                                                                                                                                                                    == null
                                                                                                                                                                ? "no purse line"
                                                                                                                                                                : "\""
                                                                                                                                                                    + var2x
                                                                                                                                                                    + "\""
                                                                                                                                                        )
                                                                                                                                                        + (
                                                                                                                                                            var3x.isEmpty()
                                                                                                                                                                ? ""
                                                                                                                                                                : " hidden: "
                                                                                                                                                                    + var3x.toString()
                                                                                                                                                                        .trim()
                                                                                                                                                        )
                                                                                                                                                );
                                                                                                                                                AltarMacro.say(
                                                                                                                                                    var1x,
                                                                                                                                                    ChatFormatting.GOLD,
                                                                                                                                                    "Read as "
                                                                                                                                                        + String.format(
                                                                                                                                                            Locale.ROOT,
                                                                                                                                                            "%,d",
                                                                                                                                                            Purse.read(
                                                                                                                                                                var1x
                                                                                                                                                            )
                                                                                                                                                        )
                                                                                                                                                        + " coins"
                                                                                                                                                );
                                                                                                                                                return 1;
                                                                                                                                            }
                                                                                                                                        )
                                                                                                                                ))
                                                                                                                            .then(
                                                                                                                                ClientCommands.literal("stats")
                                                                                                                                    .executes(var0x -> {
                                                                                                                                        macro.printStats(
                                                                                                                                            Minecraft.getInstance()
                                                                                                                                        );
                                                                                                                                        return 1;
                                                                                                                                    })
                                                                                                                            ))
                                                                                                                        .then(
                                                                                                                            ClientCommands.literal("reset")
                                                                                                                                .executes(var0x -> {
                                                                                                                                    macro.bankProfit();
                                                                                                                                    macro.tracker().reset();
                                                                                                                                    macro.resetBanked();
                                                                                                                                    AltarMacro.say(
                                                                                                                                        Minecraft.getInstance(),
                                                                                                                                        ChatFormatting.YELLOW,
                                                                                                                                        "Stats reset."
                                                                                                                                    );
                                                                                                                                    return 1;
                                                                                                                                })
                                                                                                                        ))
                                                                                                                    .then(
                                                                                                                        ClientCommands.literal("reload")
                                                                                                                            .executes(var0x -> {
                                                                                                                                config = MacroConfig.load();
                                                                                                                                macro.setConfig(config);
                                                                                                                                AltarMacro.say(
                                                                                                                                    Minecraft.getInstance(),
                                                                                                                                    ChatFormatting.GREEN,
                                                                                                                                    "Reloaded "
                                                                                                                                        + MacroConfig.path()
                                                                                                                                            .getFileName()
                                                                                                                                );
                                                                                                                                return 1;
                                                                                                                            })
                                                                                                                    ))
                                                                                                                .then(
                                                                                                                    ((LiteralArgumentBuilder)ClientCommands.literal(
                                                                                                                                "log"
                                                                                                                            )
                                                                                                                            .executes(var0x -> {
                                                                                                                                Log.tellWhere(
                                                                                                                                    Minecraft.getInstance()
                                                                                                                                );
                                                                                                                                return 1;
                                                                                                                            }))
                                                                                                                        .then(
                                                                                                                            ClientCommands.literal("open")
                                                                                                                                .executes(var0x -> {
                                                                                                                                    Log.open();
                                                                                                                                    return 1;
                                                                                                                                })
                                                                                                                        )
                                                                                                                ))
                                                                                                            .then(
                                                                                                                ClientCommands.literal("dump")
                                                                                                                    .executes(var0x -> {
                                                                                                                        DebugDump.toggle(
                                                                                                                            Minecraft.getInstance()
                                                                                                                        );
                                                                                                                        return 1;
                                                                                                                    })
                                                                                                            ))
                                                                                                        .then(LookAt.command("lookAt")))
                                                                                                    .then(LookAt.command("lookat")))
                                                                                                .then(GoTo.command("goto")))
                                                                                            .then(NpcFinder.command("npc")).then(NpcQuest.command("quest")).then(ClientCommands.literal("files").executes(ctxf -> {
                                                                                                openFiles();
                                                                                                return 1;
                                                                                            })))
                                                                                        .then(Miner.command("mine")))
                                                                                    .then(Forager.command("forage")))
                                                                                .then(Hunter.command("hunting")))
                                                                            .then(Hunter.command("hunt")))
                                                                        .then(Catcher.command("catch")))
                                                                    .then(Fighter.command("combat")))
                                                                .then(Fighter.command("fight")))
                                                            .then(WarpTo.command("warp")))
                                                        .then(Forager.command("foraging")))
                                                    .then(scheduler("schedule")))
                                                .then(scheduler("scheduler")))
                                            .then(scheduler("chain")))
                                        .then(Commissions.command("comm")))
                                    .then(Commissions.command("commissions")))
                                .then(Routes.addCommand("add")))
                            .then(Routes.routeCommand("route"))
                    );
                    var0.register((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal("altarmacro").executes(var0x -> {
                        openGui = true;
                        return 1;
                    })).redirect(var3));
                    var0.register((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal("h").executes(var0x -> {
                        openGui = true;
                        return 1;
                    })).redirect(var3));
                }
            );
    }

    /** /h files: opens the hearth folder (recordings, logs...) in your file browser. */
    public static void openFiles() {
        java.nio.file.Path dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("hearth");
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
            AltarMacro.say(Minecraft.getInstance(), ChatFormatting.RED, "Couldn't open the hearth folder: " + e.getMessage());
        }
    }
}
