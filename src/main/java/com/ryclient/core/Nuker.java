package com.ryclient.core;

import com.ryclient.fish.config.ModConfig;
import com.ryclient.foraging.Forager;
import com.ryclient.mining.Miner;
import com.ryclient.pathfinding.SilentAim;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Block nuker shared by the mining macros (Miner, Forager), built the way RDBT's nuker works.
 *
 * Each tick it takes one wanted block in reach and sends "start breaking" for it straight to the server, on the
 * side nearest your eyes, then swings (Hypixel counts the swings). Instamine blocks are fire and forget: a new block
 * every tick. Other blocks get swung at until they change, then it moves on.
 *
 * NUKER: no aim at all, reach only, through walls too.
 * NO_ROTATE: the server is told you look at the block first (your camera doesn't move), the server aim turns a
 *   limited amount per tick, and a block is only hit once that aim really reaches it, so never through walls.
 *
 * While the nuker owns the tick the macro does nothing else: no walking, no teleports, no camera turns. With
 * "Move while nuking" off you just stand there. With it on, the macro gets the tick back whenever nothing is in reach,
 * and the fake server aim is dropped first, so its walking and AOTV use your real rotation.
 */
public final class Nuker {
    public static final int OFF = 0;
    public static final int NO_ROTATE = 1;
    public static final int NUKER = 2;
    public static final String[] MODES = {"Off", "No rotate", "Nuker"};

    /** The camera was turned onto the slow block being broken. */
    private static boolean looking;

    private static boolean lookSlow() {
        ModConfig c = ModConfig.get();
        return Forager.running() ? c.forage.nukeLook : c.mining.nukeLook;
    }

    /** The real camera is being turned onto a slow block (the macro shouldn't steer it for walking meanwhile). */
    public static boolean looking() {
        return looking && breaking != null;
    }

    /** Give up on a non-instamine block after this many ticks of swinging. */
    private static final int GIVE_UP = 60;

    private static long tick;
    /** Blocks hit recently: not picked again until this tick. */
    private static final Map<BlockPos, Long> recent = new HashMap<>();
    private static BlockPos breaking;
    private static BlockState breakingState;
    private static int breakingTicks;
    /** No rotate: the block being aimed at, not hit yet. */
    private static BlockPos aiming;
    private static int aimTicks;
    private static int mined;
    /** The nuker told SilentAim where to look. */
    private static boolean aimed;
    public static String status = "";

    private Nuker() {
    }

    /** The mode of whichever mining macro is running right now. */
    public static int mode() {
        ModConfig c = ModConfig.get();
        if (Miner.running()) {
            return c.mining.nuke;
        }
        if (Forager.running()) {
            return c.forage.nuke;
        }
        return OFF;
    }

    public static boolean on() {
        return mode() != OFF;
    }

    /** SilentAim is wanted only while the nuker is actually aiming at something. */
    public static boolean silent() {
        return mode() == NO_ROTATE && (aiming != null || breaking != null || warpSilent);
    }

    /** Set by the mining travel while it etherwarps: with No rotate on, the warp is aimed server-side only too. */
    public static boolean warpSilent;

    /** Server aim turn limit per tick in No rotate mode, from the slider (0 = no limit). */
    private static float maxTurn() {
        ModConfig c = ModConfig.get();
        int v = Forager.running() ? c.forage.nukeTurn : c.mining.nukeTurn;
        return v <= 0 ? 180.0F : v;
    }

    public static int mined() {
        return mined;
    }

    /**
     * One nuker tick. Returns true if the nuker used this tick (the macro must do nothing else), false if the macro
     * should run as normal (nuker off, or nothing in reach and moving is allowed).
     *
     * @param want  which blocks to break
     * @param insta which of those break in one hit (no waiting)
     * @param move  whether the macro may move when nothing is in reach
     */
    public static boolean tick(Minecraft mc, BiPredicate<BlockPos, BlockState> want, Predicate<BlockState> insta, boolean move) {
        int mode = mode();
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (mode == OFF || p == null || level == null || mc.getConnection() == null) {
            if (breaking != null || aiming != null || aimed) {
                reset();
            }
            return false;
        }
        tick++;
        recent.values().removeIf(t -> t < tick);
        double reach = p.blockInteractionRange();

        // still working on a slow block: keep swinging until it changes
        if (breaking != null) {
            BlockState now = level.getBlockState(breaking);
            if (now != breakingState || !want.test(breaking, now)) {
                mined++;
                recent.put(breaking, tick + 10);
                breaking = null;
            } else if (++breakingTicks > GIVE_UP || !inReach(p, breaking, reach) || mode == NO_ROTATE && !aimedAt(mc, p, breaking)) {
                send(mc, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, breaking, nearestFace(p.getEyePosition(), breaking));
                recent.put(breaking, tick + 40);
                breaking = null;
            } else {
                if (mode == NO_ROTATE) {
                    SilentAim.look(p, SilentAim.yaw(p), SilentAim.pitch(p));
                }
                swing(p);
                status = "Nuking (" + breakingTicks + " ticks on this block)";
                return true;
            }
        }

        // No rotate: hit the block we turned to last tick once the sent aim really reaches it
        if (mode == NO_ROTATE && aiming != null) {
            BlockState s = level.getBlockState(aiming);
            if (!want.test(aiming, s) || !inReach(p, aiming, reach) || ++aimTicks > 12) {
                recent.put(aiming, tick + 20);
                aiming = null;
            } else if (aimedAt(mc, p, aiming)) {
                hitAimed(mc, p, level, aiming, s, want, insta, reach);
                return true;
            } else {
                turnTo(level, p, aiming);
                status = "Nuker: aiming";
                return true;
            }
        }

        Target t = pick(mc, p, level, want, reach, mode);
        if (t == null) {
            aiming = null;
            dropAim();
            if (move) {
                status = "";
                return false;
            }
            status = "Nuker: nothing in reach, standing still";
            return true;
        }

        if (mode == NUKER) {
            BlockState s = level.getBlockState(t.pos);
            start(mc, p, t.pos, nearestFace(p.getEyePosition(), t.pos), s, insta.test(s));
        } else if (aimedAt(mc, p, t.pos)) {
            // the server aim already reaches it: no need to turn first
            hitAimed(mc, p, level, t.pos, level.getBlockState(t.pos), want, insta, reach);
        } else {
            aiming = t.pos;
            aimTicks = 0;
            turnTo(level, p, t.pos);
            status = "Nuker: aiming";
        }
        return true;
    }

    /**
     * No rotate: the aim the server has right now reaches this block, so break it. For an instamine block the aim
     * starts moving to the next block in this same tick (it only reaches the server with the next movement packet),
     * so every tick hits one block and aims at the next: a block a tick.
     */
    private static void hitAimed(Minecraft mc, LocalPlayer p, ClientLevel level, BlockPos pos, BlockState s,
                                 BiPredicate<BlockPos, BlockState> want, Predicate<BlockState> insta, double reach) {
        BlockHitResult h = (BlockHitResult) SilentAim.blockHit(mc, p);
        boolean quick = insta.test(s);
        start(mc, p, pos, h.getDirection(), s, quick);
        aiming = null;
        if (!quick) {
            return;
        }
        Target next = pick(mc, p, level, want, reach, NO_ROTATE);
        if (next != null) {
            aiming = next.pos;
            aimTicks = 0;
            turnTo(level, p, next.pos);
        }
    }

    private static void start(Minecraft mc, LocalPlayer p, BlockPos pos, Direction face, BlockState s, boolean insta) {
        send(mc, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, face);
        swing(p);
        if (insta) {
            mined++;
            recent.put(pos.immutable(), tick + 20);
            status = "Nuking (instamine)";
        } else {
            breaking = pos.immutable();
            breakingState = s;
            breakingTicks = 0;
            status = "Nuking";
            // a block that takes a while: turn the real camera onto it (humanized) so it looks like it's mined by hand.
            // instamine blocks never turn the camera
            looking = lookSlow();
            if (looking) {
                float[] a = angles(p.getEyePosition(), Vec3.atCenterOf(pos));
                com.ryclient.rotation.Rotator.lookAt(a[0], a[1]);
            }
        }
    }

    private record Target(BlockPos pos, double score) {
    }

    private static Target pick(Minecraft mc, LocalPlayer p, ClientLevel level, BiPredicate<BlockPos, BlockState> want, double reach, int mode) {
        Vec3 eye = p.getEyePosition();
        int r = Mth.ceil(reach);
        BlockPos c = BlockPos.containing(eye);
        MutableBlockPos m = new MutableBlockPos();
        float yaw = SilentAim.yaw(p);
        float pitch = SilentAim.pitch(p);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (recent.containsKey(m)) {
                        continue;
                    }
                    BlockState s = level.getBlockState(m);
                    if (s.isAir() || !want.test(m, s)) {
                        continue;
                    }
                    double d = closestDist(eye, m);
                    if (d > reach) {
                        continue;
                    }
                    double score = d;
                    if (mode == NO_ROTATE) {
                        Vec3 v = visiblePoint(level, p, eye, m);
                        if (v == null) {
                            continue;
                        }
                        float[] a = angles(eye, v);
                        // turn as little as possible from the current server aim
                        score = Math.abs(Mth.wrapDegrees(a[0] - yaw)) + Math.abs(a[1] - pitch) * 1.2 + d * 3.0;
                    }
                    if (score < bestScore) {
                        bestScore = score;
                        best = m.immutable();
                    }
                }
            }
        }
        return best == null ? null : new Target(best, bestScore);
    }

    /** No rotate: move the server aim toward the block, at most the "Max turn per tick" slider per tick. */
    private static void turnTo(ClientLevel level, LocalPlayer p, BlockPos pos) {
        Vec3 eye = p.getEyePosition();
        Vec3 v = visiblePoint(level, p, eye, pos);
        float[] a = angles(eye, v == null ? Vec3.atCenterOf(pos) : v);
        float y0 = SilentAim.yaw(p);
        float p0 = SilentAim.pitch(p);
        float max = maxTurn();
        float dy = Mth.clamp(Mth.wrapDegrees(a[0] - y0), -max, max);
        float dp = Mth.clamp(a[1] - p0, -max, max);
        SilentAim.look(p, y0 + dy, p0 + dp);
        aimed = true;
    }

    /** The angle actually sent to the server last tick reaches this block. */
    private static boolean aimedAt(Minecraft mc, LocalPlayer p, BlockPos pos) {
        if (!SilentAim.using()) {
            return false;
        }
        HitResult h = SilentAim.blockHit(mc, p);
        return h instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(pos);
    }

    /** A point on the block a straight line from the eye reaches without anything in the way, or null. */
    private static Vec3 visiblePoint(net.minecraft.world.level.Level level, LocalPlayer p, Vec3 eye, BlockPos pos) {
        Vec3 centre = Vec3.atCenterOf(pos);
        Vec3[] tries = new Vec3[7];
        tries[0] = centre;
        int i = 1;
        for (Direction d : Direction.values()) {
            tries[i++] = centre.add(Vec3.atLowerCornerOf(d.getUnitVec3i()).scale(0.45));
        }
        for (Vec3 v : tries) {
            Vec3 end = eye.add(v.subtract(eye).scale(1.02));
            BlockHitResult h = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            if (h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(pos)) {
                return h.getLocation();
            }
        }
        return null;
    }

    private static float[] angles(Vec3 eye, Vec3 v) {
        double dx = v.x - eye.x;
        double dy = v.y - eye.y;
        double dz = v.z - eye.z;
        float yaw = (float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        return new float[]{yaw, pitch};
    }

    private static double closestDist(Vec3 eye, BlockPos pos) {
        double x = Math.clamp(eye.x, pos.getX(), pos.getX() + 1.0);
        double y = Math.clamp(eye.y, pos.getY(), pos.getY() + 1.0);
        double z = Math.clamp(eye.z, pos.getZ(), pos.getZ() + 1.0);
        return eye.distanceTo(new Vec3(x, y, z));
    }

    private static boolean inReach(LocalPlayer p, BlockPos pos, double reach) {
        return closestDist(p.getEyePosition(), pos) <= reach;
    }

    /** Sends the block action the same way the game does (with a prediction sequence number). */
    private static void send(Minecraft mc, ServerboundPlayerActionPacket.Action action, BlockPos pos, Direction face) {
        if (mc.level == null || mc.getConnection() == null) {
            return;
        }
        try (BlockStatePredictionHandler h = ((com.ryclient.mixin.ClientLevelAccessor) mc.level).ryclient$predictions().startPredicting()) {
            mc.getConnection().send(new ServerboundPlayerActionPacket(action, pos.immutable(), face, h.currentSequence()));
        }
    }

    private static void swing(LocalPlayer p) {
        p.swing(InteractionHand.MAIN_HAND, p.getMainHandItem().getAttackAnimation(), false);
    }

    /** Call when the macro stops. */
    public static void stop(Minecraft mc) {
        if (breaking != null) {
            send(mc, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, breaking, Direction.UP);
        }
        reset();
    }

    private static void reset() {
        looking = false;
        breaking = null;
        aiming = null;
        recent.clear();
        status = "";
        dropAim();
    }

    /** Hand the real rotation back (only if the nuker was the one aiming). */
    private static void dropAim() {
        if (aimed) {
            SilentAim.stop();
            aimed = false;
        }
    }

    public static Direction nearestFace(Vec3 eye, BlockPos pos) {
        Vec3 c = Vec3.atCenterOf(pos);
        Direction best = Direction.UP;
        double bd = Double.MAX_VALUE;
        for (Direction d : Direction.values()) {
            double dist = c.add(Vec3.atLowerCornerOf(d.getUnitVec3i()).scale(0.5)).distanceToSqr(eye);
            if (dist < bd) {
                bd = dist;
                best = d;
            }
        }
        return best;
    }
}
