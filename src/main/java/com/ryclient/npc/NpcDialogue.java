package com.ryclient.npc;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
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
        MacroConfig c = RyClient.config();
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
        MacroConfig c = RyClient.config();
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
