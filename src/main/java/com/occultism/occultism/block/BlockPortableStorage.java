package com.occultism.occultism.block;

import javax.annotation.Nullable;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

abstract class BlockPortableStorage extends BlockModelOnly {
    BlockPortableStorage() {
        super(Material.ROCK);
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        if (!willHarvest) {
            return super.removedByPlayer(state, world, pos, player, false);
        }
        // Forge calls getDrops after removedByPlayer; the original tile must still be available.
        this.onBlockHarvested(world, pos, state, player);
        return true;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
            @Nullable TileEntity tile, ItemStack tool) {
        super.harvestBlock(world, player, pos, state, tile, tool);
        if (world.getTileEntity(pos) == tile && world.getBlockState(pos).getBlock() == this) {
            world.setBlockToAir(pos);
        }
    }
}
