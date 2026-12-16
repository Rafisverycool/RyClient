package com.ryclient;

import com.ryclient.altar.calc.DragonCalc;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.combat.Fighter;
import com.ryclient.core.DebugDump;
import com.ryclient.core.Guard;
import com.ryclient.core.Log;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.Purse;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.Tabs;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.keys.KeyHolder;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.RouteCommands;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.recorder.Playback;
import com.ryclient.recorder.Recorder;
import com.ryclient.recorder.RecordingFiles;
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

/** The /ryclient command tree (also /ry and /h). */
final class RyCommands {
    private RyCommands() {
    }

    static void register() {
        ClientCommandRegistrationCallback.EVENT
        .register(
            (var0, var1) -> {
                SuggestionProvider var2 = (var0x, var1x) -> {
                    for (String var3x : RecordingFiles.names()) {
                        if (var3x.toLowerCase(Locale.ROOT).startsWith(var1x.getRemaining().toLowerCase(Locale.ROOT))) {
                            var1x.suggest(var3x);
                        }
                    }
                    return var1x.buildFuture();
                };
                LiteralCommandNode var3 = var0.register((com.mojang.brigadier.builder.LiteralArgumentBuilder) ClientCommands.literal("ryclient")
                    .executes(
                        var0x -> {
                            RyClient.openGui = true;
                            return 1;
                        }
                    )
                    .then(
                        ClientCommands.literal(
                            "home"
                        )
                        .executes(
                            var0x -> {
                                RyClient.openPage = Tabs.Tab.HOME;
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "name"
                        )
                        .executes(
                            var0x -> {
                                RyClient.config()
                                .nickname = "";
                                RyClient.config()
                                .save();
                                AltarMacro.say(
                                    Minecraft.getInstance(),
                                    ChatFormatting.GRAY,
                                    "Home will greet you by your Minecraft name."
                                );
                                return 1;
                            }
                        )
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
                                    RyClient.config()
                                    .nickname = var1x.length()
                                    > 24
                                    ? var1x.substring(
                                        0,
                                        24
                                    )
                                    : var1x;
                                    RyClient.config()
                                    .save();
                                    AltarMacro.say(
                                        Minecraft.getInstance(),
                                        ChatFormatting.GOLD,
                                        "Hi, "
                                        + RyClient.config()
                                        .nickname
                                        + "!"
                                    );
                                    return 1;
                                }
                            )
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "keys"
                        )
                        .executes(
                            var0x -> {
                                RyClient.openPage = Tabs.Tab.KEYS;
                                return 1;
                            }
                        )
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
                        )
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
                    )
                    .then(
                        ClientCommands.literal(
                            "recorder"
                        )
                        .executes(
                            var0x -> {
                                RyClient.openPage = Tabs.Tab.RECORDER;
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "myom"
                        )
                        .executes(
                            var0x -> {
                                RyClient.openPage = Tabs.Tab.RECORDER;
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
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
                                        RecordingFiles.autoName()
                                    );
                                }
                                return 1;
                            }
                        )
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
                        )
                        .then(
                            ClientCommands.literal(
                                "list"
                            )
                            .executes(
                                var0x -> {
                                    RyClient.listRecordings(
                                        Minecraft.getInstance()
                                    );
                                    return 1;
                                }
                            )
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
                    )
                    .then(
                        ClientCommands.literal(
                            "play"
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
                                    Playback.play(
                                        Minecraft.getInstance(),
                                        StringArgumentType.getString(
                                            var0x,
                                            "name"
                                        ),
                                        false
                                    );
                                    return 1;
                                }
                            )
                            .then(
                                ClientCommands.literal(
                                    "loop"
                                )
                                .executes(
                                    var0x -> {
                                        Playback.play(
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
                    )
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
                                    Playback.play(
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
                    .then(
                        ClientCommands.literal(
                            "recordings"
                        )
                        .executes(
                            var0x -> {
                                RyClient.listRecordings(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                    )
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
                                        RecordingFiles.delete(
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
                    )
                    .then(
                        ClientCommands.literal(
                            "halt"
                        )
                        .executes(
                            var0x -> {
                                RyClient.panic(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "gui"
                        )
                        .executes(
                            var0x -> {
                                RyClient.openGui = true;
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "start"
                        )
                        .executes(
                            var0x -> {
                                RyClient.macro.start(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "stop"
                        )
                        .executes(
                            var0x -> {
                                if (RyClient.macro.running()
                                )
                                {
                                    RyClient.macro.stop(
                                        Minecraft.getInstance(),
                                        "Stopped."
                                    );
                                }
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "calc"
                        )
                        .executes(
                            var0x -> {
                                DragonCalc.run(
                                    Minecraft.getInstance(),
                                    RyClient.config,
                                    null
                                );
                                return 1;
                            }
                        )
                        .then(
                            ClientCommands.argument(
                                "type",
                                StringArgumentType.word()
                            )
                            .executes(
                                var0x -> {
                                    DragonCalc.run(
                                        Minecraft.getInstance(),
                                        RyClient.config,
                                        StringArgumentType.getString(
                                            var0x,
                                            "type"
                                        )
                                    );
                                    return 1;
                                }
                            )
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "craft"
                        )
                        .executes(
                            var0x -> {
                                RyClient.craft.toggle(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                        .then(
                            ClientCommands.literal(
                                "wait"
                            )
                            .executes(
                                var0x -> {
                                    RyClient.craft.start(
                                        Minecraft.getInstance(),
                                        true
                                    );
                                    return 1;
                                }
                            )
                        )
                        .then(
                            ClientCommands.literal(
                                "stop"
                            )
                            .executes(
                                var0x -> {
                                    if (RyClient.craft.running()
                                    )
                                    {
                                        RyClient.craft.stop(
                                            Minecraft.getInstance(),
                                            "Craft mode stopped."
                                        );
                                    }
                                    return 1;
                                }
                            )
                        )
                    )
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
                                    RyClient.toggleSelected(
                                        var1x
                                    );
                                    return 1;
                                }
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "restart"
                        )
                        .executes(
                            var0x -> {
                                Minecraft var1x = Minecraft.getInstance();
                                boolean var2x = RyClient.craft.running()
                                || "craft"
                                .equalsIgnoreCase(
                                    RyClient.macro.config()
                                    .mode
                                );
                                if (RyClient.macro.running()
                                )
                                {
                                    RyClient.macro.stop(
                                        var1x,
                                        "Restarting..."
                                    );
                                }
                                if (RyClient.craft.running()
                                )
                                {
                                    RyClient.craft.stop(
                                        var1x,
                                        "Restarting..."
                                    );
                                }
                                Guard.clear();
                                if (var2x
                                )
                                {
                                    RyClient.craft.start(
                                        var1x,
                                        false
                                    );
                                } else {
                                    RyClient.macro.start(
                                        var1x
                                    );
                                }
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "unpark"
                        )
                        .executes(
                            var0x -> {
                                RyClient.craft.unpark(
                                    Minecraft.getInstance(),
                                    0
                                );
                                return 1;
                            }
                        )
                        .then(
                            ClientCommands.literal(
                                "all"
                            )
                            .executes(
                                var0x -> {
                                    RyClient.craft.unpark(
                                        Minecraft.getInstance(),
                                        0
                                    );
                                    return 1;
                                }
                            )
                        )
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
                                    RyClient.craft.unpark(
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
                    )
                    .then(
                        ClientCommands.literal(
                            "emptystash"
                        )
                        .executes(
                            var0x -> {
                                RyClient.craft.emptyStash(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                    )
                    .then(
                        ClientCommands.literal(
                            "autoflip"
                        )
                        .executes(
                            var0x -> {
                                RyClient.craft.autoFlip(
                                    Minecraft.getInstance()
                                );
                                return 1;
                            }
                        )
                    )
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
                    )
                    .then(
                        ClientCommands.literal("stats")
                        .executes(var0x -> {
                                RyClient.macro.printStats(
                                    Minecraft.getInstance()
                                );
                                return 1;
                        })
                    )
                    .then(
                        ClientCommands.literal("reset")
                        .executes(var0x -> {
                                RyClient.macro.bankProfit();
                                RyClient.macro.tracker().reset();
                                RyClient.macro.resetBanked();
                                AltarMacro.say(
                                    Minecraft.getInstance(),
                                    ChatFormatting.YELLOW,
                                    "Stats reset."
                                );
                                return 1;
                        })
                    )
                    .then(
                        ClientCommands.literal("reload")
                        .executes(var0x -> {
                                RyClient.config = MacroConfig.load();
                                RyClient.macro.setConfig(RyClient.config);
                                AltarMacro.say(
                                    Minecraft.getInstance(),
                                    ChatFormatting.GREEN,
                                    "Reloaded "
                                    + MacroConfig.path()
                                    .getFileName()
                                );
                                return 1;
                        })
                    )
                    .then(
                        ClientCommands.literal(
                            "log"
                        )
                        .executes(var0x -> {
                                Log.tellWhere(
                                    Minecraft.getInstance()
                                );
                                return 1;
                        })
                        .then(
                            ClientCommands.literal("open")
                            .executes(var0x -> {
                                    Log.open();
                                    return 1;
                            })
                        )
                    )
                    .then(
                        ClientCommands.literal("dump")
                        .executes(var0x -> {
                                DebugDump.toggle(
                                    Minecraft.getInstance()
                                );
                                return 1;
                        })
                    )
                    .then(LookAt.command("lookAt"))
                    .then(LookAt.command("lookat"))
                    .then(GoTo.command("goto"))
                    .then(com.ryclient.pathfinding.aotv.AotvCommands.ground("aotvgo"))
                    .then(com.ryclient.pathfinding.aotv.AotvCommands.air("airgo"))
                    .then(NpcFinder.command("npc")).then(NpcQuest.command("quest")).then(ClientCommands.literal("files").executes(ctxf -> {
                                RyClient.openFiles();
                                return 1;
                    }))
                    .then(com.ryclient.visuals.ItemCommand.command("item"))
                    .then(com.ryclient.visuals.MobEsp.command("esp"))
                    .then(Miner.command("mine"))
                    .then(Forager.command("forage"))
                    .then(com.ryclient.farming.Farmer.command("farm"))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("fly")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument("y", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument("z", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                            .executes(x -> {
                                int bx = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(x, "x"), by = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(x, "y"), bz = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(x, "z");
                                net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance();
                                m.execute(() -> {
                                    if (!com.ryclient.pathfinding.fly.FlyGo.start(m, new net.minecraft.world.phys.Vec3(bx + 0.5, by, bz + 0.5), 1.0))
                                        com.ryclient.altar.macro.AltarMacro.say(m, net.minecraft.ChatFormatting.RED, "Flying only works on the Garden or your Private Island, where you can fly.");
                                });
                                return 1;
                            }))))
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("stop").executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.pathfinding.fly.FlyGo.stop(m)); return 1; })))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("plotmaker")
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("start")
                            .executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.farming.PlotMaker.start(m, 0)); return 1; })
                            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument("plot", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 24))
                                .executes(x -> { int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(x, "plot"); net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.farming.PlotMaker.start(m, n)); return 1; })))
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("stop")
                            .executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.farming.PlotMaker.stop(m, "Stopped.")); return 1; })))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("rates").then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("reset").executes(x -> { com.ryclient.misc.Rates.reset(); return 1; })))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("carnival").executes(x -> { com.ryclient.misc.Carnival.toggle(net.minecraft.client.Minecraft.getInstance()); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("books").executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.bazaar.BookCombiner.start(m)); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("blocks").executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.pathfinding.BlockDump.dump(m)); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("autosell").executes(x -> { com.ryclient.misc.AutoSell.start(net.minecraft.client.Minecraft.getInstance()); return 1; }))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("freecam").executes(x -> { com.ryclient.visuals.Freecam.toggle(net.minecraft.client.Minecraft.getInstance()); return 1; })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("speed")
                            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument("blocks", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.05, 10.0))
                                .executes(x -> { double v = com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(x, "blocks"); net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.visuals.Freecam.setSpeed(m, v)); return 1; }))))
                    .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("pip").executes(x -> { net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getInstance(); m.execute(() -> com.ryclient.visuals.Pip.toggle(m)); return 1; }))
                    .then(com.ryclient.farming.Farmer.command("farming"))
                    .then(Hunter.command("hunting"))
                    .then(Hunter.command("hunt"))
                    .then(Catcher.command("catch"))
                    .then(Fighter.command("combat"))
                    .then(Fighter.command("fight"))
                    .then(com.ryclient.misc.DiscordRpc.command("discord"))
                    .then(WarpTo.command("warp"))
                    .then(Forager.command("foraging"))
                    .then(RyClient.scheduler("schedule"))
                    .then(RyClient.scheduler("scheduler"))
                    .then(RyClient.scheduler("chain"))
                    .then(Commissions.command("comm"))
                    .then(Commissions.command("commissions"))
                    .then(RouteCommands.addCommand("add"))
                    .then(RouteCommands.routeCommand("route"))
                );
                var0.register((com.mojang.brigadier.builder.LiteralArgumentBuilder) ClientCommands.literal("ry").executes(var0x -> {
                            RyClient.openGui = true;
                            return 1;
                    }).redirect(var3));
                var0.register((com.mojang.brigadier.builder.LiteralArgumentBuilder) ClientCommands.literal("h").executes(var0x -> {
                            RyClient.openGui = true;
                            return 1;
                    }).redirect(var3));
            }
        );
    }
}
