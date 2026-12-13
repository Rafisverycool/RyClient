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


import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.FluidState;

public final class WarpTerrain implements BlockGetter {
    private final int minX;
    private final int minZ;
    private final int minY;
    private final int height;
    private final PalettedContainer<BlockState>[][][] columns;

    WarpTerrain(ClientLevel world, BlockPos origin, BlockPos goal, double range) {
        this.minY = world.getMinY();
        this.height = world.getHeight();
        int x = origin.getX() >> 4;
        int z = origin.getZ() >> 4;
        int pad = 1 + (int)Math.ceil(range / 16.0);
        int view = Minecraft.getInstance().options.getEffectiveRenderDistance() + 3;
        this.minX = Math.max(x - view, Math.min(x, goal.getX() >> 4) - pad);
        this.minZ = Math.max(z - view, Math.min(z, goal.getZ() >> 4) - pad);
        int maxX = Math.min(x + view, Math.max(x, goal.getX() >> 4) + pad);
        int maxZ = Math.min(z + view, Math.max(z, goal.getZ() >> 4) + pad);
        this.columns = new PalettedContainer[maxX - this.minX + 1][maxZ - this.minZ + 1][];

        for (int cx = this.minX; cx <= maxX; cx++) {
            for (int cz = this.minZ; cz <= maxZ; cz++) {
                LevelChunk chunk = world.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk != null) {
                    LevelChunkSection[] sections = chunk.getSections();
                    PalettedContainer<BlockState>[] copy = new PalettedContainer[sections.length];

                    for (int i = 0; i < sections.length; i++) {
                        if (!sections[i].hasOnlyAir()) {
                            copy[i] = sections[i].getStates().copy();
                        }
                    }

                    this.columns[cx - this.minX][cz - this.minZ] = copy;
                }
            }
        }
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int x = (pos.getX() >> 4) - this.minX;
        int z = (pos.getZ() >> 4) - this.minZ;
        if (x >= 0 && x < this.columns.length && z >= 0 && z < this.columns[x].length && this.columns[x][z] != null) {
            int y = pos.getY() - this.minY >> 4;
            PalettedContainer<BlockState>[] column = this.columns[x][z];
            return y >= 0 && y < column.length && column[y] != null
                ? column[y].get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15)
                : Blocks.AIR.defaultBlockState();
        } else {
            return Blocks.BARRIER.defaultBlockState();
        }
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return this.getBlockState(pos).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getHeight() {
        return this.height;
    }

    @Override
    public int getMinY() {
        return this.minY;
    }
}
