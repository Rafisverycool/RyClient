package com.altarmacro.altar.macro;

import com.altarmacro.altar.calc.*;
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


import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProfitTracker {
    public final Map<String, Integer> donated = new LinkedHashMap<>();
    public final Map<String, Integer> received = new LinkedHashMap<>();
    public int donations = 0;
    public double estimated = 0.0;
    public double coinsSpent = 0.0;
    public int bonusHits = 0;
    public long startedAtMs = System.currentTimeMillis();
    private static final Pattern SACRIFICE = Pattern.compile("turned (.+?) into ([\\d,]+)x? (.+?)!");
    private static final Pattern BONUS = Pattern.compile("You also received (?:([\\d,]+)x )?(.+?) from");
    private static final Pattern CLAIMED = Pattern.compile("Claimed ([\\d,]+)x (.+?) worth ([\\d,.]+) coins");

    public void reset() {
        this.donated.clear();
        this.received.clear();
        this.donations = 0;
        this.estimated = 0.0;
        this.coinsSpent = 0.0;
        this.bonusHits = 0;
        this.startedAtMs = System.currentTimeMillis();
    }

    public void recordDonation(String var1, double var2) {
        this.donations++;
        this.donated.merge(var1, 1, Integer::sum);
        this.estimated += var2;
    }

    public String recordChat(String var1, String var2, MacroConfig var3) {
        if (var1.startsWith("BONUS LOOT!")) {
            Matcher var8 = BONUS.matcher(var1);
            if (!var8.find()) {
                return null;
            } else {
                int var9 = var8.group(1) == null ? 1 : Integer.parseInt(var8.group(1).replace(",", ""));
                String var10 = var8.group(2).trim().replaceFirst("^(a|an) ", "");
                this.received.merge(var10, var9, Integer::sum);
                return var9 + "x " + var10;
            }
        } else if (!var1.startsWith(var3.sacrificeChatPrefix)) {
            return null;
        } else {
            boolean var4 = var1.contains(" You turned ") || Pattern.compile("(^|[\\s\\]])" + Pattern.quote(var2) + "\\b").matcher(var1).find();
            if (!var4) {
                return null;
            } else {
                Matcher var5 = SACRIFICE.matcher(var1);
                if (!var5.find()) {
                    return null;
                } else {
                    String var6 = var5.group(3).trim();
                    int var7 = Integer.parseInt(var5.group(2).replace(",", ""));
                    this.received.merge(var6, var7, Integer::sum);
                    return var7 + "x " + var6;
                }
            }
        }
    }

    public double value(Map<String, Integer> var1, MacroConfig var2) {
        double var3 = 0.0;

        for (Entry var6 : var1.entrySet()) {
            var3 += ((Integer)var6.getValue()).intValue() * priceOf((String)var6.getKey(), var2);
        }

        return var3;
    }

    public static double priceOf(String var0, MacroConfig var1) {
        String var2 = var0.toLowerCase(Locale.ROOT);

        for (Entry var4 : var1.itemValues.entrySet()) {
            if (var2.contains(((String)var4.getKey()).toLowerCase(Locale.ROOT))) {
                return (Double)var4.getValue();
            }
        }

        return Math.max(PriceService.valueByName(var0, var1), 0.0);
    }

    public String recordClaim(String var1) {
        Matcher var2 = CLAIMED.matcher(var1);
        if (!var2.find()) {
            return null;
        } else {
            double var3 = Double.parseDouble(var2.group(3).replace(",", ""));
            this.coinsSpent += var3;
            return var2.group(1) + "x " + var2.group(2) + " for " + DragonCalc.coins(var3);
        }
    }

    public double bonusRate() {
        return this.donations == 0 ? -1.0 : Math.min(1.0, (double)this.bonusHits / this.donations);
    }

    public double income(MacroConfig var1) {
        return this.value(this.received, var1);
    }

    public double cost(MacroConfig var1) {
        return this.value(this.donated, var1);
    }

    public double profit(MacroConfig var1) {
        return this.income(var1) - this.cost(var1);
    }

    public double hours() {
        return (System.currentTimeMillis() - this.startedAtMs) / 3600000.0;
    }

    public double profitPerHour(MacroConfig var1) {
        double var2 = this.hours();
        return var2 <= 0.0 ? 0.0 : this.profit(var1) / var2;
    }
}
