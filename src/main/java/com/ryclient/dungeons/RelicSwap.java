package com.ryclient.dungeons;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.fish.player.PlayerActions;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * M7 relic swap: when a Spirit Leap / Infinileap takes you to a teammate ("You have teleported to Name!"), switch to
 * the relic hotbar slot (9 by default) after a short delay.
 */
public final class RelicSwap {
    private static final Pattern LEAP = Pattern.compile("^You have teleported to ([A-Za-z0-9_]{1,16})!?");
    private static long dueAt;

    private RelicSwap() {
    }

    private static MacroConfig.DungeonsCfg cfg() {
        MacroConfig c = RyClient.config();
        return c == null ? null : c.dungeons;
    }

    public static void install() {
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) {
                onChat(msg.getString());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(RelicSwap::tick);
    }

    static void onChat(String text) {
        MacroConfig.DungeonsCfg d = cfg();
        if (d == null || !d.relicSwap || !RyClient.config().moduleOn("DUNGEONS")) {
            return;
        }
        String plain = ChatFormatting.stripFormatting(text);
        Matcher m = LEAP.matcher(plain == null ? text : plain.trim());
        if (!m.find()) {
            return;
        }
        if (d.relicM7Only && !inM7(Minecraft.getInstance())) {
            return;
        }
        dueAt = System.currentTimeMillis() + Math.max(0, d.relicDelay);
    }

    private static void tick(Minecraft mc) {
        if (dueAt == 0L || System.currentTimeMillis() < dueAt) {
            return;
        }
        dueAt = 0L;
        MacroConfig.DungeonsCfg d = cfg();
        if (mc.player == null || d == null || !d.relicSwap) {
            return;
        }
        int slot = Math.max(1, Math.min(9, d.relicSlot)) - 1;
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            PlayerActions.selectSlot(mc.player, slot);
        }
    }

    /** True when the sidebar says you are in Master Mode floor 7. */
    static boolean inM7(Minecraft mc) {
        if (mc.level == null) {
            return false;
        }
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) {
            return false;
        }
        for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
            PlayerTeam t = sb.getPlayersTeam(e.owner());
            String s = t != null ? t.getPlayerPrefix().getString() + t.getPlayerSuffix().getString() : e.ownerName().getString();
            String clean = ChatFormatting.stripFormatting(s);
            if ((clean == null ? s : clean).contains("(M7)")) {
                return true;
            }
        }
        return false;
    }
}
