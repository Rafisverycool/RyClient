package com.altarmacro.fish.detector;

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
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.util.Collection;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CreatureNameParser {
    private static final String NUMBER = "(\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?)";
    private static final Pattern HEALTH = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?)(?:\\s*/\\s*(\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?))?\\s*❤");
    private static final Pattern LEVEL = Pattern.compile("\\[\\s*[Ll][Vv]\\.?\\s*(\\d{1,6})\\s*\\]");
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private static final Pattern EDGE_SYMBOLS = Pattern.compile("^[^\\p{L}]+|[^\\p{L}\\p{N})]+$");

    private CreatureNameParser() {
    }

    public static Optional<CreatureNameParser.Parsed> parse(String var0, Collection<String> var1) {
        if (var0 == null) {
            return Optional.empty();
        } else {
            String var2 = FORMATTING.matcher(var0).replaceAll("").replace("️", "");
            Matcher var3 = HEALTH.matcher(var2);
            if (!var3.find()) {
                return Optional.empty();
            } else {
                String var4 = var2.substring(0, var3.start());
                OptionalInt var5 = OptionalInt.empty();
                Matcher var6 = LEVEL.matcher(var4);
                if (var6.find()) {
                    var5 = OptionalInt.of(Integer.parseInt(var6.group(1)));
                    var4 = var4.substring(var6.end());
                }

                String var7 = normalize(EDGE_SYMBOLS.matcher(var4.strip()).replaceAll(""));

                for (String var9 : var1) {
                    if (var9 != null && !var9.isBlank() && normalize(var9).equalsIgnoreCase(var7)) {
                        OptionalDouble var10 = var3.group(2) == null ? OptionalDouble.empty() : OptionalDouble.of(number(var3.group(2)));
                        return Optional.of(new CreatureNameParser.Parsed(var9.strip(), var5, number(var3.group(1)), var10));
                    }
                }

                return Optional.empty();
            }
        }
    }

    private static String normalize(String var0) {
        return var0.strip().replaceAll("\\s+", " ");
    }

    private static double number(String var0) {
        String var1 = var0.replace(",", "");

        double var2 = switch (Character.toLowerCase(var1.charAt(var1.length() - 1))) {
            case 'b' -> 1.0E9;
            case 'k' -> 1000.0;
            case 'm' -> 1000000.0;
            default -> 1.0;
        };
        if (var2 != 1.0) {
            var1 = var1.substring(0, var1.length() - 1);
        }

        return Double.parseDouble(var1) * var2;
    }

    public record Parsed(String name, OptionalInt level, double health, OptionalDouble maxHealth) {
    }
}
