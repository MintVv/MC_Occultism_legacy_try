package com.occultism.occultism.block;

import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public class BlockSacrificialBowl extends Block {

    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    private static final AxisAlignedBB UP_BOX = new AxisAlignedBB(2/16D, 0, 2/16D, 14/16D, 8/16D, 14/16D);
    private static final AxisAlignedBB DOWN_BOX = UP_BOX.offset(0, 0.5D, 0);
    private static final AxisAlignedBB NORTH_BOX = new AxisAlignedBB(2/16D, 2/16D, 8/16D, 14/16D, 14/16D, 1);
    private static final AxisAlignedBB SOUTH_BOX = NORTH_BOX.offset(0, 0, -0.5D);
    private static final AxisAlignedBB WEST_BOX = new AxisAlignedBB(8/16D, 2/16D, 2/16D, 1, 14/16D, 14/16D);
    private static final AxisAlignedBB EAST_BOX = WEST_BOX.offset(-0.5D, 0, 0);

    public BlockSacrificialBowl() {
        super(Material.ROCK);
        this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
        this.setSoundType(SoundType.STONE);
        this.setHardness(2.0F);
        this.setResistance(10.0F);
    }

    @Override
    public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
            EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!worldIn.isRemote) {
            TileEntitySacrificialBowl bowl = this.getOrCreateTileEntity(worldIn, pos, state);
            if (bowl != null) {
                ItemStack heldStack = playerIn.getHeldItem(hand);

                if (!bowl.isEmpty()) {
                    ItemStack removed = bowl.removeStack();
                    ItemStack displayStack = removed.copy();
                    if (!playerIn.inventory.addItemStackToInventory(removed)) {
                        playerIn.dropItem(removed, false);
                    }
                    playerIn.sendStatusMessage(new TextComponentTranslation("occultism.sacrificial_bowl.removed",
                            displayStack.getDisplayName()), false);
                    worldIn.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.4F, 1.0F);
                    return true;
                }

                if (bowl.insertOffering(heldStack)) {
                    if (!playerIn.capabilities.isCreativeMode) {
                        heldStack.shrink(1);
                    }
                    playerIn.sendStatusMessage(new TextComponentTranslation("occultism.sacrificial_bowl.inserted",
                            bowl.getStack().getDisplayName()), false);
                    worldIn.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.25F, 0.7F);
                    return true;
                }
            }
        }
        return true;
    }

    private TileEntitySacrificialBowl getOrCreateTileEntity(World world, BlockPos pos, IBlockState state) {
        TileEntity tileEntity = world.getTileEntity(pos);
        if (tileEntity instanceof TileEntitySacrificialBowl) {
            return (TileEntitySacrificialBowl) tileEntity;
        }
        TileEntitySacrificialBowl bowl = (TileEntitySacrificialBowl) this.createTileEntity(world, state);
        world.setTileEntity(pos, bowl);
        return bowl;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new TileEntitySacrificialBowl();
    }

    @Override
    public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
        TileEntity tileEntity = worldIn.getTileEntity(pos);
        if (tileEntity instanceof TileEntitySacrificialBowl) {
            ItemStack stack = ((TileEntitySacrificialBowl) tileEntity).getStack();
            if (!stack.isEmpty()) {
                InventoryHelper.spawnItemStack(worldIn, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
        super.breakBlock(worldIn, pos, state);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return switch (state.getValue(FACING)) {
            case UP -> UP_BOX;
            case DOWN -> DOWN_BOX;
            case NORTH -> NORTH_BOX;
            case SOUTH -> SOUTH_BOX;
            case WEST -> WEST_BOX;
            case EAST -> EAST_BOX;
        };
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return state.getValue(FACING).getAxis().isHorizontal() ? BlockFaceShape.UNDEFINED
                : super.getBlockFaceShape(world, state, pos, face);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        EnumFacing facing = switch (meta) {
            case 8 -> EnumFacing.NORTH;
            case 9 -> EnumFacing.SOUTH;
            case 10 -> EnumFacing.WEST;
            case 11 -> EnumFacing.EAST;
            default -> (meta & 1) == 0 ? EnumFacing.UP : EnumFacing.DOWN;
        };
        return this.getDefaultState().withProperty(FACING, facing);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return switch (state.getValue(FACING)) {
            case UP -> 0;
            case DOWN -> 1;
            case NORTH -> 8;
            case SOUTH -> 9;
            case WEST -> 10;
            case EAST -> 11;
        };
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z,
            int meta, EntityLivingBase placer) {
        IBlockState against = world.getBlockState(pos.offset(side.getOpposite()));
        EnumFacing facing = against.getBlock() == this && against.getValue(FACING) == side ? side.getOpposite() : side;
        return this.getDefaultState().withProperty(FACING, facing);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }
}
