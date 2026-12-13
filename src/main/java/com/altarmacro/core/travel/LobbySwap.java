package com.altarmacro.core.travel;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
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


import com.altarmacro.fish.config.ModConfig;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

public final class LobbySwap {
    private static final Map<String, String> WARPS = Map.ofEntries(
        Map.entry("hub", "hub"),
        Map.entry("galatea", "galatea"),
        Map.entry("the park", "park"),
        Map.entry("park", "park"),
        Map.entry("spider's den", "spider"),
        Map.entry("the end", "end"),
        Map.entry("the farming islands", "barn"),
        Map.entry("the barn", "barn"),
        Map.entry("dwarven mines", "mines"),
        Map.entry("gold mine", "gold"),
        Map.entry("deep caverns", "deep"),
        Map.entry("crystal hollows", "crystals"),
        Map.entry("crimson isle", "isle"),
        Map.entry("mushroom desert", "desert"),
        Map.entry("dungeon hub", "dhub"),
        Map.entry("private island", "home"),
        Map.entry("garden", "garden"),
        Map.entry("the garden", "garden"),
        Map.entry("jerry's workshop", "workshop")
    );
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

    public static boolean begin(Minecraft var0) {
        if (active()) {
            return true;
        } else {
            back = warpHere(var0);
            if (back == null) {
                AltarMacro.say(var0, ChatFormatting.RED, "Out of mana, but I can't tell which island this is (tab list \"Area:\"), so no lobby swap.");
                return false;
            } else {
                away = back.equals("hub") ? "dhub" : "hub";
                step = 0;
                ticks = 0;
                AltarMacro.say(var0, ChatFormatting.YELLOW, "Out of mana: lobby swap (/warp " + away + ", then /warp " + back + ").");
                return true;
            }
        }
    }

    public static void cancel() {
        step = -1;
    }

    public static void tick(Minecraft var0) {
        if (active() && var0.player != null && var0.getConnection() != null) {
            ticks++;
            switch (step) {
                case 0:
                    status = "Out of mana: going to " + away;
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
                    break;
                default:
                    status = "Lobby swap: back to " + back;
                    if (var0.level != level) {
                        level = var0.level;
                        ticks = 0;
                    }

                    if (ticks < 60) {
                        return;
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
