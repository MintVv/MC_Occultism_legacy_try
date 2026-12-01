package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.occultism.occultism.api.common.data.GlobalBlockPos;
import com.occultism.occultism.container.ContainerStorageController;
import com.occultism.occultism.item.ItemStorageRemote;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.tileentity.TileEntityStableWormhole;
import com.occultism.occultism.tileentity.TileEntityStorageController;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RemoteStorageFlowTest {
    private static final BlockPos TARGET = new BlockPos(40, 0, 0);
    private static final BlockPos PORTAL = new BlockPos(2, 0, 0);
    private RemoteWorld world;
    private TileEntityStorageController controller;
    private TestPlayer player;
    private ItemStack remote;
    private ContainerStorageController container;

    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
    }

    @BeforeEach
    void setup() {
        world = new RemoteWorld(0);
        controller = new TileEntityStorageController();
        controller.setWorld(world);
        controller.setPos(TARGET);
        world.tiles.put(TARGET, controller);
        world.states.put(TARGET, ModBlocks.STORAGE_CONTROLLER.getDefaultState());
        player = new TestPlayer(world);
        player.setPosition(0.5, 0.5, 0.5);
        remote = linkedRemote(Items.IRON_INGOT, 3);
        player.inventory.setInventorySlotContents(0, remote);
        container = new ContainerStorageController(player.inventory, controller, 0);
        player.openContainer = container;
    }

    @Test
    void realRemoteContainerCanAccessLoadedTargetBeyondNormalDistance() {
        assertFalse(controller.isUsableByPlayer(player));
        assertTrue(container.canInteractWith(player));
        assertTrue(container.canUpdateStorageSettings(player));
        player.inventory.setInventorySlotContents(9, new ItemStack(Items.GOLD_INGOT, 5));
        assertTrue(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
        assertEquals(1, container.getCraftMatrix().getStackInSlot(0).getCount());
        assertEquals(Items.GOLD_INGOT, container.getCraftMatrix().getStackInSlot(0).getItem());
        assertEquals(4, player.inventory.getStackInSlot(9).getCount());
        assertEquals(3, controller.getAvailableAmount(stack -> stack.getItem() == Items.IRON_INGOT));
    }

    @Test
    void excessiveTemplateCountTransfersOnlyOneAvailableItemPerSlot() {
        controller.insertIntoStorage(new ItemStack(Items.GOLD_INGOT, 5), false);
        NBTTagCompound template = template(Items.GOLD_INGOT, 100);
        assertTrue(container.setRecipeFromNBT(template, player));
        assertEquals(1, container.getCraftMatrix().getStackInSlot(0).getCount());
        assertEquals(4, controller.getAvailableAmount(stack -> stack.getItem() == Items.GOLD_INGOT));
        assertTrue(container.setRecipeFromNBT(template, player));
        assertEquals(1, container.getCraftMatrix().getStackInSlot(0).getCount());
        assertEquals(4, controller.getAvailableAmount(stack -> stack.getItem() == Items.GOLD_INGOT));
        container.onContainerClosed(player);
        assertEquals(1, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getCount());
    }

    @Test
    void unloadedOrReplacedControllerRejectsRecipeMutation() {
        world.unloaded.add(TARGET);
        assertFalse(container.canInteractWith(player));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
        world.unloaded.clear();
        TileEntityStorageController replacement = new TileEntityStorageController();
        replacement.setWorld(world);
        replacement.setPos(TARGET);
        world.tiles.put(TARGET, replacement);
        assertFalse(container.canInteractWith(player));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
        assertEquals(3, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getCount());
    }

    @Test
    void movingRemoteToAnotherSlotInvalidatesTheOpenedContainer() {
        player.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        player.inventory.setInventorySlotContents(1, remote);
        assertFalse(container.canInteractWith(player));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
        container.onContainerClosed(player);
        assertEquals(3, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getCount());
    }

    @Test
    void anotherRemoteWithSameLinkDoesNotAuthorizeOldContainer() {
        ItemStack replacement = remote.copy();
        player.inventory.setInventorySlotContents(0, replacement);
        assertFalse(container.canInteractWith(player));
        assertFalse(container.canUpdateStorageSettings(player));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
    }

    @Test
    void closingOldContainerNeverOverwritesReplacementRemotesMatrixOrOrder() {
        container.getOrderInventory().setInventorySlotContents(0, new ItemStack(Items.STICK, 4));
        container.syncOrderStackToController();
        ItemStack replacement = linkedRemote(Items.EMERALD, 7);
        ItemStorageRemote.setOrderStack(replacement, new ItemStack(Items.DIAMOND, 9));
        player.inventory.setInventorySlotContents(0, replacement);
        container.onContainerClosed(player);
        assertEquals(Items.EMERALD, ItemStorageRemote.getCraftingMatrix(replacement).getFirst().getItem());
        assertEquals(7, ItemStorageRemote.getCraftingMatrix(replacement).getFirst().getCount());
        assertEquals(Items.DIAMOND, ItemStorageRemote.getOrderStack(replacement).getItem());
        assertEquals(9, ItemStorageRemote.getOrderStack(replacement).getCount());
        assertEquals(3, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getCount());
        assertEquals(4, ItemStorageRemote.getOrderStack(remote).getCount());
    }

    @Test
    void removedRemoteCannotAuthorizePlayerShiftDepositIntoDetachedTarget() {
        player.inventory.setInventorySlotContents(9, new ItemStack(Items.GOLD_INGOT, 12));
        player.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        assertFalse(container.canInteractWith(player));
        container.transferStackInSlot(player, 11);
        assertEquals(12, player.inventory.getStackInSlot(9).getCount());
        assertEquals(0, controller.getAvailableAmount(stack -> stack.getItem() == Items.GOLD_INGOT));
    }

    @Test
    void invalidRemoteCannotTakeMatrixThroughSlotClick() {
        player.inventory.setInventorySlotContents(0, ItemStack.EMPTY);
        container.slotClick(1, 0, ClickType.PICKUP, player);
        assertTrue(player.inventory.getItemStack().isEmpty());
        assertEquals(3, container.getCraftMatrix().getStackInSlot(0).getCount());
    }

    @Test
    void differentPlayerCannotUseOwnersContainerOrChangeItsRemote() {
        TestPlayer intruder = new TestPlayer(world);
        intruder.inventory.setInventorySlotContents(0, linkedRemote(Items.DIAMOND, 2));
        assertFalse(container.canInteractWith(intruder));
        assertFalse(container.canUpdateStorageSettings(intruder));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), intruder));
    }

    @Test
    void detachedControllerCloseLeavesMatrixOnlyInTheDroppedController() {
        player.setPosition(40.5, 0.5, 0.5);
        ContainerStorageController direct = new ContainerStorageController(player.inventory, controller);
        assertTrue(direct.canInteractWith(player));
        direct.getCraftMatrix().setInventorySlotContents(0, new ItemStack(Items.IRON_INGOT, 6));
        NonNullList<ItemStack> drops = NonNullList.create();
        ModBlocks.STORAGE_CONTROLLER.getDrops(drops, world, TARGET, world.getBlockState(TARGET), 0);
        world.tiles.remove(TARGET);
        direct.onContainerClosed(player);
        direct.onContainerClosed(player);
        assertTrue(direct.getCraftMatrix().getStackInSlot(0).isEmpty());
        assertEquals(0, controller.getAvailableAmount(stack -> stack.getItem() == Items.IRON_INGOT));
        assertEquals(0, countInPlayer(Items.IRON_INGOT));
        TileEntityStorageController restored = new TileEntityStorageController();
        restored.readInventoryFromStack(drops.getFirst());
        assertEquals(6, restored.getCraftingMatrixSlot(0).getCount());
        assertEquals(Items.IRON_INGOT, restored.getCraftingMatrixSlot(0).getItem());
    }

    @Test
    void unloadedControllerCloseKeepsPersistedMatrixWithoutReadingItsTile() {
        player.setPosition(40.5, 0.5, 0.5);
        ContainerStorageController direct = new ContainerStorageController(player.inventory, controller);
        direct.getCraftMatrix().setInventorySlotContents(0, new ItemStack(Items.IRON_INGOT, 6));
        world.unloaded.add(TARGET);
        direct.onContainerClosed(player);
        assertTrue(direct.getCraftMatrix().getStackInSlot(0).isEmpty());
        assertEquals(6, controller.getCraftingMatrixSlot(0).getCount());
        assertEquals(0, countInPlayer(Items.IRON_INGOT));
    }

    @Test
    void hotbarSwapOnAnotherSlotCannotMoveTheOpeningRemote() {
        player.inventory.setInventorySlotContents(9, new ItemStack(Items.GOLD_INGOT, 12));
        container.slotClick(11, 0, ClickType.SWAP, player);
        assertSame(remote, player.inventory.getStackInSlot(0));
        assertEquals(12, player.inventory.getStackInSlot(9).getCount());
        assertTrue(container.canInteractWith(player));
    }

    @Test
    void staleCloseCannotRestoreIngredientsAlreadyReturnedByAnotherTerminal() {
        player.setPosition(40.5, 0.5, 0.5);
        ContainerStorageController first = new ContainerStorageController(player.inventory, controller);
        first.getCraftMatrix().setInventorySlotContents(0, new ItemStack(Items.IRON_INGOT, 6));
        ContainerStorageController second = new ContainerStorageController(player.inventory, controller);
        assertEquals(6, second.getCraftMatrix().getStackInSlot(0).getCount());
        first.onContainerClosed(player);
        second.onContainerClosed(player);
        assertEquals(6, controller.getAvailableAmount(stack -> stack.getItem() == Items.IRON_INGOT));
        assertTrue(controller.getCraftingMatrixSlot(0).isEmpty());
    }

    @Test
    void wormholeAccessRequiresLoadedOriginalPortalInPlayersWorld() {
        TileEntityStableWormhole portal = portal();
        container = new ContainerStorageController(player.inventory, controller, portal);
        assertTrue(container.canInteractWith(player));
        world.unloaded.add(PORTAL);
        assertFalse(container.canInteractWith(player));
        world.unloaded.clear();
        world.tiles.remove(PORTAL);
        assertFalse(container.canInteractWith(player));
    }

    @Test
    void crossDimensionWormholeUsesTargetWorldButRequiresProximityToSource() {
        RemoteWorld source = new RemoteWorld(-1);
        TileEntityStableWormhole portal = new TileEntityStableWormhole();
        portal.setWorld(source);
        portal.setPos(PORTAL);
        portal.setLinkedStorageControllerPosition(new GlobalBlockPos(TARGET, 0));
        source.tiles.put(PORTAL, portal);
        source.states.put(PORTAL, ModBlocks.STABLE_WORMHOLE.getDefaultState());
        player.world = source;
        container = new ContainerStorageController(player.inventory, controller, portal);
        assertTrue(container.canInteractWith(player));
        player.setPosition(30, 0, 0);
        assertFalse(container.canInteractWith(player));
        player.setPosition(2.5, 0, 0.5);
        portal.setLinkedStorageControllerPosition(new GlobalBlockPos(TARGET, -1));
        assertFalse(container.canInteractWith(player));
    }

    @Test
    void relinkedRemoteCannotSendRecipeMutationToOldController() {
        ItemStorageRemote.setLinkedController(remote, new GlobalBlockPos(TARGET.east(), 0));
        assertFalse(container.canInteractWith(player));
        assertFalse(container.setRecipeFromNBT(template(Items.GOLD_INGOT, 1), player));
        assertEquals(3, ItemStorageRemote.getCraftingMatrix(remote).getFirst().getCount());
    }

    private ItemStack linkedRemote(net.minecraft.item.Item item, int count) {
        ItemStack result = new ItemStack(ModItems.STORAGE_REMOTE);
        ItemStorageRemote.setLinkedController(result, new GlobalBlockPos(TARGET, 0));
        ItemStorageRemote.setCraftingMatrix(result, List.of(new ItemStack(item, count)));
        return result;
    }

    private NBTTagCompound template(net.minecraft.item.Item item, int count) {
        NBTTagCompound result = new NBTTagCompound();
        NBTTagList alternatives = new NBTTagList();
        if (count < 1 || count > Byte.MAX_VALUE) {
            throw new IllegalArgumentException("Count cannot round-trip through 1.12 ItemStack NBT: " + count);
        }
        NBTTagCompound cost = new ItemStack(item, count).writeToNBT(new NBTTagCompound());
        assertEquals(count, new ItemStack(cost).getCount());
        alternatives.appendTag(cost);
        result.setTag("s0", alternatives);
        return result;
    }

    private TileEntityStableWormhole portal() {
        TileEntityStableWormhole portal = new TileEntityStableWormhole();
        portal.setWorld(world);
        portal.setPos(PORTAL);
        portal.setLinkedStorageControllerPosition(new GlobalBlockPos(TARGET, 0));
        world.tiles.put(PORTAL, portal);
        world.states.put(PORTAL, ModBlocks.STABLE_WORMHOLE.getDefaultState());
        return portal;
    }

    private int countInPlayer(net.minecraft.item.Item item) {
        return player.inventory.mainInventory.stream().filter(stack -> stack.getItem() == item)
                .mapToInt(ItemStack::getCount).sum();
    }

    private static final class RemoteWorld extends RitualTestWorld {
        private RemoteWorld(int dimension) {
            super(false);
            provider.setDimension(dimension);
        }

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            if (!isBlockLoaded(pos)) {
                throw new AssertionError("Read unloaded tile " + pos);
            }
            return super.getTileEntity(pos);
        }
    }

    private static final class TestPlayer extends EntityPlayer {
        private TestPlayer(World world) {
            super(world, new GameProfile(UUID.randomUUID(), "remote_flow_test"));
        }

        @Override
        public boolean isSpectator() { return false; }

        @Override
        public boolean isCreative() { return false; }
    }
}
