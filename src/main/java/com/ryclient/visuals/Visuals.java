package com.ryclient.visuals;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Visuals module: Pack Disabler and Fullbright.
 *
 * Pack Disabler is RyClient's own rewrite of the idea behind PackDisabler for Hypixel SkyBlock by Noamm9 (CC0):
 * when Hypixel pushes its SkyBlock resource pack, RyClient tells the server it was accepted and loaded, but never
 * downloads or applies it. Items that point at one of the pack's custom models are drawn with their normal
 * vanilla model instead, so nothing turns into a purple/black missing texture.
 */
public final class Visuals {
    private Visuals() {
    }

    private static MacroConfig.VisualsCfg cfg() {
        MacroConfig c = RyClient.config();
        if (c == null) {
            return null;
        }
        if (c.visuals == null) {
            c.visuals = new MacroConfig.VisualsCfg();
        }
        return c.visuals;
    }

    private static boolean moduleOn() {
        MacroConfig c = RyClient.config();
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

    /** Packs RyClient faked as loaded this session (for the Visuals page). */
    public static int blocked;

    /** The model an item should use: its vanilla one when Pack Disabler is on and the item points into a pack. */
    public static Identifier itemModel(ItemStack stack, Identifier model) {
        Identifier swap = ItemChanger.swapModel(stack);
        if (swap != null) {
            return swap;
        }
        if (model == null || !packDisabler() || "minecraft".equals(model.getNamespace())) {
            return model;
        }
        // the item's real look (from the SkyBlock item table), else whatever vanilla item it's sent as
        Identifier real = SkyblockItems.model(SkyblockItems.id(stack));
        return real != null ? real : BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    /** Tooltip backgrounds from a server pack don't exist when it's disabled: fall back to the normal one. */
    public static Identifier tooltipStyle(Identifier style) {
        return style != null && packDisabler() && !"minecraft".equals(style.getNamespace()) ? null : style;
    }

    /** Head items: SkyBlock items shown as a head use their real skin (pet skins included). */
    public static Object headProfile(ItemStack stack, Object current) {
        if (!packDisabler() || stack.isEmpty() || stack.is(net.minecraft.world.item.Items.PLAYER_HEAD) && current != null) {
            return current;
        }
        String id = SkyblockItems.id(stack);
        if (id == null) {
            return current;
        }
        Object skin = SkyblockItems.profile(SkyblockItems.skinId(stack));
        if (skin == null) {
            skin = SkyblockItems.profile(id);
        }
        return skin != null ? skin : current;
    }

    /** Only used to keep the component lookup in one spot for the mixin. */
    public static Object component(ItemStack stack, net.minecraft.core.component.DataComponentType<?> type) {
        Object v = stack.get(type);
        if (type == DataComponents.ITEM_MODEL && (v == null || v instanceof Identifier)) {
            return itemModel(stack, (Identifier) v);
        }
        return v;
    }
}
