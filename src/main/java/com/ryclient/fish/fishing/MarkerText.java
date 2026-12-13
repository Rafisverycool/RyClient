package com.ryclient.fish.fishing;

import java.util.regex.Pattern;

public final class MarkerText {
    public static final int MAX_LENGTH = 8;
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");

    private MarkerText() {
    }

    public static String clean(String var0) {
        return var0 == null ? "" : FORMATTING.matcher(var0).replaceAll("").strip();
    }

    public static boolean matches(String var0, String var1) {
        String var2 = clean(var0);
        return !var1.isEmpty() && var2.length() <= 8 && var2.contains(var1);
    }
}
