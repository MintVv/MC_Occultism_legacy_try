package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import com.occultism.occultism.registry.ModItems;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import org.junit.jupiter.api.Test;

class AncientMinerFlowTest extends AncientProgressionFixture {
    @Test
    void infuseEightUsedMaridLampsAndExtractTheAncientMinersOutput() throws Exception {
        var stage = reachAncient();
        var ancient = stage.miner();
        place(new ItemStack(Blocks.CHEST), ORE_CHEST);
        place(stage.extractor(), SHAFT.down());
        var chest = assertInstanceOf(TileEntityChest.class, world.getTileEntity(ORE_CHEST));
        shaft.setInventorySlotContents(0, ancient);
        selectOutput(ancient, Item.getItemFromBlock(Blocks.DIAMOND_ORE));
        tickShaft(15);
        assertTrue(chest.isEmpty());
        assertEquals(0, ancient.getItemDamage());
        tickShaft(1);
        assertSame(Item.getItemFromBlock(Blocks.DIAMOND_ORE), chest.getStackInSlot(0).getItem());
        assertEquals(9, chest.getStackInSlot(0).getCount());
        assertEquals(1, ancient.getItemDamage());
        selectOutput(ancient, ModItems.MINING_DIM_CORE);
        tickShaft(15);
        assertSame(ModItems.MINING_DIM_CORE, chest.getStackInSlot(1).getItem());
        assertEquals(1, chest.getStackInSlot(1).getCount());
        assertEquals(2, ancient.getItemDamage());
        assertFalse(shaft.hasOutputs());

        var diamond = Item.getItemFromBlock(Blocks.DIAMOND_ORE);
        int drops = world.drops.size();
        chest.setInventorySlotContents(0, new ItemStack(diamond, 60));
        for (int i = 2; i < chest.getSizeInventory(); i++) chest.setInventorySlotContents(i, new ItemStack(Blocks.STONE, 64));
        for (int i = 2; i < shaft.getSizeInventory(); i++) shaft.setInventorySlotContents(i, new ItemStack(Blocks.STONE, 64));
        shaft.setInventorySlotContents(1, new ItemStack(diamond, 60));
        selectOutput(ancient, diamond);
        tickShaft(15);
        assertEquals(60, chest.getStackInSlot(0).getCount());
        assertEquals(60, shaft.getStackInSlot(1).getCount());
        assertEquals(2, ancient.getItemDamage());
        shaft.decrStackSize(1, 1);
        selectOutput(ancient, diamond);
        tickShaft(15);
        assertEquals(64, chest.getStackInSlot(0).getCount());
        assertEquals(64, shaft.getStackInSlot(1).getCount());
        assertEquals(3, ancient.getItemDamage());
        assertEquals(drops, world.drops.size());
    }
}
