package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.occultism.occultism.block.BlockStableWormhole;
import com.occultism.occultism.block.BlockStorageStabilizer;
import com.occultism.occultism.config.ModConfig;
import com.occultism.occultism.container.ContainerStorageController;
import com.occultism.occultism.item.ItemBlockStableWormhole;
import com.occultism.occultism.item.ItemBlockStorageController;
import com.occultism.occultism.item.ItemStorageRemote;
import com.occultism.occultism.tileentity.TileEntityStableWormhole;
import com.occultism.occultism.network.MessageUpdateStacks;
import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import com.occultism.occultism.tileentity.TileEntityStorageController;
import io.netty.buffer.Unpooled;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HighTierStorageFlowTest extends AncientProgressionFixture {
    private static final BlockPos BASE = CENTER.south(32);
    private static final int[] BONUS = {0, 256, 512, 1024, 2048, 4096};
    private static final int STABILIZED = 128 + 8 * 4096;

    @BeforeAll
    static void registerStorage() {
        if (TileEntity.getKey(TileEntityStorageController.class) == null) {
            TileEntity.register("occultism:storage_controller", TileEntityStorageController.class);
        }
        if (TileEntity.getKey(TileEntityStableWormhole.class) == null) {
            TileEntity.register("occultism:stable_wormhole", TileEntityStableWormhole.class);
        }
    }

    @Test
    void upgradeSixStabilizersAndMoveLoadedStorageToTheAncientMineshaft() throws Exception {
        var ancient = reachAncient();
        var circles = List.of("craft_djinni", "summon_unbound_afrit", "craft_afrit", "summon_unbound_marid", "craft_marid");
        buildCircle("possess_foliot");
        collectSkulls(circles);
        collectWitherSkulls(18 + symbolCount(circles, '4'));
        var beacons = new ItemStack[6];
        for (int i = 0; i < 6; i++) beacons[i] = beacon();
        buildCircle("craft_foliot");
        var base = storageBase();
        var portal = craftWormhole();
        var tiers = new ItemStack[6];
        var blaze = crush(crusher, new ItemStack(Items.BLAZE_ROD));
        for (int i = 0; i < 6; i++) {
            var frame = craft("storage_stabilizer_tier0" + suffix(i), i % 2 == 0 ? pedestal() : darkPedestal());
            assertEquals(0, TileEntityStorageController.getSlotsForStabilizerBlock(Block.getBlockFromItem(frame.getItem())));
            tiers[i] = upgrade(i, 1, "foliot", frame, new ItemStack(FfdContent.item("copper_block")),
                    blaze.splitStack(1), crystal());
        }
        buildCircle("craft_djinni");
        for (char glyph : "WLXO".toCharArray()) repairChalk(glyph);
        var remote = craftRemote();
        assertFalse(ItemStorageRemote.isLinkedToController(remote, world, ORE_CHEST));
        var controller = install(controllerItem(base), BASE);
        assertEquals(128, controller.getStorageSlotCount());
        checkTier(controller, craft("storage_stabilizer_tier0", pedestal()), 0);
        for (int i = 0; i < 6; i++) {
            checkTier(controller, tiers[i], 1);
            var silver = new ItemStack[9];
            for (int slot = 0; slot < 9; slot++) silver[slot] = silver();
            tiers[i] = upgrade(i, 2, "djinni", tiers[i], craft("silver_block", silver), new ItemStack(Items.GHAST_TEAR), gem(), gem());
            checkTier(controller, tiers[i], 2);
        }
        var essence = new ItemStack[6];
        for (int i = 0; i < 6; i++) essence[i] = obtainAfritEssence(ore, pickaxe);
        buildCircle("craft_afrit");
        for (int i = 0; i < 6; i++) {
            tiers[i] = upgrade(i, 3, "afrit", tiers[i], vanillaBlock("gold_block", Items.GOLD_INGOT),
                    new ItemStack(Items.TOTEM_OF_UNDYING), crystal(), essence[i]);
            checkTier(controller, tiers[i], 3);
        }
        for (int i = 0; i < 6; i++) essence[i] = obtainMaridEssence();
        buildCircle("craft_marid");
        var dragonyst = new ItemStack[6];
        for (int i = 0; i < 6; i++) {
            tiers[i] = upgrade(i, 4, "marid", tiers[i], iesniumBlock(), beacons[i], crystal(), crystal(), essence[i]);
            checkTier(controller, tiers[i], 4);
            dragonyst[i] = dragonystDust();
        }
        buildCircle(CONTACT);
        for (int i = 0; i < 6; i++) {
            var apple = craft("minecraft:golden_apple", gold(), gold(), gold(), gold(), new ItemStack(Items.APPLE),
                    gold(), gold(), gold(), gold());
            offer(noteBlock(), new ItemStack(FfdContent.item("netherite_block")),
                    new ItemStack(FfdContent.item("crying_obsidian")), iesniumBlock(), crystal(), crystal(), apple, dragonyst[i]);
            start("misc_stabilizer_tier5" + suffix(i), tiers[i]);
            sacrifice(new EntityEnderman(world));
            tiers[i] = result();
            assertEquals("storage_stabilizer_tier5" + suffix(i), tiers[i].getItem().getRegistryName().getPath());
            checkTier(controller, tiers[i], 5);
        }
        var portable = expandAndMove(controller, tiers);
        var stabilized = upgradeController(portable, tiers);
        var target = install(stabilized, ORE_CHEST);
        assertEquals(STABILIZED, target.getStorageSlotCount());
        assertSavedInventory(target);
        place(ancient.extractor(), SHAFT.down());
        shaft.setInventorySlotContents(0, ancient.miner());
        var ore = Item.getItemFromBlock(Blocks.DIAMOND_ORE);
        var previous = target.getMessageUpdateStacks();
        int before = world.drops.size();
        for (int cycle = 0; cycle < 120; cycle++) {
            selectOutput(ancient.miner(), ore);
            tickShaft(cycle == 0 ? 16 : 15);
        }
        assertEquals(120, ancient.miner().getItemDamage());
        assertEquals(1080, target.getAvailableAmount(s -> s.getItem() == ore));
        assertEquals(1024, target.getStackInSlot(0).getCount());
        assertEquals(56, target.getStackInSlot(1).getCount());
        assertFalse(shaft.hasOutputs());
        assertEquals(before, world.drops.size());
        assertNotSame(previous, target.getMessageUpdateStacks());
        assertSavedInventory(target);
        checkLinkedTerminals(target, remote, portal, ore);
    }

    private void link(ItemStack item, BlockPos pos) {
        player.setPosition(pos.getX(), pos.getY(), pos.getZ() + 1);
        player.setHeldItem(EnumHand.MAIN_HAND, item);
        player.setSneaking(true);
        assertEquals(EnumActionResult.SUCCESS, item.getItem().onItemUse(player, world, pos, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        player.setSneaking(false);
    }

    private TileEntityStableWormhole placePortal(BootstrapWorld source, BlockPos pos, ItemStack stack) {
        var item = assertInstanceOf(ItemBlockStableWormhole.class, stack.getItem());
        assertTrue(item.placeBlockAt(stack, player, source, pos, EnumFacing.UP, .5F, 1F, .5F, item.getBlock().getDefaultState()));
        assertTrue(source.getBlockState(pos).getValue(BlockStableWormhole.LINKED));
        var placed = (TileEntityStableWormhole) source.getTileEntity(pos);
        var saved = placed.writeToNBT(new NBTTagCompound());
        var portal = new TileEntityStableWormhole() {
            @Override protected World resolveTargetWorld() { return HighTierStorageFlowTest.this.world; }
        };
        portal.setWorld(source);
        portal.readFromNBT(saved);
        source.tiles.put(pos, portal);
        return portal;
    }

    private void checkLinkedTerminals(TileEntityStorageController target, ItemStack remote, ItemStack portalItem, Item ore) {
        link(portalItem, target.getPos());
        link(remote, target.getPos());
        var source = new BootstrapWorld();
        source.provider.setDimension(-1);
        player.world = source;
        var pos = CENTER.west(2);
        player.setPosition(0, 64, 0);
        var portal = placePortal(source, pos, portalItem);
        assertTrue(portal.isLinkedToController(world, target.getPos()));
        assertSame(target, portal.getLinkedStorageController());
        assertTrue(ItemStorageRemote.isLinkedToController(remote, world, target.getPos()));
        var terminal = new ContainerStorageController(player.inventory, target, player.inventory.currentItem);
        var viaPortal = new ContainerStorageController(player.inventory, target, portal);
        assertTrue(terminal.canInteractWith(player));
        assertTrue(viaPortal.canInteractWith(player));
        assertEquals(STABILIZED, terminal.getStorageSize());
        assertEquals(STABILIZED, viaPortal.getStorageSize());
        var recipe = new NBTTagCompound();
        var alternatives = new NBTTagList();
        alternatives.appendTag(new ItemStack(ore).writeToNBT(new NBTTagCompound()));
        recipe.setTag("s0", alternatives);
        assertTrue(terminal.setRecipeFromNBT(recipe, player));
        assertSame(ore, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getItem());
        assertEquals(1079, target.getAvailableAmount(s -> s.getItem() == ore));
        assertEquals(257, viaPortal.getCraftMatrix().getStackInSlot(7).getCount());
        assertEquals(333, viaPortal.getOrderStack().getCount());
        IItemHandler handler = portal.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
        assertNotNull(handler);
        assertEquals(9, handler.extractItem(0, 9, true).getCount());
        assertEquals(1079, target.getAvailableAmount(s -> s.getItem() == ore));
        var extracted = handler.extractItem(0, 9, false);
        assertSame(ore, extracted.getItem());
        assertEquals(1070, target.getAvailableAmount(s -> s.getItem() == ore));
        world.unloaded.add(target.getPos());
        assertFalse(terminal.canInteractWith(player));
        assertFalse(viaPortal.canInteractWith(player));
        assertFalse(terminal.setRecipeFromNBT(recipe, player));
        assertNull(portal.getLinkedStorageController());
        assertTrue(portal.hasLinkedController());
        assertTrue(handler.extractItem(0, 1, false).isEmpty());
        assertEquals(9, handler.insertItem(0, extracted, false).getCount());
        world.unloaded.clear();
        assertTrue(handler.insertItem(0, extracted, false).isEmpty());
        terminal.clearCraftingMatrixAndReturn(player);
        assertEquals(1080, target.getAvailableAmount(s -> s.getItem() == ore));
        terminal.onContainerClosed(player);
        viaPortal.onContainerClosed(player);
        assertEquals(257, target.getAvailableAmount(s -> s.getItem() == Items.EMERALD));
        var state = source.getBlockState(pos);
        assertTrue(state.getBlock().removedByPlayer(state, source, pos, player, true));
        state.getBlock().harvestBlock(source, player, pos, state, portal, new ItemStack(Items.DIAMOND_PICKAXE));
        assertEquals(1, source.drops.size());
        var movedItem = new ItemStack(source.drops.getFirst().getItem().writeToNBT(new NBTTagCompound()));
        var moved = placePortal(source, pos.east(), movedItem);
        assertSame(target, moved.getLinkedStorageController());
        assertTrue(handler.extractItem(0, 1, false).isEmpty());
        assertEquals(1080, target.getAvailableAmount(s -> s.getItem() == ore));
        player.world = world;
    }

    @Test
    void detachedOrUnloadedWormholeCannotUseCachedInventory() {
        var target = install(new ItemStack(ModBlocks.STORAGE_CONTROLLER_STABILIZED), BASE);
        target.insertIntoStorage(new ItemStack(Items.IRON_INGOT, 80), false);
        var source = new BootstrapWorld();
        source.provider.setDimension(-1);
        var stack = new ItemStack(ModBlocks.STABLE_WORMHOLE);
        link(stack, BASE);
        var portal = placePortal(source, CENTER, stack);
        IItemHandler cached = portal.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
        assertNotNull(cached);
        assertEquals(80, cached.getStackInSlot(0).getCount());
        world.unloaded.add(BASE);
        assertTrue(cached.extractItem(0, 1, false).isEmpty());
        world.unloaded.clear();
        source.unloaded.add(CENTER);
        assertEquals(0, cached.getSlots());
        source.unloaded.clear();
        assertEquals(80, cached.getStackInSlot(0).getCount());
        var replacement = install(new ItemStack(ModBlocks.STORAGE_CONTROLLER), BASE);
        assertSame(replacement, portal.getLinkedStorageController());
        assertTrue(cached.extractItem(0, 1, false).isEmpty());
        assertEquals(80, target.getStackInSlot(0).getCount());
        world.setBlockToAir(BASE);
        assertNull(portal.getLinkedStorageController());
        assertFalse(portal.hasLinkedController());
        assertFalse(source.getBlockState(CENTER).getValue(BlockStableWormhole.LINKED));
    }

    private String suffix(int index) { return index % 2 == 0 ? "" : "_dark"; }

    private ItemStack upgrade(int index, int tier, String spirit, ItemStack... costs) throws Exception {
        String id = "storage_stabilizer_tier" + tier + suffix(index);
        var item = Item.getByNameOrId("occultism:" + id);
        assertNotNull(item, id);
        return ritualProduct("craft_stabilizer_tier" + tier + suffix(index), bindingBook(spirit), item, costs);
    }

    private ItemStack result() {
        var results = finish();
        assertEquals(1, results.size());
        var stack = assertInstanceOf(EntityItem.class, results.getFirst()).getItem();
        assertEquals(1, stack.getCount());
        return stack;
    }

    private ItemStack darkPedestal() throws Exception {
        var rock = burn(new ItemStack(Blocks.STONE, 6, 3));
        return craft("otherstone_pedestal_silver", rock.splitStack(1), ItemStack.EMPTY, rock.splitStack(1),
                ItemStack.EMPTY, rock.splitStack(1), ItemStack.EMPTY, rock.splitStack(1), rock.splitStack(1), rock.splitStack(1));
    }

    private ItemStack iesniumBlock() throws Exception {
        var ingots = new ItemStack[9];
        for (int slot = 0; slot < 9; slot++) ingots[slot] = iesnium();
        return craft("iesnium_block", ingots);
    }

    private ItemStack noteBlock() throws Exception {
        var plank = new ItemStack(Blocks.PLANKS);
        return craft("minecraft:noteblock", plank, plank, plank, plank, new ItemStack(Items.REDSTONE), plank, plank, plank, plank);
    }

    private ItemStack beacon() throws Exception {
        var glass = new ItemStack(Blocks.GLASS);
        var obsidian = new ItemStack(Blocks.OBSIDIAN);
        return craft("minecraft:beacon", glass, glass, glass, glass, obtainNetherStar(), glass, obsidian, obsidian, obsidian);
    }

    private ItemStack craftWormhole() throws Exception {
        var frame = craft("otherstone_frame", stone(), stone(), stone(), stone(), ItemStack.EMPTY, stone(), stone(), stone(), stone());
        var portal = craft("wormhole_frame", ItemStack.EMPTY, gold(), ItemStack.EMPTY, gold(), frame, gold(), ItemStack.EMPTY, gold());
        return ritualProduct("craft_stable_wormhole", bindingBook("foliot"), Item.getItemFromBlock(ModBlocks.STABLE_WORMHOLE),
                portal, new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.QUARTZ), new ItemStack(Items.QUARTZ), gold(), gold());
    }

    private TileEntityStorageController install(ItemStack stack, BlockPos pos) {
        var item = assertInstanceOf(ItemBlockStorageController.class, stack.getItem());
        assertTrue(item.placeBlockAt(stack, player, world, pos, EnumFacing.UP, .5F, 1F, .5F, item.getBlock().getDefaultState()));
        return assertInstanceOf(TileEntityStorageController.class, world.getTileEntity(pos));
    }

    private void attach(BlockPos base, EnumFacing direction, ItemStack stack) {
        var block = assertInstanceOf(BlockStorageStabilizer.class, Block.getBlockFromItem(stack.getItem()));
        var pos = base.up().offset(direction, 5);
        var state = block.getStateForPlacement(world, pos, direction.getOpposite(), .5F, 1F, .5F, 0, player);
        world.setBlockState(pos, state, 3);
        block.onBlockAdded(world, pos, state);
    }

    private void detach(BlockPos base, EnumFacing direction) {
        var pos = base.up().offset(direction, 5);
        var state = world.getBlockState(pos);
        world.setBlockToAir(pos);
        state.getBlock().breakBlock(world, pos, state);
    }

    private void checkTier(TileEntityStorageController controller, ItemStack stabilizer, int tier) {
        attach(BASE, EnumFacing.UP, stabilizer);
        assertEquals(128 + BONUS[tier], controller.getStorageSlotCount(), "tier " + tier);
        detach(BASE, EnumFacing.UP);
        assertEquals(128, controller.getStorageSlotCount());
    }

    private ItemStack harvest(TileEntityStorageController controller) {
        var pos = controller.getPos();
        var state = world.getBlockState(pos);
        var block = state.getBlock();
        int before = world.drops.size();
        assertTrue(block.removedByPlayer(state, world, pos, player, true));
        block.harvestBlock(world, player, pos, state, controller, new ItemStack(Items.DIAMOND_PICKAXE));
        assertTrue(world.isAirBlock(pos));
        assertEquals(before + 1, world.drops.size());
        return new ItemStack(world.drops.getLast().getItem().writeToNBT(new NBTTagCompound()));
    }

    private ItemStack expandAndMove(TileEntityStorageController controller, ItemStack[] tiers) {
        for (var dir : EnumFacing.values()) attach(BASE, dir, tiers[dir.getIndex()]);
        assertEquals(24704, controller.getStorageSlotCount());
        var stack = new ItemStack(Items.DIAMOND, 1024);
        stack.setStackDisplayName("high slot");
        assertTrue(controller.getStorageItemHandler().insertItem(24703, stack, false).isEmpty());
        controller.setCraftingMatrixSlot(7, new ItemStack(Items.EMERALD, 257));
        controller.setOrderStack(new ItemStack(Items.GOLD_INGOT, 333));
        controller.setSearchQuery("high");
        var captured = controller.getVirtualStorageEntries("", null, null).getFirst();
        for (var dir : EnumFacing.values()) detach(BASE, dir);
        assertEquals(128, controller.getStorageSlotCount());
        assertTrue(controller.extractVirtualStack(captured, 1, false).isEmpty());
        assertTrue(controller.getStacks().isEmpty());
        var saved = controller.writeToNBT(new NBTTagCompound());
        var restored = new TileEntityStorageController();
        restored.setWorld(world);
        restored.readFromNBT(saved);
        world.tiles.put(BASE, restored);
        assertEquals(128, restored.getStorageSlotCount());
        assertTrue(restored.getStacks().isEmpty());
        var portable = harvest(restored);
        assertEquals(1024, TileEntityStorageController.getStoredItemCount(portable));
        var moved = install(portable, BASE.west(16));
        assertEquals(128, moved.getStorageSlotCount());
        for (var dir : EnumFacing.values()) attach(moved.getPos(), dir, tiers[dir.getIndex()]);
        assertSavedInventory(moved);
        for (var dir : EnumFacing.values()) detach(moved.getPos(), dir);
        return harvest(moved);
    }

    private void assertSavedInventory(TileEntityStorageController controller) {
        assertEquals(1024, controller.getStackInSlot(24703).getCount());
        assertEquals("high slot", controller.getStackInSlot(24703).getDisplayName());
        assertEquals(257, controller.getCraftingMatrixSlot(7).getCount());
        assertEquals(333, controller.getOrderStack().getCount());
        assertEquals("high", controller.getSearchQuery());
    }

    private ItemStack upgradeController(ItemStack portable, ItemStack[] tiers) throws Exception {
        offer(new ItemStack(ModBlocks.STORAGE_CONTROLLER), tiers[0], tiers[1], tiers[2], tiers[3], tiers[4], tiers[5],
                crush(new ItemStack(Items.ENDER_PEARL)), crush(new ItemStack(Items.ENDER_PEARL)));
        start("misc_stabilized_storage", noteBlock());
        var input = world.tiles.values().stream().filter(TileEntitySacrificialBowl.class::isInstance)
                .map(TileEntitySacrificialBowl.class::cast)
                .filter(b -> b.getStack().getItem() == Item.getItemFromBlock(ModBlocks.STORAGE_CONTROLLER)).findFirst().orElseThrow();
        var spare = input.removeStack();
        assertTrue(input.insertOffering(portable));
        sacrifice(new EntityShulker(world));
        for (int i = 0; i < 1000; i++) center().update();
        assertEquals(1024, TileEntityStorageController.getStoredItemCount(input.getStack()));
        var removed = input.removeStack();
        center().update();
        assertFalse(center().isRitualActive());
        assertSame(Item.getItemFromBlock(Blocks.NOTEBLOCK), world.drops.getLast().getItem().getItem());
        assertTrue(input.insertOffering(spare));
        start("misc_stabilized_storage", world.drops.getLast().getItem());
        assertSame(Item.getItemFromBlock(ModBlocks.STORAGE_CONTROLLER), input.removeStack().getItem());
        assertTrue(input.insertOffering(removed));
        sacrifice(new EntityShulker(world));
        for (int i = 0; i < 1000; i++) center().update();
        var saved = center().writeToNBT(new NBTTagCompound());
        assertEquals(0, saved.getInteger("ConsumedAdditionalIngredients"));
        var resumed = world.installBowl(CENTER, true);
        resumed.readFromNBT(saved);
        assertEquals(1000, resumed.getRitualProgress());
        var output = result();
        assertSame(Item.getItemFromBlock(ModBlocks.STORAGE_CONTROLLER_STABILIZED), output.getItem());
        assertEquals(1024, TileEntityStorageController.getStoredItemCount(output));
        return output;
    }

    @Test
    void builtInCapacityIgnoresExternalRaysAndSurvivesReload() {
        for (var block : List.of(ModBlocks.STORAGE_CONTROLLER_STABILIZED, ModBlocks.STORAGE_CONTROLLER_STABILIZED_DARK)) {
            var controller = install(new ItemStack(block), BASE);
            assertEquals(STABILIZED, controller.getMaxSlots());
            attach(BASE, EnumFacing.EAST, new ItemStack(ModBlocks.STORAGE_STABILIZER_TIER5));
            assertTrue(controller.findValidStabilizers().isEmpty());
            assertEquals(STABILIZED, controller.getMaxSlots());
            var handler = controller.getStorageItemHandler();
            assertTrue(handler.insertItem(STABILIZED - 1, new ItemStack(Items.IRON_INGOT, 1024), false).isEmpty());
            detach(BASE, EnumFacing.EAST);
            int old = ModConfig.STORAGE.stabilizerTier5Slots;
            try {
                ModConfig.STORAGE.stabilizerTier5Slots = 1024;
                controller.updateStabilizers();
                assertEquals(8320, handler.getSlots());
                assertTrue(controller.getStacks().isEmpty());
                controller.readFromNBT(controller.writeToNBT(new NBTTagCompound()));
            } finally {
                ModConfig.STORAGE.stabilizerTier5Slots = old;
            }
            controller.updateStabilizers();
            assertEquals(1024, handler.getStackInSlot(STABILIZED - 1).getCount());
            var moved = install(harvest(controller), BASE.north(16));
            assertEquals(STABILIZED, moved.getMaxSlots());
            assertEquals(1024, moved.getStackInSlot(STABILIZED - 1).getCount());
            world.setBlockToAir(moved.getPos());
        }
    }

    @Test
    void snapshotPreservesFullCapacityAndLargeAggregate() {
        var controller = install(new ItemStack(ModBlocks.STORAGE_CONTROLLER_STABILIZED), BASE);
        for (int slot = 0; slot < STABILIZED; slot++) {
            controller.setInventorySlotContents(slot, new ItemStack(Items.DIAMOND, 1024));
        }
        var buffer = Unpooled.buffer();
        try {
            controller.getMessageUpdateStacks().toBytes(buffer);
            var message = new MessageUpdateStacks();
            message.fromBytes(buffer);
            assertEquals(STABILIZED, message.getMaxSlots());
            assertEquals(STABILIZED, message.getUsedSlots());
            assertEquals(STABILIZED * 1024, message.getStacks().getFirst().getCount());
            assertTrue(message.isValid());
        } finally {
            buffer.release();
        }
    }
}
