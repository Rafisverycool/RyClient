package com.altarmacro.core.inventory;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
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


import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class Purse {
    private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ?([\\d,.]+)");

    private Purse() {
    }

    static long parseAfterLabel(String var0) {
        int var1 = -1;

        for (String var5 : new String[]{"Purse:", "Piggy:"}) {
            int var6 = var0.indexOf(var5);
            if (var6 >= 0) {
                var1 = var6 + var5.length();
                break;
            }
        }

        if (var1 < 0) {
            return -1L;
        } else {
            String var10 = var0.substring(var1);
            int var12 = var10.length();

            for (char var7 : new char[]{'(', '['}) {
                int var8 = var10.indexOf(var7);
                if (var8 >= 0) {
                    var12 = Math.min(var12, var8);
                }
            }

            var10 = var10.substring(0, var12);
            StringBuilder var14 = new StringBuilder();

            for (char var22 : var10.toCharArray()) {
                if (var22 >= '0' && var22 <= '9' || var22 == '.') {
                    var14.append(var22);
                }
            }

            if (var14.isEmpty()) {
                return -1L;
            } else {
                double var17 = 1.0;
                String var21 = var10.replaceAll("[^0-9.,a-zA-Z]", "").toLowerCase(Locale.ROOT);
                if (var21.matches("[0-9.,]+[kmb]")) {
                    char var23 = var21.charAt(var21.length() - 1);
                    var17 = var23 == 'k' ? 1000.0 : (var23 == 'm' ? 1000000.0 : 1.0E9);
                }

                try {
                    return (long)(Double.parseDouble(var14.toString()) * var17);
                } catch (NumberFormatException var91) {
                    return -1L;
                }
            }
        }
    }

    private static String visibleText(Scoreboard var0, PlayerScoreEntry var1) {
        PlayerTeam var2 = var0.getPlayersTeam(var1.owner());
        String var3 = var2 != null ? var2.getPlayerPrefix().getString() + var2.getPlayerSuffix().getString() : var1.ownerName().getString();
        String var4 = ChatFormatting.stripFormatting(var3);
        return var4 == null ? var3 : var4;
    }

    public static String rawLine(Minecraft var0) {
        if (var0.level == null) {
            return null;
        } else {
            Scoreboard var1 = var0.level.getScoreboard();
            Objective var2 = var1.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (var2 == null) {
                return null;
            } else {
                for (PlayerScoreEntry var4 : var1.listPlayerScores(var2)) {
                    String var5 = visibleText(var1, var4);
                    if (var5.contains("Purse") || var5.contains("Piggy")) {
                        return var5;
                    }
                }

                return null;
            }
        }
    }

    public static long read(Minecraft var0) {
        String var1 = rawLine(var0);
        return var1 == null ? -1L : parseAfterLabel(var1);
    }
}
