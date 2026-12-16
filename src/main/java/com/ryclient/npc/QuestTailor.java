package com.ryclient.npc;

import com.google.gson.Gson;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Points the macros at what the quest wants (the miner at coal, the forager at birch, the fighter at zombies) and puts
 * your own settings back when the step is over. Also picks the right tool into your hand.
 */
final class QuestTailor {
    private static final Gson GSON = new Gson();
    private static String savedMining;
    private static String savedForage;
    private static String savedFight;
    /** The Combat module was off and a quest fight turned it on: off again afterwards. */
    private static boolean combatWasOff;

    private QuestTailor() {
    }

    /** Remember your settings (once per step). */
    private static void save() {
        ModConfig c = ModConfig.get();
        if (savedMining == null) {
            savedMining = GSON.toJson(c.mining);
            savedForage = GSON.toJson(c.forage);
            savedFight = GSON.toJson(c.fight);
        }
    }

    /** Your own settings back. */
    static void restore() {
        if (savedMining == null) {
            return;
        }
        ModConfig c = ModConfig.get();
        c.mining = GSON.fromJson(savedMining, ModConfig.Mining.class);
        c.forage = GSON.fromJson(savedForage, ModConfig.Foraging.class);
        c.fight = GSON.fromJson(savedFight, ModConfig.Fighting.class);
        savedMining = savedForage = savedFight = null;
        if (combatWasOff && com.ryclient.RyClient.config() != null) {
            com.ryclient.RyClient.config().modules.put("COMBAT", false);
            combatWasOff = false;
        }
        Log.log("quest", "your macro settings are back");
    }

    /** Block ids for the thing the objective asks for, or an empty list. */
    static List<String> blocksFor(String what) {
        Map.Entry<String, List<String>> e = QuestData.match(QuestData.get().blocks, what);
        return e == null ? List.of() : e.getValue();
    }

    static String mobFor(String what) {
        Map.Entry<String, String> e = QuestData.match(QuestData.get().mobs, what);
        return e == null ? null : e.getValue();
    }

    /** Miner on custom blocks = these. False: no blocks known (mithril/gemstone keep your mode). */
    static boolean mine(String what) {
        List<String> ids = blocksFor(what);
        if (ids.isEmpty()) {
            return false;
        }
        save();
        ModConfig.Mining m = ModConfig.get().mining;
        m.mode = 1;
        m.customBlocks = new ArrayList<>(ids);
        m.nuke = 0;
        Log.log("quest", "miner set to %s", ids);
        return true;
    }

    /** Forager on its own list = these logs. */
    static boolean chop(String what) {
        List<String> ids = blocksFor(what);
        if (ids.isEmpty()) {
            return false;
        }
        save();
        ModConfig.Foraging f = ModConfig.get().forage;
        f.trees = com.ryclient.foraging.TreeKinds.OWN_LIST;
        f.blocks = new ArrayList<>(ids);
        Log.log("quest", "forager set to %s", ids);
        return true;
    }

    /** Fighter on this mob only. */
    static boolean fight(String what) {
        String mob = mobFor(what);
        if (mob == null) {
            return false;
        }
        save();
        ModConfig.Fighting f = ModConfig.get().fight;
        f.names = mob;
        f.ignore = "";
        f.players = false;
        f.hostileOnly = false;
        com.ryclient.core.MacroConfig mc = com.ryclient.RyClient.config();
        if (mc != null && !mc.moduleOn("COMBAT")) {
            if (mc.modules == null) {
                mc.modules = new java.util.HashMap<>();
            }
            mc.modules.put("COMBAT", true);
            combatWasOff = true;
        }
        f.walk = true;
        Log.log("quest", "fighter set to %s", mob);
        return true;
    }

    /** Hotbar slot with the tool for a job, or -1. */
    static int toolSlot(LocalPlayer p, String job) {
        com.ryclient.core.MacroConfig mcfg = com.ryclient.RyClient.config();
        if (mcfg != null && mcfg.misc != null) {
            int set = switch (job) {
                case "FIGHT" -> mcfg.misc.questWeaponSlot;
                case "MINE" -> mcfg.misc.questPickSlot;
                case "CHOP" -> mcfg.misc.questAxeSlot;
                case "FARM", "COLLECT" -> mcfg.misc.questHoeSlot;
                default -> 0;
            };
            if (set >= 1 && set <= 9) {
                return set - 1;
            }
        }
        String[] want = switch (job) {
            case "MINE" -> new String[]{"pickaxe", "drill", "gauntlet"};
            case "CHOP" -> new String[]{"axe", "treecapitator", "chopper"};
            case "FARM", "COLLECT" -> new String[]{"hoe", "dicer", "knife", "shears"};
            case "FIGHT" -> new String[]{"sword", "blade", "katana", "bow", "scythe", "dagger", "axe"};
            case "FISH" -> new String[]{"rod"};
            default -> new String[0];
        };
        for (String w : want) {
            for (int i = 0; i < 9; i++) {
                ItemStack st = p.getInventory().getItem(i);
                String n = InventoryHelper.name(st).toLowerCase(Locale.ROOT);
                if (!st.isEmpty() && n.contains(w) && !(w.equals("axe") && n.contains("pickaxe") && !job.equals("MINE"))) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Holds the job's tool. False: none in the hotbar (said once by the caller). */
    static boolean holdTool(Minecraft mc, String job) {
        LocalPlayer p = mc.player;
        int s = toolSlot(p, job);
        if (s < 0) {
            return false;
        }
        if (p.getInventory().getSelectedSlot() != s) {
            com.ryclient.fish.player.PlayerActions.selectSlot(p, s);
        }
        return true;
    }
}
