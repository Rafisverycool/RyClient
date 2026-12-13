package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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


import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Ping {
    private static final Map<Integer, Long> sent = new ConcurrentHashMap<>();
    private static final ArrayDeque<Double> samples = new ArrayDeque<>();
    private static volatile double rtt = -1.0;

    private Ping() {
    }

    public static void sent(int var0) {
        if (sent.size() > 256) {
            sent.clear();
        }

        sent.put(var0, System.nanoTime());
    }

    public static void arrived(int var0) {
        long var1 = System.nanoTime();
        Long var3 = sent.remove(var0);
        sent.keySet().removeIf(var1x -> var1x <= var0);
        if (var3 != null) {
            double var4 = (var1 - var3) / 1000000.0;
            if (!(var4 < 2.0) && !(var4 > 3000.0)) {
                synchronized (samples) {
                    samples.addLast(var4);

                    while (samples.size() > 40) {
                        samples.removeFirst();
                    }

                    double[] var7 = samples.stream().mapToDouble(Double::doubleValue).toArray();
                    Arrays.sort(var7);
                    double var8 = var7[(int)Math.floor((var7.length - 1) * 0.2)];
                    rtt = rtt < 0.0 ? var8 : rtt + (var8 - rtt) * 0.3;
                }
            }
        }
    }

    public static boolean measured() {
        return rtt > 0.0;
    }

    public static int ms() {
        if (rtt > 0.0) {
            return (int)Math.round(rtt);
        } else {
            Minecraft var0 = Minecraft.getInstance();
            if (var0.getConnection() != null && var0.player != null) {
                PlayerInfo var1 = var0.getConnection().getPlayerInfo(var0.player.getUUID());
                int var2 = var1 == null ? 0 : var1.getLatency();
                return var2 > 5 ? var2 : 0;
            } else {
                return 0;
            }
        }
    }

    public static void reset() {
        rtt = -1.0;
        sent.clear();
        synchronized (samples) {
            samples.clear();
        }
    }
}
