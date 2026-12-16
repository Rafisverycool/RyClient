package com.ryclient.npc;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.UserInput;
import com.ryclient.fish.sound.SoundFx;
import com.ryclient.hunting.HuntWarps;
import com.ryclient.pathfinding.WarpTo;
import com.ryclient.rotation.Rotator;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * Auto goto quest NPC: reads the "Objective" on your sidebar, finds that NPC on the wiki list, gets there (etherwarp
 * with an Aspect of the Void / End in your hotbar, else walking, with /warp to its island like the NPC finder),
 * looks at it and talks to it. In auto mode it waits for the objective to change and goes to the next NPC; with
 * Auto accept dialogue on, the dialogue options get clicked too. Any key of yours cancels the warp / walk.
 */
public final class NpcQuest {
    private NpcQuest() {
    }

    private enum Phase { FIND, WARP, WALK, TALK, AFTER }

    private static Phase phase;
    private static boolean auto;
    private static NpcWiki.Place to;
    private static String lastObjective = "";
    private static String lastNpc = "";
    private static int ticks;
    private static int talks;
    private static int idle;
    private static long since;
    private static long talkedAt;
    private static boolean doneSound;
    private static String status = "";

    public static boolean running() {
        return phase != null;
    }

    public static boolean auto() {
        return phase != null && auto;
    }

    public static String status() {
        return status;
    }

    public static NpcWiki.Place target() {
        return to;
    }

    private static void say(Minecraft mc, ChatFormatting c, String s) {
        AltarMacro.say(mc, c, "Quest: " + s);
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
        return ClientCommands.literal(name)
            .executes(ctx -> {
                Minecraft mc = Minecraft.getInstance();
                if (running()) {
                    stop(mc, "Stopped.");
                } else {
                    startAuto(mc);
                }
                return 1;
            })
            .then(ClientCommands.literal("stop").executes(ctx -> {
                stop(Minecraft.getInstance(), "Stopped.");
                QuestRunner.stop(Minecraft.getInstance(), "Stopped.");
                return 1;
            }))
            .then(ClientCommands.literal("skip").executes(ctx -> {
                QuestRunner.skip(Minecraft.getInstance());
                return 1;
            }))
            .then(ClientCommands.literal("dry").executes(ctx -> {
                QuestRunner.dry(Minecraft.getInstance());
                return 1;
            }))
            .then(ClientCommands.literal("run").executes(ctx -> {
                Minecraft mc = Minecraft.getInstance();
                if (QuestRunner.running()) {
                    QuestRunner.stop(mc, "Stopped.");
                } else {
                    QuestRunner.start(mc);
                }
                return 1;
            }))
            .then(ClientCommands.argument("npc", StringArgumentType.greedyString()).suggests((ctx, b) -> {
                NpcFinder.load(false);
                java.util.HashSet<String> seen = new java.util.HashSet<>();
                for (NpcWiki.Place p : NpcWiki.search(b.getRemaining())) {
                    if (seen.size() < 30 && seen.add(p.name())) {
                        b.suggest(p.name());
                    }
                }
                return b.buildFuture();
            }).executes(ctx -> {
                startOnce(Minecraft.getInstance(), StringArgumentType.getString(ctx, "npc"));
                return 1;
            }));
    }

    // ------------------------------------------------------------------ start / stop

    public static void startAuto(Minecraft mc) {
        if (!allowed(mc)) {
            return;
        }
        NpcFinder.load(false);
        auto = true;
        to = null;
        lastObjective = "";
        lastNpc = "";
        talks = 0;
        idle = 0;
        go(Phase.FIND, "Reading your objective");
        say(mc, ChatFormatting.AQUA, "following your quest objective. /h quest stop to stop.");
    }

    public static void startOnce(Minecraft mc, String npc) {
        if (!allowed(mc)) {
            return;
        }
        NpcFinder.load(false);
        NpcWiki.Place p = best(mc, NpcWiki.search(npc), npc);
        if (p == null) {
            say(mc, ChatFormatting.RED, NpcWiki.places().isEmpty() ? "the NPC list isn't loaded yet, try again in a few seconds." : "no NPC called \"" + npc + "\" on the wiki.");
            return;
        }
        auto = false;
        talks = 0;
        travel(mc, p);
    }

    private static boolean allowed(Minecraft mc) {
        MacroConfig c = RyClient.config();
        if (c != null && !c.moduleOn("NPCS")) {
            say(mc, ChatFormatting.GRAY, "the NPC finder module is off (RyClient -> Modules).");
            return false;
        }
        return mc.player != null;
    }

    public static void stop(Minecraft mc, String msg) {
        if (phase == null) {
            return;
        }
        phase = null;
        to = null;
        status = "";
        if (WarpTo.running()) {
            WarpTo.stop(mc, null);
        }
        if (NpcFinder.running()) {
            NpcFinder.stop(mc, null);
        }
        Rotator.settle();
        if (msg != null) {
            say(mc, ChatFormatting.GRAY, msg);
        }
    }

    private static void go(Phase p, String s) {
        phase = p;
        ticks = 0;
        since = System.currentTimeMillis();
        status = s;
    }

    // ------------------------------------------------------------------ objective

    /** The sidebar line under "Objective", or null. */
    public static String objective(Minecraft mc) {
        if (mc.level == null) {
            return null;
        }
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) {
            return null;
        }
        List<PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
        entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
        boolean next = false;
        for (PlayerScoreEntry e : entries) {
            String line = line(sb, e).trim();
            if (next && !line.isEmpty()) {
                return line;
            }
            if (line.equalsIgnoreCase("Objective") || line.equalsIgnoreCase("Objectives")) {
                next = true;
            }
        }
        return null;
    }

    /** All sidebar lines, top to bottom. */
    public static List<String> sidebar(Minecraft mc) {
        List<String> out = new ArrayList<>();
        if (mc.level == null) {
            return out;
        }
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) {
            return out;
        }
        List<PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
        entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
        for (PlayerScoreEntry e : entries) {
            out.add(line(sb, e).trim());
        }
        return out;
    }

    /** Every line under "Objective" up to the next blank line (long objectives wrap onto two or three). */
    public static List<String> objectives(Minecraft mc) {
        List<String> out = new ArrayList<>();
        boolean in = false;
        for (String l : sidebar(mc)) {
            if (in) {
                if (l.isEmpty() || l.contains("www.hypixel") || l.toLowerCase(java.util.Locale.ROOT).startsWith("objective")) {
                    break;
                }
                out.add(l);
            } else if (l.equalsIgnoreCase("Objective") || l.equalsIgnoreCase("Objectives")) {
                in = true;
            }
        }
        return out;
    }

    /**
     * The arrow after "Objective" on the sidebar (which way to go, relative to where you face), as degrees to turn
     * right (0 ahead, 90 right, 180 behind, -90 left), or NaN when there's no arrow.
     */
    public static float objectiveArrow(Minecraft mc) {
        if (mc.level == null) {
            return Float.NaN;
        }
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) {
            return Float.NaN;
        }
        for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
            PlayerTeam t = sb.getPlayersTeam(e.owner());
            String raw = t != null ? t.getPlayerPrefix().getString() + t.getPlayerSuffix().getString() : e.ownerName().getString();
            String c = ChatFormatting.stripFormatting(raw);
            if (c == null || !c.trim().toLowerCase(java.util.Locale.ROOT).startsWith("objective")) {
                continue;
            }
            String a = "\u2191\u2197\u2192\u2198\u2193\u2199\u2190\u2196"; // ↑↗→↘↓↙←↖
            float[] deg = {0F, 45F, 90F, 135F, 180F, -135F, -90F, -45F};
            for (int i = 0; i < c.length(); i++) {
                int k = a.indexOf(c.charAt(i));
                if (k >= 0) {
                    return deg[k];
                }
            }
            return Float.NaN;
        }
        return Float.NaN;
    }

    /** The zone line of the sidebar (the one with the zone symbol, stripped to plain text), or "". */
    public static String zoneLine(Minecraft mc) {
        if (mc.level == null) {
            return "";
        }
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) {
            return "";
        }
        for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
            PlayerTeam t = sb.getPlayersTeam(e.owner());
            String raw = t != null ? t.getPlayerPrefix().getString() + t.getPlayerSuffix().getString() : e.ownerName().getString();
            if (raw.contains("\u23E3") || raw.contains("\u0444")) { // ⏣ (or ф in the Rift)
                String c = ChatFormatting.stripFormatting(raw);
                return (c == null ? raw : c).replaceAll("[^\\x20-\\x7E]", "").trim();
            }
        }
        return "";
    }

    private static String line(Scoreboard sb, PlayerScoreEntry e) {
        PlayerTeam t = sb.getPlayersTeam(e.owner());
        String s = t != null ? t.getPlayerPrefix().getString() + t.getPlayerSuffix().getString() : e.ownerName().getString();
        String clean = ChatFormatting.stripFormatting(s);
        return (clean == null ? s : clean).replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    /** The NPC an objective line names: the longest wiki NPC name found in it, this island first. */
    static NpcWiki.Place npcIn(Minecraft mc, String objective) {
        if (objective == null || objective.isBlank()) {
            return null;
        }
        String o = " " + objective.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9' ]", " ") + " ";
        List<NpcWiki.Place> hits = new ArrayList<>();
        for (NpcWiki.Place p : NpcWiki.places()) {
            String n = p.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9' ]", " ").trim();
            if (n.length() >= 3 && o.contains(" " + n + " ")) {
                hits.add(p);
            }
        }
        if (hits.isEmpty()) {
            String rest = objective.replaceFirst("(?i)^(talk to|talk with|speak to|speak with|visit|find|go to|return to|ask|meet|bring .* to|give .* to)\\s+", "").trim();
            if (!rest.equals(objective.trim()) && rest.length() >= 3) {
                return best(mc, NpcWiki.search(rest), rest);
            }
            return null;
        }
        int longest = hits.stream().mapToInt(p -> p.name().length()).max().orElse(0);
        hits.removeIf(p -> p.name().length() < longest);
        return best(mc, hits, null);
    }

    private static NpcWiki.Place best(Minecraft mc, List<NpcWiki.Place> list, String exact) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        String area = NpcFinder.area(mc);
        NpcWiki.Place first = null;
        for (NpcWiki.Place p : list) {
            if (exact != null && !p.name().equalsIgnoreCase(exact.trim()) && first != null) {
                continue;
            }
            if (area != null && NpcWiki.sameIsland(area, p.island())) {
                return p;
            }
            if (first == null) {
                first = p;
            }
        }
        return first;
    }

    // ------------------------------------------------------------------ travel

    private static Vec3 pos(NpcWiki.Place p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    private static boolean sameIsland(Minecraft mc, NpcWiki.Place p) {
        String area = NpcFinder.area(mc);
        return area == null || NpcWiki.sameIsland(area, p.island());
    }

    private static void travel(Minecraft mc, NpcWiki.Place p) {
        LocalPlayer pl = mc.player;
        to = p;
        lastNpc = p.name();
        MacroConfig c = RyClient.config();
        double d = pl.position().distanceTo(pos(p));
        if (d <= 4.0 && sameIsland(mc, p)) {
            go(Phase.TALK, "Talking to " + p.name());
            return;
        }
        boolean ether = (c == null || c.npcQuestEther) && com.ryclient.pathfinding.travel.TravelModes.allows(com.ryclient.pathfinding.travel.TravelModes.Module.NPC, com.ryclient.pathfinding.travel.TravelModes.Mode.ETHER) && HuntWarps.etherSlot(pl) >= 0;
        if (ether && sameIsland(mc, p) && d > 12.0) {
            Entity npc = npcEntity(mc, p);
            if (npc != null) {
                WarpTo.start(mc, null, npc);
            } else {
                WarpTo.start(mc, BlockPos.containing(p.x(), p.y() - 1.0, p.z()), null);
            }
            if (WarpTo.running()) {
                go(Phase.WARP, "Etherwarping to " + p.name());
                return;
            }
        }
        NpcFinder.start(mc, p);
        if (NpcFinder.running()) {
            go(Phase.WALK, "Walking to " + p.name());
        } else {
            stop(mc, "couldn't start walking to " + p.name() + ".");
        }
    }

    /** The NPC standing at a wiki spot: matched by its name tag, else whatever stands closest to the spot. */
    public static Entity npcEntity(Minecraft mc, NpcWiki.Place p) {
        if (mc.level == null) {
            return null;
        }
        String name = p.name().toLowerCase(Locale.ROOT);
        Vec3 spot = pos(p);
        Entity tag = null;
        double tagD = 1.0E9;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ArmorStand) || !e.hasCustomName()) {
                continue;
            }
            String n = ChatFormatting.stripFormatting(e.getCustomName().getString());
            if (n != null && n.toLowerCase(Locale.ROOT).contains(name)) {
                double d = e.position().distanceToSqr(spot);
                if (d < tagD) {
                    tagD = d;
                    tag = e;
                }
            }
        }
        Vec3 near = tag != null ? tag.position() : spot;
        double limit = tag != null ? 3.0 : 4.0;
        Entity best = null;
        double bd = limit * limit;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || e instanceof ArmorStand || !(e instanceof LivingEntity) || !e.isAlive()) {
                continue;
            }
            double dx = e.getX() - near.x;
            double dz = e.getZ() - near.z;
            double dy = Math.abs(e.getY() - near.y);
            double d = dx * dx + dz * dz;
            if (dy < 4.0 && d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ tick

    public static void tick(Minecraft mc) {
        if (phase == null) {
            return;
        }
        LocalPlayer p = mc.player;
        if (mc.getConnection() == null) {
            stop(mc, null);
            return;
        }
        if (p == null || mc.level == null) {
            return;
        }
        ticks++;
        switch (phase) {
            case FIND -> find(mc);
            case WARP -> {
                if (!WarpTo.running()) {
                    double d = p.position().distanceTo(pos(to));
                    if (d <= 4.0) {
                        go(Phase.TALK, "Talking to " + to.name());
                    } else if (UserInput.last() > since + 300L && d > 12.0) {
                        stop(mc, "cancelled.");
                    } else {
                        NpcFinder.start(mc, to);
                        go(Phase.WALK, "Walking to " + to.name());
                    }
                }
            }
            case WALK -> {
                if (!NpcFinder.running()) {
                    double d = p.position().distanceTo(pos(to));
                    if (d <= 6.5) {
                        go(Phase.TALK, "Talking to " + to.name());
                    } else {
                        stop(mc, "didn't get to " + to.name() + ".");
                    }
                }
            }
            case TALK -> talk(mc, p);
            case AFTER -> after(mc);
        }
    }

    private static void find(Minecraft mc) {
        if (ticks % 10 != 1) {
            return;
        }
        if (NpcWiki.places().isEmpty()) {
            status = NpcWiki.loading() ? "Loading the NPC list" : "No NPC list (NPC finder -> Refresh)";
            if (!NpcWiki.loading() && ticks > 200) {
                stop(mc, "no NPC list. Open the NPC finder and press Refresh.");
            }
            return;
        }
        String o = objective(mc);
        NpcWiki.Place p = npcIn(mc, o);
        if (p == null) {
            status = o == null ? "No objective on your sidebar" : "Objective has no NPC: " + o;
            if (++idle > 120) { // ~60 s with nothing to do
                stop(mc, o == null ? "no objective on your sidebar." : "your objective doesn't name an NPC (\"" + o + "\").");
            }
            return;
        }
        idle = 0;
        lastObjective = o;
        talks = 0;
        say(mc, ChatFormatting.AQUA, "next NPC: " + p.name() + " (" + NpcFinder.where(p) + ").");
        travel(mc, p);
    }

    private static void talk(Minecraft mc, LocalPlayer p) {
        Entity npc = npcEntity(mc, to);
        if (npc == null) {
            if (ticks > 60) {
                stop(mc, "can't see " + to.name() + " here.");
            }
            return;
        }
        Vec3 aim = npc.getBoundingBox().getCenter().add(0.0, npc.getBbHeight() * 0.25, 0.0);
        float[] a = Rotator.anglesTo(p.getEyePosition(), aim);
        Rotator.lookAt(a[0], a[1]);
        if (ticks < 4 || Rotator.busy() && ticks < 30) {
            return;
        }
        if (p.getEyePosition().distanceTo(aim) > 4.5) {
            if (ticks > 40) {
                NpcFinder.start(mc, to);
                go(Phase.WALK, "Walking to " + to.name());
            }
            return;
        }
        mc.gameMode.interact(p, npc, new EntityHitResult(npc, aim), InteractionHand.MAIN_HAND);
        talks++;
        talkedAt = System.currentTimeMillis();
        doneSound = false;
        go(Phase.AFTER, "Talking to " + to.name());
    }

    /** Done talking: 10 s since you talked to it and since its last line of dialogue. */
    private static boolean doneTalking() {
        long now = System.currentTimeMillis();
        return now - talkedAt >= 10000L && now - NpcDialogue.lastLine >= 10000L;
    }

    private static void finishedSound(Minecraft mc) {
        if (doneSound) {
            return;
        }
        doneSound = true;
        com.ryclient.fish.sound.SoundFx.play(1.4F);
        say(mc, ChatFormatting.GREEN, "done talking to " + lastNpc + ".");
    }

    private static void after(Minecraft mc) {
        if (ticks % 10 != 0) {
            return;
        }
        if (!doneTalking()) {
            status = "Talking to " + lastNpc;
            ticks = Math.min(ticks, 10);
            return;
        }
        finishedSound(mc);
        if (!auto) {
            stop(mc, null);
            return;
        }
        status = "Done with " + lastNpc + ", waiting for the next objective";
        String o = objective(mc);
        NpcWiki.Place p = npcIn(mc, o);
        boolean changed = o != null && !o.equals(lastObjective);
        if (changed) {
            if (p == null) {
                lastObjective = o;
                go(Phase.FIND, "Objective: " + o);
                return;
            }
            lastObjective = o;
            talks = 0;
            say(mc, ChatFormatting.AQUA, "next NPC: " + p.name() + " (" + NpcFinder.where(p) + ").");
            travel(mc, p);
            return;
        }
        if (ticks >= 110) { // ~5 s after the dialogue ended and the objective is still the same: talk again (dialogue can need a few clicks)
            if (talks >= 4) {
                stop(mc, "the objective didn't change after talking to " + lastNpc + " " + talks + " times. Stopped.");
            } else if (to != null) {
                go(Phase.TALK, "Talking to " + to.name() + " again");
            } else {
                go(Phase.FIND, "Reading your objective");
            }
        }
    }
}
