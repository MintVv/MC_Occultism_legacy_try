package com.occultism.occultism.ritual;

import com.occultism.occultism.registry.FfdContent;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.occultism.occultism.block.BlockSacrificialBowl;
import com.occultism.occultism.entity.EntityBoundSpirit;
import com.occultism.occultism.entity.EntityFoliotJob;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.registry.ModOreDictionary;
import com.occultism.occultism.spirit.SpiritJobType;
import com.occultism.occultism.spirit.SpiritTier;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.block.BlockHopper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.VanillaInventoryCodeHooks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Drives the real bowl through each ritual type and asserts what actually gets spawned or
 * dropped.
 *
 * <p>The lifecycle tests cover the plumbing (interrupts, refunds, save/restore) using one
 * synthetic recipe. They never check the dispatch table, so a ritual type that silently falls
 * through to "drop the result item" - instead of summoning - would consume the whole offering
 * and not be noticed. That is what this exercises.</p>
 */
class RitualDispatchTest {

    private RitualTestWorld world;
    private TileEntitySacrificialBowl bowl;
    private java.lang.reflect.Field definitionsField;
    private Object originalDefinitions;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
        if (TileEntity.getKey(TileEntitySacrificialBowl.class) == null) {
            TileEntity.register("occultism:sacrificial_bowl", TileEntitySacrificialBowl.class);
        }
    }

    @BeforeEach
    void setup() throws Exception {
        world = new RitualTestWorld(false);
        world.placeFoliotPentacle(BlockPos.ORIGIN);
        bowl = world.installBowl(BlockPos.ORIGIN, true);
        definitionsField = RitualRecipeManager.class.getDeclaredField("definitions");
        definitionsField.setAccessible(true);
        originalDefinitions = definitionsField.get(null);
    }

    @AfterEach
    void restore() throws Exception {
        definitionsField.set(null, originalDefinitions);
    }

    @Test
    void aCraftRitualDropsItsResultItem() {
        RitualDefinition definition = definition("craft_dispatch", "craft", null, null, null, 20);
        start(definition);

        assertTrue(dropped(Items.DIAMOND) > 0,
                "A craft ritual must drop its result; spawned=" + world.spawned.size());
    }

    @Test
    void aJobRitualSpawnsAWorkingSpiritInsteadOfDroppingTheResult() {
        RitualDefinition definition = definition("job_dispatch", "summon_spirit_with_job",
                SpiritJobType.CLEANER, SpiritTier.FOLIOT, null, 20);
        start(definition);

        EntityFoliotJob spirit = firstOf(world.spawned, EntityFoliotJob.class);
        assertTrue(spirit != null, "A job ritual must spawn a Foliot job spirit");
        assertEquals(SpiritJobType.CLEANER, spirit.getJobType());
        assertEquals(0, dropped(Items.DIAMOND),
                "A summoning ritual must not also drop the display result item");
    }

    @Test
    void aTieredSummonSpawnsABoundSpiritOfThatTier() {
        RitualDefinition definition = definition("tier_dispatch", "summon", null, SpiritTier.AFRIT, null, 20);
        start(definition);

        EntityBoundSpirit spirit = firstOf(world.spawned, EntityBoundSpirit.class);
        assertTrue(spirit != null, "A tiered summon must spawn a bound spirit");
        assertEquals(SpiritTier.AFRIT, spirit.getTier());
        assertEquals(0, dropped(Items.DIAMOND));
    }

    @Test
    void anExplicitEntitySummonTakesPriorityOverTheTier() {
        // Upstream relies on this for the unbound Afrit/Marid rituals, whose spirit_tier is
        // metadata only. Entity instances are created through EntityList, which is empty in a
        // unit test, so assert the branch that must NOT run: with entity_to_summon present the
        // tier path has to stay silent even though the configured entity cannot be built here.
        RitualDefinition definition = definition("entity_dispatch", "summon", null, SpiritTier.AFRIT,
                new RitualEntityToSummon(new ResourceLocation("occultism", "afrit_wild"), 1), 20);
        start(definition);

        assertTrue(firstOf(world.spawned, EntityBoundSpirit.class) == null,
                "entity_to_summon must win over spirit_tier; spawned=" + describe(world.spawned));
    }

    @Test
    void aWildHuntNeverDropsItsDisplayResult() {
        // The three bosses are built through EntityList, so they cannot be counted here; what is
        // still verifiable is that the recipe result stays display-only for this ritual type.
        RitualDefinition definition = definition("hunt_dispatch", "summon_wild_hunt", null, null,
                new RitualEntityToSummon(new ResourceLocation("occultism", "afrit_wild"), 1), 20);
        start(definition);

        assertEquals(0, dropped(Items.DIAMOND), "The Wild Hunt recipe result is display only");
        assertTrue(firstOf(world.spawned, EntityBoundSpirit.class) == null,
                "A Wild Hunt must not fall through to the bound-spirit branch");
    }

    @Test
    void rejectingAllThreeHuntSpawnsGrantsNeitherSkullNorReceipt() {
        var rejecting = new RitualTestWorld(false) {
            int attempts;
            @Override public boolean spawnEntity(Entity entity) {
                if (entity instanceof net.minecraft.entity.monster.EntityWitherSkeleton) {
                    attempts++;
                    return false;
                }
                return super.spawnEntity(entity);
            }
        };
        world = rejecting;
        world.placeFoliotPentacle(BlockPos.ORIGIN);
        bowl = world.installBowl(BlockPos.ORIGIN, true);
        var catcher = receiver(1, ModBlocks.SILVER_SACRIFICIAL_BOWL);
        var skull = new RitualResult(new ItemStack(Items.SKULL, 1, 1));
        var summon = new RitualEntityToSummon(new ResourceLocation("minecraft", "wither_skeleton"), 3);
        start(new RitualDefinition("rejected_hunt", "rejected_hunt", null, "summon_foliot", "summon_wild_hunt",
                new RitualIngredient(Items.BOOK, 1), skull, skull, 1, null, null, summon, null, null, -1));
        assertEquals(3, rejecting.attempts);
        assertTrue(catcher.isEmpty());
        assertTrue(world.drops.isEmpty());
    }

    @Test
    void aNamingRitualCarriesTheBoundSpiritNameToItsResult() {
        startWithNamedActivation(definition("naming_dispatch", "craft_with_spirit_name", null, null, null, 20));

        ItemStack result = firstDrop(Items.DIAMOND);
        assertTrue(result != null, "The naming ritual must drop its result");
        assertEquals("Astaroth", ItemNBTUtil.getBoundSpiritName(result),
                "craft_with_spirit_name must copy the activation's bound spirit name onto the result");
    }

    @Test
    void aMinerSpiritRitualAlsoCarriesTheName() {
        startWithNamedActivation(definition("miner_dispatch", "craft_miner_spirit", null, null, null, 20));

        ItemStack result = firstDrop(Items.DIAMOND);
        assertTrue(result != null, "The miner spirit ritual must drop its result");
        assertEquals("Astaroth", ItemNBTUtil.getBoundSpiritName(result),
                "craft_miner_spirit must copy the bound spirit name as well");
    }

    @Test
    void anOrdinaryCraftRitualDoesNotCopyTheName() {
        // Only the naming ritual types may transfer the name; a plain craft must leave the
        // result untouched or every crafted item would inherit whatever the player held.
        startWithNamedActivation(definition("plain_dispatch", "craft", null, null, null, 20));

        ItemStack result = firstDrop(Items.DIAMOND);
        assertTrue(result != null, "The craft ritual must drop its result");
        assertEquals("", ItemNBTUtil.getBoundSpiritName(result),
                "A craft ritual must not copy the bound spirit name");
    }

    @Test
    void upgradingARitualSatchelKeepsItsContents() {
        // The upgrade consumes the tier-1 satchel as an ingredient, so the result has to inherit
        // its NBT while the bowl still holds it. Losing it would silently delete everything the
        // player stored in the satchel.
        NBTTagCompound stored = new NBTTagCompound();
        stored.setString("Marker", "keep-me");
        ItemStack source = new ItemStack(com.occultism.occultism.registry.ModItems.RITUAL_SATCHEL_T1);
        source.setTagCompound(stored.copy());
        // Outside the 9x9 foliot pattern but still inside the bowl scan radius.
        TileEntitySacrificialBowl satellite = world.installBowl(new BlockPos(6, 0, 6), false);
        satellite.setStack(source);

        start(resultDefinition("craft_upgrade_ritual_satchel",
                new ItemStack(com.occultism.occultism.registry.ModItems.RITUAL_SATCHEL_T2)));

        ItemStack result = firstDrop(com.occultism.occultism.registry.ModItems.RITUAL_SATCHEL_T2);
        assertTrue(result != null, "The satchel upgrade must drop the tier-2 satchel");
        assertTrue(result.hasTagCompound(), "The upgraded satchel must keep its NBT");
        assertEquals("keep-me", result.getTagCompound().getString("Marker"),
                "The upgraded satchel must inherit the source satchel's contents");
    }

    @Test
    void aRepairRitualReturnsTheActivationItemAtFullDurability() {
        ItemStack damaged = new ItemStack(Items.IRON_PICKAXE);
        damaged.setItemDamage(damaged.getMaxDamage() / 2);
        damaged.setTagCompound(new NBTTagCompound());
        damaged.getTagCompound().setString("Marker", "keep-me");

        startWithActivation(repairDefinition(), damaged);

        ItemStack result = firstDrop(Items.IRON_PICKAXE);
        assertTrue(result != null, "The repair ritual must give the item back");
        assertEquals(0, result.getItemDamage(), "The returned item must be fully repaired");
        assertEquals("keep-me", result.getTagCompound().getString("Marker"),
                "Repairing must keep the item's data, e.g. enchantments");
        assertTrue(bowl.getStack().isEmpty(), "The damaged original must be consumed");
    }

    @Test
    void aRepairRitualOnAnUndamagedItemStillReturnsIt() {
        // The repaired copy is dropped from createRepairResult; if that ever stops running the
        // bowl would clear the activation and eat the item outright.
        ItemStack pristine = new ItemStack(Items.IRON_PICKAXE);

        startWithActivation(repairDefinition(), pristine);

        ItemStack result = firstDrop(Items.IRON_PICKAXE);
        assertTrue(result != null, "Even an undamaged item must come back");
        assertEquals(0, result.getItemDamage());
    }

    private TileEntitySacrificialBowl receiver(int height, net.minecraft.block.Block block) {
        BlockPos pos = BlockPos.ORIGIN.up(height);
        TileEntitySacrificialBowl receiver = world.installBowl(pos, false);
        world.states.put(pos, block.getDefaultState().withProperty(BlockSacrificialBowl.FACING, EnumFacing.DOWN));
        return receiver;
    }

    @Test
    void invertedPlacementRoundTripsWithoutChangingOldUprightBowls() {
        for (var block : List.of(ModBlocks.SACRIFICIAL_BOWL, ModBlocks.COPPER_SACRIFICIAL_BOWL,
                ModBlocks.SILVER_SACRIFICIAL_BOWL, ModBlocks.DARK_SACRIFICIAL_BOWL,
                ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL, ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL)) {
            var pos = BlockPos.ORIGIN.up(2);
            var state = block.getStateForPlacement(world, pos, EnumFacing.DOWN, .5F, 0F, .5F, 0, null);
            assertEquals(EnumFacing.DOWN, state.getValue(BlockSacrificialBowl.FACING));
            assertEquals(state, block.getStateFromMeta(block.getMetaFromState(state)));
            assertEquals(EnumFacing.UP, block.getStateFromMeta(0).getValue(BlockSacrificialBowl.FACING));
            assertEquals(0.5D, state.getBoundingBox(world, pos).minY);
        }
    }

    @Test
    void fullUprightAndUnloadedReceiversAreSkippedWithoutUsingAFourthBowl() {
        TileEntitySacrificialBowl occupied = receiver(1, ModBlocks.SACRIFICIAL_BOWL);
        occupied.setStack(new ItemStack(Items.BOOK));
        world.installBowl(BlockPos.ORIGIN.up(2), false);
        TileEntitySacrificialBowl third = receiver(3, ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL);
        TileEntitySacrificialBowl fourth = receiver(4, ModBlocks.COPPER_SACRIFICIAL_BOWL);
        startWithNamedActivation(definition("craft_named", "craft_with_spirit_name", null, null, null, 1));
        assertEquals("Astaroth", ItemNBTUtil.getBoundSpiritName(third.getStack()));
        assertEquals(Items.BOOK, occupied.getStack().getItem());
        assertTrue(world.drops.isEmpty());
        world.unloaded.add(BlockPos.ORIGIN.up(3));
        start(resultDefinition("overflow", new ItemStack(Items.DIAMOND, 4)));
        assertEquals(4, dropped(Items.DIAMOND));
        assertTrue(fourth.isEmpty());
    }

    @Test
    void jobDeliversTheLinkedBookBeforeTheOptionalReceipt() {
        TileEntitySacrificialBowl first = receiver(1, ModBlocks.COPPER_SACRIFICIAL_BOWL);
        TileEntitySacrificialBowl second = receiver(2, ModBlocks.SACRIFICIAL_BOWL);
        RitualResult result = new RitualResult(new ItemStack(ModItems.BOOK_OF_CALLING_FOLIOT_CLEANER));
        RitualDefinition job = new RitualDefinition("collector_job", "collector_job", null, "summon_foliot", "summon_spirit_with_job",
                new RitualIngredient(Items.BOOK, 1), result, result, 1, null, null, null, SpiritJobType.CLEANER, SpiritTier.FOLIOT, -1);
        start(job);
        assertEquals(firstOf(world.spawned, EntityFoliotJob.class).getUniqueID(), ItemNBTUtil.getSpiritEntityUUID(first.getStack()));
        assertEquals(ModItems.FLAME_OF_AUTOMATION, second.getStack().getItem());
        assertEquals(job.getId(), ItemNBTUtil.getBoundSpiritName(second.getStack()));
        start(job);
        assertEquals(1, dropped(ModItems.BOOK_OF_CALLING_FOLIOT_CLEANER));
        assertEquals(0, dropped(ModItems.FLAME_OF_AUTOMATION));
    }

    @Test
    void rejectedSpawnsAndInterruptedCastsDoNotIssueReceipts() {
        TileEntitySacrificialBowl receiver = receiver(1, ModBlocks.SILVER_SACRIFICIAL_BOWL);
        RitualEntityToSummon missing = new RitualEntityToSummon(new ResourceLocation("occultism", "nonexistent_test_entity"), 1);
        start(definition("failed_summon", "summon", null, null, missing, 1));
        start(definition("failed_hunt", "summon_wild_hunt", null, null, missing, 1));
        assertTrue(receiver.isEmpty());
        assertTrue(world.drops.isEmpty());
        world.states.clear();
        world.states.put(receiver.getPos(), ModBlocks.SILVER_SACRIFICIAL_BOWL.getDefaultState().withProperty(BlockSacrificialBowl.FACING, EnumFacing.DOWN));
        start(definition("interrupted", "summon", null, SpiritTier.FOLIOT, null, 1));
        assertTrue(receiver.isEmpty());
        assertEquals(1, dropped(Items.BOOK));
    }

    @Test
    void hopperExtractsTaggedResultAfterReloadAndCachedHandlerCannotDrainReplacement() throws Exception {
        TileEntitySacrificialBowl receiver = receiver(2, ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL);
        ItemStack result = new ItemStack(Items.DIAMOND, 140);
        result.setStackDisplayName("From the ritual");
        start(resultDefinition("large_result", result));
        var saved = receiver.writeToNBT(new NBTTagCompound());
        receiver = receiver(2, ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL);
        receiver.readFromNBT(saved);
        assertEquals(140, receiver.getStack().getCount());
        try (var ignored = enableItemCapability()) {
            var handler = receiver.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.DOWN);
            assertEquals(5, handler.extractItem(0, 5, true).getCount());
            assertEquals(1, handler.insertItem(0, new ItemStack(Items.APPLE), false).getCount());
            assertEquals(140, receiver.getStack().getCount());
            var hopper = new net.minecraft.tileentity.TileEntityHopper();
            hopper.setWorld(world);
            hopper.setPos(BlockPos.ORIGIN.up());
            assertEquals(Boolean.TRUE, net.minecraftforge.items.VanillaInventoryCodeHooks.extractHook(hopper));
            assertEquals("From the ritual", hopper.getStackInSlot(0).getDisplayName());
            assertEquals(1, hopper.getStackInSlot(0).getCount());
            assertEquals(139, receiver.getStack().getCount());
            receiver(2, ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL);
            assertTrue(handler.extractItem(0, 64, false).isEmpty());
            var center = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.DOWN);
            assertTrue(center.extractItem(0, 64, false).isEmpty());
        }
    }

    @Test
    void hopperStartsOneAcceleratedCastAndItsResultReachesTheOutputBowl() throws Exception {
        try (var ignored = enableItemCapability()) {
            world.states.put(BlockPos.ORIGIN, ModBlocks.IESNIUM_SACRIFICIAL_BOWL.getDefaultState());
            var output = receiver(2, ModBlocks.SACRIFICIAL_BOWL);
            var hopper = new net.minecraft.tileentity.TileEntityHopper();
            hopper.setWorld(world);
            hopper.setPos(BlockPos.ORIGIN.up());
            world.states.put(hopper.getPos(), net.minecraft.init.Blocks.HOPPER.getDefaultState());
            world.tiles.put(hopper.getPos(), hopper);
            var recipe = new RitualDefinition("pipe", "pipe", "summon_foliot", "craft_with_spirit_name",
                    new RitualIngredient(Items.BOOK, 1), new RitualResult(new ItemStack(Items.DIAMOND)), 20,
                    new RitualIngredient(Items.APPLE, 1));
            definitionsField.set(null, List.of(recipe));
            ItemStack books = new ItemStack(Items.BOOK, 3);
            ItemNBTUtil.setBoundSpiritName(books, "Astaroth");
            hopper.setInventorySlotContents(0, books);
            assertFalse(net.minecraftforge.items.VanillaInventoryCodeHooks.insertHook(hopper));
            assertEquals(3, hopper.getStackInSlot(0).getCount());
            var offering = world.installBowl(new BlockPos(6, 0, 6), false);
            offering.setStack(new ItemStack(Items.APPLE));
            var input = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
            assertEquals(2, input.insertItem(0, hopper.getStackInSlot(0), true).getCount());
            assertEquals(3, hopper.getStackInSlot(0).getCount());
            assertEquals(0L, bowl.getRitualGeneration());
            assertEquals(1, offering.getStack().getCount());
            assertTrue(net.minecraftforge.items.VanillaInventoryCodeHooks.insertHook(hopper));
            assertEquals(2, hopper.getStackInSlot(0).getCount());
            assertEquals(1, bowl.getStack().getCount());
            assertEquals(5, bowl.getRitualDuration());
            assertFalse(bowl.writeToNBT(new NBTTagCompound()).hasKey("CastingPlayerUUID"));
            assertFalse(net.minecraftforge.items.VanillaInventoryCodeHooks.insertHook(hopper));
            assertEquals(1L, bowl.getRitualGeneration());
            assertTrue(input.extractItem(0, 1, false).isEmpty());
            for (int tick = 0; tick < 5; tick++) bowl.update();
            assertFalse(bowl.isRitualActive());
            assertTrue(offering.isEmpty());
            assertEquals(Items.DIAMOND, output.getStack().getItem());
            assertEquals("Astaroth", ItemNBTUtil.getBoundSpiritName(output.getStack()));
        }
    }

    @Test
    void pipeRechecksThePatternAfterSimulationAndIgnoresStaleOrOccupiedBowls() throws Exception {
        try (var ignored = enableItemCapability()) {
            definitionsField.set(null, List.of(resultDefinition("pipe", new ItemStack(Items.DIAMOND))));
            var input = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.WEST);
            ItemStack books = new ItemStack(Items.BOOK, 4);
            assertEquals(3, input.insertItem(0, books, true).getCount());
            BlockPos cell = PentacleDetector.getRequiredSymbols(PentacleDetector.getDefinitionById("summon_foliot"), BlockPos.ORIGIN).get(0).getPos();
            world.states.remove(cell);
            assertEquals(4, input.insertItem(0, books, false).getCount());
            world.placeFoliotPentacle(BlockPos.ORIGIN);
            bowl.setStack(new ItemStack(Items.EMERALD));
            assertEquals(4, input.insertItem(0, books, false).getCount());
            assertEquals(Items.EMERALD, bowl.removeStack().getItem());
            world.unloaded.add(BlockPos.ORIGIN);
            assertEquals(4, input.insertItem(0, books, false).getCount());
            world.unloaded.clear();
            var replacement = world.installBowl(BlockPos.ORIGIN, true);
            assertEquals(4, input.insertItem(0, books, false).getCount());
            assertFalse(replacement.isRitualActive());
            assertEquals(0L, bowl.getRitualGeneration());
        }
    }

    @Test
    void pipeActivationKeepsItemUseGateAndRefundsOnlyTheAcceptedItemOnInterruption() throws Exception {
        try (var ignored = enableItemCapability()) {
            var result = new RitualResult(new ItemStack(Items.DIAMOND));
            var recipe = new RitualDefinition("wait", "wait", "summon_foliot", "craft", new RitualIngredient(Items.BOOK, 1),
                    result, result, 2, null, new RitualIngredient(Items.STICK, 1), new RitualIngredient[0]);
            definitionsField.set(null, List.of(recipe));
            var input = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
            ItemStack books = new ItemStack(Items.BOOK, 4);
            books.setStackDisplayName("refund");
            assertEquals(3, input.insertItem(0, books, false).getCount());
            assertEquals(4, books.getCount());
            for (int tick = 0; tick < 3; tick++) bowl.update();
            assertTrue(bowl.isWaitingForItemUse());
            assertEquals(0, bowl.getRitualProgress());
            assertEquals(1, input.insertItem(0, new ItemStack(Items.STICK), false).getCount());
            world.states.remove(PentacleDetector.getRequiredSymbols(PentacleDetector.getDefinitionById("summon_foliot"), BlockPos.ORIGIN).get(0).getPos());
            bowl.update();
            bowl.update();
            assertFalse(bowl.isRitualActive());
            assertEquals(1, dropped(Items.BOOK));
            assertEquals("refund", firstDrop(Items.BOOK).getDisplayName());
            assertEquals(0, dropped(Items.DIAMOND));
        }
    }

    @Test
    void automaticSummonDoesNotInheritACasterAndSacrificeIsNotSuppliedByInsertion() throws Exception {
        try (var ignored = enableItemCapability()) {
            var input = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
            var books = new ItemStack(Items.BOOK);
            definitionsField.set(null, List.of(definition("ownerless", "summon", null, SpiritTier.FOLIOT, null, 1)));
            var receiver = receiver(1, ModBlocks.SILVER_SACRIFICIAL_BOWL);
            assertTrue(input.insertItem(0, books, false).isEmpty());
            bowl.update();
            var spirit = firstOf(world.spawned, EntityBoundSpirit.class);
            assertTrue(spirit != null && spirit.getOwnerId() == null);
            assertEquals("ownerless", ItemNBTUtil.getBoundSpiritName(receiver.getStack()));
            RitualResult result = new RitualResult(new ItemStack(Items.DIAMOND));
            var recipe = new RitualDefinition("gate", "gate", "summon_foliot", "craft", new RitualIngredient(Items.BOOK, 1),
                    result, result, 1, new RitualSacrifice("c:sheep", "sheep"));
            definitionsField.set(null, List.of(recipe));
            assertTrue(input.insertItem(0, books, false).isEmpty());
            bowl.update();
            assertTrue(bowl.isWaitingForSacrifice());
            assertEquals(0, bowl.getRitualProgress());
        }
    }

    @Test
    void hoppersFeedThePublishedCrusherRitualAndExtractItsLinkedBook() throws Exception {
        RitualBundleLoadTest.bootstrap();
        ModOreDictionary.register();
        RitualRecipeManager.load();
        var recipe = RitualRecipeManager.getById("summon_foliot_crusher");
        assertNotNull(recipe);
        try (var ignored = enableItemCapability()) {
            var output = receiver(3, ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL);
            var wallAbove = world.installBowl(BlockPos.ORIGIN.up(2), false);
            world.states.put(wallAbove.getPos(), ModBlocks.SACRIFICIAL_BOWL.getDefaultState()
                    .withProperty(BlockSacrificialBowl.FACING, EnumFacing.WEST));
            TileEntityHopper activation = installHopper(bowl.getPos().up(), EnumFacing.DOWN);
            ItemStack book = new ItemStack(ModItems.BOOK_OF_BINDING_BOUND_FOLIOT);
            ItemNBTUtil.setBoundSpiritName(book, "Astaroth");
            activation.setInventorySlotContents(0, book);
            assertFalse(VanillaInventoryCodeHooks.insertHook(activation));
            assertEquals(1, activation.getStackInSlot(0).getCount());

            var offerings = new ArrayList<TileEntitySacrificialBowl>();
            Item[] metals = {Items.IRON_INGOT, Items.GOLD_INGOT, FfdContent.item("copper_ingot"), ModItems.SILVER_INGOT};
            var blocks = List.of(ModBlocks.SACRIFICIAL_BOWL, ModBlocks.DARK_SACRIFICIAL_BOWL,
                    ModBlocks.COPPER_SACRIFICIAL_BOWL, ModBlocks.SILVER_SACRIFICIAL_BOWL);
            for (int i = 0; i < metals.length; i++) {
                BlockPos pos = new BlockPos(6, 0, i - 2);
                var offering = world.installBowl(pos, false);
                world.states.put(pos, blocks.get(i).getDefaultState().withProperty(BlockSacrificialBowl.FACING,
                        EnumFacing.byHorizontalIndex(i)));
                offerings.add(offering);
                TileEntityHopper feeder = installHopper(pos.up(), EnumFacing.DOWN);
                feeder.setInventorySlotContents(0, new ItemStack(metals[i], 3));
                assertTrue(VanillaInventoryCodeHooks.insertHook(feeder));
                assertFalse(VanillaInventoryCodeHooks.insertHook(feeder));
                assertEquals(2, feeder.getStackInSlot(0).getCount());
                assertEquals(metals[i], offering.getStack().getItem());
                assertEquals(1, offering.getStack().getCount());
            }

            assertTrue(VanillaInventoryCodeHooks.insertHook(activation));
            assertTrue(activation.getStackInSlot(0).isEmpty());
            assertEquals(recipe.getId(), bowl.getActiveRitualId());
            assertEquals(recipe.getDurationTicks(), bowl.getRitualDuration());
            for (int tick = 0; tick < recipe.getDurationTicks(); tick++) {
                world.setTotalWorldTime(tick + 1L);
                bowl.update();
            }
            assertFalse(bowl.isRitualActive());
            assertEquals(1L, bowl.getRitualGeneration());
            assertTrue(offerings.stream().allMatch(TileEntitySacrificialBowl::isEmpty));
            assertTrue(world.drops.isEmpty());
            var spirit = firstOf(world.spawned, EntityFoliotJob.class);
            assertNotNull(spirit);
            assertEquals(SpiritJobType.CRUSHER, spirit.getJobType());
            assertEquals(1, world.spawned.size());
            assertEquals(ModItems.BOOK_OF_CALLING_FOLIOT_CRUSHER, output.getStack().getItem());
            assertTrue(wallAbove.isEmpty());
            var collector = installHopper(output.getPos().down(), EnumFacing.DOWN);
            assertEquals(Boolean.TRUE, VanillaInventoryCodeHooks.extractHook(collector));
            assertTrue(output.isEmpty());
            ItemStack linkedBook = collector.getStackInSlot(0);
            assertEquals(ModItems.BOOK_OF_CALLING_FOLIOT_CRUSHER, linkedBook.getItem());
            assertEquals(1, linkedBook.getCount());
            assertEquals(spirit.getUniqueID(), ItemNBTUtil.getSpiritEntityUUID(linkedBook));
            assertEquals("Astaroth", ItemNBTUtil.getBoundSpiritName(linkedBook));
        }
    }

    @Test
    void allSixUprightBowlsExposeOneSlotThatPreservesTaggedOffersAndSimulation() throws Exception {
        try (var ignored = enableItemCapability()) {
            for (var block : List.of(ModBlocks.SACRIFICIAL_BOWL, ModBlocks.COPPER_SACRIFICIAL_BOWL,
                    ModBlocks.SILVER_SACRIFICIAL_BOWL, ModBlocks.DARK_SACRIFICIAL_BOWL,
                    ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL, ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL)) {
                BlockPos pos = BlockPos.ORIGIN.east(6);
                var offering = world.installBowl(pos, false);
                world.states.put(pos, block.getStateFromMeta(0));
                var slot = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
                assertNotNull(slot);
                assertTrue(offering.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null));
                for (EnumFacing face : EnumFacing.values()) {
                    assertTrue(offering.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face));
                    assertSame(slot, offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, face));
                }
                assertEquals(1, slot.getSlots());
                assertEquals(1, slot.getSlotLimit(0));
                ItemStack apples = new ItemStack(Items.APPLE, 4);
                apples.setStackDisplayName("First offering");
                int before = world.updates;
                world.setTotalWorldTime(12L);
                ItemStack preview = slot.insertItem(0, apples, true);
                assertEquals(3, preview.getCount());
                assertEquals("First offering", preview.getDisplayName());
                assertTrue(offering.isEmpty());
                assertEquals(0L, offering.getLastChangeTime());
                assertEquals(before, world.updates);

                assertSame(apples, slot.insertItem(1, apples, false));
                ItemStack remainder = slot.insertItem(0, apples, false);
                assertEquals(3, remainder.getCount());
                assertEquals("First offering", remainder.getDisplayName());
                assertEquals(4, apples.getCount());
                assertEquals(1, slot.getStackInSlot(0).getCount());
                assertEquals(12L, offering.getLastChangeTime());
                assertEquals(before + 1, world.updates);
                apples.setStackDisplayName("Changed outside");
                remainder.setStackDisplayName("Changed remainder");
                slot.getStackInSlot(0).setStackDisplayName("Changed snapshot");
                var stored = slot.getStackInSlot(0);
                assertEquals("First offering", stored.getDisplayName());
                assertSame(stored, slot.insertItem(0, stored, false));
                assertSame(apples, slot.insertItem(0, apples, true));
                assertSame(apples, slot.insertItem(0, apples, false));
                assertTrue(slot.extractItem(1, 1, false).isEmpty());
                assertTrue(slot.extractItem(0, 0, false).isEmpty());
                assertTrue(slot.extractItem(0, -1, false).isEmpty());
                var simulated = slot.extractItem(0, 1, true);
                assertEquals(1, simulated.getCount());
                assertEquals("First offering", simulated.getDisplayName());
                simulated.setStackDisplayName("Changed preview");
                assertEquals("First offering", offering.getStack().getDisplayName());
                assertEquals(before + 1, world.updates);
                world.setTotalWorldTime(13L);
                var hopper = installHopper(pos.down(), EnumFacing.DOWN);
                assertEquals(Boolean.TRUE, VanillaInventoryCodeHooks.extractHook(hopper));
                assertEquals("First offering", hopper.getStackInSlot(0).getDisplayName());
                assertEquals(1, hopper.getStackInSlot(0).getCount());
                assertTrue(offering.isEmpty());
                assertEquals(13L, offering.getLastChangeTime());
                assertEquals(before + 2, world.updates);
            }
        }
    }

    @Test
    void uprightBowlLimitDoesNotTruncateLegacyOrOversizedTaggedStock() throws Exception {
        try (var ignored = enableItemCapability()) {
            BlockPos pos = BlockPos.ORIGIN.east(6);
            for (int count : new int[] {23, 140}) {
                var offering = world.installBowl(pos, false);
                ItemStack oldStack = new ItemStack(Items.DIAMOND, count);
                oldStack.setStackDisplayName("Kept stock");
                var saved = offering.writeToNBT(new NBTTagCompound());
                if (count > Byte.MAX_VALUE) {
                    offering.setStack(oldStack);
                    saved = offering.writeToNBT(new NBTTagCompound());
                    assertEquals(count, saved.getCompoundTag("Item").getInteger("BowlCount"));
                } else {
                    saved.setTag("Item", oldStack.writeToNBT(new NBTTagCompound()));
                    assertFalse(saved.getCompoundTag("Item").hasKey("BowlCount"));
                }
                offering = world.installBowl(pos, false);
                offering.readFromNBT(saved);
                var slot = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.UP);
                assertNotNull(slot);
                var more = oldStack.copy();
                more.setCount(1);
                assertSame(more, slot.insertItem(0, more, false));
                assertEquals(count, slot.getStackInSlot(0).getCount());
                assertEquals(oldStack.getTagCompound(), slot.getStackInSlot(0).getTagCompound());
                int extracted = Math.min(count, oldStack.getMaxStackSize());
                assertEquals(extracted, slot.extractItem(0, 200, true).getCount());
                assertEquals(count, offering.getStack().getCount());
                var taken = slot.extractItem(0, 200, false);
                assertEquals(extracted, taken.getCount());
                assertEquals(oldStack.getTagCompound(), taken.getTagCompound());
                assertEquals(count - extracted, offering.getStack().getCount());
                if (!offering.isEmpty()) {
                    saved = offering.writeToNBT(new NBTTagCompound());
                    var restored = world.installBowl(pos, false);
                    restored.readFromNBT(saved);
                    assertEquals(count - extracted, restored.getStack().getCount());
                    assertEquals(oldStack.getTagCompound(), restored.getStack().getTagCompound());
                }
            }
        }
    }

    @Test
    void cachedOfferingHandlersCannotReadOrMutateAnUnavailableBowl() throws Exception {
        try (var ignored = enableItemCapability()) {
            BlockPos pos = BlockPos.ORIGIN.east(6);
            var offering = world.installBowl(pos, false);
            var upright = world.getBlockState(pos);
            var slot = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(slot);
            ItemStack items = new ItemStack(Items.BREAD, 2);
            assertEquals(1, slot.insertItem(0, items, false).getCount());
            world.unloaded.add(pos);
            assertUnavailable(slot, items);
            offering.onChunkUnload();
            world.unloaded.remove(pos);
            offering.onLoad();
            assertUnavailable(slot, items);
            var afterLoad = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(afterLoad);
            assertEquals(1, afterLoad.getStackInSlot(0).getCount());
            var inverted = upright.withProperty(BlockSacrificialBowl.FACING, EnumFacing.DOWN);
            assertFalse(offering.shouldRefresh(world, pos, upright, inverted));
            world.states.put(pos, inverted);
            assertUnavailable(afterLoad, items);
            assertEquals(1, offering.getStack().getCount());
            var output = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(output);
            assertSame(items, output.insertItem(0, items, false));
            assertEquals(1, output.extractItem(0, 1, false).getCount());
            assertUnavailable(afterLoad, items);
            assertTrue(offering.isEmpty());
            assertFalse(offering.shouldRefresh(world, pos, inverted, upright));
            world.states.put(pos, upright);
            assertUnavailable(afterLoad, items);
            assertUnavailable(output, items);
            var afterFlip = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(afterFlip);
            assertEquals(1, afterFlip.insertItem(0, items, false).getCount());
            offering.invalidate();
            assertUnavailable(afterFlip, items);
            assertFalse(offering.hasCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH));
            offering.validate();
            assertUnavailable(afterFlip, items);
            var beforeReplacement = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(beforeReplacement);
            assertEquals(1, beforeReplacement.getStackInSlot(0).getCount());
            var replacement = world.installBowl(pos, false);
            assertUnavailable(beforeReplacement, items);
            assertTrue(replacement.isEmpty());
            var installed = replacement.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(installed);
            world.states.put(pos, Blocks.STONE.getDefaultState());
            assertUnavailable(installed, items);

            var client = new RitualTestWorld(true);
            var clientBowl = client.installBowl(pos, false);
            var clientSlot = clientBowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(clientSlot);
            assertSame(items, clientSlot.insertItem(0, items, true));
            assertSame(items, clientSlot.insertItem(0, items, false));
            assertTrue(clientBowl.isEmpty());
            clientBowl.setStack(items);
            assertTrue(clientSlot.extractItem(0, 1, true).isEmpty());
            assertTrue(clientSlot.extractItem(0, 1, false).isEmpty());
            assertEquals(2, clientBowl.getStack().getCount());
            assertEquals(0, client.updates);
        }
    }

    @Test
    void manualOfferingPlacementAndRetrievalStillWorkAlongsideAutomation() throws Exception {
        try (var ignored = enableItemCapability()) {
            BlockPos pos = BlockPos.ORIGIN.east(6);
            var offering = world.installBowl(pos, false);
            var state = world.getBlockState(pos);
            var player = new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "offerings")) {
                @Override public boolean isSpectator() { return false; }
                @Override public boolean isCreative() { return false; }
            };
            var held = new ItemStack(Items.APPLE, 3);
            held.setStackDisplayName("By hand");
            player.setHeldItem(EnumHand.MAIN_HAND, held);
            var slot = offering.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(slot);
            assertTrue(state.getBlock().onBlockActivated(world, pos, state, player, EnumHand.MAIN_HAND, EnumFacing.UP, .5F, .5F, .5F));
            assertEquals(2, player.getHeldItemMainhand().getCount());
            assertEquals("By hand", slot.getStackInSlot(0).getDisplayName());
            assertEquals(1, slot.getStackInSlot(0).getCount());
            assertTrue(state.getBlock().onBlockActivated(world, pos, state, player, EnumHand.MAIN_HAND, EnumFacing.UP, .5F, .5F, .5F));
            assertTrue(slot.getStackInSlot(0).isEmpty());
            assertEquals(3, player.getHeldItemMainhand().getCount());
            assertEquals("By hand", player.getHeldItemMainhand().getDisplayName());
        }
    }

    private TileEntityHopper installHopper(BlockPos pos, EnumFacing facing) {
        var hopper = new TileEntityHopper();
        hopper.setWorld(world);
        hopper.setPos(pos);
        world.states.put(pos, Blocks.HOPPER.getDefaultState().withProperty(BlockHopper.FACING, facing));
        world.tiles.put(pos, hopper);
        return hopper;
    }

    private static void assertUnavailable(IItemHandler slot, ItemStack items) {
        assertTrue(slot.getStackInSlot(0).isEmpty());
        assertSame(items, slot.insertItem(0, items, true));
        assertSame(items, slot.insertItem(0, items, false));
        assertTrue(slot.extractItem(0, 1, true).isEmpty());
        assertTrue(slot.extractItem(0, 1, false).isEmpty());
    }

    @SuppressWarnings("unchecked")
    static AutoCloseable enableItemCapability() throws Exception {
        var original = CapabilityItemHandler.ITEM_HANDLER_CAPABILITY;
        if (original == null) {
            var ctor = net.minecraftforge.common.capabilities.Capability.class.getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            CapabilityItemHandler.ITEM_HANDLER_CAPABILITY = (net.minecraftforge.common.capabilities.Capability<IItemHandler>)
                    ctor.newInstance(IItemHandler.class.getName(), null, null);
        }
        return () -> CapabilityItemHandler.ITEM_HANDLER_CAPABILITY = original;
    }

    // -- helpers -----------------------------------------------------------------------------

    private RitualDefinition repairDefinition() {
        ItemStack placeholder = new ItemStack(Items.DIAMOND);
        return new RitualDefinition("repair_dispatch", "repair_dispatch", null, "summon_foliot", "repair",
                new RitualIngredient(Items.IRON_PICKAXE, 1), new RitualResult(placeholder),
                new RitualResult(placeholder), 20, null, null, null, null, null, -1);
    }

    private void startWithActivation(RitualDefinition definition, ItemStack activation) {
        try {
            definitionsField.set(null, Arrays.asList(definition));
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
        bowl.startRitual(definition, activation);
        for (int index = 0; index < 40; index++) {
            bowl.update();
        }
        assertFalse(bowl.isRitualActive(), "The ritual should have finished within the tick budget");
    }

    private RitualDefinition resultDefinition(String id, ItemStack result) {
        return new RitualDefinition(id, id, null, "summon_foliot", "craft",
                new RitualIngredient(Items.BOOK, 1), new RitualResult(result), new RitualResult(result), 20,
                null, null, null, null, null, -1);
    }

    private void startWithNamedActivation(RitualDefinition definition) {
        ItemStack activation = new ItemStack(Items.BOOK);
        activation.setTagCompound(new NBTTagCompound());
        ItemNBTUtil.setBoundSpiritName(activation, "Astaroth");
        try {
            definitionsField.set(null, Arrays.asList(definition));
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
        bowl.startRitual(definition, activation);
        for (int index = 0; index < 40; index++) {
            bowl.update();
        }
        assertFalse(bowl.isRitualActive(), "The ritual should have finished within the tick budget");
    }

    private ItemStack firstDrop(net.minecraft.item.Item item) {
        for (EntityItem drop : world.drops) {
            if (drop.getItem().getItem() == item) {
                return drop.getItem();
            }
        }
        return null;
    }

    private RitualDefinition definition(String id, String ritualType, SpiritJobType job, SpiritTier tier,
            RitualEntityToSummon summon, int duration) {
        RitualResult result = new RitualResult(new ItemStack(Items.DIAMOND));
        return new RitualDefinition(id, id, null, "summon_foliot", ritualType,
                new RitualIngredient(Items.BOOK, 1), result, result, duration,
                null, null, summon, job, tier, -1);
    }

    private void start(RitualDefinition definition) {
        try {
            definitionsField.set(null, Arrays.asList(definition));
        } catch (IllegalAccessException exception) {
            throw new AssertionError(exception);
        }
        bowl.startRitual(definition, new ItemStack(Items.BOOK));
        for (int index = 0; index < 40; index++) {
            bowl.update();
        }
        assertFalse(bowl.isRitualActive(), "The ritual should have finished within the tick budget");
    }

    private static <T> T firstOf(List<Entity> entities, Class<T> type) {
        for (Entity entity : entities) {
            if (type.isInstance(entity)) {
                return type.cast(entity);
            }
        }
        return null;
    }

    private static String describe(List<Entity> entities) {
        StringBuilder builder = new StringBuilder();
        for (Entity entity : entities) {
            builder.append(entity.getClass().getSimpleName()).append(' ');
        }
        return builder.toString().trim();
    }

    private int dropped(net.minecraft.item.Item item) {
        return world.drops.stream().filter(drop -> drop.getItem().getItem() == item)
                .mapToInt(drop -> drop.getItem().getCount()).sum();
    }
}
