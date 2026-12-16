package com.ryclient;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.bazaar.flipper.BazaarFlipper;
import com.ryclient.bazaarunlocker.BazaarUnlocker;
import com.ryclient.combat.Fighter;
import com.ryclient.core.DebugDump;
import com.ryclient.core.Failsafes;
import com.ryclient.core.Guard;
import com.ryclient.core.Log;
import com.ryclient.core.MacroConfig;
import com.ryclient.dungeons.Loadouts;
import com.ryclient.dungeons.PetBook;
import com.ryclient.dungeons.PetQuick;
import com.ryclient.dungeons.Wardrobe;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.player.Jump;
import com.ryclient.foraging.Forager;
import com.ryclient.foraging.ForagerRender;
import com.ryclient.gui.ChestMenuScreen;
import com.ryclient.gui.GuiUtil;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.dungeons.EquipmentScreen;
import com.ryclient.gui.dungeons.LeapScreen;
import com.ryclient.gui.dungeons.LoadoutScreen;
import com.ryclient.gui.dungeons.PetsScreen;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.HuntRender;
import com.ryclient.hunting.Hunter;
import com.ryclient.hunting.LushEsp;
import com.ryclient.visuals.MobEsp;
import com.ryclient.keys.KeyHolder;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MiningQol;
import com.ryclient.misc.StorageSearch;
import com.ryclient.npc.NpcDialogue;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.RouteRender;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.recorder.Playback;
import com.ryclient.recorder.Recorder;
import com.ryclient.recorder.RecordingFiles;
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

/** Per-tick work: runs every module once a client tick. */
final class RyTicks {
    private RyTicks() {
    }

    static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(var0 -> {
                if (RyClient.config.moduleOn("RECORDER")) {
                    Recorder.tick(var0);
                }
                if (RyClient.config.moduleOn("KEYS")) {
                    KeyHolder.tick(var0);
                }
                com.ryclient.core.Hiccup.startTick(var0);
                com.ryclient.pathfinding.EdgeGuard.tick(var0);
        });
        ClientTickEvents.END_CLIENT_TICK
        .register(
            var0 -> {
                while (RyClient.toggleKey.consumeClick()) {
                    String var1 = "craft".equalsIgnoreCase(RyClient.config.mode) ? "CRAFT" : "ALTAR";
                    if (!RyClient.anyRunning() && !Guard.paused() && !RyClient.config.moduleOn(var1)) {
                        AltarMacro.say(var0, ChatFormatting.GRAY, (var1.equals("CRAFT") ? "Bazaar" : "Altar") + " module is off (RyClient -> Modules).");
                    } else {
                        RyClient.toggleSelected(var0);
                    }
                }
                while (RyClient.guiKey.consumeClick()) {
                    RyClient.openGui = true;
                }
                while (RyClient.keysKey.consumeClick()) {
                    if (RyClient.config.moduleOn("KEYS")) {
                        RyClient.openPage = Tabs.Tab.KEYS;
                    }
                }
                while (RyClient.panicKey.consumeClick()) {
                    RyClient.panic(var0);
                }
                boolean var7 = RyClient.config.moduleOn("RECORDER");
                while (RyClient.playKey.consumeClick()) {
                    if (Recorder.playing()) {
                        Playback.stopPlayback(var0, true);
                    } else if (!var7) {
                        AltarMacro.say(var0, ChatFormatting.GRAY, "Recorder module is off (RyClient -> Modules).");
                    } else if (RyClient.config().rec.quick != null && !RyClient.config().rec.quick.isBlank()) {
                        Playback.play(var0, RyClient.config().rec.quick, false);
                    } else {
                        AltarMacro.say(var0, ChatFormatting.GRAY, "No quick play recording set (Recorder -> Settings).");
                    }
                }
                while (RyClient.chainKey.consumeClick()) {
                    Scheduler.toggle(var0);
                }
                ChestMenuScreen.tick(var0);
                StorageSearch.tick(var0);
                // the game froze or you tabbed in/out: hold every macro for a moment (core.Hiccup)
                com.ryclient.misc.AutoSell.tick(var0);
                if (!com.ryclient.core.Hiccup.tick(var0)) {
                    LookAt.tick(var0);
                    GoTo.tick(var0);
                    com.ryclient.pathfinding.training.GotoTrainer.tick(var0);
                    com.ryclient.pathfinding.aotv.AotvCommands.tick(var0);
                    com.ryclient.pathfinding.route.HybridGo.tick(var0);
                    com.ryclient.pathfinding.route.Trip.tick(var0);
                    com.ryclient.pathfinding.training.GotoRunLog.tick(var0);
                    com.ryclient.pathfinding.travel.Travel.tick(var0);
                    NpcFinder.tick(var0);
                    NpcQuest.tick(var0);
                    com.ryclient.npc.QuestRunner.tick(var0);
                    com.ryclient.npc.QuestRunner.offerResume(var0);
                    NpcDialogue.tick(var0);
                    MiningQol.tick(var0);
                    if (RyClient.config.moduleOn("MINING") || Miner.keepFocus()) {
                        Miner.tick(var0);
                    }
                    Commissions.tick(var0);
                    Routes.tick(var0);
                    Forager.tick(var0);
                    com.ryclient.farming.Farmer.tick(var0);
                    com.ryclient.farming.PestDestroyer.tick(var0);
                    com.ryclient.farming.PlotMaker.tick(var0);
                    com.ryclient.pathfinding.fly.FlyGo.tick(var0);
                    com.ryclient.pathfinding.PathUnstick.tick(var0);
                    com.ryclient.misc.UpdateCheck.tick(var0);
                    com.ryclient.visuals.Freecam.tick(var0);
                    com.ryclient.bazaar.BookCombiner.tick(var0);
                    com.ryclient.misc.Carnival.tick(var0);
                    com.ryclient.misc.Rates.tick(var0);
                    com.ryclient.mining.Excavator.tick(var0);
                    Hunter.tick(var0);
                    LushEsp.tick(var0);
                    Catcher.tick(var0);
                    Fighter.tick(var0);
                    WarpTo.tick(var0);
                    LobbySwap.tick(var0);
                    Jump.tick(var0.player);
                }
                Failsafes.tick(var0);
                com.ryclient.core.BlockBounce.tick(var0);
                Log.tick(var0);
                Scheduler.tick(var0);
                try (TemporaryCollection var2 = var0.collectPerTickGizmos()) {
                    GoTo.draw();
                    com.ryclient.pathfinding.aotv.AotvRender.draw();
                    NpcFinder.draw();
                    Miner.draw();
                    Commissions.draw();
                    RouteRender.draw();
                    ForagerRender.draw();
                    LushEsp.draw();
                    HuntRender.draw();
                    Catcher.draw();
                    Fighter.draw();
                    WarpTo.draw();
                }
                AutoFishClient.tick(var0);
                if (RyClient.config.moduleOn("DUNGEONS")) {
                    Wardrobe.tick(var0);
                    LeapScreen.tick(var0);
                    EquipmentScreen.tick(var0);
                    PetsScreen.tick(var0);
                    LoadoutScreen.tick(var0);
                    PetQuick.tick(var0);
                    PetBook.tick(var0);
                    Loadouts.tick(var0);
                }
                while (RyClient.recordKey.consumeClick()) {
                    if (Recorder.recording() || Recorder.countingDown()) {
                        Recorder.stopAll(var0);
                    } else if (!var7) {
                        AltarMacro.say(var0, ChatFormatting.GRAY, "Recorder module is off (RyClient -> Modules).");
                    } else {
                        Recorder.startCountdown(var0, RecordingFiles.autoName());
                    }
                }
                for (;
                    RyClient.ungrabKey.consumeClick();
                    AltarMacro.say(var0, ChatFormatting.YELLOW, RyClient.mouseFree ? "Mouse released (press again to grab it back)." : "Mouse grabbed.")
                ) {
                    RyClient.mouseFree = !RyClient.mouseFree;
                    if (RyClient.mouseFree) {
                        var0.mouseHandler.releaseMouse();
                    } else if (var0.gui.screen() == null) {
                        var0.mouseHandler.grabMouse();
                    }
                }
                MouseFree.tick(var0);
                if (RyClient.mouseFree && var0.gui.screen() == null && var0.mouseHandler.isMouseGrabbed()) {
                    var0.mouseHandler.releaseMouse();
                }
                if (com.ryclient.visuals.ItemCommand.openNow && var0.gui.screen() == null) {
                    com.ryclient.visuals.ItemCommand.openNow = false;
                    var0.gui.setScreen(new com.ryclient.gui.visuals.ItemChangerScreen(null));
                }
                if (MobEsp.openNow && var0.gui.screen() == null) {
                    MobEsp.openNow = false;
                    var0.gui.setScreen(com.ryclient.gui.dashboard.DashboardScreen.visuals());
                }
                if ((RyClient.openGui || RyClient.openPage != null) && var0.gui.screen() == null) {
                    Tabs.Tab var8 = RyClient.openPage != null ? RyClient.openPage : Tabs.Tab.HOME;
                    RyClient.openGui = false;
                    RyClient.openPage = null;
                    var0.gui.setScreen(Tabs.create(var8));
                    GuiUtil.clickSound();
                }
                if (RyClient.config.moduleOn("ALTAR") || RyClient.macro.running()) {
                    RyClient.macro.tick(var0);
                }
                if (RyClient.anyRunning()) {
                    MacroConfig var9 = RyClient.macro.config();
                    var9.stats.macroMs += 50L;
                    if (++RyClient.statTicks >= 1200) {
                        RyClient.statTicks = 0;
                        if (RyClient.macro.running()) {
                            RyClient.macro.bankProfit();
                        } else {
                            var9.save();
                        }
                    }
                }
                if (RyClient.config.moduleOn("CRAFT") || RyClient.craft.running()) {
                    RyClient.craft.tick(var0);
                }
                BazaarFlipper.tick(var0);
                com.ryclient.bazaarunlocker.BazaarUnlocker.tick(var0);
                DebugDump.tick(var0);
                Guard.tick(var0);
            }
        );
    }
}
