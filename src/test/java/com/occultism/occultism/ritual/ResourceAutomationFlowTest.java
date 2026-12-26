package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.occultism.occultism.container.ContainerStorageController;
import com.occultism.occultism.entity.EntityFoliotJob;
import com.occultism.occultism.item.BookOfCallingMode;
import com.occultism.occultism.item.ItemBookOfCallingFoliotJob;
import com.occultism.occultism.item.ItemStorageRemote;
import com.occultism.occultism.mineshaft.DimensionalMineshaftRecipe;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.spirit.SpiritJobType;
import com.occultism.occultism.spirit.SpiritTier;
import com.occultism.occultism.tileentity.TileEntityStorageController;
import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistryModifiable;
import org.junit.jupiter.api.Test;

class ResourceAutomationFlowTest extends MiningProgressionFixture {
    private static final BlockPos DUST_CHEST = ORE_CHEST.east(2);
    private static final BlockPos STORAGE = DUST_CHEST.east(2);

    @Test
    void upgradeWorkingMinersAndProcessTheirOreIntoRemotelyCraftedBlocks() throws Exception {
        var stage = reachMarid(ore);
        pickaxe = stage.pickaxe();
        obtainCyanChalk(stage);
        var circles = List.of("craft_djinni", "summon_unbound_afrit", "craft_afrit", "summon_unbound_marid", "craft_marid");
        buildCircle("possess_foliot");
        collectSkulls(circles);
        collectWitherSkulls(3 + symbolCount(circles, '4'));
        var star = obtainNetherStar();

        buildCircle("craft_foliot");
        var base = storageBase();
        var foliot = foliotMiner();

        buildCircle("craft_djinni");
        for (char symbol : new char[] {'W', 'L', 'X', 'O'}) repairChalk(symbol);
        installMineshaft();
        var usedFoliot = operate(foliot, 400, 1000);
        var usedDjinni = operate(djinniMiner(usedFoliot), 300, 400);
        var extractor = craftExtractor();
        place(controllerItem(base), STORAGE);
        var controller = assertInstanceOf(TileEntityStorageController.class, world.getTileEntity(STORAGE));
        var remote = craftRemote();

        var fireEssence = obtainAfritEssence(ore, pickaxe);
        buildCircle("craft_afrit");
        var usedAfrit = operate(afritMiner(usedDjinni, fireEssence), 200, 800);

        var waterEssence = obtainMaridEssence();
        buildCircle("craft_marid");
        var usedMarid = operate(maridMiner(usedAfrit, star, waterEssence), 100, 1600);
        buildCircle("summon_foliot");
        offer(new ItemStack(Blocks.COAL_BLOCK), new ItemStack(Blocks.FURNACE), obtainTallow().splitStack(1));
        start("summon_foliot_smelter", bindingBook("foliot"));
        var smelter = checkWorker(finish(), SpiritTier.FOLIOT, SpiritJobType.SMELTER, ModItems.BOOK_OF_CALLING_FOLIOT_SMELTER);
        processGold(usedMarid, extractor, stage.crusher(), smelter, controller);
        int drops = world.drops.size();
        craftGoldBlocksRemotely(controller, remote);
        assertEquals(2, player.inventory.mainInventory.stream().filter(s -> s.getItem() == Item.getItemFromBlock(Blocks.GOLD_BLOCK))
                .mapToInt(ItemStack::getCount).sum());
        assertTrue(ItemStorageRemote.getCraftingMatrix(remote).stream().allMatch(ItemStack::isEmpty));
        assertEquals(drops, world.drops.size());
    }

    private void processGold(ItemStack miner, ItemStack extractor, EntityFoliotJob crusher, EntityFoliotJob smelter,
            TileEntityStorageController controller) throws Exception {
        place(new ItemStack(Blocks.CHEST), ORE_CHEST);
        place(new ItemStack(Blocks.CHEST), DUST_CHEST);
        place(extractor, SHAFT.down());
        var ores = assertInstanceOf(TileEntityChest.class, world.getTileEntity(ORE_CHEST));
        var dusts = assertInstanceOf(TileEntityChest.class, world.getTileEntity(DUST_CHEST));
        int drops = world.drops.size();
        shaft.setInventorySlotContents(0, miner);
        world.rand.setSeed(199);
        tickShaft(301);
        assertEquals(4, miner.getItemDamage());
        assertFalse(shaft.hasOutputs());
        assertSame(Item.getItemFromBlock(Blocks.GOLD_ORE), ores.getStackInSlot(0).getItem());
        assertEquals(3, ores.getStackInSlot(0).getCount());
        runWorker(crusher, ORE_CHEST, DUST_CHEST, 3 * 30);
        assertTrue(ores.isEmpty());
        assertSame(ModItems.GOLD_DUST, dusts.getStackInSlot(0).getItem());
        assertEquals(18, dusts.getStackInSlot(0).getCount());
        runWorker(smelter, DUST_CHEST, STORAGE, 18 * 210);
        assertTrue(dusts.isEmpty());
        assertEquals(18, controller.getAvailableAmount(s -> s.getItem() == Items.GOLD_INGOT));
        assertEquals(drops, world.drops.size());
    }

    private void runWorker(EntityFoliotJob worker, BlockPos from, BlockPos to, int ticks) throws Exception {
        var book = world.drops.stream().map(drop -> drop.getItem())
                .filter(stack -> worker.getUniqueID().equals(ItemNBTUtil.getSpiritEntityUUID(stack)))
                .findFirst().orElseThrow();
        var calling = assertInstanceOf(ItemBookOfCallingFoliotJob.class, book.getItem());
        player.setHeldItem(EnumHand.MAIN_HAND, book);
        player.setSneaking(true);
        calling.setBookConfiguration(book, BookOfCallingMode.SET_EXTRACT, null);
        assertEquals(EnumActionResult.SUCCESS, calling.onItemUse(player, world, from, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        calling.setBookConfiguration(book, BookOfCallingMode.SET_DEPOSIT, null);
        assertEquals(EnumActionResult.SUCCESS, calling.onItemUse(player, world, to, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        player.setSneaking(false);
        assertTrue(calling.bindToSpirit(book, worker));
        assertEquals(from, worker.getExtractPos());
        assertEquals(to, worker.getDepositPos());
        worker.setPosition(from.getX() + 1.5, from.getY(), from.getZ() + .5);
        var update = EntityFoliotJob.class.getDeclaredMethod("updateJob");
        update.setAccessible(true);
        for (int i = 0; i < ticks; i++) {
            world.setTotalWorldTime(world.getTotalWorldTime() + 1);
            worker.ticksExisted++;
            update.invoke(worker);
        }
        assertTrue(worker.getHeldItemMainhand().isEmpty());
    }

    @Test
    void shiftCraftStopsAtTheLastFreeSpaceAndKeepsTheRefill() throws Exception {
        place(new ItemStack(ModBlocks.STORAGE_CONTROLLER), STORAGE);
        var controller = (TileEntityStorageController) world.getTileEntity(STORAGE);
        assertTrue(controller.insertIntoStorage(new ItemStack(Items.GOLD_INGOT, 18), false).isEmpty());
        for (int slot = 1; slot < player.inventory.mainInventory.size(); slot++) {
            player.inventory.setInventorySlotContents(slot, new ItemStack(Blocks.STONE, 64));
        }
        player.inventory.setInventorySlotContents(1, new ItemStack(Blocks.GOLD_BLOCK, 63));
        var remote = new ItemStack(ModItems.STORAGE_REMOTE);
        craftGoldBlocksRemotely(controller, remote);
        assertEquals(64, player.inventory.getStackInSlot(1).getCount());
        assertTrue(world.drops.isEmpty(), "Excess crafts must not spill to the ground");
        var refill = ItemStorageRemote.getCraftingMatrix(remote);
        assertEquals(9, refill.size());
        assertTrue(refill.stream().allMatch(s -> s.getItem() == Items.GOLD_INGOT && s.getCount() == 1));
        var reopened = new ContainerStorageController(player.inventory, controller, player.inventory.currentItem);
        player.openContainer = reopened;
        assertFalse(reopened.getCraftMatrix().isEmpty());
        reopened.clearCraftingMatrixAndReturn(player);
        reopened.onContainerClosed(player);
        assertEquals(9, controller.getAvailableAmount(s -> s.getItem() == Items.GOLD_INGOT));
        assertTrue(ItemStorageRemote.getCraftingMatrix(remote).stream().allMatch(ItemStack::isEmpty));
    }

    private void craftGoldBlocksRemotely(TileEntityStorageController controller, ItemStack remote) throws Exception {
        player.setPosition(STORAGE.getX(), STORAGE.getY(), STORAGE.getZ() + 1);
        player.setHeldItem(EnumHand.MAIN_HAND, remote);
        player.setSneaking(true);
        assertEquals(EnumActionResult.SUCCESS, remote.getItem().onItemUse(player, world, STORAGE, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        player.setSneaking(false);
        assertTrue(ItemStorageRemote.isLinkedToController(remote, world, STORAGE));
        player.setPosition(1, CENTER.getY(), 1);
        assertFalse(controller.isUsableByPlayer(player));
        var id = new ResourceLocation("minecraft", "gold_block");
        var recipes = (IForgeRegistryModifiable<IRecipe>) ForgeRegistries.RECIPES;
        boolean register = !recipes.containsKey(id);
        if (register) recipes.register(loadRecipe(id).setRegistryName(id));
        try {
            var container = new ContainerStorageController(player.inventory, controller, player.inventory.currentItem);
            player.openContainer = container;
            assertTrue(container.canInteractWith(player));
            assertTrue(container.setRecipeById(id, player));
            assertEquals(9, controller.getAvailableAmount(s -> s.getItem() == Items.GOLD_INGOT));
            assertSame(Item.getItemFromBlock(Blocks.GOLD_BLOCK), container.getCraftResultInventory().getStackInSlot(0).getItem());
            container.slotClick(0, 0, net.minecraft.inventory.ClickType.QUICK_MOVE, player);
            assertEquals(0, controller.getAvailableAmount(s -> s.getItem() == Items.GOLD_INGOT));
            assertEquals(container.getCraftMatrix().isEmpty(), container.getCraftResultInventory().isEmpty());
            container.onContainerClosed(player);
        } finally {
            if (register) recipes.remove(id);
        }
    }

    private ItemStack operate(ItemStack miner, int duration, int durability) {
        String name = ItemNBTUtil.getBoundSpiritName(miner);
        var recipe = DimensionalMineshaftRecipe.find(miner);
        assertNotNull(recipe);
        assertEquals(durability, miner.getMaxDamage());
        player.setHeldItem(EnumHand.MAIN_HAND, miner);
        var state = world.getBlockState(SHAFT);
        assertTrue(state.getBlock().onBlockActivated(world, SHAFT, state, player, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        assertTrue(player.getHeldItemMainhand().isEmpty());
        tickShaft(1);
        assertEquals(duration, shaft.getField(0));
        tickShaft(duration - 1);
        assertFalse(shaft.hasOutputs());
        assertEquals(0, shaft.getStackInSlot(0).getItemDamage());
        tickShaft(1);
        var output = shaft.takeFirstOutput();
        assertEquals(1, output.getCount());
        assertTrue(recipe.getOutputs().stream().anyMatch(o -> ItemStack.areItemsEqual(o.getStack(), output)));
        assertFalse(shaft.hasOutputs());
        var used = shaft.takeMiner();
        assertEquals(name, ItemNBTUtil.getBoundSpiritName(used));
        assertEquals(1, used.getItemDamage());
        return used;
    }
}
