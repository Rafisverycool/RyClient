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


import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import com.altarmacro.fish.stats.SessionStats;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public final class ModCommands {
    private ModCommands() {
    }

    public static void register(AutomationController var0, SessionStats var1, Runnable var2) {
        ClientCommandRegistrationCallback.EVENT
            .register(
                (ClientCommandRegistrationCallback)(var3, var4) -> var3.register(
                    (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                "autofish"
                                            )
                                            .executes(var1xxx -> reply((FabricClientCommandSource)var1xxx.getSource(), var1.summary())))
                                        .then(ClientCommands.literal("menu").executes(var1xx -> {
                                            var2.run();
                                            return 1;
                                        })))
                                    .then(
                                        ClientCommands.literal("stats")
                                            .executes(var1xxx -> reply((FabricClientCommandSource)var1xxx.getSource(), var1.summary()))
                                    ))
                                .then(ClientCommands.literal("reset").executes(var1xxx -> {
                                    var1.reset();
                                    return reply((FabricClientCommandSource)var1xxx.getSource(), "Statistics reset.");
                                })))
                            .then(ClientCommands.literal("stop").executes(var1xx -> {
                                var0.stop(((FabricClientCommandSource)var1xx.getSource()).getClient(), "command");
                                return 1;
                            })))
                        .then(
                            ClientCommands.literal("reload")
                                .executes(
                                    var1xx -> {
                                        var0.stop(((FabricClientCommandSource)var1xx.getSource()).getClient(), "reloading the config");
                                        return reply(
                                            (FabricClientCommandSource)var1xx.getSource(),
                                            ModConfig.reload()
                                                ? "Config reloaded."
                                                : "The config file has an error, so the old values are still in use. See the log."
                                        );
                                    }
                                )
                        )
                )
            );
    }

    private static int reply(FabricClientCommandSource var0, String var1) {
        var0.sendFeedback(Component.literal("[AutoFish] " + var1));
        return 1;
    }
}
