package com.altarmacro.fish.fishing;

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
