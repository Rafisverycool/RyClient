package com.altarmacro.altar.calc;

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
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;

public final class DragonCalc {
    public static final String[] TYPES = new String[]{"Young", "Old", "Strong", "Unstable", "Wise", "Protector", "Superior", "Holy"};
    public static final String[] PIECES = new String[]{"Helmet", "Chestplate", "Leggings", "Boots"};

    private DragonCalc() {
    }

    public static String fragmentId(String var0) {
        return var0.toUpperCase(Locale.ROOT) + "_FRAGMENT";
    }

    public static DragonCalc.Result calc(String var0, String var1, MacroConfig var2) {
        MacroConfig.Calc var3 = var2.calc;
        boolean var4 = true;
        double var5 = price(fragmentId(var0), false);
        int var7 = var3.fragmentsPerPiece.getOrDefault(var1, 0);
        double var8 = var7 * var5;
        int var10 = var3.essence.getOrDefault(var0 + " " + var1, 0);
        double var11 = var10 * price("ESSENCE_DRAGON", var4);
        double var13 = 0.0;
        double var15 = 0.0;
        double var17 = 0.0;
        if (var3.bonusOnAllPieces || var1.equals("Helmet")) {
            for (MacroConfig.Drop var20 : var3.bonusDrops) {
                boolean var21 = var20.id.equals("FRAGMENT");
                double var22 = (var20.min + var20.max) / 2.0;
                double var24 = var3.bonusChance * var20.share * var22;
                double var26 = price(var21 ? fragmentId(var0) : var20.id, var4);
                var13 += var24 * var26;
                if (var21) {
                    var15 += var24;
                    var17 += var24 * var26;
                }
            }
        }

        double var28 = var11 + var13 - var8;
        return new DragonCalc.Result(var0, var1, var7, var5, var8, var11, var10, var13, var15, var28, var7 - var15, var17);
    }

    public static DragonCalc.Result forItem(String var0, MacroConfig var1) {
        String var2 = var0.toLowerCase(Locale.ROOT);

        for (String var6 : TYPES) {
            if (var2.contains(var6.toLowerCase(Locale.ROOT))) {
                for (String var10 : PIECES) {
                    if (var2.contains(var10.toLowerCase(Locale.ROOT))) {
                        return calc(var6, var10, var1);
                    }
                }
            }
        }

        return null;
    }

    private static double price(String var0, boolean var1) {
        PriceService.Price var2 = PriceService.get(var0);
        if (var2 == null) {
            return 0.0;
        } else {
            return var1 ? var2.buy() : var2.sell();
        }
    }

    public static void run(Minecraft var0, MacroConfig var1, String var2) {
        AltarMacro.say(var0, ChatFormatting.GRAY, "Fetching prices from Cofl...");
        PriceService.refresh(PriceService.allIds(var1)).thenAccept(var3 -> var0.execute(() -> {
            if (!var3.isEmpty()) {
                AltarMacro.say(var0, ChatFormatting.RED, "No price for: " + String.join(", ", var3));
            }

            if (var2 == null) {
                printAll(var0, var1);
            } else {
                printType(var0, var1, var2);
            }
        }));
    }

    private static void printAll(Minecraft var0, MacroConfig var1) {
        ArrayList var2 = new ArrayList();

        for (String var6 : TYPES) {
            for (String var10 : PIECES) {
                var2.add(calc(var6, var10, var1));
            }
        }

        var2.sort(Comparator.comparingDouble(DragonCalc.Result::profit).reversed());
        AltarMacro.say(
            var0,
            ChatFormatting.GOLD,
            String.format("Expected profit per sacrifice (essence %s, bonus roll %.0f%%):", coins(price("ESSENCE_DRAGON", true)), var1.calc.bonusChance * 100.0)
        );

        for (int var11 = 0; var11 < Math.min(10, var2.size()); var11++) {
            DragonCalc.Result var12 = (DragonCalc.Result)var2.get(var11);
            AltarMacro.say(
                var0,
                var12.profit() >= 0.0 ? ChatFormatting.GREEN : ChatFormatting.RED,
                String.format(
                    "%2d. %-20s %s  (%s/frag, cost %s)", var11 + 1, var12.name(), signed(var12.profit()), signed(var12.perFrag()), coins(var12.cost())
                )
            );
        }

        AltarMacro.say(var0, ChatFormatting.GRAY, "Details: /hearth calc <young|old|strong|...>");
    }

    private static void printType(Minecraft var0, MacroConfig var1, String var2) {
        String var3 = null;

        for (String var7 : TYPES) {
            if (var7.equalsIgnoreCase(var2)) {
                var3 = var7;
            }
        }

        if (var3 == null) {
            AltarMacro.say(var0, ChatFormatting.RED, "Unknown type. Use one of: " + String.join(", ", TYPES));
        } else {
            AltarMacro.say(var0, ChatFormatting.GOLD, var3 + " Dragon Fragment: " + coins(price(fragmentId(var3), false)) + " (buy order)");

            for (String var12 : PIECES) {
                DragonCalc.Result var8 = calc(var3, var12, var1);
                AltarMacro.say(
                    var0,
                    var8.profit() >= 0.0 ? ChatFormatting.GREEN : ChatFormatting.RED,
                    String.format("%s: %s per sacrifice, %s per fragment", var8.name(), signed(var8.profit()), signed(var8.perFrag()))
                );
                AltarMacro.say(
                    var0,
                    ChatFormatting.GRAY,
                    String.format(
                        "   cost %d frags = %s | essence %d = %s | bonus EV %s (%.1f frags back) | net %.1f frags",
                        var8.frags(),
                        coins(var8.cost()),
                        var8.essence(),
                        coins(var8.essenceCoins()),
                        coins(var8.bonusCoins()),
                        var8.fragsBack(),
                        var8.netFrags()
                    )
                );
            }
        }
    }

    public static String coins(double var0) {
        double var2 = Math.abs(var0);
        String var4;
        if (var2 >= 100000.0) {
            var4 = trim(String.format(Locale.ROOT, "%.2f", var2 / 1000000.0)) + "m";
        } else if (var2 >= 1000.0) {
            var4 = trim(String.format(Locale.ROOT, "%.1f", var2 / 1000.0)) + "k";
        } else {
            var4 = trim(String.format(Locale.ROOT, "%.1f", var2));
        }

        return (var0 < 0.0 ? "-" : "") + var4;
    }

    private static String trim(String var0) {
        if (!var0.contains(".")) {
            return var0;
        } else {
            var0 = var0.replaceAll("0+$", "");
            return var0.endsWith(".") ? var0.substring(0, var0.length() - 1) : var0;
        }
    }

    public static String signed(double var0) {
        return (var0 >= 0.0 ? "+" : "") + coins(var0);
    }

    public record Result(
        String type,
        String piece,
        int frags,
        double fragPrice,
        double cost,
        double essenceCoins,
        int essence,
        double bonusCoins,
        double fragsBack,
        double profit,
        double netFrags,
        double fragsBackCoins
    ) {
        public double perFrag() {
            return this.netFrags <= 0.0 ? 0.0 : this.profit / this.netFrags;
        }

        public double netCost() {
            return this.cost - this.fragsBackCoins;
        }

        public double rareCoins() {
            return this.bonusCoins - this.fragsBackCoins;
        }

        String name() {
            return this.type + " " + this.piece;
        }
    }
}
