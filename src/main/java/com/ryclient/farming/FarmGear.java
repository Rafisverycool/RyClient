package com.ryclient.farming;

import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.player.PlayerActions;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * Farming gear in your hotbar: the farming tool (hoes, dicers, knives, choppers...) and the Squeaky Mousemat, whose lore
 * holds the yaw and pitch it snaps you to. Idea from aether by mizly (github.com/mizly/aether); written for RyClient.
 */
public final class FarmGear {
    private FarmGear() {
    }

    /** Words in SkyBlock farming tool names (Euclid's Wheat Hoe, Melon Dicer, Cactus Knife, Coco Chopper, Fungi Cutter...). */
    private static final List<String> TOOL_WORDS = List.of("hoe", "dicer", "knife", "chopper", "cutter", "sickle", "shovel", "axe");
    private static final Pattern YAW = Pattern.compile("Selected Yaw:\\s*(-?\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PITCH = Pattern.compile("Selected Pitch:\\s*(-?\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);

    public static boolean isTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String n = InventoryHelper.name(stack).toLowerCase(Locale.ROOT);
        if (n.contains("mousemat")) {
            return false;
        }
        for (String w : TOOL_WORDS) {
            if (n.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /** Hotbar slot of a farming tool (the held one first), or -1. */
    public static int toolSlot(LocalPlayer p) {
        int held = p.getInventory().getSelectedSlot();
        if (isTool(p.getInventory().getItem(held))) {
            return held;
        }
        for (int i = 0; i < 9; i++) {
            if (isTool(p.getInventory().getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    public static String toolName(LocalPlayer p) {
        int s = toolSlot(p);
        return s < 0 ? "" : InventoryHelper.name(p.getInventory().getItem(s));
    }

    /** Selects the farming tool if you aren't holding one. False when there's none in the hotbar. */
    public static boolean holdTool(LocalPlayer p) {
        int s = toolSlot(p);
        if (s < 0) {
            return false;
        }
        if (p.getInventory().getSelectedSlot() != s) {
            PlayerActions.selectSlot(p, s);
        }
        return true;
    }

    /** A Squeaky Mousemat in the hotbar with a saved angle. */
    public record Mousemat(int slot, float yaw, float pitch) {
        public boolean matches(LocalPlayer p, float tolerance) {
            return Math.abs(Mth.wrapDegrees(p.getYRot() - yaw)) <= tolerance && Math.abs(p.getXRot() - pitch) <= tolerance;
        }
    }

    public static Mousemat mousemat(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty() || !InventoryHelper.name(s).toLowerCase(Locale.ROOT).contains("squeaky mousemat")) {
                continue;
            }
            Float yaw = null;
            Float pitch = null;
            for (String line : InventoryHelper.lore(s)) {
                Matcher m = YAW.matcher(line);
                if (m.find()) {
                    yaw = Float.parseFloat(m.group(1));
                }
                m = PITCH.matcher(line);
                if (m.find()) {
                    pitch = Float.parseFloat(m.group(1));
                }
            }
            if (yaw != null && pitch != null) {
                return new Mousemat(i, Mth.wrapDegrees(yaw), Mth.clamp(pitch, -90f, 90f));
            }
        }
        return null;
    }

    /** Left-clicks with the held item (the mousemat snaps your camera when used). */
    public static void click(Minecraft mc) {
        PlayerActions.attack(mc);
    }
}
