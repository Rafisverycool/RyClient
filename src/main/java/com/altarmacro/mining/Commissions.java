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
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Commissions {
    public static final List<Commissions.Area> AREAS = List.of(
        new Commissions.Area("royal", "Royal Mines", 170, 150, 30),
        new Commissions.Area("lava", "Lava Springs", 60, 197, -15),
        new Commissions.Area("cliffside", "Cliffside Veins", 40, 128, 40),
        new Commissions.Area("rampart", "Rampart's Quarry", -100, 150, -20),
        new Commissions.Area("upper", "Upper Mines", -130, 174, -50),
        new Commissions.Area("walkers", "Glacite Walkers (Great Ice Wall)", 0, 127, 160),
        new Commissions.Area("goblins", "Goblins (Goblin Burrows)", -138, 143, 141)
    );
    private static boolean running;
    private static Commissions.Phase phase;
    private static Commissions.Job job;
    private static int ticks;
    private static int tries;
    private static int menuWait;
    private static Vec3 warpFrom;
    private static long phaseAt;
    private static Entity npc;
    private static Entity mob;
    private static int claimed;
    private static int done;
    private static String status = "Off";
    private static boolean completed;
    private static int nextHit;
    private static final Pattern AREA_MINE = Pattern.compile("^(Royal Mines|Lava Springs|Cliffside Veins|Rampart's Quarry|Upper Mines) (Mithril|Titanium)$");
    private static final String[] GOBLIN_NAMES = new String[]{"Goblin", "Knifethrower", "Fireslinger", "Weakling"};

    private Commissions() {
    }

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    public static int claimed() {
        return claimed;
    }

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String var0) {
        LiteralArgumentBuilder var1 = ClientCommands.literal("spot");

        for (Commissions.Area var3 : AREAS) {
            var1.then(((LiteralArgumentBuilder)ClientCommands.literal(var3.key()).executes(var1x -> {
                setSpot(Minecraft.getInstance(), var3, false);
                return 1;
            })).then(ClientCommands.literal("reset").executes(var1x -> {
                setSpot(Minecraft.getInstance(), var3, true);
                return 1;
            })));
        }

        var1.then(ClientCommands.literal("emissary").executes(var0x -> {
            Minecraft var1x = Minecraft.getInstance();
            if (var1x.player == null) {
                return 0;
            } else {
                BlockPos var2 = var1x.player.blockPosition();
                cfg().emissaryX = var2.getX();
                cfg().emissaryY = var2.getY();
                cfg().emissaryZ = var2.getZ();
                ModConfig.get().save();
                AltarMacro.say(var1x, ChatFormatting.GREEN, "Emissary spot set to " + var2.toShortString() + ".");
                return 1;
            }
        }));
        return (LiteralArgumentBuilder<FabricClientCommandSource>)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                            var0
                        )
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
                })))
            .then(var1);
    }

    private static void setSpot(Minecraft var0, Commissions.Area var1, boolean var2) {
        if (var0.player != null) {
            if (var2) {
                cfg().commSpots.remove(var1.key());
            } else {
                BlockPos var3 = var0.player.blockPosition();
                cfg().commSpots.put(var1.key(), var3.getX() + " " + var3.getY() + " " + var3.getZ());
            }

            ModConfig.get().save();
            AltarMacro.say(
                var0, ChatFormatting.GREEN, var1.name() + (var2 ? " spot back to the built-in one: " : " spot set to ") + spot(var1).toShortString() + "."
            );
        }
    }

    public static BlockPos spot(Commissions.Area var0) {
        String var1 = cfg().commSpots.get(var0.key());
        if (var1 != null) {
            try {
                String[] var2 = var1.trim().split("\\s+");
                return new BlockPos(Integer.parseInt(var2[0]), Integer.parseInt(var2[1]), Integer.parseInt(var2[2]));
            } catch (RuntimeException var3) {
            }
        }

        return new BlockPos(var0.x(), var0.y(), var0.z());
    }

    public static boolean customSpot(Commissions.Area var0) {
        return cfg().commSpots.containsKey(var0.key());
    }

    private static Commissions.Area area(String var0) {
        for (Commissions.Area var2 : AREAS) {
            if (var2.key().equals(var0)) {
                return var2;
            }
        }

        return null;
    }

    private static BlockPos emissary() {
        return new BlockPos(cfg().emissaryX, cfg().emissaryY, cfg().emissaryZ);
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
            if (Routes.running()) {
                Routes.stop(var0, null);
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
            done = 0;
            claimed = 0;
            job = null;
            toEmissary(var0);
            AltarMacro.say(
                var0,
                ChatFormatting.AQUA,
                "Commission macro on: claiming and doing commissions. "
                    + (cfg().toggleKey >= 0 ? "Press " + Ui.keyName(cfg().toggleKey) : "/h comm")
                    + " to stop."
            );
        }
    }

    public static void stop(Minecraft var0, String var1) {
        if (running) {
            running = false;
            Miner.stop(var0, null);
            Walker.stop();
            Rotator.release();
            Rotator.settle();
            var0.options.keyAttack.setDown(false);
            mob = null;
            npc = null;
            job = null;
            status = "Off";
            if (var1 != null) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Commissions: " + var1 + " (" + claimed + " claimed)");
            }
        }
    }

    private static void set(Commissions.Phase var0, String var1) {
        phase = var0;
        status = var1;
        ticks = 0;
        phaseAt = System.currentTimeMillis();
    }

    private static void toEmissary(Minecraft var0) {
        Miner.stop(var0, null);
        Walker.stop();
        Rotator.release();
        mob = null;
        tries = 0;
        if (var0.player != null && var0.player.position().distanceTo(Vec3.atCenterOf(emissary())) < 60.0) {
            set(Commissions.Phase.TO_EMISSARY, "Walking to the Emissary");
        } else {
            set(Commissions.Phase.WARP, "Warping to the Forge");
        }
    }

    public static void onChat(String var0) {
        if (running) {
            String var1 = ChatFormatting.stripFormatting(var0);
            if (var1 != null && var1.contains("Commission Complete")) {
                completed = true;
            }
        }
    }

    public static void tick(Minecraft var0) {
        if (running) {
            LocalPlayer var1 = var0.player;
            if (var1 != null && var0.level != null) {
                ticks++;
                if (completed && (phase == Commissions.Phase.MINE || phase == Commissions.Phase.SLAY || phase == Commissions.Phase.GO)) {
                    completed = false;
                    done++;
                    AltarMacro.say(
                        var0, ChatFormatting.GREEN, "Commission done" + (job != null ? ": " + job.name() : "") + ". Back to the Emissary to claim it."
                    );
                    toEmissary(var0);
                }

                switch (phase) {
                    case WARP:
                        warp(var0, var1);
                        break;
                    case TO_EMISSARY:
                        if (var0.gui.screen() != null) {
                            return;
                        }

                        Walker.Status var2 = Walker.walkTo(var0, var1, Vec3.atBottomCenterOf(emissary()), 2.2, null);
                        if (var2 == Walker.Status.ARRIVED) {
                            Walker.halt();
                            tries = 0;
                            npc = null;
                            set(Commissions.Phase.CLICK, "Talking to the Emissary");
                        } else if (var2 == Walker.Status.FAILED || ticks > 1800) {
                            stop(var0, "Couldn't walk to the Emissary (" + emissary().toShortString() + "). Stand by it and use /h comm spot emissary.");
                        }
                        break;
                    case CLICK:
                        click(var0, var1);
                        break;
                    case MENU:
                        menu(var0, var1);
                        break;
                    case GO:
                        go(var0, var1);
                        break;
                    case MINE:
                        if (!Miner.running()) {
                            startJob(var0);
                        }

                        status = "Doing " + job.name() + ": " + Miner.status();
                        if (ticks > 24000) {
                            AltarMacro.say(var0, ChatFormatting.YELLOW, "Still not done after 20 minutes: checking the Emissary again.");
                            toEmissary(var0);
                        }
                        break;
                    case SLAY:
                        slay(var0, var1);
                }
            } else {
                running = false;
                Walker.stop();
            }
        }
    }

    private static void warp(Minecraft var0, LocalPlayer var1) {
        if (var0.gui.screen() == null) {
            if (ticks == 1) {
                if (tries >= 3) {
                    stop(var0, "/warp forge didn't move me 3 times. Is the Forge unlocked?");
                    return;
                }

                tries++;
                warpFrom = var1.position();
                if (var0.getConnection() != null) {
                    var0.getConnection().sendCommand("warp forge");
                }
            } else if (warpFrom != null && var1.position().distanceTo(warpFrom) > 8.0) {
                if (ticks > 30) {
                    set(Commissions.Phase.TO_EMISSARY, "Walking to the Emissary");
                }
            } else if (ticks > 160) {
                ticks = 0;
            }
        }
    }

    private static void click(Minecraft var0, LocalPlayer var1) {
        if (var0.gui.screen() instanceof AbstractContainerScreen && InventoryHelper.screenTitleContains(var0, "Commission")) {
            Rotator.release();
            menuWait = 0;
            set(Commissions.Phase.MENU, "Reading commissions");
        } else if (var0.gui.screen() == null) {
            if (npc == null || !npc.isAlive() || ticks % 40 == 0) {
                npc = findNpc(var0);
            }

            if (npc == null) {
                if (ticks > 100) {
                    stop(var0, "No Emissary near " + emissary().toShortString() + ". Stand by it and use /h comm spot emissary.");
                }
            } else if (var1.distanceTo(npc) > 3.6) {
                Walker.walkTo(var0, var1, npc.position(), 2.0, npc);
            } else {
                Walker.halt();
                Rotator.track(npc);
                boolean var2 = var0.hitResult instanceof EntityHitResult var3 && var3.getEntity() == npc || var0.crosshairPickEntity == npc;
                if (var2 && !Rotator.busy() && ticks % 30 == 10) {
                    PlayerActions.useHeldItem(var0, var1);
                    if (++tries > 6) {
                        stop(var0, "The Emissary didn't open its menu.");
                    }
                }
            }
        }
    }

    private static Entity findNpc(Minecraft var0) {
        Vec3 var1 = Vec3.atBottomCenterOf(emissary());
        Entity var2 = null;
        double var3 = 4.5;

        for (Entity var6 : var0.level.entitiesForRendering()) {
            if (var6 != var0.player && !(var6 instanceof ArmorStand) && var6 instanceof LivingEntity) {
                double var7 = var6.position().distanceTo(var1);
                if (var7 < var3) {
                    var3 = var7;
                    var2 = var6;
                }
            }
        }

        return var2;
    }

    private static void menu(Minecraft var0, LocalPlayer var1) {
        if (var0.gui.screen() instanceof AbstractContainerScreen var2) {
            if (++menuWait >= 8 + ThreadLocalRandom.current().nextInt(5)) {
                menuWait = 0;
                ArrayList<Slot> var8 = new ArrayList<>();

                for (Slot var5 : var2.getMenu().slots) {
                    if (!(var5.container instanceof Inventory) && !var5.getItem().isEmpty() && InventoryHelper.name(var5.getItem()).contains("Commission #")) {
                        var8.add(var5);
                    }
                }

                if (var8.isEmpty()) {
                    if (ticks > 60) {
                        var1.closeContainer();
                        stop(var0, "Couldn't read any commissions in that menu.");
                    }
                } else {
                    for (Slot var11 : var8) {
                        List<String> var6 = InventoryHelper.lore(var11.getItem());
                        boolean var7 = var6.stream().anyMatch(var0x -> var0x.contains("COMPLETED") || var0x.contains("Click to claim"));
                        if (var7) {
                            InventoryHelper.click(var0, var2.getMenu().slots.indexOf(var11), 0, ContainerInput.PICKUP);
                            claimed++;
                            status = "Claimed " + claimed;
                            return;
                        }
                    }

                    Commissions.Job var10 = null;

                    for (Slot var13 : var8) {
                        Commissions.Job var14 = parse(InventoryHelper.lore(var13.getItem()));
                        if (var14 != null
                            && (cfg().commSlayers || var14.kind() != Commissions.Kind.WALKERS && var14.kind() != Commissions.Kind.GOBLINS)
                            && (var10 == null || var14.kind().ordinal() < var10.kind().ordinal())) {
                            var10 = var14;
                        }
                    }

                    var1.closeContainer();
                    if (var10 == null) {
                        stop(var0, "None of the open commissions is one I can do.");
                    } else {
                        job = var10;
                        completed = false;
                        AltarMacro.say(
                            var0,
                            ChatFormatting.AQUA,
                            "Next commission: " + job.name() + (job.area() != null ? " at " + spot(job.area()).toShortString() : "") + "."
                        );
                        set(Commissions.Phase.GO, "Going to " + (job.area() != null ? job.area().name() : "mine"));
                    }
                }
            }
        } else if (ticks > 10) {
            toEmissary(var0);
        }
    }

    private static Commissions.Job parse(List<String> var0) {
        for (String var2 : var0) {
            String var3 = var2.trim();
            Matcher var4 = AREA_MINE.matcher(var3);
            if (var4.matches()) {
                Commissions.Area var5 = null;

                for (Commissions.Area var7 : AREAS) {
                    if (var7.name().equals(var4.group(1))) {
                        var5 = var7;
                    }
                }

                return new Commissions.Job(var4.group(2).equals("Titanium") ? Commissions.Kind.TITANIUM : Commissions.Kind.MITHRIL, var5, var3);
            }

            if (var3.equals("Titanium Miner")) {
                return new Commissions.Job(Commissions.Kind.TITANIUM, null, var3);
            }

            if (var3.equals("Mithril Miner")) {
                return new Commissions.Job(Commissions.Kind.MITHRIL, null, var3);
            }

            if (var3.equals("Glacite Walker Slayer") || var3.equals("Ice Walker Slayer")) {
                return new Commissions.Job(Commissions.Kind.WALKERS, area("walkers"), var3);
            }

            if (var3.equals("Goblin Slayer")) {
                return new Commissions.Job(Commissions.Kind.GOBLINS, area("goblins"), var3);
            }
        }

        return null;
    }

    private static void go(Minecraft var0, LocalPlayer var1) {
        if (var0.gui.screen() == null) {
            if (job.area() == null) {
                Commissions.Area var2 = null;
                double var3 = Double.MAX_VALUE;

                for (Commissions.Area var6 : AREAS) {
                    if (!var6.key().equals("walkers") && !var6.key().equals("goblins")) {
                        double var7 = var1.position().distanceTo(Vec3.atCenterOf(spot(var6)));
                        if (var7 < var3) {
                            var3 = var7;
                            var2 = var6;
                        }
                    }
                }

                job = new Commissions.Job(job.kind(), var2, job.name());
            }

            Walker.Status var9 = Walker.walkTo(var0, var1, Vec3.atBottomCenterOf(spot(job.area())), 4.0, null);
            status = "Walking to " + job.area().name();
            if (var9 == Walker.Status.ARRIVED) {
                Walker.halt();
                startJob(var0);
            } else if (var9 == Walker.Status.FAILED || ticks > 3600) {
                stop(
                    var0,
                    "Couldn't walk to "
                        + job.area().name()
                        + " ("
                        + spot(job.area()).toShortString()
                        + "). Stand there and use /h comm spot "
                        + job.area().key()
                        + "."
                );
            }
        }
    }

    private static void startJob(Minecraft var0) {
        if (job.kind() != Commissions.Kind.WALKERS && job.kind() != Commissions.Kind.GOBLINS) {
            PlayerActions.selectSlot(var0.player, cfg().pickaxeSlot);
            boolean var1 = job.kind() == Commissions.Kind.TITANIUM;
            Miner.drive(var0, Miner.Mode.MITHRIL, List.of(), var0x -> true, spot(job.area()), 40.0, false, true);
            if (var1 && !cfg().titanium) {
                AltarMacro.say(var0, ChatFormatting.GRAY, "Tip: turn on Prioritize titanium for titanium commissions.");
            }

            set(Commissions.Phase.MINE, "Doing " + job.name());
        } else {
            PlayerActions.selectSlot(var0.player, job.kind() == Commissions.Kind.WALKERS ? cfg().pickaxeSlot : cfg().weaponSlot);
            mob = null;
            set(Commissions.Phase.SLAY, "Slaying for " + job.name());
        }
    }

    private static void slay(Minecraft var0, LocalPlayer var1) {
        if (var0.gui.screen() != null) {
            var0.options.keyAttack.setDown(false);
            Walker.halt();
        } else {
            if (mob == null || !mob.isAlive() || mob instanceof LivingEntity var2 && var2.getHealth() <= 0.0F || ticks % 60 == 0) {
                Entity var9 = findMob(var0, var1);
                if (var9 != mob) {
                    Rotator.release();
                }

                mob = var9;
            }

            if (mob == null) {
                status = "Looking for " + (job.kind() == Commissions.Kind.WALKERS ? "Glacite Walkers" : "Goblins");
                Vec3 var8 = Vec3.atBottomCenterOf(spot(job.area()));
                if (var1.position().distanceTo(var8) > 6.0) {
                    Walker.walkTo(var0, var1, var8, 3.0, null);
                } else {
                    Walker.halt();
                }
            } else {
                status = "Fighting " + label(mob);
                double var7 = var1.distanceTo(mob);
                if (var7 > 2.9) {
                    Walker.walkTo(var0, var1, mob.position(), 2.2, mob);
                } else {
                    Walker.halt();
                    Rotator.track(mob);
                    boolean var4 = var0.crosshairPickEntity == mob || var0.hitResult instanceof EntityHitResult var5 && var5.getEntity() == mob;
                    if (var4 && ticks >= nextHit) {
                        if (var0.gui.screen() == null) {
                            var0.missTime = 0;
                        }

                        PlayerActions.attack(var0);
                        nextHit = ticks + 2 + ThreadLocalRandom.current().nextInt(3);
                    }
                }
            }
        }
    }

    private static Entity findMob(Minecraft var0, LocalPlayer var1) {
        ArrayList<Entity> var2 = new ArrayList<>();

        for (Entity var4 : var0.level.entitiesForRendering()) {
            if (var4 instanceof ArmorStand && var4.hasCustomName()) {
                String var5 = label(var4);
                boolean var6 = job.kind() == Commissions.Kind.WALKERS
                    ? var5.contains("Glacite Walker") || var5.contains("Ice Walker")
                    : Arrays.stream(GOBLIN_NAMES).anyMatch(var5::contains);
                if (var6 && !var5.matches(".*\\b0\\s*❤.*") && var4.distanceTo(var1) < 48.0F) {
                    var2.add(var4);
                }
            }
        }

        Entity var13 = null;
        double var14 = Double.MAX_VALUE;

        for (Entity var7 : var2) {
            for (Entity var9 : var0.level.getEntities(var7, var7.getBoundingBox().inflate(1.2, 3.2, 1.2))) {
                if (var9 != var1
                    && !(var9 instanceof ArmorStand)
                    && var9 instanceof LivingEntity var10
                    && var10.isAlive()
                    && !(var10.getHealth() <= 0.0F)
                    && (!(var9 instanceof Player) || var0.getConnection() == null || var0.getConnection().getPlayerInfo(var9.getUUID()) == null)) {
                    double var11 = var9.distanceTo(var1);
                    if (var11 < var14) {
                        var14 = var11;
                        var13 = var9;
                    }
                }
            }
        }

        return var13;
    }

    private static String label(Entity var0) {
        String var1 = var0.hasCustomName() ? var0.getCustomName().getString() : var0.getName().getString();
        String var2 = ChatFormatting.stripFormatting(var1);
        return var2 == null ? var1 : var2;
    }

    public static void draw() {
        if (running) {
            Gizmos.cuboid(emissary(), GizmoStyle.stroke(-10443270, 2.0F));
            if (job != null && job.area() != null) {
                Gizmos.cuboid(spot(job.area()), GizmoStyle.stroke(-340971, 2.0F));
            }

            if (mob != null) {
                Gizmos.cuboid(mob.getBoundingBox(), GizmoStyle.stroke(-495247, 2.0F));
            }
        }
    }

    public static Map<Commissions.Area, BlockPos> spots() {
        LinkedHashMap var0 = new LinkedHashMap();

        for (Commissions.Area var2 : AREAS) {
            var0.put(var2, spot(var2));
        }

        return var0;
    }

    public static void setSpotHere(Minecraft var0, Commissions.Area var1) {
        setSpot(var0, var1, false);
    }

    public static void resetSpot(Minecraft var0, Commissions.Area var1) {
        setSpot(var0, var1, true);
    }

    static String lower(String var0) {
        return var0.toLowerCase(Locale.ROOT);
    }

    public record Area(String key, String name, int x, int y, int z) {
    }

    private record Job(Commissions.Kind kind, Commissions.Area area, String name) {
    }

    private static enum Kind {
        TITANIUM,
        MITHRIL,
        WALKERS,
        GOBLINS;
    }

    private static enum Phase {
        WARP,
        TO_EMISSARY,
        CLICK,
        MENU,
        GO,
        MINE,
        SLAY;
    }
}
