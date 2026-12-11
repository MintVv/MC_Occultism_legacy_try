package com.occultism.occultism.item;

import java.util.List;

import javax.annotation.Nullable;

import com.occultism.occultism.Occultism;
import com.occultism.occultism.container.SatchelInventory;
import com.occultism.occultism.gui.ModGuiHandler;
import com.occultism.occultism.network.MessageSatchelPreview;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.ritual.PentacleDefinition;
import com.occultism.occultism.ritual.PentacleDetector;
import com.occultism.occultism.ritual.PentacleDetector.PentacleSymbol;
import com.occultism.occultism.ritual.PentacleMatch;
import com.occultism.occultism.util.ItemNBTUtil;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.fml.common.Loader;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class ItemSatchel extends Item {

    public static boolean opensSatchelInventory(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.getItem() == ModItems.SATCHEL
                || stack.getItem() == ModItems.RITUAL_SATCHEL_T1
                || stack.getItem() == ModItems.RITUAL_SATCHEL_T2);
    }

    public static boolean isSatchelLike(ItemStack stack) {
        return opensSatchelInventory(stack) || !stack.isEmpty() && stack.getItem() == ModItems.ENDER_SATCHEL;
    }

    public static boolean isRitualSatchel(ItemStack stack) {
        return stack.getItem() == ModItems.RITUAL_SATCHEL_T1 || stack.getItem() == ModItems.RITUAL_SATCHEL_T2;
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side,
            float hitX, float hitY, float hitZ, EnumHand hand) {
        if (hand != EnumHand.MAIN_HAND || side != EnumFacing.UP || player.isSneaking()
                || !isRitualSatchel(player.getHeldItem(hand))) {
            return EnumActionResult.PASS;
        }
        BlockPos target = pos.up();
        if (world.isRemote ? Loader.isModLoaded("patchouli")
                && com.occultism.occultism.compat.patchouli.PentaclePreview.requestBuild(target)
                : MessageSatchelPreview.use(player, target)) {
            return EnumActionResult.SUCCESS;
        }
        return EnumActionResult.PASS;
    }

    public static boolean isPatternTarget(PentacleDefinition definition, BlockPos center, BlockPos target) {
        int x = target.getX() - center.getX() + definition.getCenterX();
        int z = target.getZ() - center.getZ() + definition.getCenterZ();
        return target.getY() == center.getY() && x >= 0 && x < definition.getWidth() && z >= 0 && z < definition.getHeight()
                && definition.getPattern()[z].charAt(x) != '_';
    }

    public static void build(EntityPlayer player, PentacleDefinition definition, BlockPos center, BlockPos target) {
        World world = player.world;
        ItemStack bag = player.getHeldItemMainhand();
        if (world.isRemote || player.isSpectator() || !player.capabilities.allowEdit || !isRitualSatchel(bag)
                || player.openContainer != player.inventoryContainer || player.getDistanceSq(target) > 64.0D
                || !isPatternTarget(definition, center, target)) {
            return;
        }
        SatchelInventory inventory = new SatchelInventory(bag);
        boolean all = bag.getItem() == ModItems.RITUAL_SATCHEL_T2;
        int placed = 0;
        if ((all || center.equals(target)) && place(player, definition, center, '0', inventory)) {
            placed++;
        }
        for (PentacleSymbol symbol : PentacleDetector.getRequiredSymbols(definition, center)) {
            if ((all || symbol.getPos().equals(target)) && place(player, definition, symbol.getPos(), symbol.getSymbol(), inventory)) {
                placed++;
            }
        }
        if (placed > 0) {
            inventory.writeToStack();
            player.inventory.markDirty();
        }
        player.sendStatusMessage(new TextComponentTranslation("occultism.ritual_satchel.placed", placed), true);
    }

    private static boolean place(EntityPlayer player, PentacleDefinition definition, BlockPos pos, char symbol,
            SatchelInventory inventory) {
        World world = player.world;
        BlockPos support = pos.down();
        if (pos.getY() <= 0 || pos.getY() >= world.getHeight() || !world.isBlockLoaded(pos) || !world.isBlockLoaded(support)
                || !world.getWorldBorder().contains(pos) || !world.isBlockModifiable(player, pos) || !world.isAirBlock(pos)
                || world.getBlockState(support).getBlock().isReplaceable(world, support)
                || !world.getBlockState(support).isSideSolid(world, support, EnumFacing.UP)) {
            return false;
        }
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack material = inventory.getStackInSlot(slot);
            if (material.isEmpty() || !matchesMaterial(definition, symbol, material) || !player.canPlayerEdit(pos, EnumFacing.UP, material)) {
                continue;
            }
            ItemStack bag = player.getHeldItemMainhand();
            ItemStack used = material.copy();
            player.setHeldItem(EnumHand.MAIN_HAND, used);
            try {
                if (used.onItemUse(player, world, support, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1.0F, 0.5F) != EnumActionResult.SUCCESS) {
                    return false;
                }
                if (!player.capabilities.isCreativeMode) {
                    inventory.setInventorySlotContents(slot, used);
                }
                IBlockState state = world.getBlockState(pos);
                return symbol == '0' ? state.getBlock() == ModBlocks.GOLDEN_SACRIFICIAL_BOWL
                        : PentacleDetector.matchesRequiredSymbol(world, pos, symbol, state, definition);
            } finally {
                player.setHeldItem(EnumHand.MAIN_HAND, bag);
            }
        }
        return false;
    }

    private static boolean matchesMaterial(PentacleDefinition definition, char symbol, ItemStack material) {
        if (material.getItem() == Items.SKULL) {
            return (symbol == '2' || symbol == 'Z') && material.getMetadata() == 0
                    || (symbol == '4' || symbol == 'N') && material.getMetadata() == 1;
        }
        Block block;
        if (material.getItem() instanceof ItemChalk chalk) {
            if (material.getMaxDamage() - material.getItemDamage() <= 1) {
                return false;
            }
            block = chalk.getGlyphBlock();
        } else if (material.getItem() instanceof ItemBlock item) {
            block = item.getBlock();
        } else {
            return false;
        }
        return symbol == '0' ? block == ModBlocks.GOLDEN_SACRIFICIAL_BOWL
                : PentacleDetector.matchesPreviewSymbol(definition, symbol, block.getDefaultState());
    }

    public static boolean tryCleanPentacle(World world, BlockPos center, EntityPlayer player, ItemStack satchelStack) {
        if (satchelStack.isEmpty() || satchelStack.getItem() != ModItems.RITUAL_SATCHEL_T2) {
            return false;
        }

        List<PentacleMatch> matches = PentacleDetector.findMatchesAt(world, center);
        if (matches.isEmpty()) {
            return false;
        }

        if (!world.isRemote) {
            cleanPentacle(world, center, player, satchelStack, matches.get(0));
        }
        return true;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
            EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (stack.getItem() != ModItems.RITUAL_SATCHEL_T2) {
            return EnumActionResult.PASS;
        }

        if (tryCleanPentacle(worldIn, pos, player, stack)) {
            return EnumActionResult.SUCCESS;
        }

        return facing == EnumFacing.UP && tryCleanPentacle(worldIn, pos.up(), player, stack)
                ? EnumActionResult.SUCCESS : EnumActionResult.PASS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        if (!worldIn.isRemote) {
            int slot = handIn == EnumHand.MAIN_HAND ? playerIn.inventory.currentItem : 40;
            playerIn.openGui(Occultism.INSTANCE, ModGuiHandler.SATCHEL, worldIn, slot, 0, 0);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        String name = ItemNBTUtil.getBoundSpiritName(stack);
        if (!name.isEmpty()) {
            tooltip.add(I18n.format("item.occultism.bound_spirit.tooltip", ItemNBTUtil.formatSpiritName(name)));
        }
    }

    private static void cleanPentacle(World world, BlockPos center, EntityPlayer player, ItemStack satchelStack,
            PentacleMatch match) {
        SatchelInventory satchel = new SatchelInventory(satchelStack);
        int storedItems = 0;
        int droppedItems = 0;

        for (PentacleSymbol symbol : PentacleDetector.getRequiredSymbols(match.getDefinition(), center)) {
            BlockPos target = symbol.getPos();
            if (target.equals(center)) {
                continue;
            }

            IBlockState state = world.getBlockState(target);
            if (!world.isBlockModifiable(player, target) || !player.canPlayerEdit(target, EnumFacing.UP, satchelStack)
                    || !PentacleDetector.matchesRequiredSymbol(world, target, symbol.getSymbol(), state, match.getDefinition())) {
                continue;
            }

            NonNullList<ItemStack> drops = NonNullList.create();
            state.getBlock().getDrops(drops, world, target, state, 0);
            if (!world.setBlockToAir(target)) {
                continue;
            }

            for (ItemStack drop : drops) {
                if (drop.isEmpty()) {
                    continue;
                }
                ItemStack remaining = satchel.insert(drop);
                storedItems += drop.getCount() - remaining.getCount();
                if (!remaining.isEmpty()) {
                    droppedItems += remaining.getCount();
                    dropRemainder(world, player, target, remaining);
                }
            }
        }

        satchel.writeToStack();
        player.sendStatusMessage(new TextComponentTranslation("occultism.ritual_satchel.cleaned",
                match.getDefinition().getDisplayName(), storedItems, droppedItems), false);
        world.playSound(null, center, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.4F, 1.1F);
    }

    private static void dropRemainder(World world, EntityPlayer player, BlockPos source, ItemStack stack) {
        InventoryHelper.spawnItemStack(world,
                player == null ? source.getX() + 0.5D : player.posX,
                player == null ? source.getY() + 0.5D : player.posY,
                player == null ? source.getZ() + 0.5D : player.posZ,
                stack);
    }
}
