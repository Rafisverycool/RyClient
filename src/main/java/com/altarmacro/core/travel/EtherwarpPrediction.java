package com.altarmacro.core.travel;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.WeightedPressurePlateBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class EtherwarpPrediction {
    private EtherwarpPrediction() {
    }

    static BlockPos predict(BlockGetter world, Vec3 eye, Vec3 ray) {
        int x = Mth.floor(eye.x);
        int y = Mth.floor(eye.y);
        int z = Mth.floor(eye.z);
        int dx = (int)Math.signum(ray.x);
        int dy = (int)Math.signum(ray.y);
        int dz = (int)Math.signum(ray.z);
        double tx = boundary(eye.x, x, ray.x, dx);
        double ty = boundary(eye.y, y, ray.y, dy);
        double tz = boundary(eye.z, z, ray.z, dz);
        double sx = 1.0 / Math.abs(ray.x);
        double sy = 1.0 / Math.abs(ray.y);
        double sz = 1.0 / Math.abs(ray.z);
        MutableBlockPos pos = new MutableBlockPos();

        while (true) {
            pos.set(x, y, z);
            if (world instanceof ClientLevel client && !client.hasChunk(x >> 4, z >> 4)) {
                return null;
            }

            BlockState state = world.getBlockState(pos);
            if (!passable(world, pos, state)) {
                return canLand(world, pos) ? pos.immutable() : null;
            }

            if (tx <= ty && tx <= tz) {
                if (tx > 1.0) {
                    return null;
                }

                x += dx;
                tx += sx;
            } else if (ty <= tz) {
                if (ty > 1.0) {
                    return null;
                }

                y += dy;
                ty += sy;
            } else {
                if (tz > 1.0) {
                    return null;
                }

                z += dz;
                tz += sz;
            }
        }
    }

    private static double boundary(double origin, int cell, double ray, int step) {
        return step == 0 ? Double.POSITIVE_INFINITY : (cell + (step > 0 ? 1 : 0) - origin) / ray;
    }

    public static boolean canLand(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (passable(world, pos, state)) {
            return false;
        } else {
            VoxelShape shape = state.getCollisionShape(world, pos, CollisionContext.empty());
            int offset = shape.isEmpty() ? 1 : Math.max(1, (int)Math.ceil(shape.max(Axis.Y)));
            return clear(world, pos.above(offset)) && clear(world, pos.above(offset + 1));
        }
    }

    private static boolean clear(BlockGetter world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return !(block instanceof SkullBlock)
                && !(block instanceof WallSkullBlock)
                && !(block instanceof ComparatorBlock)
                && !(block instanceof RepeaterBlock)
                && !(block instanceof FlowerPotBlock)
                && !(block instanceof LadderBlock)
            ? decorativeStop(block) || passable(world, pos, state)
            : false;
    }

    private static boolean passable(BlockGetter world, BlockPos pos, BlockState state) {
        if (state.isAir()) {
            return true;
        } else {
            Block block = state.getBlock();
            return decorativeStop(block)
                ? false
                : block instanceof ButtonBlock
                    || block instanceof SkullBlock
                    || block instanceof WallSkullBlock
                    || block instanceof LadderBlock
                    || block instanceof BubbleColumnBlock
                    || block instanceof FlowerPotBlock
                    || block instanceof PistonHeadBlock
                    || block instanceof LeverBlock
                    || block instanceof NetherWartBlock
                    || block instanceof ComparatorBlock
                    || block instanceof RedstoneTorchBlock
                    || block instanceof RepeaterBlock
                    || state.getCollisionShape(world, pos, CollisionContext.empty()).isEmpty();
        }
    }

    private static boolean decorativeStop(Block block) {
        return block instanceof SignBlock
            || block instanceof BannerBlock
            || block instanceof WallBannerBlock
            || block instanceof TripWireHookBlock
            || block instanceof PressurePlateBlock
            || block instanceof WeightedPressurePlateBlock;
    }
}
