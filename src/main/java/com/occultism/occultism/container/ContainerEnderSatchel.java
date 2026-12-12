package com.occultism.occultism.container;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

import javax.annotation.Nullable;

import com.occultism.occultism.item.ItemEnderSatchel;
import com.occultism.occultism.network.ModNetworking;
import com.occultism.occultism.network.MessageEnderSatchelTitle;
import com.occultism.occultism.registry.ModItems;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.stats.StatList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

public class ContainerEnderSatchel extends Container {

    private static final int ENDER_CHEST_SIZE = 27;
    private static final int PLAYER_INVENTORY_START = ENDER_CHEST_SIZE;
    private static final int PLAYER_HOTBAR_START = PLAYER_INVENTORY_START + 27;
    private static final int PLAYER_SLOT_END = PLAYER_HOTBAR_START + 9;

    private final IInventory enderInventory;
    private final EntityPlayer viewer;
    private final EntityPlayer owner;
    private final Function<UUID, EntityPlayer> onlinePlayer;
    private final ItemStack openingStack;
    private final UUID linkedPlayerId;
    private final NBTBase openingLink;
    private final int selectedSlot;
    private String ownerName;
    private boolean revoked;
    private boolean closed;

    @Nullable
    public static ContainerEnderSatchel openServer(EntityPlayer viewer, int slot, Function<UUID, EntityPlayer> onlinePlayer) {
        if (viewer.world.isRemote || !viewer.isEntityAlive() || !isHeldSlot(viewer, slot)) {
            return null;
        }
        ItemStack stack = viewer.inventory.getStackInSlot(slot);
        if (stack.getItem() != ModItems.ENDER_SATCHEL) {
            return null;
        }
        UUID linkedId = ItemEnderSatchel.getLinkedPlayerId(stack);
        if (linkedId == null && ItemEnderSatchel.hasLink(stack)) {
            viewer.sendStatusMessage(new TextComponentTranslation("item.occultism.ender_satchel.invalid"), true);
            return null;
        }
        EntityPlayer owner = linkedId == null || linkedId.equals(viewer.getUniqueID()) ? viewer : onlinePlayer.apply(linkedId);
        if (owner == null || !owner.isEntityAlive() || linkedId != null && !linkedId.equals(owner.getUniqueID())) {
            String name = ItemEnderSatchel.getLinkedPlayerName(stack);
            viewer.sendStatusMessage(new TextComponentTranslation("item.occultism.ender_satchel.offline",
                    name.isEmpty() ? linkedId.toString() : name), true);
            return null;
        }
        return new ContainerEnderSatchel(viewer, slot, owner.getInventoryEnderChest(), owner, onlinePlayer, stack, linkedId);
    }

    public static ContainerEnderSatchel createClientView(EntityPlayer viewer, int slot) {
        return new ContainerEnderSatchel(viewer, slot, new InventoryBasic("container.enderchest", false, ENDER_CHEST_SIZE),
                null, null, ItemStack.EMPTY, null);
    }

    private ContainerEnderSatchel(EntityPlayer viewer, int selectedSlot, IInventory enderInventory,
            @Nullable EntityPlayer owner, @Nullable Function<UUID, EntityPlayer> onlinePlayer,
            ItemStack openingStack, @Nullable UUID linkedPlayerId) {
        this.enderInventory = enderInventory;
        this.viewer = viewer;
        this.selectedSlot = selectedSlot;
        this.owner = owner;
        this.onlinePlayer = onlinePlayer;
        this.openingStack = openingStack;
        this.openingLink = ItemEnderSatchel.getLinkTag(openingStack);
        this.linkedPlayerId = linkedPlayerId;
        this.ownerName = owner == null ? "" : ItemEnderSatchel.playerName(owner);

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlotToContainer(new Slot(enderInventory, column + row * 9, 8 + column * 18, 18 + row * 18));
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlotToContainer(new LockedPlayerSlot(viewer.inventory, column + row * 9 + 9,
                        8 + column * 18, 103 + row * 18));
            }
        }

        for (int column = 0; column < 9; column++) {
            this.addSlotToContainer(new LockedPlayerSlot(viewer.inventory, column, 8 + column * 18, 161));
        }
    }

    private static boolean isHeldSlot(EntityPlayer player, int slot) {
        return slot == ItemEnderSatchel.OFFHAND_SLOT || slot >= 0 && slot < 9 && slot == player.inventory.currentItem;
    }

    @Override
    public boolean canInteractWith(EntityPlayer playerIn) {
        if (playerIn != this.viewer || this.closed || this.revoked) {
            return false;
        }
        if (this.owner == null) {
            return playerIn.world.isRemote;
        }
        ItemStack stack = playerIn.inventory.getStackInSlot(this.selectedSlot);
        this.revoked = !playerIn.isEntityAlive() || !isHeldSlot(playerIn, this.selectedSlot)
                || stack != this.openingStack || stack.getItem() != ModItems.ENDER_SATCHEL
                || this.openingLink != ItemEnderSatchel.getLinkTag(stack)
                || !Objects.equals(this.linkedPlayerId, ItemEnderSatchel.getLinkedPlayerId(stack))
                || !this.owner.isEntityAlive() || this.owner.getInventoryEnderChest() != this.enderInventory
                || this.owner != playerIn && this.onlinePlayer.apply(this.linkedPlayerId) != this.owner;
        return !this.revoked;
    }

    @Override
    public boolean getCanCraft(EntityPlayer playerIn) {
        return this.canInteractWith(playerIn) && super.getCanCraft(playerIn);
    }

    @Override
    public void addListener(IContainerListener listener) {
        if (this.canInteractWith(this.viewer)) {
            super.addListener(listener);
            if (listener == this.viewer && this.viewer instanceof EntityPlayerMP player) {
                ModNetworking.CHANNEL.sendTo(new MessageEnderSatchelTitle(this.windowId, this.ownerName), player);
                player.sendStatusMessage(new TextComponentTranslation("item.occultism.ender_satchel.opened", this.ownerName), true);
                player.addStat(StatList.ENDERCHEST_OPENED);
                player.world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.BLOCK_ENDERCHEST_OPEN,
                        SoundCategory.PLAYERS, 1.0F, 1.0F);
            }
        }
    }

    @Override
    public void detectAndSendChanges() {
        if (this.canInteractWith(this.viewer)) {
            super.detectAndSendChanges();
        }
    }

    public void setClientOwnerName(String name) {
        if (this.owner == null && this.viewer.world.isRemote && !this.closed) {
            this.ownerName = name;
        }
    }

    public ITextComponent getTitle() {
        return this.ownerName.isEmpty() ? new TextComponentTranslation("container.enderchest")
                : new TextComponentTranslation("item.occultism.ender_satchel.chest_menu", this.ownerName);
    }

    private boolean isLockedSlot(Slot slot) {
        return slot.inventory == this.viewer.inventory && slot.getSlotIndex() == this.selectedSlot;
    }

    @Override
    public boolean canMergeSlot(ItemStack stack, Slot slot) {
        return !this.isLockedSlot(slot) && super.canMergeSlot(stack, slot);
    }

    @Override
    public boolean canDragIntoSlot(Slot slot) {
        return !this.isLockedSlot(slot) && super.canDragIntoSlot(slot);
    }

    @Override
    public ItemStack slotClick(int slotId, int dragType, ClickType clickType, EntityPlayer player) {
        if (!this.canInteractWith(player) || (slotId >= 0 && slotId < this.inventorySlots.size()
                && this.isLockedSlot(this.inventorySlots.get(slotId)))
                || clickType == ClickType.SWAP && dragType == this.selectedSlot) {
            return ItemStack.EMPTY;
        }
        return super.slotClick(slotId, dragType, clickType, player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer playerIn, int index) {
        if (!this.canInteractWith(playerIn) || index < 0 || index >= this.inventorySlots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.inventorySlots.get(index);
        if (!slot.getHasStack() || this.isLockedSlot(slot)) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        if (index < ENDER_CHEST_SIZE) {
            if (!this.mergeItemStack(stack, PLAYER_INVENTORY_START, PLAYER_SLOT_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.mergeItemStack(stack, 0, ENDER_CHEST_SIZE, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.putStack(ItemStack.EMPTY);
        } else {
            slot.onSlotChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(playerIn, stack);
        return original;
    }

    @Override
    public void onContainerClosed(EntityPlayer playerIn) {
        if (playerIn == this.viewer && !this.closed) {
            this.closed = true;
            super.onContainerClosed(playerIn);
        }
    }

    public IInventory getEnderInventory() {
        return this.enderInventory;
    }

    private class LockedPlayerSlot extends Slot {
        LockedPlayerSlot(IInventory inventoryIn, int index, int xPosition, int yPosition) {
            super(inventoryIn, index, xPosition, yPosition);
        }

        @Override
        public boolean canTakeStack(EntityPlayer playerIn) {
            return !isLockedSlot(this) && super.canTakeStack(playerIn);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return !isLockedSlot(this) && super.isItemValid(stack);
        }
    }
}
