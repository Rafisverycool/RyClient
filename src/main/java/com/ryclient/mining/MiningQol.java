package com.ryclient.mining;

import com.ryclient.RyClient;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.data.Sheet;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.pathfinding.Routes;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Mining QoL, for when you mine yourself (not the Mining macro).
 * Auto mine: holds left click while your crosshair is on a whitelisted block. It never turns your camera.
 * Auto ability: 0.5-1.5 s (your range) after your pickaxe ability is off cooldown, it lets go of left click,
 * right-clicks the pickaxe, then presses left click again if you (or auto mine) were mining.
 */
public final class MiningQol {
    private MiningQol() {
    }

    /** Ready-made whitelists for the dropdown; the last one is "Custom" (your own list, untouched). */
    /** Ready-made whitelists (data/mining_presets.csv); the last entry is "Custom" (your own list, untouched). */
    public static final String[] PRESETS = java.util.stream.Stream.concat(java.util.Arrays.stream(com.ryclient.core.data.Sheet.column("mining_presets", 0)), java.util.stream.Stream.of("Custom")).toArray(String[]::new);
    private static final String[][] PRESET_BLOCKS = com.ryclient.core.data.Sheet.lists("mining_presets", 1);

    private static final Pattern AVAILABLE = Pattern.compile("^([A-Za-z' ]+) is now available!");
    private static final Pattern USED = Pattern.compile("^You used your ([A-Za-z' ]+?) Pickaxe Ability!");
    private static final Pattern COOLDOWN = Pattern.compile("(?:on cooldown for|cooldown for) (\\d+)s");

    // auto mine
    private static boolean holding;
    private static boolean physicalLeft;

    // auto ability: readyAt 0 = unknown (try once when you start mining), -1 = waiting for "is now available"
    private static long readyAt;
    private static long fireAt;
    private static int step;
    private static int stepTicks;
    private static boolean resume;
    private static String abilityName = "";
    private static String status = "";

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static String status() {
        return status;
    }

    public static String ability() {
        return abilityName.isEmpty() ? "Pickaxe ability" : abilityName;
    }

    public static boolean abilityReady() {
        return readyAt >= 0 && System.currentTimeMillis() >= readyAt;
    }

    public static int presetCount(int i) {
        return i >= 0 && i < PRESET_BLOCKS.length ? PRESET_BLOCKS[i].length : 0;
    }

    /** Fills the whitelist from a preset (the "Custom" entry leaves your list alone). */
    public static void applyPreset(int i) {
        ModConfig.Mining c = cfg();
        c.qolPreset = i;
        if (i >= 0 && i < PRESET_BLOCKS.length) {
            c.qolBlocks.clear();
            for (String id : PRESET_BLOCKS[i]) {
                if (BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.parse(id))) {
                    c.qolBlocks.add(id);
                }
            }
        }
    }

    /** From the mouse mixin: the real state of your left mouse button. */
    public static void onButton(int button, int action) {
        if (button == 0) {
            physicalLeft = action != 0;
            if (action == 0 && holding) {
                holding = false;
            }
        }
    }

    public static void onChat(String raw) {
        String s = raw.trim();
        long now = System.currentTimeMillis();
        Matcher m = USED.matcher(s);
        if (m.find()) {
            abilityName = m.group(1).trim();
            readyAt = -1;
            return;
        }
        m = AVAILABLE.matcher(s);
        if (m.find() && !s.contains(":")) {
            abilityName = m.group(1).trim();
            readyAt = now;
            return;
        }
        if (s.contains("cooldown")) {
            m = COOLDOWN.matcher(s);
            if (m.find()) {
                readyAt = now + Integer.parseInt(m.group(1)) * 1000L + 300;
            }
        }
    }

    private static boolean whitelisted(Minecraft mc, BlockHitResult hit, List<String> list) {
        if (list == null || list.isEmpty()) {
            return false;
        }
        Block b = mc.level.getBlockState(hit.getBlockPos()).getBlock();
        String id = BuiltInRegistries.BLOCK.getKey(b).toString();
        return list.contains(id);
    }

    private static boolean miningTool(ItemStack st) {
        if (st.isEmpty()) {
            return false;
        }
        String n = InventoryHelper.name(st).toLowerCase(Locale.ROOT);
        String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
        return n.contains("pickaxe") || n.contains("drill") || n.contains("gauntlet") || n.contains("pickonimbus")
            || id.endsWith("_pickaxe") || id.equals("prismarine_shard");
    }

    private static void attack(Minecraft mc, boolean down) {
        mc.options.keyAttack.setDown(down);
    }

    private static void releaseOurs(Minecraft mc) {
        if (holding) {
            holding = false;
            if (!physicalLeft) {
                attack(mc, false);
            }
        }
    }

    public static void stop(Minecraft mc) {
        releaseOurs(mc);
        step = 0;
        status = "";
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        MacroConfig mc2 = RyClient.config();
        ModConfig.Mining c = cfg();
        boolean moduleOn = mc2 == null || mc2.moduleOn("MINING");
        if (p == null || mc.level == null || !moduleOn || Miner.running() || Commissions.running() || Routes.running()) {
            if (step != 0 || holding) {
                stop(mc);
            }
            return;
        }

        boolean screen = mc.gui.screen() != null;

        // ---- auto ability (runs its own little sequence; auto mine waits while it does)
        if (step != 0) {
            abilityStep(mc, p);
            return;
        }

        // ---- auto mine
        boolean onBlock = false;
        if (c.qolAutoMine && !screen && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            onBlock = whitelisted(mc, (BlockHitResult) mc.hitResult, c.qolBlocks);
        }
        if (onBlock) {
            if (!holding || !mc.options.keyAttack.isDown()) {
                holding = true;
                attack(mc, true);
            }
            status = "Auto mining";
        } else if (holding) {
            releaseOurs(mc);
            status = "";
        }

        // ---- auto ability: only while you are mining with a pickaxe / drill
        boolean mining = !screen && mc.options.keyAttack.isDown() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK;
        if (c.qolAutoAbility && mining && miningTool(p.getMainHandItem())) {
            long now = System.currentTimeMillis();
            if (readyAt >= 0 && now >= readyAt) {
                if (fireAt == 0) {
                    int lo = Math.max(0, Math.min(c.qolAbilityMin, c.qolAbilityMax));
                    int hi = Math.max(lo, Math.max(c.qolAbilityMin, c.qolAbilityMax));
                    fireAt = Math.max(now, readyAt) + lo + ThreadLocalRandom.current().nextInt(hi - lo + 1);
                } else if (now >= fireAt) {
                    fireAt = 0;
                    resume = holding || physicalLeft;
                    step = 1;
                    stepTicks = 0;
                    status = "Using " + ability();
                    abilityStep(mc, p);
                }
            }
        } else if (!c.qolAutoAbility) {
            fireAt = 0;
        }
    }

    /** Let go of left click, wait, right-click, wait, press left click again. */
    private static void abilityStep(Minecraft mc, LocalPlayer p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        stepTicks++;
        switch (step) {
            case 1 -> {
                attack(mc, false);
                step = 2;
                stepTicks = 0;
            }
            case 2 -> {
                attack(mc, false);
                if (stepTicks >= 3 + r.nextInt(3)) {
                    PlayerActions.useHeldItem(mc, p);
                    readyAt = System.currentTimeMillis() + 60000L; // no chat reply: try again in a minute
                    step = 3;
                    stepTicks = 0;
                }
            }
            case 3 -> {
                if (stepTicks >= 3 + r.nextInt(3)) {
                    boolean again = resume && (physicalLeft || cfg().qolAutoMine);
                    attack(mc, again);
                    holding = again && !physicalLeft;
                    step = 0;
                    status = "";
                }
            }
            default -> step = 0;
        }
    }
}
