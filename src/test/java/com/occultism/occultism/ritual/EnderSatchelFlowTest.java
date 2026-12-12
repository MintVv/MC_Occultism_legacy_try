package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.occultism.occultism.client.gui.GuiEnderSatchel;
import com.occultism.occultism.container.ContainerEnderSatchel;
import com.occultism.occultism.gui.ModGuiHandler;
import com.occultism.occultism.item.ItemEnderSatchel;
import com.occultism.occultism.network.MessageEnderSatchelTitle;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.util.ItemNBTUtil;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EnderSatchelFlowTest {
    private final Map<UUID, EntityPlayer> online = new HashMap<>();
    private final ModGuiHandler router = new ModGuiHandler() {
        @Override
        protected EntityPlayer findOnlineEnderSatchelOwner(World world, UUID uuid) {
            return online.get(uuid);
        }
    };

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void sneakUseBindsAndClearsOnlyTheActualHandItemOnServer() {
        var player = player(false, "Owner");
        player.inventory.currentItem = 2;
        var main = new ItemStack(ModItems.ENDER_SATCHEL);
        var off = new ItemStack(ModItems.ENDER_SATCHEL);
        ItemNBTUtil.setBoundSpiritName(off, "Astaroth");
        off.setTagInfo("Unrelated", new NBTTagCompound());
        NBTTagCompound original = off.getTagCompound().copy();
        player.setHeldItem(EnumHand.MAIN_HAND, main);
        player.setHeldItem(EnumHand.OFF_HAND, off);
        player.setSneaking(true);
        use(player, EnumHand.OFF_HAND);
        assertNull(player.opened);
        assertEquals(0, player.openRequests);
        assertFalse(ItemEnderSatchel.hasLink(main));
        assertEquals(player.getUniqueID(), ItemEnderSatchel.getLinkedPlayerId(off));
        assertEquals("Owner display", ItemEnderSatchel.getLinkedPlayerName(off));
        assertTrue(off.hasEffect());
        assertEquals("item.occultism.ender_satchel.linked", player.lastMessage().getKey());
        use(player, EnumHand.OFF_HAND);
        assertEquals(original, off.getTagCompound());
        assertFalse(off.hasEffect());
        assertEquals("item.occultism.ender_satchel.unlinked", player.lastMessage().getKey());
        assertEquals(0, player.openRequests);

        var client = player(true, "Client");
        client.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(ModItems.ENDER_SATCHEL));
        client.setSneaking(true);
        use(client, EnumHand.MAIN_HAND);
        assertFalse(ItemEnderSatchel.hasLink(client.getHeldItemMainhand()));
        assertEquals(0, client.openRequests);
    }

    @Test
    void oldUnboundBagOpensOwnChestFromBothHandsWithoutUsingOtherGuiCoordinates() {
        var viewer = player(false, "Viewer");
        viewer.inventory.currentItem = 3;
        var old = new ItemStack(ModItems.ENDER_SATCHEL);
        ItemNBTUtil.setBoundSpiritName(old, "Old Spirit");
        viewer.setHeldItem(EnumHand.MAIN_HAND, old);
        viewer.getInventoryEnderChest().setInventorySlotContents(0, new ItemStack(Items.APPLE));
        assertNull(router.getServerGuiElement(ModGuiHandler.ENDER_SATCHEL, viewer, viewer.world, -1, 0, 0));
        viewer.inventory.setInventorySlotContents(9, old.copy());
        assertNull(router.getServerGuiElement(ModGuiHandler.ENDER_SATCHEL, viewer, viewer.world, 9, 0, 0));
        use(viewer, EnumHand.MAIN_HAND);
        assertEquals(3, viewer.openSlot);
        assertSame(viewer.getInventoryEnderChest(), viewer.opened.getEnderInventory());
        assertEquals("Viewer display", ownerName(viewer.opened));
        viewer.inventory.currentItem = 4;
        assertFalse(viewer.opened.canInteractWith(viewer));
        viewer.inventory.currentItem = 3;
        assertFalse(viewer.opened.canInteractWith(viewer));
        viewer.opened.onContainerClosed(viewer);
        viewer.setHeldItem(EnumHand.OFF_HAND, old.copy());
        use(viewer, EnumHand.OFF_HAND);
        assertEquals(ItemEnderSatchel.OFFHAND_SLOT, viewer.openSlot);
        assertSame(viewer.getInventoryEnderChest(), viewer.opened.getEnderInventory());
    }

    @Test
    void possessionOpensLiveCrossWorldChestAndTransfersTaggedItemsBothWays() {
        var owner = player(false, "Owner");
        var guest = player(false, "Guest");
        assertNotSame(owner.world, guest.world);
        owner.dimension = -1;
        online.put(owner.getUniqueID(), owner);
        guest.inventory.currentItem = 2;
        guest.setHeldItem(EnumHand.MAIN_HAND, bind(owner));
        ItemStack tagged = new ItemStack(Items.DIAMOND, 5);
        tagged.setStackDisplayName("Owner diamonds");
        owner.getInventoryEnderChest().setInventorySlotContents(0, tagged.copy());
        owner.getInventoryEnderChest().setInventorySlotContents(1, new ItemStack(Items.STICK));
        var associatedChest = new TileEntityEnderChest();
        associatedChest.setWorld(owner.world);
        owner.getInventoryEnderChest().setChestTileEntity(associatedChest);
        guest.getInventoryEnderChest().setInventorySlotContents(0, new ItemStack(Items.APPLE, 2));
        use(guest, EnumHand.MAIN_HAND);
        var menu = guest.opened;
        assertNotNull(menu);
        assertSame(owner.getInventoryEnderChest(), menu.getEnderInventory());
        assertEquals("Owner display", ownerName(menu));
        assertFalse(menu.canInteractWith(owner));
        assertTrue(menu.canInteractWith(guest));
        assertTrue(ItemStack.areItemStacksEqual(tagged, menu.transferStackInSlot(guest, 0)));
        assertTrue(owner.getInventoryEnderChest().getStackInSlot(0).isEmpty());
        assertTrue(ItemStack.areItemStacksEqual(tagged, guest.inventory.getStackInSlot(8)));
        assertTrue(ItemStack.areItemStacksEqual(tagged, menu.transferStackInSlot(guest, 62)));
        assertTrue(ItemStack.areItemStacksEqual(tagged, owner.getInventoryEnderChest().getStackInSlot(0)));
        assertTrue(guest.inventory.getStackInSlot(8).isEmpty());

        menu.slotClick(0, 1, ClickType.PICKUP, guest);
        assertEquals(3, guest.inventory.getItemStack().getCount());
        menu.slotClick(0, 0, ClickType.PICKUP, guest);
        assertTrue(ItemStack.areItemStacksEqual(tagged, owner.getInventoryEnderChest().getStackInSlot(0)));
        menu.slotClick(1, 2, ClickType.SWAP, guest);
        assertSame(ModItems.ENDER_SATCHEL, guest.getHeldItemMainhand().getItem());
        assertSame(Items.STICK, owner.getInventoryEnderChest().getStackInSlot(1).getItem());
        assertTrue(menu.transferStackInSlot(guest, 56).isEmpty());
        assertEquals(2, guest.getInventoryEnderChest().getStackInSlot(0).getCount());
        menu.onContainerClosed(guest);
        menu.onContainerClosed(guest);
        assertFalse(menu.canInteractWith(guest));
        assertNotNull(owner.getInventoryEnderChest().getStackInSlot(0).getTagCompound());
        assertFalse(owner.getInventoryEnderChest().isUsableByPlayer(guest));
    }

    @Test
    void offlineMalformedAndReplacementSessionsCannotFallBackOrWriteStaleViews() {
        var owner = player(false, "Owner");
        var guest = player(false, "Guest");
        var shared = bind(owner);
        guest.setHeldItem(EnumHand.OFF_HAND, shared);
        use(guest, EnumHand.OFF_HAND);
        assertNull(guest.opened);
        assertEquals("item.occultism.ender_satchel.offline", guest.lastMessage().getKey());
        var malformed = shared.copy();
        malformed.getTagCompound().getCompoundTag("EnderSatchelLink").setString("PlayerMost", "bad");
        guest.setHeldItem(EnumHand.OFF_HAND, malformed);
        use(guest, EnumHand.OFF_HAND);
        assertNull(guest.opened);
        assertEquals("item.occultism.ender_satchel.invalid", guest.lastMessage().getKey());
        guest.setSneaking(true);
        use(guest, EnumHand.OFF_HAND);
        assertFalse(ItemEnderSatchel.hasLink(malformed));
        guest.setSneaking(false);

        online.put(owner.getUniqueID(), owner);
        owner.getInventoryEnderChest().setInventorySlotContents(0, new ItemStack(Items.STICK));
        guest.setHeldItem(EnumHand.OFF_HAND, shared);
        use(guest, EnumHand.OFF_HAND);
        var first = guest.opened;
        guest.setHeldItem(EnumHand.OFF_HAND, shared.copy());
        assertFalse(first.getCanCraft(guest));
        assertFalse(first.canInteractWith(guest));
        guest.setHeldItem(EnumHand.OFF_HAND, shared);
        assertFalse(first.canInteractWith(guest));
        assertTrue(first.slotClick(0, 0, ClickType.PICKUP, guest).isEmpty());
        use(guest, EnumHand.OFF_HAND);
        var oldSession = guest.opened;
        online.remove(owner.getUniqueID());
        assertTrue(oldSession.transferStackInSlot(guest, 0).isEmpty());
        var newSession = new TestPlayer(new RitualTestWorld(false), owner.getGameProfile());
        online.put(owner.getUniqueID(), newSession);
        assertFalse(oldSession.canInteractWith(guest));
        oldSession.onContainerClosed(guest);
        assertSame(Items.STICK, owner.getInventoryEnderChest().getStackInSlot(0).getItem());
        assertTrue(newSession.getInventoryEnderChest().getStackInSlot(0).isEmpty());
        use(guest, EnumHand.OFF_HAND);
        assertSame(newSession.getInventoryEnderChest(), guest.opened.getEnderInventory());
        var current = guest.opened;
        guest.setSneaking(true);
        use(guest, EnumHand.OFF_HAND);
        assertFalse(current.canInteractWith(guest));
        assertFalse(ItemEnderSatchel.hasLink(shared));
        use(guest, EnumHand.OFF_HAND);
        assertEquals(guest.getUniqueID(), ItemEnderSatchel.getLinkedPlayerId(shared));
        assertFalse(current.canInteractWith(guest));
    }

    @Test
    void clientGuiUsesDetachedSlotsAndAcceptsOnlyTheMatchingServerTitle() {
        var client = player(true, "Guest");
        client.getInventoryEnderChest().setInventorySlotContents(0, new ItemStack(Items.APPLE));
        var gui = assertInstanceOf(GuiEnderSatchel.class, router.getClientGuiElement(ModGuiHandler.ENDER_SATCHEL,
                client, client.world, 0, 0, 0));
        var mirror = assertInstanceOf(ContainerEnderSatchel.class, gui.inventorySlots);
        client.openContainer = mirror;
        mirror.windowId = 11;
        IInventory localChest = client.getInventoryEnderChest();
        assertNotSame(localChest, mirror.getEnderInventory());
        mirror.putStackInSlot(0, new ItemStack(Items.DIAMOND, 5));
        assertSame(Items.APPLE, localChest.getStackInSlot(0).getItem());
        new MessageEnderSatchelTitle(10, "Wrong").applyToClient(client);
        assertEquals("container.enderchest", ((TextComponentTranslation) mirror.getTitle()).getKey());
        var bytes = Unpooled.buffer();
        try {
            new MessageEnderSatchelTitle(11, "Owner display").toBytes(bytes);
            var decoded = new MessageEnderSatchelTitle();
            decoded.fromBytes(bytes);
            decoded.applyToClient(client);
            assertEquals("Owner display", ownerName(mirror));
        } finally {
            bytes.release();
        }
        mirror.onContainerClosed(client);
        assertSame(Items.APPLE, localChest.getStackInSlot(0).getItem());
    }

    private ItemStack bind(TestPlayer owner) {
        var bag = new ItemStack(ModItems.ENDER_SATCHEL);
        owner.setHeldItem(EnumHand.MAIN_HAND, bag);
        owner.setSneaking(true);
        use(owner, EnumHand.MAIN_HAND);
        owner.setSneaking(false);
        owner.setHeldItem(EnumHand.MAIN_HAND, ItemStack.EMPTY);
        return bag;
    }

    private static void use(TestPlayer player, EnumHand hand) {
        var stack = player.getHeldItem(hand);
        assertEquals(EnumActionResult.SUCCESS, stack.getItem().onItemRightClick(player.world, player, hand).getType());
    }

    private static String ownerName(ContainerEnderSatchel menu) {
        return (String) ((TextComponentTranslation) menu.getTitle()).getFormatArgs()[0];
    }

    private TestPlayer player(boolean client, String name) {
        return new TestPlayer(new RitualTestWorld(client), new GameProfile(UUID.randomUUID(), name));
    }

    private final class TestPlayer extends EntityPlayer {
        private final List<ITextComponent> messages = new ArrayList<>();
        ContainerEnderSatchel opened;
        int openRequests;
        int openSlot;

        TestPlayer(World world, GameProfile profile) { super(world, profile); }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
        @Override public String getDisplayNameString() { return this.getName() + " display"; }

        @Override
        public void openGui(Object mod, int id, World world, int x, int y, int z) {
            this.openRequests++;
            this.openSlot = x;
            this.opened = (ContainerEnderSatchel) router.getServerGuiElement(id, this, world, x, 99, 123);
        }

        @Override public void sendStatusMessage(ITextComponent message, boolean actionBar) { this.messages.add(message); }
        TextComponentTranslation lastMessage() { return (TextComponentTranslation) this.messages.getLast(); }
    }
}
