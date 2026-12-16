package com.ryclient.mining;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.combat.Fighter;
import com.ryclient.core.Nuker;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.Ui;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.npc.NpcFinder;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

/** Mining macro: state, start/stop and the pick/mine/walk loop. */
public final class Miner {
    public static final int BLUE = 0;
    public static final int GREEN = 1;
    public static final int GRAY = 2;
    public static final int TITANIUM = 3;
    public static final int CUSTOM = 4;
    static Miner.Mode mode = Miner.Mode.MITHRIL;
    static List<Block> customList = List.of();
    static final java.util.Map<Block,Integer> priorities=new java.util.IdentityHashMap<>();
    private static boolean allSession;
    private static long samples,total,peak;
    public static String timing="No mining samples";
    private static boolean wheatMode(ModConfig.Mining c){
        return mode==Mode.CUSTOM && !allSession && customList.size()==1 && customList.get(0)==Blocks.WHEAT
            && !stayPut && anchor==null && phase!=Phase.MSB && c.nuke==Nuker.NUKER && c.nukeMove && c.walk;
    }
    static IntPredicate allow = var0 -> true;
    private static WheatWalk wheatWalk;
    /** Hub switcher: the nuker's mined count last seen, and since when it hasn't changed. */
    private static int hubMined;
    private static long hubMinedAt;
    private static boolean nuking;
    private static boolean nukerOff;
    static BlockPos anchor;
    static double anchorR;
    static boolean stayPut;
    static Block targetBlock;
    public static final String[] COLOURS = new String[]{"Blue", "Green", "Gray"};
    static boolean running;
    static Miner.Phase phase = Miner.Phase.PICK;
    static BlockPos target;
    static int targetKind;
    static Vec3 aim;
    static Direction aimFace;
    static int mineTicks;
    static int offTicks;
    static int walkTicks;
    static int idleTicks;
    static long waitUntil;
    static long startedAt;
    static BlockPos walkTarget;
    static final Map<BlockPos, Long> skip = new HashMap<>();

    /** Leave this block alone for a while (it came straight back after breaking it). */
    public static void avoid(BlockPos pos, long ms) {
        skip.put(pos.immutable(), System.currentTimeMillis() + ms);
    }
    static boolean attackHeld;
    static String status = "Ready when you are";
    static boolean msbActive;
    static long msbUntil;
    static long msbReadyAt;
    static int msbStep;
    static int msbTicks;
    static final double[] took = new double[10];
    static final int[] tookN = new int[10];
    static int heldTicks;
    static long tickNo;
    static final Map<BlockPos, Miner.Left> left = new HashMap<>();
    static final Map<BlockPos, Miner.Pending> pending = new HashMap<>();
    static BlockPos again;
    static int chaseRank = -1;
    static final Set<BlockPos> skipOnce = new HashSet<>();
    static double tps = 20.0;
    static long lastTimeGame;
    static long lastTimeMs;
    static boolean precisionAim;
    static long sessionStart;
    static long activeMs;
    static int mined;
    static int titaniumMined;
    static final int[] minedKind = new int[5];
    static boolean keyWas;
    static final int RELEASE = 20;
    static int resting;
    static int rests;
    static boolean sneakHeld;
    static BlockPos lMining;
    static int lKind = -1;
    static int lHoldTicks;
    static long lBrokeAt;
    static long lTurnAt;
    static float lYaw;
    static float lPitch;
    static float lBrokeYaw;
    static float lBrokePitch;
    static double lDriftSum;
    static int lDriftN;

    private Miner() {
    }

    public static boolean running() {
        return running;
    }

    public static boolean msbActive() {
        return msbActive && System.currentTimeMillis() < msbUntil;
    }

    public static String status() {
        return status;
    }

    public static int mined() {
        return mined;
    }

    public static int titanium() {
        return titaniumMined;
    }

    public static int minedKind(int var0) {
        return minedKind[var0];
    }

    public static long activeMs() {
        return activeMs + (running ? System.currentTimeMillis() - sessionStart : 0L);
    }

    public static String perHour() {
        long var0 = activeMs();
        return var0 < 30000L ? "-" : String.valueOf(Math.round(mined * 3600000.0 / var0));
    }

    public static void resetStats() {
        titaniumMined = 0;
        mined = 0;
        Arrays.fill(minedKind, 0);
        activeMs = 0L;
        if (running) {
            sessionStart = System.currentTimeMillis();
        }
    }

    static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        toggle(Minecraft.getInstance());
                        return 1;
                    }))
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.literal("start").executes(var0x -> {
                start(Minecraft.getInstance());
                return 1;
            }));
    }

    public static void toggle(Minecraft var0) {
        if (Forager.running()) {
            Forager.stop(var0, "Stopped.");
        } else if (com.ryclient.mining.Excavator.running()) {
            com.ryclient.mining.Excavator.stop(var0, "Stopped.");
        } else if (Commissions.running() || Routes.running()) {
            Commissions.stop(var0, "Stopped.");
            Routes.stop(var0, "Stopped.");
            stop(var0, null);
        } else if (running) {
            stop(var0, "Stopped.");
        } else {
            start(var0);
        }
    }

    public static boolean keepFocus() {
        return running
            || com.ryclient.mining.Excavator.running()
            || Forager.running()
            || Commissions.running()
            || Routes.running()
            || Hunter.running()
            || Catcher.running()
            || Fighter.running()
            || WarpTo.running()
            || GoTo.running();
    }

    public static void start(Minecraft var0) {
        ModConfig.Mining var1 = cfg();
        switch (var1.mode) {
            case 1:
                List var2 = MinerTargets.blocks(var1.customBlocks);
                boolean all=var1.nuke==Nuker.NUKER && var1.meteor!=null && var1.meteor.allBlocks;
                if (var2.isEmpty() && !all) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Pick some blocks first (Mining tab, Custom blocks).");
                    return;
                }

                drive(var0, Miner.Mode.CUSTOM, var2, var0x -> true, null, 0.0, false, false);
                allSession=all && running;
                break;
            case 2:
                Commissions.start(var0);
                break;
            case 3:
                Routes.start(var0);
                break;
            case 4:
                if (!com.ryclient.mining.Excavator.running()) {
                    com.ryclient.mining.Excavator.toggle(var0);
                }
                break;
            default:
                drive(var0, Miner.Mode.MITHRIL, List.of(), var0x -> true, null, 0.0, false, false);
        }
    }

    public static void drive(Minecraft var0, Miner.Mode var1, List<Block> var2, IntPredicate var3, BlockPos var4, double var5, boolean var7, boolean var8) {
        if (running) {
            stop(var0, null);
        }

        mode = var1;
        travelScan.reset();
        allSession=false;
        customList = List.copyOf(var2);
        priorities.clear();
        for(int i=0;i<customList.size();i++)priorities.putIfAbsent(customList.get(i),i);
        InstaSnake.load(customList);
        allow = var3;
        anchor = var4;
        anchorR = var5;
        stayPut = var7;
        begin(var0, var8);
    }

    public static boolean idle() {
        return running && phase == Miner.Phase.IDLE;
    }

    static void begin(Minecraft var0, boolean var1) {
        if (!running && var0.player != null && var0.level != null) {
            Forager.stop(var0, null);
            if (LookAt.running()) {
                LookAt.stop(var0, null);
            }

            if (GoTo.running()) {
                GoTo.stop(var0, null);
            }

            NpcFinder.stop(var0, null);
            wheatWalk = null;
            running = true;
            phase = Miner.Phase.PICK;
            target = null;
            walkTarget = null;
            skip.clear();
            startedAt = System.currentTimeMillis();
            sessionStart = startedAt;
            if (!var1) {
                msbReadyAt = 0L;
            }

            left.clear();
            pending.clear();
            again = null;
            chaseRank = -1;
            skipOnce.clear();
            status = "Looking for mithril";
            ModConfig.Mining var2 = cfg();
            if (!var1) {
                if (mode == Miner.Mode.CUSTOM) {
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        "Block miner on: "
                            + customList.size()
                            + " block type"
                            + (customList.size() == 1 ? "" : "s")
                            + ". "
                            + (var2.toggleKey >= 0 ? "Press " + Ui.keyName(var2.toggleKey) + " again" : "/h mine")
                            + " to stop."
                    );
                } else {
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        "Mithril miner on: "
                            + COLOURS[var2.priority].toLowerCase()
                            + " first"
                            + (var2.msbPriority != var2.priority ? ", " + COLOURS[var2.msbPriority].toLowerCase() + " during MSB" : "")
                            + (var2.titanium ? ", titanium before everything" : "")
                            + ". "
                            + (var2.toggleKey >= 0 ? "Press " + Ui.keyName(var2.toggleKey) + " again" : "/h mine")
                            + " to stop."
                    );
                }
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            activeMs = activeMs + (System.currentTimeMillis() - sessionStart);
            attack(var0, false);
            var0.options.keyAttack.setDown(false);
            wheatWalk = null;
            Nuker.stop(var0);
            sneak(var0, false);
            InstaSnake.stop(var0);
            RowStrafe.stop(var0);
            VeinTravel.stop(var0);
            Walker.stop();
            Rotator.settle();
            target = null;
            status = "Ready when you are";
            mode = Miner.Mode.MITHRIL;
            allow = var0x -> true;
            anchor = null;
            stayPut = false;
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Miner: " + var1 + " (" + mined + " mined)");
            }
        }
    }

    public static void onChat(String var0) {
        long var1 = System.currentTimeMillis();
        if (var0.contains("You used your Mining Speed Boost")) {
            msbActive = true;
            msbUntil = var1 + 30000L;
            msbReadyAt = var1 + 125000L;
        } else if (var0.contains("Mining Speed Boost has expired")) {
            msbActive = false;
        } else if (var0.contains("Mining Speed Boost is now available")) {
            msbReadyAt = var1;
        } else if (var0.contains("is on cooldown for")) {
            Matcher var3 = Pattern.compile("cooldown for (\\d+)s").matcher(var0);
            if (var3.find()) {
                msbReadyAt = var1 + Integer.parseInt(var3.group(1)) * 1000L + 500L;
            }
        }
    }

    public static void tick(Minecraft var0) {
        if(!running || var0.gui.screen()!=null || cfg().nuke!=Nuker.NUKER){runTick(var0);return;}
        long start=System.nanoTime();
        try {runTick(var0);} finally {
            long cost=System.nanoTime()-start;
            total+=cost;peak=Math.max(peak,cost);
            if(++samples>=20){
                timing=String.format(java.util.Locale.ROOT,"Miner %.2f ms / peak %.2f",total/2e7,peak/1e6);
                samples=total=peak=0;
            }
        }
    }

    private static void runTick(Minecraft var0) {
        ModConfig.Mining var1 = cfg();
        boolean var2 = var0.gui.screen() == null && var0.player != null;
        boolean var3 = var1.toggleKey >= 0 && InputConstants.isKeyDown(var1.toggleKey);
        if (var2 && var3 && !keyWas) {
            toggle(var0);
        }

        keyWas = var3;
        if (msbActive && System.currentTimeMillis() > msbUntil) {
            msbActive = false;
        }

        LocalPlayer var4 = var0.player;
        if (!running) {
            if (var4 != null && var0.level != null && var1.learn) {
                MinerLearning.learnTick(var0, var4);
            }
        } else if (var4 == null || var0.level == null) {
            running = false;
            Walker.stop();
            attack(var0, false);
            sneak(var0, false);
        } else if (var0.gui.screen() != null) {
            attack(var0, false);
            InstaSnake.walk(var0, var4, false);
            RowStrafe.stop(var0);
            if (VeinTravel.how == VeinTravel.How.TUNNEL || VeinTravel.how == VeinTravel.How.MIDDLE) {
                var0.options.keyUp.setDown(false);
            }
            Walker.halt();
            status = "Paused while a menu is open";
        } else {
            long var5 = System.currentTimeMillis();
            tickNo++;
            skip.values().removeIf(var2x -> var2x < var5);
            watchStuck(var4, var5);
            if (com.ryclient.pathfinding.LobbySwap.active()) {
                // swapping lobbies: stand still, then carry on in the fresh lobby
                Walker.halt();
                attack(var0, false);
                status = com.ryclient.pathfinding.LobbySwap.status();
                hubMinedAt = var5;
                wheatWalk = null;
                return;
            }
            if (var1.hubSwap && var1.nuke != Nuker.OFF) {
                int done = Nuker.mined();
                if (done != hubMined || hubMinedAt == 0L) {
                    hubMined = done;
                    hubMinedAt = var5;
                } else if (var5 - hubMinedAt > var1.hubSwapSec * 1000L) {
                    hubMinedAt = var5;
                    com.ryclient.core.Log.log("miner", "nothing mined for %d s: swapping lobbies", var1.hubSwapSec);
                    if (com.ryclient.pathfinding.LobbySwap.begin(var0, "Nothing left to mine nearby")) {
                        Walker.stop();
                        return;
                    }
                }
            }
            boolean busy = phase != Phase.MSB && nukeTick(var0, var4, var1);
            if (wheatMode(var1) && var0.getConnection()!=null) {
                if (wheatWalk==null) {
                    VeinTravel.stop(var0);
                    Walker.stop();
                    phase=Phase.PICK;
                    wheatWalk=new WheatWalk();
                }
                if (!Nuker.permitted(var1.meteor,"minecraft:wheat") || Nuker.looking()) {
                    Walker.halt();
                    if (!busy) status="Wheat excluded by filter";
                } else {
                    status=wheatWalk.tick(var0,Math.clamp(var1.scanRange,8,48),tickNo,busy);
                }
                return;
            }
            if (wheatWalk!=null) {
                Walker.stop();
                wheatWalk=null;
            }
            if (busy) return;
            TickGlide.checkLeft(var0, var5);
            TickGlide.checkPending(var0, var5);
            if (var1.autoMsb && !msbActive() && var5 >= msbReadyAt && (phase == Miner.Phase.MINE || phase == Miner.Phase.WAIT)) {
                phase = Miner.Phase.MSB;
                msbStep = 0;
                msbTicks = 0;
            }

            switch (phase) {
                case PICK:
                    pick(var0, var4);
                    break;
                case WAIT:
                    holdIfOnOre(var0);
                    if (var5 >= waitUntil) {
                        pick(var0, var4);
                    }
                    break;
                case MINE:
                    mine(var0, var4, var5);
                    break;
                case WALK:
                    walk(var0, var4);
                    break;
                case IDLE:
                    attack(var0, false);
                    if (++idleTicks % 20 == 0) {
                        pick(var0, var4);
                    }
                    break;
                case MSB:
                    MiningSpeedBoost.msb(var0, var4, var5);
            }

            sneak(var0, running && var1.sneak && phase != Miner.Phase.WALK);
            InstaSnake.tick(var0, var5);
            InstaSnake.walk(var0, var4, phase == Miner.Phase.MINE && InstaSnake.is(var0, target));
            RowStrafe.tick(var0, var4, phase == Miner.Phase.MINE && target != null && !InstaSnake.is(var0, target));
        }
    }

    private static Vec3 stuckPos;
    private static long stuckSince;
    private static int stuckMined = -1;

    /** Logs a STUCK line (with everything that matters) when you haven't moved or mined anything for 10 s. */
    private static void watchStuck(LocalPlayer p, long now) {
        int m = mined + Nuker.mined();
        if (stuckPos == null || p.position().distanceTo(stuckPos) > 1.0 || m != stuckMined) {
            stuckPos = p.position();
            stuckMined = m;
            stuckSince = now;
            return;
        }
        if (now - stuckSince >= 10000L) {
            stuckSince = now;
            com.ryclient.core.Log.log(
                "mine",
                "STUCK 10 s at %s: phase %s, status '%s', target %s, vein %s via %s, nuker %s '%s', walker path %s, ether [%s]",
                com.ryclient.core.Log.p(p.position()), phase, status,
                target == null ? "-" : com.ryclient.core.Log.p(target),
                walkTarget == null ? "-" : com.ryclient.core.Log.p(walkTarget), VeinTravel.how,
                Nuker.MODES[Math.clamp(Nuker.mode(), 0, 2)], Nuker.status,
                Walker.path() == null ? "none" : Walker.pathIndex() + "/" + Walker.path().size(),
                com.ryclient.hunting.HuntEther.debug()
            );
        }
    }

    // Walk outward in square rings, keeping a cursor across client ticks.
    static final class TravelScan {
        BlockPos origin;
        int ring,edge,layer;
        final BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();
        void reset(){origin=null;ring=edge=layer=0;}
        BlockPos next(BlockPos center,int range){
            if(origin==null)origin=center;
            while(ring<=range){
                int r=ring;
                int a=r==0?0:edge/(2*r), b=r==0?0:edge%(2*r)-r;
                int dx=switch(a){case 0->b;case 1->r;case 2->-b;default->-r;};
                int dz=switch(a){case 0->-r;case 1->b;case 2->r;default->-b;};
                int dy=(layer%2==0?1:-1)*((layer+1)/2);
                if(dx*dx+dz*dz>range*range)layer=24;
                if(++layer==25){
                    layer=0;
                    if(++edge>=Math.max(1,8*r)){edge=0;ring++;}
                }
                if(dx*dx+dz*dz<=range*range)
                    return cursor.set(origin.getX()+dx,origin.getY()+dy,origin.getZ()+dz);
            }
            return null;
        }
    }
    private static final TravelScan travelScan=new TravelScan();
    private static BlockPos nukeWaitPos;
    private static int nukeWaitTicks;

    /** Nuker on: it breaks what's in reach and the macro does nothing else that tick (see core.Nuker). */
    private static boolean nukeTick(Minecraft mc, LocalPlayer p, ModConfig.Mining c) {
        if (Nuker.on() && VeinTravel.warping()) {
            // warping: the nuker is fully off (nothing queued, no fake aim) until a moment after landing
            if (!nukerOff) {
                Nuker.stop(mc);
                nukerOff = true;
            }
            nuking = false;
            return false;
        }
        nukerOff = false;
        boolean wasOn = nuking;
        nuking = Nuker.tick(
            mc,
            (pos, s) -> {
                if(allSession && c.nuke==Nuker.NUKER)return !skip.containsKey(pos);
                int k = MinerTargets.kind(s);
                return k >= 0 && allow.test(k) && !skip.containsKey(pos);
            },
            s -> InstaSnake.is(s) || TickGlide.insta(MinerTargets.kind(s)),
            c.nukeMove && !allSession
        );
        if (nuking)travelScan.reset();
        if (nuking && !wasOn) {
            // the nuker takes over: let go of everything the macro was holding
            attack(mc, false);
            mc.options.keyAttack.setDown(false);
            InstaSnake.walk(mc, p, false);
            RowStrafe.stop(mc);
            VeinTravel.stop(mc);
            if (!c.nukeMove) {
                Walker.halt();
                Rotator.settle();
            }
            target = null;
            walkTarget = null;
            phase = Miner.Phase.PICK;
        }
        if (nuking) {
            status = Nuker.status;
            // moving allowed: keep the walk going (keys stay held) instead of stopping and pressing them again,
            // except while the camera is turned onto a slow block
            if(wheatMode(c))return true;
            if (allSession || !c.nukeMove || Nuker.looking() || !Walker.keepWalking(mc, p)) {
                Walker.halt();
            }
        }
        return nuking;
    }

    static void pick(Minecraft var0, LocalPlayer var1) {
        Miner.Target var2 = null;
        if (again != null && cfg().nuke!=Nuker.NUKER) {
            BlockPos var3 = again;
            again = null;
            int var4 = MinerTargets.kind(var0.level.getBlockState(var3));
            if (var4 >= 0 && allow.test(var4) && !skip.containsKey(var3)) {
                var2 = MinerTargets.visible(var0, var1, var3, var4);
            }
        }

        if (var2 == null && cfg().nuke!=Nuker.NUKER) {
            var2 = MinerTargets.bestInReach(var0, var1);
        }

        // instamine blocks: the next one along the left-right snake instead of the "best" one
        if (var2 != null && InstaSnake.is(var0.level.getBlockState(var2.pos))) {
            Miner.Target snake = InstaSnake.next(var0, var1);
            if (snake != null) {
                var2 = snake;
            }
            var2 = InstaSnake.lessTurn(var0, var1, var2);
        }

        if (var2 != null && !stayPut && cfg().chasePriority) {
            int var7 = MinerTargets.rank(var2.kind, var0.level.getBlockState(var2.pos));
            BlockPos var8 = MinerTargets.findBetter(var0, var1, var7);
            if (var8 != null) {
                int var5 = MinerTargets.kind(var0.level.getBlockState(var8));
                Miner.Target var6 = MinerTargets.visible(var0, var1, var8, var5);
                if (var6 == null) {
                    if (phase != Miner.Phase.WALK) {
                        Walker.stop();
                    }

                    attack(var0, false);
                    phase = Miner.Phase.WALK;
                    walkTarget = var8;
                    chaseRank = MinerTargets.rank(var5, var0.level.getBlockState(var8));
                    walkTicks = 0;
                    status = "Stepping over to " + name(var5);
                    walk(var0, var1);
                    return;
                }

                var2 = var6;
            }
        }

        if (var2 != null && Nuker.on()) {
            // the nuker breaks what's in reach (it may just be waiting for blocks it hit to go): never aim at or mine
            // it by hand here, that flicked the camera onto every block. Keep walking if moving is allowed
            if (var2.pos.equals(nukeWaitPos)) {
                if (++nukeWaitTicks > 40) {
                    skip.put(var2.pos, System.currentTimeMillis() + 5000L); // the nuker can't get this one
                    nukeWaitTicks = 0;
                }
            } else {
                nukeWaitPos = var2.pos;
                nukeWaitTicks = 0;
            }
            attack(var0, false);
            if (!cfg().nukeMove || !Walker.keepWalking(var0, var1)) {
                Walker.halt();
            }
            status = "Nuker: waiting for blocks to break";
            return;
        }

        if (var2 != null) {
            if (phase == Miner.Phase.WALK) {
                Walker.stop();
                VeinTravel.stop(var0);
            }

            target = var2.pos;
            targetKind = var2.kind;
            targetBlock = var0.level.getBlockState(var2.pos).getBlock();
            aim = var2.aim;
            aimFace = var2.face;
            rests = 0;
            resting = 0;
            heldTicks = 0;
            offTicks = 0;
            mineTicks = 0;
            precisionAim = false;
            phase = Miner.Phase.MINE;
            status = (TickGlide.insta(var2.kind) || InstaSnake.is(var0, var2.pos) ? "Insta-mining " : "Mining ") + name(var2.kind);
            turn(var2.kind, var2.yaw, var2.pitch);
        } else if (stayPut || !cfg().walk && !cfg().moveCloser) {
            phase = Miner.Phase.IDLE;
            idleTicks = 0;
            status = "Waiting for " + (mode == Miner.Mode.CUSTOM ? "blocks" : "mithril") + " in reach";
        } else {
            phase = Miner.Phase.WALK;
            chaseRank = -1;
            walkTarget = null;
            walkTicks = 0;
            walk(var0, var1);
        }
    }

    /** The block it starts turning to just before the current one breaks, for which block, and for how many ticks. */
    private static Miner.Target early;
    private static BlockPos earlyFor;
    private static int earlyTicks;

    /**
     * The last 2 ticks before a block usually breaks: start turning to the next one. A turn starts slowly, so the
     * crosshair is still on this block when it goes. True while it does (the camera is taken care of then).
     */
    private static boolean aimEarly(Minecraft mc, LocalPlayer p, int slot) {
        if (tookN[slot] < 2 || took[slot] < 4.0 || heldTicks < Math.round(took[slot]) - 2 || !MinerTargets.onTarget(mc)) {
            return false;
        }
        if (!target.equals(earlyFor)) {
            earlyFor = target.immutable();
            earlyTicks = 0;
            Long was = skip.put(earlyFor, Long.MAX_VALUE);
            try {
                early = MinerTargets.bestInReach(mc, p);
            } finally {
                if (was == null) {
                    skip.remove(earlyFor);
                } else {
                    skip.put(earlyFor, was);
                }
            }
        }
        if (early == null) {
            return false;
        }
        if (++earlyTicks > 2) {
            // it takes a bit longer than usual: stay where it looks now, still on the block
            if (earlyTicks == 3) {
                aim = mc.hitResult.getLocation();
            }
            return false;
        }
        turn(early.kind, early.yaw, early.pitch);
        return true;
    }

    static void mine(Minecraft var0, LocalPlayer var1, long var2) {
        BlockState var4 = var0.level.getBlockState(target);
        if (MinerTargets.kind(var4) != targetKind || var4.getBlock() != targetBlock) {
            if (early != null && target.equals(earlyFor) && again == null) {
                again = early.pos; // the one it's already turning to
            }
            early = null;
            earlyFor = null;
            pending.put(target.immutable(), new Miner.Pending(targetKind, targetBlock, heldTicks, msbActive(), var2 + Math.max(2500L, TickGlide.pingMs() * 4L + 500L)));
            pick(var0, var1);
        } else if (again != null && !again.equals(target) && heldTicks <= 2) {
            pick(var0, var1);
        } else if (resting > 0) {
            resting--;
            attack(var0, false);
        } else {
            mineTicks++;
            if (MinerTargets.onTarget(var0) && attackHeld) {
                heldTicks++;
            }

            if (InstaSnake.is(var4)) {
                // instamine: one tick on it is enough, don't wait for it to break
                if (heldTicks >= 1) {
                    InstaSnake.moved(target, var2);
                    pick(var0, var1);
                    return;
                }
                if (mineTicks > 40) {
                    skip.put(target, var2 + 3000L);
                    phase = Miner.Phase.PICK;
                    return;
                }
            }

            int var5 = targetKind + (msbActive() ? 5 : 0);
            // stuck mid-break: held just past how long this kind of block usually takes and it's still there. Leave it
            // for a few seconds and mine another one instead of waiting on it
            if (tookN[var5] >= 2 && heldTicks > took[var5] * 1.15 + 4.0) {
                skip.put(target, var2 + 5000L);
                attack(var0, false);
                com.ryclient.core.Log.log("miner", "block at %s stuck mid-break after %d ticks (usually %.0f): switching", com.ryclient.core.Log.p(target), heldTicks, took[var5]);
                heldTicks = 0;
                pick(var0, var1);
                return;
            }
            if (cfg().reclick && heldTicks >= TickGlide.reclickAfter(tookN[var5] >= 2 ? took[var5] : 0.0, cfg().giveUpSec * 10, rests)) {
                rests++;
                resting = 20;
                heldTicks = 0;
                attack(var0, false);
            } else {
                if (cfg().tickGlide && heldTicks > 0) {
                    int var6 = targetKind + (msbActive() ? 5 : 0);
                    if (tookN[var6] >= 2 && heldTicks >= Math.round(took[var6]) - TickGlide.glideTicks()) {
                        left.put(target, new Miner.Left(targetKind, targetBlock, tickNo - heldTicks, msbActive(), var2 + TickGlide.pingMs() * 2L + 500L));
                        pick(var0, var1);
                        return;
                    }
                }

                if (mineTicks > cfg().giveUpSec * 20) {
                    skip.put(target, var2 + 30000L);
                    attack(var0, false);
                    phase = Miner.Phase.PICK;
                } else {
                    ModConfig.MineProfile var12 = MinerLearning.learned();
                    double var7 = var12 != null ? var12.drift : 0.06;
                    if (!precisionAim && !Rotator.busy() && ThreadLocalRandom.current().nextDouble() < Math.clamp(var7 * 0.4, 0.004, 0.06)) {
                        Vec3 var9 = MinerTargets.nudge(aim, aimFace, 0.07);
                        if (MinerTargets.seen(var0, var1, target, var9)) {
                            aim = var9;
                        }
                    }

                    if (mineTicks % 4 == 0 && !MinerTargets.seen(var0, var1, target, aim)) {
                        Miner.Target var13 = MinerTargets.visible(var0, var1, target, targetKind);
                        if (var13 == null) {
                            attack(var0, false);
                            skip.put(target, var2 + 10000L);
                            phase = Miner.Phase.PICK;
                            return;
                        }

                        aim = var13.aim;
                        aimFace = var13.face;
                        precisionAim = false;
                    }

                    float[] var14 = Rotator.anglesTo(var1.getEyePosition(), aim);
                    if (!aimEarly(var0, var1, var5)) {
                        turn(targetKind, var14[0], var14[1]);
                    }
                    boolean var10 = MinerTargets.onTarget(var0);
                    // insta-minable: left click stays down through the sweep (only ever over ore), like a real player
                    attack(var0, var10 || (TickGlide.insta(targetKind) || InstaSnake.is(var4)) && overOre(var0));
                    if (var10) {
                        offTicks = 0;
                    } else if (!Rotator.busy() && ++offTicks % 10 == 0) {
                        Miner.Target var11 = MinerTargets.visible(var0, var1, target, targetKind);
                        if (var11 == null || offTicks > 60) {
                            skip.put(target, var2 + 10000L);
                            phase = Miner.Phase.PICK;
                            return;
                        }

                        aim = var11.aim;
                        aimFace = var11.face;
                        precisionAim = false;
                    }
                }
            }
        }
    }

    static Vec3 lookNear(LocalPlayer var0) {
        Vec3 var1 = Vec3.atCenterOf(walkTarget);
        return var1.distanceTo(var0.getEyePosition()) < 8.0 ? var1 : null;
    }

    static void walk(Minecraft var0, LocalPlayer var1) {
        attack(var0, false);
        walkTicks++;
        if (chaseRank >= 0) {
            int var8 = walkTarget == null ? -1 : MinerTargets.kind(var0.level.getBlockState(walkTarget));
            Miner.Target var9 = var8 >= 0 ? MinerTargets.visible(var0, var1, walkTarget, var8) : null;
            Miner.Target var4 = walkTicks % 3 == 0 ? MinerTargets.bestInReach(var0, var1) : null;
            boolean var5 = var9 != null || var4 != null && MinerTargets.rank(var4.kind, var0.level.getBlockState(var4.pos)) <= chaseRank;
            if (var8 >= 0 && !var5 && walkTicks <= 120) {
                Walker.Status var6 = com.ryclient.pathfinding.travel.Travel.walkLooking(com.ryclient.pathfinding.travel.TravelModes.Module.MINING, var0, var1, Vec3.atBottomCenterOf(walkTarget), 1.6, lookNear(var1));
                if (var6 != Walker.Status.WALKING) {
                    skip.put(walkTarget, System.currentTimeMillis() + 20000L);
                    Walker.halt();
                    chaseRank = -1;
                    walkTarget = null;
                    phase = Miner.Phase.PICK;
                }
            } else {
                if (var8 >= 0 && !var5) {
                    skip.put(walkTarget, System.currentTimeMillis() + 20000L);
                }

                Walker.stop();
                chaseRank = -1;
                walkTarget = null;
                phase = Miner.Phase.PICK;
                if (var9 != null) {
                    again = var9.pos;
                }

                pick(var0, var1);
            }
        } else {
            if (cfg().nuke!=Nuker.NUKER && walkTicks % 5 == 0 && walkTarget != null && !VeinTravel.busy()) {
                Miner.Target var2 = MinerTargets.bestInReach(var0, var1);
                if (var2 != null) {
                    Walker.stop();
                    VeinTravel.stop(var0);
                    phase = Miner.Phase.PICK;
                    pick(var0, var1);
                    return;
                }
            }

            if (walkTarget == null || walkTicks % 200 == 0 && VeinTravel.how == VeinTravel.How.WALK) {
                BlockPos was = walkTarget;
                var options=cfg().meteor;
                if (cfg().nuke==Nuker.NUKER && options!=null && options.lowLoad && walkTarget==null && anchor==null) {
                    int range=Math.clamp(cfg().scanRange,8,48);
                    BlockPos center=var1.blockPosition();
                    if(travelScan.origin!=null && travelScan.origin.distSqr(center)>16)travelScan.reset();
                    boolean complete=false;
                    long deadline=System.nanoTime()+1_000_000L;
                    for(int i=0;i<2048;i++){
                        if(i>0 && i%64==0 && System.nanoTime()>=deadline)break;
                        BlockPos next=travelScan.next(center,range);
                        if(next==null){complete=true;break;}
                        if(skip.containsKey(next)||!var0.level.hasChunkAt(next))continue;
                        var state=var0.level.getBlockState(next);
                        if(state.isAir())continue;
                        int k=MinerTargets.kind(state);
                        if(k<0 || !allow.test(k) || !MinerTargets.exposed(var0,next))continue;
                        float hard=state.getDestroySpeed(var0.level,next);
                        if((hard<0&&!var1.isCreative()) || (options.mode==2 && hard!=0)
                            || (options.mode==1 && next.getY()+.5<var1.getY()) || state.getShape(var0.level,next).isEmpty())continue;
                        if(options.suitable && state.requiresCorrectToolForDrops() && !var1.getMainHandItem().isCorrectToolForDrops(state))continue;
                        walkTarget=next.immutable();
                        break;
                    }
                    if(!complete && walkTarget==null){Walker.halt();status="Finding nearby blocks";return;}
                    travelScan.reset();
                } else {
                    travelScan.reset();
                    walkTarget=VeinTravel.find(var0,var1);
                }
                if (walkTarget == null) {
                    VeinTravel.stop(var0);
                    Walker.stop();
                    phase = Miner.Phase.IDLE;
                    idleTicks = 0;
                    status = "No mithril around, waiting for it to come back";
                    return;
                }

                status = "Walking to the next vein (" + name(MinerTargets.kind(var0.level.getBlockState(walkTarget))) + ")";
                if (!walkTarget.equals(was)) {
                    VeinTravel.begin(var0, var1, walkTarget);
                }
            }

            if (MinerTargets.kind(var0.level.getBlockState(walkTarget)) < 0 && VeinTravel.how == VeinTravel.How.WALK) {
                VeinTravel.stop(var0);
                walkTarget = null;
            } else {
                Walker.Status var7 = VeinTravel.tick(
                    var0, var1, walkTarget, cfg().moveCloser ? Math.clamp(cfg().closerRadius - 1.3, 0.8, 2.4) : 2.4
                );
                if (var7 == Walker.Status.FAILED) {
                    VeinTravel.stop(var0);
                    Walker.halt();
                    skip.put(walkTarget, System.currentTimeMillis() + 60000L);
                    walkTarget = null;
                } else if (var7 == Walker.Status.ARRIVED) {
                    VeinTravel.stop(var0);
                    Walker.halt();
                    Miner.Target var3 = cfg().nuke==Nuker.NUKER?null:MinerTargets.bestInReach(var0, var1);
                    if (var3 == null) {
                        com.ryclient.core.Log.log("mine", "reached vein %s but nothing minable in reach from %s: skipping it for 30 s", com.ryclient.core.Log.p(walkTarget), com.ryclient.core.Log.p(var1.position()));
                        skip.put(walkTarget, System.currentTimeMillis() + 30000L);
                    }

                    walkTarget = null;
                    phase = Miner.Phase.PICK;
                }
            }
        }
    }

    static void turn(int kind, float yaw, float pitch) {
        if ((TickGlide.insta(kind) || InstaSnake.is(Minecraft.getInstance(), target)) && !precisionAim) {
            Rotator.sweepTo(yaw, pitch);
        } else {
            Rotator.lookAt(yaw, pitch, MinerLearning.turnSpeed() * 1.2F);
        }
    }

    static boolean overOre(Minecraft var0) {
        return var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && MinerTargets.kind(var0.level.getBlockState(var2.getBlockPos())) >= 0;
    }

    static void holdIfOnOre(Minecraft var0) {
        boolean var1 = var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && MinerTargets.kind(var0.level.getBlockState(var2.getBlockPos())) >= 0;
        attack(var0, var1);
    }

    static void sneak(Minecraft var0, boolean var1) {
        if (var1 || sneakHeld) {
            PlayerActions.sneak(var0, var1);
            sneakHeld = var1;
        }
    }

    static double mineReach(LocalPlayer var0) {
        double var1 = var0.blockInteractionRange() - 0.25;
        return cfg().moveCloser ? Math.min(var1, cfg().closerRadius) : var1;
    }

    static void attack(Minecraft var0, boolean var1) {
        if (var1 != attackHeld || var1) {
            var0.options.keyAttack.setDown(var1);
            attackHeld = var1;
        }
    }

    static String name(int var0) {
        if (var0 == 4) {
            return targetBlock != null ? targetBlock.getName().getString() : "block";
        } else {
            return var0 == 3 ? "titanium" : (var0 < 0 ? "mithril" : COLOURS[var0].toLowerCase() + " mithril");
        }
    }

    static float wrap(float var0) {
        var0 %= 360.0F;
        if (var0 >= 180.0F) {
            var0 -= 360.0F;
        }

        if (var0 < -180.0F) {
            var0 += 360.0F;
        }

        return var0;
    }

    public static void draw() {
        Nuker.drawTargets();
        if (running) {
            if (phase == Miner.Phase.MINE && target != null) {
                Gizmos.cuboid(target, GizmoStyle.strokeAndFill(-9508952, 2.0F, 544139176));
            } else if (phase == Miner.Phase.WALK && walkTarget != null) {
                Gizmos.cuboid(walkTarget, GizmoStyle.stroke(-340971, 2.0F));
            }
        }
    }

    record Left(int kind, Block block, long startTick, boolean msb, long until) {
    }

    public static enum Mode {
        MITHRIL,
        CUSTOM;
    }

    record Pending(int kind, Block block, int ticks, boolean msb, long until) {
    }

    static enum Phase {
        PICK,
        WAIT,
        MINE,
        WALK,
        IDLE,
        MSB;
    }

    /** Whether RyClient itself is holding the real left click key. */

    record Target(BlockPos pos, int kind, Vec3 aim, Direction face, float yaw, float pitch) {
    }
}
