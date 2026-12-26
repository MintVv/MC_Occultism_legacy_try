package com.occultism.occultism.util;

import java.lang.ref.WeakReference;
import javax.annotation.Nullable;

import com.occultism.occultism.api.common.blockentity.IStorageController;
import com.occultism.occultism.api.common.blockentity.IStorageControllerProxy;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

public final class LinkedStorageHandler implements IItemHandler {
    private final IStorageControllerProxy source;
    private final WeakReference<IStorageController> original;

    public LinkedStorageHandler(IStorageControllerProxy source, IStorageController target) {
        this.source = source;
        this.original = new WeakReference<>(target);
    }

    @Nullable
    private IItemHandler resolve() {
        var target = this.original.get();
        return target != null && this.source.getLinkedStorageController() == target ? target.getStorageItemHandler() : null;
    }

    @Nullable
    private IItemHandler resolve(int slot) {
        var handler = this.resolve();
        return handler != null && slot >= 0 && slot < handler.getSlots() ? handler : null;
    }

    @Override
    public int getSlots() {
        var handler = this.resolve();
        return handler == null ? 0 : handler.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        var handler = this.resolve(slot);
        return handler == null ? ItemStack.EMPTY : handler.getStackInSlot(slot).copy();
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        var handler = this.resolve(slot);
        return handler == null ? stack : handler.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        var handler = this.resolve(slot);
        return handler == null ? ItemStack.EMPTY : handler.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        var handler = this.resolve(slot);
        return handler == null ? 0 : handler.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        var handler = this.resolve(slot);
        return handler != null && handler.isItemValid(slot, stack);
    }
}
