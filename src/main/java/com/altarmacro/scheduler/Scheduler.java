package com.altarmacro.scheduler;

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
import com.altarmacro.*;


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationController;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

public final class Scheduler {
    private static boolean running;
    private static Scheduler.Phase phase = Scheduler.Phase.BEGIN;
    private static int index;
    private static int round;
    private static int ticks;
    private static long since;
    private static int plays;
    private static Runnable restore;
    private static long playingSince;
    private static long breakUntil;
    private static int joins;
    private static int resumeAt = -1;
    private static int resumeLeft;
    private static ServerData server;
    private static final String MITHRIL = "Mithril";
    private static final String BLOCKS = "Custom blocks";
    private static final String COMMISSIONS = "Commissions";
    private static final String ROUTE = "Route: ";
    private static final String AS_SET = "As set in its tab";
    private static final String NEARBY = "Nearby trees";
    private static final String QUEUE = "Current queue";
    private static final Pattern PART = Pattern.compile("(\\d{1,6})\\s*([hms]?)");

    private Scheduler() {
    }

    public static boolean running() {
        return running;
    }

    public static int index() {
        return running ? index : -1;
    }

    private static MacroConfig.ScheduleCfg cfg() {
        return AltarMacroClient.config().schedule;
    }

    public static Scheduler.Type type(MacroConfig.ScheduleItem var0) {
        try {
            return Scheduler.Type.valueOf(var0.type);
        } catch (Exception var2) {
            return Scheduler.Type.WAIT;
        }
    }

    public static MacroConfig.ScheduleItem create(Scheduler.Type var0) {
        MacroConfig.ScheduleItem var1 = new MacroConfig.ScheduleItem();
        var1.type = var0.name();
        var1.run = var0 == Scheduler.Type.WAIT ? 60 : (var0.endless ? 1800 : 0);
        var1.pause = var0 == Scheduler.Type.WAIT ? 0 : 5;
        return var1;
    }

    public static List<String> modes(Scheduler.Type var0) {
        ArrayList var1 = new ArrayList();
        switch (var0) {
            case MINING:
                var1.addAll(List.of("Mithril", "Custom blocks", "Commissions"));

                for (String var7 : Routes.MINING.routes().keySet()) {
                    var1.add("Route: " + var7);
                }
                break;
            case FORAGE:
                var1.addAll(List.of("As set in its tab", "Nearby trees"));

                for (String var6 : Routes.FORAGING.routes().keySet()) {
                    var1.add("Route: " + var6);
                }
            case FISHING:
            case ALTAR:
            default:
                break;
            case CRAFT:
                var1.add("Current queue");
                var1.addAll(CraftPresets.builtIn().keySet());

                for (String var3 : AltarMacroClient.config().craft.presets.keySet()) {
                    if (!var1.contains(var3)) {
                        var1.add(var3);
                    }
                }
        }

        return var1;
    }

    public static String mode(MacroConfig.ScheduleItem var0) {
        if (!var0.arg.isBlank()) {
            return var0.arg;
        } else {
            return switch (type(var0)) {
                case MINING -> "Mithril";
                case FORAGE -> "As set in its tab";
                default -> "";
                case CRAFT -> "Current queue";
            };
        }
    }

    public static String name(MacroConfig.ScheduleItem var0) {
        Scheduler.Type var1 = type(var0);

        return switch (var1) {
            case MINING -> var1.title + ": " + mode(var0);
            case FORAGE, CRAFT, RECORDING, COMMAND -> var0.arg.isBlank() ? var1.title : var1.title + ": " + var0.arg;
            default -> var1.title;
        };
    }

    public static String amount(MacroConfig.ScheduleItem var0) {
        Scheduler.Type var1 = type(var0);
        if (var1 == Scheduler.Type.UNPARK) {
            return var0.times > 0 ? String.valueOf(var0.times) : "";
        } else if (var0.run > 0) {
            return time(var0.run);
        } else {
            return var1 == Scheduler.Type.RECORDING && var0.times > 1 ? var0.times + "x" : "";
        }
    }

    public static void amount(MacroConfig.ScheduleItem var0, String var1) {
        Scheduler.Type var2 = type(var0);
        String var3 = var1.trim().toLowerCase(Locale.ROOT);
        if (var2 == Scheduler.Type.UNPARK) {
            if (var3.matches("\\d{0,4}")) {
                var0.times = var3.isEmpty() ? 0 : Integer.parseInt(var3);
            }
        } else if (var2 == Scheduler.Type.RECORDING && var3.matches("\\d{1,4}\\s*x")) {
            var0.times = Integer.parseInt(var3.replaceAll("\\D", ""));
            var0.run = 0;
        } else {
            int var4 = parse(var1);
            if (var4 > 0 || var4 == 0 && !needsTime(var2)) {
                var0.run = var4;
                var0.times = 0;
            }
        }
    }

    public static boolean needsTime(Scheduler.Type var0) {
        return var0.endless && var0 != Scheduler.Type.FORAGE;
    }

    public static void upgrade(MacroConfig var0) {
        for (MacroConfig.ScheduleItem var2 : var0.schedule.items) {
            String var4 = String.valueOf(var2.type);

            String var3 = switch (var4) {
                case "MITHRIL" -> "Mithril";
                case "BLOCKS" -> "Custom blocks";
                case "COMMISSIONS" -> "Commissions";
                case "ROUTE" -> {
                    ModConfig.reload();
                    yield "Route: " + ModConfig.get().mining.route;
                }
                default -> null;
            };
            if (var3 != null) {
                var2.type = Scheduler.Type.MINING.name();
                var2.arg = var3;
            }
        }

        if (var0.rec.chain != null) {
            for (MacroConfig.ChainTask var7 : var0.rec.chain) {
                if (var7 != null && var7.type != null) {
                    MacroConfig.ScheduleItem var8 = new MacroConfig.ScheduleItem();
                    String var9 = var7.type;

                    var8.type = (switch (var9) {
                        case "rec" -> Scheduler.Type.RECORDING;
                        case "craft" -> Scheduler.Type.CRAFT;
                        case "altar" -> Scheduler.Type.ALTAR;
                        case "cmd" -> Scheduler.Type.COMMAND;
                        case "unpark" -> Scheduler.Type.UNPARK;
                        case "empty" -> Scheduler.Type.STASH;
                        case "autoflip" -> Scheduler.Type.AUTOFLIP;
                        default -> Scheduler.Type.WAIT;
                    }).name();
                    var8.arg = var7.arg == null ? "" : var7.arg;
                    var9 = var7.type;
                    switch (var9) {
                        case "rec":
                            if (var7.timed) {
                                var8.run = var7.n * 60;
                            } else {
                                var8.times = var7.n;
                            }
                            break;
                        case "altar":
                            var8.run = var7.n * 60;
                            break;
                        case "wait":
                            var8.run = var7.n;
                            break;
                        case "unpark":
                            var8.times = var7.n;
                    }

                    var0.schedule.items.add(var8);
                }
            }

            var0.rec.chain = null;
        }
    }

    public static int parse(String var0) {
        var0 = var0.trim().toLowerCase(Locale.ROOT);
        if (var0.isEmpty()) {
            return 0;
        } else if (var0.length() <= 24 && var0.matches("\\d{1,6}\\s*[hms]?(\\s*\\d{1,6}\\s*[hms])*")) {
            long var1 = 0L;
            Matcher var3 = PART.matcher(var0);

            while (var3.find()) {
                long var10001 = Long.parseLong(var3.group(1));
                String var4 = var3.group(2);

                var1 += var10001 * switch (var4) {
                    case "h" -> 3600;
                    case "s" -> 1;
                    default -> 60;
                };
            }

            return (int)Math.min(var1, 604800L);
        } else {
            return -1;
        }
    }

    public static String time(long var0) {
        if (var0 <= 0L) {
            return "0s";
        } else {
            StringBuilder var2 = new StringBuilder();
            if (var0 >= 3600L) {
                var2.append(var0 / 3600L).append("h ");
            }

            if (var0 % 3600L >= 60L) {
                var2.append(var0 % 3600L / 60L).append("m ");
            }

            if (var0 % 60L > 0L) {
                var2.append(var0 % 60L).append("s");
            }

            return var2.toString().trim();
        }
    }

    public static long left() {
        if (running && (phase == Scheduler.Phase.RUN || phase == Scheduler.Phase.PAUSE) && index < cfg().items.size()) {
            MacroConfig.ScheduleItem var0 = cfg().items.get(index);
            int var1 = phase == Scheduler.Phase.PAUSE ? var0.pause : runTime(var0);
            return var1 <= 0 ? -1L : Math.max(0L, var1 - (System.currentTimeMillis() - since) / 1000L);
        } else {
            return -1L;
        }
    }

    public static String status() {
        if (!running) {
            return "Off";
        } else if (phase == Scheduler.Phase.BREAK) {
            return "Break, back in " + time(Math.max(0L, (breakUntil - System.currentTimeMillis()) / 1000L));
        } else if (phase != Scheduler.Phase.JOIN && phase != Scheduler.Phase.SETTLE) {
            if (index >= cfg().items.size()) {
                return "Off";
            } else {
                MacroConfig.ScheduleItem var0 = cfg().items.get(index);
                long var1 = left();
                String var3 = phase == Scheduler.Phase.PAUSE ? "pause" : (phase == Scheduler.Phase.BEGIN ? name(var0) + " (starting)" : name(var0));
                return index
                    + 1
                    + "/"
                    + cfg().items.size()
                    + ": "
                    + var3
                    + (var1 >= 0L ? ", " + time(var1) + " left" : "")
                    + (cfg().repeat == 1 ? "" : ", round " + (round + 1) + (cfg().repeat > 0 ? "/" + cfg().repeat : ""))
                    + (!cfg().breaks ? "" : (untilBreak() < 60000L ? ", break soon" : ", break in " + time(untilBreak() / 60000L * 60L)));
            }
        } else {
            return "Rejoining after the break";
        }
    }

    private static int runTime(MacroConfig.ScheduleItem var0) {
        return index == resumeAt ? resumeLeft : var0.run;
    }

    static int resumeFrom(List<MacroConfig.ScheduleItem> var0, int var1) {
        int var2 = var1;

        while (var2 > 0 && (type(var0.get(var2 - 1)) == Scheduler.Type.COMMAND || type(var0.get(var2 - 1)) == Scheduler.Type.WAIT)) {
            var2--;
        }

        return var2;
    }

    private static long untilBreak() {
        return playingSince + cfg().breakAfter * 1000L - System.currentTimeMillis();
    }

    private static boolean away() {
        return phase == Scheduler.Phase.BREAK || phase == Scheduler.Phase.JOIN || phase == Scheduler.Phase.SETTLE;
    }

    public static void toggle(Minecraft var0) {
        if (running) {
            stop(var0, "stopped.");
        } else {
            start(var0);
        }
    }

    public static void start(Minecraft var0) {
        if (!running && var0.player != null) {
            List var1 = cfg().items;
            if (!AltarMacroClient.config().moduleOn("SCHEDULER")) {
                say(var0, ChatFormatting.RED, "its module is off (Modules page).");
            } else if (var1.isEmpty()) {
                say(var0, ChatFormatting.RED, "nothing in it yet. Add actions on the Scheduler page.");
            } else {
                for (int var2 = 0; var2 < var1.size(); var2++) {
                    String var3 = problem((MacroConfig.ScheduleItem)var1.get(var2));
                    if (var3 != null) {
                        say(var0, ChatFormatting.RED, "action " + (var2 + 1) + " (" + name((MacroConfig.ScheduleItem)var1.get(var2)) + "): " + var3 + ".");
                        return;
                    }
                }

                AutomationController var4 = AutoFishClient.controller();
                if (!AltarMacroClient.anyRunning() && !Recorder.playing() && !Recorder.recording() && !Miner.keepFocus() && (var4 == null || !var4.isEnabled())
                    )
                 {
                    running = true;
                    round = 0;
                    index = 0;
                    resumeAt = -1;
                    playingSince = System.currentTimeMillis();
                    go(Scheduler.Phase.BEGIN);
                    say(var0, ChatFormatting.AQUA, "started, " + var1.size() + " action" + (var1.size() == 1 ? "" : "s") + ".");
                } else {
                    say(var0, ChatFormatting.RED, "stop what's running first.");
                }
            }
        }
    }

    public static String problem(MacroConfig.ScheduleItem var0) {
        Scheduler.Type var1 = type(var0);
        if (var1.module != null && !AltarMacroClient.config().moduleOn(var1.module)) {
            return "module is off";
        } else if (var0.arg.startsWith("Route: ") && (var1 == Scheduler.Type.MINING || var1 == Scheduler.Type.FORAGE) && !modes(var1).contains(var0.arg)) {
            return "that route is gone";
        } else if (var1 == Scheduler.Type.CRAFT && !var0.arg.isBlank() && !modes(var1).contains(var0.arg)) {
            return "that preset is gone";
        } else if (needsTime(var1) && var0.run <= 0) {
            return "needs a time";
        } else if (var1 == Scheduler.Type.RECORDING && var0.arg.isBlank()) {
            return "pick a recording";
        } else {
            return var1 == Scheduler.Type.COMMAND && var0.arg.replace("/", "").isBlank() ? "type a command" : null;
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            if (phase == Scheduler.Phase.RUN && index < cfg().items.size()) {
                end(var0, cfg().items.get(index));
            }

            putBack();
            if (var1 != null) {
                say(var0, ChatFormatting.YELLOW, var1);
            }
        }
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        if (var0.player != null) {
            AltarMacro.say(var0, var1, "Scheduler: " + var2);
        }
    }

    private static void go(Scheduler.Phase var0) {
        phase = var0;
        ticks = 0;
        since = System.currentTimeMillis();
    }

    public static void tick(Minecraft var0) {
        if (running) {
            if (phase == Scheduler.Phase.BREAK || phase == Scheduler.Phase.JOIN) {
                onBreak(var0);
            } else if (var0.getConnection() == null) {
                stop(var0, null);
            } else if (var0.player != null && var0.level != null) {
                if (phase == Scheduler.Phase.SETTLE) {
                    settle(var0);
                } else {
                    List var1 = cfg().items;
                    if (index >= var1.size()) {
                        stop(var0, "the list changed, stopped.");
                    } else {
                        MacroConfig.ScheduleItem var2 = (MacroConfig.ScheduleItem)var1.get(index);
                        Scheduler.Type var3 = type(var2);
                        ticks++;
                        long var4 = System.currentTimeMillis() - since;
                        if (!cfg().breaks || untilBreak() > 0L || phase == Scheduler.Phase.RUN && !var3.endless && untilBreak() >= -600000L) {
                            switch (phase) {
                                case BEGIN:
                                    if (var3 != Scheduler.Type.WAIT && var0.gui.screen() != null) {
                                        return;
                                    }

                                    say(
                                        var0,
                                        ChatFormatting.GRAY,
                                        index + 1 + "/" + var1.size() + " " + name(var2) + (runTime(var2) > 0 ? " for " + time(runTime(var2)) : "") + "."
                                    );
                                    go(Scheduler.Phase.RUN);
                                    begin(var0, var2, var3);
                                    break;
                                case RUN:
                                    if (runTime(var2) > 0 && var4 >= runTime(var2) * 1000L) {
                                        end(var0, var2);
                                        go(Scheduler.Phase.PAUSE);
                                    } else if (var3 != Scheduler.Type.WAIT && ticks > 3 && !active(var2)) {
                                        putBack();
                                        if (var3 == Scheduler.Type.FORAGE && Forager.outOfTrees()) {
                                            go(Scheduler.Phase.PAUSE);
                                        } else if (var3.endless) {
                                            running = false;
                                            say(var0, ChatFormatting.YELLOW, name(var2) + " stopped early, so the schedule stopped too.");
                                        } else if (var3 == Scheduler.Type.RECORDING && (var2.run > 0 || --plays > 0)) {
                                            if (!Recorder.play(var0, var2.arg, false)) {
                                                go(Scheduler.Phase.PAUSE);
                                            }
                                        } else {
                                            go(Scheduler.Phase.PAUSE);
                                        }
                                    }
                                    break;
                                case PAUSE:
                                    if (var4 >= var2.pause * 1000L) {
                                        next(var0);
                                    }
                            }
                        } else {
                            takeBreak(var0, var2);
                        }
                    }
                }
            }
        }
    }

    private static void takeBreak(Minecraft var0, MacroConfig.ScheduleItem var1) {
        server = var0.getCurrentServer();
        if (server != null && !var0.isLocalServer()) {
            if (phase == Scheduler.Phase.PAUSE) {
                next(var0);
                if (!running) {
                    return;
                }
            }

            if (phase == Scheduler.Phase.RUN) {
                int var2 = var1.run > 0 ? Math.max(1, (int)(runTime(var1) - (System.currentTimeMillis() - since) / 1000L)) : 0;
                end(var0, var1);
                resumeAt = index;
                resumeLeft = var2;
            }

            breakUntil = System.currentTimeMillis() + cfg().breakFor * 1000L;
            joins = 0;
            go(Scheduler.Phase.BREAK);
            var0.schedule(() -> {
                var0.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                var0.gui.setScreen(new BreakScreen());
            });
        } else {
            say(var0, ChatFormatting.YELLOW, "breaks only work on servers, carrying on.");
            playingSince = System.currentTimeMillis();
        }
    }

    private static void onBreak(Minecraft var0) {
        ticks++;
        long var1 = System.currentTimeMillis();
        if (ticks > 20 && var0.player != null && var0.level != null) {
            go(Scheduler.Phase.SETTLE);
        } else if (phase == Scheduler.Phase.BREAK) {
            if (var1 >= breakUntil && var0.getConnection() == null) {
                join(var0);
            }
        } else if (var1 - since > 90000L || var1 - since > 2000L && var0.gui.screen() instanceof DisconnectedScreen) {
            if (joins >= 3) {
                running = false;
                return;
            }

            breakUntil = var1 + 60000L;
            go(Scheduler.Phase.BREAK);
            var0.gui.setScreen(new BreakScreen());
        }
    }

    public static void join(Minecraft var0) {
        if (running && phase == Scheduler.Phase.BREAK && server != null) {
            joins++;
            go(Scheduler.Phase.JOIN);
            ConnectScreen.startConnecting(new TitleScreen(), var0, ServerAddress.parseString(server.ip), server, false, null);
        }
    }

    private static void settle(Minecraft var0) {
        if (++ticks == 60) {
            String var1 = cfg().joinCommand.trim();
            if (var1.startsWith("/")) {
                var1 = var1.substring(1);
            }

            Failsafes.expectMove(12000L);
            if (!var1.isBlank()) {
                var0.getConnection().sendCommand(var1);
            }
        }

        if (ticks >= 300) {
            playingSince = System.currentTimeMillis();
            index = Math.min(index, resumeFrom(cfg().items, Math.min(index, cfg().items.size())));
            say(var0, ChatFormatting.AQUA, "break's over, carrying on.");
            go(Scheduler.Phase.BEGIN);
        }
    }

    private static void next(Minecraft var0) {
        if (index == resumeAt) {
            resumeAt = -1;
        }

        index++;
        if (index >= cfg().items.size()) {
            index = 0;
            round++;
            if (cfg().repeat > 0 && round >= cfg().repeat) {
                running = false;
                say(var0, ChatFormatting.GREEN, "finished.");
                return;
            }
        }

        go(Scheduler.Phase.BEGIN);
    }

    public static void skip(Minecraft var0) {
        if (running && index < cfg().items.size() && !away()) {
            if (phase == Scheduler.Phase.RUN) {
                end(var0, cfg().items.get(index));
            }

            next(var0);
        }
    }

    private static void begin(Minecraft var0, MacroConfig.ScheduleItem var1, Scheduler.Type var2) {
        switch (var2) {
            case MINING:
                String var6 = mode(var1);
                if (var6.equals("Commissions")) {
                    Commissions.start(var0);
                } else if (var6.startsWith("Route: ")) {
                    useRoute(Routes.MINING, var6.substring("Route: ".length()));
                    Routes.start(var0);
                } else {
                    mine(var0, var6.equals("Custom blocks") ? 1 : 0);
                }
                break;
            case FORAGE:
                String var5 = mode(var1);
                if (!var5.equals("As set in its tab")) {
                    useRoute(Routes.FORAGING, var5.startsWith("Route: ") ? var5.substring("Route: ".length()) : "");
                }

                Forager.start(var0);
                break;
            case FISHING:
                AutomationController var4 = AutoFishClient.controller();
                if (var4 != null && !var4.isEnabled()) {
                    var4.toggle(var0);
                }
                break;
            case ALTAR:
                AltarMacroClient.macro().start(var0);
                break;
            case CRAFT:
                if (!mode(var1).equals("Current queue")) {
                    CraftPresets.load(AltarMacroClient.config(), var1.arg);
                }

                AltarMacroClient.craft().start(var0, false);
                break;
            case AUTOFLIP:
                AltarMacroClient.craft().autoFlip(var0);
                break;
            case UNPARK:
                AltarMacroClient.craft().unpark(var0, var1.times);
                break;
            case STASH:
                AltarMacroClient.craft().emptyStash(var0);
                break;
            case RECORDING:
                plays = Math.max(1, var1.times);
                if (!Recorder.play(var0, var1.arg, false)) {
                    plays = 0;
                }
                break;
            case COMMAND:
                String var3 = var1.arg.trim();
                Failsafes.expectMove(5000L);
                var0.getConnection().sendCommand(var3.startsWith("/") ? var3.substring(1) : var3);
            case WAIT:
        }
    }

    private static void mine(Minecraft var0, int var1) {
        ModConfig.Mining var2 = ModConfig.get().mining;
        int var3 = var2.mode;
        var2.mode = var1;

        try {
            Miner.start(var0);
        } finally {
            var2.mode = var3;
        }
    }

    private static void useRoute(Routes.Book var0, String var1) {
        String var2 = var0.name();
        restore = () -> var0.name(var2);
        var0.name(var1);
    }

    private static void putBack() {
        if (restore != null) {
            restore.run();
        }

        restore = null;
    }

    private static boolean active(MacroConfig.ScheduleItem var0) {
        return switch (type(var0)) {
            case MINING -> mode(var0).equals("Commissions") ? Commissions.running() : (mode(var0).startsWith("Route: ") ? Routes.running() : Miner.running());
            case FORAGE -> Forager.running();
            case FISHING -> AutoFishClient.controller() != null && AutoFishClient.controller().isEnabled();
            case ALTAR -> AltarMacroClient.macro().running();
            case CRAFT, AUTOFLIP, UNPARK, STASH -> AltarMacroClient.craft().running();
            case RECORDING -> Recorder.playing();
            case COMMAND, WAIT -> false;
        };
    }

    private static void end(Minecraft var0, MacroConfig.ScheduleItem var1) {
        if (active(var1)) {
            halt(var0, type(var1));
        }

        putBack();
    }

    private static void halt(Minecraft var0, Scheduler.Type var1) {
        String var2 = "Scheduler: moving on.";
        switch (var1) {
            case MINING:
                Commissions.stop(var0, null);
                Routes.stop(var0, null);
                Miner.stop(var0, null);
                break;
            case FORAGE:
                Forager.stop(var0, null);
                break;
            case FISHING:
                AutoFishClient.controller().stop(var0, "scheduler");
                break;
            case ALTAR:
                AltarMacroClient.macro().stop(var0, var2);
                break;
            case CRAFT:
            case AUTOFLIP:
            case UNPARK:
            case STASH:
                AltarMacroClient.craft().stop(var0, var2);
                break;
            case RECORDING:
                Recorder.stopPlayback(var0, false);
        }

        if (var0.player != null && InventoryHelper.containerScreen(var0) != null) {
            var0.player.closeContainer();
        }
    }

    private static enum Phase {
        BEGIN,
        RUN,
        PAUSE,
        BREAK,
        JOIN,
        SETTLE;
    }

    public static enum Type {
        MINING("Mining", "MINING", true),
        FORAGE("Foraging", "FORAGING", true),
        FISHING("Fishing", "FISHING", true),
        ALTAR("Altar macro", "ALTAR", false),
        CRAFT("Craft", "CRAFT", false),
        AUTOFLIP("Auto flip", "CRAFT", false),
        UNPARK("Unpark orders", "CRAFT", false),
        STASH("Empty stash", "CRAFT", false),
        RECORDING("Play recording", "RECORDER", false),
        COMMAND("Command", null, false),
        WAIT("Wait", null, true);

        public final String title;
        public final String module;
        public final boolean endless;

        private Type(String nullxx, String nullxxx, boolean nullxxxx) {
            this.title = nullxx;
            this.module = nullxxx;
            this.endless = nullxxxx;
        }
    }
}
