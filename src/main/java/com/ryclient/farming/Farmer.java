package com.ryclient.farming;

import com.mojang.blaze3d.platform.InputConstants;
import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.rotation.Rotator;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;

/**
 * Farming macro: walks the rows of a SkyBlock garden plot while holding left click, switching direction when you
 * stop moving (end of a row).
 *
 * Ported from aether by mizly (https://github.com/mizly/aether), GPL-3.0: the farm patterns, their default
 * angles and the stall-based lane switching come from its AbstractFarmingMacro and the macros under
 * dev.aether.macro.farming. Thanks to mizly and the aether contributors.
 */
public final class Farmer {
    private Farmer() {
    }

    public static final String CREDIT = "Farming patterns ported from aether by mizly (github.com/mizly/aether, GPL-3.0).";

    enum State { NONE, LEFT, RIGHT, FORWARD, BACKWARD, SWITCHING_LANE }

    /** One farm layout: its row cycle, default pitch / yaw offset from the nearest cardinal, and key overrides. */
    public record Pattern(String name, String desc, float pitch, float yawOffset, double epsilon) {
    }

    public static final Pattern[] PATTERNS = {
        new Pattern("S-shape (crops)", "A / D rows with a W lane switch. Wheat, carrot, potato, nether wart...", 5f, 0f, 0.02),
        new Pattern("A / D rows", "Left and right only, no lane switch (vertical farms).", -3f, 0f, 0.005),
        new Pattern("W / S rows", "Forward and back rows (melon, pumpkin).", -3f, -16.83f, 0.005),
        new Pattern("Sugar cane (S-shape)", "Alternating A and S rows at a 45 degree angle.", 0f, 45f, 0.005),
        new Pattern("Cocoa beans", "Forward row, right lane, back row, right lane.", -75f, 0f, 0.02),
        new Pattern("Mushroom (SDS)", "A, then S, then S + D rows, angled 16 degrees.", 5.5f, -16f, 0.005),
    };

    private static boolean running;
    static long crops;

    /** Crops broken while farming (all sessions). */
    public static long crops() {
        return crops;
    }
    private static boolean keyWas;
    private static State state = State.NONE;
    private static State[] cycle = {};
    private static int index;
    private static int grace;
    private static boolean waiting;
    private static int stalled;
    private static double lastX;
    private static double lastZ;
    private static float yaw;
    private static float pitch;
    private static boolean aimed;
    private static long startedAt;
    private static int switches;
    private static String status = "Off";

    static ModConfig.Farming cfg() {
        return ModConfig.get().farm;
    }

    public static boolean running() {
        return running;
    }

    public static String status() {
        return status;
    }

    public static int switches() {
        return switches;
    }

    public static long since() {
        return startedAt;
    }

    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> command(String name) {
        return net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal(name)
            .executes(x -> { toggle(Minecraft.getInstance()); return 1; })
            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("start").executes(x -> { start(Minecraft.getInstance()); return 1; }))
            .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("stop").executes(x -> { stop(Minecraft.getInstance(), "Stopped."); return 1; }));
    }

    public static void toggle(Minecraft mc) {
        if (running) {
            stop(mc, "Stopped.");
        } else {
            start(mc);
        }
    }

    public static void start(Minecraft mc) {
        if (mc.player == null || mc.level == null || running) {
            return;
        }
        if (!RyClient.config().moduleOn("FARMING")) {
            say(mc, ChatFormatting.RED, "the Farming module is off (Modules page).");
            return;
        }
        ModConfig.Farming c = cfg();
        int p = Math.clamp(c.pattern, 0, PATTERNS.length - 1);
        Pattern pat = PATTERNS[p];
        cycle = cycleFor(p, c);
        index = 0;
        state = State.NONE;
        grace = 0;
        waiting = false;
        stalled = 0;
        switches = 0;

        if (c.detectTool && !FarmGear.holdTool(mc.player)) {
            say(mc, ChatFormatting.YELLOW, "no farming tool (hoe, dicer, knife, chopper...) in your hotbar; farming with what you hold.");
        }
        startPos = mc.player.position();
        paused = false;
        FarmFailsafes.reset();

        float nearest = Math.round(Mth.wrapDegrees(mc.player.getYRot()) / 90f) * 90f;
        float offset = p == 5 && c.mushroomReverse ? -pat.yawOffset() : pat.yawOffset();
        yaw = c.customYaw ? c.yaw + jitter(c.yawHuman) : Mth.wrapDegrees(nearest + offset);
        pitch = c.customPitch ? c.pitch + jitter(c.pitchHuman) : pat.pitch();
        mat = c.useMousemat ? FarmGear.mousemat(mc.player) : null;
        if (mat != null) {
            // the mousemat's saved angle is the farming angle; clicking it snaps you there
            yaw = mat.yaw();
            pitch = mat.pitch();
            matTicks = 0;
        } else {
            Rotator.lookAt(yaw, pitch);
        }
        aimed = false;

        running = true;
        startedAt = System.currentTimeMillis();
        status = "Turning";
        say(mc, ChatFormatting.GREEN, pat.name() + " started.");
    }

    public static void stop(Minecraft mc, String why) {
        if (!running) {
            return;
        }
        running = false;
        paused = false;
        mat = null;
        state = State.NONE;
        status = "Off";
        release(mc);
        Rotator.settle();
        if (why != null) {
            say(mc, ChatFormatting.GRAY, why + " (" + switches + " row switches)");
        }
    }

    private static float jitter(float amount) {
        return amount <= 0 ? 0 : (float) ((ThreadLocalRandom.current().nextDouble() - 0.5) * 2.0 * amount);
    }

    private static State[] cycleFor(int p, ModConfig.Farming c) {
        return switch (p) {
            case 0 -> c.holdForward
                ? new State[]{State.LEFT, State.RIGHT}
                : new State[]{State.LEFT, State.SWITCHING_LANE, State.RIGHT, State.SWITCHING_LANE};
            case 1 -> new State[]{State.LEFT, State.RIGHT};
            case 2 -> new State[]{State.FORWARD, State.BACKWARD};
            case 3 -> new State[]{State.LEFT, State.BACKWARD};
            case 4 -> new State[]{State.FORWARD, State.SWITCHING_LANE, State.BACKWARD, State.SWITCHING_LANE};
            default -> c.mushroomReverse
                ? new State[]{State.RIGHT, State.BACKWARD, State.LEFT}
                : new State[]{State.LEFT, State.BACKWARD, State.RIGHT};
        };
    }

    public static void tick(Minecraft mc) {
        ModConfig.Farming c = cfg();
        boolean free = mc.gui.screen() == null && mc.player != null;
        boolean down = c.toggleKey >= 0 && InputConstants.isKeyDown(c.toggleKey);
        if (free && down && !keyWas) {
            toggle(mc);
        }
        keyWas = down;
        if (!running) {
            return;
        }
        if (mc.player == null || mc.level == null) {
            stop(mc, null);
            return;
        }
        if (mc.gui.screen() != null) {
            // a menu is open: let go of everything until it closes
            release(mc);
            status = "Paused (menu open)";
            return;
        }
        // you grabbed the mouse or pressed a key: hand control back (half a second of grace for the start turn)
        if (System.currentTimeMillis() - startedAt > 500L && com.ryclient.core.UserInput.last() > startedAt + 500L) {
            stop(mc, "You moved, stopped.");
            return;
        }
        if (paused) {
            status = "Paused (" + pauseWhy + ")";
            return;
        }
        if (mat != null && !aimed) {
            if (!mousematStep(mc)) {
                return;
            }
        }
        if (!aimed) {
            if (Rotator.busy()) {
                hold(mc, false, false, false, false, true, false);
                return;
            }
            aimed = true;
            resetMovement(mc);
        }
        if (mc.player.getAbilities().flying) {
            hold(mc, false, false, false, false, false, true);
            status = "Landing";
            return;
        }
        update(mc);
        apply(mc);
        if (FarmFailsafes.tick(mc)) {
            return;
        }
    }

    // ---- squeaky mousemat ----------------------------------------------------------------------------------------

    private static FarmGear.Mousemat mat;
    private static int matTicks;
    private static int matTries;

    /** Select the mousemat, click it, wait for the camera to land on its angle, then back to the tool. True when done. */
    private static boolean mousematStep(Minecraft mc) {
        hold(mc, false, false, false, false, false, false);
        status = "Using Squeaky Mousemat";
        matTicks++;
        if (mat.matches(mc.player, 2f)) {
            FarmGear.holdTool(mc.player);
            mat = null;
            matTries = 0;
            aimed = true;
            resetMovement(mc);
            return true;
        }
        if (matTicks == 1) {
            com.ryclient.fish.player.PlayerActions.selectSlot(mc.player, mat.slot());
        } else if (matTicks == 5 + ThreadLocalRandom.current().nextInt(3)) {
            FarmGear.click(mc);
        } else if (matTicks > 70) {
            // didn't snap (cooldown?): try twice more, then turn there ourselves
            if (++matTries >= 3) {
                FarmGear.holdTool(mc.player);
                Rotator.lookAt(mat.yaw(), mat.pitch());
                mat = null;
                matTries = 0;
                return true;
            }
            matTicks = 0;
        }
        return false;
    }

    // ---- pausing for other macros (pest destroyer) ---------------------------------------------------------------

    private static boolean paused;
    private static String pauseWhy = "";
    private static net.minecraft.world.phys.Vec3 startPos;

    public static boolean paused() {
        return paused;
    }

    public static net.minecraft.world.phys.Vec3 startPos() {
        return startPos;
    }

    /** Lets go of every key and waits; another macro has the player. */
    public static void pause(Minecraft mc, String why) {
        if (running && !paused) {
            paused = true;
            pauseWhy = why;
            release(mc);
        }
    }

    /** Back to farming: turn to the farming angle again (with the mousemat if there is one). */
    public static void resume(Minecraft mc) {
        if (!running || !paused || mc.player == null) {
            return;
        }
        paused = false;
        ModConfig.Farming c = cfg();
        FarmGear.holdTool(mc.player);
        mat = c.useMousemat ? FarmGear.mousemat(mc.player) : null;
        if (mat != null) {
            matTicks = 0;
        } else {
            Rotator.lookAt(yaw, pitch);
        }
        aimed = false;
        state = State.NONE;
        startedAt = System.currentTimeMillis();
        FarmFailsafes.reset();
    }

    /** True while the macro is walking a row and holding left click (what the farming failsafes watch). */
    public static boolean farming() {
        return running && !paused && aimed && !waiting && state != State.NONE;
    }

    private static void resetMovement(Minecraft mc) {
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        stalled = 0;
    }

    /** aether's state cycle: move to the next row once you stop making horizontal progress. */
    private static void update(Minecraft mc) {
        ModConfig.Farming c = cfg();
        Pattern pat = PATTERNS[Math.clamp(c.pattern, 0, PATTERNS.length - 1)];
        if (state == State.NONE) {
            set(cycle[index]);
            grace = 10;
            resetMovement(mc);
            return;
        }
        if (FarmFailsafes.touchingPlaced()) {
            // a placed block is touching you: don't switch rows into it (the failsafe decides)
            waiting = false;
            grace = 0;
            resetMovement(mc);
            return;
        }
        if (grace > 0) {
            grace--;
            resetMovement(mc);
            if (waiting && grace == 0) {
                waiting = false;
                next();
                grace = 10;
                resetMovement(mc);
            }
            return;
        }
        double dx = mc.player.getX() - lastX;
        double dz = mc.player.getZ() - lastZ;
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        if (dx * dx + dz * dz >= pat.epsilon() * pat.epsilon()) {
            stalled = 0;
            return;
        }
        if (++stalled < 2) {
            return;
        }
        stalled = 0;
        int lo = Math.min(c.switchDelayMin, c.switchDelayMax);
        int hi = Math.max(c.switchDelayMin, c.switchDelayMax);
        int ms = lo + (hi > lo ? ThreadLocalRandom.current().nextInt(hi - lo + 1) : 0);
        int ticks = (ms + 25) / 50;
        if (ticks > 0) {
            waiting = true;
            grace = ticks;
            status = "Row end, waiting";
            return;
        }
        next();
        grace = 10;
        resetMovement(mc);
    }

    private static void next() {
        index = (index + 1) % cycle.length;
        set(cycle[index]);
        switches++;
    }

    private static void set(State s) {
        state = s;
        status = switch (s) {
            case LEFT -> "Left row";
            case RIGHT -> "Right row";
            case FORWARD -> "Forward row";
            case BACKWARD -> "Back row";
            case SWITCHING_LANE -> "Switching lane";
            case NONE -> "Starting";
        };
    }

    private static void apply(Minecraft mc) {
        if (waiting) {
            hold(mc, false, false, false, false, true, false);
            return;
        }
        ModConfig.Farming c = cfg();
        int p = Math.clamp(c.pattern, 0, PATTERNS.length - 1);
        boolean l = false, r = false, f = false, b = false;
        switch (state) {
            case LEFT -> {
                l = true;
                f = p == 0 && c.holdForward;
                b = p == 5 && c.mushroomReverse;
            }
            case RIGHT -> {
                r = true;
                f = p == 0 && c.holdForward;
                b = p == 5 && !c.mushroomReverse;
            }
            case FORWARD -> f = true;
            case BACKWARD -> b = true;
            case SWITCHING_LANE -> {
                if (p == 4) {
                    r = true;
                } else {
                    f = true;
                }
            }
            default -> {
            }
        }
        hold(mc, l, r, f, b, true, false);
    }

    private static void hold(Minecraft mc, boolean left, boolean right, boolean fwd, boolean back, boolean attack, boolean sneak) {
        Options o = mc.options;
        o.keyLeft.setDown(left);
        o.keyRight.setDown(right);
        o.keyUp.setDown(fwd);
        o.keyDown.setDown(back);
        o.keyShift.setDown(sneak);
        o.keySprint.setDown(false);
        o.keyJump.setDown(false);
        o.keyAttack.setDown(attack);
    }

    private static void release(Minecraft mc) {
        hold(mc, false, false, false, false, false, false);
    }

    static void say(Minecraft mc, ChatFormatting color, String msg) {
        AltarMacro.say(mc, color, "Farming: " + msg);
    }
}
