package com.ryclient.gui.dashboard;

import com.ryclient.RyClient;
import com.ryclient.bazaar.flipper.BazaarFlipper;
import com.ryclient.combat.Fighter;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.data.Sheet;
import com.ryclient.foraging.Forager;
import com.ryclient.gui.Tabs;
import com.ryclient.hunting.Catcher;
import com.ryclient.hunting.Hunter;
import com.ryclient.keys.KeyHolder;
import com.ryclient.mining.Miner;
import com.ryclient.mining.MiningQol;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.recorder.Recorder;
import com.ryclient.scheduler.Scheduler;
import net.minecraft.client.Minecraft;

/** Turning whole modules on and off (stops whatever that module was running). */
public final class Modules {
    private Modules() {
    }

    /** Modules listed in data/modules.csv can be switched off; the rest are always on. */
    public static boolean switchable(Tabs.Tab tab) {
        return Sheet.map("modules").containsKey(tab.name());
    }

    public static String desc(Tabs.Tab tab) {
        return Sheet.map("modules").getOrDefault(tab.name(), "");
    }

    public static boolean on(Tabs.Tab tab) {
        MacroConfig c = RyClient.config();
        return c == null || c.moduleOn(tab.name());
    }

    public static void set(Tabs.Tab tab, boolean on) {
        MacroConfig c = RyClient.config();
        c.modules.put(tab.name(), on);
        c.save();
        if (on) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        switch (tab) {
            case ALTAR -> {
                if (RyClient.macro().running()) {
                    RyClient.macro().stop(mc, "Altar module turned off.");
                }
            }
            case CRAFT -> {
                if (RyClient.craft().running()) {
                    RyClient.craft().stop(mc, "Bazaar module turned off.");
                    BazaarFlipper.stop(mc, "Bazaar module turned off.");
                }
            }
            case KEYS -> KeyHolder.releaseAll();
            case RECORDER -> {
                if (Recorder.recording() || Recorder.playing() || Recorder.countingDown()) {
                    Recorder.stopAll(mc);
                }
            }
            case SCHEDULER -> Scheduler.stop(mc, "module turned off.");
            case MINING -> {
                Miner.stop(mc, "Mining module turned off.");
                MiningQol.stop(mc);
            }
            case FARMING -> {
                com.ryclient.farming.PestDestroyer.stop(mc, null);
                com.ryclient.farming.Farmer.stop(mc, "Farming module turned off.");
            }
            case FORAGING -> Forager.stop(mc, "Foraging module turned off.");
            case HUNTING -> {
                Hunter.stop(mc, "Hunting module turned off.");
                Catcher.stop(mc, "Hunting module turned off.");
            }
            case CATCH -> Catcher.stop(mc, "Auto Catch module turned off.");
            case COMBAT -> Fighter.stop(mc, "Combat module turned off.");
            case NPCS -> {
                NpcFinder.stop(mc, "module turned off.");
                NpcQuest.stop(mc, "module turned off.");
            }
            default -> {
            }
        }
    }
}
