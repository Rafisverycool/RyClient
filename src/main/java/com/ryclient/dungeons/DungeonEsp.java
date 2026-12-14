package com.ryclient.dungeons;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.visuals.MobEsp;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/**
 * Dungeon ESP: boxes star mobs (a ✯ in their floating name tag) and Fels, each in its own colour and opacity, with the
 * same options as Mob ESP (through walls, tracers, names, fill, line width, range).
 */
public final class DungeonEsp {
    private static final String STAR = "\u272F";
    private static final int MAX_DRAWN = 200;

    private DungeonEsp() {
    }

    private static MacroConfig.DungeonsCfg cfg() {
        MacroConfig c = RyClient.config();
        return c == null ? null : c.dungeons;
    }

    public static boolean enabled() {
        MacroConfig.DungeonsCfg d = cfg();
        return d != null && (d.starEsp || d.felEsp) && RyClient.config().moduleOn("DUNGEONS");
    }

    public static boolean tracersOn() {
        MacroConfig.DungeonsCfg d = cfg();
        return d != null && d.dEspTracers && enabled();
    }

    public static void draw() {
        if (!enabled()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            return;
        }
        MacroConfig.DungeonsCfg d = cfg();
        Vec3 eye = player.getEyePosition();
        Vec3 tracerStart = MobEsp.tracerStart(client);
        double rangeSq = (double) d.dEspRange * d.dEspRange;
        Set<Entity> done = new HashSet<>();
        int drawn = 0;
        for (Entity stand : client.level.entitiesForRendering()) {
            if (drawn >= MAX_DRAWN) {
                break;
            }
            if (!(stand instanceof ArmorStand) || !stand.hasCustomName() || stand.distanceToSqr(eye) > rangeSq) {
                continue;
            }
            String raw = stand.getName().getString();
            String name = ChatFormatting.stripFormatting(raw);
            if (name == null) {
                continue;
            }
            boolean fel = d.felEsp && name.contains("Fel");
            boolean star = d.starEsp && name.contains(STAR);
            if (!fel && !star) {
                continue;
            }
            LivingEntity mob = MobEsp.mobUnder(client, stand, player);
            if (mob == null || !done.add(mob)) {
                continue;
            }
            int argb = withAlpha(fel ? d.felColor : d.starColor);
            MobEsp.drawEntity(mob, argb, d.dEspWalls, d.dEspTracers, d.dEspNames, d.dEspFill, d.dEspFillAlpha, d.dEspLine, raw, eye, tracerStart);
            drawn++;
        }
    }

    private static int withAlpha(int argb) {
        return argb >>> 24 == 0 ? 0xFF000000 | argb : argb;
    }
}
