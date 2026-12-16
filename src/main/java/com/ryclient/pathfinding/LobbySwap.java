package com.ryclient.pathfinding;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Failsafes;
import com.ryclient.core.data.Sheet;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.hunting.Hunter;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcWiki;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class LobbySwap {
    private static final Map<String, String> WARPS = com.ryclient.core.data.Sheet.map("lobby_warps");
    private static int step = -1;
    private static int ticks;
    private static String back;
    private static String away;
    private static ClientLevel level;
    private static long lastWarpAt;
    private static String status = "";

    private LobbySwap() {
    }

    public static boolean active() {
        return step >= 0;
    }

    public static String status() {
        return status;
    }

    public static boolean enabled() {
        return ModConfig.get().rotation.lobbySwap;
    }

    public static boolean lowMana() {
        int var0 = Hunter.mana();
        return System.currentTimeMillis() - Hunter.noManaAt() < 3000L || var0 >= 0 && var0 < 100;
    }

    static String warpHere(Minecraft var0) {
        String var1 = NpcFinder.area(var0);
        if (var1 == null) {
            return null;
        } else {
            String var2 = WARPS.get(var1.toLowerCase(Locale.ROOT));
            if (var2 != null) {
                return var2;
            } else {
                String var3 = NpcWiki.zoneIsland().get(var1);
                return var3 == null ? null : WARPS.get(var3.toLowerCase(Locale.ROOT));
            }
        }
    }

    /** Why the current swap started ("Out of mana", "Nothing left to mine nearby"). */
    private static String why = "Out of mana";

    public static boolean begin(Minecraft var0) {
        return begin(var0, "Out of mana");
    }

    public static boolean begin(Minecraft var0, String reason) {
        why = reason;
        if (active()) {
            return true;
        } else {
            back = warpHere(var0);
            if (back == null) {
                AltarMacro.say(var0, ChatFormatting.RED, why + ", but I can't tell which island this is (tab list \"Area:\"), so no lobby swap.");
                return false;
            } else {
                away = back.equals("hub") ? "dhub" : "hub";
                step = 0;
                ticks = 0;
                AltarMacro.say(var0, ChatFormatting.YELLOW, why + ": lobby swap (/warp " + away + ", then /warp " + back + ").");
                return true;
            }
        }
    }

    /** Set once the warp back has actually moved you to the island. */
    private static boolean arrived;

    public static void cancel() {
        step = -1;
    }

    public static void tick(Minecraft var0) {
        if (active() && var0.player != null && var0.getConnection() != null) {
            ticks++;
            switch (step) {
                case 0:
                    status = why + ": going to " + away;
                    if (System.currentTimeMillis() - lastWarpAt < 5000L) {
                        return;
                    }

                    Failsafes.expectMove(15000L);
                    var0.getConnection().sendCommand("warp " + away);
                    lastWarpAt = System.currentTimeMillis();
                    level = var0.level;
                    step = 1;
                    ticks = 0;
                    break;
                case 1:
                    status = "Lobby swap: waiting at " + away;
                    if (var0.level != level) {
                        level = var0.level;
                        ticks = Math.min(ticks, 1);
                    }

                    if (ticks < 100 || System.currentTimeMillis() - lastWarpAt < 5000L) {
                        return;
                    }

                    Failsafes.expectMove(15000L);
                    var0.getConnection().sendCommand("warp " + back);
                    lastWarpAt = System.currentTimeMillis();
                    step = 2;
                    ticks = 0;
                    arrived = false;
                    break;
                default:
                    status = "Lobby swap: back to " + back;
                    if (var0.level != level) {
                        level = var0.level;
                        ticks = 0;
                        arrived = true;
                    }

                    // back on the island: carry on as soon as the ground under you has loaded (no fixed wait)
                    if (!arrived || ticks < 2 || !var0.level.hasChunkAt(var0.player.blockPosition())) {
                        if (!arrived && ticks <= 600) {
                            return;
                        }
                        if (arrived && ticks <= 200) {
                            return;
                        }
                    }

                    if (ticks > 600) {
                        AltarMacro.say(var0, ChatFormatting.RED, "Lobby swap: the warp back to " + back + " didn't seem to work.");
                    }

                    step = -1;
                    status = "";
            }
        }
    }
}
