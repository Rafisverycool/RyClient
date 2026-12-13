package com.ryclient.pathfinding;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.combat.Fighter;
import com.ryclient.core.HandsOff;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.Ui;
import com.ryclient.gui.skills.WaypointScreen;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntRender;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.hunting.Hunter;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MinerTargets;
import com.ryclient.npc.NpcFinder;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.ryclient.scheduler.Scheduler;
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
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/** Running a route: walking, AOTV and warps step by step. */
public final class Routes {
    static boolean running;
    static Routes.Phase phase = Routes.Phase.STEP;
    static int index;
    static int ticks;
    static int idleTicks;
    static int loops;
    static String status = "Off";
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
    static final int WARP = 12616956;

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

    static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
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
            ModConfig.Route var1 = RouteLoader.current();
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

    static void set(Routes.Phase var0) {
        if (var0 != phase) {
            Log.log("routes", "phase %s -> %s", phase, var0);
        }

        phase = var0;
        ticks = 0;
    }

    static void next(Minecraft var0) {
        Miner.stop(var0, null);
        Routes.Travel.end(var0);
        ModConfig.Route var1 = RouteLoader.current();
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
            ModConfig.Route var2 = RouteLoader.current();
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
                                List var5 = MinerTargets.blocks(var3.blocks);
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

    static int aotv(LocalPlayer var0) {
        for (int var1 = 0; var1 < 9; var1++) {
            String var2 = InventoryHelper.name(var0.getInventory().getItem(var1));
            if (var2.contains("Aspect of the Void")) {
                return var1;
            }
        }

        return -1;
    }

    static Vec3 face(Minecraft var0, LocalPlayer var1, BlockPos var2) {
        Vec3 var3 = Vec3.atCenterOf(var2);

        for (Direction var6 : new ArrayList<>(List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN))) {
            Vec3 var7 = var3.add(Vec3.atLowerCornerOf(var6.getUnitVec3i()).scale(0.5));
            if (seen(var0, var1, var2, var7)) {
                return var7;
            }
        }

        return null;
    }

    static boolean seen(Minecraft var0, LocalPlayer var1, BlockPos var2, Vec3 var3) {
        Vec3 var4 = var1.getEyePosition();
        if (var3.distanceTo(var4) > 61.0) {
            return false;
        } else {
            Vec3 var5 = var3.add(var3.subtract(var4).normalize().scale(0.05));
            BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
            return var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2);
        }
    }

    static boolean onTop(LocalPlayer var0, BlockPos var1) {
        return var0.blockPosition().equals(var1.above()) || var0.position().distanceTo(Vec3.atBottomCenterOf(var1.above())) < 0.9;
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
                    BlockHitResult var4 = RouteLoader.lookedAt(var0, var1, 61.0);
                    double var5 = var4 == null ? 61.0 : var4.getLocation().distanceTo(var2);
                    Routes.Book var7 = null;
                    int var8 = -1;
                    double var9 = Double.MAX_VALUE;

                    for (Routes.Book var14 : new Routes.Book[]{MINING, FORAGING, HUNTING}) {
                        if (var14.current() != null
                            && var14.shown()
                            && var14.editable()
                            && (var14 != FORAGING || RyClient.config().moduleOn("FORAGING"))
                            && (var14 != HUNTING || RyClient.config().moduleOn("HUNTING") && ModConfig.get().hunt.useRoute)) {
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

    static enum Phase {
        STEP,
        TRAVEL,
        MINE;
    }

    public static final class Travel {
        static int ticks;
        static int tries;
        public static String status = "";
        static List<BlockPos> hops;
        static Map<BlockPos, float[]> hopAims = Map.of();
        static EtherPlan.Search search;
        static BlockPos aimedAt;
        static float[] aimed;
        static Vec3 aimedFrom;
        static EtherPlan.NextAim nextAim;
        static Routes.Travel.Flight inFlight;
        static boolean warped;
        static boolean sneaking;
        static int crouchT;
        static int onT;
        static final double RANGE = 61.0;
        static final int LANDING_TIMEOUT = 40;

        private Travel() {
        }

        public static boolean canPauseForHarvest() {
            return !warped && inFlight == null && ticks >= 0;
        }

        public static void drawHuntingPlan(Vec3 feet) {
            HuntRender.drawWarpPlan(feet, hops, aimedAt);
        }

        static void dropSearch() {
            if (search != null) {
                search.cancel();
            }

            search = null;
        }

        static void clearAim() {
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
                    ? HuntEther.onWarpLanding(feet, target)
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

        static Routes.Travel.Result waitForLanding(Minecraft client, LocalPlayer player, BlockPos target, int index, boolean hunting) {
            Vec3 feet = player.position();
            Routes.Travel.Flight flight = inFlight;
            boolean toStep = flight.hop().equals(target);
            boolean landed = hunting
                ? HuntEther.onWarpLanding(feet, flight.hop())
                : Routes.onTop(player, flight.hop())
                    || toStep && feet.distanceTo(flight.from()) > 3.0 && feet.distanceTo(Vec3.atBottomCenterOf(target.above())) < 3.0;
            if (landed) {
                Log.log("route", "landed %s after %d ticks", Log.p(feet), ticks);
                if (hunting) {
                    HuntWarps.rememberWarp(client, flight.from(), flight.hop(), 61.0, true);
                }

                inFlight = null;
                warped = toStep;
                ticks = 0;
                clearAim();
                return null;
            } else if (feet.distanceTo(flight.from()) > 3.0 && player.onGround()) {
                Log.log("route", "landed %s, not on hop %s: replanning", Log.p(feet), Log.p(flight.hop()));
                if (hunting) {
                    HuntWarps.rememberWarp(client, flight.from(), flight.hop(), 61.0, false);
                }

                lost();
                return null;
            } else if (System.currentTimeMillis() - Hunter.noManaAt() >= 2000L) {
                if (ticks > 40) {
                    Log.log("route", "warp to %s did nothing", Log.p(flight.hop()));
                    if (hunting) {
                        HuntWarps.rememberWarp(client, flight.from(), flight.hop(), 61.0, false);
                    } else {
                        EtherRay.dead(flight.hop());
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

        static void lost() {
            inFlight = null;
            nextAim = null;
            hops = null;
            ticks = 0;
            clearAim();
        }

        static Routes.Travel.Result fail(String message) {
            status = message;
            return Routes.Travel.Result.FAILED;
        }

        static Routes.Travel.Result aim(Minecraft client, LocalPlayer player, BlockPos target, int index, boolean hunting) {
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
                double eyeHeight = hunting ? EtherRay.crouchedEyeHeight(player) : EtherRay.eyeHeight(client);
                boolean crouched = hunting ? EtherRay.hasCrouchedPose(player) : player.isShiftKeyDown();
                Vec3 eye = hunting && crouched ? player.getEyePosition() : player.position().add(0.0, eyeHeight, 0.0);
                if (hunting && search != null && !search.startsNear(player.position(), eyeHeight)) {
                    dropSearch();
                }

                if (hunting
                    && aimed != null
                    && (aimedFrom == null || aimedFrom.distanceToSqr(eye) > 4.0E-4 || !EtherRay.clearUseRay(player, eye, aimed[0], aimed[1]))) {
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
                                : next.equals(EtherRay.cast(client.level, player, eye, nextAim.angles()[0], nextAim.angles()[1], 61.0))
                        );
                    if (reuse) {
                        aimed = nextAim.angles();
                    } else if (!hunting) {
                        aimed = EtherAim.aim(client.level, player, eye, next, 61.0);
                    } else if (search == null
                        && EtherwarpPrediction.canLand(client.level, next)
                        && !HuntWarps.warpTips(client, player.position(), target, 61.0).blocked().contains(next)) {
                        aimed = EtherAim.quickAim(client.level, player, eye, next, 61.0);
                    } else {
                        aimed = null;
                    }

                    nextAim = null;
                    if (aimed == null && next.equals(target)) {
                        if (search == null) {
                            search = new EtherPlan.Search(client.level, player, player.position(), target, 61.0, eyeHeight);
                            if (hunting) {
                                search.withEtherwarpPrediction();
                                search.landingTips = HuntWarps.warpTips(client, player.position(), target, 61.0);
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
                        aimed = EtherwarpPrediction.canLand(client.level, next) ? EtherAim.quickAim(client.level, player, eye, next, 61.0) : null;
                    }

                    if (aimed == null) {
                        if (hunting) {
                            HuntWarps.rememberWarp(client, player.position(), next, 61.0, false);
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
                    ? next.equals(EtherRay.predict(client.level, eye, yaw, pitch, 61.0)) && EtherRay.clearUseRay(player, eye, yaw, pitch)
                    : next.equals(EtherRay.cast(client.level, player, eye, yaw, pitch, 61.0));
                crouchT = crouched ? crouchT + 1 : 0;
                onT = onTarget ? onT + 1 : 0;
                if (hunting && crouched && !onTarget && !Rotator.busy() && ticks > 8) {
                    HuntWarps.rememberWarp(client, player.position(), next, 61.0, false);
                    hops = null;
                    ticks = 0;
                    clearAim();
                    return ++tries >= 3 ? fail("No clear etherwarp line to step " + index + ".") : Routes.Travel.Result.GOING;
                } else {
                    boolean ready = hunting
                        ? !changedSlot && crouchT >= 1 && onT >= 1 && Hunter.takeActionTick()
                        : crouchT >= HuntEther.sneakWait() && onT >= (!Rotator.blatant() && Rotator.busy() ? 2 : 1);
                    if (ready) {
                        click(client, player, target, next, eyeHeight, hunting);
                    }

                    return Routes.Travel.Result.GOING;
                }
            }
        }

        static void click(Minecraft client, LocalPlayer player, BlockPos target, BlockPos hop, double eyeHeight, boolean hunting) {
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
                        && !HuntWarps.warpTips(client, Vec3.atBottomCenterOf(hop.above()), target, 61.0).blocked().contains(following)) {
                    nextAim = EtherPlan.NextAim.from(client.level, EtherRay.eyeOn(hop, eyeHeight), following, 61.0, hopAims.get(following), hunting);
                }
            }
        }

        static void sneak(Minecraft client, boolean down) {
            if (down || sneaking) {
                if (down || !Hunter.keepCrouched(client)) {
                    PlayerActions.sneak(client, down);
                }

                sneaking = down || Hunter.keepCrouched(client);
            }
        }

        record Flight(BlockPos hop, Vec3 from) {
        }

        public static enum Result {
            GOING,
            DONE,
            FAILED;
        }
    }
}
