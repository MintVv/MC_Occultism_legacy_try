package com.occultism.occultism.tileentity;

import static org.junit.jupiter.api.Assertions.*;

import com.occultism.occultism.item.ItemSoulGem;
import com.occultism.occultism.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TileEntityDimensionalBattlefieldTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        Bootstrap.register();
        if (TileEntity.getKey(TileEntityDimensionalBattlefield.class) == null) {
            TileEntity.register("occultism:dimensional_battlefield", TileEntityDimensionalBattlefield.class);
        }
    }

    private LivingDropsEvent drops(EntityLivingBase target, DamageSource source, EntityItem drop) {
        return new LivingDropsEvent(target, source, List.of(drop), 0, true) {
            @Override
            public boolean isCancelable() { return true; }
        };
    }

    @Test
    void capturesOnlyTheCurrentHitAndNeverRevivesCanceledDrops() {
        var target = new EntityZombie(null);
        var other = new EntityZombie(null);
        other.setUniqueId(target.getUniqueID());
        var capture = new TileEntityDimensionalBattlefield.DropCapture(target, DamageSource.GENERIC);
        var drop = new EntityItem(null, 0, 0, 0, new ItemStack(Items.ROTTEN_FLESH));
        var unrelated = drops(other, DamageSource.GENERIC, drop);
        var otherHit = drops(target, DamageSource.FALL, drop);
        var canceled = drops(target, DamageSource.GENERIC, drop);
        canceled.setCanceled(true);
        capture.onLivingDrops(unrelated);
        capture.onLivingDrops(otherHit);
        capture.onLivingDrops(canceled);
        assertFalse(unrelated.isCanceled());
        assertFalse(otherHit.isCanceled());
        assertTrue(canceled.isCanceled());
        var accepted = drops(target, DamageSource.GENERIC, drop);
        capture.onLivingDrops(accepted);
        assertTrue(accepted.isCanceled());
        drop.getItem().shrink(1);
        target.setHealth(0);
        capture.onLivingDeath(new LivingDeathEvent(target, DamageSource.GENERIC));
        var result = capture.finish(true, null, false);
        assertTrue(result.defeated());
        assertEquals(1, result.items().size());
        assertSame(Items.ROTTEN_FLESH, result.items().getFirst().getItem());
        assertEquals(0, result.experience());
    }

    @Test
    void canceledOrReversedDeathAndRejectedHitsCannotPayOut() {
        var target = new EntityZombie(null);
        var capture = new TileEntityDimensionalBattlefield.DropCapture(target, DamageSource.GENERIC);
        target.setHealth(0);
        assertFalse(capture.finish(true, null, true).defeated());
        var death = new LivingDeathEvent(target, DamageSource.GENERIC) {
            @Override
            public boolean isCancelable() { return true; }
        };
        capture.onLivingDeath(death);
        assertFalse(capture.finish(false, null, true).defeated());
        death.setCanceled(true);
        assertFalse(capture.finish(true, null, true).defeated());
        death.setCanceled(false);
        target.setHealth(1);
        assertFalse(capture.finish(true, null, true).defeated());
    }

    @Test
    void experienceUsesTheTargetRewardOnceAndHonorsMobLoot() {
        var world = new World(null, new WorldInfo(new NBTTagCompound()), new WorldProviderSurface(), new Profiler(), false) {
            @Override protected IChunkProvider createChunkProvider() { return null; }
            @Override protected boolean isChunkLoaded(int x, int z, boolean empty) { return true; }
        };
        var target = new EntityZombie(world) {
            @Override protected int getExperiencePoints(EntityPlayer player) { return 17; }
        };
        target.setHealth(0);
        var capture = new TileEntityDimensionalBattlefield.DropCapture(target, DamageSource.GENERIC);
        capture.onLivingDeath(new LivingDeathEvent(target, DamageSource.GENERIC));
        assertEquals(17, capture.finish(true, null, true).experience());
        assertEquals(0, capture.finish(true, null, false).experience());
        world.getGameRules().setOrCreateGameRule("doMobLoot", "false");
        assertEquals(0, capture.finish(true, null, true).experience());
    }

    @Test
    void trinityRollsPayOnceAndFailedBattlesKeepInputs() {
        var world = new World(null, new WorldInfo(new NBTTagCompound()), new WorldProviderSurface(), new Profiler(), false) {
            @Override protected IChunkProvider createChunkProvider() { return null; }
            @Override protected boolean isChunkLoaded(int x, int z, boolean empty) { return true; }
            @Override public boolean isBlockPowered(BlockPos pos) { return false; }
            @Override public IBlockState getBlockState(BlockPos pos) { return Blocks.AIR.getDefaultState(); }
            @Override public void markChunkDirty(BlockPos pos, TileEntity tile) { }
            @Override public void updateComparatorOutputLevel(BlockPos pos, Block block) { }
        };
        var rolls = new ArrayList<Boolean>();
        var machine = new TileEntityDimensionalBattlefield() {
            boolean success;
            @Override BattleDrops captureDrops(EntityLivingBase target, ItemStack weapon, boolean awardExperience) {
                rolls.add(awardExperience);
                update();
                return new BattleDrops(List.of(new ItemStack(Items.ROTTEN_FLESH)), success, 15);
            }
        };
        machine.setWorld(world);
        machine.setPos(new BlockPos(0, 64, 0));
        var gem = new ItemStack(ModItems.TRINITY_GEM);
        assertTrue(ItemSoulGem.storeEntity(gem, new EntityZombie(world)));
        var tool = new ItemStack(Items.DIAMOND_SWORD);
        var fuel = new ItemStack(ModItems.OTHERWORLD_ESSENCE, 4);
        machine.setInventorySlotContents(0, gem);
        machine.setInventorySlotContents(1, tool);
        machine.setInventorySlotContents(2, fuel);
        for (int battle = 0; battle < 3; battle++) {
            machine.success = battle > 0;
            rolls.clear();
            machine.update();
            assertTrue(machine.getField(0) > 0);
            int ticks = machine.getField(0);
            for (int i = 0; i < ticks; i++) {
                machine.update();
            }
            assertEquals(battle == 0 ? List.of(true) : List.of(true, false, false), rolls);
            assertEquals(4 - battle, fuel.getCount());
            assertEquals(battle, tool.getItemDamage());
            assertEquals(battle * 3, machine.getStackInSlot(3).getCount());
            assertEquals(battle == 2 ? 1 : 0, machine.getStackInSlot(4).getCount());
        }
    }

    @Test
    void bottlesUsePreviousExperienceAndPreserveRemaindersAcrossReload() {
        var machine = new TileEntityDimensionalBattlefield();
        machine.settleExperience(25);
        int slot = TileEntityDimensionalBattlefield.FIRST_OUTPUT_SLOT;
        assertTrue(machine.getStackInSlot(slot).isEmpty());
        machine.settleExperience(5);
        assertSame(Items.EXPERIENCE_BOTTLE, machine.getStackInSlot(slot).getItem());
        assertEquals(2, machine.getStackInSlot(slot).getCount());
        var restored = new TileEntityDimensionalBattlefield();
        restored.readFromNBT(machine.writeToNBT(new NBTTagCompound()));
        restored.settleExperience(0);
        restored.settleExperience(0);
        assertEquals(3, restored.getStackInSlot(slot).getCount());
        assertEquals(0L, restored.writeToNBT(new NBTTagCompound()).getLong("StoredExperience"));
    }

    @Test
    void fullAndPartialOutputOnlySpendExperienceForDeliveredBottles() {
        var machine = new TileEntityDimensionalBattlefield();
        int slot = TileEntityDimensionalBattlefield.FIRST_OUTPUT_SLOT;
        for (int i = slot; i < TileEntityDimensionalBattlefield.SLOT_COUNT; i++) {
            machine.setInventorySlotContents(i, new ItemStack(Items.DIAMOND, 64));
        }
        machine.settleExperience(27);
        machine.settleExperience(0);
        assertEquals(27L, machine.writeToNBT(new NBTTagCompound()).getLong("StoredExperience"));
        machine.setInventorySlotContents(slot, new ItemStack(Items.EXPERIENCE_BOTTLE, 63));
        machine.settleExperience(0);
        assertEquals(64, machine.getStackInSlot(slot).getCount());
        assertEquals(17L, machine.writeToNBT(new NBTTagCompound()).getLong("StoredExperience"));
        assertEquals(Long.MAX_VALUE, TileEntityDimensionalBattlefield.addExperience(Long.MAX_VALUE - 3, 17));
        assertEquals(42L, TileEntityDimensionalBattlefield.addExperience(42L, -1));
    }
}
