package com.ryclient;

import com.ryclient.bazaar.flipper.BazaarFlipper;
import com.ryclient.core.Failsafes;
import com.ryclient.core.Log;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.BrowserScreen;
import com.ryclient.gui.Hud;
import com.ryclient.gui.TabChrome;
import com.ryclient.gui.TabPicker;
import com.ryclient.gui.Tabs;
import com.ryclient.gui.dungeons.LoadoutScreen;
import com.ryclient.gui.dungeons.PetsScreen;
import com.ryclient.hunting.Hunter;
import com.ryclient.keys.KeyHolder;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MiningQol;
import com.ryclient.npc.NpcDialogue;
import com.ryclient.recorder.Recorder;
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

/** Screen hooks, the status HUD and incoming chat. */
final class RyEvents {
    private RyEvents() {
    }

    static void register() {
        ScreenEvents.AFTER_INIT.register((var0, var1, var2, var3) -> {
                if (var1 instanceof AbstractContainerScreen) {
                    var0.schedule(() -> {
                            if (var0.gui.screen() == var1 && RyClient.config.moduleOn("DUNGEONS")) {
                                PetsScreen.tick(var0);
                                LoadoutScreen.tick(var0);
                            }
                    });
                }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("ryclient", "status"), (var0, var1) -> {
                Minecraft var2 = Minecraft.getInstance();
                if (RyClient.config.moduleOn("KEYS")) {
                    KeyHolder.frame(var2);
                }
                Hud.draw(var0, var2);
        });
        ScreenEvents.AFTER_INIT.register((var0, var1, var2, var3) -> {
                if (var1 instanceof BrowserScreen) {
                    ScreenMouseEvents.beforeMouseDrag(var1).register((BeforeMouseDrag)(var0x, var1x, var2x, var4) -> Tabs.drag(var1x.y()));
                    ScreenMouseEvents.beforeMouseRelease(var1).register((BeforeMouseRelease)(var0x, var1x) -> Tabs.release());
                    ScreenMouseEvents.allowMouseScroll(var1).register((AllowMouseScroll)(var0x, var1x, var3x, var5, var7) -> !TabPicker.scroll(var1x, var3x, var7));
                    ScreenMouseEvents.allowMouseClick(var1).register((AllowMouseClick)(var0x, var1x) -> !TabChrome.sideButton(var1x.button()));
                }
        });
        ScreenEvents.AFTER_INIT.register((var0, var1, var2, var3) -> {
                if (var1 instanceof AbstractContainerScreen var4) {
                    ScreenMouseEvents.beforeMouseClick(var1).register((BeforeMouseClick)(var1x, var2x) -> {
                            if (RyClient.config.moduleOn("RECORDER")) {
                                Recorder.onSlotClick(var4, var2x);
                            }
                    });
                    ScreenKeyboardEvents.beforeKeyPress(var1).register((BeforeKeyPress)(var1x, var2x) -> {
                            if (RyClient.config.moduleOn("RECORDER")) {
                                Recorder.onSlotKey(var4, var2x);
                            }
                    });
                }
        });
        ClientSendMessageEvents.COMMAND.register(Recorder::onCommand);
        ClientSendMessageEvents.CHAT.register(Recorder::onChat);
        ClientReceiveMessageEvents.GAME.register((var0, var1) -> {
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
                    if (RyClient.config.moduleOn("ALTAR")) {
                        RyClient.macro.onChat(Minecraft.getInstance(), var0);
                    }
                    if (RyClient.config.moduleOn("CRAFT")) {
                        RyClient.craft.onChat(Minecraft.getInstance(), var0);
                    }
                }
        });
    }
}
