package com.altarmacro.visuals;

import com.altarmacro.AltarMacroClient;
import com.altarmacro.core.MacroConfig;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Visuals module: Pack Disabler and Fullbright.
 *
 * Pack Disabler is Hearth's own rewrite of the idea behind PackDisabler for Hypixel SkyBlock by Noamm9 (CC0):
 * when Hypixel pushes its SkyBlock resource pack, Hearth tells the server it was accepted and loaded, but never
 * downloads or applies it. Items that point at one of the pack's custom models are drawn with their normal
 * vanilla model instead, so nothing turns into a purple/black missing texture.
 */
public final class Visuals {
    private Visuals() {
    }

    private static MacroConfig.VisualsCfg cfg() {
        MacroConfig c = AltarMacroClient.config();
        if (c == null) {
            return null;
        }
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
    }

    private static boolean moduleOn() {
        MacroConfig c = AltarMacroClient.config();
        return c != null && c.moduleOn("VISUALS");
    }

    public static boolean packDisabler() {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.packDisabler && moduleOn();
    }

    public static boolean fullbright() {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.fullbright && moduleOn();
    }

    /** Hypixel's SkyBlock pack (and only that one). */
    public static boolean isSkyblockPack(String url) {
        if (url == null) {
            return false;
        }
        String u = url.toLowerCase(Locale.ROOT);
        return u.contains("hypixel.net") && u.contains("skyblock");
    }

    /** Packs Hearth faked as loaded this session (for the Visuals page). */
    public static int blocked;

    /** The model an item should use: its vanilla one when Pack Disabler is on and the item points into a pack. */
    public static Identifier itemModel(ItemStack stack, Identifier model) {
        if (model == null || !packDisabler()) {
            return model;
        }
        if ("minecraft".equals(model.getNamespace())) {
            return model;
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    /** Only used to keep the component lookup in one spot for the mixin. */
    public static Object component(ItemStack stack, net.minecraft.core.component.DataComponentType<?> type) {
        Object v = stack.get(type);
        if (type == DataComponents.ITEM_MODEL && v instanceof Identifier id) {
            return itemModel(stack, id);
        }
        return v;
    }
}
