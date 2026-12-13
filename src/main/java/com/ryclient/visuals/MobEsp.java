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
        Vec3 tracerStart = eye.add(player.getViewVector(1.0F).scale(0.5));

        for (Entity e : client.level.entitiesForRendering()) {
            if (seen >= MAX_DRAWN) {
                break;
            }
            if (e == player || !e.isAlive() || !(e instanceof LivingEntity)) {
                continue;
            }
            if (v.mobEspHideInvisible && e.isInvisible()) {
                continue;
            }
            Integer rgbObj = picks.get(id(e.getType()));
            if (rgbObj == null || e.distanceToSqr(eye) > rangeSq) {
                continue;
            }
            seen++;
            int rgb = rgbObj & 0xFFFFFF;
            int border = 0xFF000000 | rgb;
            GizmoStyle style = v.mobEspFill ? GizmoStyle.strokeAndFill(border, 2.0F, 0x40000000 | rgb) : GizmoStyle.stroke(border, 2.0F);
            AABB box = e.getBoundingBox().inflate(0.05);
            onTop(Gizmos.cuboid(box, style), v.mobEspThroughWalls);
            if (v.mobEspTracers) {
                onTop(Gizmos.line(tracerStart, box.getCenter(), border, 1.5F), v.mobEspThroughWalls);
            }
            if (v.mobEspLabels) {
                String label = String.format(Locale.ROOT, "%s %.0fm", e.getName().getString(), Math.sqrt(e.distanceToSqr(eye)));
                onTop(
                    Gizmos.billboardText(label, new Vec3(box.getCenter().x, box.maxY + 0.4, box.getCenter().z), Style.forColorAndCentered(border).withScale(0.5F)),
                    v.mobEspThroughWalls
                );
            }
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
