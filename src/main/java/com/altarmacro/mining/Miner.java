package com.altarmacro.mining;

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
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.player.PlayerActions;
import com.altarmacro.fish.player.Rotator;
import com.altarmacro.fish.player.Walker;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Miner {
    public static final int BLUE = 0;
    public static final int GREEN = 1;
    public static final int GRAY = 2;
    public static final int TITANIUM = 3;
    public static final int CUSTOM = 4;
    private static Miner.Mode mode = Miner.Mode.MITHRIL;
    private static List<Block> customList = List.of();
    private static IntPredicate allow = var0 -> true;
    private static BlockPos anchor;
    private static double anchorR;
    private static boolean stayPut;
    private static Block targetBlock;
    public static final String[] COLOURS = new String[]{"Blue", "Green", "Gray"};
    private static boolean running;
    private static Miner.Phase phase = Miner.Phase.PICK;
    private static BlockPos target;
    private static int targetKind;
    private static Vec3 aim;
    private static Direction aimFace;
    private static int mineTicks;
    private static int offTicks;
    private static int walkTicks;
    private static int idleTicks;
    private static long waitUntil;
    private static long startedAt;
    private static BlockPos walkTarget;
    private static final Map<BlockPos, Long> skip = new HashMap<>();
    private static boolean attackHeld;
    private static String status = "Ready when you are";
    private static boolean msbActive;
    private static long msbUntil;
    private static long msbReadyAt;
    private static int msbStep;
    private static int msbTicks;
    private static final double[] took = new double[10];
    private static final int[] tookN = new int[10];
    private static int heldTicks;
    private static long tickNo;
    private static final Map<BlockPos, Miner.Left> left = new HashMap<>();
    private static final Map<BlockPos, Miner.Pending> pending = new HashMap<>();
    private static BlockPos again;
    private static int chaseRank = -1;
    private static final Set<BlockPos> skipOnce = new HashSet<>();
    private static double tps = 20.0;
    private static long lastTimeGame;
    private static long lastTimeMs;
    private static boolean precisionAim;
    private static long sessionStart;
    private static long activeMs;
    private static int mined;
    private static int titaniumMined;
    private static final int[] minedKind = new int[5];
    private static boolean keyWas;
    static final int RELEASE = 20;
    private static int resting;
    private static int rests;
    private static boolean sneakHeld;
    private static BlockPos lMining;
    private static int lKind = -1;
    private static int lHoldTicks;
    private static long lBrokeAt;
    private static long lTurnAt;
    private static float lYaw;
    private static float lPitch;
    private static float lBrokeYaw;
    private static float lBrokePitch;
    private static double lDriftSum;
    private static int lDriftN;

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

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static int kind(BlockState var0) {
        if (mode == Miner.Mode.CUSTOM) {
            return customList.contains(var0.getBlock()) ? 4 : -1;
        } else if (var0.is(Blocks.WOOL.pick(DyeColor.LIGHT_BLUE))) {
            return 0;
        } else if (var0.is(Blocks.PRISMARINE) || var0.is(Blocks.PRISMARINE_BRICKS)) {
            return 1;
        } else if (!var0.is(Blocks.WOOL.pick(DyeColor.GRAY)) && !var0.is(Blocks.DYED_TERRACOTTA.pick(DyeColor.CYAN))) {
            return var0.is(Blocks.POLISHED_DIORITE) ? 3 : -1;
        } else {
            return 2;
        }
    }

    private static int rank(int var0, BlockState var1) {
        if (var0 == 4) {
            return Math.max(0, customList.indexOf(var1.getBlock()));
        } else {
            ModConfig.Mining var2 = cfg();
            if (var0 == 3) {
                return var2.titanium ? 0 : 5;
            } else {
                int var3 = msbActive() ? var2.msbPriority : var2.priority;
                return var0 == var3 ? 1 : 2 + var0;
            }
        }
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
                List var2 = blocks(var1.customBlocks);
                if (var2.isEmpty()) {
                    AltarMacro.say(var0, ChatFormatting.RED, "Pick some blocks first (Mining tab, Custom blocks).");
                    return;
                }

                drive(var0, Miner.Mode.CUSTOM, var2, var0x -> true, null, 0.0, false, false);
                break;
            case 2:
                Commissions.start(var0);
                break;
            case 3:
                Routes.start(var0);
                break;
            default:
                drive(var0, Miner.Mode.MITHRIL, List.of(), var0x -> true, null, 0.0, false, false);
        }
    }

    public static List<Block> blocks(List<String> var0) {
        ArrayList var1 = new ArrayList();

        for (String var3 : var0) {
            Identifier var4 = Identifier.tryParse(var3);
            if (var4 != null) {
                BuiltInRegistries.BLOCK.getOptional(var4).ifPresent(var1xx -> {
                    if (var1xx != Blocks.AIR) {
                        var1.add(var1xx);
                    }
                });
            }
        }

        return var1;
    }

    public static void drive(Minecraft var0, Miner.Mode var1, List<Block> var2, IntPredicate var3, BlockPos var4, double var5, boolean var7, boolean var8) {
        if (running) {
            stop(var0, null);
        }

        mode = var1;
        customList = List.copyOf(var2);
        allow = var3;
        anchor = var4;
        anchorR = var5;
        stayPut = var7;
        begin(var0, var8);
    }

    public static boolean idle() {
        return running && phase == Miner.Phase.IDLE;
    }

    private static void begin(Minecraft var0, boolean var1) {
        if (!running && var0.player != null && var0.level != null) {
            Forager.stop(var0, null);
            if (LookAt.running()) {
                LookAt.stop(var0, null);
            }

            if (GoTo.running()) {
                GoTo.stop(var0, null);
            }

            NpcFinder.stop(var0, null);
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
            sneak(var0, false);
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
                learnTick(var0, var4);
            }
        } else if (var4 == null || var0.level == null) {
            running = false;
            Walker.stop();
            attack(var0, false);
            sneak(var0, false);
        } else if (var0.gui.screen() != null) {
            attack(var0, false);
            Walker.halt();
            status = "Paused while a menu is open";
        } else {
            long var5 = System.currentTimeMillis();
            tickNo++;
            skip.values().removeIf(var2x -> var2x < var5);
            checkLeft(var0, var5);
            checkPending(var0, var5);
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
                    msb(var0, var4, var5);
            }

            sneak(var0, running && var1.sneak && phase != Miner.Phase.WALK);
        }
    }

    private static void pick(Minecraft var0, LocalPlayer var1) {
        Miner.Target var2 = null;
        if (again != null) {
            BlockPos var3 = again;
            again = null;
            int var4 = kind(var0.level.getBlockState(var3));
            if (var4 >= 0 && allow.test(var4) && !skip.containsKey(var3)) {
                var2 = visible(var0, var1, var3, var4);
            }
        }

        if (var2 == null) {
            var2 = bestInReach(var0, var1);
        }

        if (var2 != null && !stayPut && cfg().chasePriority) {
            int var7 = rank(var2.kind, var0.level.getBlockState(var2.pos));
            BlockPos var8 = findBetter(var0, var1, var7);
            if (var8 != null) {
                int var5 = kind(var0.level.getBlockState(var8));
                Miner.Target var6 = visible(var0, var1, var8, var5);
                if (var6 == null) {
                    if (phase != Miner.Phase.WALK) {
                        Walker.stop();
                    }

                    attack(var0, false);
                    phase = Miner.Phase.WALK;
                    walkTarget = var8;
                    chaseRank = rank(var5, var0.level.getBlockState(var8));
                    walkTicks = 0;
                    status = "Stepping over to " + name(var5);
                    walk(var0, var1);
                    return;
                }

                var2 = var6;
            }
        }

        if (var2 != null) {
            if (phase == Miner.Phase.WALK) {
                Walker.stop();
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
            status = (insta(var2.kind) ? "Insta-mining " : "Mining ") + name(var2.kind);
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

    public static int reclickAfter(double var0, int var2, int var3) {
        double var4 = var0 > 0.0 ? Math.clamp(var0 * 2.5, 30.0, (double)Math.max(30, var2)) : var2;
        return (int)var4 << Math.min(var3, 5);
    }

    private static void mine(Minecraft var0, LocalPlayer var1, long var2) {
        BlockState var4 = var0.level.getBlockState(target);
        if (kind(var4) != targetKind || var4.getBlock() != targetBlock) {
            pending.put(target.immutable(), new Miner.Pending(targetKind, targetBlock, heldTicks, msbActive(), var2 + Math.max(2500L, pingMs() * 4L + 500L)));
            pick(var0, var1);
        } else if (again != null && !again.equals(target) && heldTicks <= 2) {
            pick(var0, var1);
        } else if (resting > 0) {
            resting--;
            attack(var0, false);
        } else {
            mineTicks++;
            if (onTarget(var0) && attackHeld) {
                heldTicks++;
            }

            int var5 = targetKind + (msbActive() ? 5 : 0);
            if (cfg().reclick && heldTicks >= reclickAfter(tookN[var5] >= 2 ? took[var5] : 0.0, cfg().giveUpSec * 10, rests)) {
                rests++;
                resting = 20;
                heldTicks = 0;
                attack(var0, false);
            } else {
                if (cfg().tickGlide && heldTicks > 0) {
                    int var6 = targetKind + (msbActive() ? 5 : 0);
                    if (tookN[var6] >= 2 && heldTicks >= Math.round(took[var6]) - glideTicks()) {
                        left.put(target, new Miner.Left(targetKind, targetBlock, tickNo - heldTicks, msbActive(), var2 + pingMs() * 2L + 500L));
                        pick(var0, var1);
                        return;
                    }
                }

                if (mineTicks > cfg().giveUpSec * 20) {
                    skip.put(target, var2 + 30000L);
                    attack(var0, false);
                    phase = Miner.Phase.PICK;
                } else {
                    ModConfig.MineProfile var12 = learned();
                    double var7 = var12 != null ? var12.drift : 0.06;
                    if (!precisionAim && !Rotator.busy() && ThreadLocalRandom.current().nextDouble() < Math.clamp(var7 * 0.4, 0.004, 0.06)) {
                        Vec3 var9 = nudge(aim, aimFace, 0.07);
                        if (seen(var0, var1, target, var9)) {
                            aim = var9;
                        }
                    }

                    if (mineTicks % 4 == 0 && !seen(var0, var1, target, aim)) {
                        Miner.Target var13 = visible(var0, var1, target, targetKind);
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
                    turn(targetKind, var14[0], var14[1]);
                    boolean var10 = onTarget(var0);
                    // insta-minable: left click stays down through the sweep (only ever over ore), like a real player
                    attack(var0, var10 || insta(targetKind) && overOre(var0));
                    if (var10) {
                        offTicks = 0;
                    } else if (!Rotator.busy() && ++offTicks % 10 == 0) {
                        Miner.Target var11 = visible(var0, var1, target, targetKind);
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

    private static Vec3 lookNear(LocalPlayer var0) {
        Vec3 var1 = Vec3.atCenterOf(walkTarget);
        return var1.distanceTo(var0.getEyePosition()) < 5.0 ? var1 : null;
    }

    private static void walk(Minecraft var0, LocalPlayer var1) {
        attack(var0, false);
        walkTicks++;
        if (chaseRank >= 0) {
            int var8 = walkTarget == null ? -1 : kind(var0.level.getBlockState(walkTarget));
            Miner.Target var9 = var8 >= 0 ? visible(var0, var1, walkTarget, var8) : null;
            Miner.Target var4 = walkTicks % 3 == 0 ? bestInReach(var0, var1) : null;
            boolean var5 = var9 != null || var4 != null && rank(var4.kind, var0.level.getBlockState(var4.pos)) <= chaseRank;
            if (var8 >= 0 && !var5 && walkTicks <= 120) {
                Walker.Status var6 = Walker.walkLooking(var0, var1, Vec3.atBottomCenterOf(walkTarget), 1.6, lookNear(var1));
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
            if (walkTicks % 5 == 0 && walkTarget != null) {
                Miner.Target var2 = bestInReach(var0, var1);
                if (var2 != null) {
                    Walker.stop();
                    phase = Miner.Phase.PICK;
                    pick(var0, var1);
                    return;
                }
            }

            if (walkTarget == null || walkTicks % 200 == 0) {
                walkTarget = findFar(var0, var1);
                if (walkTarget == null) {
                    Walker.stop();
                    phase = Miner.Phase.IDLE;
                    idleTicks = 0;
                    status = "No mithril around, waiting for it to come back";
                    return;
                }

                status = "Walking to " + name(kind(var0.level.getBlockState(walkTarget)));
            }

            if (kind(var0.level.getBlockState(walkTarget)) < 0) {
                walkTarget = null;
            } else {
                Walker.Status var7 = Walker.walkLooking(
                    var0, var1, Vec3.atBottomCenterOf(walkTarget), cfg().moveCloser ? Math.clamp(cfg().closerRadius - 1.3, 0.8, 2.4) : 2.4, lookNear(var1)
                );
                if (var7 == Walker.Status.FAILED) {
                    skip.put(walkTarget, System.currentTimeMillis() + 60000L);
                    walkTarget = null;
                } else if (var7 == Walker.Status.ARRIVED) {
                    Walker.halt();
                    Miner.Target var3 = bestInReach(var0, var1);
                    if (var3 == null) {
                        skip.put(walkTarget, System.currentTimeMillis() + 30000L);
                    }

                    walkTarget = null;
                    phase = Miner.Phase.PICK;
                }
            }
        }
    }

    private static void broke(BlockPos var0, int var1, int var2, int var3, boolean var4) {
        mined++;
        minedKind[var1]++;
        if (var1 == 3) {
            titaniumMined++;
        }

        skipOnce.clear();
        if (var2 == 3) {
            skipOnce.add(var0.immutable());
        }

        if (var3 > 0) {
            int var5 = var1 + (var4 ? 5 : 0);
            double var6 = Math.max(0.2, 1.0 / (tookN[var5] + 1));
            took[var5] = tookN[var5] == 0 ? var3 : took[var5] + (var3 - took[var5]) * var6;
            tookN[var5]++;
        }
    }

    private static void checkLeft(Minecraft var0, long var1) {
        if (!left.isEmpty()) {
            Iterator var3 = left.entrySet().iterator();

            while (var3.hasNext()) {
                Entry var4 = (Entry)var3.next();
                Miner.Left var5 = (Miner.Left)var4.getValue();
                BlockState var6 = var0.level.getBlockState((BlockPos)var4.getKey());
                int var7 = kind(var6);
                if (var7 != var5.kind || var6.getBlock() != var5.block) {
                    broke((BlockPos)var4.getKey(), var5.kind, var7, 0, var5.msb);
                    var3.remove();
                } else if (var1 > var5.until) {
                    int var8 = var5.kind + (var5.msb ? 5 : 0);
                    took[var8]++;
                    if (again == null) {
                        again = (BlockPos)var4.getKey();
                    }

                    var3.remove();
                }
            }
        }
    }

    private static void checkPending(Minecraft var0, long var1) {
        if (!pending.isEmpty()) {
            Iterator var3 = pending.entrySet().iterator();

            while (var3.hasNext()) {
                Entry var4 = (Entry)var3.next();
                Miner.Pending var5 = (Miner.Pending)var4.getValue();
                BlockState var6 = var0.level.getBlockState((BlockPos)var4.getKey());
                if (kind(var6) == var5.kind && var6.getBlock() == var5.block) {
                    if (again == null) {
                        again = (BlockPos)var4.getKey();
                    }

                    var3.remove();
                } else if (var1 > var5.until) {
                    broke((BlockPos)var4.getKey(), var5.kind, kind(var6), var5.ticks, var5.msb);
                    var3.remove();
                }
            }
        }
    }

    public static int glideTicks() {
        return !(tps < 17.5) && pingMs() <= 350 ? Math.max(0, (int)Math.round(pingMs() * tps / 1000.0) + cfg().glideOffset) : 0;
    }

    public static int pingMs() {
        return Ping.ms();
    }

    public static double tps() {
        return tps;
    }

    public static void onServerTime(long var0) {
        long var2 = System.currentTimeMillis();
        if (lastTimeMs > 0L && var2 - lastTimeMs > 400L && var0 > lastTimeGame) {
            double var4 = Math.clamp((var0 - lastTimeGame) * 1000.0 / (var2 - lastTimeMs), 0.0, 20.0);
            tps = tps + (var4 - tps) * 0.3;
        }

        lastTimeGame = var0;
        lastTimeMs = var2;
    }

    private static void msb(Minecraft var0, LocalPlayer var1, long var2) {
        attack(var0, false);
        status = "Using Mining Speed Boost";
        msbTicks++;
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        if (msbStep == 0 && msbTicks >= 4 + var4.nextInt(3)) {
            PlayerActions.useHeldItem(var0, var1);
            msbReadyAt = var2 + 60000L;
            msbStep = 1;
            msbTicks = 0;
        } else if (msbStep == 1 && msbTicks >= 4 + var4.nextInt(3)) {
            phase = target != null && kind(var0.level.getBlockState(target)) == targetKind ? Miner.Phase.MINE : Miner.Phase.PICK;
            heldTicks = 0;
            if (phase == Miner.Phase.MINE) {
                status = "Mining " + name(targetKind);
            }
        }
    }

    public static void onParticle(ParticleOptions var0, double var1, double var3, double var5) {
        if (running && cfg().precision && phase == Miner.Phase.MINE && target != null && heldTicks > 0 && var0.getType() == ParticleTypes.CRIT) {
            Vec3 var7 = new Vec3(var1, var3, var5);
            AABB var8 = new AABB(target);
            if (var8.inflate(0.35).contains(var7)) {
                Direction var9 = aimFace;
                double var10 = Double.MAX_VALUE;
                Vec3 var12 = Vec3.atCenterOf(target);

                for (Direction var16 : Direction.values()) {
                    double var17 = Math.abs(var7.subtract(var12).dot(Vec3.atLowerCornerOf(var16.getUnitVec3i())) - 0.5);
                    if (var7.subtract(var12).dot(Vec3.atLowerCornerOf(var16.getUnitVec3i())) > 0.0 && var17 < var10) {
                        var10 = var17;
                        var9 = var16;
                    }
                }

                Vec3 var19 = Vec3.atLowerCornerOf(var9.getUnitVec3i());
                double var20 = 0.08;
                Vec3 var21 = new Vec3(
                    Math.clamp(var7.x, var8.minX + var20, var8.maxX - var20),
                    Math.clamp(var7.y, var8.minY + var20, var8.maxY - var20),
                    Math.clamp(var7.z, var8.minZ + var20, var8.maxZ - var20)
                );
                Vec3 var23 = var12.add(var19.scale(0.499));
                var21 = var21.add(var19.scale(var23.subtract(var21).dot(var19)));
                LocalPlayer var18 = Minecraft.getInstance().player;
                if (var18 != null && seen(Minecraft.getInstance(), var18, target, var21)) {
                    aim = var21;
                    aimFace = var9;
                    precisionAim = true;
                }
            }
        }
    }

    private static Miner.Target bestInReach(Minecraft var0, LocalPlayer var1) {
        Vec3 var2 = var1.getEyePosition();
        double var3 = mineReach(var1);
        int var5 = (int)Math.ceil(var3) + 1;
        BlockPos var6 = BlockPos.containing(var2);
        ArrayList<Object[]> var7 = new ArrayList<>();
        MutableBlockPos var8 = new MutableBlockPos();

        for (int var9 = -var5; var9 <= var5; var9++) {
            for (int var10 = -var5; var10 <= var5; var10++) {
                for (int var11 = -var5; var11 <= var5; var11++) {
                    var8.set(var6.getX() + var9, var6.getY() + var10, var6.getZ() + var11);
                    int var12 = kind(var0.level.getBlockState(var8));
                    if (var12 >= 0
                        && allow.test(var12)
                        && !skip.containsKey(var8)
                        && !left.containsKey(var8)
                        && !skipOnce.contains(var8)
                        && !(Vec3.atCenterOf(var8).distanceTo(var2) > var3 + 0.8)) {
                        float[] var13 = Rotator.anglesTo(var2, Vec3.atCenterOf(var8));
                        double var14 = Math.hypot(wrap(var13[0] - var1.getYRot()), var13[1] - var1.getXRot());
                        var7.add(new Object[]{var8.immutable(), var12, (double)rank(var12, var0.level.getBlockState(var8)) * cfg().priorityTurn + var14});
                    }
                }
            }
        }

        var7.sort((var0x, var1x) -> Double.compare((Double)var0x[2], (Double)var1x[2]));
        int var16 = 0;

        for (Object[] var18 : var7) {
            Miner.Target var19 = visible(var0, var1, (BlockPos)var18[0], (Integer)var18[1]);
            if (var19 != null) {
                return var19;
            }

            if (++var16 > 25) {
                break;
            }
        }

        return null;
    }

    private static Miner.Target visible(Minecraft var0, LocalPlayer var1, BlockPos var2, int var3) {
        Vec3 var4 = var1.getEyePosition();
        double var5 = mineReach(var1);
        ModConfig.MineProfile var7 = learned();
        double var8 = var7 != null ? var7.spread : 0.18;
        Vec3 var10 = Vec3.atCenterOf(var2);
        ArrayList<Direction> var11 = new ArrayList<>(List.of(Direction.values()));
        var11.sort((var2x, var3x) -> Double.compare(faceDist(var4, var10, var3x), faceDist(var4, var10, var2x)));

        for (Direction var13 : var11) {
            Vec3 var14 = Vec3.atLowerCornerOf(var13.getUnitVec3i());
            Vec3 var15 = var10.add(var14.scale(0.5));
            if (!(var4.subtract(var15).dot(var14) <= 0.05)) {
                BlockPos var16 = var2.relative(var13);
                if (!var0.level.getBlockState(var16).isCollisionShapeFullBlock(var0.level, var16)) {
                    for (int var17 = 0; var17 < 4; var17++) {
                        Vec3 var18 = nudge(var15, var13, var17 == 0 ? var8 : var8 * 0.5);
                        if (!(var18.distanceTo(var4) > var5)) {
                            BlockHitResult var19 = var0.level
                                .clip(
                                    new ClipContext(
                                        var4, var18.subtract(var14.scale(0.02)), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1
                                    )
                                );
                            if (var19.getType() == Type.BLOCK && var19.getBlockPos().equals(var2)) {
                                float[] var20 = Rotator.anglesTo(var4, var18);
                                return new Miner.Target(var2, var3, var18, var13, var20[0], var20[1]);
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    private static boolean seen(Minecraft var0, LocalPlayer var1, BlockPos var2, Vec3 var3) {
        Vec3 var4 = var1.getEyePosition();
        if (var3.distanceTo(var4) > var1.blockInteractionRange()) {
            return false;
        } else {
            Vec3 var5 = var3.add(var3.subtract(var4).normalize().scale(0.05));
            BlockHitResult var6 = var0.level.clip(new ClipContext(var4, var5, net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var1));
            return var6.getType() == Type.BLOCK && var6.getBlockPos().equals(var2);
        }
    }

    private static double faceDist(Vec3 var0, Vec3 var1, Direction var2) {
        return var0.subtract(var1).dot(Vec3.atLowerCornerOf(var2.getUnitVec3i()));
    }

    private static Vec3 nudge(Vec3 var0, Direction var1, double var2) {
        ThreadLocalRandom var4 = ThreadLocalRandom.current();
        Vec3 var5 = Vec3.atLowerCornerOf(var1.getUnitVec3i());
        Vec3 var6 = Vec3.atCenterOf(BlockPos.containing(var0.subtract(var5.scale(0.25))));
        double var7 = var0.x;
        double var9 = var0.y;
        double var11 = var0.z;
        if (var1.getAxis() != Axis.X) {
            var7 = Math.clamp(var7 + var4.nextGaussian() * var2, var6.x - 0.38, var6.x + 0.38);
        }

        if (var1.getAxis() != Axis.Y) {
            var9 = Math.clamp(var9 + var4.nextGaussian() * var2, var6.y - 0.38, var6.y + 0.38);
        }

        if (var1.getAxis() != Axis.Z) {
            var11 = Math.clamp(var11 + var4.nextGaussian() * var2, var6.z - 0.38, var6.z + 0.38);
        }

        return new Vec3(var7, var9, var11);
    }

    private static BlockPos findFar(Minecraft var0, LocalPlayer var1) {
        int var2 = cfg().scanRange;
        BlockPos var3 = var1.blockPosition();
        BlockPos var4 = null;
        double var5 = Double.MAX_VALUE;
        MutableBlockPos var7 = new MutableBlockPos();

        for (int var8 = -var2; var8 <= var2; var8++) {
            for (int var9 = -var2; var9 <= var2; var9++) {
                if (var8 * var8 + var9 * var9 <= var2 * var2) {
                    for (int var10 = -12; var10 <= 12; var10++) {
                        var7.set(var3.getX() + var8, var3.getY() + var10, var3.getZ() + var9);
                        int var11 = kind(var0.level.getBlockState(var7));
                        if (var11 >= 0
                            && allow.test(var11)
                            && !skip.containsKey(var7)
                            && exposed(var0, var7)
                            && (anchor == null || !(var7.distSqr(anchor) > anchorR * anchorR))) {
                            double var12 = Math.sqrt(var8 * var8 + var10 * var10 * 2 + var9 * var9) + rank(var11, var0.level.getBlockState(var7)) * 3;
                            if (var12 < var5) {
                                var5 = var12;
                                var4 = var7.immutable();
                            }
                        }
                    }
                }
            }
        }

        return var4;
    }

    private static BlockPos findBetter(Minecraft var0, LocalPlayer var1, int var2) {
        if (var2 <= 0) {
            return null;
        } else {
            Vec3 var3 = var1.getEyePosition();
            BlockPos var4 = var1.blockPosition();
            BlockPos var5 = null;
            double var6 = Double.MAX_VALUE;
            MutableBlockPos var8 = new MutableBlockPos();

            for (int var9 = -8; var9 <= 8; var9++) {
                for (int var10 = -8; var10 <= 8; var10++) {
                    for (int var11 = -3; var11 <= 5; var11++) {
                        var8.set(var4.getX() + var9, var4.getY() + var11, var4.getZ() + var10);
                        BlockState var12 = var0.level.getBlockState(var8);
                        int var13 = kind(var12);
                        int var14 = var13 < 0 ? 99 : rank(var13, var12);
                        if (var13 >= 0
                            && allow.test(var13)
                            && var14 < var2
                            && var14 <= (mode == Miner.Mode.CUSTOM ? 0 : 1)
                            && !skip.containsKey(var8)
                            && !left.containsKey(var8)
                            && !pending.containsKey(var8)
                            && !skipOnce.contains(var8)
                            && (anchor == null || !(var8.distSqr(anchor) > anchorR * anchorR))) {
                            double var15 = Vec3.atCenterOf(var8).distanceTo(var3);
                            if (!(var15 > 9.0) && exposed(var0, var8)) {
                                var15 += rank(var13, var12) * 1.5;
                                if (var15 < var6) {
                                    var6 = var15;
                                    var5 = var8.immutable();
                                }
                            }
                        }
                    }
                }
            }

            return var5;
        }
    }

    private static boolean exposed(Minecraft var0, BlockPos var1) {
        for (Direction var5 : Direction.values()) {
            BlockPos var6 = var1.relative(var5);
            if (var0.level.getBlockState(var6).getCollisionShape(var0.level, var6).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    private static boolean onTarget(Minecraft var0) {
        return var0.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && var1.getBlockPos().equals(target);
    }

    /** Blocks of this kind break in a tick or two (learned while mining): no pause, attack stays down, fast sweeps. */
    public static boolean insta(int kind) {
        if (!cfg().instaFast || kind < 0) {
            return false;
        }
        int i = kind + (msbActive() ? 5 : 0);
        if (i >= took.length) {
            return false;
        }
        return tookN[i] >= 2 && took[i] <= 2.5;
    }

    private static void turn(int kind, float yaw, float pitch) {
        if (insta(kind) && !precisionAim) {
            Rotator.sweepTo(yaw, pitch);
        } else {
            Rotator.lookAt(yaw, pitch, turnSpeed());
        }
    }

    private static boolean overOre(Minecraft var0) {
        return var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && kind(var0.level.getBlockState(var2.getBlockPos())) >= 0;
    }

    private static void holdIfOnOre(Minecraft var0) {
        boolean var1 = var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && kind(var0.level.getBlockState(var2.getBlockPos())) >= 0;
        attack(var0, var1);
    }

    private static void sneak(Minecraft var0, boolean var1) {
        if (var1 || sneakHeld) {
            PlayerActions.sneak(var0, var1);
            sneakHeld = var1;
        }
    }

    private static double mineReach(LocalPlayer var0) {
        double var1 = var0.blockInteractionRange() - 0.25;
        return cfg().moveCloser ? Math.min(var1, cfg().closerRadius) : var1;
    }

    private static void attack(Minecraft var0, boolean var1) {
        if (var1 != attackHeld || var1) {
            var0.options.keyAttack.setDown(var1);
            attackHeld = var1;
        }
    }

    public static float turnSpeed() {
        ModConfig.MineProfile var0 = learned();
        if (var0 == null) {
            return 1.0F;
        } else {
            ModConfig.Profile var1 = Rotator.learned();
            double var2 = var1 != null ? var1.b : 115.0;
            return (float)Math.clamp(var2 / Math.max(20.0, var0.b), 0.5, 2.0);
        }
    }

    private static String name(int var0) {
        if (var0 == 4) {
            return targetBlock != null ? targetBlock.getName().getString() : "block";
        } else {
            return var0 == 3 ? "titanium" : (var0 < 0 ? "mithril" : COLOURS[var0].toLowerCase() + " mithril");
        }
    }

    private static float wrap(float var0) {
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
        if (running) {
            if (phase == Miner.Phase.MINE && target != null) {
                Gizmos.cuboid(target, GizmoStyle.strokeAndFill(-9508952, 2.0F, 544139176));
            } else if (phase == Miner.Phase.WALK && walkTarget != null) {
                Gizmos.cuboid(walkTarget, GizmoStyle.stroke(-340971, 2.0F));
            }
        }
    }

    public static ModConfig.MineProfile learned() {
        if (!cfg().learn) {
            return null;
        } else {
            ModConfig.MineProfile var0 = profile(false);
            return var0 != null && var0.samples >= 10 ? var0 : null;
        }
    }

    public static ModConfig.MineProfile profile(boolean var0) {
        String var1 = Rotator.profileName();
        ModConfig.MineProfile var2 = cfg().profiles.get(var1);
        if (var2 == null && var0) {
            var2 = new ModConfig.MineProfile();
            cfg().profiles.put(var1, var2);
        }

        return var2;
    }

    private static void learnTick(Minecraft var0, LocalPlayer var1) {
        long var2 = System.currentTimeMillis();
        float var4 = var1.getYRot();
        float var5 = var1.getXRot();
        float var6 = (float)Math.hypot(wrap(var4 - lYaw), var5 - lPitch);
        lYaw = var4;
        lPitch = var5;
        if (var0.gui.screen() != null) {
            lMining = null;
            lBrokeAt = 0L;
        } else {
            if (lMining != null && kind(var0.level.getBlockState(lMining)) != lKind) {
                if (lHoldTicks >= 3) {
                    lBrokeAt = var2;
                    lTurnAt = 0L;
                    lBrokeYaw = var4;
                    lBrokePitch = var5;
                }

                lMining = null;
            }

            if (lBrokeAt > 0L && lTurnAt == 0L && var6 > 0.3F) {
                lTurnAt = var2 - 25L;
            }

            if (lBrokeAt > 0L && var2 - lBrokeAt > 3000L) {
                lBrokeAt = 0L;
            }

            boolean var7 = var0.options.keyAttack.isDown();
            BlockPos var8 = var0.hitResult instanceof BlockHitResult var9 && var9.getType() == Type.BLOCK ? var9.getBlockPos() : null;
            int var21 = var8 == null ? -1 : kind(var0.level.getBlockState(var8));
            if (var7 && var21 >= 0) {
                if (!var8.equals(lMining)) {
                    if (lBrokeAt > 0L && lTurnAt > 0L) {
                        double var22 = Math.hypot(wrap(var4 - lBrokeYaw), var5 - lBrokePitch);
                        double var12 = lTurnAt - lBrokeAt;
                        double var14 = var2 - lTurnAt;
                        BlockHitResult var16 = (BlockHitResult)var0.hitResult;
                        Vec3 var17 = Vec3.atLowerCornerOf(var16.getDirection().getUnitVec3i());
                        Vec3 var18 = Vec3.atCenterOf(var8).add(var17.scale(0.5));
                        double var19 = var16.getLocation().distanceTo(var18);
                        learnSwitch(var12, var22, var14, var19);
                    }

                    lBrokeAt = 0L;
                    lMining = var8.immutable();
                    lKind = var21;
                    lHoldTicks = 0;
                } else {
                    lHoldTicks++;
                    if (var6 < 3.0F) {
                        lDriftSum += var6;
                        lDriftN++;
                    }
                }
            } else if (lMining != null && !var7) {
                lMining = null;
            }
        }
    }

    private static void learnSwitch(double var0, double var2, double var4, double var6) {
        if (!(var0 < 0.0) && !(var0 > 1500.0) && !(var4 < 30.0) && !(var4 > 1200.0)) {
            ModConfig.MineProfile var8 = profile(true);
            double var9 = Math.max(0.05, 1.0 / (var8.samples + 1));
            double var11 = Math.abs(var0 - var8.switchMs);
            var8.switchMs = var8.switchMs + (var0 - var8.switchMs) * var9;
            var8.switchSd = var8.switchSd + (Math.clamp(var11, 10.0, 400.0) - var8.switchSd) * var9;
            if (var2 > 2.0 && var2 < 90.0) {
                double var13 = Math.clamp((var4 - 70.0) / (Math.log(1.0 + var2 / 4.0) / Math.log(2.0)), 25.0, 400.0);
                var8.b = var8.b + (var13 - var8.b) * var9;
            }

            var8.spread = var8.spread + (Math.clamp(var6 * 0.8, 0.02, 0.38) - var8.spread) * var9;
            if (lDriftN > 10) {
                var8.drift = var8.drift + (Math.clamp(lDriftSum / lDriftN, 0.0, 1.0) - var8.drift) * var9;
                lDriftSum = 0.0;
                lDriftN = 0;
            }

            var8.samples++;
            if (var8.samples % 10 == 0) {
                ModConfig.get().save();
            }
        }
    }

    private record Left(int kind, Block block, long startTick, boolean msb, long until) {
    }

    public static enum Mode {
        MITHRIL,
        CUSTOM;
    }

    private record Pending(int kind, Block block, int ticks, boolean msb, long until) {
    }

    private static enum Phase {
        PICK,
        WAIT,
        MINE,
        WALK,
        IDLE,
        MSB;
    }

    private record Target(BlockPos pos, int kind, Vec3 aim, Direction face, float yaw, float pitch) {
    }
}
