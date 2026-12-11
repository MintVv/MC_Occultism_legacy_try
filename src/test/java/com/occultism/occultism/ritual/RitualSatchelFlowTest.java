package com.occultism.occultism.ritual;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import com.occultism.occultism.container.SatchelInventory;
import com.occultism.occultism.item.ItemSatchel;
import com.occultism.occultism.network.MessageSatchelPreview;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import io.netty.buffer.Unpooled;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RitualSatchelFlowTest {
    private final BlockPos center = new BlockPos(0, 65, 0);
    private final PentacleDefinition definition = PentacleDetector.getDefinitionById("summon_foliot");
    private final BlockPos first = PentacleDetector.getRequiredSymbols(definition, center).get(0).getPos();
    private final BuildWorld world = new BuildWorld();
    private final EntityPlayer player = new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "builder")) {
        public boolean isSpectator() { return false; }
        public boolean isCreative() { return false; }
    };

    @BeforeAll static void bootstrap() throws Exception { RitualBundleLoadTest.bootstrap(); }

    private ItemStack equip(Item item) {
        player.setPosition(center.getX(), center.getY(), center.getZ());
        ItemStack bag = new ItemStack(item);
        player.setHeldItem(EnumHand.MAIN_HAND, bag);
        SatchelInventory inv = new SatchelInventory(bag);
        inv.setInventorySlotContents(0, new ItemStack(ModItems.CHALK_WHITE));
        inv.setInventorySlotContents(1, new ItemStack(Item.getByNameOrId("occultism:large_candle"), 4));
        inv.setInventorySlotContents(2, new ItemStack(Item.getByNameOrId("occultism:golden_sacrificial_bowl")));
        world.states.put(center.down(), Blocks.STONE.getDefaultState());
        for (var cell : PentacleDetector.getRequiredSymbols(definition, center)) {
            world.states.put(cell.getPos().down(), Blocks.STONE.getDefaultState());
        }
        return bag;
    }

    private void preview(BlockPos target) {
        var bytes = Unpooled.buffer();
        try {
            new MessageSatchelPreview(definition, center, target).toBytes(bytes);
            var received = new MessageSatchelPreview();
            received.fromBytes(bytes);
            received.remember(player);
        } finally { bytes.release(); }
    }

    private EnumActionResult click(BlockPos target) {
        ItemStack held = player.getHeldItemMainhand();
        return held.getItem().onItemUseFirst(player, world, target.down(), EnumFacing.UP, .5F, 1F, .5F, EnumHand.MAIN_HAND);
    }

    @Test void apprenticeUsesOnlyTheClickedCellAndLeavesLastChalkUse() {
        ItemStack bag = equip(ModItems.RITUAL_SATCHEL_T1);
        preview(first);
        assertEquals(EnumActionResult.SUCCESS, click(first));
        assertSame(ModBlocks.CHALK_GLYPH_WHITE, world.getBlockState(first).getBlock());
        assertTrue(world.isAirBlock(center));
        assertEquals(1, new SatchelInventory(bag).getStackInSlot(0).getItemDamage());
        assertEquals(EnumActionResult.PASS, click(first));
        world.states.remove(first);
        SatchelInventory inv = new SatchelInventory(bag);
        inv.getStackInSlot(0).setItemDamage(ModItems.CHALK_WHITE.getMaxDamage() - 1);
        inv.writeToStack();
        preview(first);
        click(first);
        assertTrue(world.isAirBlock(first));
    }

    @Test void artisanalBuildConsumesMaterialsOnceAndCleanupDoesNotMintChalk() {
        ItemStack bag = equip(ModItems.RITUAL_SATCHEL_T2);
        preview(first);
        click(first);
        assertTrue(PentacleDetector.matches(world, center, definition));
        assertSame(ModBlocks.GOLDEN_SACRIFICIAL_BOWL, world.getBlockState(center).getBlock());
        SatchelInventory inv = new SatchelInventory(bag);
        assertTrue(inv.getStackInSlot(2).isEmpty());
        assertTrue(inv.getStackInSlot(1).isEmpty());
        long glyphs = PentacleDetector.getRequiredSymbols(definition, center).stream().filter(s -> s.getSymbol() == 'W').count();
        assertEquals(glyphs, inv.getStackInSlot(0).getItemDamage());
        preview(first);
        click(first);
        assertEquals(glyphs, new SatchelInventory(bag).getStackInSlot(0).getItemDamage());
        assertTrue(ItemSatchel.tryCleanPentacle(world, center, player, bag));
        assertTrue(world.isAirBlock(first));
        assertFalse(PentacleDetector.matches(world, center, definition));
        inv = new SatchelInventory(bag);
        int chalks = 0;
        for (int slot = 0; slot < inv.getSizeInventory(); slot++) {
            if (inv.getStackInSlot(slot).getItem() == ModItems.CHALK_WHITE) chalks++;
        }
        assertEquals(1, chalks);
        assertEquals(glyphs, inv.getStackInSlot(0).getItemDamage());
    }

    @Test void skipsObstructedUnloadedUnsupportedAndProtectedCells() {
        ItemStack bag = equip(ModItems.RITUAL_SATCHEL_T2);
        var cells = PentacleDetector.getRequiredSymbols(definition, center);
        world.states.put(first, Blocks.DIRT.getDefaultState());
        BlockPos unloaded = cells.get(1).getPos();
        BlockPos unsupported = cells.get(2).getPos();
        world.denied = cells.get(3).getPos();
        world.unloaded.add(unloaded);
        world.states.remove(unsupported.down());
        preview(center);
        click(center);
        assertSame(Blocks.DIRT, world.getBlockState(first).getBlock());
        assertFalse(world.states.containsKey(unloaded));
        assertTrue(world.isAirBlock(unsupported));
        assertTrue(world.isAirBlock(world.denied));
        assertTrue(new SatchelInventory(bag).getStackInSlot(0).getItemDamage() > 0);
    }

    @Test void staleMismatchedOrReplacedHandCannotBuild() {
        ItemStack original = equip(ModItems.RITUAL_SATCHEL_T2);
        preview(first);
        player.setHeldItem(EnumHand.MAIN_HAND, original.copy());
        assertEquals(EnumActionResult.PASS, click(first));
        preview(first);
        assertEquals(EnumActionResult.PASS, click(center));
        preview(first);
        world.setTotalWorldTime(6L);
        assertEquals(EnumActionResult.PASS, click(first));
        preview(center.add(1, 0, 1).up());
        click(center.add(1, 0, 1).up());
        assertTrue(world.isAirBlock(first));
        assertTrue(world.isAirBlock(center));
    }

    private static class BuildWorld extends RitualTestWorld {
        BlockPos denied;
        BuildWorld() { super(false); }
        @Override public boolean isBlockModifiable(EntityPlayer p, BlockPos pos) { return !pos.equals(denied); }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            states.put(pos, state);
            return true;
        }
        @Override public boolean mayPlace(Block block, BlockPos pos, boolean skipCheck, EnumFacing side, net.minecraft.entity.Entity entity) {
            return isAirBlock(pos) && block.canPlaceBlockAt(this, pos);
        }
    }
}
