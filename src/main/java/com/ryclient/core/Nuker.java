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

/** Shared mining and foraging dispatcher. Mode 2 is an independent implementation
 * of Meteor-style block selection using vanilla game mode controls. */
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
        return looking && (breaking != null || active != null || highlight != null);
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
        if (mode != previousMode || world.get() != level || mc.gameMode == null || p == null || mc.getConnection() == null) {
            if (world.get() == level && level != null && p != null && mc.getConnection()!=null) stop(mc);
            else reset();
            previousMode=mode;
            world=new java.lang.ref.WeakReference<>(level);
        }
        if (mc.gameMode == null || mode == OFF || p == null || level == null || mc.getConnection() == null) {
            if (breaking != null || aiming != null || aimed) {
                reset();
            }
            return false;
        }
        tick++;
        recent.values().removeIf(t -> t < tick);
        double reach = p.blockInteractionRange();

        if (mode == NUKER) return meteor(mc, p, level, want, move, reach);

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

        if (aimedAt(mc, p, t.pos)) {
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
                    if (closestDist(eye,m)>reach || recent.containsKey(m)) {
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
                        if(d*3.0>=bestScore)continue;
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
    private static final Direction[] FACES=Direction.values();
    private static Vec3 visiblePoint(net.minecraft.world.level.Level level, LocalPlayer p, Vec3 eye, BlockPos pos) {
        Vec3 centre = Vec3.atCenterOf(pos);
        for(int i=-1;i<FACES.length;i++){
            Vec3 v=centre;
            if(i>=0){
                Direction side=FACES[i];
                v=centre.add(side.getStepX()*.45,side.getStepY()*.45,side.getStepZ()*.45);
            }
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
        return Math.sqrt(eye.distanceToSqr(x,y,z));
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
        if (active!=null && mc.gameMode!=null && mc.player!=null && mc.level==world.get() && mc.getConnection()!=null)
            mc.gameMode.stopDestroyBlock();
        if (breaking != null) {
            send(mc, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, breaking, Direction.UP);
        }
        reset();
    }

    private static void reset() {
        active=null;
        flashes.clear();
        highlight=null;
        world.clear();
        previousMode=OFF;
        resume=0;
        activeTicks=0;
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
    private static final java.util.Map<BlockPos,Long> flashes=new java.util.LinkedHashMap<>();
    private static BlockPos highlight;
    private static String lastIds;
    private static final java.util.Set<String> allowedIds=new java.util.HashSet<>();

    public static boolean permitted(ModConfig.MeteorOptions c,String id){
        if(c==null || c.listMode==0)return true;
        String raw=c.ids==null?"":c.ids;
        if(!raw.equals(lastIds)){
            allowedIds.clear();
            for(String token:raw.toLowerCase(java.util.Locale.ROOT).split("[,\\s]+")){
                if(!token.isEmpty())allowedIds.add(token.contains(":")?token:"minecraft:"+token);
            }
            lastIds=raw;
        }
        return allowedIds.contains(id)==(c.listMode==1);
    }

    private static void flash(BlockPos p){
        flashes.remove(p);
        flashes.put(p,tick);
        if(flashes.size()>24)flashes.remove(flashes.keySet().iterator().next());
    }

    public static void drawTargets(){
        if(mode()!=NUKER || Minecraft.getInstance().level!=world.get() || Minecraft.getInstance().gui.screen()!=null)return;
        var cfg=ModConfig.get();
        var c=Forager.running()?cfg.forage.meteor:cfg.mining.meteor;
        if(c==null || c.lowLoad)return;
        int rgb=com.ryclient.gui.Theme.hsv(c.hue,.65f,1f)&0xffffff;
        int drawn=0;
        if(c.animate)for(var entry:flashes.entrySet()){
            if(drawn++>=24)break;
            float fade=1f-(tick-entry.getValue())/(float)Math.max(1,c.duration);
            if(fade>0)net.minecraft.gizmos.Gizmos.cuboid(entry.getKey(),
                net.minecraft.gizmos.GizmoStyle.strokeAndFill(((int)(180*fade)<<24)|rgb,1.5f,((int)(70*fade)<<24)|rgb));
        }
        if(c.outline && highlight!=null)net.minecraft.gizmos.Gizmos.cuboid(highlight,
            net.minecraft.gizmos.GizmoStyle.stroke(0xff000000|rgb,2f));
    }

    private static int previousMode, activeTicks;
    private static java.lang.ref.WeakReference<ClientLevel> world=new java.lang.ref.WeakReference<>(null);
    private static BlockPos active;
    private static long resume;

    public static boolean inside(ModConfig.MeteorOptions c,int x,int y,int z,int fx,int fz,double distanceSq,double relativeY,float hardness) {
        if (hardness<0 || c.mode==1 && relativeY<0 || c.mode==2 && hardness!=0) return false;
        int r=Math.clamp(c.range,1,6);
        if(c.shape==0)return distanceSq<=r*r;
        if(c.shape==1)return Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)))<r;
        int forward=x*fx+z*fz, right=z*fx-x*fz;
        return forward>=-c.back && forward<=c.forward && right>=-c.left && right<=c.right
            && y>=-c.down && y<=c.up;
    }

    public static double rank(int sort,double d,int y) {
        return switch(sort){case 0 -> 0; case 2 -> -d; case 3 -> -1000.0*y+d; default -> d;};
    }

    // Keep only the next batch, preserving scan order for equal ranks.
    static final class Batch {
        final BlockPos[] positions=new BlockPos[8];
        final double[] scores=new double[8];
        int size;
        void offer(BlockPos p,double score,int limit){
            int i=size;
            if(i==limit && score>=scores[i-1])return;
            while(i>0 && scores[i-1]>score){
                if(i<limit){positions[i]=positions[i-1];scores[i]=scores[i-1];}
                i--;
            }
            positions[i]=p.immutable();
            scores[i]=score;
            if(size<limit)size++;
        }
    }
    private static final Batch nextBatch=new Batch();

    private static boolean eligible(ClientLevel level,LocalPlayer p,BlockPos pos,ModConfig.MeteorOptions c,
            BiPredicate<BlockPos,BlockState> want){
        if(recent.containsKey(pos)||!level.hasChunkAt(pos))return false;
        BlockState state=level.getBlockState(pos);
        if(state.isAir() || !want.test(pos,state))return false;
        if(c.listMode!=0 && !permitted(c,net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()))return false;
        if(c.suitable && state.requiresCorrectToolForDrops() && !p.getMainHandItem().isCorrectToolForDrops(state))return false;
        float hardness=state.getDestroySpeed(level,pos);
        return (hardness>=0 || p.isCreative()) && (c.mode!=2 || hardness==0) && !state.getShape(level,pos).isEmpty();
    }

    private static boolean meteor(Minecraft mc, LocalPlayer p, ClientLevel level,
            BiPredicate<BlockPos,BlockState> want, boolean move, double reach) {
        var config=ModConfig.get();
        var c=Forager.running()?config.forage.meteor:config.mining.meteor;
        if(c==null)c=new ModConfig.MeteorOptions();
        int duration=Math.clamp(c.duration,1,40);
        flashes.values().removeIf(t->tick-t>=duration);
        highlight=null;
        if(active==null)looking=false;
        if(active!=null && c.packets){
            mc.gameMode.stopDestroyBlock();
            active=null;
            looking=false;
        }
        if(tick<resume){status="Nuker: delay";return true;}
        BlockPos origin=p.blockPosition();
        Vec3 feet=p.position(), eye=p.getEyePosition();
        Direction facing=p.getDirection();
        int r=Math.min(8,(int)Math.ceil(reach)+2);
        int limit=c.lowLoad || c.rotate?1:Math.clamp(c.limit,1,8);
        Batch batch=nextBatch;
        batch.size=0;
        int fx=facing.getStepX(),fz=facing.getStepZ();
        // Continuing a slow block does not require scanning its neighbors.
        if(active!=null){
            BlockPos old=active;
            if(++activeTicks<=200 && inReach(p,old,reach)
                    && inside(c,old.getX()-origin.getX(),old.getY()-origin.getY(),old.getZ()-origin.getZ(),
                        fx,fz,feet.distanceToSqr(Vec3.atCenterOf(old)),old.getY()+.5-feet.y,0)
                    && eligible(level,p,old,c,want)){
                batch.offer(old,0,limit);
            }else{
                mc.gameMode.stopDestroyBlock();
                if(level.getBlockState(old).isAir())mined++;
                else recent.put(old,tick+15);
                active=null;
                looking=false;
            }
        }
        if(batch.size==0){
            int radius=Math.clamp(c.range,1,6);
            int span=c.shape==0?radius:c.shape==1?radius-1:6;
            int edge=Math.min(span,r);
            MutableBlockPos cursor=new MutableBlockPos();
            scan: for(int z=-edge;z<=edge;z++)for(int y=-edge;y<=edge;y++)for(int x=-edge;x<=edge;x++){
                int bx=origin.getX()+x, by=origin.getY()+y, bz=origin.getZ()+z;
                double distance=feet.distanceToSqr(bx+.5,by+.5,bz+.5);
                if(!inside(c,x,y,z,fx,fz,distance,by+.5-feet.y,0))continue;
                double score=rank(c.sort,distance,by);
                if(batch.size==limit && score>=batch.scores[limit-1])continue;
                cursor.set(bx,by,bz);
                if(closestDist(eye,cursor)>reach || !eligible(level,p,cursor,c,want))continue;
                batch.offer(cursor,score,limit);
                if(c.sort==0 && batch.size==limit)break scan;
            }
        }
        if(batch.size==0){
            status="Nuker: no targets";
            if(!move && c.lowLoad)resume=tick+3;
            return !move;
        }
        int count=0;
        for(int i=0;i<batch.size;i++){
            BlockPos pos=batch.positions[i];
            BlockState state=level.getBlockState(pos);
            if(state.isAir() || !want.test(pos,state))continue;
            boolean instant=p.isCreative() || state.getDestroySpeed(level,pos)==0 || state.getDestroyProgress(p,level,pos)>=1;
            Direction side=nearestFace(eye,pos);
            if(count==0)highlight=pos;
            if(c.rotate){
                float[] rotation=angles(eye,Vec3.atCenterOf(pos));
                com.ryclient.rotation.Rotator.lookAt(rotation[0],rotation[1]);
                looking=true;
                if(!com.ryclient.rotation.Rotator.near(5f)){
                    status="Nuker: rotating";
                    return true;
                }
            }
            if(c.packets){
                send(mc,ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,pos,side);
                send(mc,ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,pos,side);
                if(c.swing)swing(p);
                if(!c.lowLoad && c.animate)flash(pos);
                recent.put(pos,tick+5);
                count++;
                if(c.rotate || count>=Math.clamp(c.limit,1,8))break;
                continue;
            }
            boolean ok=active==null?mc.gameMode.startDestroyBlock(pos,side):mc.gameMode.continueDestroyBlock(pos,side);
            if(!ok){
                mc.gameMode.stopDestroyBlock();
                recent.put(pos,tick+10);
                active=null;
                looking=false;
                break;
            }
            if(c.swing)swing(p);
            if(!instant && level.getBlockState(pos)==state){
                if(active==null){
                    active=pos;
                    activeTicks=0;
                    looking=c.rotate || lookSlow();
                    if(looking){
                        float[] a=angles(eye,Vec3.atCenterOf(pos));
                        com.ryclient.rotation.Rotator.lookAt(a[0],a[1]);
                    }
                }
                status="Nuker: mining";
                return true;
            }
            active=null;
            looking=false;
            recent.put(pos,tick+5);
            mined++;
            count++;
            if(!c.lowLoad && c.animate)flash(pos);
            if(c.rotate || !instant || count>=Math.clamp(c.limit,1,8))break;
        }
        resume=tick+1+Math.clamp(c.delay,c.lowLoad?1:0,20);
        status="Nuker: "+count+" blocks";
        return true;
    }

}
