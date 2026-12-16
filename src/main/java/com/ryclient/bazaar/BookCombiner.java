package com.ryclient.bazaar;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Book combiner: open an anvil (/av or a real one) and it merges every pair of identical enchanted books in your
 * inventory (Sharpness IV + Sharpness IV = Sharpness V), one pair at a time, until none are left. Books on your skip
 * list (e.g. Sunder, Pesterminator) are left alone. /h books opens the anvil for you.
 * Flow from aether's book combiner (github.com/mizly/aether, by mizly); written for RyClient.
 */
public final class BookCombiner {
    private BookCombiner() {
    }

    private static final Pattern LEVEL = Pattern.compile("^(.+?)\\s+([IVXLCDM]+|\\d+)$");
    private static final int RESULT = 22;

    private static boolean running;
    private static int stage;
    private static long nextAt;
    private static int slotA = -1;
    private static int slotB = -1;
    private static String key;
    private static String lastKey;
    private static int lastA = -1;
    private static int combined;
    private static final Set<String> maxed = new HashSet<>();

    static ModConfig.Books cfg() {
        return ModConfig.get().books;
    }

    public static boolean running() {
        return running;
    }

    /** /h books: open the anvil and combine. */
    public static void start(Minecraft mc) {
        if (mc.getConnection() == null) {
            return;
        }
        running = true;
        stage = 0;
        combined = 0;
        maxed.clear();
        lastKey = null;
        nextAt = System.currentTimeMillis() + 400;
        if (!anvilOpen(mc)) {
            mc.getConnection().sendCommand("av");
        }
    }

    public static void stop(Minecraft mc, String why) {
        if (!running) {
            return;
        }
        running = false;
        stage = 0;
        if (why != null) {
            say(mc, ChatFormatting.GRAY, why);
        }
    }

    private static boolean anvilOpen(Minecraft mc) {
        AbstractContainerScreen<?> s = InventoryHelper.containerScreen(mc);
        return s != null && s.getTitle().getString().toLowerCase(Locale.ROOT).contains("anvil") && s.getMenu().slots.size() >= 54;
    }

    public static void tick(Minecraft mc) {
        ModConfig.Books c = cfg();
        if (!running && c.auto && anvilOpen(mc) && hasPair(mc)) {
            // you opened an anvil yourself: combine what's there
            running = true;
            stage = 0;
            combined = 0;
            maxed.clear();
            lastKey = null;
            nextAt = System.currentTimeMillis() + 300;
        }
        if (!running) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextAt) {
            return;
        }
        if (!anvilOpen(mc)) {
            if (stage > 0 || now - nextAt > 4000) {
                finish(mc, false);
            }
            return;
        }
        AbstractContainerScreen<?> s = InventoryHelper.containerScreen(mc);
        switch (stage) {
            case 0 -> {
                Map<String, List<Integer>> pairs = books(s);
                slotA = slotB = -1;
                for (Map.Entry<String, List<Integer>> e : pairs.entrySet()) {
                    if (e.getValue().size() >= 2 && !maxed.contains(e.getKey())) {
                        key = e.getKey();
                        slotA = e.getValue().get(0);
                        slotB = e.getValue().get(1);
                        break;
                    }
                }
                if (slotA < 0) {
                    finish(mc, true);
                    return;
                }
                // the same pair still there after a try: it can't go higher (max level), skip it
                if (key.equals(lastKey) && slotA == lastA) {
                    maxed.add(key);
                    nextAt = now + 100;
                    return;
                }
                lastKey = key;
                lastA = slotA;
                InventoryHelper.click(mc, slotA, 0, ContainerInput.QUICK_MOVE);
                stage = 1;
            }
            case 1 -> {
                InventoryHelper.click(mc, slotB, 0, ContainerInput.QUICK_MOVE);
                stage = 2;
            }
            case 2 -> {
                // SkyBlock's anvil: slot 22 is the combine button; clicked twice it merges and hands the book back
                InventoryHelper.click(mc, RESULT, 0, ContainerInput.PICKUP);
                stage = 3;
            }
            case 3 -> {
                InventoryHelper.click(mc, RESULT, 0, ContainerInput.PICKUP);
                combined++;
                stage = 0;
            }
            default -> stage = 0;
        }
        int lo = Math.max(50, Math.min(c.delayMin, c.delayMax));
        int hi = Math.max(lo, Math.max(c.delayMin, c.delayMax));
        nextAt = now + lo + ThreadLocalRandom.current().nextInt(hi - lo + 1);
    }

    private static void finish(Minecraft mc, boolean close) {
        running = false;
        stage = 0;
        if (close && mc.player != null && cfg().closeWhenDone) {
            mc.player.closeContainer();
        }
        if (combined > 0) {
            say(mc, ChatFormatting.GREEN, "combined " + combined + " pair" + (combined == 1 ? "" : "s") + ".");
        } else {
            say(mc, ChatFormatting.GRAY, "no matching books to combine.");
        }
    }

    private static boolean hasPair(Minecraft mc) {
        AbstractContainerScreen<?> s = InventoryHelper.containerScreen(mc);
        return s != null && books(s).values().stream().anyMatch(l -> l.size() >= 2);
    }

    /** Your inventory's enchanted books in the open menu, grouped by "Enchant Level". */
    private static Map<String, List<Integer>> books(AbstractContainerScreen<?> s) {
        Map<String, List<Integer>> out = new LinkedHashMap<>();
        int total = s.getMenu().slots.size();
        for (int i = total - 36; i < total; i++) {
            Slot slot = s.getMenu().slots.get(i);
            ItemStack st = slot.getItem();
            if (st.isEmpty() || !st.is(Items.ENCHANTED_BOOK) || skipped(st)) {
                continue;
            }
            String k = bookKey(st);
            if (k != null) {
                out.computeIfAbsent(k, x -> new ArrayList<>()).add(slot.index);
            }
        }
        return out;
    }

    private static boolean skipped(ItemStack st) {
        String all = (InventoryHelper.name(st) + " " + String.join(" ", InventoryHelper.lore(st))).toLowerCase(Locale.ROOT);
        for (String w : cfg().skip) {
            if (!w.isBlank() && all.contains(w.toLowerCase(Locale.ROOT).trim())) {
                return true;
            }
        }
        return false;
    }

    /** The book's enchant and level, from the first lore line that ends in a level ("Sharpness V"). */
    static String bookKey(ItemStack st) {
        List<String> lore = InventoryHelper.lore(st);
        for (String line : lore) {
            String t = line.trim();
            Matcher m = LEVEL.matcher(t);
            if (!t.isEmpty() && m.find() && t.length() < 40) {
                return t;
            }
        }
        for (String line : lore) {
            if (!line.isBlank()) {
                return line.trim();
            }
        }
        return null;
    }

    static void say(Minecraft mc, ChatFormatting color, String msg) {
        AltarMacro.say(mc, color, "Books: " + msg);
    }
}
