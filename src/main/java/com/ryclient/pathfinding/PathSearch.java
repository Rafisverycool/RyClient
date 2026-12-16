package com.ryclient.pathfinding;

import com.ryclient.pathfinding.Walker.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A* path search over blocks: which cells you can stand on, step to and their cost. */
public final class PathSearch {
    private PathSearch() {
    }

    // What a jump costs, in blocks of walking: the time it keeps you in the air. With a high jump (5 blocks up for a
    // 1 block step) that's seconds, so going round a few blocks on the flat is quicker and looks smoother.
    private static double jumpSpeed = 0.42;
    private static double gravity = 0.08;
    /** Blocks a tick while sprinting. */
    private static double pace = 0.28;
    private static final double[] jumps = new double[21];

    /** The player's jump and speed now, for what jumps cost. */
    static void pace(double jump, double grav, double blocksPerTick) {
        if (Math.abs(jump - jumpSpeed) + Math.abs(grav - gravity) + Math.abs(blocksPerTick - pace) < 1.0E-4 && jumps[0] > 0.0) {
            return;
        }
        jumpSpeed = jump;
        gravity = grav;
        pace = blocksPerTick;
        for (int i = 0; i < jumps.length; i++) {
            jumps[i] = Math.clamp(airTicks(jump, grav, i * 0.5) * blocksPerTick - 1.0, 2.5, 16.0);
        }
    }

    /** Ticks from jumping until landing on something this much higher. */
    static int airTicks(double v, double grav, double rise) {
        double y = 0.0;
        for (int t = 1; t < 200; t++) {
            y += v;
            v = (v - grav) * 0.98;
            if (v <= 0.0 && y <= rise) {
                return t;
            }
        }
        return 200;
    }

    /** Cost of a jump up this many blocks, on top of the block it moves you. */
    public static double jumpCost(double rise) {
        return 1.8 * (jumps[0] <= 0.0 ? 2.5 : jumps[(int)Math.clamp(Math.round(rise * 2.0), 0L, jumps.length - 1L)]);
    }

    /** Turning: a little for a bend, more for a sharp corner, so the straighter way wins when it's close. */
    private static double turnCost(int dx, int dz, int nx, int nz) {
        if (dx == 0 && dz == 0 || dx == nx && dz == nz) {
            return 0.0;
        }
        return dx * nx + dz * nz > 0 ? 0.35 : 0.9;
    }

    static double flat(Vec3 var0, Vec3 var1) {
        double var2 = var0.x - var1.x;
        double var4 = var0.z - var1.z;
        return Math.sqrt(var2 * var2 + var4 * var4);
    }

    static Walker.Cell cell(BlockGetter var0, Long2ObjectOpenHashMap<Walker.Cell> var1, int var2, int var3, int var4) {
        long var5 = BlockPos.asLong(var2, var3, var4);
        Walker.Cell var7 = (Walker.Cell)var1.get(var5);
        if (var7 == null) {
            BlockPos var8 = new BlockPos(var2, var3, var4);
            var1.put(var5, var7 = new Walker.Cell(var8, floor(var0, var8)));
        }

        return var7;
    }

    /** Standing here is standing on slime: a launch pad. */
    static boolean onPad(BlockGetter level, BlockPos feet) {
        return level.getBlockState(feet.below()).is(Blocks.SLIME_BLOCK);
    }

    /** On a launch pad or right next to one. */
    public static boolean byPad(BlockGetter level, BlockPos feet) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -2; dy <= 0; dy++) {
                    if (level.getBlockState(feet.offset(dx, dy, dz)).is(Blocks.SLIME_BLOCK)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // --- spots to stay away from for a moment (V5's "transient avoid") -----------------------------------------
    /** Where the walker got stuck: center -> until when. Paths through there cost a lot, so the new plan differs. */
    private static final java.util.Map<BlockPos, Long> AVOID = new java.util.concurrent.ConcurrentHashMap<>();

    /** Got stuck here: the next plans keep about 2 blocks away from this spot for a while. */
    public static void avoidAround(BlockPos at, long ms) {
        long now = System.currentTimeMillis();
        AVOID.values().removeIf(t -> t < now);
        if (AVOID.size() < 16) {
            AVOID.put(at.immutable(), now + ms);
        }
    }

    /**
     * Standing on leaves or tree logs (treetops, branches): a big cost, so paths go round on real ground. Those
     * blocks vanish when the tree is cut (it fell through a felled tree's branches into the void). Hunting (Lushlilac)
     * still walks the treetops on purpose.
     */
    private static double treetopCost(BlockGetter level, BlockPos feet) {
        if (com.ryclient.hunting.Hunter.running()) {
            return 0.0;
        }
        BlockPos under = feet.below();
        net.minecraft.world.level.block.state.BlockState st = level.getBlockState(under);
        if (st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock || st.is(net.minecraft.tags.BlockTags.LOGS)) {
            return 200.0; // walking over branches/leaves only when there's truly no other way
        }
        return 0.0;
    }

    private static double avoidCost(BlockPos p) {
        if (AVOID.isEmpty()) {
            return 0.0;
        }
        long now = System.currentTimeMillis();
        for (java.util.Map.Entry<BlockPos, Long> e : AVOID.entrySet()) {
            BlockPos c = e.getKey();
            if (e.getValue() > now && Math.abs(c.getX() - p.getX()) <= 2 && Math.abs(c.getZ() - p.getZ()) <= 2 && Math.abs(c.getY() - p.getY()) <= 2) {
                return 12.0;
            }
        }
        return 0.0;
    }

    static double extra(BlockGetter var0, Walker.Cell var1) {
        if (Double.isNaN(var1.extra)) {
            var1.extra = wallCost(var0, var1.pos, var1.floor)
                // water is slow and drags you off line: a dry way round wins unless it's a lot longer
                + (water(var0, var1.pos) ? 6.0 : 0.0)
                + (water(var0, var1.pos.above()) ? 4.0 : 0.0)
                + (!lava(var0, var1.pos) && !lava(var0, var1.pos.above()) ? 0 : 60)
                + surface(var0, var1.pos, var1.floor)
                + (byPad(var0, var1.pos) ? 8.0 : 0.0)
                + avoidCost(var1.pos)
                + treetopCost(var0, var1.pos)
                - 1.0;
        }

        return var1.extra;
    }

    public static List<BlockPos> find(BlockGetter var0, Vec3 var1, Vec3 var2, double var3) {
        BlockPos var5 = BlockPos.containing(var1.x, var1.y + 0.01, var1.z);
        PriorityQueue<Walker.Node> var6 = new PriorityQueue<>((var0x, var1x) -> Double.compare(var0x.f(), var1x.f()));
        Long2ObjectOpenHashMap var7 = new Long2ObjectOpenHashMap(4096);
        double var8 = floor(var0, var5);
        Walker.Cell var10 = new Walker.Cell(var5, Double.isNaN(var8) ? var1.y : var8);
        var7.put(var5.asLong(), var10);
        var10.g = 0.0;
        double var11 = h(var5, var2, var3);
        double var13 = partialScore(var5, var2, var3);
        var6.add(new Walker.Node(var10, 0.0, var11));
        // a goal on another floor (upstairs, a ledge): the way up can be a long way round, search further
        int budget = Math.abs(var1.y - var2.y) > 3.0 ? 40000 : 14000;
        Walker.partial = false;
        Walker.Cell var15 = var10;
        int var16 = 0;

        while (!var6.isEmpty() && var16 < budget) {
            Walker.Node var17 = var6.poll();
            Walker.Cell var18 = var17.c();
            if (!var18.done && !(var17.g() > var18.g)) {
                var18.done = true;
                Walker.lastSearchNodes = ++var16;
                if (flat(Vec3.atBottomCenterOf(var18.pos), var2) <= Walker.stopWithin(var3) && Math.abs(var18.floor - var2.y) < Walker.levelTol(var3)) {
                    return rebuild(var18);
                }

                double var19 = partialScore(var18.pos, var2, var3);
                if (var19 < var13) {
                    var13 = var19;
                    var15 = var18;
                }

                int var21 = var18.pos.getX();
                int var22 = var18.pos.getY();
                int var23 = var18.pos.getZ();

                for (int var24 = -1; var24 <= 1; var24++) {
                    for (int var25 = -1; var25 <= 1; var25++) {
                        if ((var24 != 0 || var25 != 0) && Math.abs(var21 + var24 - var5.getX()) <= 160 && Math.abs(var23 + var25 - var5.getZ()) <= 160) {
                            for (int var26 = 1; var26 >= -((int)Walker.maxDrop); var26--) {
                                Walker.Cell var27 = cell(var0, var7, var21 + var24, var22 + var26, var23 + var25);
                                if (!Double.isNaN(var27.floor)) {
                                    if (!var27.done && canStep(var0, var18.pos, var18.floor, var27.pos, var27.floor, var24, var25)) {
                                        double var28 = var27.floor - var18.floor;
                                        boolean var30 = var28 > Walker.STEP && !stairUp(var0, var27.pos, var24, var25);
                                        offer(
                                            var6,
                                            var18,
                                            var27,
                                            var24,
                                            var25,
                                            (var24 != 0 && var25 != 0 ? 1.414 : 1.0)
                                                + extra(var0, var27)
                                                + (
                                                    var30
                                                        ? jumpCost(var28)
                                                        : (var28 > 0.0 ? 0.1 : -var28 * 0.25 + (var28 < -3.05 ? (-var28 - 3.0) * (-var28 - 3.0) * 0.5 : 0.0))
                                                )
                                                + (Walker.avoid.contains(var27.pos) ? 12 : 0) + com.ryclient.pathfinding.training.GotoMemory.penalty(var27.pos)
                                                + turnCost(var18.dx, var18.dz, var24, var25),
                                            var2,
                                            var3
                                        );
                                    }
                                    break;
                                }
                            }
                        }
                    }
                }

                if (Walker.maxUp > 1.25 && !water(var0, var18.pos) && !lava(var0, var18.pos)) {
                    for (int[] var37 : Walker.STRAIGHT) {
                        Walker.Cell var39 = wallTop(var0, var18, var37[0], var37[1], var7);
                        if (var39 != null && !var39.done && Math.abs(var39.pos.getX() - var5.getX()) <= 160 && Math.abs(var39.pos.getZ() - var5.getZ()) <= 160) {
                            offer(
                                var6,
                                var18,
                                var39,
                                var37[0],
                                var37[1],
                                1.0 + extra(var0, var39) + Math.max(2.5 + (var39.floor - var18.floor) * 0.5, jumpCost(var39.floor - var18.floor)) + (Walker.avoid.contains(var39.pos) ? 12 : 0) + com.ryclient.pathfinding.training.GotoMemory.penalty(var39.pos),
                                var2,
                                var3
                            );
                        }
                    }
                }

                if (!water(var0, var18.pos) && !lava(var0, var18.pos)) {
                    for (int[] var38 : Walker.STRAIGHT) {
                        for (int var40 = 1; var40 <= 2; var40++) {
                            Walker.Cell var29 = AotvTravel.gapJump(var0, var18, var38[0], var38[1], var40, var7);
                            if (var29 != null && Math.abs(var29.pos.getX() - var5.getX()) <= 160 && Math.abs(var29.pos.getZ() - var5.getZ()) <= 160) {
                                if (!var29.done) {
                                    offer(var6, var18, var29, var38[0], var38[1], var40 + 1 + Math.max(4 + var40, jumpCost(0.0)) + (Walker.avoid.contains(var29.pos) ? 12 : 0) + com.ryclient.pathfinding.training.GotoMemory.penalty(var29.pos), var2, var3);
                                }
                                break;
                            }
                        }
                    }
                }
            }
        }

        if ((var16 >= 14000 || flat(var1, var2) > 64.0) && var11 - var13 > 4.0) {
            Walker.partial = true;
            return rebuild(var15);
        } else {
            return null;
        }
    }

    static Walker.Cell wallTop(BlockGetter var0, Walker.Cell var1, int var2, int var3, Long2ObjectOpenHashMap<Walker.Cell> var4) {
        int var5 = var1.pos.getX() + var2;
        int var6 = var1.pos.getZ() + var3;
        int var7 = 0;

        for (int var8 = var1.pos.getY(); var8 <= var1.floor + Walker.maxUp; var8++) {
            Walker.Cell var9 = cell(var0, var4, var5, var8, var6);
            if (!Double.isNaN(var9.floor)) {
                double var10 = var9.floor - var1.floor;
                return var10 > 1.25
                        && var10 <= Walker.maxUp
                        && !water(var0, var9.pos)
                        && !lava(var0, var9.pos)
                        && !onPad(var0, var9.pos)
                        && clear(var0, var1.pos.getX(), var1.pos.getZ(), var1.floor, var9.floor + 1.8)
                    ? var9
                    : null;
            }

            var7 = var0.getBlockState(var9.pos).getCollisionShape(var0, var9.pos).isEmpty() ? var7 + 1 : 0;
            if (var7 >= 2) {
                return null;
            }
        }

        return null;
    }

    static void offer(PriorityQueue<Walker.Node> var0, Walker.Cell var1, Walker.Cell var2, int var3, int var4, double var5, Vec3 var7, double var8) {
        double var10 = var1.g + var5;
        if (!(var10 >= var2.g)) {
            var2.g = var10;
            var2.from = var1;
            var2.dx = var3;
            var2.dz = var4;
            var0.add(new Walker.Node(var2, var10, var10 + h(var2.pos, var7, var8)));
        }
    }

    /**
     * Which dead end to walk to when there's no full path: height counts as much as distance, so it doesn't settle
     * right under a goal on the floor above (the stairs up are what's wanted, even if they're further off sideways).
     */
    static double partialScore(BlockPos var0, Vec3 var1, double var2) {
        double dx = Math.abs(var0.getX() + 0.5 - var1.x);
        double dz = Math.abs(var0.getZ() + 0.5 - var1.z);
        return Math.max(0.0, Math.max(dx, dz) + 0.414 * Math.min(dx, dz) - var2 * 1.083) + Math.abs(var0.getY() - var1.y) * 2.0;
    }

    static double h(BlockPos var0, Vec3 var1, double var2) {
        double var4 = Math.abs(var0.getX() + 0.5 - var1.x);
        double var6 = Math.abs(var0.getZ() + 0.5 - var1.z);
        return Math.max(0.0, Math.max(var4, var6) + 0.414 * Math.min(var4, var6) - var2 * 1.083) + Math.abs(var0.getY() - var1.y) * 0.5;
    }

    static List<BlockPos> rebuild(Walker.Cell var0) {
        ArrayList var1 = new ArrayList();

        for (Walker.Cell var2 = var0; var2 != null; var2 = var2.from) {
            var1.add(var2.pos);
        }

        Collections.reverse(var1);
        var1.remove(0);
        return var1;
    }

    static boolean canStep(BlockGetter var0, BlockPos var1, double var2, BlockPos var4, double var5, int var7, int var8) {
        if (Double.isNaN(var2) || onPad(var0, var4) && !onPad(var0, var1)) {
            return false; // never onto a launch pad (off one is fine)
        } else {
            double var9 = var5 - var2;
            if ((!(var9 > Math.max(Math.min(Walker.maxUp, 1.25), Walker.STEP) + 1.0E-6) || stairUp(var0, var4, var7, var8)) && !(var9 > 1.25) && !(var9 < -Walker.maxDrop)) {
                double var11 = Math.max(var2, var5);
                if (var9 > 0.6 && !stairUp(var0, var4, var7, var8) && !clear(var0, var1.getX(), var1.getZ(), var2, var5 + 1.8)) {
                    return false;
                } else if (!clear(var0, var4.getX(), var4.getZ(), var11, var11 + 1.8)) {
                    return false;
                } else if (var9 < 0.0 && !clear(var0, var4.getX(), var4.getZ(), var5, var11 + 1.8)) {
                    return false;
                } else {
                    return var7 != 0 && var8 != 0 && var9 > Walker.STEP && water(var0, var1) && !water(var0, var4)
                        ? false
                        : var7 == 0
                            || var8 == 0
                            || clear(var0, var1.getX() + var7, var1.getZ(), var11, var11 + 1.8)
                            || clear(var0, var1.getX(), var1.getZ() + var8, var11, var11 + 1.8);
                }
            } else {
                return false;
            }
        }
    }

    static double floor(BlockGetter var0, BlockPos var1) {
        if (!water(var0, var1) && !lava(var0, var1)) {
            BlockState var2 = var0.getBlockState(var1);
            if (bad(var0, var1, var2)) {
                return Double.NaN;
            } else {
                VoxelShape var3 = var2.getCollisionShape(var0, var1);
                double var4;
                if (!var3.isEmpty()) {
                    double var6 = var3.max(Axis.Y);
                    if (var6 >= 0.999) {
                        return Double.NaN;
                    }

                    if (var3.min(Axis.Y) > 0.01) {
                        return Double.NaN;
                    }

                    var4 = var1.getY() + var6;
                } else {
                    BlockPos var11 = var1.below();
                    BlockState var7 = var0.getBlockState(var11);
                    if (bad(var0, var11, var7) || var7.is(Blocks.MAGMA_BLOCK) || var7.is(Blocks.CAMPFIRE) || var7.is(Blocks.SOUL_CAMPFIRE)) {
                        return Double.NaN;
                    }

                    VoxelShape var8 = var7.getCollisionShape(var0, var11);
                    if (var8.isEmpty()) {
                        return Double.NaN;
                    }

                    double var9 = var8.max(Axis.Y);
                    if (var9 < 0.999 || var9 > 1.001) {
                        return Double.NaN;
                    }

                    var4 = var1.getY();
                }

                return clear(var0, var1.getX(), var1.getZ(), var4, var4 + 1.8) ? var4 : Double.NaN;
            }
        } else {
            return var1.getY();
        }
    }

    static double floorOr(BlockGetter var0, BlockPos var1) {
        double var2 = floor(var0, var1);
        return Double.isNaN(var2) ? var1.getY() : var2;
    }

    static boolean clear(BlockGetter var0, int var1, int var2, double var3, double var5) {
        MutableBlockPos var7 = new MutableBlockPos();

        for (int var8 = (int)Math.floor(var3); var8 <= (int)Math.floor(var5 - 1.0E-4); var8++) {
            var7.set(var1, var8, var2);
            BlockState var9 = var0.getBlockState(var7);
            if (bad(var0, var7, var9)) {
                return false;
            }

            VoxelShape var10 = var9.getCollisionShape(var0, var7);
            if (!var10.isEmpty()) {
                double var11 = var8 + var10.min(Axis.Y);
                double var13 = var8 + var10.max(Axis.Y);
                if (!(var13 <= var3 + 0.001) && !(var11 >= var5 - 0.001)) {
                    return false;
                }
            }
        }

        return true;
    }

    static double surface(BlockGetter var0, BlockPos var1, double var2) {
        if (Double.isNaN(var2)) {
            return 1.0;
        } else {
            BlockPos var4 = var2 - var1.getY() > 0.01 ? var1 : var1.below();
            BlockState var5 = var0.getBlockState(var4);
            if (var5.is(Blocks.HONEY_BLOCK)) {
                return 4.0;
            } else if (var5.is(Blocks.SOUL_SAND)) {
                return 2.5;
            } else if (var5.is(Blocks.SLIME_BLOCK)) {
                return 1.8;
            } else if (var5.is(Blocks.MUD)) {
                return 1.15;
            } else if (var5.is(Blocks.SOUL_SOIL)) {
                return 1.0;
            } else if (var5.is(Blocks.BLUE_ICE)) {
                return 0.9259259259259258;
            } else if (!var5.is(Blocks.ICE) && !var5.is(Blocks.PACKED_ICE) && !var5.is(Blocks.FROSTED_ICE)) {
                BlockState var6 = var0.getBlockState(var1);
                return !var6.is(Blocks.SNOW) && !var6.is(Blocks.POWDER_SNOW) ? 1.0 : 1.1;
            } else {
                return 0.9523809523809523;
            }
        }
    }

    static boolean passable(BlockGetter var0, int var1, int var2, double var3, double var5, double var7) {
        if (clear(var0, var1, var2, var3 + Walker.STEP, var3 + 1.8)) {
            return true;
        } else {
            BlockPos var9 = new BlockPos(var1, (int)Math.floor(var3 + 0.01) + 1, var2);
            return stairUp(var0, var9, var5, var7) && clear(var0, var1, var2, var9.getY(), var9.getY() + 1.8);
        }
    }

    static boolean bad(BlockGetter var0, BlockPos var1, BlockState var2) {
        return var2.is(Blocks.COBWEB)
            || var2.is(Blocks.FIRE)
            || var2.is(Blocks.SOUL_FIRE)
            || var2.is(Blocks.SWEET_BERRY_BUSH)
            || var2.is(Blocks.POWDER_SNOW)
            || var2.is(Blocks.WITHER_ROSE)
            || var2.is(Blocks.CACTUS);
    }

    static boolean stairUp(BlockGetter var0, BlockPos var1, double var2, double var4) {
        BlockState var6 = var0.getBlockState(var1.below());
        return var6.getBlock() instanceof StairBlock
            && var6.getValue(StairBlock.HALF) == Half.BOTTOM
            && var6.getValue(StairBlock.FACING).getStepX() * var2 + var6.getValue(StairBlock.FACING).getStepZ() * var4 > 0.5 * Math.hypot(var2, var4);
    }

    static double wallCost(BlockGetter var0, BlockPos var1, double var2) {
        if (Double.isNaN(var2)) {
            return 0.0;
        } else {
            double var4 = 0.0;

            for (int var6 = -1; var6 <= 1; var6++) {
                for (int var7 = -1; var7 <= 1; var7++) {
                    if (var6 != 0 || var7 != 0) {
                        if (!clear(var0, var1.getX() + var6, var1.getZ() + var7, var2 + Walker.STEP, var2 + 1.8)) {
                            // keep off walls: in the open a path a block away wins, in a corridor every cell pays it
                            var4 += var6 != 0 && var7 != 0 ? 1.0 : 2.0;
                        } else if (AotvTravel.deep(var0, var1.getX() + var6 + 0.5, var1.getZ() + var7 + 0.5, var2)) {
                            var4 += var6 != 0 && var7 != 0 ? 0.3 : 0.6;
                            // nothing at all down there (the void): keep well away from that edge
                            if (bottomless(var0, var1.getX() + var6, var1.getZ() + var7, var2)) {
                                var4 += var6 != 0 && var7 != 0 ? 3.0 : 5.0;
                            }
                        }
                    }
                }
            }

            return var4;
        }
    }

    /** No solid block in the 40 blocks under this column (below the floor height): a drop into the void. */
    /** Within `r` blocks (sideways) of these feet there's a column with nothing below it at all (a void edge). */
    public static boolean nearVoid(BlockGetter level, Vec3 feet, double r) {
        for (double dx = -r; dx <= r + 0.001; dx += 0.5) {
            for (double dz = -r; dz <= r + 0.001; dz += 0.5) {
                if (bottomless(level, (int) Math.floor(feet.x + dx), (int) Math.floor(feet.z + dz), feet.y)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean bottomless(BlockGetter var0, int x, int z, double floor) {
        net.minecraft.core.BlockPos.MutableBlockPos m = new net.minecraft.core.BlockPos.MutableBlockPos();
        int top = (int) Math.floor(floor) - 1;
        for (int y = top; y > top - 40; y--) {
            m.set(x, y, z);
            if (!var0.getBlockState(m).getCollisionShape(var0, m).isEmpty() || var0.getFluidState(m).is(FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }

    static boolean lava(BlockGetter var0, BlockPos var1) {
        return var0.getFluidState(var1).is(FluidTags.LAVA);
    }

    static boolean water(BlockGetter var0, BlockPos var1) {
        return var0.getFluidState(var1).is(FluidTags.WATER);
    }
}
