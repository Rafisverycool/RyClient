package com.ryclient.visuals;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Mob ESP: a box (and optional tracer + name) around every mob type picked on the Visuals page. */
public final class MobEsp {
    private static final int MAX_DRAWN = 300;
    /** Colours handed out when a mob is first picked. */
    public static final int[] COLORS = new int[]{0xFF5555, 0x55FF55, 0x5599FF, 0xFFFF55, 0xFF55FF, 0x55FFFF, 0xFFAA00, 0xFFFFFF};
    private static int seen;
    private static List<EntityType<?>> mobTypes;

    private MobEsp() {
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

    public static boolean enabled() {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.mobEsp && !v.mobEspMobs.isEmpty();
    }

    public static String id(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
    }

    public static String name(EntityType<?> type) {
        return type.getDescription().getString();
    }

    /** Every entity type that is a mob (plus players and golems/villagers), sorted by name. */
    public static List<EntityType<?>> mobTypes() {
        if (mobTypes == null) {
            List<EntityType<?>> out = new ArrayList<>();
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                if (type.getCategory() != MobCategory.MISC
                    || type == EntityTypes.PLAYER
                    || type == EntityTypes.IRON_GOLEM
                    || type == EntityTypes.SNOW_GOLEM
                    || type == EntityTypes.VILLAGER) {
                    out.add(type);
                }
            }
            out.sort(Comparator.comparing(MobEsp::name, String.CASE_INSENSITIVE_ORDER));
            mobTypes = List.copyOf(out);
        }
        return mobTypes;
    }

    public static boolean picked(EntityType<?> type) {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.mobEspMobs.containsKey(id(type));
    }

    /** Pick or unpick a mob. A new pick gets the next colour in the list. */
    public static void toggle(EntityType<?> type) {
        MacroConfig.VisualsCfg v = cfg();
        if (v == null) {
            return;
        }
        String id = id(type);
        if (v.mobEspMobs.remove(id) == null) {
            v.mobEspMobs.put(id, COLORS[v.mobEspMobs.size() % COLORS.length]);
        }
        RyClient.config().save();
    }

    // ------------------------------------------------------------------ custom (by name) targets

    /** Config key prefix for a custom target: boxes mobs whose name contains the text after it. */
    public static final String CUSTOM = "name:";

    /** Custom targets, as config keys, in the order they were added. */
    public static List<String> customs() {
        MacroConfig.VisualsCfg v = cfg();
        List<String> out = new ArrayList<>();
        if (v != null) {
            for (String k : v.mobEspMobs.keySet()) {
                if (k.startsWith(CUSTOM)) {
                    out.add(k);
                }
            }
        }
        return out;
    }

    /** What a custom target matches, as typed. */
    public static String customText(String key) {
        return key.substring(CUSTOM.length());
    }

    /** Adds a custom target for mobs named like {@code text}; returns false for empty text. */
    public static boolean addCustom(String text) {
        MacroConfig.VisualsCfg v = cfg();
        String t = text == null ? "" : plainName(text);
        if (v == null || t.isEmpty()) {
            return false;
        }
        v.mobEspMobs.putIfAbsent(CUSTOM + t, COLORS[v.mobEspMobs.size() % COLORS.length]);
        RyClient.config().save();
        return true;
    }

    public static void removeKey(String key) {
        MacroConfig.VisualsCfg v = cfg();
        if (v != null && v.mobEspMobs.remove(key) != null) {
            RyClient.config().save();
        }
    }

    /** Stored colours from before opacity existed have no alpha: treat them as fully opaque. */
    public static int alphaOf(int stored) {
        int a = stored >>> 24;
        return a == 0 ? 255 : a;
    }

    /** Colour with opacity (ARGB) of a target key (a mob id or a custom "name:" key). */
    public static int argbOf(String key) {
        MacroConfig.VisualsCfg v = cfg();
        Integer c = v == null ? null : v.mobEspMobs.get(key);
        int stored = c == null ? COLORS[0] : c;
        return alphaOf(stored) << 24 | stored & 0xFFFFFF;
    }

    public static void setArgb(String key, int argb) {
        MacroConfig.VisualsCfg v = cfg();
        if (v != null && v.mobEspMobs.containsKey(key)) {
            // alpha 0 means "opaque" for old configs, so store the lowest visible value instead
            int a = Math.max(1, argb >>> 24);
            v.mobEspMobs.put(key, a << 24 | argb & 0xFFFFFF);
            RyClient.config().save();
        }
    }

    /** Whether tracers are being drawn right now (BobMixin keeps the world still for them). */
    public static boolean tracersOn() {
        MacroConfig.VisualsCfg v = cfg();
        return v != null && v.mobEspTracers && enabled() || com.ryclient.dungeons.DungeonEsp.tracersOn();
    }

    public static int colorOf(String key) {
        MacroConfig.VisualsCfg v = cfg();
        Integer c = v == null ? null : v.mobEspMobs.get(key);
        return c == null ? COLORS[0] : c & 0xFFFFFF;
    }

    public static void nextColorOf(String key) {
        MacroConfig.VisualsCfg v = cfg();
        if (v == null || !v.mobEspMobs.containsKey(key)) {
            return;
        }
        int cur = colorOf(key);
        int next = COLORS[0];
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == cur) {
                next = COLORS[(i + 1) % COLORS.length];
                break;
            }
        }
        v.mobEspMobs.put(key, next);
        RyClient.config().save();
    }

    private static final java.util.regex.Pattern LEVEL = java.util.regex.Pattern.compile("\\[\\s*Lv\\s*\\d+\\s*\\]", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern HEALTH = java.util.regex.Pattern.compile("\\s+[\\d.,]+[kKmMbB]?(\\s*/\\s*[\\d.,]+[kKmMbB]?)?\\s*\u2764.*$");

    /** A mob's plain name from its name tag: no colours, no [Lv 90], no ✯ and no health, e.g. "Crypt Lurker". */
    public static String plainName(String tag) {
        String n = net.minecraft.ChatFormatting.stripFormatting(tag);
        if (n == null) {
            return "";
        }
        n = LEVEL.matcher(n).replaceAll(" ");
        n = HEALTH.matcher(n).replaceAll("");
        n = n.replaceAll("[^\\p{L}\\p{N} '\\-]", " ").replaceAll("\\s+", " ").trim();
        return n.toLowerCase(Locale.ROOT);
    }

    /** The key of the custom target whose name is exactly this mob's name, or null. Only named mobs can match. */
    private static String customMatch(List<String> customs, String name) {
        String n = plainName(name);
        if (n.isEmpty()) {
            return null;
        }
        for (String k : customs) {
            if (n.equals(customText(k))) {
                return k;
            }
        }
        return null;
    }

    /** SkyBlock names most mobs with a floating armor stand above them: the mob is the closest living thing below it. */
    public static LivingEntity mobUnder(Minecraft client, Entity stand, LocalPlayer player) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        AABB area = stand.getBoundingBox().inflate(1.0, 0.0, 1.0).expandTowards(0.0, -3.5, 0.0);
        for (Entity e : client.level.getEntities(stand, area)) {
            if (e instanceof LivingEntity le && e != player && e.isAlive() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                double d = e.distanceToSqr(stand);
                if (d < bestD) {
                    bestD = d;
                    best = le;
                }
            }
        }
        return best;
    }

    public static int color(EntityType<?> type) {
        MacroConfig.VisualsCfg v = cfg();
        Integer c = v == null ? null : v.mobEspMobs.get(id(type));
        return c == null ? COLORS[0] : c & 0xFFFFFF;
    }

    /** Step a picked mob to the next colour. */
    public static void nextColor(EntityType<?> type) {
        MacroConfig.VisualsCfg v = cfg();
        String id = id(type);
        if (v == null || !v.mobEspMobs.containsKey(id)) {
            return;
        }
        int cur = color(type);
        int next = COLORS[0];
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == cur) {
                next = COLORS[(i + 1) % COLORS.length];
                break;
            }
        }
        v.mobEspMobs.put(id, next);
        RyClient.config().save();
    }

    /** Partial tick of the frame being drawn. */
    private static float partial = 1.0F;

    /** Draws Mob ESP and Dungeon ESP every frame (not every tick), so boxes and tracers move smoothly. */
    public static void install() {
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.END_EXTRACTION.register(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return;
            }
            partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            try (Gizmos.TemporaryCollection c = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
                draw();
                com.ryclient.dungeons.DungeonEsp.draw();
            }
        });
    }

    public static void draw() {
        seen = 0;
        if (!enabled()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            return;
        }
        MacroConfig.VisualsCfg v = cfg();
        Map<String, Integer> picks = v.mobEspMobs;
        double rangeSq = (double) v.mobEspRange * v.mobEspRange;
        Vec3 eye = player.getEyePosition();
        // view bobbing is held still while tracers are on, see BobMixin
        Vec3 tracerStart = tracerStart(client);

        List<String> customs = customs();
        java.util.Set<Entity> done = new java.util.HashSet<>();
        for (Entity found : client.level.entitiesForRendering()) {
            if (seen >= MAX_DRAWN) {
                break;
            }
            Entity e = found;
            if (e == player || !e.isAlive() || !(e instanceof LivingEntity)) {
                continue;
            }
            Integer rgbObj = picks.get(id(e.getType()));
            String nameLabel = null;
            // custom targets match a mob's own name (its name tag), never its type: a "Crypt Lurker" is not a "Zombie"
            if (rgbObj == null && !customs.isEmpty() && e.hasCustomName() && e.distanceToSqr(eye) <= rangeSq) {
                String key = customMatch(customs, e.getName().getString());
                if (key != null) {
                    rgbObj = picks.get(key);
                    if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) {
                        nameLabel = e.getName().getString();
                        e = mobUnder(client, e, player);
                    }
                }
            }
            if (rgbObj == null || e == null || !done.add(e)) {
                continue;
            }
            if (v.mobEspHideInvisible && e.isInvisible()) {
                continue;
            }
            if (e.distanceToSqr(eye) > rangeSq) {
                continue;
            }
            seen++;
            drawEntity(e, alphaOf(rgbObj) << 24 | rgbObj & 0xFFFFFF, v.mobEspThroughWalls, v.mobEspTracers, v.mobEspLabels, v.mobEspFill,
                v.mobEspFillAlpha, v.mobEspLineWidth, nameLabel, eye, tracerStart);
        }
    }

    /** Where tracers start: the crosshair, from the camera itself (smooth between ticks). */
    public static Vec3 tracerStart(Minecraft client) {
        net.minecraft.client.Camera cam = client.gameRenderer.mainCamera();
        org.joml.Vector3fc fwd = cam.forwardVector();
        return cam.position().add(fwd.x() * 0.5, fwd.y() * 0.5, fwd.z() * 0.5);
    }

    /** One ESP box (plus optional tracer and name) around {@code e}; shared by Mob ESP and Dungeon ESP. */
    public static void drawEntity(Entity e, int argb, boolean throughWalls, boolean tracers, boolean labels, boolean fill, int fillAlpha,
        float lineWidth, String nameLabel, Vec3 eye, Vec3 tracerStart) {
        int rgb = argb & 0xFFFFFF;
        int alpha = argb >>> 24;
        int border = alpha << 24 | rgb;
        float width = Math.max(0.5F, lineWidth);
        int fillA = Math.max(0, Math.min(255, fillAlpha)) * alpha / 255;
        GizmoStyle style = fill && fillA > 0 ? GizmoStyle.strokeAndFill(border, width, fillA << 24 | rgb) : GizmoStyle.stroke(border, width);
        // drawn every frame: slide the box from last tick's position to this tick's so it moves smoothly
        Vec3 now = e.position();
        Vec3 at = e.getPosition(partial);
        AABB box = e.getBoundingBox().move(at.x - now.x, at.y - now.y, at.z - now.z).inflate(0.05);
        onTop(Gizmos.cuboid(box, style), throughWalls);
        if (tracers) {
            onTop(Gizmos.line(tracerStart, box.getCenter(), border, Math.max(0.5F, width * 0.75F)), throughWalls);
        }
        if (labels) {
            String shownName = nameLabel != null ? net.minecraft.ChatFormatting.stripFormatting(nameLabel) : e.getName().getString();
            String label = String.format(Locale.ROOT, "%s %.0fm", shownName, Math.sqrt(e.distanceToSqr(eye)));
            onTop(
                Gizmos.billboardText(label, new Vec3(box.getCenter().x, box.maxY + 0.4, box.getCenter().z), Style.forColorAndCentered(border).withScale(0.5F)),
                throughWalls
            );
        }
    }

    private static void onTop(GizmoProperties gizmo, boolean throughWalls) {
        if (throughWalls) {
            gizmo.setAlwaysOnTop();
        }
    }

    /** Set by /ry esp: the picker opens next tick (the chat box is still closing right now). */
    public static volatile boolean openNow;

    /** /ry esp opens the picker, /ry esp on|off|toggle switches it. */
    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
        return ClientCommands.literal(name)
            .executes(c -> {
                openNow = true;
                return 1;
            })
            .then(ClientCommands.literal("on").executes(c -> set(true)))
            .then(ClientCommands.literal("off").executes(c -> set(false)))
            .then(ClientCommands.literal("toggle").executes(c -> {
                MacroConfig.VisualsCfg v = cfg();
                return set(v == null || !v.mobEsp);
            }));
    }

    private static int set(boolean on) {
        MacroConfig.VisualsCfg v = cfg();
        if (v != null) {
            v.mobEsp = on;
            RyClient.config().save();
            AltarMacro.say(Minecraft.getInstance(), on ? ChatFormatting.GREEN : ChatFormatting.GRAY,
                "Mob ESP " + (on ? "on" : "off") + (on && v.mobEspMobs.isEmpty() ? " (no mobs picked yet: /ry esp)" : "") + ".");
        }
        return 1;
    }

    /** Mobs boxed on the last tick. */
    public static int count() {
        return seen;
    }
}
