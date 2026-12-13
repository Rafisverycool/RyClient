package com.ryclient.fish.ui;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationController;
import com.ryclient.fish.stats.SessionStats;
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
