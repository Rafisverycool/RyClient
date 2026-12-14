package com.ryclient.combat;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.HuntEther;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.LobbySwap;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Fighter {
    private static boolean running;
    private static boolean keyDown;
    private static int ticks;
    private static int cool;
    private static int kills;
    private static int chase;
    private static long startedAt;
    private static Vec3 home;
    private static String status = "Off";
    private static LivingEntity target;
    private static final Map<Integer, Long> skip = new HashMap<>();
    private static boolean warping;
    private static boolean noMana;
    private static int warpT;
    /** Ticks in reach of the target but with blocks in the way. */
    private static int blocked;

    private Fighter() {
    }

    private static ModConfig.Fighting cfg() {
        return ModConfig.get().fight;
    }

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    public static int kills() {
        return kills;
    }

    public static int progress() {
        return kills * 7 + chase;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(var0)
                    .executes(var0x -> {
                        toggle(Minecraft.getInstance());
                        return 1;
                    }))
                .then(ClientCommands.literal("start").executes(var0x -> {
                    start(Minecraft.getInstance());
                    return 1;
                })))
            .then(ClientCommands.literal("stop").executes(var0x -> {
                stop(Minecraft.getInstance(), "Stopped.");
                return 1;
            }));
    }

    public static void toggle(Minecraft var0) {
        if (running) {
            stop(var0, "Stopped.");
        } else {
            start(var0);
        }
    }

    public static void start(Minecraft var0) {
        if (var0.player != null && var0.level != null) {
            if (!RyClient.config().moduleOn("COMBAT")) {
                say(var0, ChatFormatting.RED, "the Combat module is off (Modules page).");
            } else {
                running = true;
                home = var0.player.position();
                startedAt = System.currentTimeMillis();
                ticks = 0;
                chase = 0;
                kills = 0;
                target = null;
                skip.clear();
                say(var0, ChatFormatting.GREEN, cfg().useLeash ? "started. Stays within " + cfg().leash + " blocks of here." : "started. Goes wherever the mobs are (no leash).");
            }
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            status = "Off";
            target = null;
            if (warping) {
                HuntEther.end(var0);
            }

            noMana = false;
            warping = false;
            Walker.stop();
            Rotator.settle();
            if (var1 != null) {
                say(var0, ChatFormatting.GRAY, var1 + " (" + kills + " killed)");
            }
        }
    }

    private static void say(Minecraft var0, ChatFormatting var1, String var2) {
        AltarMacro.say(var0, var1, "Combat: " + var2);
    }

    private static List<String> list(String var0) {
        ArrayList var1 = new ArrayList();
        if (var0 == null) {
            return var1;
        } else {
            for (String var5 : var0.split(",")) {
                if (!var5.isBlank()) {
                    var1.add(var5.trim().toLowerCase(Locale.ROOT));
                }
            }

            return var1;
        }
    }

    static boolean wanted(Minecraft var0, LivingEntity var1) {
        if (!(var1 instanceof ArmorStand)
            && var1.isAlive()
            && !(var1.getHealth() <= 0.0F)
            && var1 != var0.player
            && (!var1.isInvisible() || var1 instanceof Enemy)) {
            ModConfig.Fighting var2 = cfg();
            if (var1 instanceof Player && !var2.players) {
                return false;
            } else {
                String var3 = Catcher.nameOf(var0, var1).toLowerCase(Locale.ROOT);

                for (String var5 : list(var2.ignore)) {
                    if (var3.contains(var5)) {
                        return false;
                    }
                }

                List<String> var7 = list(var2.names);
                if (!var7.isEmpty()) {
                    for (String var6 : var7) {
                        if (var3.contains(var6)) {
                            return true;
                        }
                    }

                    return false;
                } else {
                    return !var2.hostileOnly || var1 instanceof Enemy || var1 instanceof Player;
                }
            }
        } else {
            return false;
        }
    }

    public static void tick(Minecraft var0) {
        int var1 = cfg().key;
        boolean var2 = var1 >= 0 && InputConstants.isKeyDown(var1);
        if (var2 && !keyDown && var0.gui.screen() == null && var0.player != null && (running || RyClient.config().moduleOn("COMBAT"))) {
            toggle(var0);
        }

        keyDown = var2;
        if (running) {
            LocalPlayer var3 = var0.player;
            if (var3 == null || var0.level == null) {
                stop(var0, null);
            } else if (var0.gui.screen() != null) {
                Walker.halt();
                status = "Paused while a menu is open";
            } else {
                ticks++;
                if (cool > 0) {
                    cool--;
                }

                if (warping) {
                    HuntEther.Result var4 = HuntEther.tick(var0, var3, HuntWarps.etherSlot(var3));
                    if (var4 == HuntEther.Result.GOING && ++warpT < 120 && target != null && target.isAlive()) {
                        return;
                    }

                    HuntEther.end(var0);
                    warping = false;
                    Log.log("fight", "warp to %s: %s", target == null ? "-" : target.getName().getString(), var4);
                    if (var4 == HuntEther.Result.FAILED && target != null) {
                        leave(target);
                    }

                    if (var4 == HuntEther.Result.NO_MANA) {
                        noMana = true;
                    }
                }

                long var10 = System.currentTimeMillis();
                skip.values().removeIf(var2x -> var2x < var10);
                if (target != null && (!target.isAlive() || target.isRemoved() || target.getHealth() <= 0.0F)) {
                    if (target.distanceTo(var3) < 8.0F) {
                        kills++;
                    }

                    target = null;
                    Walker.halt();
                }

                if (target != null && tooFar(target.position(), 2.0)) {
                    target = null;
                    Walker.halt();
                }

                if (target == null || ticks % 20 == 0) {
                    LivingEntity var6 = find(var0, var3);
                    if (var6 != target && (target == null || var6 != null && var6.distanceTo(var3) < target.distanceTo(var3) - 2.0F)) {
                        target = var6;
                        chase = 0;
                    }
                }

                if (target == null) {
                    Walker.halt();
                    Rotator.settle();
                    if (cfg().walk && cfg().useLeash && var3.position().distanceTo(home) > 3.0) {
                        status = "Nothing around: back to the start";
                        com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.COMBAT, var0, var3, home, 1.0, null);
                    } else {
                        status = "Looking for mobs";
                    }
                } else {
                    if (cfg().weaponSlot > 0 && var3.getInventory().getSelectedSlot() != cfg().weaponSlot - 1) {
                        PlayerActions.selectSlot(var3, cfg().weaponSlot - 1);
                        cool = Math.max(cool, 2);
                    }

                    chase++;
                    double var11 = reachTo(var3, target);
                    int mode = cfg().mode;
                    double reachUse = mode == 0 ? cfg().reach : cfg().abilityRange;
                    String var8 = Catcher.nameOf(var0, target);
                    var8 = var8.isEmpty() ? target.getName().getString() : var8;
                    boolean seen = canHit(var0, var3, target);
                    if (mode == 2 && var11 <= reachUse) {
                        // AOE ability: stand still, look straight down and right click
                        blocked = 0;
                        Walker.halt();
                        status = "AOE ability on " + var8;
                        Rotator.lookAt(var3.getYRot(), 90.0F);
                        if (var3.getXRot() > 80.0F) {
                            ability(var0, var3);
                        }
                        if (chase > 800) {
                            leave(target);
                        }
                    } else if (var11 <= reachUse && !seen) {
                        // close enough but a wall/block is in the way: walk right up to it (round the wall) instead
                        // of standing there swinging at a block
                        blocked++;
                        status = "Blocks in the way of " + var8 + ", moving";
                        Walker.Status ws = com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.COMBAT, var0, var3, target.position(), 0.8, target);
                        if (ws == Walker.Status.FAILED || blocked > 100) {
                            Log.log("fight", "can't get a clear hit on %s", var8);
                            blocked = 0;
                            leave(target);
                        }
                    } else if (!(var11 > reachUse)) {
                        blocked = 0;
                        Walker.halt();
                        Rotator.track(target);
                        if (mode == 1) {
                            status = "Ability on " + var8;
                            if (lookingAt(var3, target, 6.0)) {
                                ability(var0, var3);
                            }
                        } else {
                            status = "Fighting " + var8;
                            hit(var0, target);
                        }
                        if (chase > 800) {
                            leave(target);
                        }
                    } else if (!cfg().walk) {
                        target = null;
                    } else if (etherTo(var0, var3, var11)) {
                        status = "Etherwarping to " + var8 + " (" + Math.round(var11) + " blocks)";
                    } else {
                        status = "Going to " + var8 + " (" + Math.round(var11) + " blocks)";
                        Walker.Status var9 = com.ryclient.pathfinding.travel.Travel.walkTo(com.ryclient.pathfinding.travel.TravelModes.Module.COMBAT, var0, var3, target.position(), Math.max(1.0, reachUse - 0.8), target);
                        if (var9 == Walker.Status.FAILED || chase > 500) {
                            leave(target);
                        }

                        if (mode == 0 && var11 < cfg().reach + 2.5 && seen) {
                            hit(var0, target);
                        }
                    }
                }
            }
        }
    }

    private static boolean etherTo(Minecraft var0, LocalPlayer var1, double var2) {
        if ((cfg().blatant || ModConfig.get().rotation.blatant) && !noMana && !(var2 < 8.0) && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.COMBAT, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER)) {
            if (HuntWarps.etherSlot(var1) >= 0 && !LobbySwap.lowMana()) {
                BlockPos var4 = HuntEther.ground(var0, target.blockPosition().below(), 3);
                if (var4 != null && !tooFar(Vec3.atCenterOf(var4), 3.0)) {
                    Walker.halt();
                    HuntEther.begin(var4, 2.5);
                    warping = true;
                    warpT = 0;
                    Log.log("fight", "etherwarp to %s near %s", Log.p(var4), target.getName().getString());
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static boolean tooFar(Vec3 pos, double extra) {
        return cfg().useLeash && home != null && pos.distanceTo(home) > cfg().leash + extra;
    }

    private static void hit(Minecraft var0, LivingEntity var1) {
        if (var0.player != null && !canHit(var0, var0.player, var1)) {
            return;
        }
        boolean var2 = var0.hitResult instanceof EntityHitResult var4
            && (var4.getEntity() == var1 || var4.getEntity() instanceof LivingEntity var3 && wanted(var0, var3));
        if (var2 && cool == 0) {
            PlayerActions.attack(var0);
            cool = Math.max(1, 20 / Math.max(1, cfg().cps));
        }
    }

    private static long lastAbility;

    /** A real right click (the use key), no faster than the ability gap. */
    private static void ability(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        if (now - lastAbility >= Math.max(50, cfg().abilityGapMs)) {
            lastAbility = now;
            PlayerActions.useHeldItem(mc, p);
        }
    }

    /** True when the crosshair points within {@code deg} degrees of the mob's middle. */
    private static boolean lookingAt(LocalPlayer p, LivingEntity e, double deg) {
        Vec3 to = e.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
        return to.dot(p.getLookAngle()) >= Math.cos(Math.toRadians(deg));
    }

    private static void leave(LivingEntity var0) {
        skip.put(var0.getId(), System.currentTimeMillis() + 15000L);
        target = null;
        Walker.stop();
    }

    private static LivingEntity find(Minecraft var0, LocalPlayer var1) {
        LivingEntity var2 = null;
        double var3 = Double.MAX_VALUE;
        double var5 = cfg().walk ? cfg().range : cfg().reach + 0.5;

        for (Entity var8 : var0.level.entitiesForRendering()) {
            if (var8 instanceof LivingEntity var9 && !skip.containsKey(var8.getId())) {
                double var10 = var8.distanceTo(var1);
                double rank = var10 + (var10 <= var5 && var10 < var3 && !canHit(var0, var1, var9) ? 8.0 : 0.0);
                if (!(var10 > var5)
                    && !(rank >= var3)
                    && !tooFar(var8.position(), 0.0)
                    && !(Math.abs(var8.getY() - var1.getY()) > 6.0)
                    && wanted(var0, var9)) {
                    var3 = rank;
                    var2 = var9;
                }
            }
        }

        return var2;
    }

    /**
     * Line of sight: a straight line from your eyes reaches some part of the mob (middle, head, feet, sides) without
     * a block in the way. Uses the collision shape, so grass, flowers and open doors don't count as walls.
     */
    static boolean canHit(Minecraft mc, LocalPlayer p, Entity e) {
        if (mc.level == null) {
            return false;
        }
        Vec3 eye = p.getEyePosition();
        AABB b = e.getBoundingBox();
        Vec3 c = b.getCenter();
        double hx = b.getXsize() * 0.35;
        double hz = b.getZsize() * 0.35;
        Vec3[] pts = {
            c,
            new Vec3(c.x, b.maxY - 0.1, c.z),
            new Vec3(c.x, b.minY + 0.2, c.z),
            new Vec3(c.x + hx, c.y, c.z),
            new Vec3(c.x - hx, c.y, c.z),
            new Vec3(c.x, c.y, c.z + hz),
            new Vec3(c.x, c.y, c.z - hz)
        };
        for (Vec3 v : pts) {
            BlockHitResult h = mc.level.clip(new ClipContext(eye, v, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (h.getType() == HitResult.Type.MISS || h.getLocation().distanceToSqr(eye) >= v.distanceToSqr(eye) - 0.01) {
                return true;
            }
        }
        return false;
    }

    private static double reachTo(LocalPlayer var0, Entity var1) {
        Vec3 var2 = var0.getEyePosition();
        AABB var3 = var1.getBoundingBox();
        return var2.distanceTo(
            new Vec3(Math.clamp(var2.x, var3.minX, var3.maxX), Math.clamp(var2.y, var3.minY, var3.maxY), Math.clamp(var2.z, var3.minZ, var3.maxZ))
        );
    }

    public static List<String> around(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var1 != null && var0.level != null) {
            HashMap<String, Double> var2 = new HashMap<>();

            for (Entity var4 : var0.level.entitiesForRendering()) {
                if (var4 instanceof LivingEntity var5 && var4.distanceTo(var1) < 24.0F && wanted(var0, var5)) {
                    String var6 = Catcher.nameOf(var0, var5);
                    var2.merge(var6.isEmpty() ? var4.getName().getString() : var6, (double)var4.distanceTo(var1), Math::min);
                }
            }

            ArrayList<String> var7 = new ArrayList<>(var2.keySet());
            var7.sort(Comparator.comparingDouble(var2::get));
            return (List<String>)(var7.size() > 8 ? var7.subList(0, 8) : var7);
        } else {
            return List.of();
        }
    }

    public static void draw() {
        if (running && target != null) {
            Gizmos.cuboid(target.getBoundingBox(), GizmoStyle.strokeAndFill(-495247, 2.0F, 553152881));
        }
    }
}
