package com.ryclient.npc;

import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * While quests run (quest runner or /h quest): a menu that pops up (an NPC's reward menu, "claim your item", a
 * confirm screen) gets its claim / accept / confirm button clicked. Only buttons whose name or lore says so, and only
 * in the menu's own slots (never your inventory), a few times at most per menu.
 */
final class QuestMenus {
    /** Words on a button that mean "take the reward / say yes". */
    private static final List<String> YES = List.of(
        "click to claim", "claim", "collect", "receive", "accept", "confirm", "click to accept", "take item", "pick up", "get reward", "rewards", "give", "hand in", "deliver", "turn in", "submit", "yes"
    );
    /** Never these, even if they also match. */
    private static final List<String> NO = List.of("cancel", "close", "go back", "decline", "deny", "sell", "buy", "purchase", "cost");

    private static AbstractContainerScreen<?> seen;
    private static int ticks;
    private static int clicks;

    private QuestMenus() {
    }

    static void tick(Minecraft mc) {
        if (!QuestRunner.running() && !NpcQuest.running()) {
            seen = null;
            return;
        }
        AbstractContainerScreen<?> s = InventoryHelper.containerScreen(mc);
        if (s == null) {
            seen = null;
            return;
        }
        if (s != seen) {
            seen = s;
            ticks = 0;
            clicks = 0;
        }
        ticks++;
        // let the menu fill in, then one click every half second, 4 at most
        if (ticks < 8 || ticks % 10 != 0 || clicks >= 4) {
            if (clicks >= 4 && ticks % 40 == 0 && mc.player != null) {
                mc.player.closeContainer(); // done with it (or nothing to click): don't sit in the menu
            }
            return;
        }
        int menuSlots = s.getMenu().slots.size() - 36; // the menu's own slots, before your inventory
        String want = QuestRunner.running() ? QuestRunner.base(String.valueOf(QuestRunner.joined(mc))) : "";
        int best = -1;
        int bestScore = 0;
        boolean bestIsItem = false;
        for (int i = 0; i < Math.max(0, menuSlots); i++) {
            Slot sl = s.getMenu().slots.get(i);
            ItemStack st = sl.getItem();
            if (st.isEmpty()) {
                continue;
            }
            String name = InventoryHelper.name(st).toLowerCase(Locale.ROOT);
            String lore = String.join(" ", InventoryHelper.lore(st)).toLowerCase(Locale.ROOT);
            String all = name + " " + lore;
            if (NO.stream().anyMatch(name::contains)) {
                continue;
            }
            int score = 0;
            boolean item = false;
            for (String y : YES) {
                if (name.contains(y)) {
                    score += 3;
                } else if (lore.contains(y)) {
                    score += 1;
                }
            }
            // the item the objective names ("Claim the Rookie Hoe") counts too
            String plain = name.replaceAll("[^a-z ]", "").replaceAll("\\s+", " ").trim();
            if (!want.isEmpty() && plain.length() > 2 && want.contains(plain)) {
                score += 4;
                item = score == 4; // the item itself, no claim button words: take it into the inventory
            }
            if (score > bestScore) {
                bestScore = score;
                best = i;
                bestIsItem = item;
            }
        }
        if (best < 0) {
            clicks = 4; // nothing to claim here
            return;
        }
        Log.log("quest", "menu '%s': clicking %s", s.getTitle().getString(), InventoryHelper.name(s.getMenu().slots.get(best).getItem()));
        com.ryclient.core.Failsafes.expectMenu(3000L);
        // an item to take: shift-click moves it into your inventory (a plain click only puts it on the cursor, and
        // the next click put it straight back). A claim/confirm button: a normal click
        InventoryHelper.click(mc, best, 0, bestIsItem ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP);
        clicks++;
        if (bestIsItem) {
            clicks = 4; // took it: don't click it again
        }
    }
}
