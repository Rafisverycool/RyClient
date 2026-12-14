package com.ryclient.pathfinding.aotv;

import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.hunting.Hunter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Finding, holding and right-clicking the Aspect of the Void / End. Never sneaks, so it's a plain teleport, not an etherwarp. */
public final class AotvItem {
    /** Extra blocks from Tuned Transmission (0-4). Set with /h aotvgo tuned <n>. */
    public static int tuned = 0;

    private AotvItem() {
    }

    /** Hotbar slot of the Aspect of the Void, else the Aspect of the End, else -1. */
    public static int slot(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            if (InventoryHelper.name(p.getInventory().getItem(i)).contains("Aspect of the Void")) {
                return i;
            }
        }
        for (int i = 0; i < 9; i++) {
            if (InventoryHelper.name(p.getInventory().getItem(i)).contains("Aspect of the End")) {
                return i;
            }
        }
        return -1;
    }

    /** How far one right-click goes: 12 for the AOTV, 8 for the AOTE, plus Tuned Transmission. */
    public static double range(LocalPlayer p, int slot) {
        boolean voidSword = InventoryHelper.name(p.getInventory().getItem(slot)).contains("Aspect of the Void");
        return (voidSword ? 12 : 8) + Math.max(0, Math.min(4, tuned));
    }

    /** True when the action bar says mana is too low for another teleport. Unknown mana counts as fine. */
    public static boolean lowMana() {
        int m = Hunter.mana();
        return m >= 0 && m < 50;
    }

    /** Puts the sword in hand; true once it's held. */
    public static boolean hold(LocalPlayer p, int slot) {
        if (p.getInventory().getSelectedSlot() == slot) {
            return true;
        }
        PlayerActions.selectSlot(p, slot);
        return false;
    }

    /** Right-clicks unless still sneaking (sneak + right-click would etherwarp). True when the click went out. */
    public static boolean use(Minecraft mc, LocalPlayer p) {
        if (mc.options.keyShift.isDown()) {
            mc.options.keyShift.setDown(false);
            return false;
        }
        if (p.isShiftKeyDown()) {
            return false;
        }
        PlayerActions.useHeldItem(mc, p);
        return true;
    }
}
