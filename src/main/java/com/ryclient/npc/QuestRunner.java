package com.ryclient.npc;

import com.google.gson.Gson;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.travel.Travel;
import com.ryclient.pathfinding.travel.TravelModes;
import com.ryclient.rotation.Rotator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Dynamic quest completer (/h quest run). Once a second it reads the objective (every line of it) on the sidebar,
 * works out a step and runs it, switching as soon as the objective changes. Steps:
 * <ul>
 *   <li>TALK: an NPC the objective names ({@link NpcQuest} walks there, talks, clicks the dialogue)</li>
 *   <li>GIVE: bring / give / deliver N X to NPC: enough X → talk to them (hands it in), else collect X first</li>
 *   <li>GOTO: go to / reach a zone (wiki zone, or a spot in config/ryclient/quests.json); done when the sidebar
 *       shows that zone or it's there</li>
 *   <li>FIGHT / MINE / CHOP: the fighter, miner or forager, pointed at the quest's mob, ore or log
 *       ({@link QuestTailor}; your settings come back afterwards), with the right tool in hand</li>
 *   <li>COLLECT: anything else breakable (flowers, crops, sand...) by {@link QuestCollect}</li>
 *   <li>CATCH / HUNT / FISH: the catcher, hunter or auto fishing</li>
 *   <li>USE: hold / eat / equip / use an item: picks it into the hand and right clicks</li>
 *   <li>INTERACT: open / use / click a block (anvil, chest, crafting table, lever...): walks up and right clicks</li>
 *   <li>BUY / CRAFT: only within the spending cap in quests.json (default 0: stops and tells you)</li>
 * </ul>
 * Stalls (no progress in the counter for 4 minutes): restarts the step once, then skips it. A failed warp says the
 * island may be locked. Kicked to a lobby: goes back to SkyBlock and carries on. /h quest skip skips the objective,
 * /h quest dry says what it would do. The state is saved so a restart picks it up again.
 */
public final class QuestRunner {
    private enum Phase { READ, TRAVEL, TALK, JOB, USE, INTERACT, FOLLOW, ROAM, PAUSED }

    enum Job { FIGHT, CATCH, HUNT, MINE, CHOP, COLLECT, FISH }

    private record Plan(String what, Runnable run) {
    }

    /** bring / give N X [to NPC] (the "to NPC" part is often missing: the arrow shows who). */
    private static final Pattern REACH = Pattern.compile("(?i)^(?:reach|get|unlock|level up)\\s+(?:your\\s+)?(.+?)\\s+collection(?:\\s+(?:to\\s+)?(?:level\\s+)?([IVXLC]+|\\d+))?");
    private static final Pattern LEVEL_UP = Pattern.compile("COLLECTION LEVEL UP\\s+(.+?)\\s+\\S*\\u279c\\s*(\\S+)");
    private static final Pattern GIVE = Pattern.compile("(?i)^(?:bring|give|deliver|hand in|hand over|take|return|turn in)\\s+(?:x\\s*)?(?:(\\d[\\d,]*)\\s*x?\\s+)?(.+?)(?:\\s+(?:to|back to)\\s+(.+))?$");
    private static final Pattern GO = Pattern.compile("(?i)^(?:go|travel|head|walk|return|get)\\s+(?:back\\s+)?to\\s+(?:the\\s+)?(.+)$|^(?:reach|visit|explore|enter)\\s+(?:the\\s+)?(.+)$");
    private static final Pattern COUNT = Pattern.compile("(\\d[\\d,.]*[kKmM]?)\\s*/\\s*(\\d[\\d,.]*[kKmM]?)|(\\d+(?:\\.\\d+)?)%");
    private static final Pattern NUM = Pattern.compile("x?\\s*(\\d+)\\s*x?\\s+(.+)");
    private static final Pattern USE = Pattern.compile("(?i)^(?:use|eat|drink|equip|wear|hold|consume|apply|right[- ]click)\\s+(?:an?\\s+|the\\s+|your\\s+)?(.+)$");
    private static final Pattern INTERACT = Pattern.compile("(?i)^(?:open|use|click|interact with|pull|press|sit on)\\s+(?:an?\\s+|the\\s+)?(anvil|chest|crafting table|workbench|enchanting table|furnace|lever|button|door|bed|brewing stand|ender chest|cauldron|bookshelf|composter|jukebox|note block)\\b.*$");

    private static Phase phase;
    private static Phase beforePause;
    private static String objective = "";
    private static String status = "";
    private static int ticks;
    private static Job job;
    private static String jobFor = "";
    private static NpcWiki.Place spot;
    private static String useItem;
    private static BlockPos useBlock;
    private static int useTries;
    private static long progressAt;
    private static String progress = "";
    private static int restarts;
    private static long startedAt;
    private static long lobbyAt;
    private static int done;
    private static boolean warnedTool;
    /** Give step: the objective we already tried handing in for, and how many to gather before trying again. */
    private static String giveTried = "";
    private static String giveItem = "";
    /** The last real item a give objective named ("Give x16 Cobblestone"), for a later "Give items to …". */
    private static String lastGiveItem;
    private static int lastGiveNeed;
    private static NpcWiki.Place talkNpc;
    private static int talkTries;
    private static int giveTarget;
    /** Gathering: items in the inventory last time it changed (nothing mined for a while → move). */
    private static int invSum = -1;
    private static long invAt;
    private static Vec3 roamTo;
    private static int roamTicks;
    private static final Set<String> skipped = new HashSet<>();

    private QuestRunner() {
    }

    public static boolean running() {
        return phase != null;
    }

    public static String status() {
        return status;
    }

    static void say(Minecraft mc, ChatFormatting c, String s) {
        AltarMacro.say(mc, c, "Quest: " + s);
    }

    // ------------------------------------------------------------------ start / stop / commands

    public static void start(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        NpcFinder.load(false);
        QuestData.get();
        phase = Phase.READ;
        objective = "";
        ticks = 0;
        done = 0;
        startedAt = System.currentTimeMillis();
        skipped.clear();
        save();
        say(mc, ChatFormatting.AQUA, "doing your objectives. /h quest stop, /h quest skip, /h quest dry. Spots and quests: config/ryclient/quests.json");
    }

    public static void stop(Minecraft mc, String why) {
        if (phase == null) {
            return;
        }
        phase = null;
        status = "";
        stopWork(mc);
        save();
        if (why != null) {
            say(mc, ChatFormatting.GRAY, why);
        }
    }

    /** /h quest skip: leave this objective alone for the session. */
    public static void skip(Minecraft mc) {
        String o = joined(mc);
        if (o == null) {
            say(mc, ChatFormatting.GRAY, "no objective to skip.");
            return;
        }
        skipped.add(base(o));
        say(mc, ChatFormatting.YELLOW, "skipping \"" + o + "\".");
        if (running()) {
            stopWork(mc);
            phase = Phase.READ;
        }
    }

    /** /h quest dry: what it would do for the objective now, without doing it. */
    public static void dry(Minecraft mc) {
        String o = joined(mc);
        if (o == null) {
            say(mc, ChatFormatting.GRAY, "no objective on your sidebar.");
            return;
        }
        Plan p = plan(mc, mc.player, o);
        say(mc, ChatFormatting.AQUA, "\"" + o + "\" -> " + (p == null ? "don't know how yet" : p.what()));
    }

    private static void stopWork(Minecraft mc) {
        if (NpcQuest.running()) {
            NpcQuest.stop(mc, null);
        }
        if (NpcFinder.running()) {
            NpcFinder.stop(mc, null);
        }
        stopJob(mc);
        mc.options.keyUse.setDown(false);
        useItem = null;
        useBlock = null;
    }

    private static void stopJob(Minecraft mc) {
        if (job != null) {
            switch (job) {
                case FIGHT -> com.ryclient.combat.Fighter.stop(mc, null);
                case CATCH -> com.ryclient.hunting.Catcher.stop(mc, null);
                case HUNT -> com.ryclient.hunting.Hunter.stop(mc, null);
                case MINE -> com.ryclient.mining.Miner.stop(mc, null);
                case CHOP -> com.ryclient.foraging.Forager.stop(mc, null);
                case COLLECT -> QuestCollect.stop(mc);
                case FISH -> {
                    if (com.ryclient.fish.AutoFishClient.controller() != null && com.ryclient.fish.AutoFishClient.controller().isEnabled()) {
                        com.ryclient.fish.AutoFishClient.controller().stop(mc, "quest step done");
                    }
                }
            }
        }
        job = null;
        QuestTailor.restore();
    }

    private static boolean jobRunning() {
        if (job == null) {
            return false;
        }
        return switch (job) {
            case FIGHT -> com.ryclient.combat.Fighter.running();
            case CATCH -> com.ryclient.hunting.Catcher.running();
            case HUNT -> com.ryclient.hunting.Hunter.running();
            case MINE -> com.ryclient.mining.Miner.running();
            case CHOP -> com.ryclient.foraging.Forager.running();
            case COLLECT -> QuestCollect.running();
            case FISH -> com.ryclient.fish.AutoFishClient.controller() != null && com.ryclient.fish.AutoFishClient.controller().isEnabled();
        };
    }

    // ------------------------------------------------------------------ tick

    private static boolean keyDown;

    public static void tick(Minecraft mc) {
        com.ryclient.core.MacroConfig c = com.ryclient.RyClient.config();
        int k = c == null || c.visuals == null ? -1 : c.visuals.questKey;
        boolean down = k >= 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(k);
        if (down && !keyDown && mc.gui.screen() == null && mc.player != null) {
            if (running()) {
                stop(mc, "Stopped.");
            } else {
                start(mc);
            }
        }
        keyDown = down;
        QuestCollect.tick(mc);
        QuestMenus.tick(mc);
        if (phase == null) {
            return;
        }
        LocalPlayer p = mc.player;
        // disconnected / between worlds: wait (a restart picks the state up from the file)
        if (p == null || mc.getConnection() == null || mc.level == null) {
            if (phase != Phase.PAUSED) {
                beforePause = Phase.READ;
                phase = Phase.PAUSED;
                status = "Waiting to be back in SkyBlock";
            }
            return;
        }
        ticks++;
        // kicked to a lobby: back to SkyBlock
        if (NpcFinder.area(mc) == null) {
            if (lobbyAt == 0L) {
                lobbyAt = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - lobbyAt > 15_000L && ticks % 1200 == 0) {
                Log.log("quest", "not in SkyBlock: /skyblock");
                p.connection.sendCommand("skyblock");
            }
            if (phase != Phase.PAUSED) {
                stopWork(mc);
                phase = Phase.PAUSED;
                status = "Not in SkyBlock";
            }
            return;
        }
        lobbyAt = 0L;
        if (System.currentTimeMillis() < deadUntil) {
            if (p.isDeadOrDying()) {
                p.respawn();
            }
            return;
        }
        if (phase == Phase.PAUSED) {
            phase = Phase.READ;
        }
        if (phase == Phase.FOLLOW) {
            follow(mc, p);
        } else if (phase == Phase.USE) {
            use(mc, p);
        } else if (phase == Phase.INTERACT) {
            interact(mc, p);
        } else if (phase == Phase.ROAM) {
            roam(mc, p);
        }
        if (ticks % 20 != 0) {
            return;
        }
        String o = joined(mc);
        if (o != null && !base(o).equals(base(objective)) && phase != Phase.READ) {
            Log.log("quest", "objective changed: %s -> %s", objective, o);
            done++;
            stopWork(mc);
            phase = Phase.READ;
            save();
        }
        trackProgress(mc, o);
        switch (phase) {
            case READ -> read(mc, p, o);
            case TRAVEL -> travel(mc, p);
            case TALK -> {
                if (!NpcQuest.running()) {
                    // stopped before getting there: walk on, a few times, before calling it a try
                    if (talkNpc != null && p.position().distanceTo(new Vec3(talkNpc.x(), talkNpc.y(), talkNpc.z())) > 6.0 && talkTries++ < 3) {
                        Log.log("quest", "talk stopped short of %s, again", talkNpc.name());
                        NpcQuest.startOnce(mc, talkNpc.name());
                        break;
                    }
                    phase = Phase.READ;
                }
            }
            case JOB -> {
                // a hand-in: stop gathering once there's enough, then go and hand it in
                Matcher gv = GIVE.matcher(objective);
                if (gv.find()) {
                    int need = Math.max(giveTarget, gv.group(1) == null ? 1 : Integer.parseInt(gv.group(1).replace(",", "")));
                    int have = count(p, giveItem);
                    status = job + ": " + have + "/" + need + " " + giveItem;
                    if (have >= need) {
                        say(mc, ChatFormatting.AQUA, "got " + have + " " + giveItem + ", handing it in.");
                        stopWork(mc);
                        phase = Phase.READ;
                        objective = "";
                        giveTried = "";
                        break;
                    }
                }
                // nothing mined for 20 s: the spot's empty / unreachable, move somewhere else
                if (job == Job.MINE || job == Job.CHOP || job == Job.COLLECT) {
                    int sum = invTotal(p);
                    long now = System.currentTimeMillis();
                    if (sum != invSum) {
                        invSum = sum;
                        invAt = now;
                    } else if (now - invAt > 20_000L) {
                        startRoam(mc, p);
                        break;
                    }
                }
                if (job != null && !jobRunning()) {
                    if (restarts++ < 2) {
                        say(mc, ChatFormatting.YELLOW, "the " + job + " macro stopped, starting it again.");
                        startJob(mc, p);
                    } else {
                        stop(mc, "the " + job + " macro keeps stopping (\"" + objective + "\").");
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Stall check: the counter in the objective hasn't moved for 4 minutes. */
    private static void trackProgress(Minecraft mc, String o) {
        String c = "";
        if (o != null) {
            Matcher m = COUNT.matcher(o);
            if (m.find()) {
                c = m.group();
            }
        }
        long now = System.currentTimeMillis();
        if (!c.equals(progress) || phase == Phase.READ || phase == Phase.TALK) {
            progress = c;
            progressAt = now;
            return;
        }
        if (phase == Phase.JOB && REACH.matcher(objective == null ? "" : objective).find()) {
            progressAt = now; // a collection has no counter on the sidebar: it ends on the level-up message
        }
        if (now - progressAt > 240_000L && (phase == Phase.JOB || phase == Phase.TRAVEL)) {
            progressAt = now;
            if (restarts < 1) {
                restarts++;
                say(mc, ChatFormatting.YELLOW, "no progress for 4 minutes, trying that step again.");
                stopWork(mc);
                phase = Phase.READ;
            } else {
                say(mc, ChatFormatting.YELLOW, "stuck on \"" + objective + "\", skipping it.");
                skipped.add(base(objective));
                stopWork(mc);
                phase = Phase.READ;
            }
        }
    }

    private static void travel(Minecraft mc, LocalPlayer p) {
        if (spot != null) {
            String z = NpcQuest.zoneLine(mc).toLowerCase(Locale.ROOT);
            boolean inZone = spot.zone() != null && !spot.zone().isBlank() && z.contains(spot.zone().toLowerCase(Locale.ROOT).replaceFirst("^the ", ""));
            if (inZone && job == null && NpcFinder.running()) {
                NpcFinder.stop(mc, null); // a "go to" is done once you're in the zone
            }
        }
        if (NpcFinder.running()) {
            return;
        }
        if (spot != null && p.position().distanceTo(new Vec3(spot.x(), spot.y(), spot.z())) > 60.0
            && !NpcQuest.zoneLine(mc).toLowerCase(Locale.ROOT).contains(String.valueOf(spot.zone()).toLowerCase(Locale.ROOT))) {
            stop(mc, "couldn't get to " + spot.zone() + " (" + spot.island() + "). Is that island unlocked? See /warp.");
            return;
        }
        if (job == null) {
            phase = Phase.READ; // plain go to: there
            return;
        }
        startJob(mc, p);
    }

    // ------------------------------------------------------------------ reading

    /** The objective lines joined into one (a wrapped line is continued, a second objective is left for later). */
    static String joined(Minecraft mc) {
        List<String> l = NpcQuest.objectives(mc);
        if (l.isEmpty()) {
            return null;
        }
        String o = l.get(0);
        // the next line continues it (starts lower case or with a number/"("), not a new objective
        for (int i = 1; i < l.size(); i++) {
            String n = l.get(i);
            if (!n.isEmpty() && (Character.isLowerCase(n.charAt(0)) || n.charAt(0) == '(' || Character.isDigit(n.charAt(0)))) {
                o = o + " " + n;
            } else {
                break;
            }
        }
        return o.replaceAll("\\s+", " ").trim();
    }

    /** The objective without its counter, so "Kill 3/10" → "Kill 4/10" is the same objective. */
    static String base(String o) {
        return o == null ? "" : COUNT.matcher(o).replaceAll("").replaceAll("[()\\[\\]]", "").trim().toLowerCase(Locale.ROOT);
    }

    /** An item the current objective is after (auto sell leaves it alone). */
    static boolean wantedItem(String low) {
        String b = base(objective);
        if (b.isEmpty() || low.isBlank()) {
            return false;
        }
        Matcher g = GIVE.matcher(objective);
        if (g.find()) {
            return low.contains(g.group(2).toLowerCase(Locale.ROOT)) || g.group(2).toLowerCase(Locale.ROOT).contains(low);
        }
        return b.contains(low);
    }

    private static void read(Minecraft mc, LocalPlayer p, String o) {
        if (o == null) {
            status = "No objective on your sidebar";
            if (ticks > 20 * 60) {
                stop(mc, "no objective on your sidebar (all quests done?). " + done + " objectives done.");
            }
            return;
        }
        if (NpcWiki.places().isEmpty()) {
            status = "Loading the NPC list";
            return;
        }
        String b = base(o);
        if (skipped.contains(b) || QuestData.get().skip.stream().anyMatch(s -> !s.isBlank() && b.startsWith(s.toLowerCase(Locale.ROOT)))) {
            status = "Skipping: " + o;
            return;
        }
        if (!b.equals(base(objective))) {
            restarts = 0;
            warnedTool = false;
        }
        objective = o;
        ticks = 0;
        Log.log("quest", "objective: %s", o);
        Plan plan = plan(mc, p, o);
        if (plan == null) {
            say(mc, ChatFormatting.YELLOW, "don't know how to do \"" + o + "\" yet: do it yourself, or /h quest skip. (Add it under \"steps\" in quests.json.)");
            status = "Waiting: " + o;
            skipped.add(b); // read it again only when it changes
            return;
        }
        say(mc, ChatFormatting.AQUA, plan.what() + ".");
        Log.log("quest", "plan: %s", plan.what());
        plan.run().run();
        save();
    }

    /** What to do for an objective, or null. */
    private static Plan plan(Minecraft mc, LocalPlayer p, String o) {
        String low = o.toLowerCase(Locale.ROOT);
        // a hand-written step for this quest wins
        for (Map.Entry<String, String> e : QuestData.get().steps.entrySet()) {
            if (low.startsWith(e.getKey().toLowerCase(Locale.ROOT))) {
                String[] a = e.getValue().split("\\s+", 2);
                String arg = a.length > 1 ? a[1] : "";
                switch (a[0].toLowerCase(Locale.ROOT)) {
                    case "skip": { String sk = base(o); return new Plan("skipping (quests.json)", () -> skipped.add(sk)); }
                    case "talk": low = "talk to " + arg; o = low; break;
                    case "goto": low = "go to " + arg; o = low; break;
                    case "collect": low = "collect " + arg; o = low; break;
                    case "fight": low = "kill " + arg; o = low; break;
                    case "mine": low = "mine " + arg; o = low; break;
                    case "chop": low = "chop " + arg; o = low; break;
                    default: break;
                }
                break;
            }
        }
        final String obj = o;

        // bring / give X to NPC
        Matcher g = GIVE.matcher(obj);
        if (g.find()) {
            int need = g.group(1) == null ? 1 : Integer.parseInt(g.group(1).replace(",", ""));
            String item = g.group(2).replaceAll("\\s*\\(.*$", "").trim();
            if (item.toLowerCase(Locale.ROOT).matches("(the |some |your |all |)(items?|stuff|things|materials|resources|it|them)")) {
                // which items: another objective line ("x16 Cobblestone"), else the last give objective's item
                String named = null;
                for (String l : NpcQuest.objectives(mc)) {
                    Matcher n = NUM.matcher(l.trim());
                    if (n.matches() && !l.equals(obj)) {
                        need = Integer.parseInt(n.group(1));
                        named = n.group(2).replaceAll("\\s*\\(.*$", "").trim();
                        break;
                    }
                }
                if (named == null && lastGiveItem != null) {
                    named = lastGiveItem;
                    need = Math.max(need, lastGiveNeed);
                }
                if (named != null) {
                    item = named;
                }
            } else {
                lastGiveItem = item;
                lastGiveNeed = need;
            }
            NpcWiki.Place npc = g.group(3) == null ? null : NpcQuest.npcIn(mc, g.group(3));
            int have = count(p, item);
            boolean tried = base(obj).equals(giveTried);
            if (have >= need || !tried) {
                // go hand it in first: the NPC takes it (the menu's give button gets clicked); still the same
                // objective afterwards → not enough, gather more
                giveTried = base(obj);
                giveTarget = need > 1 ? need : have + 16;
                giveItem = item;
                if (npc != null) {
                    return new Plan("have " + have + " " + item + ": taking it to " + npc.name(), () -> talk(mc, npc));
                }
                if (!Float.isNaN(NpcQuest.objectiveArrow(mc))) {
                    return new Plan("have " + have + " " + item + ": following the arrow to hand it in", QuestRunner::startFollow);
                }
                NpcWiki.Place any = NpcQuest.npcIn(mc, obj);
                if (any != null) {
                    return new Plan("have " + have + " " + item + ": taking it to " + any.name(), () -> talk(mc, any));
                }
            }
            if (tried && need <= 1) {
                giveTarget = Math.max(giveTarget, have + 16);
                need = giveTarget;
            }
            giveItem = item;
            if (item.toLowerCase(Locale.ROOT).matches("(the |some |your |all |)(items?|stuff|things|materials|resources|it|them)")) {
                String sk = base(obj);
                return new Plan("couldn't tell which items " + (npc != null ? npc.name() : "they") + " wants: get them yourself, it carries on after",
                    () -> skipped.add(sk));
            }
            Plan c = collectPlan(mc, item.toLowerCase(Locale.ROOT), "getting " + item + " (" + have + "/" + need + ")");
            if (c != null) {
                return c;
            }
            return buyPlan(mc, item, need - have);
        }

        // reach X collection N: gather X until the "COLLECTION LEVEL UP" message
        Matcher rc = REACH.matcher(obj);
        if (rc.find()) {
            String item = rc.group(1).trim();
            Plan c = collectPlan(mc, item.toLowerCase(Locale.ROOT), item + " collection " + rc.group(2));
            if (c != null) {
                return c;
            }
        }

        // use / equip an item
        Matcher u = USE.matcher(obj);
        Matcher in = INTERACT.matcher(obj);
        if (in.find()) {
            String what = in.group(1);
            return new Plan("using a " + what, () -> {
                useBlock = null;
                useItem = what;
                useTries = 0;
                phase = Phase.INTERACT;
                status = "Using a " + what;
            });
        }
        if (u.find()) {
            String item = u.group(1).replaceAll("(?i)\\s+(on|at|in|to)\\s+.*$", "").trim();
            if (InventoryHelper.find(p, item) >= 0) {
                return new Plan("using your " + item, () -> {
                    useItem = item;
                    useTries = 0;
                    phase = Phase.USE;
                    status = "Using " + item;
                });
            }
        }

        // go to a place
        Matcher m = GO.matcher(obj);
        if (m.find()) {
            String place = (m.group(1) != null ? m.group(1) : m.group(2)).trim();
            NpcWiki.Place npc = NpcQuest.npcIn(mc, place);
            if (npc != null && place.toLowerCase(Locale.ROOT).contains(npc.name().toLowerCase(Locale.ROOT))) {
                return new Plan("going to talk to " + npc.name(), () -> talk(mc, npc));
            }
            NpcWiki.Place s = where(place);
            if (s != null) {
                return new Plan("going to " + s.zone(), () -> go(mc, s, null, place));
            }
        }

        // jobs
        if (low.startsWith("kill") || low.startsWith("slay") || low.startsWith("defeat") || low.startsWith("fight")) {
            return jobPlan(mc, Job.FIGHT, low, "killing " + strip(low));
        }
        if (low.startsWith("catch") && !low.contains("fish")) {
            return jobPlan(mc, Job.CATCH, low, "catching " + strip(low));
        }
        if (low.startsWith("fish") || low.contains("catch") && low.contains("fish") || low.contains("sea creature")) {
            return jobPlan(mc, Job.FISH, low, "fishing");
        }
        if (low.startsWith("hunt") || low.contains("shard")) {
            return jobPlan(mc, Job.HUNT, low, "hunting");
        }
        if (low.matches("^(mine|chop|cut|harvest|farm|collect|gather|break|pick|get|obtain|find)\\b.*")) {
            Plan c = collectPlan(mc, low, strip(low));
            if (c != null) {
                return c;
            }
        }
        if (low.startsWith("craft")) {
            return new Plan("crafting isn't automatic yet: craft " + strip(low) + " yourself (/craft), it carries on after",
                () -> { phase = Phase.READ; skipped.add(base(obj)); });
        }
        if (low.startsWith("buy") || low.startsWith("purchase")) {
            Matcher n = NUM.matcher(strip(low));
            return buyPlan(mc, n.matches() ? n.group(2) : strip(low), n.matches() ? Integer.parseInt(n.group(1)) : 1);
        }

        boolean arrow = !Float.isNaN(NpcQuest.objectiveArrow(mc));
        // claim / grab / pick up X: the sidebar arrow shows the way; the menu there gets clicked (QuestMenus)
        if (arrow && low.matches("^(claim|grab|pick up|take|get|find|search|locate|open|loot|retrieve|look for)\\b.*")) {
            return new Plan("following the objective arrow", QuestRunner::startFollow);
        }
        // anything naming an NPC: talk to them
        NpcWiki.Place npc = NpcQuest.npcIn(mc, obj);
        if (npc != null) {
            return new Plan("talking to " + npc.name(), () -> talk(mc, npc));
        }
        if (arrow) {
            return new Plan("following the objective arrow", QuestRunner::startFollow);
        }
        return null;
    }

    private static String strip(String low) {
        return low.replaceFirst("^\\S+\\s+", "").replaceAll(COUNT.pattern(), "").replaceAll("[()]", "").trim();
    }

    private static int count(LocalPlayer p, String item) {
        int n = InventoryHelper.count(p, item);
        if (n == 0 && item.endsWith("s")) {
            n = InventoryHelper.count(p, item.substring(0, item.length() - 1));
        }
        return n;
    }

    private static Plan buyPlan(Minecraft mc, String item, int n) {
        long cap = QuestData.get().maxSpend;
        if (cap <= 0) {
            return new Plan("needs " + n + " " + item + " bought, and buying is off (maxSpend in quests.json): get them yourself",
                () -> skipped.add(base(objective)));
        }
        return new Plan("buy " + n + " " + item + " from the Bazaar (/bz " + item + ") yourself: automatic buying is next on the list",
            () -> skipped.add(base(objective)));
    }

    /** Collect X: miner / forager / fighter / farm-collector by what X is. */
    private static Plan collectPlan(Minecraft mc, String what, String why) {
        String w = what.toLowerCase(Locale.ROOT);
        boolean log = w.matches(".*\\b(log|logs|wood|oak|birch|spruce|acacia|jungle|chop)\\b.*");
        boolean ore = w.matches(".*\\b(coal|cobble\\w*|iron|gold|lapis|redstone|emerald|diamond|obsidian|mithril|gemstone|titanium|end stone|glowstone|quartz|ore|ores|stone|netherrack|glacite|ice)\\b.*");
        boolean drop = QuestTailor.mobFor(w) != null && QuestTailor.blocksFor(w).isEmpty();
        if (log) {
            return jobPlan(mc, Job.CHOP, w, "chopping for " + why);
        }
        if (ore) {
            return jobPlan(mc, Job.MINE, w, "mining for " + why);
        }
        if (drop) {
            return jobPlan(mc, Job.FIGHT, w, "killing for " + why);
        }
        if (!QuestTailor.blocksFor(w).isEmpty()) {
            return jobPlan(mc, Job.COLLECT, w, "collecting " + why);
        }
        return null;
    }

    private static Plan jobPlan(Minecraft mc, Job j, String what, String why) {
        NpcWiki.Place s = whereFor(what);
        return new Plan(why + (s != null ? " in " + s.zone() : " here"), () -> go(mc, s, j, what));
    }

    /** Go to the spot (if any and not there yet), then start the job. */
    private static void go(Minecraft mc, NpcWiki.Place s, Job j, String what) {
        job = j;
        jobFor = what;
        spot = s;
        LocalPlayer p = mc.player;
        boolean there = s == null || p.position().distanceTo(new Vec3(s.x(), s.y(), s.z())) < 40.0
            || s.zone() != null && NpcQuest.zoneLine(mc).toLowerCase(Locale.ROOT).contains(s.zone().toLowerCase(Locale.ROOT).replaceFirst("^the ", ""));
        if (!there) {
            NpcFinder.start(mc, s);
            phase = Phase.TRAVEL;
            status = "Going to " + s.zone();
            return;
        }
        if (j == null) {
            phase = Phase.READ;
            return;
        }
        startJob(mc, p);
    }

    private static void talk(Minecraft mc, NpcWiki.Place npc) {
        if (talkNpc == null || !talkNpc.name().equals(npc.name())) {
            talkTries = 0;
        }
        talkNpc = npc;
        NpcQuest.startOnce(mc, npc.name());
        phase = Phase.TALK;
        status = "Talking to " + npc.name();
    }

    private static void startJob(Minecraft mc, LocalPlayer p) {
        if (job == null) {
            phase = Phase.READ;
            return;
        }
        if (!QuestTailor.holdTool(mc, job.name()) && !warnedTool && job != Job.CATCH && job != Job.HUNT) {
            warnedTool = true;
            say(mc, ChatFormatting.YELLOW, "no tool for " + job.name().toLowerCase(Locale.ROOT) + " in your hotbar, trying anyway.");
        }
        switch (job) {
            case FIGHT -> {
                QuestTailor.fight(jobFor);
                com.ryclient.combat.Fighter.start(mc);
            }
            case CATCH -> com.ryclient.hunting.Catcher.start(mc);
            case HUNT -> com.ryclient.hunting.Hunter.start(mc);
            case MINE -> {
                QuestTailor.mine(jobFor);
                com.ryclient.mining.Miner.start(mc);
            }
            case CHOP -> {
                QuestTailor.chop(jobFor);
                com.ryclient.foraging.Forager.start(mc);
            }
            case COLLECT -> {
                if (!QuestCollect.start(mc, QuestTailor.blocksFor(jobFor))) {
                    stop(mc, "don't know which blocks give \"" + jobFor + "\" (add it under \"blocks\" in quests.json).");
                    return;
                }
            }
            case FISH -> {
                if (com.ryclient.fish.AutoFishClient.controller() != null && !com.ryclient.fish.AutoFishClient.controller().isEnabled()) {
                    com.ryclient.fish.AutoFishClient.controller().toggle(mc);
                }
            }
        }
        phase = Phase.JOB;
        invSum = -1;
        invAt = System.currentTimeMillis();
        status = job + ": " + objective;
        Log.log("quest", "started %s for %s", job, jobFor);
    }

    private static long deadUntil;

    /** Running, and set to carry on after a death (Misc → Quests). */
    public static boolean respawns() {
        com.ryclient.core.MacroConfig c = com.ryclient.RyClient.config();
        return phase != null && c != null && c.misc != null && c.misc.questRespawn;
    }

    /** Died: drop what it was doing, respawn, and after a few seconds read the objective again (walks back). */
    public static void died(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now < deadUntil) {
            return;
        }
        deadUntil = now + 5000L;
        Log.log("quest", "died, going back");
        say(mc, ChatFormatting.YELLOW, "died, going back to it.");
        stopWork(mc);
        objective = "";
        phase = Phase.PAUSED;
        status = "Died, respawning";
        if (mc.player != null && mc.player.isDeadOrDying()) {
            mc.player.respawn();
        }
    }

    /** "COLLECTION LEVEL UP Coal I➜II": a collection objective for it is done, stop gathering and read the next one. */
    public static void onChat(String raw) {
        if (phase == null) {
            return;
        }
        Matcher m = LEVEL_UP.matcher(raw.replaceAll("\u00a7.", "").replace("->", "\u279c"));
        if (!m.find()) {
            return;
        }
        String item = m.group(1).trim().toLowerCase(Locale.ROOT);
        Matcher rc = REACH.matcher(objective == null ? "" : objective);
        if (!rc.find() || !rc.group(1).toLowerCase(Locale.ROOT).contains(item) && !item.contains(rc.group(1).toLowerCase(Locale.ROOT))) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Log.log("quest", "collection up: %s %s", item, m.group(2));
        say(mc, ChatFormatting.AQUA, item + " collection " + m.group(2) + " reached.");
        stopWork(mc);
        objective = "";
        phase = Phase.READ;
    }

    // ------------------------------------------------------------------ move when nothing gets mined

    private static int invTotal(LocalPlayer p) {
        int n = 0;
        for (int i = 0; i < 36; i++) {
            n += p.getInventory().getItem(i).getCount();
        }
        return n;
    }

    private static void startRoam(Minecraft mc, LocalPlayer p) {
        Job j = job;
        String f = jobFor;
        stopJob(mc);
        job = j;
        jobFor = f;
        double a = Math.random() * Math.PI * 2;
        double d = 15 + Math.random() * 20;
        roamTo = p.position().add(Math.cos(a) * d, 0, Math.sin(a) * d);
        roamTicks = 0;
        phase = Phase.ROAM;
        status = "Nothing to " + j.name().toLowerCase(Locale.ROOT) + " here, moving";
        say(mc, ChatFormatting.YELLOW, "nothing getting mined here, moving to another spot.");
        Log.log("quest", "roam to %s", roamTo);
    }

    private static void roam(Minecraft mc, LocalPlayer p) {
        roamTicks++;
        Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, roamTo, 2.0, null);
        if (s == Walker.Status.FAILED && roamTicks < 200) {
            // unreachable: try another direction
            double a = Math.random() * Math.PI * 2;
            double d = 10 + Math.random() * 20;
            roamTo = p.position().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Walker.stop();
            return;
        }
        if (s == Walker.Status.ARRIVED || p.position().distanceTo(roamTo) < 3.0 || roamTicks > 20 * 25) {
            Walker.stop();
            startJob(mc, p);
        }
    }

    // ------------------------------------------------------------------ follow the sidebar arrow

    private static Vec3 followTo;
    private static float lastArrow = Float.NaN;
    private static int flips;
    private static int followTicks;

    private static void startFollow() {
        phase = Phase.FOLLOW;
        followTo = null;
        lastArrow = Float.NaN;
        flips = 0;
        followTicks = 0;
        useTries = 0;
        status = "Following the arrow";
    }

    /**
     * Walk the way the arrow points (6 blocks ahead in that direction, re-aimed twice a second). There when the arrow
     * goes away, or it flips round twice (walked past it): then right click what's there.
     */
    private static void follow(Minecraft mc, LocalPlayer p) {
        followTicks++;
        if (followTicks > 20 * 120) {
            stop(mc, "followed the arrow for 2 minutes without getting there.");
            return;
        }
        if (followTicks % 10 != 0) {
            return;
        }
        float a = NpcQuest.objectiveArrow(mc);
        if (!Float.isNaN(a) && !Float.isNaN(lastArrow) && Math.abs(Rotator.wrap(a - lastArrow)) >= 135F) {
            flips++;
        }
        if (!Float.isNaN(a)) {
            lastArrow = a;
        }
        if (Float.isNaN(a) || flips >= 2) {
            Walker.stop();
            arrived(mc, p);
            return;
        }
        float yaw = p.getYRot() + a;
        double r = Math.toRadians(yaw);
        Vec3 goal = p.position().add(-Math.sin(r) * 6.0, 0.0, Math.cos(r) * 6.0);
        if (followTo == null || followTo.distanceTo(goal) > 2.5) {
            followTo = goal;
            Walker.stop();
        }
        // face the way it goes, so the next arrow reading is relative to the walk
        Rotator.lookAt(yaw, 5.0F);
        Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, followTo, 1.5, null);
        status = "Following the arrow (" + Math.round(a) + "\u00b0)";
        if (s == Walker.Status.FAILED) {
            followTo = null;
        }
    }

    /** At the arrow's spot: right click the closest NPC / armour stand, else the closest chest-like block. */
    private static void arrived(Minecraft mc, LocalPlayer p) {
        net.minecraft.world.entity.Entity best = null;
        double bd = 5.0;
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e == p || !(e instanceof net.minecraft.world.entity.LivingEntity) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                continue;
            }
            if (e instanceof net.minecraft.world.entity.player.Player pl && pl.getUUID().version() != 2) {
                continue; // a real player
            }
            double d = e.distanceTo(p);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        if (best != null && useTries < 3) {
            useTries++;
            Vec3 aim = best.getBoundingBox().getCenter();
            float[] an = Rotator.anglesTo(p.getEyePosition(), aim);
            Rotator.lookAt(an[0], an[1]);
            com.ryclient.core.Failsafes.expectMenu(4000L);
            mc.gameMode.interact(p, best, new net.minecraft.world.phys.EntityHitResult(best, aim), InteractionHand.MAIN_HAND);
            Log.log("quest", "arrow: clicked %s", best.getName().getString());
            return;
        }
        for (String k : new String[]{"chest", "barrel", "shulker_box", "ender_chest"}) {
            BlockPos b = nearestBlock(mc, p, k);
            if (b != null && b.distSqr(p.blockPosition()) < 36) {
                useItem = k;
                useBlock = b;
                useTries = 0;
                phase = Phase.INTERACT;
                status = "Opening the " + k.replace('_', ' ');
                return;
            }
        }
        phase = Phase.READ;
        skipped.add(base(objective)); // nothing to click: read again only once it changes
    }

    // ------------------------------------------------------------------ use an item / a block

    /** Pick the item into the hand (hotbar or swap it in) and right click it, a few times. */
    private static void use(Minecraft mc, LocalPlayer p) {
        if (ticks % 10 != 0) {
            return;
        }
        int slot = InventoryHelper.find(p, useItem);
        if (slot < 0) {
            phase = Phase.READ;
            return;
        }
        if (slot >= 9) {
            InventoryHelper.swapToHotbar(mc, slot, 8);
            return;
        }
        if (p.getInventory().getSelectedSlot() != slot) {
            com.ryclient.fish.player.PlayerActions.selectSlot(p, slot);
            return;
        }
        ItemStack st = p.getMainHandItem();
        boolean wearable = st.getItem().components().has(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        com.ryclient.core.Failsafes.expectMenu(3000L);
        mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        if (++useTries >= (wearable ? 1 : 3)) {
            useItem = null;
            phase = Phase.READ;
        }
    }

    /** Find the nearest block of that kind, walk up to it and right click it. */
    private static void interact(Minecraft mc, LocalPlayer p) {
        if (useBlock == null) {
            useBlock = nearestBlock(mc, p, useItem);
            if (useBlock == null) {
                stop(mc, "no " + useItem + " anywhere near.");
                return;
            }
        }
        Vec3 c = Vec3.atCenterOf(useBlock);
        if (p.getEyePosition().distanceTo(c) > p.blockInteractionRange() - 0.5) {
            Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, c, 2.0, null);
            if (s == Walker.Status.FAILED) {
                stop(mc, "couldn't get to the " + useItem + ".");
            }
            return;
        }
        Walker.halt();
        float[] a = Rotator.anglesTo(p.getEyePosition(), c);
        Rotator.lookAt(a[0], a[1]);
        if (ticks % 15 == 0 && mc.hitResult instanceof BlockHitResult h && h.getBlockPos().equals(useBlock)) {
            com.ryclient.core.Failsafes.expectMenu(4000L);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, h);
            if (++useTries >= 2) {
                useBlock = null;
                useItem = null;
                phase = Phase.READ;
            }
        }
    }

    private static BlockPos nearestBlock(Minecraft mc, LocalPlayer p, String kind) {
        String k = kind.toLowerCase(Locale.ROOT).replace("workbench", "crafting table").replace(' ', '_');
        BlockPos c = p.blockPosition();
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -24; x <= 24; x++) {
            for (int y = -6; y <= 6; y++) {
                for (int z = -24; z <= 24; z++) {
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(m).getBlock()).getPath();
                    if (id.contains(k) && m.distSqr(c) < bd) {
                        bd = m.distSqr(c);
                        best = m.immutable();
                    }
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ where

    /** Where the thing named in an objective is: quests.json spots first, else none. */
    static NpcWiki.Place whereFor(String what) {
        Map.Entry<String, QuestData.Spot> e = QuestData.match(QuestData.get().spots, what);
        if (e == null) {
            return null;
        }
        return spotPlace(e.getValue());
    }

    /** A place named outright ("go to the Coal Mine"): a quests.json spot, a wiki zone or an island. */
    static NpcWiki.Place where(String name) {
        Map.Entry<String, QuestData.Spot> e = QuestData.match(QuestData.get().spots, name);
        if (e != null && name.toLowerCase(Locale.ROOT).contains(e.getKey().toLowerCase(Locale.ROOT)) && e.getValue().x != null) {
            return spotPlace(e.getValue());
        }
        return zone(name);
    }

    private static NpcWiki.Place spotPlace(QuestData.Spot s) {
        if (s.x != null && s.y != null && s.z != null) {
            return new NpcWiki.Place(s.zone == null ? "spot" : s.zone, s.zone == null ? "spot" : s.zone, s.island == null ? "Hub" : s.island, s.x, s.y, s.z, "", "");
        }
        return s.zone == null ? null : zone(s.zone);
    }

    /** A zone's spot: the middle of the wiki NPCs listed in it (null: no NPC there, so unknown). */
    static NpcWiki.Place zone(String name) {
        String want = name.toLowerCase(Locale.ROOT).replaceAll("^the ", "").trim();
        java.util.ArrayList<NpcWiki.Place> in = new java.util.ArrayList<>();
        for (NpcWiki.Place pl : NpcWiki.places()) {
            String z = pl.zone() == null ? "" : pl.zone().toLowerCase(Locale.ROOT).replaceAll("^the ", "");
            if (!z.isEmpty() && (z.equals(want) || want.startsWith(z) || z.startsWith(want))) {
                in.add(pl);
            }
        }
        if (in.isEmpty()) {
            for (NpcWiki.Place pl : NpcWiki.places()) {
                if (pl.island() != null && pl.island().toLowerCase(Locale.ROOT).replaceAll("^the ", "").equals(want)) {
                    in.add(pl);
                }
            }
        }
        if (in.isEmpty()) {
            return null;
        }
        double x = 0, y = 0, z = 0;
        for (NpcWiki.Place pl : in) {
            x += pl.x();
            y += pl.y();
            z += pl.z();
        }
        NpcWiki.Place f = in.get(0);
        return new NpcWiki.Place(f.zone(), f.zone(), f.island(), x / in.size(), y / in.size(), z / in.size(), "", "");
    }

    // ------------------------------------------------------------------ saved state

    private record State(boolean running, String objective, int done) {
    }

    private static Path stateFile() {
        return QuestData.file().resolveSibling("quest_state.json");
    }

    private static void save() {
        try {
            Files.createDirectories(stateFile().getParent());
            Files.writeString(stateFile(), new Gson().toJson(new State(phase != null, objective, done)), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** On joining: it was running when the game closed → ask once (it never starts by itself). */
    private static boolean offered;

    public static void offerResume(Minecraft mc) {
        if (offered || mc.player == null || phase != null || NpcFinder.area(mc) == null) {
            return;
        }
        offered = true;
        try {
            if (Files.exists(stateFile())) {
                State s = new Gson().fromJson(Files.readString(stateFile(), StandardCharsets.UTF_8), State.class);
                if (s != null && s.running()) {
                    say(mc, ChatFormatting.AQUA, "it was running when the game closed (\"" + s.objective() + "\"). /h quest run to carry on.");
                }
            }
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ HUD

    public static void draw(GuiGraphicsExtractor g, Minecraft mc) {
        if (phase == null) {
            return;
        }
        String sub = job == Job.COLLECT ? QuestCollect.status : status;
        long mins = (System.currentTimeMillis() - startedAt) / 60000L;
        String l1 = "Quest: " + (objective.isEmpty() ? "reading" : objective);
        String l2 = sub + "   " + done + " done, " + mins + " min" + (progress.isEmpty() ? "" : "   " + progress);
        int w = Math.min(g.guiWidth() - 12, Math.max(mc.font.width(l1), mc.font.width(l2)) + 14);
        int x = g.guiWidth() - w - 6;
        int y = 6;
        g.fill(x, y, x + w, y + 26, 0xC016161C);
        g.fill(x, y, x + 2, y + 26, 0xFF6FA8FF);
        g.text(mc.font, mc.font.plainSubstrByWidth(l1, w - 10), x + 7, y + 4, 0xFFFFFFFF, false);
        g.text(mc.font, mc.font.plainSubstrByWidth(l2, w - 10), x + 7, y + 15, 0xFFAAB0C0, false);
    }
}
