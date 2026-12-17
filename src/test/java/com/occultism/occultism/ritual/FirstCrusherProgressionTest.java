package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.google.common.base.Predicate;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.occultism.occultism.entity.EntityFoliotJob;
import com.occultism.occultism.handler.PlayerEventHandler;
import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.registry.ModOreDictionary;
import com.occultism.occultism.registry.ModRecipes;
import com.occultism.occultism.spirit.SpiritJobType;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.JsonContext;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FirstCrusherProgressionTest {
    private static final BlockPos CENTER = new BlockPos(0, 64, 0);
    private static final BlockPos FIRE = CENTER.east(14);
    private final BootstrapWorld world = new BootstrapWorld();
    private final EntityPlayer player = new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "first_crusher")) {
        public boolean isCreative() { return false; }
        public boolean isSpectator() { return false; }
    };

    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
        ModOreDictionary.register();
        ModRecipes.register();
        RitualRecipeManager.load();
        if (TileEntity.getKey(TileEntitySacrificialBowl.class) == null) {
            TileEntity.register("occultism:sacrificial_bowl", TileEntitySacrificialBowl.class);
        }
    }

    @Test
    void summonWithCraftedEquipmentWithoutOtherworldSightOrTrading() throws Exception {
        ItemStack dictionary = startSpiritFireFromHarvest();
        ItemStack boundBook = makeBindingBook(dictionary);
        ItemStack chalk = makeWhiteChalk();
        ItemStack tallow = obtainTallow();
        buildCircle(chalk, tallow);
        summonAndCheck(boundBook);
    }

    private ItemStack startSpiritFireFromHarvest() throws Exception {
        List<ItemStack> seeds = new ArrayList<>();
        world.rand.setSeed(415);
        for (int i = 0; i < 2048 && seeds.size() < 2; i++) {
            PlayerEventHandler.onHarvestDrops(new BlockEvent.HarvestDropsEvent(world, FIRE,
                    Blocks.TALLGRASS.getStateFromMeta(1), 0, 1F, seeds, player, false));
        }
        assertEquals(2, seeds.size());
        ItemStack dictionary = craft("dictionary_of_spirits", seeds.get(0), new ItemStack(Items.BOOK));
        BlockPos farm = FIRE.east(4);
        world.states.put(farm.down(), Blocks.FARMLAND.getDefaultState());
        useOnGround(seeds.get(1), farm);
        assertSame(ModBlocks.DATURA_CROP, world.getBlockState(farm).getBlock());
        BlockCrops crop = (BlockCrops) ModBlocks.DATURA_CROP;
        NonNullList<ItemStack> harvest = NonNullList.create();
        crop.getDrops(harvest, world, farm, crop.withAge(crop.getMaxAge()), 0);
        ItemStack fruit = harvest.stream().filter(s -> s.getItem() == ModItems.DATURA).findFirst().orElseThrow();
        world.states.put(FIRE.down(), Blocks.STONE.getDefaultState());
        EntityItem dropped = new EntityItem(world, FIRE.getX() + .5, FIRE.getY(), FIRE.getZ() + .5, fruit);
        world.spawnEntity(dropped);
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        PlayerEventHandler.onRightClickBlock(new PlayerInteractEvent.RightClickBlock(player, EnumHand.MAIN_HAND,
                FIRE.down(), EnumFacing.UP, Vec3d.ZERO) {
            @Override public boolean isCancelable() { return true; }
        });
        assertTrue(dropped.isDead);
        assertSame(ModBlocks.SPIRIT_FIRE, world.getBlockState(FIRE).getBlock());

        return dictionary;
    }

    private ItemStack makeBindingBook(ItemStack dictionary) throws Exception {
        ItemStack emptyBook = craft("book_of_binding_empty", burn(new ItemStack(Items.FEATHER)),
                burn(new ItemStack(Items.DYE, 1, 0)), burn(new ItemStack(Items.BOOK)));
        ItemStack lapis = new ItemStack(Items.DYE, 1, 4);
        ItemStack foliotBook = craft("book_of_binding_foliot_from_empty", ItemStack.EMPTY, lapis, ItemStack.EMPTY,
                lapis, emptyBook, lapis, ItemStack.EMPTY, lapis);
        return craft("book_of_binding_bound_foliot_from_unbound", foliotBook, dictionary);
    }

    private ItemStack makeWhiteChalk() throws Exception {
        ItemStack ashes = burn(new ItemStack(Blocks.LOG, 3));
        ItemStack stone = burn(new ItemStack(Blocks.STONE, 3, 5));
        List<ItemStack> chalkInputs = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            chalkInputs.add(smelt(smelt(stone.splitStack(1))));
            chalkInputs.add(ashes.splitStack(1));
            chalkInputs.add(ItemStack.EMPTY);
        }
        ItemStack chalk = burn(craft("chalk_white_impure", chalkInputs.toArray(ItemStack[]::new)));
        assertSame(ModItems.CHALK_WHITE, chalk.getItem());
        return chalk;
    }

    private ItemStack obtainTallow() throws Exception {
        ItemStack iron = new ItemStack(Items.IRON_INGOT), stick = new ItemStack(Items.STICK);
        player.setHeldItem(EnumHand.MAIN_HAND, craft("butcher_knife", ItemStack.EMPTY, iron, stick,
                iron, stick, ItemStack.EMPTY, stick));
        List<EntityItem> loot = new ArrayList<>();
        PlayerEventHandler.onLivingDrops(new LivingDropsEvent(new EntityCow(world), DamageSource.causePlayerDamage(player), loot, 0, true));
        return loot.stream().map(EntityItem::getItem).filter(s -> s.getItem() == ModItems.TALLOW).findFirst().orElseThrow();
    }

    private void buildCircle(ItemStack chalk, ItemStack tallow) throws Exception {
        var definition = PentacleDetector.getDefinitionById("summon_foliot");
        for (var symbol : PentacleDetector.getRequiredSymbols(definition, CENTER)) {
            BlockPos pos = symbol.getPos();
            world.states.put(pos.down(), Blocks.STONE.getDefaultState());
            switch (symbol.getSymbol()) {
                case 'W' -> useOnGround(chalk, pos);
                case '1' -> place(craft("large_candle", new ItemStack(Items.STRING), ItemStack.EMPTY,
                        ItemStack.EMPTY, tallow.splitStack(1)), pos);
                default -> fail("Unexpected first-tier symbol " + symbol.getSymbol());
            }
        }
        assertTrue(tallow.isEmpty());
        ItemStack rock = new ItemStack(Blocks.STONE), gold = new ItemStack(Items.GOLD_INGOT);
        place(craft("golden_sacrificial_bowl", gold, ItemStack.EMPTY, gold, ItemStack.EMPTY, gold,
                ItemStack.EMPTY, rock, rock, rock), CENTER);
    }

    private void summonAndCheck(ItemStack boundBook) throws Exception {
        ItemStack rock = new ItemStack(Blocks.STONE);
        var costs = List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT),
                new ItemStack(FfdContent.item("copper_ingot")), smelt(new ItemStack(ModBlocks.SILVER_ORE)));
        for (int i = 0; i < costs.size(); i++) {
            BlockPos pos = CENTER.add(6, 0, i - 2);
            place(craft("sacrificial_bowl", rock, ItemStack.EMPTY, rock, ItemStack.EMPTY, rock), pos);
            assertTrue(((TileEntitySacrificialBowl) world.getTileEntity(pos)).insertOffering(costs.get(i)));
        }
        player.setHeldItem(EnumHand.MAIN_HAND, boundBook);
        IBlockState center = world.getBlockState(CENTER);
        var bowl = (TileEntitySacrificialBowl) world.getTileEntity(CENTER);
        BlockPos candlePos = world.states.entrySet().stream().filter(e -> e.getValue().getBlock() == ModBlocks.LARGE_CANDLE)
                .findFirst().orElseThrow().getKey();
        IBlockState candle = world.states.remove(candlePos);
        center.getBlock().onBlockActivated(world, CENTER, center, player, EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F);
        assertFalse(bowl.isRitualActive());
        assertSame(ModItems.BOOK_OF_BINDING_BOUND_FOLIOT, player.getHeldItemMainhand().getItem());
        assertEquals(1, player.getHeldItemMainhand().getCount());
        world.states.put(candlePos, candle);
        center.getBlock().onBlockActivated(world, CENTER, center, player, EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F);
        assertEquals("summon_foliot_crusher", bowl.getActiveRitualId());
        int duration = bowl.getRitualDuration();
        for (int i = 0; i < duration; i++) {
            world.setTotalWorldTime(world.getTotalWorldTime() + 1);
            bowl.update();
        }
        var spirits = world.spawned.stream().filter(EntityFoliotJob.class::isInstance).map(EntityFoliotJob.class::cast).toList();
        assertEquals(1, spirits.size());
        assertEquals(SpiritJobType.CRUSHER, spirits.getFirst().getJobType());
        assertTrue(world.drops.stream().map(EntityItem::getItem).anyMatch(s -> s.getItem() == ModItems.BOOK_OF_CALLING_FOLIOT_CRUSHER
                && spirits.getFirst().getUniqueID().equals(ItemNBTUtil.getSpiritEntityUUID(s))));
    }

    private ItemStack craft(String id, ItemStack... slots) throws Exception {
        var matrix = new InventoryCrafting(new Container() {
            public boolean canInteractWith(EntityPlayer player) { return true; }
        }, 3, 3);
        for (int i = 0; i < slots.length; i++) matrix.setInventorySlotContents(i, slots[i].copy());
        var json = new JsonParser().parse(Files.readString(Path.of("src/main/resources/assets/occultism/recipes", id + ".json")));
        var recipe = CraftingHelper.getRecipe(json.getAsJsonObject(), new JsonContext("occultism"));
        assertTrue(recipe.matches(matrix, world), id);
        return recipe.getCraftingResult(matrix);
    }

    private ItemStack smelt(ItemStack stack) {
        var output = FurnaceRecipes.instance().getSmeltingResult(stack).copy();
        assertFalse(output.isEmpty(), "No smelting result for " + stack);
        return output;
    }

    private ItemStack burn(ItemStack stack) {
        EntityItem input = new EntityItem(world, FIRE.getX(), FIRE.getY(), FIRE.getZ(), stack);
        IBlockState fire = world.getBlockState(FIRE);
        fire.getBlock().onEntityCollision(world, FIRE, fire, input);
        assertNotSame(stack.getItem(), input.getItem().getItem());
        return input.getItem();
    }

    private void useOnGround(ItemStack held, BlockPos pos) {
        player.setHeldItem(EnumHand.MAIN_HAND, held);
        assertEquals(EnumActionResult.SUCCESS, held.getItem().onItemUse(player, world, pos.down(),
                EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F));
    }

    private void place(ItemStack result, BlockPos pos) {
        Block block = Block.getBlockFromItem(result.getItem());
        assertNotSame(Blocks.AIR, block);
        var state = block.getDefaultState();
        world.setBlockState(pos, state, 3);
        if (block.hasTileEntity(state)) {
            TileEntity tile = block.createTileEntity(world, state);
            tile.setWorld(world);
            tile.setPos(pos);
            world.tiles.put(pos, tile);
        }
    }

    private static class BootstrapWorld extends RitualTestWorld {
        BootstrapWorld() { super(false); }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            states.put(pos, state);
            return true;
        }
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box,
                Predicate<? super T> predicate) {
            return spawned.stream().filter(type::isInstance).<T>map(type::cast)
                    .filter(e -> box.intersects(e.getEntityBoundingBox()) && (predicate == null || predicate.apply(e))).toList();
        }
    }
}
