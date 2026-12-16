package com.ryclient.farming;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.player.PlayerActions;
import com.ryclient.pathfinding.GoTo;
import com.ryclient.rotation.Rotator;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bedrock plot maker (beta): digs a superflat garden plot down to bedrock with the Builder's Ruler.
 *  1. DROP: stand one block in from the south-west corner, look straight down, sneak + hold right click with the
 *     ruler: it drills a hole to bedrock.
 *  2. EAST: at bedrock, face north (looking up at the wall) and hold the ruler: each use removes the line of blocks
 *     running north across the plot. Step one block east, repeat, to the east edge.
 *  3. WEST: face north looking down and clear the remaining row on the way back west.
 *  4. EDGES: golden shovel along the south, west and north walls for what the ruler left.
 * Plot grid, stand point and angles from aether's Bedrock Plot Maker (github.com/mizly/aether, by mizly), tuned there
 * on real plots. Movement (GoTo), aiming (Rotator) and the state machine are RyClient's.
 */
public final class PlotMaker {
    private PlotMaker() {
    }

    private static final int SIZE = 96;
    private static final int OFFSET = 48;
    /** Top of the superflat dirt is y 70; you stand on it at 71. Bedrock: you stand at 67. */
    private static final int SURFACE_Y = 71;
    private static final int BEDROCK_Y = 67;
    private static final int[][] LAYOUT = {
        {21, 13, 9, 14, 22},
        {15, 5, 1, 6, 16},
        {10, 2, 0, 3, 11},
        {17, 7, 4, 8, 18},
        {23, 19, 12, 20, 24},
    };
    private static final Pattern REMOVED = Pattern.compile("(?i)you removed\\s+\\d+\\s+blocks");

    enum Phase { IDLE, WALK, DROP, EAST, WEST, EDGES }

    /** Inclusive block bounds of a plot. */
    public record Plot(int number, int west, int east, int north, int south) {
        Vec3 stand() {
            return new Vec3(west + 1.5, SURFACE_Y, south - 0.5);
        }

        boolean inside(BlockPos p) {
            return p.getX() >= west && p.getX() <= east && p.getZ() >= north && p.getZ() <= south;
        }
    }

    private static Phase phase = Phase.IDLE;
    private static Plot plot;
    private static int ticks;
    private static int removed;
    private static int stepTo;
    private static int edge;
    private static String status = "Off";

    public static boolean running() {
        return phase != Phase.IDLE;
    }

    public static String status() {
        return status;
    }

    public static Plot plot() {
        return plot;
    }

    public static Plot plotFor(int n) {
        for (int row = 0; row < LAYOUT.length; row++) {
            for (int col = 0; col < LAYOUT[row].length; col++) {
                if (LAYOUT[row][col] == n) {
                    int minX = (col - 2) * SIZE - OFFSET;
                    int minZ = (row - 2) * SIZE - OFFSET;
                    return new Plot(n, minX, minX + SIZE - 1, minZ, minZ + SIZE - 1);
                }
            }
        }
        return null;
    }

    /** The plot you're standing in (0 is the barn). */
    public static Plot plotAt(LocalPlayer p) {
        int gx = Math.floorDiv(p.getBlockX() + OFFSET, SIZE) + 2;
        int gz = Math.floorDiv(p.getBlockZ() + OFFSET, SIZE) + 2;
        if (gx < 0 || gx > 4 || gz < 0 || gz > 4) {
            return null;
        }
        int n = LAYOUT[gz][gx];
        return n == 0 ? null : plotFor(n);
    }

    public static void onChat(String raw) {
        if (running() && REMOVED.matcher(ChatFormatting.stripFormatting(raw)).find()) {
            removed++;
        }
    }

    // ---- start / stop --------------------------------------------------------------------------------------------

    public static void start(Minecraft mc, int number) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || running()) {
            return;
        }
        Plot target = number > 0 ? plotFor(number) : plotAt(p);
        if (target == null) {
            say(mc, ChatFormatting.RED, "stand in the plot (or /h plotmaker start <number>).");
            return;
        }
        StringBuilder missing = new StringBuilder();
        if (slot(p, "builder's ruler") < 0) {
            missing.append(" Builder's Ruler");
        }
        if (itemSlot(p, Items.GOLDEN_SHOVEL) < 0) {
            missing.append(" Golden Shovel");
        }
        if (missing.length() > 0) {
            say(mc, ChatFormatting.RED, "put these in your hotbar:" + missing + ".");
            return;
        }
        String flat = superflat(mc, target);
        if (flat != null) {
            say(mc, ChatFormatting.RED, flat);
            return;
        }
        plot = target;
        say(mc, ChatFormatting.GREEN, "digging plot " + target.number() + " to bedrock (beta). /h plotmaker stop to stop.");
        Log.log("plot", "start plot %d x %d..%d z %d..%d", target.number(), target.west(), target.east(), target.north(), target.south());
        go(Phase.WALK);
    }

    public static void stop(Minecraft mc, String why) {
        if (!running()) {
            return;
        }
        release(mc);
        GoTo.stop(mc, null);
        Rotator.settle();
        phase = Phase.IDLE;
        status = "Off";
        if (why != null) {
            say(mc, ChatFormatting.GRAY, why);
        }
    }

    /** Every block above the dirt inside the plot must be air, and the dirt there (all loaded). */
    private static String superflat(Minecraft mc, Plot pl) {
        BlockPos.MutableBlockPos c = new BlockPos.MutableBlockPos();
        for (int x = pl.west() + 1; x < pl.east(); x += 3) {
            for (int z = pl.north() + 1; z < pl.south(); z += 3) {
                c.set(x, SURFACE_Y - 1, z);
                if (!mc.level.hasChunkAt(c)) {
                    return "the plot isn't fully loaded: stand nearer its middle.";
                }
                if (mc.level.getBlockState(c).isAir()) {
                    return "plot " + pl.number() + " isn't superflat (hole at " + x + " " + z + ").";
                }
                for (int y = SURFACE_Y; y < SURFACE_Y + 8; y++) {
                    if (!mc.level.getBlockState(c.set(x, y, z)).isAir()) {
                        return "plot " + pl.number() + " has blocks on it (" + x + " " + y + " " + z + "): clear it first.";
                    }
                }
            }
        }
        return null;
    }

    private static void go(Phase next) {
        Log.log("plot", "phase %s -> %s", phase, next);
        phase = next;
        ticks = 0;
        removed = 0;
    }

    // ---- tick ----------------------------------------------------------------------------------------------------

    public static void tick(Minecraft mc) {
        if (!running()) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            stop(mc, null);
            return;
        }
        if (mc.gui.screen() != null) {
            release(mc);
            return;
        }
        if (com.ryclient.core.UserInput.last() > System.currentTimeMillis() - 100 && ticks > 10) {
            stop(mc, "you moved, stopped.");
            return;
        }
        ticks++;
        switch (phase) {
            case WALK -> walk(mc, p);
            case DROP -> drop(mc, p);
            case EAST -> east(mc, p);
            case WEST -> west(mc, p);
            case EDGES -> edges(mc, p);
            default -> {
            }
        }
    }

    private static void walk(Minecraft mc, LocalPlayer p) {
        Vec3 s = plot.stand();
        double d = Math.hypot(p.getX() - s.x, p.getZ() - s.z);
        status = String.format(Locale.ROOT, "Walking to the corner (%.0f blocks)", d);
        if (d < 0.25 && p.onGround()) {
            GoTo.stop(mc, null);
            release(mc);
            go(Phase.DROP);
            return;
        }
        if (d < 2.5) {
            // last bit: creep onto the exact spot (GoTo stops near enough, the ruler needs the middle of the block)
            GoTo.stop(mc, null);
            creepTo(mc, p, s);
        } else if (!GoTo.running() || ticks % 100 == 1) {
            GoTo.travel(mc, BlockPos.containing(s), "walk");
        }
        if (ticks > 20 * 90) {
            stop(mc, "couldn't reach the plot corner.");
        }
    }

    private static void drop(Minecraft mc, LocalPlayer p) {
        status = "Drilling down to bedrock (y " + p.getBlockY() + ")";
        if (!hold(mc, p, "builder's ruler")) {
            return;
        }
        Vec3 s = plot.stand();
        double off = Math.hypot(p.getX() - s.x, p.getZ() - s.z);
        if (off > 0.2 && p.onGround()) {
            // fell off-centre: let go, step back onto the column
            mc.options.keyUse.setDown(false);
            creepTo(mc, p, new Vec3(s.x, p.getY(), s.z));
            return;
        }
        keys(mc, false, false, false, false, true);
        if (!face(-90f, 90f)) {
            mc.options.keyUse.setDown(false);
            return;
        }
        mc.options.keyUse.setDown(true);
        if (p.getBlockY() <= BEDROCK_Y && lookingAt(mc, p, true)) {
            mc.options.keyUse.setDown(false);
            stepTo = p.getBlockX();
            go(Phase.EAST);
        } else if (ticks > 20 * 40) {
            stop(mc, "didn't reach bedrock (stopped at y " + p.getBlockY() + ").");
        }
    }

    /** East along the south wall at bedrock: each ruler use clears the line north. */
    private static void east(Minecraft mc, LocalPlayer p) {
        int stopX = plot.east() - 1;
        status = "Clearing lines north (" + (p.getBlockX() - plot.west()) + "/" + (stopX - plot.west()) + ")";
        if (!hold(mc, p, "builder's ruler")) {
            return;
        }
        if (stepping(mc, p, 1)) {
            return;
        }
        keys(mc, false, false, true, false, true);
        if (!face(180f, -60f)) {
            mc.options.keyUse.setDown(false);
            return;
        }
        boolean onBlock = lookingAt(mc, p, false);
        mc.options.keyUse.setDown(onBlock);
        // this column is done when a removal landed and nothing's left in front, or it's been quiet a while
        if ((removed > 0 && !onBlock) || (!onBlock && ticks > 20) || ticks > 160) {
            mc.options.keyUse.setDown(false);
            if (p.getBlockX() >= stopX) {
                go(Phase.WEST);
                return;
            }
            stepTo = p.getBlockX() + 1;
            ticks = 0;
            removed = 0;
        }
    }

    /** Back west clearing the row the trench left, looking down at it. */
    private static void west(Minecraft mc, LocalPlayer p) {
        int stopX = plot.west() + 1;
        status = "Clearing the return row (" + (p.getBlockX() - stopX) + " left)";
        if (!hold(mc, p, "builder's ruler")) {
            return;
        }
        if (stepping(mc, p, -1)) {
            return;
        }
        keys(mc, false, false, false, false, true);
        if (!face(180f, 40f)) {
            mc.options.keyUse.setDown(false);
            return;
        }
        boolean onBlock = lookingAt(mc, p, false) && !lookingAt(mc, p, true);
        mc.options.keyUse.setDown(onBlock);
        if (removed > 0 || !onBlock || ticks > 160) {
            mc.options.keyUse.setDown(false);
            if (p.getBlockX() <= stopX) {
                edge = 0;
                go(Phase.EDGES);
                return;
            }
            stepTo = p.getBlockX() - 1;
            ticks = 0;
            removed = 0;
        }
    }

    /** Golden shovel along the walls: walk each edge at bedrock, breaking what's in front and above. */
    private static void edges(Minecraft mc, LocalPlayer p) {
        int s = itemSlot(p, Items.GOLDEN_SHOVEL);
        if (s < 0) {
            stop(mc, "no golden shovel.");
            return;
        }
        if (p.getInventory().getSelectedSlot() != s) {
            PlayerActions.selectSlot(p, s);
            return;
        }
        // south wall going east, then north along the east wall, west along the north wall, south along the west wall
        float[] yaws = {0f, -90f, 180f, 90f};
        String[] names = {"south", "east", "north", "west"};
        if (edge >= 4) {
            release(mc);
            phase = Phase.IDLE;
            status = "Done";
            say(mc, ChatFormatting.GREEN, "plot " + plot.number() + " dug to bedrock. Check the corners; tell me what it missed.");
            return;
        }
        status = "Shovelling the " + names[edge] + " wall";
        float wallYaw = yaws[edge];
        float walkYaw = Mth.wrapDegrees(wallYaw - 90f);
        if (!face(wallYaw, -40f)) {
            keys(mc, false, false, false, false, true);
            return;
        }
        mc.options.keyAttack.setDown(lookingAt(mc, p, false) && plot.inside(target(mc)));
        // strafe along the wall (right of facing the wall), stop at the corner
        keys(mc, false, true, false, false, true);
        boolean corner = switch (edge) {
            case 0 -> p.getBlockX() >= plot.east();
            case 1 -> p.getBlockZ() <= plot.north();
            case 2 -> p.getBlockX() <= plot.west();
            default -> p.getBlockZ() >= plot.south();
        };
        if (corner || ticks > 20 * 60) {
            mc.options.keyAttack.setDown(false);
            edge++;
            ticks = 0;
        }
    }

    // ---- helpers -------------------------------------------------------------------------------------------------

    /** Strafe one block toward stepTo (dir +1 east / -1 west) while facing north. True while still stepping. */
    private static boolean stepping(Minecraft mc, LocalPlayer p, int dir) {
        if ((dir > 0 && p.getBlockX() >= stepTo) || (dir < 0 && p.getBlockX() <= stepTo)) {
            return false;
        }
        mc.options.keyUse.setDown(false);
        // facing north: east is to the right
        keys(mc, dir < 0, dir > 0, false, false, true);
        return true;
    }

    private static void creepTo(Minecraft mc, LocalPlayer p, Vec3 s) {
        float[] a = Rotator.anglesTo(p.getEyePosition(), new Vec3(s.x, p.getEyeY(), s.z));
        float diff = Math.abs(Mth.wrapDegrees(a[0] - p.getYRot()));
        if (Rotator.goalYaw() != a[0]) {
            Rotator.lookAt(a[0], 30f);
        }
        keys(mc, false, false, diff < 30f, false, true);
    }

    private static boolean face(float yaw, float pitch) {
        LocalPlayer p = Minecraft.getInstance().player;
        boolean there = Math.abs(Mth.wrapDegrees(p.getYRot() - yaw)) < 4f && Math.abs(p.getXRot() - pitch) < 2.5f;
        if (!there && !Rotator.busy()) {
            Rotator.lookAt(yaw, pitch);
        }
        return there;
    }

    private static BlockPos target(Minecraft mc) {
        return mc.hitResult instanceof BlockHitResult b ? b.getBlockPos() : BlockPos.ZERO;
    }

    private static boolean lookingAt(Minecraft mc, LocalPlayer p, boolean bedrock) {
        if (!(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        boolean isBedrock = mc.level.getBlockState(b.getBlockPos()).is(Blocks.BEDROCK);
        return bedrock == isBedrock || (!bedrock && plot.inside(b.getBlockPos()) && !isBedrock);
    }

    private static boolean hold(Minecraft mc, LocalPlayer p, String name) {
        int s = slot(p, name);
        if (s < 0) {
            stop(mc, "lost the " + name + ".");
            return false;
        }
        if (p.getInventory().getSelectedSlot() != s) {
            mc.options.keyUse.setDown(false);
            PlayerActions.selectSlot(p, s);
            return false;
        }
        return true;
    }

    private static int slot(LocalPlayer p, String name) {
        for (int i = 0; i < 9; i++) {
            if (InventoryHelper.name(p.getInventory().getItem(i)).toLowerCase(Locale.ROOT).contains(name)) {
                return i;
            }
        }
        return -1;
    }

    private static int itemSlot(LocalPlayer p, net.minecraft.world.item.Item item) {
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getItem(i).is(item)) {
                return i;
            }
        }
        return -1;
    }

    private static void keys(Minecraft mc, boolean left, boolean right, boolean fwd, boolean back, boolean sneak) {
        Options o = mc.options;
        o.keyLeft.setDown(left);
        o.keyRight.setDown(right);
        o.keyUp.setDown(fwd);
        o.keyDown.setDown(back);
        o.keyShift.setDown(sneak);
        o.keySprint.setDown(false);
        o.keyJump.setDown(false);
    }

    private static void release(Minecraft mc) {
        keys(mc, false, false, false, false, false);
        mc.options.keyUse.setDown(false);
        mc.options.keyAttack.setDown(false);
    }

    static void say(Minecraft mc, ChatFormatting color, String msg) {
        AltarMacro.say(mc, color, "Plot maker: " + msg);
    }
}
