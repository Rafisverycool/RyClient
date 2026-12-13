package com.ryclient.fish.ui;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;

public final class BobCommand {
    private BobCommand() {
    }

    public static void register(Runnable var0, Runnable var1) {
        ClientCommandRegistrationCallback.EVENT
            .register(
                (ClientCommandRegistrationCallback)(var2, var3) -> var2.register(
                    (LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal("bob").executes(var1xx -> {
                        var0.run();
                        return 1;
                    })).then(ClientCommands.literal("toggle").executes(var1xxx -> {
                        var1.run();
                        return 1;
                    }))
                )
            );
    }
}
