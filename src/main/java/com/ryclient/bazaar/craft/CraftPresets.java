package com.ryclient.bazaar.craft;

import com.ryclient.bazaar.data.BazaarCatalog;
import com.ryclient.core.MacroConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CraftPresets {
    private CraftPresets() {
    }

    public static Map<String, List<MacroConfig.CraftItem>> builtIn() {
        LinkedHashMap var0 = new LinkedHashMap();
        var0.put("Coal flipper (max)", List.of(MacroConfig.CraftItem.max("ENCHANTED_COAL")));
        var0.put("Coal flipper (50% of purse)", List.of(MacroConfig.CraftItem.purse("ENCHANTED_COAL", 50)));
        var0.put("Hardstone flipper (max)", List.of(MacroConfig.CraftItem.max("ENCHANTED_HARD_STONE")));
        var0.put("Hardstone flipper (50% of purse)", List.of(MacroConfig.CraftItem.purse("ENCHANTED_HARD_STONE", 50)));
        var0.put("Cobblestone flipper (max)", List.of(MacroConfig.CraftItem.max("ENCHANTED_COBBLESTONE")));
        return var0;
    }

    public static boolean isBuiltIn(String var0) {
        return builtIn().containsKey(var0);
    }

    public static void load(MacroConfig var0, String var1) {
        List<MacroConfig.CraftItem> var2 = builtIn().get(var1);
        if (var2 == null) {
            var2 = var0.craft.presets.get(var1);
        }

        if (var2 != null) {
            ArrayList var3 = new ArrayList();

            for (MacroConfig.CraftItem var5 : var2) {
                var3.add(var5.copy());
            }

            var0.craft.items = var3;
            var0.save();
        }
    }

    public static String saveCurrent(MacroConfig var0) {
        List<MacroConfig.CraftItem> var1 = var0.craft.items;
        if (var1.isEmpty()) {
            return null;
        } else {
            MacroConfig.CraftItem var2 = var1.get(0);

            String var3 = BazaarCatalog.pretty(var2.target) + (var1.size() > 1 ? " +" + (var1.size() - 1) : "") + " · " + switch (var2.amountMode) {
                case 1 -> "max";
                case 2 -> var2.pursePercent + "% purse";
                default -> String.format(Locale.ROOT, "%,d", var2.crafts);
            };
            String var4 = var3;

            for (int var5 = 2; var0.craft.presets.containsKey(var4) || isBuiltIn(var4); var5++) {
                var4 = var3 + " (" + var5 + ")";
            }

            ArrayList var8 = new ArrayList();

            for (MacroConfig.CraftItem var7 : var1) {
                var8.add(var7.copy());
            }

            var0.craft.presets.put(var4, var8);
            var0.save();
            return var4;
        }
    }
}
