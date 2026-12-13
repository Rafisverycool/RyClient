package com.altarmacro.core.travel;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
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
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Routes {
    private static boolean running;
    private static Routes.Phase phase = Routes.Phase.STEP;
    private static int index;
    private static int ticks;
    private static int idleTicks;
    private static int loops;
    private static String status = "Off";
    public static final Routes.Book MINING = new Routes.Book("/h route", "/h add", "warp, walk, minable") {
        @Override
        public Map<String, ModConfig.Route> routes() {
            return Routes.cfg().routes;
        }

        @Override
        public String name() {
            return Routes.cfg().route;
        }

        @Override
        public void name(String var1) {
            Routes.cfg().route = var1;
        }

        @Override
        public boolean shown() {
            return Routes.cfg().showRoute;
        }

        @Override
        public void shown(boolean var1) {
            Routes.cfg().showRoute = var1;
        }

        @Override
        public boolean editable() {
            return Routes.cfg().routeEdit;
        }

        @Override
        public void halt(Minecraft var1) {
            Routes.stop(var1, null);
        }
    };
    public static final Routes.Book FORAGING = new Routes.Book("/h foraging route", "/h foraging add", "warp, walk") {
        @Override
        public Map<String, ModConfig.Route> routes() {
            return ModConfig.get().forage.routes;
        }

        @Override
        public String name() {
            return ModConfig.get().forage.route;
        }

        @Override
        public void name(String var1) {
            ModConfig.get().forage.route = var1;
        }

        @Override
        public boolean shown() {
            return ModConfig.get().forage.showRoute;
        }

        @Override
        public void shown(boolean var1) {
            ModConfig.get().forage.showRoute = var1;
        }

        @Override
        public boolean editable() {
            return ModConfig.get().forage.routeEdit;
        }

        @Override
        public void halt(Minecraft var1) {
            Forager.stop(var1, "Route changed.");
        }
    };
    public static final Routes.Book HUNTING = new Routes.Book("/h hunting route", "/h hunting add", "warp") {
        @Override
        public Map<String, ModConfig.Route> routes() {
            return ModConfig.get().hunt.routes;
        }

        @Override
        public String name() {
            return ModConfig.get().hunt.route;
        }

        @Override
        public void name(String var1) {
            ModConfig.get().hunt.route = var1;
        }

        @Override
        public boolean shown() {
            return ModConfig.get().hunt.showRoute;
        }

        @Override
        public void shown(boolean var1) {
            ModConfig.get().hunt.showRoute = var1;
        }

        @Override
        public boolean editable() {
            return ModConfig.get().hunt.routeEdit;
        }

        @Override
        public void halt(Minecraft var1) {
            Hunter.stop(var1, "Route changed.");
        }
    };
    private static final int WARP = 12616956;

    private Routes() {
    }

    public static boolean running() {
        return running;
    }

    public static String phaseName() {
        return phase.name();
    }

    public static String status() {
        return status;
    }

    public static int index() {
        return index;
    }

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static ModConfig.Route current() {
        return MINING.current();
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addCommand(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                    var0
                                )
                                .then(addStep(MINING, "warp")))
                            .then(addStep(MINING, "walk")))
                        .then(mineAdd("minable")))
                    .then(mineAdd("mine")))
                .then(Forager.addCommand("foraging")))
            .then(Forager.addCommand("forage"));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> addStep(Routes.Book var0, String var1) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)ClientCommands.literal(var1).executes(var2 -> {
            add(Minecraft.getInstance(), var0, var1, null);
            return 1;
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> mineAdd(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)ClientCommands.literal(var0).executes(var0x -> {
            add(Minecraft.getInstance(), MINING, "mine", null);
            return 1;
        })).then(ClientCommands.argument("blocks", StringArgumentType.greedyString()).suggests((var0x, var1) -> {
            String var2 = var1.getRemaining();
            String var3 = var2.contains(" ") ? var2.substring(var2.lastIndexOf(32) + 1) : var2;
            String var4 = var2.substring(0, var2.length() - var3.length());
            int var5 = 0;

            for (Block var7 : BuiltInRegistries.BLOCK) {
                String var8 = BuiltInRegistries.BLOCK.getKey(var7).getPath();
                if (var8.startsWith(var3.replace("minecraft:", "")) && var5++ < 40) {
                    var1.suggest(var4 + var8);
                }
            }

            return var1.buildFuture();
        }).executes(var0x -> {
            add(Minecraft.getInstance(), MINING, "mine", StringArgumentType.getString(var0x, "blocks"));
            return 1;
        }));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> routeCommand(String var0) {
        return routeCommand(var0, MINING, Routes::start, var0x -> stop(var0x, "Stopped."));
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> routeCommand(String var0, Routes.Book var1, Consumer<Minecraft> var2, Consumer<Minecraft> var3) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                            var0
                                                        )
                                                        .executes(var1xx -> {
                                                            list(Minecraft.getInstance(), var1);
                                                            return 1;
                                                        }))
                                                    .then(ClientCommands.literal("new").then(nameArg(var1).executes(var1xx -> {
                                                        create(Minecraft.getInstance(), var1, arg(var1xx));
                                                        return 1;
                                                    }))))
                                                .then(ClientCommands.literal("load").then(nameArg(var1).executes(var1xx -> {
                                                    load(Minecraft.getInstance(), var1, arg(var1xx));
                                                    return 1;
                                                }))))
                                            .then(ClientCommands.literal("delete").then(nameArg(var1).executes(var1xx -> {
                                                delete(Minecraft.getInstance(), var1, arg(var1xx));
                                                return 1;
                                            }))))
                                        .then(ClientCommands.literal("unload").executes(var1xx -> {
                                            unload(Minecraft.getInstance(), var1);
                                            return 1;
                                        })))
                                    .then(ClientCommands.literal("start").executes(var1x -> {
                                        var2.accept(Minecraft.getInstance());
                                        return 1;
                                    })))
                                .then(ClientCommands.literal("stop").executes(var1x -> {
                                    var3.accept(Minecraft.getInstance());
                                    return 1;
                                })))
                            .then(ClientCommands.literal("list").executes(var1xx -> {
                                list(Minecraft.getInstance(), var1);
                                return 1;
                            })))
                        .then(ClientCommands.literal("show").executes(var1xx -> {
                            var1.shown(true);
                            save();
                            return 1;
                        })))
                    .then(ClientCommands.literal("hide").executes(var1xx -> {
                        var1.shown(false);
                        save();
                        return 1;
                    })))
                .then(ClientCommands.literal("clear").executes(var1xx -> {
                    clear(Minecraft.getInstance(), var1);
                    return 1;
                })))
            .then(((LiteralArgumentBuilder)ClientCommands.literal("remove").executes(var1xx -> {
                remove(Minecraft.getInstance(), var1, "last");
                return 1;
            })).then(ClientCommands.argument("which", StringArgumentType.word()).executes(var1xx -> {
                remove(Minecraft.getInstance(), var1, StringArgumentType.getString(var1xx, "which"));
                return 1;
            })));
    }

    private static RequiredArgumentBuilder<FabricClientCommandSource, String> nameArg(Routes.Book var0) {
        return ClientCommands.argument("name", StringArgumentType.word()).suggests((var1, var2) -> {
            for (String var4 : var0.routes().keySet()) {
                if (var4.startsWith(var2.getRemaining())) {
                    var2.suggest(var4);
                }
            }

            return var2.buildFuture();
        });
    }

    private static String arg(CommandContext<FabricClientCommandSource> var0) {
        return StringArgumentType.getString(var0, "name");
    }

    private static void save() {
        ModConfig.get().save();
    }

    public static void create(Minecraft var0, Routes.Book var1, String var2) {
        var1.halt(var0);
        if (!var1.routes().containsKey(var2)) {
            var1.routes().put(var2, new ModConfig.Route());
        }

        var1.name(var2);
        var1.shown(true);
        save();
        AltarMacro.say(var0, ChatFormatting.GREEN, "Route \"" + var2 + "\" loaded. Add steps with " + var1.addCmd + " (" + var1.steps + ").");
    }

    public static void load(Minecraft var0, Routes.Book var1, String var2) {
        if (!var1.routes().containsKey(var2)) {
            AltarMacro.say(var0, ChatFormatting.RED, "No route called \"" + var2 + "\". " + var1.routeCmd + " list shows them.");
        } else {
            var1.halt(var0);
            var1.name(var2);
            var1.shown(true);
            save();
            AltarMacro.say(
                var0,
                ChatFormatting.GREEN,
                "Loaded \""
                    + var2
                    + "\" ("
                    + var1.current().steps.size()
                    + " steps). "
                    + (var1.editable() ? "Right-click a waypoint with an empty hand to change its place. " : "")
                    + var1.routeCmd
                    + " start runs it."
            );
        }
    }

    public static void unload(Minecraft var0, Routes.Book var1) {
        var1.halt(var0);
        var1.name("");
        save();
        AltarMacro.say(var0, ChatFormatting.GRAY, "Route unloaded.");
    }

    public static void delete(Minecraft var0, Routes.Book var1, String var2) {
        if (var1.routes().remove(var2) == null) {
            AltarMacro.say(var0, ChatFormatting.RED, "No route called \"" + var2 + "\".");
        } else {
            if (var2.equals(var1.name())) {
                var1.halt(var0);
                var1.name("");
            }

            save();
            AltarMacro.say(var0, ChatFormatting.GRAY, "Deleted route \"" + var2 + "\".");
        }
    }

    private static void list(Minecraft var0, Routes.Book var1) {
        if (var1.routes().isEmpty()) {
            AltarMacro.say(var0, ChatFormatting.GRAY, "No routes yet. " + var1.routeCmd + " new <name>, or just " + var1.addCmd + " walk.");
        } else {
            StringBuilder var2 = new StringBuilder("Routes: ");
            var1.routes()
                .forEach(
                    (var2xx, var3) -> var2.append(var2xx.equals(var1.name()) ? "[" + var2xx + "]" : var2xx)
                        .append(" (")
                        .append(var3.steps.size())
                        .append("), ")
                );
            AltarMacro.say(var0, ChatFormatting.AQUA, var2.substring(0, var2.length() - 2));
        }
    }

    private static void clear(Minecraft var0, Routes.Book var1) {
        ModConfig.Route var2 = var1.current();
        if (var2 != null) {
            var1.halt(var0);
            var2.steps.clear();
            save();
            AltarMacro.say(var0, ChatFormatting.GRAY, "Cleared \"" + var1.name() + "\".");
        }
    }

    private static void remove(Minecraft var0, Routes.Book var1, String var2) {
        ModConfig.Route var3 = var1.current();
        if (var3 != null && !var3.steps.isEmpty()) {
            var1.halt(var0);

            int var4;
            try {
                var4 = var2.equals("last") ? var3.steps.size() - 1 : Integer.parseInt(var2) - 1;
            } catch (NumberFormatException var6) {
                AltarMacro.say(var0, ChatFormatting.RED, var1.routeCmd + " remove [step number | last]");
                return;
            }

            if (var4 >= 0 && var4 < var3.steps.size()) {
                ModConfig.RouteStep var5 = var3.steps.remove(var4);
                save();
                AltarMacro.say(var0, ChatFormatting.GRAY, "Removed step " + (var4 + 1) + " (" + var5.type + ").");
            }
        }
    }

    private static void add(Minecraft var0, Routes.Book var1, String var2, String var3) {
        LocalPlayer var4 = var0.player;
        if (var4 != null && var0.level != null) {
            if (var1.current() == null) {
                String var5 = "route";

                for (int var6 = 2; var1.routes().containsKey(var5); var6++) {
                    var5 = "route" + var6;
                }

                create(var0, var1, var5);
            }

            BlockPos var11;
            if (var2.equals("warp")) {
                BlockHitResult var12 = lookedAt(var0, var4, 61.0);
                if (var12 == null) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Look at the block to etherwarp onto (within 61 blocks).");
                    return;
                }

                var11 = var12.getBlockPos();
            } else {
                var11 = var4.blockPosition().below();
            }

            ModConfig.RouteStep var13 = new ModConfig.RouteStep(var2, var11.getX(), var11.getY(), var11.getZ());
            if (var2.equals("mine")) {
                if (var3 != null && !var3.isBlank()) {
                    for (String var10 : var3.trim().split("[\\s,]+")) {
                        var13.blocks.add(var10.contains(":") ? var10 : "minecraft:" + var10);
                    }
                } else {
                    BlockHitResult var7 = lookedAt(var0, var4, 6.0);
                    if (var7 == null) {
                        AltarMacro.say(var0, ChatFormatting.RED, "Look at a block to mine here, or name them: /h add minable stone cobblestone");
                        return;
                    }

                    var13.blocks.add(BuiltInRegistries.BLOCK.getKey(var0.level.getBlockState(var7.getBlockPos()).getBlock()).toString());
                }

                List var15 = Miner.blocks(var13.blocks);
                if (var15.size() != var13.blocks.size()) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Unknown block in: " + String.join(", ", var13.blocks));
                    return;
                }
            }

            var1.current().steps.add(var13);
            save();
            AltarMacro.say(
                var0,
                ChatFormatting.GREEN,
                "Step "
                    + var1.current().steps.size()
                    + ": "
                    + var2
                    + " at "
                    + var11.toShortString()
                    + (var2.equals("mine") ? " (" + String.join(", ", var13.blocks.stream().map(var0x -> var0x.replace("minecraft:", "")).toList()) + ")" : "")
                    + "."
            );
        }
    }

    public static BlockHitResult lookedAt(Minecraft var0, LocalPlayer var1, double var2) {
        Vec3 var4 = var1.getEyePosition();
        Vec3 var5 = var4.add(var1.getViewVector(1.0F).scale(var2));
        BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
        return var6.getType() == Type.BLOCK ? var6 : null;
    }

    public static void toggle(Minecraft var0) {
        if (running) {
            stop(var0, "Stopped.");
        } else {
            start(var0);
        }
    }

    public static void start(Minecraft var0) {
        if (!running && var0.player != null) {
            ModConfig.Route var1 = current();
            if (var1 != null && !var1.steps.isEmpty()) {
                if (Commissions.running()) {
                    Commissions.stop(var0, null);
                }

                Forager.stop(var0, null);
                if (Miner.running()) {
                    Miner.stop(var0, null);
                }

                if (GoTo.running()) {
                    GoTo.stop(var0, null);
                }

                NpcFinder.stop(var0, null);
                if (LookAt.running()) {
                    LookAt.stop(var0, null);
                }

                running = true;
                loops = 0;
                index = 0;
                double var2 = Double.MAX_VALUE;

                for (int var4 = 0; var4 < var1.steps.size(); var4++) {
                    ModConfig.RouteStep var5 = var1.steps.get(var4);
                    double var6 = var0.player.position().distanceTo(Vec3.atCenterOf(new BlockPos(var5.x, var5.y, var5.z)));
                    if (var6 < var2) {
                        var2 = var6;
                        index = var4;
                    }
                }

                phase = Routes.Phase.STEP;
                AltarMacro.say(
                    var0,
                    ChatFormatting.AQUA,
                    "Running route \""
                        + cfg().route
                        + "\" from step "
                        + (index + 1)
                        + ". "
                        + (cfg().toggleKey >= 0 ? "Press " + Ui.keyName(cfg().toggleKey) : "/h route stop")
                        + " to stop."
                );
            } else {
                AltarMacro.say(var0, ChatFormatting.RED, "Load a route with steps first (/h route load <name>, /h add ...).");
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            Miner.stop(var0, null);
            Routes.Travel.end(var0);
            Walker.stop();
            Rotator.settle();
            status = "Off";
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Route: " + var1 + " (" + loops + " loops)");
            }
        }
    }

    private static void set(Routes.Phase var0) {
        if (var0 != phase) {
            Log.log("routes", "phase %s -> %s", phase, var0);
        }

        phase = var0;
        ticks = 0;
    }

    private static void next(Minecraft var0) {
        Miner.stop(var0, null);
        Routes.Travel.end(var0);
        ModConfig.Route var1 = current();
        index++;
        if (var1 == null || index >= var1.steps.size()) {
            index = 0;
            loops++;
        }

        set(Routes.Phase.STEP);
    }

    public static void tick(Minecraft var0) {
        if (running) {
            LocalPlayer var1 = var0.player;
            ModConfig.Route var2 = current();
            if (var1 != null && var0.level != null && var2 != null && !var2.steps.isEmpty()) {
                if (var0.gui.screen() != null) {
                    Walker.halt();
                } else {
                    index = Math.min(index, var2.steps.size() - 1);
                    ModConfig.RouteStep var3 = var2.steps.get(index);
                    BlockPos var4 = new BlockPos(var3.x, var3.y, var3.z);
                    ticks++;
                    switch (phase) {
                        case STEP:
                            Routes.Travel.begin();
                            set(var3.type.equals("mine") ? Routes.Phase.MINE : Routes.Phase.TRAVEL);
                            break;
                        case TRAVEL:
                            Routes.Travel.Result var7 = Routes.Travel.go(var0, var1, var3, index + 1);
                            status = Routes.Travel.status;
                            if (var7 == Routes.Travel.Result.DONE) {
                                next(var0);
                            } else if (var7 == Routes.Travel.Result.FAILED) {
                                stop(var0, Routes.Travel.status);
                            }
                            break;
                        case MINE:
                            if (var1.position().distanceTo(Vec3.atBottomCenterOf(var4.above())) > 1.5) {
                                status = "Step " + (index + 1) + ": walking to the mining spot";
                                Walker.Status var6 = Walker.walkTo(var0, var1, Vec3.atBottomCenterOf(var4.above()), 0.7, null);
                                if (var6 == Walker.Status.FAILED) {
                                    stop(var0, "Couldn't walk to step " + (index + 1) + ".");
                                }

                                ticks = 0;
                                return;
                            }

                            if (!Miner.running()) {
                                Walker.halt();
                                List var5 = Miner.blocks(var3.blocks);
                                if (var5.isEmpty()) {
                                    next(var0);
                                    return;
                                }

                                Miner.drive(var0, Miner.Mode.CUSTOM, var5, var0x -> true, var4, 6.0, true, true);
                                idleTicks = 0;
                            }

                            status = "Step " + (index + 1) + ": " + Miner.status();
                            idleTicks = Miner.idle() ? idleTicks + 1 : 0;
                            if (idleTicks > 12 && ticks > 10) {
                                next(var0);
                            }
                    }
                }
            } else if (var1 != null) {
                stop(var0, "The route is gone.");
            } else {
                running = false;
            }
        }
    }

    private static int aotv(LocalPlayer var0) {
        for (int var1 = 0; var1 < 9; var1++) {
            String var2 = InventoryHelper.name(var0.getInventory().getItem(var1));
            if (var2.contains("Aspect of the Void")) {
                return var1;
            }
        }

        return -1;
    }

    private static Vec3 face(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        Vec3 var3 = Vec3.atCenterOf(var2);

        for (Direction var6 : new ArrayList<>(List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN))) {
            Vec3 var7 = var3.add(Vec3.atLowerCornerOf(var6.getUnitVec3i()).scale(0.5));
            if (seen(var0, var1, var2, var7)) {
                return var7;
            }
        }

        return null;
    }

    private static boolean seen(Minecraft var0, LocalPlayer var1, BlockPos var2, Vec3 var3) {
        Vec3 var4 = var1.getEyePosition();
        if (var3.distanceTo(var4) > 61.0) {
            return false;
        } else {
            Vec3 var5 = var3.add(var3.subtract(var4).normalize().scale(0.05));
            BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
            return var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2);
        }
    }

    private static boolean onTop(LocalPlayer var0, BlockPos var1) {
        return var0.blockPosition().equals(var1.above()) || var0.position().distanceTo(Vec3.atBottomCenterOf(var1.above())) < 0.9;
    }

    public static void draw() {
        draw(MINING, running ? index : -1);
        if (AltarMacroClient.config().moduleOn("FORAGING")) {
            draw(FORAGING, Forager.routeIndex());
        }

        if (AltarMacroClient.config().moduleOn("HUNTING") && ModConfig.get().hunt.useRoute) {
            draw(HUNTING, -1);
        }
    }

    public static String typeName(String var0) {
        return switch (var0) {
            case "warp" -> "Warp";
            case "mine" -> "Mine";
            default -> "Walk";
        };
    }

    private static void draw(Routes.Book var0, int var1) {
        ModConfig.Mining var2 = cfg();
        ModConfig.Route var3 = var0.current();
        if (var0.shown() && var3 != null && !var3.steps.isEmpty()) {
            int var4 = Math.round(var2.waypointOpacity * 2.55F) << 24;
            int var5 = Math.round(var2.waypointBorder * 2.55F) << 24;
            int var6 = var5 | var2.waypointColor & 16777215;
            Vec3 var7 = null;

            for (int var8 = 0; var8 < var3.steps.size(); var8++) {
                ModConfig.RouteStep var9 = var3.steps.get(var8);
                BlockPos var10 = new BlockPos(var9.x, var9.y, var9.z);
                boolean var11 = var8 == var1 || var9 == WaypointScreen.open();
                boolean var12 = var9.type.equals("warp");
                int var13 = var12 ? 12616956 : var2.waypointColor & 16777215;
                Gizmos.cuboid(var10, 0.01F, GizmoStyle.strokeAndFill(var11 ? -1 : var5 | var13, var11 ? 2.5F : (var12 ? 2.0F : 1.2F), var4 | var13))
                    .setAlwaysOnTop();
                Gizmos.billboardText(
                        var8 + 1 + " " + typeName(var9.type),
                        Vec3.atCenterOf(var10).add(0.0, 1.0, 0.0),
                        Style.forColorAndCentered(0xFF000000 | var13).withScale(0.5F)
                    )
                    .setAlwaysOnTop();
                Vec3 var14 = Vec3.atCenterOf(var10).add(0.0, 0.52, 0.0);
                if (var7 != null) {
                    Gizmos.line(var7, var14, var12 ? var5 | 12616956 : var6, 1.5F);
                }

                var7 = var14;
            }

            if (var3.steps.size() > 2) {
                ModConfig.RouteStep var15 = var3.steps.get(0);
                Gizmos.line(var7, Vec3.atCenterOf(new BlockPos(var15.x, var15.y, var15.z)).add(0.0, 0.52, 0.0), var6 & 16777215 | 1073741824, 1.0F);
            }
        }
    }

    public static boolean rightClick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var1 != null && var0.level != null && var0.gui.screen() == null && var1.getMainHandItem().isEmpty()) {
            if (!running
                && !Forager.running()
                && !Hunter.running()
                && !Catcher.running()
                && !Fighter.running()
                && !WarpTo.running()
                && !Scheduler.running()
                && !HandsOff.macroRunning()
                && !Miner.running()
                && !Commissions.running()
                && !NpcFinder.running()) {
                if (var0.hitResult != null && var0.hitResult.getType() == Type.ENTITY) {
                    return false;
                } else {
                    Vec3 var2 = var1.getEyePosition();
                    Vec3 var3 = var2.add(var1.getViewVector(1.0F).scale(61.0));
                    BlockHitResult var4 = lookedAt(var0, var1, 61.0);
                    double var5 = var4 == null ? 61.0 : var4.getLocation().distanceTo(var2);
                    Routes.Book var7 = null;
                    int var8 = -1;
                    double var9 = Double.MAX_VALUE;

                    for (Routes.Book var14 : new Routes.Book[]{MINING, FORAGING, HUNTING}) {
                        if (var14.current() != null
                            && var14.shown()
                            && var14.editable()
                            && (var14 != FORAGING || AltarMacroClient.config().moduleOn("FORAGING"))
                            && (var14 != HUNTING || AltarMacroClient.config().moduleOn("HUNTING") && ModConfig.get().hunt.useRoute)) {
                            double[] var15 = new double[]{0.0};
                            int var16 = under(var14.current().steps, var2, var3, var5 + 1.0, var15);
                            if (var16 >= 0 && var15[0] < var9) {
                                var9 = var15[0];
                                var8 = var16;
                                var7 = var14;
                            }
                        }
                    }

                    if (var7 == null) {
                        return false;
                    } else {
                        var0.gui.setScreen(new WaypointScreen(var7, var7.current().steps.get(var8)));
                        return true;
                    }
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    static int under(List<ModConfig.RouteStep> var0, Vec3 var1, Vec3 var2, double var3, double[] var5) {
        int var6 = -1;
        double var7 = var3;

        for (int var9 = 0; var9 < var0.size(); var9++) {
            ModConfig.RouteStep var10 = var0.get(var9);
            AABB var11 = new AABB(new BlockPos(var10.x, var10.y, var10.z));
            var11 = var11.inflate(0.05 + Math.sqrt(var11.distanceToSqr(var1)) * 0.01);
            Optional var12 = var11.clip(var1, var2);
            double var13 = var11.contains(var1) ? 0.0 : (var12.isEmpty() ? Double.MAX_VALUE : ((Vec3)var12.get()).distanceTo(var1));
            if (var13 < var7) {
                var7 = var13;
                var6 = var9;
            }
        }

        var5[0] = var7;
        return var6;
    }

    static String lower(String var0) {
        return var0.toLowerCase(Locale.ROOT);
    }

    public abstract static class Book {
        final String routeCmd;
        final String addCmd;
        final String steps;

        Book(String var1, String var2, String var3) {
            this.routeCmd = var1;
            this.addCmd = var2;
            this.steps = var3;
        }

        public abstract Map<String, ModConfig.Route> routes();

        public abstract String name();

        public abstract void name(String var1);

        public abstract boolean shown();

        abstract void shown(boolean var1);

        public abstract boolean editable();

        public abstract void halt(Minecraft var1);

        public ModConfig.Route current() {
            return this.routes().get(this.name());
        }
    }

    private static enum Phase {
        STEP,
        TRAVEL,
        MINE;
    }

    public static final class Travel {
        static int ticks;
        static int tries;
        public static String status = "";
        private static List<BlockPos> hops;
        private static Map<BlockPos, float[]> hopAims = Map.of();
        private static EtherPlan.Search search;
        private static BlockPos aimedAt;
        private static float[] aimed;
        private static Vec3 aimedFrom;
        private static EtherPlan.NextAim nextAim;
        private static Routes.Travel.Flight inFlight;
        private static boolean warped;
        private static boolean sneaking;
        private static int crouchT;
        private static int onT;
        private static final double RANGE = 61.0;
        private static final int LANDING_TIMEOUT = 40;

        private Travel() {
        }

        public static boolean canPauseForHarvest() {
            return !warped && inFlight == null && ticks >= 0;
        }

        public static void drawHuntingPlan(Vec3 feet) {
            Hunter.drawWarpPlan(feet, hops, aimedAt);
        }

        private static void dropSearch() {
            if (search != null) {
                search.cancel();
            }

            search = null;
        }

        private static void clearAim() {
            aimed = null;
            aimedAt = null;
            aimedFrom = null;
            onT = 0;
        }

        public static void begin() {
            dropSearch();
            clearAim();
            hops = null;
            hopAims = Map.of();
            nextAim = null;
            inFlight = null;
            warped = false;
            tries = 0;
            ticks = 0;
        }

        public static void end(Minecraft client) {
            dropSearch();
            inFlight = null;
            nextAim = null;
            Walker.halt();
            sneak(client, false);
        }

        public static Routes.Travel.Result go(Minecraft client, LocalPlayer player, ModConfig.RouteStep step, int index) {
            return go(client, player, step, index, false);
        }

        public static Routes.Travel.Result go(Minecraft client, LocalPlayer player, ModConfig.RouteStep step, int index, boolean hunting) {
            BlockPos target = new BlockPos(step.x, step.y, step.z);
            ticks++;
            if (!step.type.equals("warp")) {
                status = "Step " + index + ": walking to " + target.toShortString();
                Walker.Status walking = Walker.walkTo(client, player, Vec3.atBottomCenterOf(target.above()), 0.7, null);
                if (walking == Walker.Status.ARRIVED) {
                    return Routes.Travel.Result.DONE;
                } else {
                    return walking != Walker.Status.FAILED && ticks <= 2400
                        ? Routes.Travel.Result.GOING
                        : fail("Couldn't walk to step " + index + " (" + target.toShortString() + ").");
                }
            } else if (LobbySwap.active()) {
                status = LobbySwap.status();
                sneak(client, false);
                begin();
                return Routes.Travel.Result.GOING;
            } else {
                if (inFlight != null) {
                    Routes.Travel.Result waiting = waitForLanding(client, player, target, index, hunting);
                    if (waiting != null) {
                        return waiting;
                    }
                }

                Vec3 feet = player.position();
                boolean onStep = hunting
                    ? Hunter.Ether.onWarpLanding(feet, target)
                    : Routes.onTop(player, target) || warped && feet.distanceTo(Vec3.atBottomCenterOf(target.above())) < 3.0;
                if (onStep) {
                    if (warped && !hunting) {
                        sneak(client, false);
                        return ticks > 3 ? Routes.Travel.Result.DONE : Routes.Travel.Result.GOING;
                    } else {
                        return Routes.Travel.Result.DONE;
                    }
                } else {
                    warped = false;
                    return aim(client, player, target, index, hunting);
                }
            }
        }

        private static Routes.Travel.Result waitForLanding(Minecraft client, LocalPlayer player, BlockPos target, int index, boolean hunting) {
            Vec3 feet = player.position();
            Routes.Travel.Flight flight = inFlight;
            boolean toStep = flight.hop().equals(target);
            boolean landed = hunting
                ? Hunter.Ether.onWarpLanding(feet, flight.hop())
                : Routes.onTop(player, flight.hop())
                    || toStep && feet.distanceTo(flight.from()) > 3.0 && feet.distanceTo(Vec3.atBottomCenterOf(target.above())) < 3.0;
            if (landed) {
                Log.log("route", "landed %s after %d ticks", Log.p(feet), ticks);
                if (hunting) {
                    Hunter.rememberWarp(client, flight.from(), flight.hop(), 61.0, true);
                }

                inFlight = null;
                warped = toStep;
                ticks = 0;
                clearAim();
                return null;
            } else if (feet.distanceTo(flight.from()) > 3.0 && player.onGround()) {
                Log.log("route", "landed %s, not on hop %s: replanning", Log.p(feet), Log.p(flight.hop()));
                if (hunting) {
                    Hunter.rememberWarp(client, flight.from(), flight.hop(), 61.0, false);
                }

                lost();
                return null;
            } else if (System.currentTimeMillis() - Hunter.noManaAt() >= 2000L) {
                if (ticks > 40) {
                    Log.log("route", "warp to %s did nothing", Log.p(flight.hop()));
                    if (hunting) {
                        Hunter.rememberWarp(client, flight.from(), flight.hop(), 61.0, false);
                    } else {
                        EtherPlan.dead(flight.hop());
                    }

                    lost();
                    return ++tries >= 3
                        ? fail(
                            "Etherwarp to step "
                                + index
                                + " ("
                                + target.toShortString()
                                + ") didn't work 3 times. Can you see that block from the step before?"
                        )
                        : Routes.Travel.Result.GOING;
                } else {
                    return Routes.Travel.Result.GOING;
                }
            } else {
                lost();
                return !Hunter.running() && LobbySwap.enabled() && LobbySwap.begin(client)
                    ? Routes.Travel.Result.GOING
                    : fail("Out of mana for the etherwarp to step " + index + ".");
            }
        }

        private static void lost() {
            inFlight = null;
            nextAim = null;
            hops = null;
            ticks = 0;
            clearAim();
        }

        private static Routes.Travel.Result fail(String message) {
            status = message;
            return Routes.Travel.Result.FAILED;
        }

        private static Routes.Travel.Result aim(Minecraft client, LocalPlayer player, BlockPos target, int index, boolean hunting) {
            status = "Step " + index + ": etherwarp to " + target.toShortString();
            int slot = Routes.aotv(player);
            if (slot < 0) {
                return fail("No Aspect of the Void in your hotbar for etherwarp.");
            } else {
                boolean changedSlot = player.getInventory().getSelectedSlot() != slot;
                if (changedSlot) {
                    PlayerActions.selectSlot(player, slot);
                }

                Walker.halt();
                sneak(client, true);
                double eyeHeight = hunting ? EtherPlan.crouchedEyeHeight(player) : EtherPlan.eyeHeight(client);
                boolean crouched = hunting ? EtherPlan.hasCrouchedPose(player) : player.isShiftKeyDown();
                Vec3 eye = hunting && crouched ? player.getEyePosition() : player.position().add(0.0, eyeHeight, 0.0);
                if (hunting && search != null && !search.startsNear(player.position(), eyeHeight)) {
                    dropSearch();
                }

                if (hunting
                    && aimed != null
                    && (aimedFrom == null || aimedFrom.distanceToSqr(eye) > 4.0E-4 || !EtherPlan.clearUseRay(player, eye, aimed[0], aimed[1]))) {
                    clearAim();
                }

                BlockPos next = hops != null && !hops.isEmpty() ? hops.get(0) : target;
                if (aimed == null || !next.equals(aimedAt)) {
                    aimedAt = next;
                    aimedFrom = eye;
                    boolean reuse = nextAim != null
                        && nextAim.block().equals(next)
                        && (
                            hunting
                                ? nextAim.valid(client.level, player, eye, next, 61.0)
                                : next.equals(EtherPlan.cast(client.level, player, eye, nextAim.angles()[0], nextAim.angles()[1], 61.0))
                        );
                    if (reuse) {
                        aimed = nextAim.angles();
                    } else if (!hunting) {
                        aimed = EtherPlan.aim(client.level, player, eye, next, 61.0);
                    } else if (search == null
                        && EtherwarpPrediction.canLand(client.level, next)
                        && !Hunter.warpTips(client, player.position(), target, 61.0).blocked().contains(next)) {
                        aimed = EtherPlan.quickAim(client.level, player, eye, next, 61.0);
                    } else {
                        aimed = null;
                    }

                    nextAim = null;
                    if (aimed == null && next.equals(target)) {
                        if (search == null) {
                            search = new EtherPlan.Search(client.level, player, player.position(), target, 61.0, eyeHeight);
                            if (hunting) {
                                search.withEtherwarpPrediction();
                                search.landingTips = Hunter.warpTips(client, player.position(), target, 61.0);
                            }
                        }

                        aimedAt = null;
                        status = "Step " + index + ": planning warps to " + target.toShortString();
                        if (!search.poll()) {
                            return Routes.Travel.Result.GOING;
                        }

                        hops = search.result();
                        hopAims = search.aims();
                        search = null;
                        if (hops == null || hops.size() < (hunting ? 1 : 2)) {
                            hops = null;
                            return fail("Can't see the block for step " + index + " (" + target.toShortString() + ") from here, and found no warps there.");
                        }

                        if (!hunting) {
                            return Routes.Travel.Result.GOING;
                        }

                        next = hops.get(0);
                        aimedAt = next;
                        aimed = EtherwarpPrediction.canLand(client.level, next) ? EtherPlan.quickAim(client.level, player, eye, next, 61.0) : null;
                    }

                    if (aimed == null) {
                        if (hunting) {
                            Hunter.rememberWarp(client, player.position(), next, 61.0, false);
                        }

                        hops = null;
                        aimedAt = null;
                        return ticks > 40 ? fail("Lost sight of the way to step " + index + ".") : Routes.Travel.Result.GOING;
                    }
                }

                Hunter.lookNow(player, aimed[0], aimed[1]);
                float yaw = SilentAim.yaw(player);
                float pitch = SilentAim.pitch(player);
                boolean onTarget = hunting
                    ? next.equals(EtherPlan.predict(client.level, eye, yaw, pitch, 61.0)) && EtherPlan.clearUseRay(player, eye, yaw, pitch)
                    : next.equals(EtherPlan.cast(client.level, player, eye, yaw, pitch, 61.0));
                crouchT = crouched ? crouchT + 1 : 0;
                onT = onTarget ? onT + 1 : 0;
                if (hunting && crouched && !onTarget && !Rotator.busy() && ticks > 8) {
                    Hunter.rememberWarp(client, player.position(), next, 61.0, false);
                    hops = null;
                    ticks = 0;
                    clearAim();
                    return ++tries >= 3 ? fail("No clear etherwarp line to step " + index + ".") : Routes.Travel.Result.GOING;
                } else {
                    boolean ready = hunting
                        ? !changedSlot && crouchT >= 1 && onT >= 1 && Hunter.takeActionTick()
                        : crouchT >= Hunter.Ether.sneakWait() && onT >= (!Rotator.blatant() && Rotator.busy() ? 2 : 1);
                    if (ready) {
                        click(client, player, target, next, eyeHeight, hunting);
                    }

                    return Routes.Travel.Result.GOING;
                }
            }
        }

        private static void click(Minecraft client, LocalPlayer player, BlockPos target, BlockPos hop, double eyeHeight, boolean hunting) {
            Log.log("route", "CLICK to %s from %s", Log.p(hop), Log.p(player.position()));
            SilentAim.useItem(client, player);
            inFlight = new Routes.Travel.Flight(hop, player.position());
            ticks = 0;
            if (hops != null && !hops.isEmpty() && hops.get(0).equals(hop)) {
                hops.remove(0);
            }

            clearAim();
            nextAim = null;
            if (!hop.equals(target)) {
                BlockPos following = hops != null && !hops.isEmpty() ? hops.get(0) : target;
                if (!hunting
                    || EtherwarpPrediction.canLand(client.level, following)
                        && !Hunter.warpTips(client, Vec3.atBottomCenterOf(hop.above()), target, 61.0).blocked().contains(following)) {
                    nextAim = EtherPlan.NextAim.from(client.level, EtherPlan.eyeOn(hop, eyeHeight), following, 61.0, hopAims.get(following), hunting);
                }
            }
        }

        private static void sneak(Minecraft client, boolean down) {
            if (down || sneaking) {
                if (down || !Hunter.keepCrouched(client)) {
                    PlayerActions.sneak(client, down);
                }

                sneaking = down || Hunter.keepCrouched(client);
            }
        }

        private record Flight(BlockPos hop, Vec3 from) {
        }

        public static enum Result {
            GOING,
            DONE,
            FAILED;
        }
    }
}
