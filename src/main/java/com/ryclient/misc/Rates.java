package com.ryclient.misc;

import com.ryclient.RyClient;
import com.ryclient.core.inventory.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import net.minecraft.client.Minecraft;

/**
 * Profit / rates tracker (Visuals page): coins per hour from your purse, and per macro what it got and how fast,
 * counting only the time that macro was actually running (trees/h, crops/h, blocks/h, shards/h, pests, tokens/h).
 * Shown on the HUD while the toggle is on; hidden by OPSEC mode. /h rates reset starts a new session.
 */
public final class Rates {
    private Rates() {
    }

    /** One macro: counts what it did while it ran. */
    static final class Track {
        final String name;
        final String unit;
        final BooleanSupplier running;
        final LongSupplier count;
        net.minecraft.world.item.Item item;
        private net.minecraft.world.item.ItemStack icon;

        /** Made on first draw: an ItemStack can't be built at class load, before the game's registries are ready. */
        net.minecraft.world.item.ItemStack icon() {
            if (icon == null) {
                icon = new net.minecraft.world.item.ItemStack(item);
            }
            return icon;
        }
        long lastOn;
        long activeMs;
        long lastTick;
        long got;
        long lastCount = -1;

        Track(String name, String unit, BooleanSupplier running, LongSupplier count) {
            this.name = name;
            this.unit = unit;
            this.running = running;
            this.count = count;
        }

        void tick(long now) {
            long c = count.getAsLong();
            boolean on = running.getAsBoolean();
            if (on) {
                lastOn = now;
                if (lastTick > 0) {
                    activeMs += Math.min(1000, now - lastTick);
                }
                lastTick = now;
                // counters reset when a macro restarts: only add what went up
                if (lastCount >= 0 && c > lastCount) {
                    got += c - lastCount;
                }
            } else {
                lastTick = 0;
            }
            lastCount = c;
        }

        String line() {
            if (activeMs < 5000 && got == 0) {
                return null;
            }
            double perHour = activeMs <= 0 ? 0 : got * 3_600_000.0 / activeMs;
            return name + ": " + fmt(got) + " " + unit + " (" + fmt((long) perHour) + "/h, " + clock(activeMs) + ")";
        }
    }

    private static final List<Track> TRACKS = new ArrayList<>();
    private static long purseStart = -1;
    private static long purseAt;
    private static long purseNow;
    private static long sessionStart;

    static {
        add("Farming", "crops", com.ryclient.farming.Farmer::farming, com.ryclient.farming.Farmer::crops, net.minecraft.world.item.Items.WHEAT);
        add("Pest destroyer", "pests", com.ryclient.farming.PestDestroyer::running, com.ryclient.farming.PestDestroyer::killed, net.minecraft.world.item.Items.SILVERFISH_SPAWN_EGG);
        add("Foraging", "logs", com.ryclient.foraging.Forager::running, com.ryclient.foraging.Forager::logsCut, net.minecraft.world.item.Items.SPRUCE_LOG);
        TREES = new Track("Trees", "trees", com.ryclient.foraging.Forager::running, com.ryclient.foraging.Forager::treesDone);
        add("Mining", "blocks", com.ryclient.mining.Miner::running, com.ryclient.mining.Miner::mined, net.minecraft.world.item.Items.PRISMARINE);
        add("Hunting", "shards", com.ryclient.hunting.Hunter::running, com.ryclient.hunting.Hunter::shards, net.minecraft.world.item.Items.PRISMARINE_SHARD);
        add("Carnival", "tokens", () -> Carnival.tokens() > 0, Carnival::tokens, net.minecraft.world.item.Items.BOW);
    }

    /** Trees chopped (shown under Foraging, not a card of its own). */
    private static final Track TREES;

    private static void add(String name, String unit, BooleanSupplier on, LongSupplier count, net.minecraft.world.item.Item icon) {
        Track t = new Track(name, unit, on, count);
        t.item = icon;
        TRACKS.add(t);
    }

    /** The macro the card is about: the one running now, else the last one that ran. */
    private static Track current() {
        Track best = null;
        for (Track t : TRACKS) {
            if ((t.got > 0 || t.activeMs > 0) && (best == null || t.lastOn > best.lastOn)) {
                best = t;
            }
        }
        return best;
    }

    /**
     * The tracker card, top left: the macro's item in a circle, its name and whether it's running, then coins made,
     * time it ran, coins/h, what it collected and how fast.
     */
    public static void card(net.minecraft.client.gui.GuiGraphicsExtractor g, Minecraft mc) {
        if (!shown() || mc.player == null || mc.gui.screen() != null) {
            return;
        }
        Track t = current();
        boolean coins = purseStart >= 0 && sessionStart > 0;
        if (t == null && !coins) {
            return;
        }
        net.minecraft.client.gui.Font f = mc.font;
        int accent = com.ryclient.gui.Theme.accent();
        int x = 6;
        int y = 30;
        int w = 132;
        List<String[]> rows = new ArrayList<>();
        long ms = t != null ? t.activeMs : System.currentTimeMillis() - sessionStart;
        long profit = coins ? purseNow - purseStart : 0;
        if (t != null) {
            rows.add(new String[]{"Time", clockS(ms)});
        }
        if (coins) {
            long cms = System.currentTimeMillis() - sessionStart;
            rows.add(new String[]{"Profit / h", cms > 60_000 ? fmt((long) (profit * 3_600_000.0 / cms)) : "..."});
        }
        if (t != null) {
            rows.add(new String[]{cap(t.unit), fmt(t.got)});
            rows.add(new String[]{cap(t.unit) + " / h", t.activeMs > 0 ? fmt((long) (t.got * 3_600_000.0 / t.activeMs)) : "0"});
            if (t.name.equals("Foraging") && TREES.got > 0) {
                rows.add(new String[]{"Trees", fmt(TREES.got) + "  (" + fmt((long) (TREES.got * 3_600_000.0 / Math.max(1, TREES.activeMs))) + "/h)"});
            }
        }
        // plain, game-like card: item + name, gold profit with its rate, then "what · per hour" lines
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 1.0F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        if (coins && profit > lastProfit && lastProfit != Long.MIN_VALUE) {
            gainFlash = 1.0F;
        }
        lastProfit = coins ? profit : Long.MIN_VALUE;
        shownProfit += (profit - shownProfit) * Math.min(1.0, dt * 6.0);
        if (Math.abs(profit - shownProfit) < 1.0) {
            shownProfit = profit;
        }
        gainFlash = Math.max(0.0F, gainFlash - dt * 1.2F);

        // just what matters: profit and its rate (raw counts like logs cut were noise)
        List<String[]> lines = new ArrayList<>();
        long cms = System.currentTimeMillis() - sessionStart;
        String rate = coins && cms > 60_000 ? fmt((long) (profit * 3_600_000.0 / cms)) + "/h" : "";

        com.ryclient.gui.GuiFont.active = true;
        try {
            int pad = 5;
            boolean on = t != null && t.running.getAsBoolean();
            String name = t != null ? t.name : "Session";
            String clock = clockS(ms);
            boolean up = profit >= 0;
            String big = coins ? (up ? "+" : "") + fmt(Math.round(shownProfit)) : "no purse";
            int bigW = (int) Math.ceil(f.width(big) * 1.25F);
            w = Math.max(14 + f.width(name) + 10 + f.width(clock), 13 + bigW + (rate.isEmpty() ? 0 : 6 + f.width(rate)));
            for (String[] l : lines) {
                w = Math.max(w, f.width(l[0]) + 10 + f.width(l[1]) + (l[2].isEmpty() ? 0 : 6 + f.width(l[2])));
            }
            w += 2 * pad;
            int linesTop = y + 30;
            int h = lines.isEmpty() ? 28 : linesTop - y + (lines.size() - 1) * 10 + 8 + pad;

            com.ryclient.gui.GuiUtil.roundedRect(g, x, y, w, h, 3, com.ryclient.gui.Theme.frame() & 0x00FFFFFF | 0xE0000000);
            int lx = x + pad;

            // header: the module's own item, its name in the theme colour, the clock
            com.ryclient.gui.GuiUtil.item(g, t != null ? t.icon() : sessionIcon(), lx - 1, y + pad - 2, 11.0F);
            g.text(f, name, lx + 13, y + pad, on ? accent | 0xFF000000 : 0xFFB4B8C2, false);
            g.text(f, t == null || on ? clock : "paused", x + w - pad - f.width(t == null || on ? clock : "paused"), y + pad, 0xFF8C919C, false);

            // profit in SkyBlock gold, a short shine when coins come in
            int pc = !coins ? 0xFF8C919C : (up ? com.ryclient.gui.Ui.blend(0xFFFFB933, 0xFFFFF1C9, gainFlash) : 0xFFFF6E6E);
            com.ryclient.gui.GuiUtil.item(g, com.ryclient.gui.GuiUtil.COINS, lx - 1, y + 15, 10.0F);
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(lx + 12, y + 15);
            pose.scale(1.25F, 1.25F);
            g.text(f, big, 0, 0, pc, false);
            pose.popMatrix();
            if (!rate.isEmpty()) {
                g.text(f, rate, x + w - pad - f.width(rate), y + 17, 0xFF8C919C, false);
            }

            int ry = linesTop;
            for (String[] l : lines) {
                g.text(f, l[0], lx, ry, 0xFF8C919C, false);
                int rx = x + w - pad;
                if (!l[2].isEmpty()) {
                    rx -= f.width(l[2]);
                    g.text(f, l[2], rx, ry, 0xFF8C919C, false);
                    rx -= 6;
                }
                g.text(f, l[1], rx - f.width(l[1]), ry, 0xFFECEEF2, false);
                ry += 10;
            }
        } finally {
            com.ryclient.gui.GuiFont.active = false;
        }
    }

    private static long lastFrame;
    private static net.minecraft.world.item.ItemStack sessionIcon;

    private static net.minecraft.world.item.ItemStack sessionIcon() {
        if (sessionIcon == null) {
            sessionIcon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CLOCK);
        }
        return sessionIcon;
    }
    private static long lastProfit = Long.MIN_VALUE;
    private static double shownProfit;
    private static float gainFlash;

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String clockS(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%dh %02dm", s / 3600, s / 60 % 60) : String.format(Locale.ROOT, "%dm %02ds", s / 60, s % 60);
    }

    public static boolean shown() {
        var v = RyClient.config().visuals;
        return v.rateTracker && !v.opsec;
    }

    public static void reset() {
        for (Track t : allTracks()) {
            t.activeMs = 0;
            t.got = 0;
            t.lastTick = 0;
            t.lastCount = -1;
        }
        purseStart = -1;
        sessionStart = 0;
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Track t : allTracks()) {
            t.tick(now);
        }
        if (now - purseAt > 2000) {
            purseAt = now;
            long p = Purse.read(mc);
            if (p > 0) {
                if (purseStart < 0) {
                    purseStart = p;
                    sessionStart = now;
                }
                purseNow = p;
            }
        }
    }

    private static List<Track> allTracks() {
        List<Track> l = new ArrayList<>(TRACKS);
        l.add(TREES);
        return l;
    }

    /** Old one-line HUD text: the card replaced it. */
    public static List<String> lines() {
        List<String> out = new ArrayList<>();
        if (true) {
            return out;
        }
        if (purseStart >= 0 && sessionStart > 0) {
            long ms = System.currentTimeMillis() - sessionStart;
            long diff = purseNow - purseStart;
            out.add("Coins: " + (diff >= 0 ? "+" : "") + fmt(diff) + (ms > 60_000 ? " (" + fmt((long) (diff * 3_600_000.0 / ms)) + "/h)" : ""));
        }
        for (Track t : TRACKS) {
            String l = t.line();
            if (l != null) {
                out.add(l);
            }
        }
        return out;
    }

    static String fmt(long n) {
        long a = Math.abs(n);
        String s = a >= 1_000_000_000 ? String.format(Locale.ROOT, "%.2fB", a / 1e9)
            : a >= 1_000_000 ? String.format(Locale.ROOT, "%.2fM", a / 1e6)
            : a >= 10_000 ? String.format(Locale.ROOT, "%.1fk", a / 1e3) : String.valueOf(a);
        return n < 0 ? "-" + s : s;
    }

    static String clock(long ms) {
        long m = ms / 60_000;
        return m >= 60 ? m / 60 + "h " + m % 60 + "m" : m + "m";
    }
}
