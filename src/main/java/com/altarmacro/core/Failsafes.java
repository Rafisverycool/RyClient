package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import com.altarmacro.fish.AutoFishClient;
import com.altarmacro.fish.config.ModConfig;
import com.altarmacro.fish.core.AutomationState;
import com.altarmacro.fish.sound.SoundFx;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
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
        return AltarMacroClient.macro() != null && AltarMacroClient.anyRunning();
    }

    private static boolean gathering() {
        return Miner.running() || Commissions.running() || Routes.running() || Forager.running() || Hunter.running() || Fighter.running() || Catcher.running();
    }

    public static boolean watching() {
        return gathering() || fishing() || going() || trading() || Recorder.playing() || Scheduler.running();
    }

    public static void tick(Minecraft var0) {
        LocalPlayer var1 = var0.player;
        if (var0.level != seenLevel) {
            seenLevel = var0.level;
            been.clear();
            expectMove(5000L);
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
            if (var4.death && var1.isDeadOrDying()) {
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

                        boolean var6 = fishing() && AutoFishClient.controller().state() == AutomationState.PAUSED;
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

                        if ((var4.inside || var4.players) && var2 > expectUntil) {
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

    static String nearPlayer(Minecraft var0, LocalPlayer var1, ModConfig.Failsafe var2) {
        HashSet var3 = new HashSet();

        for (String var7 : var2.playerWhitelist.split(",")) {
            if (!var7.isBlank()) {
                var3.add(var7.trim().toLowerCase(Locale.ROOT));
            }
        }

        for (Player var10 : var0.level.players()) {
            if (var10 != var1 && var10.getUUID().version() != 2 && !var10.isSpectator()) {
                String var11 = var10.getGameProfile().name();
                if (!var3.contains(var11.toLowerCase(Locale.ROOT))) {
                    double var12 = var10.distanceTo(var1);
                    if (var2.inside && var10.blockPosition().equals(var1.blockPosition())) {
                        return var11 + " is standing inside you";
                    }

                    if (var2.players && var12 <= var2.playerDist) {
                        return String.format(Locale.US, "%s is %.1f blocks from you", var11, var12);
                    }
                }
            }
        }

        return null;
    }

    static String flagged(String var0, String var1, String var2) {
        String var3 = var0.replaceAll("§.", "").trim();
        int var4 = var3.indexOf(": ");
        if (var4 >= 0 && !var3.startsWith("[Hearth]") && !var3.startsWith("To ") && !var3.substring(0, var4).contains(var1)) {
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

    public static void expectMove(long var0) {
        expectUntil = Math.max(expectUntil, System.currentTimeMillis() + var0);
    }

    static boolean travels(String var0) {
        String var1 = var0.trim().toLowerCase(Locale.ROOT).split(" ")[0];
        return var1.startsWith("warp") || TRAVEL.contains(var1);
    }

    public static void onCommand(String var0) {
        Log.log("command", "/" + var0);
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

    public static void onUse(Minecraft var0) {
        if (var0.player != null && teleports(InventoryHelper.name(var0.player.getMainHandItem()))) {
            expectMove(2000L);
        }
    }

    public static void beforeServerMove() {
        LocalPlayer var0 = Minecraft.getInstance().player;
        before = var0 != null && watching() ? new Failsafes.Pose(var0.position(), var0.getYRot(), var0.getXRot()) : null;
    }

    public static void afterServerMove() {
        Minecraft var0 = Minecraft.getInstance();
        LocalPlayer var1 = var0.player;
        Failsafes.Pose var2 = before;
        before = null;
        if (var1 != null && var2 != null && watching() && var0.level == seenLevel && System.currentTimeMillis() >= expectUntil) {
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
                return var4 && !var2.substring(0, var3).contains(var1) && !var2.startsWith("To ") && !var2.startsWith("[Hearth]") ? "message" : null;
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

            String var6 = meaning(var1, var0.player.getGameProfile().name());
            if (var6 != null) {
                ModConfig.Failsafe var3 = cfg();
                long var4 = System.currentTimeMillis();
                if (var6.equals("death") && var3.death) {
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
        WarpTo.stop(var0, null);
        GoTo.stop(var0, null);
        NpcFinder.stop(var0, null);
        LookAt.stop(var0, null);
        if (AltarMacroClient.macro().running()) {
            AltarMacroClient.macro().stop(var0, "Altar stopped.");
        }

        if (AltarMacroClient.craft().running()) {
            AltarMacroClient.craft().stop(var0, "Craft stopped.");
        }

        if (fishing()) {
            AutoFishClient.controller().stop(var0, var1);
        }

        if (Recorder.playing()) {
            Recorder.stopPlayback(var0, false);
        }

        ModConfig.Failsafe var3 = cfg();
        AltarMacro.say(var0, ChatFormatting.RED, "Failsafe: " + var1 + ". Stopped everything.");
        if (var0.player != null) {
            var0.player.sendOverlayMessage(Component.literal("§cFAILSAFE: " + var1));
        }

        if (var3.sound) {
            sound();
        }

        if (var3.flash) {
            try {
                SDLVideo.SDL_FlashWindow(var0.getWindow().handle(), 2);
            } catch (Throwable var5) {
            }
        }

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
                                    new TitleScreen(), Component.literal("Hearth failsafe"), Component.literal("Disconnected: " + var1 + ".")
                                )
                            );
                    }
                );
            }
        }
    }

    record Pose(Vec3 pos, float yaw, float pitch) {
    }
}
