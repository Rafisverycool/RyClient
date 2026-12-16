package com.ryclient.misc;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.rotation.Rotator;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Carnival shootout (Carnival Cowboy): while you hold the dart gun it picks the best target and shoots it with
 * humanized aim. Diamond-armoured zombies first, then lit redstone lamps, then gold, iron and leather zombies.
 * Moving zombies are led by how far away they are plus your ping. Counts tokens earned per hour.
 * RyClient's own take on the carnival macro (aether by mizly does one too); no fixed lamp list, it scans for lit lamps.
 */
public final class Carnival {
    private Carnival() {
    }

    private static final Pattern TOKENS = Pattern.compile("You earned ([\\d,]+) Carnival Tokens?!", Pattern.CASE_INSENSITIVE);

    private static Vec3 aim;
    private static long aimAt;
    private static long nextShot;
    private static long tokens;
    private static long since;
    private static int scan;

    static ModConfig.CarnivalCfg cfg() {
        return ModConfig.get().carnival;
    }

    public static long tokens() {
        return tokens;
    }

    public static long tokensPerHour() {
        long ms = System.currentTimeMillis() - since;
        return since == 0 || ms < 60_000 ? 0 : tokens * 3_600_000L / ms;
    }

    public static void onChat(String raw) {
        Matcher m = TOKENS.matcher(ChatFormatting.stripFormatting(raw));
        if (m.find()) {
            if (since == 0) {
                since = System.currentTimeMillis();
            }
            tokens += Long.parseLong(m.group(1).replace(",", ""));
        }
    }

    private static boolean holdingDart(LocalPlayer p) {
        return InventoryHelper.name(p.getMainHandItem()).toLowerCase(Locale.ROOT).contains("dart");
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!cfg().on || p == null || mc.level == null || mc.gui.screen() != null || !holdingDart(p)) {
            aim = null;
            return;
        }
        long now = System.currentTimeMillis();
        if (aim != null) {
            // shoot once the camera is on it; give up on a target after a second
            if (Rotator.near(1.6f)) {
                PlayerActions.useHeldItem(mc, p);
                int lo = Math.max(60, cfg().shotDelayMin);
                nextShot = now + lo + ThreadLocalRandom.current().nextInt(Math.max(1, cfg().shotDelayMax - lo + 1));
                aim = null;
            } else if (now - aimAt > 1000) {
                aim = null;
            }
            return;
        }
        if (now < nextShot) {
            return;
        }
        Vec3 t = pick(mc, p);
        if (t != null) {
            aim = t;
            aimAt = now;
            float[] a = Rotator.anglesTo(p.getEyePosition(), t);
            Rotator.lookAt(a[0], a[1]);
        }
    }

    /** Best target right now: diamond zombie, lit lamp, gold, iron, leather. */
    private static Vec3 pick(Minecraft mc, LocalPlayer p) {
        Vec3 best = null;
        int bestRank = 99;
        double bestD = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Zombie z) || !z.isAlive() || z.distanceToSqr(p) > 48 * 48) {
                continue;
            }
            String armour = z.getItemBySlot(EquipmentSlot.CHEST).getHoverName().getString().toLowerCase(Locale.ROOT);
            int rank = armour.contains("diamond") ? 0 : armour.contains("gold") ? 2 : armour.contains("iron") ? 3 : armour.contains("leather") ? 4 : 99;
            double d = z.distanceToSqr(p);
            if (rank < bestRank || rank == bestRank && d < bestD) {
                best = lead(mc, z, p);
                bestRank = rank;
                bestD = d;
            }
        }
        if (bestRank > 1) {
            Vec3 lamp = litLamp(mc, p);
            if (lamp != null) {
                return lamp;
            }
        }
        return best;
    }

    private static Vec3 litLamp(Minecraft mc, LocalPlayer p) {
        BlockPos c = p.blockPosition();
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-30, -6, -30), c.offset(30, 10, 30))) {
            BlockState s = mc.level.getBlockState(pos);
            if (s.is(Blocks.REDSTONE_LAMP) && s.hasProperty(BlockStateProperties.LIT) && s.getValue(BlockStateProperties.LIT)) {
                Vec3 v = new Vec3(pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5);
                double d = v.distanceToSqr(p.getEyePosition());
                if (d < bestD) {
                    best = v;
                    bestD = d;
                }
            }
        }
        return best;
    }

    private static Vec3 lead(Minecraft mc, Zombie z, LocalPlayer p) {
        double dist = Math.sqrt(z.distanceToSqr(p));
        int ping = 0;
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
        if (info != null) {
            ping = info.getLatency();
        }
        double ticks = Mth.clamp(dist / 6.0, 1.0, 12.0) + Math.max(0, ping) / 50.0;
        Vec3 v = z.getDeltaMovement();
        return new Vec3(z.getX() + v.x * ticks, z.getEyeY(), z.getZ() + v.z * ticks);
    }

    public static void toggle(Minecraft mc) {
        cfg().on = !cfg().on;
        ModConfig.get().save();
        AltarMacro.say(mc, cfg().on ? ChatFormatting.GREEN : ChatFormatting.GRAY,
            "Carnival shootout " + (cfg().on ? "on: hold the dart gun." : "off."));
    }
}
