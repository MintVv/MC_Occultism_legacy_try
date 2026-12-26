package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.occultism.occultism.block.IOtherworldBlock;
import com.occultism.occultism.handler.PlayerEventHandler;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.registry.ModPotions;
import com.occultism.occultism.world.ModWorldGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionHelper;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class IesniumHarvestFixture extends RitualTestWorld {
    private final EntityPlayer miner = new EntityPlayer(this, new GameProfile(UUID.randomUUID(), "miner")) {
        @Override public boolean isCreative() { return false; }
        @Override public boolean isSpectator() { return false; }
    };
    private ItemStack rod;

    IesniumHarvestFixture() {
        super(false);
        provider.setDimension(-1);
        var generator = new ModWorldGenerator();
        var veins = new Random(415);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                generator.generate(veins, x, z, this, null, null);
            }
        }
    }

    @Override public IBlockState getBlockState(BlockPos pos) {
        return states.getOrDefault(pos, Blocks.NETHERRACK.getDefaultState());
    }

    @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
        states.put(pos.toImmutable(), state);
        return true;
    }

    private BlockPos nextOre() {
        return states.entrySet().stream().filter(e -> e.getValue().getBlock() == ModBlocks.IESNIUM_ORE_NATURAL)
                .map(java.util.Map.Entry::getKey).findFirst().orElseThrow();
    }

    void attune(ItemStack rod) {
        assertSame(ModItems.DIVINATION_ROD, rod.getItem());
        this.rod = rod;
        var rock = new BlockPos(0, 32, 0);
        assertSame(Blocks.NETHERRACK, getBlockState(rock).getBlock());
        miner.setPosition(0, 33, 0);
        miner.setHeldItem(EnumHand.MAIN_HAND, rod);
        miner.setSneaking(true);
        assertEquals(EnumActionResult.SUCCESS, rod.getItem().onItemUse(miner, this, rock,
                EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F));
        miner.setSneaking(false);
        assertEquals("occultism:iesnium_ore_natural", rod.getTagCompound().getString("DivinationTargetBlock"));
    }

    ItemStack mine(ItemStack pickaxe) {
        assertSame(ModItems.INFUSED_PICKAXE, pickaxe.getItem());
        assertFalse(miner.isPotionActive(ModPotions.THIRD_EYE));
        miner.setHeldItem(EnumHand.MAIN_HAND, rod);
        for (int i = 0; i < 40; i++) miner.getCooldownTracker().tick();
        assertFalse(miner.getCooldownTracker().hasCooldown(rod.getItem()));
        rod.getItem().onItemRightClick(this, miner, EnumHand.MAIN_HAND);
        assertTrue(miner.isHandActive());
        rod.onItemUseFinish(this, miner);
        miner.resetActiveHand();
        var tag = rod.getTagCompound();
        assertTrue(tag.hasKey("DivinationLastX"));
        var target = new BlockPos(tag.getInteger("DivinationLastX"), tag.getInteger("DivinationLastY"), tag.getInteger("DivinationLastZ"));
        assertSame(ModBlocks.IESNIUM_ORE_NATURAL, getBlockState(target).getBlock());
        ItemStack raw = harvest(target, pickaxe);
        assertSame(ModItems.RAW_IESNIUM, raw.getItem());
        return raw;
    }

    void checkThirdEye(ItemStack essence) {
        var diamond = new ItemStack(Items.DIAMOND_PICKAXE);
        var stone = new BlockPos(0, 40, 0);
        setBlockState(stone, ModBlocks.OTHERSTONE_NATURAL.getDefaultState(), 3);
        var andesite = harvest(stone, diamond);
        assertSame(Item.getItemFromBlock(Blocks.STONE), andesite.getItem());
        assertEquals(5, andesite.getMetadata());
        assertSame(Item.getItemFromBlock(Blocks.NETHERRACK), harvest(nextOre(), diamond).getItem());

        if (!ForgeRegistries.POTION_TYPES.containsKey(ModPotions.THIRD_EYE_POTION.getRegistryName())) {
            ForgeRegistries.POTION_TYPES.register(ModPotions.THIRD_EYE_POTION);
        }
        var awkward = PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), PotionTypes.AWKWARD);
        var brew = PotionHelper.doReaction(essence, awkward);
        assertSame(ModPotions.THIRD_EYE_POTION, PotionUtils.getPotionFromItem(brew));
        brew.onItemUseFinish(this, miner);
        assertTrue(miner.isPotionActive(ModPotions.THIRD_EYE));
        assertEquals(1200, miner.getActivePotionEffect(ModPotions.THIRD_EYE).getDuration());
        checkRevealAndRestore();
        setBlockState(stone, ModBlocks.OTHERSTONE_NATURAL.getDefaultState(), 3);
        assertSame(Item.getItemFromBlock(ModBlocks.OTHERSTONE), harvest(stone, diamond).getItem());
        assertSame(Item.getItemFromBlock(Blocks.NETHERRACK), harvest(nextOre(), diamond).getItem());
    }

    private void checkRevealAndRestore() {
        var view = new RitualTestWorld(true) {
            @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
                states.put(pos.toImmutable(), state);
                return true;
            }
        };
        var viewer = new EntityPlayer(view, miner.getGameProfile()) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
        };
        viewer.setPosition(0, 40, 0);
        var stone = viewer.getPosition().east();
        var ore = viewer.getPosition().west();
        view.states.put(stone, ModBlocks.OTHERSTONE_NATURAL.getDefaultState());
        view.states.put(ore, ModBlocks.IESNIUM_ORE_NATURAL.getDefaultState());
        viewer.addPotionEffect(miner.getActivePotionEffect(ModPotions.THIRD_EYE));
        var tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, viewer);
        PlayerEventHandler.onPlayerTick(tick);
        assertTrue(view.getBlockState(stone).getValue(IOtherworldBlock.UNCOVERED));
        assertFalse(view.getBlockState(ore).getValue(IOtherworldBlock.UNCOVERED));
        viewer.removePotionEffect(ModPotions.THIRD_EYE);
        PlayerEventHandler.onPlayerTick(tick);
        assertFalse(view.getBlockState(stone).getValue(IOtherworldBlock.UNCOVERED));
    }

    private ItemStack harvest(BlockPos pos, ItemStack tool) {
        IBlockState state = getBlockState(pos);
        Block block = state.getBlock();
        assertFalse(state.getValue(IOtherworldBlock.UNCOVERED));
        miner.setPosition(pos.getX(), pos.getY() + 1, pos.getZ());
        miner.setHeldItem(EnumHand.MAIN_HAND, tool);
        assertTrue(block.canHarvestBlock(this, pos, miner));
        int before = drops.size();
        var used = tool.copy();
        tool.onBlockDestroyed(this, state, pos, miner);
        assertEquals(used.getItemDamage() + 1, tool.getItemDamage());
        setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
        block.harvestBlock(this, miner, pos, state, null, used);
        assertEquals(before + 1, drops.size());
        var drop = drops.getLast().getItem();
        assertEquals(1, drop.getCount());
        return drop;
    }
}
