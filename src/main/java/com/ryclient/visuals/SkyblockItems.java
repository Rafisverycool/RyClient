package com.ryclient.visuals;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * What every SkyBlock item really looks like without Hypixel's pack: its vanilla model and, for heads, its skin.
 * Hypixel now sends most custom items as paper pointing at a model in its pack; without the pack that's just paper.
 *
 * The table (data/skyblock_items.json) comes from PackDisabler by Noamm9 (CC0). Loaded once, in the background.
 */
public final class SkyblockItems {
    private static volatile Map<String, Identifier> models = Map.of();
    private static volatile Map<String, String> textures = Map.of();
    private static final Map<String, ResolvableProfile> profiles = new HashMap<>();
    /** SkyBlock id per stack, re-read only when the stack's custom data changes. */
    private static final Map<ItemStack, Object[]> ids = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean started;

    private SkyblockItems() {
    }

    public static synchronized void load() {
        if (started) {
            return;
        }
        started = true;
        Thread t = new Thread(() -> {
            try (InputStream in = SkyblockItems.class.getResourceAsStream("/assets/ryclient/data/skyblock_items.json")) {
                if (in == null) {
                    return;
                }
                JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                Map<String, Identifier> m = new HashMap<>(all.size() * 2);
                Map<String, String> tx = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : all.entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    if (o.has("model")) {
                        Identifier id = Identifier.tryParse(o.get("model").getAsString());
                        if (id != null) {
                            m.put(e.getKey(), id);
                        }
                    }
                    if (o.has("texture") && !o.get("texture").getAsString().isEmpty()) {
                        tx.put(e.getKey(), o.get("texture").getAsString());
                    }
                }
                models = m;
                textures = tx;
            } catch (Exception ignored) {
            }
        }, "RyClient item table");
        t.setDaemon(true);
        t.start();
    }

    /** The item's SkyBlock id (":" turned into "-", like the table), or null for a plain vanilla item. */
    public static String id(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        Object[] hit = ids.get(stack);
        if (hit != null && hit[0] == data) {
            return (String) hit[1];
        }
        CompoundTag tag = data.copyTag();
        String id = tag.contains("quiver_arrow") ? "quiver_arrow" : tag.getString("id").map(s -> s.replace(':', '-')).orElse(null);
        ids.put(stack, new Object[]{data, id});
        return id;
    }

    /** Skin variant (e.g. a pet skin), same format as the id. */
    static String skinId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag().getString("skin").map(s -> s.replace(':', '-')).orElse(null);
    }

    public static Identifier model(String id) {
        return id == null ? null : models.get(id);
    }

    public static boolean loaded() {
        return !models.isEmpty();
    }

    public static int size() {
        return models.size();
    }

    /** The head skin a SkyBlock item should show, or null. */
    public static ResolvableProfile profile(String id) {
        if (id == null) {
            return null;
        }
        String tex = textures.get(id);
        if (tex == null) {
            return null;
        }
        synchronized (profiles) {
            return profiles.computeIfAbsent(id, k -> {
                PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", tex)));
                UUID uuid = UUID.nameUUIDFromBytes(("ryclient:" + k).getBytes(StandardCharsets.UTF_8));
                return ResolvableProfile.createResolved(new GameProfile(uuid, "RyClient", props));
            });
        }
    }
}
