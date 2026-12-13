package com.altarmacro.bazaar.flipper;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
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


import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Regular bazaar flipper (Bazaar module): buy orders at the top order +0.1 on items with a good spread, and once one
 * is filled, Order options -> Flip Order at the lowest sell offer -0.1 (never under what it cost plus tax). Filled sell
 * offers -> Claim All Coins. Keeps up to "orders at once" flips going until you stop it.
 */
public final class BazaarFlipper {
    private BazaarFlipper() {
    }

    /** Bazaar sell tax (1.25 %, less with the Bazaar Flipper account upgrade). */
    public static final double TAX = 0.0125;
    private static final Pattern SETUP = Pattern.compile("Buy Order Setup! ([\\d,]+)x (.+?) for ([\\d,.]+) coins");
    private static final Pattern BUY_FILLED = Pattern.compile("Buy Order for ([\\d,]+)x (.+?) was filled");
    private static final Pattern SELL_SETUP = Pattern.compile("Sell Offer Setup! ([\\d,]+)x (.+?) for ([\\d,.]+) coins");
    private static final Pattern SELL_FILLED = Pattern.compile("Sell Offer for ([\\d,]+)x (.+?) was filled");

    public enum State { PLACING, BUYING, FILLED, FLIPPING, SELLING }

    public static final class Flip {
        public final String id;
        public String name;
        public int amount;
        public double buyEach;
        public double sellEach;
        public State state = State.PLACING;
        public long since = System.currentTimeMillis();

        Flip(String id, String name, int amount, double buyEach) {
            this.id = id;
            this.name = name;
            this.amount = amount;
            this.buyEach = buyEach;
        }
    }

    public record Candidate(String id, String name, double buy, double sell, double profitEach, double margin, long volume, double weekly) {
    }

    private static boolean running;
    private static final List<Flip> flips = new ArrayList<>();
    private static final Map<String, Long> skip = new HashMap<>();
    private static SequenceRunner runner;
    private static Flip curFlip;
    private static String curAction = "";
    private static boolean claimCoins;
    private static long lastRefresh;
    private static long waitUntil;
    private static int fails;
    private static double profit;
    private static int done;
    private static String status = "";

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    public static List<Flip> flips() {
        return flips;
    }

    public static double profit() {
        return profit;
    }

    public static int done() {
        return done;
    }

    private static MacroConfig.BzFlip cfg() {
        MacroConfig c = AltarMacroClient.config();
        if (c.bzFlip == null) {
            c.bzFlip = new MacroConfig.BzFlip();
        }
        if (c.bzFlip.onlyItems == null) {
            c.bzFlip.onlyItems = new ArrayList<>();
        }
        return c.bzFlip;
    }

    private static void say(Minecraft mc, ChatFormatting c, String s) {
        AltarMacro.say(mc, c, "Bazaar flipper: " + s);
    }

    // ------------------------------------------------------------------ picking items

    private static boolean nameable(String id) {
        return !id.contains(":") && !id.startsWith("ESSENCE_") && !id.startsWith("SHARD_") && !id.startsWith("ENCHANTMENT_");
    }

    /** Every bazaar item that passes your filters, best money per week first. */
    public static List<Candidate> candidates() {
        MacroConfig.BzFlip c = cfg();
        List<Candidate> out = new ArrayList<>();
        List<String> only = c.onlyItems == null ? List.of() : c.onlyItems;
        for (BazaarCatalog.Product p : BazaarCatalog.products()) {
            if (!only.isEmpty() && !only.contains(p.id())) {
                continue;
            }
            if (only.isEmpty() && !nameable(p.id())) {
                continue;
            }
            BazaarCatalog.Stats s = BazaarCatalog.stats(p.id());
            if (s == null || s.instaSell() <= 0.0 || s.instaBuy() <= 0.0) {
                continue;
            }
            double buy = s.instaSell() + 0.1;      // top buy order +0.1
            double sell = s.instaBuy() - 0.1;      // lowest sell offer -0.1
            double each = sell * (1.0 - TAX) - buy;
            double margin = each / buy * 100.0;
            long vol = Math.min(s.soldWeek(), s.boughtWeek());
            if (each <= 0.0 || margin < c.minMargin || vol < c.minVolume) {
                continue;
            }
            if (c.maxPrice > 0 && buy > c.maxPrice) {
                continue;
            }
            if (buy * 1.0 > c.coinsPerOrder) {
                continue;
            }
            out.add(new Candidate(p.id(), p.name(), buy, sell, each, margin, vol, each * vol));
        }
        out.sort(Comparator.comparingDouble(Candidate::weekly).reversed());
        return out;
    }

    // ------------------------------------------------------------------ start / stop

    public static void toggle(Minecraft mc) {
        if (running) {
            stop(mc, "stopped. Your open orders stay on the bazaar.");
        } else {
            start(mc);
        }
    }

    public static void start(Minecraft mc) {
        MacroConfig c = AltarMacroClient.config();
        if (c != null && !c.moduleOn("CRAFT")) {
            say(mc, ChatFormatting.GRAY, "the Bazaar module is off (Hearth -> Modules).");
            return;
        }
        if (AltarMacroClient.anyRunning()) {
            say(mc, ChatFormatting.RED, "stop the craft / altar macro first.");
            return;
        }
        running = true;
        runner = null;
        curFlip = null;
        fails = 0;
        waitUntil = 0;
        lastRefresh = 0;
        status = "Loading bazaar prices";
        BazaarCatalog.refresh();
        say(mc, ChatFormatting.GREEN, "started: up to " + cfg().maxOrders + " flips, " + DragonCalc.coins(cfg().coinsPerOrder) + " per order.");
    }

    public static void stop(Minecraft mc, String msg) {
        if (!running) {
            return;
        }
        running = false;
        runner = null;
        curFlip = null;
        status = "";
        flips.removeIf(f -> f.state == State.PLACING);
        for (Flip f : flips) {
            if (f.state == State.FLIPPING) {
                f.state = State.FILLED;
            }
        }
        if (InventoryHelper.containerScreen(mc) != null && mc.player != null) {
            mc.player.closeContainer();
        }
        if (msg != null) {
            say(mc, ChatFormatting.GRAY, msg);
        }
    }

    /** Forget the flips it's tracking (after you dealt with them yourself). */
    public static void clear() {
        if (!running) {
            flips.clear();
        }
    }

    // ------------------------------------------------------------------ chat

    private static Flip byName(String name, int amount, State... states) {
        for (Flip f : flips) {
            if (!f.name.equalsIgnoreCase(name) || amount > 0 && f.amount != amount) {
                continue;
            }
            for (State s : states) {
                if (f.state == s) {
                    return f;
                }
            }
        }
        return null;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s.replace(",", ""));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static void onChat(Component msg) {
        if (flips.isEmpty() && !running) {
            return;
        }
        String s = msg.getString();
        Matcher m = SETUP.matcher(s);
        if (m.find() && curFlip != null && curFlip.state == State.PLACING) {
            int n = num(m.group(1));
            double total = Double.parseDouble(m.group(3).replace(",", ""));
            curFlip.name = m.group(2).trim();       // Hypixel's own name for it, used from now on
            if (n > 0) {
                curFlip.amount = n;
                curFlip.buyEach = total / n;
            }
            curFlip.state = State.BUYING;
            curFlip.since = System.currentTimeMillis();
            return;
        }
        m = BUY_FILLED.matcher(s);
        if (m.find()) {
            Flip f = byName(m.group(2).trim(), num(m.group(1)), State.BUYING);
            if (f == null) {
                f = byName(m.group(2).trim(), -1, State.BUYING);
            }
            if (f != null) {
                f.state = State.FILLED;
                f.since = System.currentTimeMillis();
            }
            return;
        }
        m = SELL_SETUP.matcher(s);
        if (m.find() && curFlip != null && curFlip.state == State.FLIPPING) {
            int n = num(m.group(1));
            double total = Double.parseDouble(m.group(3).replace(",", ""));
            if (n > 0) {
                curFlip.sellEach = total / n;
            }
            curFlip.state = State.SELLING;
            curFlip.since = System.currentTimeMillis();
            return;
        }
        m = SELL_FILLED.matcher(s);
        if (m.find()) {
            Flip f = byName(m.group(2).trim(), num(m.group(1)), State.SELLING, State.FLIPPING);
            if (f == null) {
                f = byName(m.group(2).trim(), -1, State.SELLING, State.FLIPPING);
            }
            if (f != null) {
                double sell = f.sellEach > 0 ? f.sellEach : f.buyEach;
                profit += f.amount * (sell * (1.0 - TAX) - f.buyEach);
                done++;
                flips.remove(f);
                claimCoins = true;
            }
        }
    }

    // ------------------------------------------------------------------ sequences

    private static MacroConfig.Step st(String type, String value) {
        return MacroConfig.Step.of(type, value);
    }

    private static List<MacroConfig.Step> buySteps() {
        return List.of(
            st("command", "bz"), st("waitScreen", "Bazaar ➜"), st("clickItem", "Search"), st("signInput", "$ITEM"),
            st("openProduct", "$ITEM"), st("clickItem", "Create Buy Order"), st("waitScreen", "How many do you want?"),
            st("clickItem", "Custom Amount"), st("signInput", "$AMOUNT"), st("waitScreen", "How much do you want to pay?"),
            st("clickItem", "Top Order +0.1"), st("waitScreen", "Confirm Buy Order"), st("clickItem", "Buy Order"),
            st("wait", "10"), st("closeScreen", "")
        );
    }

    private static List<MacroConfig.Step> flipSteps() {
        return List.of(
            st("command", "bz"), st("waitScreen", "Bazaar ➜"), st("clickItem", "Manage Orders"), st("waitScreen", "Your Bazaar Orders"),
            st("wait", "6"), MacroConfig.Step.lore("rightClickItem", "BUY $ITEM", "$AMOUNT_FMTx"), st("waitScreen", "Order options"),
            st("clickItem", "Flip Order"), st("signInput", "$BZ_PRICE"), st("wait", "20"), st("closeScreen", "")
        );
    }

    private static String price(double p) {
        double r = Math.round(p * 10.0) / 10.0;
        return r == Math.floor(r) ? String.valueOf((long) r) : String.format(Locale.ROOT, "%.1f", r);
    }

    private static void run(String what, List<MacroConfig.Step> steps, Flip f) {
        curAction = what;
        curFlip = f;
        MacroConfig c = AltarMacroClient.config();
        runner = new SequenceRunner("bazaar " + what, steps, c);
        if (f != null) {
            runner.var("$ITEM", f.name)
                .var("$BAZAAR_ID", f.id)
                .var("$AMOUNT", String.valueOf(f.amount))
                .var("$AMOUNT_FMT", String.format(Locale.ROOT, "%,d", f.amount));
        }
        status = what.substring(0, 1).toUpperCase(Locale.ROOT) + what.substring(1);
    }

    // ------------------------------------------------------------------ tick

    public static void tick(Minecraft mc) {
        if (!running) {
            return;
        }
        if (mc.player == null || mc.getConnection() == null) {
            stop(mc, null);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastRefresh > 30000L) {
            lastRefresh = now;
            BazaarCatalog.refresh();
        }
        skip.values().removeIf(t -> t < now);

        if (runner != null) {
            SequenceRunner.Result r = runner.tick(mc);
            if (r == SequenceRunner.Result.RUNNING) {
                return;
            }
            finished(mc, r == SequenceRunner.Result.DONE);
            return;
        }
        if (now < waitUntil || mc.gui.screen() != null) {
            return;
        }
        if (BazaarCatalog.products().isEmpty()) {
            status = "Loading bazaar prices";
            return;
        }

        // 1) coins from sold flips
        if (claimCoins) {
            claimCoins = false;
            run("claiming coins", AltarMacroClient.config().craft.claimCoinsSequence, null);
            return;
        }
        // 2) filled buy orders -> sell offers
        for (Flip f : flips) {
            if (f.state == State.FILLED) {
                BazaarCatalog.Stats s = BazaarCatalog.stats(f.id);
                double floor = f.buyEach / (1.0 - TAX) + 0.1;
                double want = s != null && s.instaBuy() > 0 ? s.instaBuy() - 0.1 : floor;
                f.sellEach = Math.max(want, floor);
                f.state = State.FLIPPING;
                run("flipping " + f.amount + "x " + f.name + " at " + price(f.sellEach), flipSteps(), f);
                runner.var("$BZ_PRICE", price(f.sellEach));
                return;
            }
        }
        // 3) new buy orders
        MacroConfig.BzFlip c = cfg();
        long open = flips.size();
        if (open >= c.maxOrders) {
            status = waitingText();
            return;
        }
        long purse = Purse.read(mc);
        if (purse >= 0 && purse < Math.min(c.coinsPerOrder, 10000L)) {
            status = "Not enough coins for another order";
            waitUntil = now + 10000L;
            return;
        }
        long budget = purse < 0 ? c.coinsPerOrder : Math.min(c.coinsPerOrder, purse);
        for (Candidate cand : candidates()) {
            if (skip.containsKey(cand.id()) || flips.stream().anyMatch(f -> f.id.equals(cand.id()))) {
                continue;
            }
            int amount = (int) Math.min(71680L, (long) Math.floor(budget / cand.buy()));
            long perHour = Math.max(1L, cand.volume() / 168L);
            amount = (int) Math.min(amount, Math.max(1L, perHour * Math.max(1, c.fillHours)));
            if (amount < 1) {
                continue;
            }
            Flip f = new Flip(cand.id(), cand.name(), amount, cand.buy());
            flips.add(f);
            run("buying " + amount + "x " + f.name, buySteps(), f);
            return;
        }
        status = flips.isEmpty() ? "No item passes your filters" : waitingText();
        waitUntil = now + 5000L;
    }

    private static String waitingText() {
        long buying = flips.stream().filter(f -> f.state == State.BUYING).count();
        long selling = flips.stream().filter(f -> f.state == State.SELLING).count();
        return "Waiting: " + buying + " buy order" + (buying == 1 ? "" : "s") + ", " + selling + " sell offer" + (selling == 1 ? "" : "s");
    }

    private static void finished(Minecraft mc, boolean ok) {
        SequenceRunner r = runner;
        Flip f = curFlip;
        runner = null;
        waitUntil = System.currentTimeMillis() + 1000L + AltarMacroClient.config().jitter() * 50L;
        if (InventoryHelper.containerScreen(mc) != null && mc.player != null) {
            mc.player.closeContainer();
        }
        if (!ok) {
            fails++;
            String why = r.failReason();
            say(mc, ChatFormatting.YELLOW, curAction + " failed" + (why == null || why.isEmpty() ? "" : ": " + why) + ".");
            if (f != null) {
                if (f.state == State.PLACING) {
                    flips.remove(f);
                    skip.put(f.id, System.currentTimeMillis() + 600000L);
                } else if (f.state == State.FLIPPING) {
                    f.state = State.FILLED;
                }
            }
            if (fails >= 5) {
                stop(mc, "5 menu steps failed in a row. Stopped.");
            }
            curFlip = null;
            return;
        }
        fails = 0;
        if (f != null && f.state == State.PLACING) {
            // no "Buy Order Setup!" in chat: the order didn't go through
            flips.remove(f);
            skip.put(f.id, System.currentTimeMillis() + 600000L);
            say(mc, ChatFormatting.YELLOW, "no buy order showed up for " + f.name + ", skipping it for 10 minutes.");
        }
        if (f != null && f.state == State.FLIPPING) {
            f.state = State.SELLING; // the sell offer setup message didn't match: still treat it as listed
        }
        curFlip = null;
    }
}
