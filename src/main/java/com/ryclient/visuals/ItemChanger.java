package com.ryclient.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Item changer (Visuals), client side only: make an item look like a different item, and resize / move / turn
 * whatever you hold in first person. Nothing is sent to the server.
 */
public final class ItemChanger {
    private ItemChanger() {
    }

    static MacroConfig.VisualsCfg cfg() {
        MacroConfig c = RyClient.config();
        if (c == null) {
            return null;
        }
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
    }

    public static boolean on() {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.itemChanger && RyClient.config().moduleOn("VISUALS");
    }

    /** What the changer files this item under: its SkyBlock id, else its vanilla id. */
    public static String key(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        String id = SkyblockItems.id(stack);
        return id != null ? id : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** A vanilla item from "diamond_sword" / "minecraft:diamond_sword", or null. */
    public static Item item(String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        Identifier id = Identifier.tryParse(n.contains(":") ? n : "minecraft:" + n);
        if (id == null) {
            return null;
        }
        Item it = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return it == null || it == Items.AIR ? null : it;
    }

    /** The model of the item this one is swapped to, or null. */
    static Identifier swapModel(ItemStack stack) {
        if (!on() || cfg().itemSwaps.isEmpty()) {
            return null;
        }
        String to = cfg().itemSwaps.get(key(stack));
        Item it = item(to);
        return it == null ? null : it.components().get(DataComponents.ITEM_MODEL);
    }

    public static String swapOf(ItemStack stack) {
        MacroConfig.VisualsCfg v = cfg();
        return v == null ? null : v.itemSwaps.get(key(stack));
    }

    public static boolean swap(ItemStack stack, String to) {
        String k = key(stack);
        Item it = item(to);
        if (k == null || it == null) {
            return false;
        }
        cfg().itemSwaps.put(k, BuiltInRegistries.ITEM.getKey(it).toString());
        RyClient.config().save();
        return true;
    }

    public static void unswap(ItemStack stack) {
        String k = key(stack);
        if (k != null && cfg().itemSwaps.remove(k) != null) {
            RyClient.config().save();
        }
    }

    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("&&([0-9a-fk-orA-FK-OR])");

    /** "&&a" -> the Minecraft colour/format code, so "&&6&&lHyperion" is gold and bold. */
    public static String colorize(String raw) {
        return CODE.matcher(raw).replaceAll(m -> "\u00A7" + m.group(1).toLowerCase(Locale.ROOT));
    }

    public static String nameOf(ItemStack stack) {
        MacroConfig.VisualsCfg v = cfg();
        return v == null ? null : v.itemNames.get(key(stack));
    }

    /** The custom name to show for this item, or null to keep its own. Called for every item name, so it bails out fast. */
    public static net.minecraft.network.chat.Component customName(ItemStack stack) {
        MacroConfig.VisualsCfg v = cfg();
        if (v == null || v.itemNames.isEmpty() || !on()) {
            return null;
        }
        String raw = v.itemNames.get(key(stack));
        // reset first, so the name isn't italic like an anvil rename unless you ask for &&o
        return raw == null ? null : net.minecraft.network.chat.Component.literal("\u00A7r" + colorize(raw));
    }

    public static void rename(ItemStack stack, String raw) {
        String k = key(stack);
        if (k == null) {
            return;
        }
        if (raw == null || raw.isBlank()) {
            cfg().itemNames.remove(k);
        } else {
            cfg().itemNames.put(k, raw);
        }
        RyClient.config().save();
    }

    /** No swing: your arm and held item stay still when you swing. */
    public static boolean noSwing() {
        return on() && cfg().noSwing;
    }

    /** Swing animation length to use for your own player, or -1 for the normal one. */
    public static int swingTicks() {
        MacroConfig.VisualsCfg v = cfg();
        return on() && v.customSwing ? Math.max(1, Math.round(v.swingTicks)) : -1;
    }

    public static void resetHand() {
        MacroConfig.VisualsCfg v = cfg();
        v.handWidth = v.handHeight = v.handDepth = 1.0F;
        v.handX = v.handY = v.handZ = 0.0F;
        v.handPitch = v.handYaw = v.handRoll = 0.0F;
        RyClient.config().save();
    }

    /** Applied right before the held item is drawn; mirrored for the left hand. */
    public static void handTransform(PoseStack pose, InteractionHand hand, boolean leftArm) {
        if (!on()) {
            return;
        }
        MacroConfig.VisualsCfg v = cfg();
        float m = leftArm ? -1.0F : 1.0F;
        if (v.handX != 0.0F || v.handY != 0.0F || v.handZ != 0.0F) {
            pose.translate(v.handX * m, v.handY, v.handZ);
        }
        if (v.handYaw != 0.0F) {
            pose.rotateDegrees(Axis.YP, v.handYaw * m);
        }
        if (v.handPitch != 0.0F) {
            pose.rotateDegrees(Axis.XP, v.handPitch);
        }
        if (v.handRoll != 0.0F) {
            pose.rotateDegrees(Axis.ZP, v.handRoll * m);
        }
        if (v.handWidth != 1.0F || v.handHeight != 1.0F || v.handDepth != 1.0F) {
            pose.scale(v.handWidth, v.handHeight, v.handDepth);
        }
    }
}
