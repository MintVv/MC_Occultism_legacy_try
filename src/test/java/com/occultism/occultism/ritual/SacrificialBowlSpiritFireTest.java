package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.occultism.occultism.block.BlockSacrificialBowl;
import com.occultism.occultism.block.BlockSpiritCampfire;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.VanillaInventoryCodeHooks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SacrificialBowlSpiritFireTest {
    private static final BlockPos BOWL = new BlockPos(6, 3, 0);
    private static final BlockPos HEAT = BOWL.down();
    private final FireWorld world = new FireWorld();

    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
        if (TileEntity.getKey(TileEntitySacrificialBowl.class) == null) {
            TileEntity.register("occultism:sacrificial_bowl", TileEntitySacrificialBowl.class);
        }
    }

    @Test
    void manualPlacementOverSpiritFirePurifiesRealChalkAndReturnsIt() {
        world.states.put(HEAT.down(), Blocks.STONE.getDefaultState());
        world.states.put(HEAT, Blocks.STONE.getDefaultState());
        var player = new TestPlayer(world);
        var bowlItem = (ItemBlock) Item.getItemFromBlock(ModBlocks.COPPER_SACRIFICIAL_BOWL);
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(bowlItem));
        assertEquals(EnumActionResult.SUCCESS, bowlItem.onItemUse(player, world, HEAT, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, 1F, .5F));
        assertTrue(player.getHeldItemMainhand().isEmpty());
        assertEquals(EnumFacing.UP, world.getBlockState(BOWL).getValue(BlockSacrificialBowl.FACING));
        world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
        var bowl = (TileEntitySacrificialBowl) world.getTileEntity(BOWL);
        assertNotNull(bowl);
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(ModItems.CHALK_WHITE_IMPURE, 2));
        world.setTotalWorldTime(30L);

        use(world, player, BOWL);
        assertStack(ModItems.CHALK_WHITE_IMPURE, 1, player.getHeldItemMainhand());
        assertStack(ModItems.CHALK_WHITE, 1, bowl.getStack());
        assertEquals(30L, bowl.getLastChangeTime());
        assertEquals(1, world.updates);
        assertEquals(1, world.conversions);

        use(world, player, BOWL);
        assertTrue(bowl.isEmpty());
        assertEquals(1, player.inventory.mainInventory.stream().filter(s -> s.getItem() == ModItems.CHALK_WHITE)
                .mapToInt(ItemStack::getCount).sum());
        assertStack(ModItems.CHALK_WHITE_IMPURE, 1, player.getHeldItemMainhand());
        assertEquals(1, world.conversions);
        assertTrue(world.drops.isEmpty());
    }

    @Test
    void aRealHopperFeedsALitCampfireBowlAndAnAdjacentHandlerExtractsTheProduct() throws Exception {
        var bowl = installBowl(ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL, BOWL);
        world.states.put(HEAT, ModBlocks.SPIRIT_CAMPFIRE.getDefaultState());
        var feeder = installHopper(BOWL.up(), EnumFacing.DOWN);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            feeder.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 3));
            assertTrue(VanillaInventoryCodeHooks.insertHook(feeder));
            assertFalse(VanillaInventoryCodeHooks.insertHook(feeder));
            assertStack(Items.DIAMOND, 2, feeder.getStackInSlot(0));
            assertStack(ModItems.SPIRIT_ATTUNED_GEM, 1, bowl.getStack());

            var output = handler(bowl, EnumFacing.EAST);
            assertStack(ModItems.SPIRIT_ATTUNED_GEM, 1, output.extractItem(0, 1, true));
            assertStack(ModItems.SPIRIT_ATTUNED_GEM, 1, output.extractItem(0, 1, false));
            assertTrue(bowl.isEmpty());
            assertSame(ModBlocks.SPIRIT_CAMPFIRE, world.getBlockState(HEAT).getBlock());
            assertEquals(1, world.conversions);

            assertTrue(VanillaInventoryCodeHooks.insertHook(feeder));
            var collector = installHopper(HEAT, EnumFacing.DOWN);
            assertEquals(Boolean.TRUE, VanillaInventoryCodeHooks.extractHook(collector));
            assertStack(ModItems.SPIRIT_ATTUNED_GEM, 1, collector.getStackInSlot(0));
            assertTrue(bowl.isEmpty());
            assertStack(Items.DIAMOND, 1, feeder.getStackInSlot(0));
            assertEquals(2, world.conversions);
        }
    }

    @Test
    void onlyLoadedDirectHeatAndAMatchingRecipeTransformTheInsertion() throws Exception {
        var bowl = installBowl(ModBlocks.SACRIFICIAL_BOWL, BOWL);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            var slot = handler(bowl, EnumFacing.NORTH);
            var chalk = new ItemStack(ModItems.CHALK_RED_IMPURE);
            chalk.setStackDisplayName("Raw");
            world.states.put(BOWL.west(), ModBlocks.SPIRIT_FIRE.getDefaultState());
            for (IBlockState heat : List.of(Blocks.AIR.getDefaultState(), Blocks.FIRE.getDefaultState(),
                    ModBlocks.SPIRIT_CAMPFIRE.getDefaultState().withProperty(BlockSpiritCampfire.LIT, false))) {
                world.states.put(HEAT, heat);
                assertTrue(slot.insertItem(0, chalk, false).isEmpty());
                assertStack(ModItems.CHALK_RED_IMPURE, 1, bowl.getStack());
                assertEquals("Raw", slot.extractItem(0, 1, false).getDisplayName());
            }
            world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
            world.unloaded.add(HEAT);
            assertTrue(slot.insertItem(0, chalk, false).isEmpty());
            assertStack(ModItems.CHALK_RED_IMPURE, 1, bowl.getStack());
            world.unloaded.remove(HEAT);
            bowl.onLoad();
            for (int i = 0; i < 3; i++) bowl.update();
            assertEquals("Raw", slot.extractItem(0, 1, false).getDisplayName());
            ItemStack apple = new ItemStack(Items.APPLE);
            apple.setStackDisplayName("Kept");
            assertTrue(slot.insertItem(0, apple, false).isEmpty());
            assertTrue(ItemStack.areItemStacksEqual(apple, bowl.getStack()));
            assertEquals(0, world.conversions);
        }
    }

    @Test
    void otherflowerIsAllowedAsAResultButSkippedAsAnInputEvenWithADynamicRecipe() throws Exception {
        var bowl = installBowl(ModBlocks.SILVER_SACRIFICIAL_BOWL, BOWL);
        world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
        ItemStack flower = new ItemStack(ModBlocks.OTHERFLOWER);
        ItemStack recipeOutput = new ItemStack(Items.EMERALD);
        recipeOutput.setStackDisplayName("Otherflower test recipe");
        SpiritFireRecipeRegistry.addRecipe(List.of(flower), recipeOutput);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            var slot = handler(bowl, null);
            assertTrue(slot.insertItem(0, new ItemStack(Blocks.YELLOW_FLOWER), false).isEmpty());
            assertStack(flower.getItem(), 1, slot.extractItem(0, 1, false));
            assertTrue(slot.insertItem(0, flower, false).isEmpty());
            assertStack(flower.getItem(), 1, slot.extractItem(0, 1, false));
            assertEquals(1, world.conversions);

            var ground = new EntityItem(world, HEAT.getX(), HEAT.getY(), HEAT.getZ(), new ItemStack(flower.getItem(), 4));
            ModBlocks.SPIRIT_FIRE.onEntityCollision(world, HEAT, world.getBlockState(HEAT), ground);
            assertStack(Items.EMERALD, 4, ground.getItem());
            assertEquals("Otherflower test recipe", ground.getItem().getDisplayName());
        } finally {
            SpiritFireRecipeRegistry.removeByOutputs(List.of(recipeOutput));
        }
    }

    @Test
    void dynamicRecipeProcessesOneNewUnitWithoutCascadingOrReplayingOnLoad() throws Exception {
        var bowl = installBowl(ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL, BOWL);
        world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
        ItemStack input = new ItemStack(Items.FISH, 3, 1);
        input.setStackDisplayName("Source NBT");
        ItemStack output = new ItemStack(Items.STICK, 8);
        output.setStackDisplayName("Recipe NBT");
        ItemStack next = new ItemStack(Items.CARROT);
        next.setStackDisplayName("Second recipe");
        SpiritFireRecipeRegistry.addRecipe(List.of(input), output);
        SpiritFireRecipeRegistry.addRecipe(List.of(output), next);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            var slot = handler(bowl, null);
            assertTrue(ItemStack.areItemStacksEqual(new ItemStack(Items.FISH, 1, 0),
                    insertAndExtract(slot, new ItemStack(Items.FISH, 1, 0))));
            var preview = slot.insertItem(0, input, true);
            assertStack(Items.FISH, 2, preview);
            assertEquals("Source NBT", preview.getDisplayName());
            assertTrue(bowl.isEmpty());
            assertEquals(0, world.conversions);
            int before = world.updates;
            var remainder = slot.insertItem(0, input, false);
            assertStack(Items.FISH, 2, remainder);
            assertStack(Items.FISH, 3, input);
            assertStack(Items.STICK, 1, bowl.getStack());
            assertEquals("Recipe NBT", bowl.getStack().getDisplayName());
            assertEquals(8, output.getCount());
            assertEquals(before + 1, world.updates);
            assertEquals(1, world.conversions);
            var packet = bowl.getUpdatePacket();
            var saved = bowl.writeToNBT(new NBTTagCompound());
            bowl.onChunkUnload();
            bowl = installBowl(ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL, BOWL);
            bowl.readFromNBT(saved);
            bowl.onLoad();
            for (int i = 0; i < 3; i++) bowl.update();
            assertTrue(slot.extractItem(0, 1, false).isEmpty());
            slot = handler(bowl, null);
            assertStack(Items.STICK, 1, slot.extractItem(0, 1, true));
            assertEquals("Recipe NBT", slot.extractItem(0, 1, false).getDisplayName());
            assertTrue(bowl.isEmpty());
            assertEquals(1, world.conversions);

            var client = new FireWorld(true);
            var clientBowl = client.installBowl(BOWL, false);
            client.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
            clientBowl.onDataPacket(null, packet);
            assertStack(Items.STICK, 1, clientBowl.getStack());
            assertEquals("Recipe NBT", clientBowl.getStack().getDisplayName());
            assertEquals(0, client.conversions);
            assertEquals(0, client.updates);

            assertEquals(7, slot.insertItem(0, output, false).getCount());
            assertStack(Items.CARROT, 1, slot.extractItem(0, 1, false));
            assertEquals(2, world.conversions);
        } finally {
            SpiritFireRecipeRegistry.removeByOutputs(List.of(output, next));
        }
    }

    @Test
    void partialExtractionDoesNotProcessOldStockOrItsRemainder() throws Exception {
        var bowl = installBowl(ModBlocks.SACRIFICIAL_BOWL, BOWL);
        world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
        ItemStack diamonds = new ItemStack(Items.DIAMOND, 140);
        diamonds.setStackDisplayName("Legacy stock");
        bowl.setStack(diamonds);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            for (int count : new int[] {140, 23}) {
                var saved = bowl.writeToNBT(new NBTTagCompound());
                if (count == 23) {
                    diamonds.setCount(23);
                    saved.setTag("Item", diamonds.writeToNBT(new NBTTagCompound()));
                }
                bowl = installBowl(ModBlocks.SACRIFICIAL_BOWL, BOWL);
                bowl.readFromNBT(saved);
                assertStack(Items.DIAMOND, count, bowl.getStack());
                var slot = handler(bowl, EnumFacing.DOWN);
                assertSame(diamonds, slot.insertItem(0, diamonds, false));
                assertStack(Items.DIAMOND, 7, slot.extractItem(0, 7, true));
                assertStack(Items.DIAMOND, count, bowl.getStack());
                assertEquals("Legacy stock", slot.extractItem(0, 7, false).getDisplayName());
                assertStack(Items.DIAMOND, count - 7, bowl.getStack());
                assertEquals("Legacy stock", bowl.getStack().getDisplayName());
            }
            assertEquals(0, world.conversions);
        }
    }

    @Test
    void ritualActivationConsumptionAndInvertedDeliveryDoNotInvokeSpiritFire() throws Exception {
        BlockPos center = BOWL.west(6);
        world.placeFoliotPentacle(center);
        var centerBowl = world.installBowl(center, true);
        world.states.put(center.down(), ModBlocks.SPIRIT_CAMPFIRE.getDefaultState());
        var material = installBowl(ModBlocks.COPPER_SACRIFICIAL_BOWL, BOWL);
        world.states.put(HEAT, ModBlocks.SPIRIT_FIRE.getDefaultState());
        material.setStack(new ItemStack(Items.DIAMOND, 2));
        var receiver = installBowl(ModBlocks.SACRIFICIAL_BOWL, center.up(2));
        world.states.put(receiver.getPos(), world.getBlockState(receiver.getPos()).withProperty(BlockSacrificialBowl.FACING, EnumFacing.DOWN));
        world.states.put(receiver.getPos().down(), ModBlocks.SPIRIT_FIRE.getDefaultState());
        var recipe = new RitualDefinition("fire_route_control", "fire_route_control", "summon_foliot", "craft",
                new RitualIngredient(Items.BOOK, 1), new RitualResult(new ItemStack(Items.DIAMOND, 3)), 2,
                new RitualIngredient(Items.DIAMOND, 1));
        Field definitions = RitualRecipeManager.class.getDeclaredField("definitions");
        definitions.setAccessible(true);
        Object previous = definitions.get(null);
        definitions.set(null, List.of(recipe));
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            var activation = handler(centerBowl, EnumFacing.WEST);
            var output = handler(receiver, EnumFacing.DOWN);
            assertTrue(activation.insertItem(0, new ItemStack(Items.BOOK), false).isEmpty());
            assertStack(Items.BOOK, 1, centerBowl.getStack());
            assertTrue(activation.extractItem(0, 1, false).isEmpty());
            var offered = new ItemStack(Items.DIAMOND);
            assertSame(offered, output.insertItem(0, offered, false));
            centerBowl.update();
            centerBowl.update();
            assertFalse(centerBowl.isRitualActive());
            assertStack(Items.DIAMOND, 1, material.getStack());
            assertStack(Items.DIAMOND, 3, receiver.getStack());
            assertStack(Items.DIAMOND, 1, output.extractItem(0, 1, false));
            assertStack(Items.DIAMOND, 2, receiver.getStack());
            var player = new TestPlayer(world);
            use(world, player, receiver.getPos());
            player.setHeldItem(EnumHand.MAIN_HAND, offered);
            use(world, player, receiver.getPos());
            assertStack(Items.DIAMOND, 1, receiver.getStack());
            assertEquals(0, world.conversions);
        } finally {
            definitions.set(null, previous);
        }
    }

    private TileEntitySacrificialBowl installBowl(Block block, BlockPos pos) {
        var bowl = world.installBowl(pos, false);
        world.states.put(pos, block.getDefaultState());
        return bowl;
    }

    private TileEntityHopper installHopper(BlockPos pos, EnumFacing facing) {
        var hopper = new TileEntityHopper();
        hopper.setWorld(world);
        hopper.setPos(pos);
        world.tiles.put(pos, hopper);
        world.states.put(pos, Blocks.HOPPER.getDefaultState().withProperty(BlockHopper.FACING, facing));
        return hopper;
    }

    private static IItemHandler handler(TileEntitySacrificialBowl bowl, EnumFacing side) {
        var handler = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side);
        assertNotNull(handler);
        return handler;
    }

    private static ItemStack insertAndExtract(IItemHandler slot, ItemStack item) {
        assertTrue(slot.insertItem(0, item, false).isEmpty());
        return slot.extractItem(0, 1, false);
    }

    private static void use(RitualTestWorld world, EntityPlayer player, BlockPos pos) {
        var state = world.getBlockState(pos);
        assertTrue(state.getBlock().onBlockActivated(world, pos, state, player, EnumHand.MAIN_HAND,
                EnumFacing.UP, .5F, .5F, .5F));
    }

    private static void assertStack(Item item, int count, ItemStack stack) {
        assertEquals(item, stack.getItem());
        assertEquals(count, stack.getCount());
    }

    private static final class FireWorld extends RitualTestWorld {
        int conversions;

        FireWorld() { this(false); }

        FireWorld(boolean client) { super(client); }

        @Override
        public boolean checkNoEntityCollision(net.minecraft.util.math.AxisAlignedBB box, net.minecraft.entity.Entity entity) {
            return true;
        }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            if (state.getBlock().hasTileEntity(state) && !tiles.containsKey(pos)) {
                var tile = state.getBlock().createTileEntity(this, state);
                tile.setWorld(this);
                tile.setPos(pos);
                tiles.put(pos, tile);
            }
            states.put(pos, state);
            return true;
        }

        @Override
        public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) {
            if (type == 2004) conversions++;
        }
    }

    private static final class TestPlayer extends EntityPlayer {
        TestPlayer(RitualTestWorld world) { super(world, new GameProfile(UUID.randomUUID(), "bowl_fire")); }

        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }
}
