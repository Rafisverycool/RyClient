package com.altarmacro.npc;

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
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/**
 * Auto accept NPC dialogue: when an NPC line ("[NPC] ...") or a "Select an option:" line in chat carries clickable
 * options, it clicks one for you a few ticks later. One option: always taken. More than one: the first one, if
 * "Pick the first option" is on, else left to you. The same option is never clicked twice within a few seconds.
 */
public final class NpcDialogue {
    private NpcDialogue() {
    }

    private static String pending;
    private static int wait;
    private static String lastCmd;
    private static long lastAt;
    private static int clicked;

    public static int clicked() {
        return clicked;
    }

    private static boolean on() {
        MacroConfig c = AltarMacroClient.config();
        return c != null && c.npcAutoAccept && c.moduleOn("NPCS");
    }

    /** When the last NPC dialogue line came in (any NPC line, also with auto accept off). */
    public static volatile long lastLine;

    public static void onChat(Component msg) {
        String text = msg.getString().trim();
        if (!text.startsWith("[NPC]") && !text.startsWith("Select an option")) {
            return;
        }
        lastLine = System.currentTimeMillis();
        if (!on() && !NpcQuest.running()) {
            return;
        }
        List<String> cmds = new ArrayList<>();
        collect(msg, cmds);
        if (cmds.isEmpty()) {
            return;
        }
        MacroConfig c = AltarMacroClient.config();
        if (cmds.size() > 1 && c != null && !c.npcAcceptFirst) {
            return;
        }
        String cmd = cmds.get(0);
        long now = System.currentTimeMillis();
        if (cmd.equals(lastCmd) && now - lastAt < 4000L) {
            return;
        }
        pending = cmd;
        wait = 4 + ThreadLocalRandom.current().nextInt(6); // 200-450 ms, like a person reading
    }

    private static void collect(Component c, List<String> out) {
        if (c.getStyle().getClickEvent() instanceof ClickEvent.RunCommand(String command)) {
            String s = command == null ? "" : command.trim();
            if (!s.isEmpty() && !out.contains(s)) {
                out.add(s);
            }
        }
        for (Component sib : c.getSiblings()) {
            collect(sib, out);
        }
    }

    public static void tick(Minecraft mc) {
        if (pending == null) {
            return;
        }
        if (mc.getConnection() == null || mc.player == null) {
            pending = null;
            return;
        }
        if (--wait > 0) {
            return;
        }
        String cmd = pending;
        pending = null;
        if (!on() && !NpcQuest.running()) {
            return;
        }
        lastCmd = cmd;
        lastAt = System.currentTimeMillis();
        clicked++;
        mc.getConnection().sendCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
    }
}
