package com.ryclient.foraging;

import com.ryclient.core.Nuker;
import com.ryclient.foraging.Forager.*;
import com.ryclient.mining.TickGlide;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Aiming at and breaking logs; giving up on bad aims. */
public final class Chopper {
    private Chopper() {
    }

    static void owe(long var0) {
        if (Forager.logsHere && !Forager.foot.isEmpty()) {
            Forager.Owed var2 = null;

            for (Forager.Owed var4 : Forager.owed) {
                if (!Collections.disjoint(var4.feet, Forager.foot)) {
                    var2 = var4;
                }
            }

            if (var2 == null) {
                Forager.owed.add(var2 = new Forager.Owed(new HashSet<>()));
                var2.size = Forager.treeSize;
            }

            var2.feet.addAll(Forager.foot);
            var2.at = var0;
            var2.mem = Forager.mem;
            var2.left = 0;
            for (BlockPos b : var2.feet) {
                if (TreeScanner.isLog(b)) {
                    var2.left = TreeScanner.connected(b).size();
                    break;
                }
            }
        }
    }

    static void dropFoot() {
        Forager.owed.removeIf(var0 -> !Collections.disjoint(var0.feet, Forager.foot));
        Forager.foot.clear();
    }

    static boolean finishFoot(Minecraft var0, long var1) {
        if (!Forager.footOnly && !Forager.tree.isEmpty()) {
            TreePicker.addLoose();
            boolean var3 = false;

            for (BlockPos var5 : Forager.tree) {
                var3 = var3 || TreeScanner.footLog(var5) && TreeScanner.isLog(var5);
            }

            if (!var3) {
                return false;
            } else {
                for (BlockPos var7 : Forager.tree) {
                    if (!TreeScanner.isFoot(var7, Forager.bottom) && TreeScanner.isLog(var7)) {
                        Forager.skip.put(var7, var1 + 60000L);
                    }
                }

                Forager.started.removeIf(var0x -> Forager.tree.contains(var0x) && !TreeScanner.isFoot(var0x, Forager.bottom));
                Forager.tree.removeIf(var0x -> !TreeScanner.isFoot(var0x, Forager.bottom));
                Forager.skip.keySet().removeAll(Forager.tree);
                TreeWhitelist.forget();
                letGo(var0);
                Walker.stop();
                Forager.shot = null;
                Forager.spot = null;
                Forager.onWay = null;
                Forager.gift = false;
                Forager.footOnly = true;
                Forager.logsHere = true;
                Forager.passes = 0;
                Forager.progressAt = var1;
                Forager.footAt = var1;
                Forager.set(Forager.Phase.PICK);
                Forager.status = "Clearing the bottom of the tree";
                return true;
            }
        } else {
            return false;
        }
    }

    static void broke(LocalPlayer var0) {
        if (!Forager.treeBegun && !Forager.logsHere) {
            TreeMemory.begun(Forager.mem, Forager.treeSize, TreeScanner.guess(Forager.tree));
        }
        Forager.treeBegun = true;
        if (Forager.shot != null) {
            Forager.lastBroke = Forager.shot.pos();
        }
        int var1 = Forager.present;
        TreeScanner.remaining(var0);
        Forager.logsCut = Forager.logsCut + Math.max(1, var1 - Forager.present);
        if (!Forager.logsHere) {
            Forager.started.addAll(Forager.tree);
        }

        Forager.logsHere = true;
        Forager.progressAt = System.currentTimeMillis();
        Forager.passes = 0;
        Forager.quiet = 0;
        Forager.tried.clear();
        Forager.walks.clear();
        Forager.lowHead.clear();
        Forager.badAims.clear();
    }

    static void chop(Minecraft var0, LocalPlayer var1, long var2) {
        Walker.level(Float.NaN);
        if (var1.onGround() && ForagerWalk.unsafeFloor(var1.position())) {
            // standing on the tree over a long drop: get off it before chopping (the tree coming down voided us)
            release(var0, true);
            Forager.status = "Standing on the tree, moving to safe ground";
            TreePicker.pick(var0, var1, var2);
            return;
        }
        if (!TreeScanner.isLog(Forager.shot.pos())) {
            if (Forager.shot.pos().equals(Forager.hitPos) && Forager.hitTicks > 2) {
                Forager.breakTicks = Forager.breakTicks == 0.0 ? Forager.hitTicks : Forager.breakTicks * 0.7 + Forager.hitTicks * 0.3;
                Forager.slowest = Math.max((double)Forager.hitTicks, Forager.slowest * 0.95);
            }

            Forager.hitPos = null;
            broke(var1);
            TreePicker.pick(var0, var1, var2);
            if (Forager.phase != Forager.Phase.CHOP || Forager.shot.rise() > 0.0) {
                return;
            }
        }

        if (!Forager.shot.pos().equals(Forager.hitPos)) {
            Forager.hitPos = Forager.shot.pos();
            Forager.rests = 0;
            Forager.resting = 0;
            Forager.hitTicks = 0;
            Forager.nextAim = null;
            Forager.nextKnown = false;
        }

        if (Forager.attackHeld && on(var0, Forager.shot.pos())) {
            Forager.hitTicks++;
        }

        boolean var4 = Forager.shot.rise() > 0.0;
        if (Forager.resting > 0 && !var4) {
            if (--Forager.resting == 0) {
                Forager.status = "Chopping";
            }

            Forager.ticks = 0;
            attack(var0, false);
        } else {
            // stuck mid-break: held just past how long logs usually take here and it's still there. Leave it for a few
            // seconds and chop another log instead of waiting on it
            // (jump shots too: a log hit while jumping that won't break gets swapped the same way)
            // a log normally varies a few ticks (9 vs a usual 6 isn't stuck): give it a quarter more plus 4 ticks
            if (Forager.hitTicks > (Forager.breakTicks > 0.0 ? Forager.breakTicks * 1.25 + 4.0 : 25.0)) {
                Forager.skip.put(Forager.shot.pos(), System.currentTimeMillis() + 5000L);
                com.ryclient.core.Log.log("forager", "log at %s stuck mid-break after %d ticks (usually %.0f): switching",
                    com.ryclient.core.Log.p(Forager.shot.pos()), Forager.hitTicks, Forager.breakTicks);
                attack(var0, false);
                Forager.hitPos = null;
                Forager.hitTicks = 0;
                Forager.status = "Log stuck, chopping another";
                TreePicker.pick(var0, var1, var2);
                return;
            }
            boolean var5 = Forager.cfg().reclick && !var4 && Forager.hitTicks >= TickGlide.reclickAfter(Forager.slowest, Forager.cfg().giveUpSec * 20, Forager.rests);
            if (var5 || Forager.ticks > (var4 ? 120 : Forager.cfg().giveUpSec * 20)) {
                if (fail()) {
                    TreePicker.pick(var0, var1, var2);
                    return;
                }

                if (Forager.cfg().reclick && !var4) {
                    release(var0);
                    return;
                }
            }

            Vec3 var6 = var1.getEyePosition();
            if (!var4) {
                wrongAim(var0, true);
                if (!sees(var1, var6, Forager.shot.aim(), Forager.shot.pos())) {
                    Vec3 var13 = on(var0, Forager.shot.pos()) ? var0.hitResult.getLocation() : aimNear(var1, var6, Forager.shot.pos());
                    if (var13 == null) {
                        if (aimAt(var1, var6, Forager.shot.pos(), var1.blockInteractionRange() - 0.2, false, true) != null) {
                            giveUp();
                        }

                        TreePicker.pick(var0, var1, var2);
                        return;
                    }

                    Forager.shot = new Forager.Shot(Forager.shot.pos(), var13);
                }

                if (!aimEarly(var0, var1)) {
                    look(var6, Forager.shot.aim());
                }
                // starting a tree: the first log is only broken standing on the ground at about its level
                // (grounded, with the log within 4 blocks up or down of the player's head)
                double baseDy = Forager.shot.pos().getY() + 0.5 - var6.y;
                boolean baseOk = !TreeScanner.startingTree(Forager.shot.pos())
                    || var1.onGround() && Math.abs(baseDy) <= 4.0;
                attack(var0, baseOk && onLog(var0));
            } else {
                boolean var7 = var1.onGround();
                if (var7 && !Forager.wasGround) {
                    if (Forager.wholeHop && fail()) {
                        TreePicker.pick(var0, var1, var2);
                        return;
                    }

                    Forager.wholeHop = true;
                    Forager.ticks = 0;
                }

                if (var7 && (Forager.ticks <= 1 || !Forager.wasGround)) {
                    Forager.roof = ForagerJumps.room(var0, var1, var1.position());
                    Forager.shot = ForagerJumps.steady(var1, var1.position(), Forager.roof, Forager.shot);
                    // always look for a better spot to jump from and drift to it mid-air (it was only done after a
                    // missed jump or a slow log, so most jumps went straight up from a so-so spot)
                    Forager.drift = ForagerJumps.driftTo(var0, var1);
                    Forager.unseen = 0;
                }

                if (!var7) {
                    Forager.hopping = true;
                }

                Forager.wasGround = var7;
                if (!var7 && var1.verticalCollision && !var1.verticalCollisionBelow && var1.getY() - Forager.groundY < Forager.shot.lo()) {
                    Forager.hopping = false;
                    Forager.lowHead.add(var1.blockPosition().atY((int)Math.floor(Forager.groundY + 0.01)));
                    TreePicker.pick(var0, var1, var2);
                    Forager.status = "Hit its head, moving to a clearer spot";
                } else {
                    double var8 = var1.getY() - Forager.groundY;
                    boolean var10 = var8 > Forager.shot.lo() + 0.1 && var8 < Forager.shot.rise() - 0.1;
                    wrongAim(var0, var10);
                    Vec3 var11 = ForagerJumps.ahead(var1, Rotator.plainLag()).add(0.0, var1.getEyeHeight(), 0.0);
                    Forager.unseen = var10 && !on(var0, Forager.shot.pos()) && !sees(var1, var11, Forager.shot.aim(), Forager.shot.pos()) ? Forager.unseen + 1 : 0;
                    if (Forager.unseen >= 3) {
                        Forager.unseen = 0;
                        Vec3 var12 = aimNear(var1, var11, Forager.shot.pos());
                        if (var12 != null) {
                            Forager.shot = new Forager.Shot(Forager.shot.pos(), var12, Forager.shot.lo(), Forager.shot.rise());
                        }
                    }

                    if (var7 && Forager.ticks > 10 && ForagerJumps.hop(var1, var1.position(), Forager.roof, Forager.shot.pos()) == null) {
                        TreePicker.pick(var0, var1, var2);
                    } else {
                        // Aim from where the eye will be when the log is in reach during the jump (the middle of that
                        // height window), not from the eye right now: the goal then stays put for the whole jump. Aiming
                        // from the moving eye swung the pitch 30-60 degrees up and down every jump (rotation log)
                        // Lock on while the log is in reach: inside that height window aim from the real (slightly
                        // ahead) eye so the crosshair stays on the log; below or above it, hold the aim from the window's
                        // edge so the camera doesn't swing 30-60 degrees chasing the eye up and down
                        double eyeH = var1.getEyeHeight();
                        double lowEye = Forager.groundY + Forager.shot.lo() + eyeH;
                        double highEye = Forager.groundY + Math.max(Forager.shot.rise(), Forager.shot.lo()) + eyeH;
                        double eyeY = Math.clamp(var11.y, lowEye, highEye);
                        Vec3 jumpEye = new Vec3(var11.x, eyeY, var11.z);
                        look(jumpEye, Forager.shot.aim());
                        // jumping on a ledge: if the way it's drifting runs off a drop, stop drifting and brake (it
                        // jumped for high logs on a cliff-edge tree, slid a block sideways and fell 27 blocks)
                        Vec3 vel = var1.getDeltaMovement();
                        boolean offEdge = Forager.drift != null && overDrop(var0, Forager.drift)
                            || overDrop(var0, var1.position().add(vel.x * 4.0, 0.0, vel.z * 4.0));
                        if (offEdge) {
                            Forager.drift = null;
                            var0.options.keyUp.setDown(false);
                            var0.options.keyLeft.setDown(false);
                            var0.options.keyRight.setDown(false);
                            var0.options.keyDown.setDown(false);
                            var0.options.keyShift.setDown(var7);
                        } else {
                            var0.options.keyShift.setDown(false);
                            ForagerWalk.move(var0, var1, var7 ? null : Forager.drift);
                        }
                        if (var7 && !Forager.jumpHeld && (Rotator.near(3.0F) && !Rotator.busy() || Forager.ticks >= 30)) { // look at the log first, then jump
                            ForagerJumps.jump(var0, true);
                        }

                        attack(var0, onLog(var0) || var0.hitResult != null && var0.hitResult.getType() == Type.MISS);
                    }
                }
            }
        }
    }

    /** No ground within 3 blocks under this point (below where it stands to jump from). */
    static boolean overDrop(Minecraft mc, Vec3 at) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int top = (int) Math.floor(Forager.groundY - 0.01);
        for (int y = top; y >= top - 3; y--) {
            m.set(Mth.floor(at.x), y, Mth.floor(at.z));
            if (!mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** The log it starts turning to just before the current one breaks, for which log, and for how many ticks. */
    private static Vec3 early;
    private static BlockPos earlyFor;
    private static int earlyTicks;

    /**
     * The last tick or two before a log usually breaks: start turning to the next one. A turn starts slowly, so the
     * crosshair is still on this log when it goes. True while it does (the camera is taken care of then).
     */
    private static boolean aimEarly(Minecraft mc, LocalPlayer p) {
        BlockPos at = Forager.shot.pos();
        if (Forager.hitTicks <= 1) {
            earlyFor = null;
        }
        int lead = Forager.breakTicks < 6.0 ? 1 : 2;
        if (!on(mc, at) && at.equals(earlyFor) && earlyTicks > 0) {
            // the early turn took the crosshair off this log: finish it first and don't turn away again (it went
            // next log, this log, next log... a 70 degree whip several times a second with fast rotations)
            early = null;
        }
        if (Forager.breakTicks < 3.0 || Forager.hitTicks < Math.round(Forager.breakTicks) - lead || !on(mc, at)) {
            return false;
        }
        if (!at.equals(earlyFor)) {
            earlyFor = at;
            earlyTicks = 0;
            Forager.Plan plan = TreePicker.plan(p, at);
            List<BlockPos> logs = plan.logs();
            // choose as if this log were gone already (the next one along the same branch is preferred)
            BlockPos was = Forager.lastBroke;
            Forager.lastBroke = at;
            Forager.Shot next = logs.isEmpty() ? null : ForagerWalk.fromHere(p, p.position(), logs, logs.get(0).getY(), 0.0, plan.nearest());
            Forager.lastBroke = was;
            early = next == null ? null : next.aim();
            // only when the next log is nearly the same way: a big turn can't start "slowly while still on this log"
            if (early != null && angle(p.getEyePosition(), mc.hitResult.getLocation(), early) > 25.0) {
                early = null;
            }
        }
        if (early == null) {
            return false;
        }
        if (++earlyTicks > 2) {
            // it takes a bit longer than usual: stay where it looks now, still on the log
            if (earlyTicks == 3) {
                Forager.shot = new Forager.Shot(at, mc.hitResult.getLocation());
            }
            return false;
        }
        look(p.getEyePosition(), early);
        return true;
    }

    static void lean(LocalPlayer var0, Vec3 var1) {
        // removed: sliding the aim across the log toward the next one looked like an anti-AFK sway
        if (false && Forager.breakTicks != 0.0 && !(Forager.hitTicks < Forager.breakTicks * 0.7) && !Forager.nextKnown) {
            Forager.nextKnown = true;
            Forager.Plan var2 = TreePicker.plan(var0, Forager.shot.pos());
            List var3 = var2.logs();
            Forager.Shot var4 = var3.isEmpty() ? null : ForagerWalk.fromHere(var0, var0.position(), var3, ((BlockPos)var3.get(0)).getY(), 0.0, var2.nearest());
            Forager.nextAim = var4 != null ? var4.aim() : (var3.isEmpty() ? null : Vec3.atCenterOf((Vec3i)var3.get(0)));
            if (Forager.nextAim == null) {
                return;
            }

            Vec3 var5 = null;
            double var6 = angle(var1, Forager.shot.aim(), Forager.nextAim) - 1.0;

            for (Vec3 var9 : points(var1, Forager.shot.pos())) {
                double var10 = angle(var1, var9, Forager.nextAim);
                if (!(var10 >= var6) && sees(var0, var1, var9, Forager.shot.pos())) {
                    var6 = var10;
                    var5 = var9;
                }
            }

            if (var5 != null) {
                Forager.shot = new Forager.Shot(Forager.shot.pos(), var5);
            }
        }
    }

    static List<Vec3> points(Vec3 var0, BlockPos var1) {
        ArrayList var2 = new ArrayList();
        Vec3 var3 = Vec3.atCenterOf(var1);

        for (Direction var7 : Direction.values()) {
            Vec3 var8 = Vec3.atLowerCornerOf(var7.getUnitVec3i());
            if (!(var0.subtract(var3).dot(var8) <= 0.55)) {
                Vec3 var9 = var3.add(var8.scale(0.5));

                for (double var10 = -0.32; var10 < 0.33; var10 += 0.16) {
                    for (double var12 = -0.32; var12 < 0.33; var12 += 0.16) {
                        var2.add(switch (var7.getAxis()) {
                            case X -> var9.add(0.0, var10, var12);
                            case Y -> var9.add(var10, 0.0, var12);
                            case Z -> var9.add(var10, var12, 0.0);
                        });
                    }
                }
            }
        }

        return var2;
    }

    static double angle(Vec3 var0, Vec3 var1, Vec3 var2) {
        return Math.toDegrees(Math.acos(Math.clamp(var1.subtract(var0).normalize().dot(var2.subtract(var0).normalize()), -1.0, 1.0)));
    }

    static boolean fail() {
        Forager.ticks = 0;
        if (Forager.fails.merge(Forager.shot.pos(), 1, Integer::sum) < Forager.cfg().tries) {
            return false;
        } else {
            giveUp();
            return true;
        }
    }

    static void release(Minecraft var0) {
        Forager.rests++;
        Forager.resting = 20;
        Forager.hitTicks = 0;
        release(var0, true);
        Forager.status = "Log won't break, clicking again";
    }

    static void giveUp() {
        if (TreeScanner.footLog(Forager.shot.pos())) {
            Forager.skip.put(Forager.shot.pos(), System.currentTimeMillis() + 4000L);
            Forager.fails.remove(Forager.shot.pos());
            Forager.badAims.add(Forager.shot.aim());
        } else {
            Forager.failed.add(Forager.shot.pos());
            Forager.throwNext = Forager.shot.pos();
        }
    }

    static void wrongAim(Minecraft var0, boolean var1) {
        if (var1 && !holding && Rotator.aimed(2.0F)) {
            Forager.off = onLog(var0) ? 0 : Forager.off + 1;
            if (Forager.off >= 5) {
                Forager.badAims.add(Forager.shot.aim());
                Forager.off = 0;
            }
        }
    }

    static double turn(LocalPlayer var0, Vec3 var1, Vec3 var2) {
        float[] var3 = Rotator.anglesTo(var1, var2);
        return Math.hypot(Mth.wrapDegrees(var3[0] - var0.getYRot()), var3[1] - var0.getXRot());
    }

    static boolean sees(LocalPlayer var0, Vec3 var1, Vec3 var2, BlockPos var3) {
        if (!(var2.distanceTo(var1) > var0.blockInteractionRange() - 0.2) && !Forager.badAims.contains(var2)) {
            BlockHitResult var4 = Forager.level.clip(
                new ClipContext(var1, var2.lerp(Vec3.atCenterOf(var3), 0.04), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0)
            );
            return var4.getType() == Type.BLOCK && var4.getBlockPos().equals(var3);
        } else {
            return false;
        }
    }

    static Vec3 aimNear(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        return aimAt(var0, var1, var2, var0.blockInteractionRange() - 0.2, true, false);
    }

    static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2) {
        return aimAt(var0, var1, var2, var0.blockInteractionRange() - 0.2);
    }

    static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2, double var3) {
        return aimAt(var0, var1, var2, var3, false, var3 > var0.blockInteractionRange());
    }

    /** Side faces first, the top face last: aiming straight down at a log's top stared at the floor/air below. */
    private static final Direction[] AIM_ORDER = {
        Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN, Direction.UP
    };

    /** Prefer a level look: the top face and steep downward pitches cost extra. */
    static double downCost(Vec3 eye, Vec3 point, Direction face) {
        Vec3 d = point.subtract(eye);
        double pitch = Math.toDegrees(Math.atan2(-d.y, Math.hypot(d.x, d.z)));
        return (face == Direction.UP ? 25.0 : 0.0) + Math.max(0.0, pitch - 35.0) * 1.5;
    }

    static Vec3 aimAt(LocalPlayer var0, Vec3 var1, BlockPos var2, double var3, boolean var5, boolean var6) {
        Vec3 var7 = null;
        double var8 = Double.MAX_VALUE;
        Vec3 var10 = Vec3.atCenterOf(var2);
        if (var10.distanceTo(var1) > var3 + 0.9) {
            return null;
        } else {
            for (int var11 = 0; var11 < (var5 ? Forager.POINTS.length : 5); var11++) {
                double var12 = Forager.POINTS[var11][0];
                double var14 = Forager.POINTS[var11][1];

                for (Direction var19 : AIM_ORDER) {
                    Vec3 var20 = Vec3.atLowerCornerOf(var19.getUnitVec3i());
                    if (!(var1.subtract(var10).dot(var20) <= 0.55)) {
                        Vec3 var21 = var10.add(var20.scale(0.5));

                        Vec3 var22 = switch (var19.getAxis()) {
                            case X -> var21.add(0.0, var12, var14);
                            case Y -> var21.add(var12, 0.0, var14);
                            case Z -> var21.add(var12, var14, 0.0);
                        };
                        if (!(var22.distanceTo(var1) > var3) && (var6 || !Forager.badAims.contains(var22))) {
                            double var23 = var5 ? turn(var0, var1, var22) + 60.0 * Math.hypot(var12, var14) + downCost(var1, var22, var19) : 0.0;
                            if (!(var23 >= var8)) {
                                BlockHitResult var25 = Forager.level.clip(
                                    new ClipContext(
                                        var1, var22.subtract(var20.scale(0.02)), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, var0
                                    )
                                );
                                if (var25.getType() == Type.BLOCK && var25.getBlockPos().equals(var2)) {
                                    if (!var5) {
                                        return var22;
                                    }

                                    var7 = var22;
                                    var8 = var23;
                                }
                            }
                        }
                    }
                }
            }

            return var7;
        }
    }

    /** A big new turn waits until it has been asked for this many ticks in a row (no flick away and back). */
    private static float[] lastGoal;
    private static float[] wanted;
    private static int wantedTicks;

    /** Holding the old aim this tick (see look): the crosshair being off the log then isn't a bad aim. */
    static boolean holding;
    private static long lookedAt;

    static void look(Vec3 var0, Vec3 var1) {
        float[] var2 = Rotator.anglesTo(var0, var1);
        holding = false;
        // compare with where the camera is now, not the last chop aim: that was often from the last tree (looking
        // level), so a log above was "far away", it held the old level look, and the hold counted as missing the
        // log until the aim was thrown out and it walked off mid-tree
        // ...but only when the last chop aim is stale (not looked at for half a second: a new tree, after walking).
        // Doing it every tick (the camera always trails a turn) kept resetting it and held the camera in place:
        // tiny twitches and no turn at all
        net.minecraft.client.player.LocalPlayer me = Minecraft.getInstance().player;
        long nowMs = System.currentTimeMillis();
        if (me != null && (lastGoal == null || nowMs - lookedAt > 500L)) {
            lastGoal = new float[]{me.getYRot(), me.getXRot()};
            wanted = null;
            wantedTicks = 0;
        }
        lookedAt = nowMs;
        // a log well above or below: no waiting, turn now (that's the turn it got stuck not making)
        boolean vertical = lastGoal != null && Math.abs(var2[1] - lastGoal[1]) > 25.0F && Math.abs(Rotator.wrap(var2[0] - lastGoal[0])) < 30.0F;
        if (!vertical && lastGoal != null && Math.abs(Rotator.wrap(var2[0] - lastGoal[0])) + Math.abs(var2[1] - lastGoal[1]) > 35.0F) {
            // somewhere far from where it's looking now: only go once it still wants it 3 ticks later (the target
            // switched to another log for a moment and straight back: the camera flicked away and back)
            if (wanted != null && Math.abs(Rotator.wrap(var2[0] - wanted[0])) + Math.abs(var2[1] - wanted[1]) < 12.0F) {
                wantedTicks++;
            } else {
                wanted = var2;
                wantedTicks = 1;
            }
            if (wantedTicks < 3) {
                holding = true;
                Rotator.lookAt(lastGoal[0], lastGoal[1], 1.15F); // hold the current aim meanwhile
                return;
            }
        }
        wanted = null;
        wantedTicks = 0;
        lastGoal = var2;
        Rotator.lookAt(var2[0], var2[1], 1.15F);
    }

    static boolean onLog(Minecraft var0) {
        return var0.hitResult instanceof BlockHitResult var1 && var1.getType() == Type.BLOCK && Forager.part.contains(var1.getBlockPos()) && TreeScanner.isLog(var1.getBlockPos());
    }

    static boolean on(Minecraft var0, BlockPos var1) {
        return var0.hitResult instanceof BlockHitResult var2 && var2.getType() == Type.BLOCK && var2.getBlockPos().equals(var1);
    }

    /** Hard release (getting off the tree, warping, stopping): lets go even mid-tree. */
    static void release(Minecraft var0, boolean hard) {
        Forager.attackHeld = false;
        var0.options.keyAttack.setDown(false);
    }

    /** Mid-tree (its first log is down) and chopping or moving between its logs: left click stays held throughout. */
    static boolean holdTree() {
        return Forager.treeBegun && Forager.resting == 0
            && (Forager.phase == Forager.Phase.CHOP || Forager.phase == Forager.Phase.WALK || Forager.phase == Forager.Phase.PICK);
    }

    static void attack(Minecraft var0, boolean var1) {
        if (!var1 && Forager.attackHeld && holdTree()) {
            var1 = true; // keep holding for the whole tree
        }
        if (var1 && Forager.freshClick > 0) {
            // a new tree: let go of left click for a couple of ticks first, then press it fresh (a held click from the
            // last tree sometimes left it swinging at nothing)
            Forager.freshClick--;
            var0.options.keyAttack.setDown(false);
            Forager.attackHeld = false;
            return;
        }
        if (var1 || Forager.attackHeld) {
            var0.options.keyAttack.setDown(var1);
            Forager.attackHeld = var1;
        }
    }

    static void letGo(Minecraft var0) {
        release(var0, true);
        Nuker.stop(var0);
        ForagerJumps.jump(var0, false);
        ForagerWalk.move(var0, null, null);
    }
}
