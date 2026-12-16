package com.ryclient.pathfinding;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.UserInput;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.hunting.Hunter;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import java.util.Optional;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class WarpTo {
    private static BlockPos goal;
    private static Entity follow;
    private static long startedAt;
    private static int retargets;
    private static int ticks;
    private static boolean keyDown;
    private static String status = "";
    private static boolean swapped;

    private WarpTo() {
    }

    public static boolean running() {
        return goal != null;
    }

    public static String status() {
        return status;
    }

    private static ModConfig.Rotation cfg() {
        return ModConfig.get().rotation;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        pick(Minecraft.getInstance());
                        return 1;
                    }))
                .then(ClientCommands.literal("stop").executes(var0x -> {
                    stop(Minecraft.getInstance(), "Stopped.");
                    return 1;
                })))
            .then(ClientCommands.argument("xyz", StringArgumentType.greedyString()).executes(var0x -> {
                Minecraft var1 = Minecraft.getInstance();
                String[] var2 = StringArgumentType.getString(var0x, "xyz").trim().split("[\\s,]+");
                LocalPlayer var3 = var1.player;
                if (var3 == null) {
                    return 1;
                } else {
                    try {
                        if (var2.length != 3) {
                            throw new NumberFormatException();
                        }

                        BlockPos var4 = BlockPos.containing(
                            coord(var2[0], var3.getBlockX()), coord(var2[1], var3.getBlockY()), coord(var2[2], var3.getBlockZ())
                        );
                        start(var1, var4, null);
                    } catch (NumberFormatException var51) {
                        AltarMacro.say(var1, ChatFormatting.RED, "Use /h warp (what you look at) or /h warp <x> <y> <z>.");
                    }

                    return 1;
                }
            }));
    }

    private static double coord(String var0, int var1) {
        return var0.startsWith("~") ? var1 + (var0.length() > 1 ? Double.parseDouble(var0.substring(1)) : 0.0) : Double.parseDouble(var0);
    }

    public static void pick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var1 != null && var0.level != null) {
            Vec3 var2 = var1.getEyePosition();
            Vec3 var3 = var1.getViewVector(1.0F);
            Vec3 var4 = var2.add(var3.scale(200.0));
            BlockHitResult var5 = var0.level.clip(new ClipContext(var2, var4, Block.OUTLINE, Fluid.NONE, var1));
            double var6 = var5.getType() == Type.BLOCK ? var5.getLocation().distanceTo(var2) : 200.0;
            Entity var8 = null;
            double var9 = var6;

            for (Entity var12 : var0.level.entitiesForRendering()) {
                if (var12 != var1 && var12 instanceof LivingEntity && !(var12 instanceof ArmorStand) && var12.isAlive()) {
                    Optional var13 = var12.getBoundingBox().inflate(0.3).clip(var2, var4);
                    if (!var13.isEmpty()) {
                        double var14 = ((Vec3)var13.get()).distanceTo(var2);
                        if (var14 < var9) {
                            var9 = var14;
                            var8 = var12;
                        }
                    }
                }
            }

            if (var8 != null) {
                start(var0, null, var8);
            } else if (var5.getType() == Type.BLOCK) {
                start(var0, var5.getBlockPos(), null);
            } else {
                AltarMacro.say(var0, ChatFormatting.RED, "Warp: nothing under your crosshair (up to 200 blocks).");
            }
        }
    }

    /** For a macro that walks the last bit itself: lands near the spot instead of teleporting again to be exactly on it. */
    public static void startNear(Minecraft mc, BlockPos spot) {
        spot = easierEdge(mc, spot);
        start(mc, spot, null);
        if (running()) {
            near = true;
            HuntEther.walksRest();
        }
    }

    private static boolean near;
    /** The first hop of this warp has been checked (see tick). */
    private static boolean firstChecked;
    private static BlockPos checkedHop;

    /** Solid blocks (not leaves) above this landing within 12 blocks: a cave or an overhang. */
    static boolean covered(Minecraft mc, BlockPos land) {
        net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int dy = 3; dy <= 12; dy++) {
            m.set(land.getX(), land.getY() + dy, land.getZ());
            net.minecraft.world.level.block.state.BlockState st = mc.level.getBlockState(m);
            if (!st.getCollisionShape(mc.level, m).isEmpty() && !(st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)) {
                return true;
            }
        }
        return false;
    }

    // --- mana budget ----------------------------------------------------------------------------------------------
    /** Mana an etherwarp costs: from the item's lore ("Ether Transmission ... Mana Cost: N"), else learned. */
    private static double learnedCost = 180.0;
    private static int lastMana = -1;

    /** The Ether Transmission mana cost written on the warp item in your hotbar, or -1 if it can't be read. */
    static int loreCost(LocalPlayer p) {
        int slot = HuntWarps.etherSlot(p);
        if (slot < 0) {
            return -1;
        }
        boolean ether = false;
        for (String line : com.ryclient.core.inventory.InventoryHelper.lore(p.getInventory().getItem(slot))) {
            String l = line.replaceAll("§.", "");
            if (l.contains("Ether Transmission")) {
                ether = true;
            } else if (ether && l.contains("Ability:")) {
                break; // the next ability: the cost wasn't listed under Ether Transmission
            }
            if (ether) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("Mana Cost:\\s*([\\d,]+)").matcher(l);
                if (m.find()) {
                    return Integer.parseInt(m.group(1).replace(",", ""));
                }
            }
        }
        return -1;
    }

    public static double etherCost(LocalPlayer p) {
        int lore = p == null ? -1 : loreCost(p);
        return lore > 0 ? lore : learnedCost;
    }

    /** Learns the real cost from how much mana a click took (the lore misses mana-cost reductions sometimes). */
    private static void learnCost(LocalPlayer p) {
        int m = Hunter.mana();
        if (lastMana >= 0 && m >= 0 && lastMana - m >= 40) {
            learnedCost = learnedCost * 0.6 + (lastMana - m) * 0.4;
        }
        lastMana = m;
    }

    /** Enough mana for a warp chain of about this length (each hop ~45 blocks), with one hop's worth to spare? */
    public static boolean affordable(LocalPlayer p, double dist) {
        int mana = Hunter.mana();
        if (mana < 0) {
            return true; // can't read it: let the warp's own "out of mana" handling deal with it
        }
        int hops = Math.max(1, (int) Math.ceil(dist / 45.0));
        return mana >= hops * etherCost(p);
    }

    /**
     * The landing block's top can be nearly out of sight (deep on a ledge above you): the click then misses again
     * and again. Land instead on the closest block within 4 of it whose top you can clearly see (usually the edge
     * facing you) and walk the rest.
     */
    static BlockPos easierEdge(Minecraft mc, BlockPos spot) {
        net.minecraft.client.player.LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return spot;
        }
        net.minecraft.world.phys.Vec3 eye = p.position().add(0.0, EtherRay.eyeHeight(mc), 0.0);
        BlockPos land = HuntEther.landing(mc, spot) ? spot : HuntEther.ground(mc, spot, 3);
        if (land == null || topSeen(mc, p, eye, land) >= 0.3) {
            return spot;
        }
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -3; dy <= 2; dy++) {
                    BlockPos c = land.offset(dx, dy, dz);
                    double off = Math.sqrt(dx * dx + dz * dz + dy * dy);
                    if (off > 4.5 || off + 0.0 >= bestScore || eye.distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(c)) > 55.0
                        || !HuntEther.landing(mc, c) || EtherRay.isDead(c)) {
                        continue;
                    }
                    double seen = topSeen(mc, p, eye, c);
                    if (seen < 0.4) {
                        continue;
                    }
                    double score = off + (1.0 - seen) * 2.0;
                    if (score < bestScore) {
                        bestScore = score;
                        best = c;
                    }
                }
            }
        }
        if (best != null) {
            com.ryclient.core.Log.log("ether", "landing %s is hard to hit from here: warping to the edge %s instead", com.ryclient.core.Log.p(land), com.ryclient.core.Log.p(best));
            return best;
        }
        return spot;
    }

    /**
     * How much of a block you can hit from the eye (0-1): rays at 27 points spread through it, counted when the
     * first thing they hit is that block, on any face. Etherwarp lands on top of whatever block you aim at, so a
     * ledge's edge block works through its side even when its top is out of sight.
     */
    static double topSeen(Minecraft mc, net.minecraft.client.player.LocalPlayer p, net.minecraft.world.phys.Vec3 eye, BlockPos b) {
        int hits = 0;
        double[] o = {0.15, 0.5, 0.85};
        for (double x : o) {
            for (double y : o) {
                for (double z : o) {
                    net.minecraft.world.phys.Vec3 pt = new net.minecraft.world.phys.Vec3(b.getX() + x, b.getY() + y, b.getZ() + z);
                    net.minecraft.world.phys.Vec3 end = eye.add(pt.subtract(eye).scale(1.02));
                    net.minecraft.world.phys.BlockHitResult h = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, end,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
                    if (h.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && h.getBlockPos().equals(b)) {
                        hits++;
                    }
                }
            }
        }
        return hits / 27.0;
    }

    public static void start(Minecraft var0, BlockPos var1, Entity var2) {
        near = false;
        LocalPlayer var3 = var0.player;
        if (var3 != null && var0.level != null) {
            if (HuntWarps.etherSlot(var3) < 0) {
                AltarMacro.say(var0, ChatFormatting.RED, "Warp: no Aspect of the Void (or End) in your hotbar.");
            } else {
                if (Hunter.running()) {
                    Hunter.stop(var0, null);
                }

                if (GoTo.running()) {
                    GoTo.stop(var0, null);
                }

                double far = var3.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(var1));
                if (!affordable(var3, far)) {
                    com.ryclient.core.Log.log("ether", "not enough mana for %.0f blocks of warping (%d mana, %.0f a warp): walking instead",
                        far, Hunter.mana(), etherCost(var3));
                    return;
                }
                Walker.stop();
                follow = var2;
                BlockPos var4 = var2 != null ? landNear(var0, var2) : (HuntEther.landing(var0, var1) ? var1 : HuntEther.ground(var0, var1, 3));
                if (var4 == null) {
                    AltarMacro.say(
                        var0,
                        ChatFormatting.RED,
                        "Warp: nowhere to stand " + (var2 != null ? "next to " + var2.getName().getString() : "at " + var1.toShortString()) + "."
                    );
                } else {
                    goal = var4;
                    firstChecked = false;
                    checkedHop = null;
                    ticks = 0;
                    retargets = 0;
                    startedAt = System.currentTimeMillis();
                    HuntEther.begin(var4);
                    AltarMacro.say(
                        var0,
                        ChatFormatting.AQUA,
                        String.format(
                            Locale.US,
                            "Warping to %s (%.0f blocks). Touch any key to cancel.",
                            var2 != null ? var2.getName().getString() : var4.toShortString(),
                            var3.position().distanceTo(Vec3.atCenterOf(var4))
                        )
                    );
                }
            }
        }
    }

    private static BlockPos landNear(Minecraft var0, Entity var1) {
        BlockPos var2 = var1.blockPosition().below();
        return HuntEther.landing(var0, var2) ? var2 : HuntEther.ground(var0, var2, 3);
    }

    public static void stop(Minecraft var0, String var1) {
        com.ryclient.pathfinding.training.TravelReport.stopped(var1);
        if (running()) {
            goal = null;
            follow = null;
            HuntEther.end(var0);
            Rotator.settle();
            status = "";
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Warp: " + var1);
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (var0.player != null) {
            learnCost(var0.player);
        }
        int var1 = cfg().warpKey;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null) {
            if (running()) {
                stop(var0, "Stopped.");
            } else {
                pick(var0);
            }
        }

        keyDown = var2;
        if (running()) {
            LocalPlayer var3 = var0.player;
            if (var3 != null && var0.level != null) {
                if (UserInput.lastPress() > startedAt + 400L && !var2) {
                    stop(var0, "Stopped: you took over.");
                } else if (var0.gui.screen() != null) {
                    HuntEther.pause(var0);
                } else if (LobbySwap.active()) {
                    status = LobbySwap.status();
                    swapped = true;
                    HuntEther.pause(var0);
                    startedAt = System.currentTimeMillis();
                } else {
                    if (swapped) {
                        swapped = false;
                        HuntEther.begin(goal);
                        if (near) {
                            HuntEther.walksRest();
                        }
                    }

                    ticks++;
                    if (follow != null
                        && follow.isAlive()
                        && follow.position().distanceTo(Vec3.atBottomCenterOf(goal.above())) > 6.0
                        && retargets < 5
                        && ticks % 10 == 0) {
                        BlockPos var4 = landNear(var0, follow);
                        if (var4 != null) {
                            goal = var4;
                            retargets++;
                            HuntEther.begin(var4);
                        }
                    }

                    // landed close to where it's going (a warp that "walks the rest"): done, walk the last bit. It
                    // used to replan from here and sometimes turned round to warp somewhere further from the tree
                    if (near && follow == null && ticks > 2 && var3.onGround()
                        && var3.position().distanceTo(Vec3.atBottomCenterOf(goal.above())) <= 6.0
                        && var3.getY() >= goal.getY() - 1.0) { // not down in a pit below it
                        com.ryclient.core.Log.log("ether", "landed %.1f blocks from %s: close enough, walking the rest",
                            var3.position().distanceTo(Vec3.atBottomCenterOf(goal.above())), com.ryclient.core.Log.p(goal));
                        goal = null;
                        HuntEther.end(var0);
                        Rotator.settle();
                        return;
                    }

                    HuntEther.Result var8 = HuntEther.tick(var0, var3, HuntWarps.etherSlot(var3));
                    // a short warp (walks the rest) whose first hop lands further from the goal than you are now:
                    // it went up and behind you, then turned all the way round (a 12 block trip spun ~200 degrees
                    // and cost 2 warps). Walk instead (the walker's AOTV hops take the clear stretches)
                    BlockPos first = HuntEther.nextHop();
                    // every hop of a "walk the rest" warp: never down into a cave/pit below the destination (it
                    // warped into a hollow 5 blocks under the ledge, couldn't see the ledge any more and got stuck)
                    if (near && follow == null && first != null && !first.equals(checkedHop) && !first.equals(goal)) {
                        checkedHop = first;
                        boolean roofed = covered(var0, first) && !covered(var0, goal);
                        // only a hop that takes you DOWN into a pit counts: a hop above where you stand is a step of
                        // the climb up to a high goal (a tree log 7 up: dropping the warp made it walk a 76 block
                        // detour the wrong way, off ledges, and give up)
                        boolean descends = first.getY() + 1 < var3.getY() - 1.0;
                        // a roof over a hop at your height or above is a tree canopy, not a cave: keep warping (it
                        // stopped under a canopy and tried to walk 9 blocks up into the tree, jumping about for ages)
                        if (roofed && descends || (descends && first.getY() < goal.getY() - 3)) {
                            com.ryclient.core.Log.log("ether", "next hop %s is %s: stopping here and walking instead",
                                com.ryclient.core.Log.p(first), roofed ? "under a roof (cave)" : "far below " + com.ryclient.core.Log.p(goal));
                            goal = null;
                            HuntEther.end(var0);
                            Rotator.settle();
                            return;
                        }
                    }
                    if (near && follow == null && first != null && !firstChecked) {
                        firstChecked = true;
                        Vec3 g = Vec3.atBottomCenterOf(goal.above());
                        double now = var3.position().distanceTo(g);
                        // a first hop of a block or two (a step aside to see the top of a ledge right above you) is
                        // fine: it stood under a tree on a ledge 9 up, threw that warp away, walked and got stuck
                        boolean reposition = Vec3.atBottomCenterOf(first.above()).distanceTo(var3.position()) <= 3.0;
                        boolean climb = g.y - var3.getY() >= 3.0;
                        if (now < 30.0 && !first.equals(goal) && !reposition && !climb
                            && Vec3.atBottomCenterOf(first.above()).distanceTo(g) > now - 1.0) {
                            com.ryclient.core.Log.log("ether", "first hop %s goes away from %s (%.0f blocks off): walking instead",
                                com.ryclient.core.Log.p(first), com.ryclient.core.Log.p(goal), now);
                            goal = null;
                            HuntEther.end(var0);
                            Rotator.settle();
                            return;
                        }
                    }
                    int var5 = HuntEther.hopsLeft();
                    status = var5 < 0 ? "Planning warps" : "Warping (" + var5 + " to go)";
                    if (var8 == HuntEther.Result.NO_MANA) {
                        if (!LobbySwap.enabled() || !LobbySwap.begin(var0)) {
                            stop(var0, "out of mana.");
                        }
                    } else if (var8 == HuntEther.Result.DONE) {
                        double var6 = (System.currentTimeMillis() - startedAt) / 1000.0;
                        goal = null;
                        follow = null;
                        HuntEther.end(var0);
                        Rotator.settle();
                        AltarMacro.say(var0, ChatFormatting.GREEN, String.format(Locale.US, "Warp: there in %.1f s.", var6));
                    } else if (var8 == HuntEther.Result.FAILED || ticks > 1200) {
                        stop(var0, "couldn't get there by etherwarp (no landing spot it can see, or out of mana).");
                    }
                }
            } else {
                goal = null;
            }
        }
    }

    public static void draw() {
        if (running()) {
            Gizmos.cuboid(new AABB(goal), GizmoStyle.strokeAndFill(-5796870, 2.0F, 816286714));
            if (follow != null) {
                Gizmos.cuboid(follow.getBoundingBox(), GizmoStyle.strokeAndFill(-5796870, 1.5F, 0));
            }
        }
    }
}
