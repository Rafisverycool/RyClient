package com.ryclient.hunting;

import com.ryclient.core.Log;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.Jump;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.pathfinding.EtherAim;
import com.ryclient.pathfinding.EtherPlan;
import com.ryclient.pathfinding.EtherRay;
import com.ryclient.pathfinding.EtherwarpPrediction;
import com.ryclient.pathfinding.SilentAim;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Etherwarp hopping for hunting: picks hops, aims, crouches and confirms each landing. */
public final class HuntEther {
    static BlockPos to;
    static double radius;
    static List<BlockPos> finishOn;
    static List<BlockPos> plan;
    static Map<BlockPos, float[]> planAims = Map.of();
    static EtherPlan.Search search;
    static boolean surfaceOnly;
    static BlockPos hop;
    static float[] aimAt;
    static Vec3 aimedFrom;
    static EtherPlan.NextAim nextAim;
    static HuntEther.Flight inFlight;
    static boolean jumpHop;
    static boolean lifted;
    static boolean sneaking;
    static int t;
    static int tries;
    static int wait;
    static int airT;
    static int crouchT;
    static int onT;
    static int offT;
    static final int LANDING_TIMEOUT = 16;
    static final int MAX_TRIES = 4;

    private HuntEther() {
    }

    static boolean inFlight() {
        return inFlight != null;
    }

    static void dropSearch() {
        if (search != null) {
            search.cancel();
        }

        search = null;
    }

    static void clearAim() {
        hop = null;
        aimAt = null;
        aimedFrom = null;
        offT = 0;
        onT = 0;
        crouchT = 0;
    }

    public static void begin(BlockPos target) {
        begin(target, 0.0);
    }

    public static void begin(BlockPos target, double closeEnough) {
        begin(target, closeEnough, null);
    }

    public static void begin(BlockPos target, double closeEnough, List<BlockPos> ends) {
        Log.log("ether", "begin to %s radius %.1f%s", Log.p(target), closeEnough, ends == null ? "" : " (" + ends.size() + " spots in reach)");
        to = target;
        walksRest = false;
        finishOn = ends;
        radius = closeEnough;
        plan = null;
        planAims = Map.of();
        dropSearch();
        clearAim();
        nextAim = null;
        inFlight = null;
        jumpHop = false;
        lifted = false;
        wait = 0;
        tries = 0;
        t = 0;
    }

    public static void pause(Minecraft client) {
        sneak(client, false);
        if (inFlight == null) {
            dropSearch();
            plan = null;
            clearAim();
        }
    }

    public static void end(Minecraft client) {
        end(client, false);
    }

    public static void end(Minecraft client, boolean stayCrouched) {
        if (!stayCrouched) {
            sneak(client, false);
        }

        if (jumpHop) {
            client.options.keyJump.setDown(false);
        }

        to = null;
        plan = null;
        planAims = Map.of();
        dropSearch();
        clearAim();
        nextAim = null;
        inFlight = null;
        jumpHop = false;
        lifted = false;
    }

    public static double range() {
        return Math.clamp((long)ModConfig.get().hunt.etherRange, 8, 61);
    }

    /** The next hop of the current plan, or null (read only). */
    public static BlockPos nextHop() {
        List<BlockPos> p = plan;
        return p == null || p.isEmpty() ? null : p.get(0);
    }

    public static int hopsLeft() {
        return plan == null ? -1 : plan.size();
    }

    public static HuntEther.Result tick(Minecraft client, LocalPlayer player, int slot) {
        return tick(client, player, slot, false);
    }

    static HuntEther.Result tick(Minecraft client, LocalPlayer player, int slot, boolean hunting) {
        if (to == null) {
            return HuntEther.Result.FAILED;
        } else {
            boolean wormLanding = hunting && Hunter.cfg().mode == 0 && Hunter.worm != null;
            boolean arrived = wormLanding ? MudwormHunt.onWormLanding(player, to) : landedOn(player, to, hunting);
            boolean closeEnough = radius > 0.0
                && inFlight == null
                && player.onGround()
                && Vec3.atBottomCenterOf(to.above()).distanceTo(player.position()) <= radius + 0.6;
            if (arrived || closeEnough) {
                return arrive(client, player, hunting);
            } else if (slot < 0) {
                return HuntEther.Result.FAILED;
            } else if (inFlight != null) {
                return waitForLanding(client, player, slot, hunting);
            } else {
                boolean changedSlot = player.getInventory().getSelectedSlot() != slot;
                if (changedSlot) {
                    PlayerActions.selectSlot(player, slot);
                }

                Walker.halt();
                sneak(client, true);
                double eyeHeight = hunting ? EtherRay.crouchedEyeHeight(player) : EtherRay.eyeHeight(client);
                boolean crouched = hunting ? EtherRay.hasCrouchedPose(player) : player.isShiftKeyDown();
                Vec3 eye = crouched ? player.getEyePosition() : player.position().add(0.0, eyeHeight, 0.0);
                if (hunting && search != null && !search.startsNear(player.position(), eyeHeight)) {
                    dropSearch();
                }

                if (hunting
                    && hop != null
                    && (aimedFrom == null || aimedFrom.distanceToSqr(eye) > 4.0E-4 || !EtherRay.clearUseRay(player, eye, aimAt[0], aimAt[1]))) {
                    clearAim();
                }

                float[] directAim = null;
                if (hunting
                    && (plan == null || plan.isEmpty())
                    && search == null
                    && EtherwarpPrediction.canLand(client.level, to)
                    && !HuntWarps.warpTips(client, player.position(), to, range()).blocked().contains(to)) {
                    directAim = EtherAim.quickAim(client.level, player, eye, to, range());
                    if (directAim != null) {
                        plan = new ArrayList<>(List.of(to));
                    }
                }

                if (plan == null || plan.isEmpty()) {
                    HuntEther.Result planned = planRoute(client, player, hunting, eyeHeight);
                    if (planned != null) {
                        return planned;
                    }
                }

                if (hop == null) {
                    HuntEther.Result aimed = aimNextHop(client, player, hunting, eye, directAim);
                    if (aimed != null) {
                        return aimed;
                    }
                }

                if (snap && !SilentAim.enabled()) {
                    snapTo(player, aimAt[0], aimAt[1]);
                } else {
                    Rotator.nextAim(Rotator.Aim.ETHER);
                    Hunter.lookNow(player, aimAt[0], aimAt[1]);
                    Rotator.nextAim(Rotator.Aim.NORMAL); // silent aim doesn't use it
                }
                crouchT = crouched ? crouchT + 1 : 0;
                float yaw = SilentAim.yaw(player);
                float pitch = SilentAim.pitch(player);
                boolean onTarget = hunting
                    ? hop.equals(EtherRay.predict(client.level, eye, yaw, pitch, range())) && EtherRay.clearUseRay(player, eye, yaw, pitch)
                    : crosshairOn(client, player, hop);
                onT = onTarget ? onT + 1 : 0;
                if (jumpHop) {
                    return jumpClick(client, player, hunting, onTarget);
                } else {
                    offT = !onTarget && !Rotator.busy() ? offT + 1 : 0;
                    if (offT > 8) {
                        Log.log("ether", "aim missed hop %s (crosshair: %s), re-aiming", Log.p(hop), Log.hit(client));
                        if (hunting) {
                            HuntWarps.rememberWarp(client, player.position(), hop, range(), false);
                        } else if (tries >= 1) {
                            // missed it twice: the replan kept picking this same hop with the same aim and missed
                            // it all 4 tries. Skip it for a minute so the plan lands somewhere it can actually hit
                            EtherRay.dead(hop);
                        }

                        if (++tries >= 4) {
                            Log.log("ether", "gave up on %s: the crosshair keeps landing on something else", Log.p(hop));
                            return HuntEther.Result.FAILED;
                        } else {
                            plan = null;
                            clearAim();
                            return HuntEther.Result.GOING;
                        }
                    } else {
                        boolean ready = hunting
                            ? !changedSlot && crouchT >= 1 && onT >= 1 && Hunter.takeActionTick()
                            : crouchT >= sneakWait() && onT >= (!Rotator.blatant() && Rotator.busy() ? 2 : 1);
                        if (ready) {
                            click(client, player, hunting, "");
                        }

                        return HuntEther.Result.GOING;
                    }
                }
            }
        }
    }

    private static boolean walksRest;

    /** After begin: whoever asked for this warp walks the last bit, so landing near the target is fine. */
    public static void walksRest() {
        walksRest = true;
    }

    /**
     * Leaves out last hops that only shift you a few blocks: when the hop before already lands within 9 blocks of the
     * target with an easy walk to it, that one is the end (it teleported a second time just to move over one block).
     */
    private static void dropReadjusting(Minecraft client) {
        BlockPos goal = to;
        while (plan.size() >= 2 && plan.get(plan.size() - 1).equals(to)) {
            BlockPos before = plan.get(plan.size() - 2);
            BlockState floor = client.level.getBlockState(before);
            if (!before.closerThan(goal, 9.0) || floor.is(net.minecraft.tags.BlockTags.LOGS) || floor.is(net.minecraft.tags.BlockTags.LEAVES)) {
                return;
            }
            List<BlockPos> walk = com.ryclient.pathfinding.PathSearch.find(client.level, Vec3.atBottomCenterOf(before.above()), Vec3.atBottomCenterOf(goal.above()), 0.35);
            if (walk == null || Walker.partialPath() || walk.size() > 11) {
                return;
            }
            int ups = 0;
            int y = before.getY() + 1;
            for (BlockPos b : walk) {
                ups += b.getY() > y ? 1 : 0;
                y = b.getY();
            }
            if (ups > 1) {
                return;
            }
            plan = new ArrayList<>(plan.subList(0, plan.size() - 1));
            to = before;
            Log.log("ether", "hop %s is close enough to %s: walking the last %d blocks", Log.p(before), Log.p(goal), walk.size());
        }
    }

    static HuntEther.Result planRoute(Minecraft client, LocalPlayer player, boolean hunting, double eyeHeight) {
        if (search == null) {
            search = new EtherPlan.Search(
                client.level,
                player,
                player.position().add(0.0, lifted ? lift(player) : 0.0, 0.0),
                to,
                range(),
                !hunting && player.isShiftKeyDown() ? player.getEyeHeight() : eyeHeight,
                radius
            );
            if (hunting) {
                search.withEtherwarpPrediction();
                if (finishOn != null) {
                    search.withEnds(finishOn);
                }

                search.landingTips = HuntWarps.warpTips(client, player.position(), to, range());
            }

            if (surfaceOnly) {
                search.surface();
            }
        }

        if (!search.poll()) {
            if (hunting) {
                Hunter.status = "Planning etherwarp route";
            }

            return HuntEther.Result.GOING;
        } else {
            plan = search.result();
            planAims = search.aims();
            String planStats = search.stats();
            if (!hunting && plan == null && !lifted && player.onGround()) {
                lifted = true;
                search = null;
                return HuntEther.Result.GOING;
            } else {
                if (plan == null) {
                    List<BlockPos> partial = search.partial();
                    Vec3 target = Vec3.atCenterOf(to);
                    if (partial != null
                        && !partial.isEmpty()
                        && Vec3.atCenterOf(partial.get(partial.size() - 1)).distanceTo(target) < player.position().distanceTo(target) - 8.0) {
                        plan = partial;
                    }
                }

                search = null;
                lifted = false;
                if (plan != null && !plan.isEmpty()) {
                    if (hunting) {
                        Hunter.status = "Etherwarping (" + plan.size() + " planned hops)";
                    }

                    Log.log(
                        "ether",
                        "plan from %s to %s: %s (%s)",
                        Log.p(player.position()),
                        Log.p(to),
                        plan.size() + " hops " + plan.stream().map(Log::p).toList(),
                        planStats
                    );
                    if (!hunting && walksRest && plan.get(plan.size() - 1).equals(to)) {
                        dropReadjusting(client);
                    }
                    return null;
                } else {
                    Log.log("ether", "no way to %s from %s: giving up on it", Log.p(to), Log.p(player.position()));
                    return HuntEther.Result.FAILED;
                }
            }
        }
    }

    static HuntEther.Result aimNextHop(Minecraft client, LocalPlayer player, boolean hunting, Vec3 eye, float[] directAim) {
        hop = plan.get(0);
        aimedFrom = eye;
        jumpHop = false;
        airT = 0;
        boolean reuse = nextAim != null
            && nextAim.block().equals(hop)
            && (
                hunting
                    ? nextAim.valid(client.level, player, eye, hop, range())
                    : hop.equals(EtherRay.cast(client.level, player, eye, nextAim.angles()[0], nextAim.angles()[1], range()))
            );
        float[] planned = planAims == null ? null : planAims.get(hop);
        if (reuse) {
            aimAt = nextAim.angles();
        } else if (!hunting && planned != null && hop.equals(EtherRay.cast(client.level, player, eye, planned[0], planned[1], range()))) {
            aimAt = planned;
        } else if (!hunting) {
            aimAt = EtherAim.aim(client.level, player, eye, hop, range());
        } else if (!EtherwarpPrediction.canLand(client.level, hop)) {
            aimAt = null;
        } else if (directAim != null) {
            aimAt = directAim;
        } else {
            aimAt = EtherAim.quickAim(client.level, player, eye, hop, range());
        }

        nextAim = null;
        if (!hunting && aimAt == null && player.onGround()) {
            aimAt = EtherAim.aim(client.level, player, eye.add(0.0, lift(player), 0.0), hop, range());
            jumpHop = aimAt != null;
        }

        Log.log(
            "ether",
            "hop %s aim %s%s",
            Log.p(hop),
            aimAt == null ? "NONE" : String.format(Locale.ROOT, "%.1f/%.1f", aimAt[0], aimAt[1]),
            jumpHop ? " (jump)" : ""
        );
        if (aimAt != null) {
            return null;
        } else {
            if (hunting) {
                HuntWarps.rememberWarp(client, player.position(), hop, range(), false);
            }

            Log.log("ether", "no angle reaches %s from here (try %d of 4)", Log.p(hop), tries + 1);
            plan = null;
            hop = null;
            return ++tries >= 4 ? HuntEther.Result.FAILED : HuntEther.Result.GOING;
        }
    }

    static HuntEther.Result jumpClick(Minecraft client, LocalPlayer player, boolean hunting, boolean onTarget) {
        if (!player.onGround()) {
            client.options.keyJump.setDown(false);
            airT++;
            if (onTarget && player.getDeltaMovement().y < 0.12 && (!hunting || Hunter.takeActionTick())) {
                click(client, player, hunting, " (jump)");
            }

            return HuntEther.Result.GOING;
        } else if (airT > 3) {
            client.options.keyJump.setDown(false);
            jumpHop = false;
            clearAim();
            Log.log("ether", "jump warp to %s: landed back without clicking (crosshair never on it in the air), try %d", Log.p(hop), tries + 1);
            return ++tries >= 4 ? HuntEther.Result.FAILED : HuntEther.Result.GOING;
        } else {
            client.options.keyJump.setDown(crouchT >= sneakWait() && (Rotator.blatant() || snap || Rotator.near(2.0F)));
            airT = 0;
            return HuntEther.Result.GOING;
        }
    }

    static void click(Minecraft client, LocalPlayer player, boolean hunting, String how) {
        Log.log("ether", "CLICK%s to %s from %s crosshair %s", how, Log.p(hop), Log.p(player.position()), Log.hit(client));
        SilentAim.useItem(client, player);
        if (hunting) {
            Hunter.attemptedWarps++;
        }

        inFlight = new HuntEther.Flight(hop, player.position());
        t = 0;
        if (plan != null && !plan.isEmpty() && plan.get(0).equals(hop)) {
            plan.remove(0);
        } else {
            plan = null;
        }

        nextAim = plan != null && !plan.isEmpty()
            ? EtherPlan.NextAim.from(
                client.level, EtherRay.eyeOn(hop, landingEyeHeight(client, player, hunting)), plan.get(0), range(), planAims.get(plan.get(0)), hunting
            )
            : null;
    }

    static HuntEther.Result waitForLanding(Minecraft client, LocalPlayer player, int slot, boolean hunting) {
        Vec3 feet = player.position();
        if (landedOn(player, inFlight.hop(), hunting)) {
            Log.log("ether", "landed %s after %d ticks", Log.p(feet), t);
            settle(client, true, true, hunting);
            if (hunting) {
                if (Hunter.cfg().mode == 0 && Hunter.worm == null && MudwormHunt.pickLocalWorm(client, player)) {
                    return HuntEther.Result.GOING;
                }

                if (Hunter.cfg().mode == 1 && !LushlilacHunt.inReach(client, player).isEmpty()) {
                    return HuntEther.Result.DONE;
                }
            }

            return tick(client, player, slot, hunting);
        } else if (feet.distanceTo(inFlight.from()) > 3.0 && player.onGround()) {
            Log.log("ether", "landed %s, not on hop %s: replanning", Log.p(feet), Log.p(inFlight.hop()));
            settle(client, false, true, hunting);
            plan = null;
            return tick(client, player, slot, hunting);
        } else if (System.currentTimeMillis() - Hunter.noManaAt < 2000L) {
            Log.log("ether", "NO MANA");
            settle(client, false, false, hunting);
            plan = null;
            return HuntEther.Result.NO_MANA;
        } else if (++t > 16) {
            BlockPos dud = inFlight.hop();
            Log.log(
                "ether",
                "click did nothing (still at %s, try %d, %.1f blocks away): %s / above %s / %s; not using that spot again",
                Log.p(feet),
                tries + 1,
                Vec3.atCenterOf(dud).distanceTo(player.getEyePosition()),
                client.level.getBlockState(dud).getBlock().getName().getString(),
                client.level.getBlockState(dud.above()).getBlock().getName().getString(),
                client.level.getBlockState(dud.above(2)).getBlock().getName().getString()
            );
            settle(client, false, true, hunting);
            plan = null;
            return ++tries >= 4 ? HuntEther.Result.FAILED : HuntEther.Result.GOING;
        } else {
            return HuntEther.Result.GOING;
        }
    }

    static HuntEther.Result arrive(Minecraft client, LocalPlayer player, boolean hunting) {
        if (inFlight != null) {
            settle(client, landedOn(player, inFlight.hop(), hunting), hunting, hunting);
        }

        if (wait == 0) {
            Log.log("ether", "arrived at %s (target %s)", Log.p(player.position()), Log.p(to));
        }

        return !hunting && ++wait <= 1 ? HuntEther.Result.GOING : HuntEther.Result.DONE;
    }

    static void settle(Minecraft client, boolean landed, boolean learn, boolean hunting) {
        HuntEther.Flight flight = inFlight;
        inFlight = null;
        clearAim();
        t = 0;
        if (!landed) {
            nextAim = null;
        }

        if (flight != null) {
            if (!hunting) {
                if (!landed && learn) {
                    EtherRay.dead(flight.hop());
                }
            } else {
                if (landed) {
                    Hunter.confirmedWarps++;
                } else {
                    Hunter.failedWarps++;
                }

                if (learn) {
                    HuntWarps.rememberWarp(client, flight.from(), flight.hop(), range(), landed);
                }
            }
        }
    }

    static boolean landedOn(LocalPlayer player, BlockPos block, boolean hunting) {
        return hunting ? onWarpLanding(player.position(), block) : standingOn(player, block);
    }

    static double landingEyeHeight(Minecraft client, LocalPlayer player, boolean hunting) {
        if (hunting) {
            return EtherRay.crouchedEyeHeight(player);
        } else {
            return player.isShiftKeyDown() ? player.getEyeHeight() : EtherRay.eyeHeight(client);
        }
    }

    /** One line of where the warp is at, for stuck logs. */
    public static String debug() {
        return String.format(Locale.ROOT, "to %s hop %s plan %s flying %s jump %s crouch %d onTarget %d offTarget %d tries %d sneakWait %d",
            to == null ? "-" : Log.p(to), hop == null ? "-" : Log.p(hop), plan == null ? "-" : plan.size(), inFlight != null, jumpHop,
            crouchT, onT, offT, tries, sneakWait());
    }

    /** Set by the mining travel: aim each warp with an instant camera snap instead of a turn. */
    public static boolean snap;

    static void snapTo(LocalPlayer player, float yaw, float pitch) {
        Rotator.settle();
        float y = player.getYRot() + net.minecraft.util.Mth.wrapDegrees(yaw - player.getYRot());
        player.setYRot(y);
        player.setXRot(Math.clamp(pitch, -90.0F, 90.0F));
        player.yRotO = y;
        player.xRotO = player.getXRot();
    }

    public static int sneakWait() {
        return Math.clamp((long)ModConfig.get().rotation.sneakTicks, 1, 20);
    }

    static double lift(LocalPlayer player) {
        return Math.clamp(Jump.height(player) - 0.15, 0.5, 1.6);
    }

    static void sneak(Minecraft client, boolean down) {
        if (!down && Hunter.keepCrouched(client)) {
            if (sneaking) {
                Hunter.holdsCrouch = true;
            }

            sneaking = false;
        } else {
            if (down || sneaking) {
                PlayerActions.sneak(client, down);
                sneaking = down;
            }
        }
    }

    public static boolean onWarpLanding(Vec3 feet, BlockPos block) {
        if (block != null && Mth.floor(feet.x) == block.getX() && Mth.floor(feet.z) == block.getZ()) {
            double height = feet.y - block.getY();
            return height >= 0.45 && height <= 2.2;
        } else {
            return false;
        }
    }

    static boolean standingOn(LocalPlayer player, BlockPos block) {
        Vec3 top = Vec3.atBottomCenterOf(block.above());
        return Math.hypot(player.getX() - top.x, player.getZ() - top.z) < 0.7 && Math.abs(player.getY() - top.y) < 1.2;
    }

    static boolean crosshairOn(Minecraft client, LocalPlayer player, BlockPos block) {
        if (SilentAim.using()) {
            // aimed server-side only (No rotate): check the angle the server has, not the real crosshair
            Vec3 eye = player.isShiftKeyDown() ? player.getEyePosition() : player.position().add(0.0, EtherRay.eyeHeight(client), 0.0);
            return block.equals(EtherRay.cast(client.level, player, eye, SilentAim.yaw(player), SilentAim.pitch(player), range()));
        }
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !hit.getBlockPos().equals(block)) {
            return false;
        } else {
            Vec3 eye = player.isShiftKeyDown() ? player.getEyePosition() : player.position().add(0.0, EtherRay.eyeHeight(client), 0.0);
            return block.equals(EtherRay.cast(client.level, player, eye, player.getYRot(), player.getXRot(), range()));
        }
    }

    public static boolean landing(Minecraft client, BlockPos block) {
        BlockState state = client.level.getBlockState(block);
        return !state.getCollisionShape(client.level, block).isEmpty()
            && !state.is(net.minecraft.world.level.block.Blocks.SLIME_BLOCK) // a launch pad
            && state.getFluidState().isEmpty()
            && client.level.getBlockState(block.above()).getCollisionShape(client.level, block.above()).isEmpty()
            && client.level.getBlockState(block.above(2)).getCollisionShape(client.level, block.above(2)).isEmpty();
    }

    public static BlockPos ground(Minecraft client, BlockPos start, int reach) {
        for (int dy = 0; dy >= -5; dy--) {
            if (landing(client, start.offset(0, dy, 0))) {
                return start.offset(0, dy, 0);
            }
        }

        return near(client, start, reach, 99.0);
    }

    static BlockPos near(Minecraft client, BlockPos around, int reach, double maxDistance) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        Vec3 center = Vec3.atCenterOf(around);

        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -reach; dy <= 2; dy++) {
                    BlockPos stand = around.offset(dx, dy, dz);
                    if (landing(client, stand)) {
                        double distance = Vec3.atBottomCenterOf(stand.above()).add(0.0, 1.6, 0.0).distanceTo(center);
                        if (distance <= maxDistance && distance < bestDistance) {
                            bestDistance = distance;
                            best = stand;
                        }
                    }
                }
            }
        }

        return best;
    }

    record Flight(BlockPos hop, Vec3 from) {
    }

    public static enum Result {
        GOING,
        DONE,
        FAILED,
        NO_MANA;
    }
}
