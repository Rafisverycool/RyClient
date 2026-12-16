package com.ryclient.core.inventory;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.npc.NpcWiki;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.travel.Travel;
import com.ryclient.pathfinding.travel.TravelModes;
import com.ryclient.rotation.Rotator;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Opens the Bazaar for a macro's "command bz" step, with or without a Booster Cookie.
 *
 * <p>With the Cookie Buff, {@code /bz} opens it from anywhere. Without it, Hypixel answers with a "Cookie Buff" chat
 * message; then this warps to the Hub (if needed), walks to the Bazaar NPC in Bazaar Alley and clicks it, which opens
 * the same menu. A missing cookie is remembered for the session, so later runs go straight to walking.
 */
public final class BazaarAccess {
    /** The Bazaar NPC since the 2026 Hub redesign (hypixelskyblock.minecraft.wiki, Bazaar (NPC)). */
    static final double NPC_X = -33.5;
    static final double NPC_Y = 73.0;
    static final double NPC_Z = -22.5;
    /** How long the whole trip may take before the step fails (ticks). */
    static final int TRIP_LIMIT = 20 * 150;

    /** null: not known yet; FALSE: /bz said the Cookie Buff is missing. */
    private static Boolean cookie;
    private static volatile boolean noCookieSeen;

    private enum Phase {
        TRY,
        WARP,
        LAND,
        WALK,
        CLICK
    }

    private static Phase phase;
    private static int ticks;
    private static int total;
    private static int clicks;
    private static Level level;
    private static Vec3 from;
    /** Where we're walking now: a free spot next to the NPC, never the NPC's own (blocked) tile. */
    private static Vec3 goal;
    private static final java.util.List<Vec3> badGoals = new java.util.ArrayList<>();
    private static double bestDist;
    private static int sinceBetter;
    /** How close (eyes to NPC) we need to be to click it. */
    static final double REACH = 4.0;

    static {
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) {
                String s = ChatFormatting.stripFormatting(msg.getString());
                if (s != null && s.toLowerCase(Locale.ROOT).contains("cookie buff")) {
                    noCookieSeen = true;
                }
            }
        });
    }

    private BazaarAccess() {
    }

    /** True once /bz has told us there's no Cookie Buff this session. */
    public static boolean knownNoCookie() {
        MacroConfig c = RyClient.config();
        return Boolean.FALSE.equals(cookie) || c != null && c.noCookie; // or "Always use the Bazaar NPC" is on
    }

    /** Forget what we learned (say, after eating a cookie). */
    public static void forget() {
        cookie = null;
    }

    static NpcWiki.Place place() {
        MacroConfig c = RyClient.config();
        if (c != null && c.craft != null && c.craft.bazaarNpc != null && c.craft.bazaarNpc.length == 3) {
            double[] p = c.craft.bazaarNpc;
            return new NpcWiki.Place("Bazaar", "Bazaar Alley", "Hub", p[0], p[1], p[2], "", "");
        }
        return new NpcWiki.Place("Bazaar", "Bazaar Alley", "Hub", NPC_X, NPC_Y, NPC_Z, "", "");
    }

    static boolean bazaarOpen(Minecraft mc) {
        return InventoryHelper.screenTitleContains(mc, "Bazaar");
    }

    /** Runs one tick of the step; {@code stepTicks} is 1 on the step's first tick. */
    static SequenceRunner.StepResult step(SequenceRunner r, Minecraft mc, int stepTicks) {
        LocalPlayer p = mc.player;
        if (p == null || mc.getConnection() == null) {
            r.failReason = "not in game";
            return SequenceRunner.StepResult.FAIL;
        }
        if (stepTicks == 1) {
            goal = null;
            badGoals.clear();
            total = 0;
            clicks = 0;
            noCookieSeen = false;
            if (knownNoCookie()) {
                startTrip(mc, p);
            } else {
                set(Phase.TRY);
                p.connection.sendCommand("bz");
            }
        }
        total++;
        ticks++;
        if (bazaarOpen(mc)) {
            if (phase == Phase.TRY) {
                cookie = Boolean.TRUE;
            }
            end();
            return SequenceRunner.StepResult.NEXT;
        }
        if (total > TRIP_LIMIT) {
            end();
            r.failReason = "couldn't reach the Bazaar NPC in time";
            return SequenceRunner.StepResult.FAIL;
        }

        if (phase != Phase.TRY) {
            // our own warp and walk: not something the teleport/rotation failsafes should stop the macro for
            com.ryclient.core.Failsafes.expectMove(3000L);
        }
        switch (phase) {
            case TRY -> {
                if (noCookieSeen) {
                    cookie = Boolean.FALSE;
                    AltarMacro.say(mc, ChatFormatting.YELLOW, "No Booster Cookie: walking to the Bazaar instead.");
                    startTrip(mc, p);
                } else if (ticks > Math.max(40, r.cfg.guiTimeoutTicks)) {
                    // no menu and no cookie message: let the next step report the timeout as before
                    end();
                    return SequenceRunner.StepResult.NEXT;
                }
            }
            case WARP -> {
                if (mc.level != level || p.position().distanceTo(from) > 12.0) {
                    set(Phase.LAND);
                } else if (ticks > 200) {
                    end();
                    r.failReason = "/warp hub didn't move you";
                    return SequenceRunner.StepResult.FAIL;
                }
            }
            case LAND -> {
                // give the Hub a moment to load around us
                if (ticks > 40 && ("Hub".equalsIgnoreCase(NpcFinder.area(mc)) || ticks > 120)) {
                    Walker.stop();
                    set(Phase.WALK);
                }
            }
            case WALK -> {
                if (mc.gui.screen() != null) {
                    Walker.halt();
                    break;
                }
                Vec3 npc = npcSpot(mc);
                if (p.getEyePosition().distanceTo(npc.add(0.0, 1.0, 0.0)) <= REACH && NpcQuest.npcEntity(mc, place()) != null) {
                    Walker.stop();
                    set(Phase.CLICK);
                    break;
                }
                // far away: head for the NPC's area; close in: a free block next to it
                boolean near = p.position().distanceTo(npc) < 24.0;
                if (goal == null || near && goal.distanceTo(npc) > 4.0) {
                    goal = near ? freeSpot(mc, p, npc) : npc;
                    bestDist = 1.0E9;
                    sinceBetter = 0;
                    Walker.stop();
                }
                Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, goal, near ? 1.0 : 3.0, null);
                double d = p.position().distanceTo(goal);
                if (d < bestDist - 0.5) {
                    bestDist = d;
                    sinceBetter = 0;
                } else {
                    sinceBetter++;
                }
                if (s == Walker.Status.ARRIVED && near) {
                    // standing next to it but not in reach yet: try another side
                    if (p.getEyePosition().distanceTo(npc.add(0.0, 1.0, 0.0)) > REACH) {
                        badGoals.add(goal);
                        goal = null;
                    }
                } else if (s == Walker.Status.FAILED || sinceBetter > 200) {
                    // no path, or stuck for 10s: forget this spot and try another way round
                    com.ryclient.core.Log.log("bazaar", "%s going to %s, trying another spot", s == Walker.Status.FAILED ? "no path" : "stuck", goal);
                    badGoals.add(goal);
                    goal = null;
                    Walker.stop();
                    if (badGoals.size() > 8) {
                        end();
                        r.failReason = String.format(Locale.US, "couldn't find a way to the Bazaar NPC (%.0f blocks away)", p.position().distanceTo(npc));
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            }
            case CLICK -> {
                Entity npc = NpcQuest.npcEntity(mc, place());
                if (npc == null) {
                    if (ticks > 60) {
                        end();
                        r.failReason = "no Bazaar NPC found near " + String.format(Locale.US, "%.0f %.0f %.0f", place().x(), place().y(), place().z());
                        return SequenceRunner.StepResult.FAIL;
                    }
                    break;
                }
                Vec3 aim = npc.getBoundingBox().getCenter();
                float[] a = Rotator.anglesTo(p.getEyePosition(), aim);
                Rotator.lookAt(a[0], a[1]);
                // click once we face it, then again every second until the menu opens
                if ((ticks > 6 && !Rotator.busy() || ticks > 30) && ticks % 20 == 0 || ticks == 12) {
                    if (p.getEyePosition().distanceTo(aim) > REACH + 0.5) {
                        goal = null;
                        set(Phase.WALK);
                        break;
                    }
                    mc.gameMode.interact(p, npc, new EntityHitResult(npc, aim), InteractionHand.MAIN_HAND);
                    if (++clicks > 6) {
                        end();
                        r.failReason = "clicked the Bazaar NPC but no menu opened";
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            }
        }
        return SequenceRunner.StepResult.WAIT;
    }

    private static void startTrip(Minecraft mc, LocalPlayer p) {
        String area = NpcFinder.area(mc);
        if (area != null && !"Hub".equalsIgnoreCase(area)) {
            level = mc.level;
            from = p.position();
            set(Phase.WARP);
            p.connection.sendCommand("warp hub");
        } else {
            Walker.stop();
            set(Phase.WALK);
        }
    }

    /** The NPC itself once it's loaded (its name tag, failing that), else the wiki position. */
    static Vec3 npcSpot(Minecraft mc) {
        Entity e = NpcQuest.npcEntity(mc, place());
        if (e != null) {
            return e.position();
        }
        NpcWiki.Place pl = place();
        Vec3 spot = new Vec3(pl.x(), pl.y(), pl.z());
        if (mc.level != null) {
            Entity tag = null;
            double best = 30.0 * 30.0;
            for (Entity t : mc.level.entitiesForRendering()) {
                if (t instanceof net.minecraft.world.entity.decoration.ArmorStand && t.hasCustomName()) {
                    String n = ChatFormatting.stripFormatting(t.getCustomName().getString());
                    if (n != null && n.trim().equalsIgnoreCase("Bazaar") && t.position().distanceToSqr(spot) < best) {
                        best = t.position().distanceToSqr(spot);
                        tag = t;
                    }
                }
            }
            if (tag != null) {
                return new Vec3(tag.getX(), tag.getY() - 2.0, tag.getZ());
            }
        }
        return spot;
    }

    /** The nearest block next to the NPC we can stand on and reach it from, skipping spots that already failed. */
    static Vec3 freeSpot(Minecraft mc, LocalPlayer p, Vec3 npc) {
        net.minecraft.world.level.Level lv = mc.level;
        BlockPos base = BlockPos.containing(npc);
        Vec3 best = null;
        double bd = 1.0E9;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos at = base.offset(dx, dy, dz);
                    if (!stand(lv, at)) {
                        continue;
                    }
                    Vec3 v = Vec3.atBottomCenterOf(at);
                    if (v.add(0.0, 1.62, 0.0).distanceTo(npc.add(0.0, 1.0, 0.0)) > REACH - 0.3) {
                        continue;
                    }
                    boolean bad = false;
                    for (Vec3 b : badGoals) {
                        bad |= b.distanceTo(v) < 1.5;
                    }
                    double d = v.distanceTo(p.position()) + (bad ? 1000.0 : 0.0);
                    if (d < bd) {
                        bd = d;
                        best = v;
                    }
                }
            }
        }
        return best != null ? best : npc;
    }

    private static boolean stand(net.minecraft.world.level.Level lv, BlockPos at) {
        return !lv.getBlockState(at.below()).getCollisionShape(lv, at.below()).isEmpty()
            && lv.getBlockState(at).getCollisionShape(lv, at).isEmpty()
            && lv.getBlockState(at.above()).getCollisionShape(lv, at.above()).isEmpty()
            && lv.getFluidState(at).isEmpty();
    }

    private static void set(Phase to) {
        phase = to;
        ticks = 0;
    }

    private static void end() {
        if (phase == Phase.WALK || phase == Phase.CLICK) {
            Walker.stop();
            Rotator.settle();
        }
        phase = Phase.TRY;
    }
}
