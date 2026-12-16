package com.ryclient.core;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.combat.Fighter;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.AutoFishClient;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.core.AutomationState;
import com.ryclient.fish.sound.SoundFx;
import com.ryclient.foraging.Forager;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.mining.Commissions;
import com.ryclient.mining.Miner;
import com.ryclient.npc.NpcFinder;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.pathfinding.LookAt;
import com.ryclient.pathfinding.Routes;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.recorder.Playback;
import com.ryclient.recorder.Recorder;
import com.ryclient.scheduler.Scheduler;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.sdl.SDLVideo;

public final class Failsafes {
    public static final String[] THEN = new String[]{"Just stop", "Go to your island (/is)", "Disconnect"};
    private static final int FULL_TICKS = 200;
    private static final int EMPTY_TICKS = 200;
    private static String last = "";
    private static int full;
    private static int empty;
    private static int idle;
    private static long startedAt;
    private static long progressAt;
    private static long pingedAt;
    private static int progress;
    private static Vec3 progressPos;
    private static long hurtAt;
    private static final ArrayDeque<Failsafes.Pose> been = new ArrayDeque<>();
    private static ClientLevel seenLevel;
    private static LocalPlayer seenPlayer;
    private static Failsafes.Pose before;
    private static long expectUntil;
    private static final Set<String> TRAVEL = Set.of(
        "is",
        "island",
        "hub",
        "home",
        "visit",
        "lobby",
        "l",
        "play",
        "skyblock",
        "sb",
        "garden",
        "spawn",
        "dh",
        "dhub",
        "dungeonhub",
        "dungeon_hub",
        "joininstance",
        "joindungeon",
        "joindungeons",
        "savethejerrys",
        "desk",
        "plottp",
        "tptoplot",
        "setspawn",
        "leave",
        "rejoin"
    );

    private Failsafes() {
    }

    private static ModConfig.Failsafe cfg() {
        return ModConfig.get().failsafe;
    }

    public static String last() {
        return last;
    }

    private static boolean fishing() {
        return AutoFishClient.controller() != null && AutoFishClient.controller().isEnabled();
    }

    private static boolean going() {
        return GoTo.running() || WarpTo.running() || NpcFinder.running() || LookAt.running();
    }

    private static boolean trading() {
        return RyClient.macro() != null && RyClient.anyRunning();
    }

    private static boolean gathering() {
        return Miner.running() || Commissions.running() || Routes.running() || Forager.running() || Hunter.running() || Fighter.running() || Catcher.running()
            || com.ryclient.farming.Farmer.running() || com.ryclient.farming.PestDestroyer.running()
            || com.ryclient.farming.PlotMaker.running() || com.ryclient.pathfinding.fly.FlyGo.running();
    }

    public static boolean watching() {
        return gathering() || fishing() || going() || trading() || Recorder.playing() || Scheduler.running();
    }

    public static void tick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var0.level != seenLevel || var0.player != seenPlayer) {
            // new world / lobby / respawn: positions jump, give it time to settle
            seenLevel = var0.level;
            seenPlayer = var0.player;
            been.clear();
            expectMove(10000L);
        }

        if (var1 != null) {
            been.addLast(new Failsafes.Pose(var1.position(), var1.getYRot(), var1.getXRot()));
            if (been.size() > 40) {
                been.removeFirst();
            }
        }

        if (var1 != null && var0.level != null && watching()) {
            idle = 0;
            long var2 = System.currentTimeMillis();
            if (startedAt == 0L) {
                startedAt = var2;
            }

            ModConfig.Failsafe var4 = cfg();
            if (var1.isDeadOrDying() && com.ryclient.npc.QuestRunner.respawns()) {
                com.ryclient.npc.QuestRunner.died(var0);
            } else if (var4.death && var1.isDeadOrDying()) {
                trip(var0, "you died");
            } else if (var4.health > 0 && var1.getHealth() <= var1.getMaxHealth() * var4.health / 100.0F) {
                trip(var0, "health below " + var4.health + "%");
            } else {
                full = !trading() && var1.getInventory().getFreeSlot() < 0 ? full + 1 : 0;
                if (var4.inventory && full > 200) {
                    trip(var0, "your inventory is full");
                } else {
                    empty = (gathering() || fishing()) && var0.gui.screen() == null && var1.getMainHandItem().isEmpty() ? empty + 1 : 0;
                    if (var4.emptyHand && empty > 200) {
                        trip(var0, "there's nothing in your hand");
                    } else {
                        int var5 = Miner.mined() + Forager.logsCut() + Hunter.progress() + Catcher.progress() + Fighter.progress();
                        if (fishing()) {
                            var5 = var5 * 31 + AutoFishClient.controller().state().ordinal();
                        }

                        if (Recorder.playing()) {
                            var5 = var5 * 31 + Math.round(var1.getYRot()) * 181 + Math.round(var1.getXRot());
                        }

                        boolean var6 = fishing() && AutoFishClient.controller().state() == AutomationState.PAUSED
                            || Forager.waiting() || Hiccup.holding();
                        if (var6
                            || !gathering() && !fishing() && !going() && !Recorder.playing()
                            || progressPos == null
                            || var5 != progress
                            || var1.position().distanceTo(progressPos) > 4.0) {
                            progress = var5;
                            progressPos = var1.position();
                            progressAt = var2;
                        } else if (var4.stuckSec > 0 && var2 - progressAt > var4.stuckSec * 1000L) {
                            trip(var0, "stuck: nothing happened for " + var4.stuckSec + " s");
                            return;
                        }

                        if (var4.hours > 0 && var2 - startedAt > var4.hours * 3600000L) {
                            trip(var0, "it ran for " + var4.hours + " h");
                        }

                        if (var1.hurtTime > 0) {
                            hurtAt = var2;
                        }

                        if (var4.blocks) {
                            if (var2 % 250L < 60L) {
                                rememberSolid(var0, var1);
                            }
                            checkCage(var0, var1);
                        }
                        checkMenu(var0);

                        if ((var4.inside || var4.players || var4.invisible) && var2 > expectUntil) {
                            String var7 = nearPlayer(var0, var1, var4);
                            if (var7 != null) {
                                trip(var0, var7);
                            }
                        }
                    }
                }
            }
        } else {
            empty = 0;
            full = 0;
            progressPos = null;
            if (++idle > 1200) {
                startedAt = 0L;
            }
        }
    }

    public static void onServerPush(int var0, Vec3 var1) {
        Minecraft var2 = Minecraft.getInstance();
        LocalPlayer var3 = var2.player;
        if (var3 != null && var0 == var3.getId() && watching() && cfg().velocity) {
            long var4 = System.currentTimeMillis();
            if (var4 >= expectUntil && var4 - hurtAt >= 1000L && var3.hurtTime <= 0) {
                String var6 = InventoryHelper.name(var3.getMainHandItem());
                if (!var6.contains("Grappling") && !var6.contains("Bonzo") && !var6.contains("Jerry-chine") && !var6.contains("Spirit Sceptre")) {
                    Block var7 = var2.level.getBlockState(var3.blockPosition().below()).getBlock();
                    if (var7 != Blocks.SLIME_BLOCK) {
                        double var8 = var1.length();
                        if (var8 >= cfg().velocityMin) {
                            trip(var2, String.format(Locale.US, "the server pushed you (%.2f blocks/tick, no hit)", var8), false);
                        }
                    }
                }
            }
        }
    }

    public static void onServerSlot(int var0) {
        Minecraft var1 = Minecraft.getInstance();
        LocalPlayer var2 = var1.player;
        if (var2 != null && watching() && cfg().slot && System.currentTimeMillis() >= expectUntil && var0 != var2.getInventory().getSelectedSlot()) {
            trip(var1, "the server changed your hotbar slot to " + (var0 + 1), false);
        }
    }

    /** Player name -> since when they've been within the "Player nearby" distance. */
    private static final Map<String, Long> nearSince = new HashMap<>();
    /** Player name -> since when they've been overlapping you. */
    private static final Map<String, Long> insideSince = new HashMap<>();

    static String nearPlayer(Minecraft var0, LocalPlayer var1, ModConfig.Failsafe var2) {
        // the Hub spawn (Village) is always crowded: no player checks there
        String zone = com.ryclient.npc.NpcQuest.zoneLine(var0).toLowerCase(Locale.ROOT);
        if (zone.contains("village")) {
            return null;
        }
        HashSet<String> var3 = new HashSet<>();

        for (String var7 : var2.playerWhitelist.split(",")) {
            if (!var7.isBlank()) {
                var3.add(var7.trim().toLowerCase(Locale.ROOT));
            }
        }

        long now = System.currentTimeMillis();
        Set<String> close = new HashSet<>();
        Set<String> insideNow = new HashSet<>();
        String hit = null;
        for (Player var10 : var0.level.players()) {
            if (var10 == var1 || var10.getUUID().version() == 2) {
                continue; // NPCs
            }
            String var11 = var10.getGameProfile().name();
            if (var3.contains(var11.toLowerCase(Locale.ROOT))) {
                continue;
            }
            double var12 = var10.position().distanceTo(var1.position());
            boolean hidden = var10.isSpectator() || var10.isInvisible();
            if (hidden) {
                if (var2.invisible && var12 <= var2.invisDist && hit == null) {
                    hit = String.format(Locale.US, "an invisible player (%s) is %.1f blocks from you", var11, var12);
                }
                continue;
            }

            // really overlapping your body (not just the same block cell) and for a moment, not someone walking past
            double flat = Math.hypot(var10.getX() - var1.getX(), var10.getZ() - var1.getZ());
            if (var2.inside && flat < 0.45 && Math.abs(var10.getY() - var1.getY()) < 1.0) {
                insideNow.add(var11);
                long since = insideSince.computeIfAbsent(var11, k -> now);
                if (now - since >= 1500L && hit == null) {
                    hit = var11 + " is standing inside you";
                }
            }

            if (var2.players && var12 <= var2.playerDist) {
                close.add(var11);
                long since = nearSince.computeIfAbsent(var11, k -> now);
                if (now - since >= var2.playerSec * 1000L && hit == null) {
                    hit = String.format(Locale.US, "%s stayed %.1f blocks from you for %d s", var11, var12, (now - since) / 1000L);
                }
            }
        }
        nearSince.keySet().retainAll(close);
        insideSince.keySet().retainAll(insideNow);

        return hit;
    }

    static String flagged(String var0, String var1, String var2) {
        String var3 = var0.replaceAll("§.", "").trim();
        int var4 = var3.indexOf(": ");
        if (var4 >= 0 && !var3.startsWith("[RyClient]") && !var3.startsWith("To ") && !var3.substring(0, var4).contains(var1)) {
            String var5 = " " + var3.substring(var4 + 2).toLowerCase(Locale.ROOT) + " ";

            for (String var9 : var2.split(",")) {
                String var10 = var9.trim().toLowerCase(Locale.ROOT);
                if (!var10.isEmpty() && var5.matches(".*\\W" + Pattern.quote(var10) + "\\W.*")) {
                    return var10;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    /** A move of ours (AOTV, warp, command) was announced and is still expected. */
    public static boolean expecting() {
        return System.currentTimeMillis() < expectUntil;
    }

    public static void expectMove(long var0) {
        expectUntil = Math.max(expectUntil, System.currentTimeMillis() + var0);
    }

    static boolean travels(String var0) {
        String var1 = var0.trim().toLowerCase(Locale.ROOT).split(" ")[0];
        return var1.startsWith("warp") || TRAVEL.contains(var1);
    }

    public static void onCommand(String var0) {
        Log.log("command", "/" + var0);
        expectMenu(4000L);
        if (travels(var0)) {
            expectMove(5000L);
        }
    }

    static boolean teleports(String var0) {
        for (String var4 : new String[]{
            "Aspect of the Void", "Aspect of the End", "Etherwarp", "Ender Pearl", "Hyperion", "Astraea", "Scylla", "Valkyrie", "Necron's Blade"
        }) {
            if (var0.contains(var4)) {
                return true;
            }
        }

        return false;
    }

    /**
     * The macro itself used an item (AOTV hops, etherwarps, silent-aim clicks that skip the normal right click): a
     * teleport item in hand means the move that follows is ours, so the teleport check doesn't flag it.
     */
    public static void ownUse(LocalPlayer p) {
        if (p != null && teleports(InventoryHelper.name(p.getMainHandItem()))) {
            expectMove(3000L);
        }
    }

    public static void onUse(Minecraft var0) {
        expectMenu(3000L);
        if (var0.player != null && teleports(InventoryHelper.name(var0.player.getMainHandItem()))) {
            expectMove(3000L);
        }
    }

    public static void beforeServerMove() {
        LocalPlayer var0 = Minecraft.getInstance().player;
        before = var0 != null && watching() ? new Failsafes.Pose(var0.position(), var0.getYRot(), var0.getXRot()) : null;
    }

    public static void afterServerMove() {
        Hiccup.serverMoved();
        Minecraft var0 = Minecraft.getInstance();
        LocalPlayer var1 = var0.player;
        Failsafes.Pose var2 = before;
        before = null;
        if (var1 != null && var2 != null && watching() && var0.level == seenLevel && var1 == seenPlayer && System.currentTimeMillis() >= expectUntil) {
            String var3 = moved(var2, new Failsafes.Pose(var1.position(), var1.getYRot(), var1.getXRot()), been, cfg().teleport, cfg().rotation);
            Log.log("servermove", "%s -> %s yaw %.1f->%.1f", Log.p(var2.pos()), Log.p(var1.position()), var2.yaw(), var1.getYRot());
            if (var3 != null) {
                trip(var0, var3 + ". Look around before you start again", false);
            }
        }
    }

    static String moved(Failsafes.Pose var0, Failsafes.Pose var1, Collection<Failsafes.Pose> var2, boolean var3, boolean var4) {
        boolean var5 = false;
        boolean var6 = false;

        for (Failsafes.Pose var8 : var2) {
            var5 |= var8.pos.distanceTo(var1.pos) < 0.6;
            var6 |= turn(var8, var1) < 2.0;
        }

        double var11 = var0.pos.distanceTo(var1.pos);
        double var9 = turn(var0, var1);
        if (var3 && var11 > 1.0 && !var5) {
            return String.format(Locale.US, "you were teleported %.1f blocks", var11);
        } else {
            return var4 && var9 > 2.0 && (!(var11 > 0.05) || !var5 || !var6) ? String.format(Locale.US, "the server turned you %.0f°", var9) : null;
        }
    }

    private static double turn(Failsafes.Pose var0, Failsafes.Pose var1) {
        return Math.hypot(Mth.wrapDegrees(var0.yaw - var1.yaw), var0.pitch - var1.pitch);
    }

    static String meaning(String var0, String var1) {
        String var2 = var0.replaceAll("§.", "").trim();
        if (var2.startsWith("☠ You ")) {
            return "death";
        } else if (var2.startsWith("[Important] This server will restart soon")) {
            return "restart";
        } else {
            int var3 = var2.indexOf(": ");
            if (var3 < 0) {
                return null;
            } else if (var2.startsWith("From ")) {
                return "message";
            } else {
                boolean var4 = (" " + var2.substring(var3 + 2).toLowerCase(Locale.ROOT) + " ")
                    .matches(".*\\W" + Pattern.quote(var1.toLowerCase(Locale.ROOT)) + "\\W.*");
                return var4 && !var2.substring(0, var3).contains(var1) && !var2.startsWith("To ") && !var2.startsWith("[RyClient]") ? "message" : null;
            }
        }
    }

    public static void onChat(Minecraft var0, String var1) {
        if (var0.player != null && watching()) {
            if (cfg().words) {
                String var2 = flagged(var1, var0.player.getGameProfile().name(), cfg().wordList);
                if (var2 != null) {
                    trip(var0, "someone said \"" + var2 + "\" in chat");
                    return;
                }
            }

            String sw = var1.replaceAll("\u00a7.", "");
            if (sw.startsWith("Sending to server") || sw.startsWith("Warping") || sw.startsWith("Evacuating") || sw.contains("You are being transferred")
                || sw.startsWith("Request join for")) {
                expectMove(15000L); // lobby swap / warp coming: not a staff teleport
            }
            String var6 = meaning(var1, var0.player.getGameProfile().name());
            if (var6 != null) {
                ModConfig.Failsafe var3 = cfg();
                long var4 = System.currentTimeMillis();
                if (var6.equals("death") && com.ryclient.npc.QuestRunner.respawns()) {
                    com.ryclient.npc.QuestRunner.died(var0);
                } else if (var6.equals("death") && var3.death) {
                    trip(var0, "you died");
                } else if (var6.equals("restart") && var3.restart) {
                    trip(var0, "this server is about to restart");
                } else if (var6.equals("message") && var3.messages && var4 - pingedAt > 5000L) {
                    pingedAt = var4;
                    sound();
                }
            }
        }
    }

    private static void sound() {
        for (int var0 = 0; var0 < 3; var0++) {
            SoundFx.play(0.6F + var0 * 0.3F);
        }
    }

    /** A failsafe from another module (farming BPS, dirt, ghost blocks...): same alerts and "then" action as ours. */
    public static void external(Minecraft mc, String why) {
        trip(mc, why);
    }

    private static void trip(Minecraft var0, String var1) {
        trip(var0, var1, true);
    }

    private static void trip(Minecraft var0, String var1, boolean var2) {
        empty = 0;
        full = 0;
        progressPos = null;
        startedAt = 0L;
        last = var1;
        Log.log("FAILSAFE", var1);
        Scheduler.stop(var0, null);
        Commissions.stop(var0, null);
        Routes.stop(var0, null);
        Miner.stop(var0, null);
        Forager.stop(var0, null);
        Hunter.stop(var0, null);
        Catcher.stop(var0, null);
        Fighter.stop(var0, null);
        com.ryclient.farming.Farmer.stop(var0, null);
        com.ryclient.farming.PestDestroyer.stop(var0, null);
        com.ryclient.farming.PlotMaker.stop(var0, null);
        com.ryclient.pathfinding.fly.FlyGo.stop(var0);
        com.ryclient.misc.AutoSell.stop(var0, null);
        com.ryclient.npc.QuestRunner.stop(var0, null);
        WarpTo.stop(var0, null);
        GoTo.stop(var0, null);
        NpcFinder.stop(var0, null);
        LookAt.stop(var0, null);
        if (RyClient.macro().running()) {
            RyClient.macro().stop(var0, "Altar stopped.");
        }

        if (RyClient.craft().running()) {
            RyClient.craft().stop(var0, "Craft stopped.");
        }

        if (fishing()) {
            AutoFishClient.controller().stop(var0, var1);
        }

        if (Recorder.playing()) {
            Playback.stopPlayback(var0, false);
        }

        ModConfig.Failsafe var3 = cfg();
        AltarMacro.say(var0, ChatFormatting.RED, "Failsafe: " + var1 + ". Stopped everything.");
        if (var0.player != null) {
            var0.player.sendOverlayMessage(Component.literal("§cFAILSAFE: " + var1));
        }

        Alerts.fire(var0, "RyClient failsafe", var1 + ". Stopped everything.");

        if (var2) {
            if (var3.then == 1 && var0.getConnection() != null) {
                var0.getConnection().sendCommand("is");
            } else if (var3.then == 2 && !var0.isLocalServer()) {
                var0.schedule(
                    () -> {
                        var0.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
                        var0.gui
                            .setScreen(
                                new DisconnectedScreen(
                                    new TitleScreen(), Component.literal("RyClient failsafe"), Component.literal("Disconnected: " + var1 + ".")
                                )
                            );
                    }
                );
            }
        }
    }

    // ---- blocks appearing around you ----------------------------------------------------------------------------

    /** Blocks near you that were solid recently (so one turning solid again is regrowth, not a new block). */
    private static final Map<BlockPos, Long> solidAt = new HashMap<>();
    private static final ArrayDeque<Long> appeared = new ArrayDeque<>();

    /** A few times a second: note which blocks around you are solid right now. */
    private static void rememberSolid(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        BlockPos c = p.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -5; x <= 5; x++) {
            for (int y = -3; y <= 5; y++) {
                for (int z = -5; z <= 5; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (!mc.level.getBlockState(m).getCollisionShape(mc.level, m).isEmpty()) {
                        solidAt.put(m.immutable(), now);
                    }
                }
            }
        }
        if (solidAt.size() > 20000) {
            solidAt.values().removeIf(t -> now - t > 300000L);
        }
    }

    /** Blocks around your body last tick: position -> solid. */
    private static final Map<BlockPos, Boolean> cageBefore = new HashMap<>();

    /** Every tick: a block in the box around your body that was air last tick and is solid now, never mined. */
    private static void checkCage(Minecraft mc, LocalPlayer p) {
        long now = System.currentTimeMillis();
        BlockPos feet = p.blockPosition();
        Map<BlockPos, Boolean> cage = new HashMap<>();
        String hit = null;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = feet.offset(dx, dy, dz);
                    BlockState state = mc.level.getBlockState(pos);
                    boolean solid = !state.getCollisionShape(mc.level, pos).isEmpty();
                    cage.put(pos, solid);
                    Boolean was = cageBefore.get(pos);
                    if (solid && was != null && !was) {
                        Long seen = solidAt.get(pos);
                        if (seen != null && now - seen < 300000L) {
                            continue; // something solid was here a moment ago: mined and growing back
                        }
                        appeared.addLast(now);
                        Log.log("blocks", "%s appeared next to you at %s", state.getBlock().getName().getString(), Log.p(pos));
                        hit = state.getBlock().getName().getString();
                    }
                }
            }
        }
        cageBefore.clear();
        cageBefore.putAll(cage);
        while (!appeared.isEmpty() && now - appeared.peekFirst() > 3000L) {
            appeared.pollFirst();
        }
        if (hit != null && appeared.size() >= 2) {
            appeared.clear();
            trip(mc, "blocks appeared around you (" + hit + "): you may be getting boxed in");
        }
    }

    // ---- menus the macro didn't open -----------------------------------------------------------------------------

    private static long menuOkUntil;

    /** The macro (or you) did something that can open a menu: a command, a right click. */
    public static void expectMenu(long ms) {
        menuOkUntil = Math.max(menuOkUntil, System.currentTimeMillis() + ms);
    }

    private static net.minecraft.client.gui.screens.Screen lastScreen;

    /** Every tick: a chest-style menu showed up that nothing asked for. Alert only: nothing is stopped. */
    private static void checkMenu(Minecraft mc) {
        net.minecraft.client.gui.screens.Screen now = mc.gui.screen();
        if (now == lastScreen) {
            return;
        }
        lastScreen = now;
        if (!(now instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)
            || now instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
            || now instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen
            || !cfg().menu || System.currentTimeMillis() < menuOkUntil) {
            return;
        }
        String clean = now.getTitle().getString().replaceAll("§.", "").trim();
        Log.log("FAILSAFE", "a menu opened that the macro didn't open: %s", clean);
        AltarMacro.say(mc, ChatFormatting.GOLD, "Alert: a menu opened that the macro didn't open (" + clean + "). Still running.");
        Alerts.fire(mc, "RyClient alert", "A menu opened by itself: " + clean);
    }

    record Pose(Vec3 pos, float yaw, float pitch) {
    }
}
