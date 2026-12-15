package com.ryclient.npc;

import com.ryclient.RyClient;
import com.ryclient.core.Log;
import com.ryclient.core.MacroConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;

/**
 * Auto accept NPC dialogue: when an NPC line ("[NPC] ...") or a "Select an option:" line in chat carries clickable
 * options, it clicks one for you a few ticks later. One option: always taken. More than one: the first one, if
 * "Pick the first option" is on, else left to you. The same option is never clicked twice within a few seconds.
 */
public final class NpcDialogue {
    private NpcDialogue() {
    }

    private static ClickEvent pending;
    private static int wait;
    private static ClickEvent lastClick;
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
        boolean options = text.startsWith("Select an option");
        List<ClickEvent> clicks = new ArrayList<>();
        // every piece of the line with the click it really has (its own or its parent's, translated parts included)
        msg.visit((style, part) -> {
            ClickEvent e = style.getClickEvent();
            if (!part.isBlank() && usable(e, options) && !clicks.contains(e)) {
                clicks.add(e);
            }
            return Optional.empty();
        }, Style.EMPTY);
        if (clicks.isEmpty()) {
            if (options) {
                String raw = msg.toString();
                Log.log("npc", "options line with nothing clickable: %s", raw.length() > 1500 ? raw.substring(0, 1500) : raw);
            }
            return;
        }
        MacroConfig c = RyClient.config();
        if (clicks.size() > 1 && c != null && !c.npcAcceptFirst) {
            Log.log("npc", "%d options, left to you (pick the first option is off)", clicks.size());
            return;
        }
        ClickEvent click = clicks.get(0);
        long now = System.currentTimeMillis();
        if (click.equals(lastClick) && now - lastAt < 4000L) {
            return;
        }
        pending = click;
        wait = 4 + ThreadLocalRandom.current().nextInt(6); // 200-450 ms, like a person reading
    }

    /** A click that picks an option: runs a command, or sends the server a custom click. */
    private static boolean usable(ClickEvent e, boolean options) {
        return switch (e) {
            case null -> false;
            case ClickEvent.RunCommand r -> !r.command().isBlank();
            case ClickEvent.Custom custom -> options;
            case ClickEvent.SuggestCommand s -> options && s.command().startsWith("/");
            default -> false;
        };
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
        ClickEvent click = pending;
        pending = null;
        if (!on() && !NpcQuest.running()) {
            return;
        }
        lastClick = click;
        lastAt = System.currentTimeMillis();
        clicked++;
        Log.log("npc", "picking option: %s", click);
        switch (click) {
            case ClickEvent.RunCommand r -> command(mc, r.command());
            case ClickEvent.SuggestCommand s -> command(mc, s.command());
            case ClickEvent.Custom custom -> mc.getConnection().send(new ServerboundCustomClickActionPacket(custom.id(), custom.payload()));
            default -> {
            }
        }
    }

    private static void command(Minecraft mc, String cmd) {
        String c = cmd.trim();
        mc.getConnection().sendCommand(c.startsWith("/") ? c.substring(1) : c);
    }
}
