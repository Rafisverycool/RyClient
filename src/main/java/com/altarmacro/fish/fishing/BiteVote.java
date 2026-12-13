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


import java.util.EnumMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.Map.Entry;

public final class BiteVote {
    private final int window;
    private final Map<BiteVote.Signal, Integer> seenAt = new EnumMap<>(BiteVote.Signal.class);

    public BiteVote(int var1) {
        this.window = var1;
    }

    public void record(BiteVote.Signal var1, int var2) {
        this.seenAt.put(var1, var2);
    }

    public void clear() {
        this.seenAt.clear();
    }

    public String result(int var1, int var2, int var3) {
        int var4 = Math.min(var2, var3);
        StringJoiner var5 = new StringJoiner(" + ");
        int var6 = 0;

        for (Entry var8 : this.seenAt.entrySet()) {
            if (var1 - (Integer)var8.getValue() <= this.window) {
                var5.add(((BiteVote.Signal)var8.getKey()).label);
                var6++;
            }
        }

        return var4 > 0 && var6 >= var4 ? var5.toString() : null;
    }

    public static enum Signal {
        FLAG("biting flag"),
        SOUND("sound"),
        MOTION("motion");

        private final String label;

        private Signal(String nullxx) {
            this.label = nullxx;
        }

        private static BiteVote.Signal[] $values() {
            return new BiteVote.Signal[]{FLAG, SOUND, MOTION};
        }
    }
}
