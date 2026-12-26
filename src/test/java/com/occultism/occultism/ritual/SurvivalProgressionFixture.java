package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.google.common.base.Predicate;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.occultism.occultism.entity.EntityAfritWild;
import com.occultism.occultism.entity.EntityFoliotJob;
import com.occultism.occultism.entity.EntityMaridWild;
import com.occultism.occultism.entity.EntityPossessedBee;
import com.occultism.occultism.entity.EntityPossessedEndermite;
import com.occultism.occultism.entity.EntityPossessedSkeleton;
import com.occultism.occultism.entity.EntityPossessedWitch;
import com.occultism.occultism.entity.EntityWildHuntWitherSkeleton;
import com.occultism.occultism.handler.PlayerEventHandler;
import com.occultism.occultism.handler.RitualSacrificeHandler;
import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.registry.ModOreDictionary;
import com.occultism.occultism.registry.ModRecipes;
import com.occultism.occultism.spirit.SpiritJobType;
import com.occultism.occultism.spirit.SpiritTier;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySkull;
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
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.junit.jupiter.api.BeforeAll;

abstract class SurvivalProgressionFixture {
    static final BlockPos CENTER = new BlockPos(0, 64, 0);
    private static final BlockPos FIRE = CENTER.east(14);
    final RitualTestWorld world = new BootstrapWorld();
    final Map<Character, ItemStack> chalks = new HashMap<>();
    private final List<ItemStack> skulls = new ArrayList<>();
    private final List<ItemStack> witherSkulls = new ArrayList<>();
    private final Random lootRandom = new Random(415);
    private EntityFoliotJob foliot;
    private String circle;
    final EntityPlayer player = new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "first_crusher")) {
        public boolean isCreative() { return false; }
        public boolean isSpectator() { return false; }
    };

    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
        ModOreDictionary.register();
        ModRecipes.register();
        RitualEntityFixtures.register("possessed_skeleton", EntityPossessedSkeleton.class);
        RitualEntityFixtures.register("possessed_endermite", EntityPossessedEndermite.class);
        RitualEntityFixtures.register("possessed_witch", EntityPossessedWitch.class);
        RitualEntityFixtures.register("possessed_bee", EntityPossessedBee.class);
        RitualEntityFixtures.register("afrit_wild", EntityAfritWild.class);
        RitualEntityFixtures.register("marid_wild", EntityMaridWild.class);
        RitualEntityFixtures.register("wild_hunt_wither_skeleton", EntityWildHuntWitherSkeleton.class);
        RitualRecipeManager.load();
        if (TileEntity.getKey(TileEntitySacrificialBowl.class) == null) {
            TileEntity.register("occultism:sacrificial_bowl", TileEntitySacrificialBowl.class);
        }
    }

    record MaridStage(EntityFoliotJob crusher, ItemStack pickaxe) {}

    MaridStage reachMarid(IesniumHarvestFixture ore) throws Exception {
        var pickaxe = reachAfrit(ore);
        var pentacles = List.of("craft_afrit", "summon_unbound_marid", "summon_marid");
        buildCircle("possess_foliot");
        collectSkulls(pentacles);
        collectWitherSkulls(4 + symbolCount(pentacles, '4'));
        var star = obtainNetherStar();
        obtainBlackChalk(star);
        obtainBlueChalk();
        buildCircle("summon_marid");
        var iesnium = new ItemStack[9];
        for (int i = 0; i < iesnium.length; i++) iesnium[i] = smelt(ore.mine(pickaxe));
        offer(vanillaBlock("diamond_block", Items.DIAMOND), craft("iesnium_block", iesnium),
                vanillaBlock("emerald_block", Items.EMERALD), new ItemStack(FfdContent.item("netherite_block")),
                new ItemStack(Items.GHAST_TEAR));
        var book = bindingBook("marid");
        checkMissingSymbol(book, 'U');
        start("summon_marid_crusher", book);
        var marid = checkCrusher(finish(), SpiritTier.MARID, ModItems.BOOK_OF_CALLING_MARID_CRUSHER);
        return new MaridStage(marid, pickaxe);
    }

    ItemStack reachAfrit(IesniumHarvestFixture ore) throws Exception {
        var pickaxe = reachDjinni(List.of("summon_djinni", "craft_djinni", "possess_djinni",
                "summon_unbound_afrit", "summon_afrit"));
        var rod = craft("divination_rod", ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT), ItemStack.EMPTY,
                new ItemStack(Blocks.GLASS), gem(), new ItemStack(Blocks.GLASS), ItemStack.EMPTY, new ItemStack(Items.GOLD_INGOT));
        ore.attune(rod);
        obtainOrangeChalk();
        obtainRedChalk(ore, pickaxe);
        buildCircle("summon_afrit");
        var dust = crush(ore.mine(pickaxe));
        assertSame(ModItems.IESNIUM_DUST, dust.getItem());
        offer(dust.splitStack(1), crush(new ItemStack(Items.EMERALD)), crush(new ItemStack(Items.DYE, 1, 4)),
                crush(new ItemStack(FfdContent.item("amethyst_shard"))), crush(new ItemStack(Blocks.OBSIDIAN)));
        var book = bindingBook("afrit");
        checkMissingSymbol(book, '3');
        start("summon_afrit_crusher", book);
        checkCrusher(finish(), SpiritTier.AFRIT, ModItems.BOOK_OF_CALLING_AFRIT_CRUSHER);
        return pickaxe;
    }

    ItemStack vanillaBlock(String id, Item ingredient) throws Exception {
        ItemStack[] slots = new ItemStack[9];
        for (int i = 0; i < slots.length; i++) slots[i] = new ItemStack(ingredient);
        return craft("minecraft:" + id, slots);
    }

    int symbolCount(List<String> circles, char symbol) {
        return (int) circles.stream()
                .flatMap(id -> PentacleDetector.getRequiredSymbols(PentacleDetector.getDefinitionById(id), CENTER).stream())
                .filter(s -> s.getSymbol() == symbol).count();
    }

    void collectSkulls(List<String> circles) throws Exception {
        int count = symbolCount(circles, '2');
        for (int i = 0; i < count; i++) skulls.add(skeletonSkull());
    }

    ItemStack skeletonSkull() throws Exception {
        var skeleton = possess("skeleton", EntityPossessedSkeleton.class, new ItemStack(Items.BONE),
                new ItemStack(Items.BONE), new ItemStack(Items.BONE), new ItemStack(Items.BONE));
        var skull = loot(skeleton, "possessed_skeleton", Items.SKULL);
        assertFalse(skull.isEmpty());
        assertEquals(0, skull.getMetadata());
        return skull;
    }

    void collectWitherSkulls(int needed) throws Exception {
        String hunt = "summon_wild_greater_spirit";
        collectSkulls(List.of(hunt));
        var activators = new ArrayList<ItemStack>();
        for (int i = 0; i < needed; i++) activators.add(skeletonSkull());
        buildCircle(hunt);
        for (ItemStack skull : activators) {
            ItemStack[] ingots = new ItemStack[9];
            for (int i = 0; i < ingots.length; i++) ingots[i] = silver();
            offer(new ItemStack(FfdContent.item("copper_block")), craft("silver_block", ingots),
                    vanillaBlock("gold_block", Items.GOLD_INGOT), new ItemStack(Items.DIAMOND),
                    new ItemStack(Blocks.NETHERRACK), new ItemStack(Blocks.SOUL_SAND));
            start("summon_wild_hunt", skull);
            sacrifice(new EntityVillager(world));
            var results = finish();
            var leaders = results.stream().filter(EntityWildHuntWitherSkeleton.class::isInstance)
                    .map(EntityWildHuntWitherSkeleton.class::cast).toList();
            assertEquals(3, leaders.size());
            assertFalse(results.stream().anyMatch(EntityItem.class::isInstance));
            for (var leader : leaders) {
                var head = loot(leader, "wild_hunt_wither_skeleton", Items.SKULL);
                if (head.isEmpty()) continue;
                assertEquals(1, head.getMetadata());
                assertEquals(1, head.getCount());
                witherSkulls.add(head);
            }
            if (witherSkulls.size() >= needed) return;
        }
        fail("Insufficient Wild Hunt skulls: " + witherSkulls.size());
    }

    ItemStack obtainNetherStar() throws Exception {
        var top = CENTER.west(16).up(2);
        world.setBlockState(top.down(2), Blocks.SOUL_SAND.getDefaultState(), 3);
        for (int x = -1; x <= 1; x++) {
            var pos = top.add(x, 0, 0);
            world.setBlockState(pos.down(), Blocks.SOUL_SAND.getDefaultState(), 3);
            placeSkull(pos, witherSkulls.removeFirst());
        }
        int before = world.spawned.size();
        Blocks.SKULL.checkWitherSpawn(world, top, (TileEntitySkull) world.getTileEntity(top));
        assertEquals(before + 1, world.spawned.size());
        var wither = assertInstanceOf(EntityWither.class, world.spawned.getLast());
        assertTrue(world.isAirBlock(top));
        return singleDrop(wither, Items.NETHER_STAR);
    }

    void obtainBlackChalk(ItemStack star) throws Exception {
        buildCircle("craft_afrit");
        var powders = new ItemStack[8];
        for (int i = 0; i < 4; i++) {
            powders[i] = craft("netherite_scrap_dust", new ItemStack(FfdContent.item("netherite_scrap")));
            powders[i + 4] = crush(new ItemStack(Items.GOLD_INGOT));
        }
        var netherite = craft("netherite_dust", powders);
        var blackstone = crush(burn(new ItemStack(Blocks.STONE, 1, 3)));
        assertSame(ModItems.CRUSHED_BLACKSTONE, blackstone.getItem());
        var dust = ritualProduct("craft_witherite_dust", bindingBook("afrit"), ModItems.WITHERITE_DUST, 3,
                netherite, witherSkulls.removeFirst(), blackstone, star);
        var chalk = burn(craft("chalk_black_impure", makeImpureWhiteChalk(), dust.splitStack(1),
                dust.splitStack(1), dust.splitStack(1)));
        assertSame(ModItems.CHALK_BLACK, chalk.getItem());
        chalks.put('K', chalk);
    }

    void obtainBlueChalk() throws Exception {
        var essence = obtainMaridEssence();
        var chalk = burn(craft("chalk_blue_impure", makeImpureWhiteChalk(), essence,
                crush(new ItemStack(Items.DYE, 1, 4)), new ItemStack(FfdContent.item("tube_coral"))));
        assertSame(ModItems.CHALK_BLUE, chalk.getItem());
        chalks.put('U', chalk);
    }

    ItemStack obtainMaridEssence() throws Exception {
        buildCircle("summon_unbound_marid");
        var shard = new ItemStack(Items.PRISMARINE_SHARD);
        var crystal = new ItemStack(Items.PRISMARINE_CRYSTALS);
        var lantern = craft("minecraft:sea_lantern", shard, crystal, shard, crystal, crystal, crystal, shard, crystal, shard);
        var eye = craft("minecraft:ender_eye", new ItemStack(Items.ENDER_PEARL),
                crush(new ItemStack(Items.BLAZE_ROD)).splitStack(1));
        offer(lantern, crystal, shard, new ItemStack(Items.GHAST_TEAR));
        var book = bindingBook("marid");
        checkMissingSymbol(book, '4');
        start("summon_unbound_marid", book);
        useRitualItem(new ItemStack(Items.ENDER_PEARL));
        assertTrue(center().isWaitingForItemUse());
        useRitualItem(eye);
        assertFalse(center().isWaitingForItemUse());
        var results = finish();
        var bosses = results.stream().filter(EntityMaridWild.class::isInstance).map(EntityMaridWild.class::cast).toList();
        assertEquals(1, bosses.size());
        var boss = bosses.getFirst();
        assertEquals(300F, boss.getMaxHealth());
        assertEquals(14D, boss.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getBaseValue());
        long guardians = results.stream().filter(EntityGuardian.class::isInstance).count();
        assertTrue(guardians >= 3 && guardians <= 8);
        assertEquals(guardians + 1, results.size());
        var essence = loot(boss, "marid_wild", ModItems.MARID_ESSENCE);
        assertFalse(essence.isEmpty());
        return essence;
    }

    ItemStack reachDjinni(List<String> circles) throws Exception {
        summonFirstCrusher();
        chalks.put('Y', burn(craft("chalk_yellow_impure", makeImpureWhiteChalk(), new ItemStack(Items.GLOWSTONE_DUST),
                crush(new ItemStack(Items.GOLD_INGOT)), crush(new ItemStack(Items.GOLD_INGOT)))));
        buildCircle("possess_foliot");
        collectSkulls(circles);
        var mite = possess("endermite", EntityPossessedEndermite.class, new ItemStack(Blocks.DIRT),
                new ItemStack(Blocks.STONE), new ItemStack(Blocks.DIRT), new ItemStack(Blocks.STONE));
        var endStone = loot(mite, "possessed_endermite", Item.getItemFromBlock(Blocks.END_STONE));
        chalks.put('X', burn(craft("chalk_purple_impure", makeImpureWhiteChalk(), crush(endStone.splitStack(1)),
                crush(new ItemStack(Blocks.OBSIDIAN)), crush(new ItemStack(Blocks.OBSIDIAN)))));
        var bottles = new ArrayList<ItemStack>();
        for (int i = 0; i < 32 && bottles.size() < 2; i++) {
            var witch = possess("witch", EntityPossessedWitch.class, new ItemStack(Items.GLASS_BOTTLE),
                    new ItemStack(Items.REDSTONE), new ItemStack(Blocks.BROWN_MUSHROOM), new ItemStack(Blocks.RED_MUSHROOM));
            var bottle = loot(witch, "possessed_witch", Items.EXPERIENCE_BOTTLE);
            if (!bottle.isEmpty()) bottles.add(bottle);
        }
        assertEquals(2, bottles.size());
        buildCircle("craft_foliot");
        var enchanted = ItemEnchantedBook.getEnchantedItemStack(new EnchantmentData(Enchantments.EFFICIENCY, 1));
        var fragment = ritualProduct("craft_research_fragment_dust", bindingBook("foliot"), ModItems.RESEARCH_FRAGMENT_DUST,
                new ItemStack(Items.REDSTONE), bottles.getFirst(), enchanted, bottles.getLast());
        chalks.put('L', burn(craft("chalk_lime_impure", makeImpureWhiteChalk(), fragment,
                crush(new ItemStack(Items.EMERALD)), new ItemStack(Items.SLIME_BALL))));
        chalks.put('S', burn(craft("chalk_light_gray_impure", makeImpureWhiteChalk(), crush(silver()),
                crush(new ItemStack(Items.IRON_INGOT)), new ItemStack(Items.QUARTZ))));
        summonDjinni();
        buildCircle("craft_djinni");
        var gray = craft("minecraft:gray_dye", new ItemStack(Items.DYE), crush(new ItemStack(Items.BONE)).splitStack(1));
        var paste = ritualProduct("craft_gray_paste", bindingBook("djinni"), ModItems.GRAY_PASTE,
                new ItemStack(Items.GUNPOWDER), new ItemStack(Items.CLAY_BALL), new ItemStack(Items.FEATHER), gray.splitStack(1));
        var chalk = burn(craft("chalk_gray_impure", makeImpureWhiteChalk(), paste));
        assertSame(ModItems.CHALK_GRAY, chalk.getItem());
        chalks.put('G', chalk);
        var head = craft("spirit_attuned_pickaxe_head", gem(), gem(), gem());
        var book = bindingBook("djinni");
        String name = ItemNBTUtil.getBoundSpiritName(book);
        assertFalse(name.isEmpty());
        var pickaxe = ritualProduct("craft_infused_pickaxe", book, ModItems.INFUSED_PICKAXE,
                new ItemStack(Items.STICK), new ItemStack(Items.STICK), head, silver(), silver());
        assertEquals(name, ItemNBTUtil.getBoundSpiritName(pickaxe));
        return pickaxe;
    }

    ItemStack gem() {
        return burn(new ItemStack(Items.DIAMOND));
    }

    void obtainOrangeChalk() throws Exception {
        buildCircle("possess_djinni");
        var bee = possess("bee", EntityPossessedBee.class, new ItemStack(FfdContent.item("honeycomb")),
                new ItemStack(FfdContent.item("honey_block")), new ItemStack(FfdContent.item("honey_bottle")),
                new ItemStack(FfdContent.item("honeycomb_block")));
        var honey = singleDrop(bee, ModItems.CURSED_HONEY);
        chalks.put('O', burn(craft("chalk_orange_impure", makeImpureWhiteChalk(), honey,
                new ItemStack(FfdContent.item("glow_berries")), crush(new ItemStack(Items.BLAZE_ROD)).splitStack(1))));
    }

    void obtainRedChalk(IesniumHarvestFixture ore, ItemStack pickaxe) throws Exception {
        var essence = obtainAfritEssence(ore, pickaxe);
        chalks.put('R', burn(craft("chalk_red_impure", makeImpureWhiteChalk(), essence,
                new ItemStack(FfdContent.item("torchflower")), new ItemStack(Items.REDSTONE))));
    }

    ItemStack obtainAfritEssence(IesniumHarvestFixture ore, ItemStack pickaxe) throws Exception {
        buildCircle("summon_unbound_afrit");
        for (int attempt = 0; attempt < 32; attempt++) {
            var ingot = smelt(ore.mine(pickaxe));
            assertSame(ModItems.IESNIUM_INGOT, ingot.getItem());
            offer(new ItemStack(Blocks.NETHERRACK), ingot, new ItemStack(Items.FLINT_AND_STEEL), new ItemStack(Items.GUNPOWDER));
            start("summon_unbound_afrit", bindingBook("afrit"));
            sacrifice(new EntityCow(world));
            var results = finish();
            var afrits = results.stream().filter(EntityAfritWild.class::isInstance).map(EntityAfritWild.class::cast).toList();
            assertEquals(1, afrits.size());
            var afrit = afrits.getFirst();
            assertEquals(100F, afrit.getMaxHealth());
            assertEquals(8D, afrit.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getBaseValue());
            long blazes = results.stream().filter(EntityBlaze.class::isInstance).count();
            assertTrue(blazes >= 3 && blazes <= 8);
            assertEquals(blazes + 1, results.size());
            var essence = loot(afrit, "afrit_wild", ModItems.AFRIT_ESSENCE);
            if (!essence.isEmpty()) return essence;
        }
        return fail("No Afrit essence after 32 summons");
    }

    void summonFirstCrusher() throws Exception {
        player.setPosition(1, CENTER.getY(), 1);
        world.playerEntities.add(player);
        startSpiritFireFromHarvest();
        ItemStack boundBook = bindingBook("foliot");
        chalks.put('W', burn(makeImpureWhiteChalk()));
        assertSame(ModItems.CHALK_WHITE, chalks.get('W').getItem());
        buildCircle("summon_foliot");
        offer(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT),
                new ItemStack(FfdContent.item("copper_ingot")), silver());
        checkMissingSymbol(boundBook, '1');
        start("summon_foliot_crusher", boundBook);
        foliot = checkCrusher(finish(), SpiritTier.FOLIOT, ModItems.BOOK_OF_CALLING_FOLIOT_CRUSHER);
    }

    void summonDjinni() throws Exception {
        buildCircle("summon_djinni");
        offer(crush(new ItemStack(Items.IRON_INGOT)), crush(new ItemStack(Items.GOLD_INGOT)),
                crush(new ItemStack(FfdContent.item("copper_ingot"))), crush(silver()));
        var boundBook = bindingBook("djinni");
        checkMissingSymbol(boundBook, 'S');
        start("summon_djinni_crusher", boundBook);
        checkCrusher(finish(), SpiritTier.DJINNI, ModItems.BOOK_OF_CALLING_DJINNI_CRUSHER);
    }

    ItemStack harvestSeed() {
        List<ItemStack> seeds = new ArrayList<>();
        for (int i = 0; i < 2048 && seeds.isEmpty(); i++) {
            PlayerEventHandler.onHarvestDrops(new BlockEvent.HarvestDropsEvent(world, FIRE,
                    Blocks.TALLGRASS.getStateFromMeta(1), 0, 1F, seeds, player, false));
        }
        assertEquals(1, seeds.size());
        return seeds.getFirst();
    }

    void startSpiritFireFromHarvest() {
        world.rand.setSeed(415);
        BlockPos farm = FIRE.east(4);
        world.states.put(farm.down(), Blocks.FARMLAND.getDefaultState());
        useOnGround(harvestSeed(), farm);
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
    }

    ItemStack bindingBook(String tier) throws Exception {
        ItemStack dictionary = craft("dictionary_of_spirits", harvestSeed(), new ItemStack(Items.BOOK));
        ItemStack emptyBook = craft("book_of_binding_empty", burn(new ItemStack(Items.FEATHER)),
                burn(new ItemStack(Items.DYE, 1, 0)), burn(new ItemStack(Items.BOOK)));
        ItemStack dyes = ItemStack.EMPTY;
        while (dyes.getCount() < 4) {
            var batch = switch (tier) {
                case "foliot" -> new ItemStack(Items.DYE, 4, 4);
                case "djinni" -> purpleDye();
                case "afrit" -> craft("minecraft:yellow_dye_from_dandelion", new ItemStack(Blocks.YELLOW_FLOWER));
                case "marid" -> smelt(new ItemStack(Blocks.CACTUS));
                default -> throw new IllegalArgumentException(tier);
            };
            assertFalse(batch.isEmpty());
            if (dyes.isEmpty()) {
                dyes = batch;
            } else {
                assertTrue(ItemStack.areItemsEqual(dyes, batch));
                dyes.grow(batch.getCount());
            }
        }
        var book = craft("book_of_binding_" + tier + "_from_empty", ItemStack.EMPTY, dyes.splitStack(1), ItemStack.EMPTY,
                dyes.splitStack(1), emptyBook, dyes.splitStack(1), ItemStack.EMPTY, dyes.splitStack(1));
        var bound = craft("book_of_binding_bound_" + tier + "_from_unbound", book, dictionary);
        bound.getItem().onCreated(bound, world, player);
        return bound;
    }

    ItemStack purpleDye() throws Exception {
        var red = craft("minecraft:red_dye_from_poppy", new ItemStack(Blocks.RED_FLOWER));
        return craft("minecraft:purple_dye", new ItemStack(Items.DYE, 1, 4), red);
    }

    ItemStack makeImpureWhiteChalk() throws Exception {
        ItemStack ashes = burn(new ItemStack(Blocks.LOG, 3));
        ItemStack stone = burn(new ItemStack(Blocks.STONE, 3, 5));
        List<ItemStack> chalkInputs = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            chalkInputs.add(smelt(smelt(stone.splitStack(1))));
            chalkInputs.add(ashes.splitStack(1));
            chalkInputs.add(ItemStack.EMPTY);
        }
        return craft("chalk_white_impure", chalkInputs.toArray(ItemStack[]::new));
    }

    ItemStack obtainTallow() throws Exception {
        ItemStack iron = new ItemStack(Items.IRON_INGOT), stick = new ItemStack(Items.STICK);
        player.setHeldItem(EnumHand.MAIN_HAND, craft("butcher_knife", ItemStack.EMPTY, iron, stick,
                iron, stick, ItemStack.EMPTY, stick));
        List<EntityItem> loot = new ArrayList<>();
        PlayerEventHandler.onLivingDrops(new LivingDropsEvent(new EntityCow(world), DamageSource.causePlayerDamage(player), loot, 0, true));
        return loot.stream().map(EntityItem::getItem).filter(s -> s.getItem() == ModItems.TALLOW).findFirst().orElseThrow();
    }

    void repairChalk(char symbol) throws Exception {
        var chalk = chalks.get(symbol);
        assertTrue(chalk.isItemDamaged());
        var essence = new ItemStack[3];
        for (int i = 0; i < essence.length; i++) {
            var seeds = new ItemStack[9];
            for (int j = 0; j < seeds.length; j++) seeds[j] = harvestSeed();
            essence[i] = burn(craft("demons_dream_essence_from_datura_seeds", seeds));
        }
        var repaired = ritualProduct("repair_chalks", chalk, chalk.getItem(), essence[0], essence[1], essence[2], gem());
        assertEquals(0, repaired.getItemDamage());
        chalks.put(symbol, repaired);
    }

    void buildCircle(String id) throws Exception {
        if (id.equals(circle)) {
            assertTrue(PentacleDetector.matches(world, CENTER, PentacleDetector.getDefinitionById(id)), id);
            return;
        }
        if (circle == null) {
            ItemStack rock = new ItemStack(Blocks.STONE), gold = new ItemStack(Items.GOLD_INGOT);
            place(craft("golden_sacrificial_bowl", gold, ItemStack.EMPTY, gold, ItemStack.EMPTY, gold,
                    ItemStack.EMPTY, rock, rock, rock), CENTER);
        } else {
            for (var old : PentacleDetector.getRequiredSymbols(PentacleDetector.getDefinitionById(circle), CENTER)) {
                world.states.remove(old.getPos());
                world.tiles.remove(old.getPos());
            }
        }
        circle = id;
        var definition = PentacleDetector.getDefinitionById(id);
        var white = chalks.get('W');
        if (white.isEmpty() || white.getMaxDamage() - white.getItemDamage() < symbolCount(List.of(id), 'W')) {
            chalks.put('W', burn(makeImpureWhiteChalk()));
        }
        ItemStack tallow = ItemStack.EMPTY;
        for (var symbol : PentacleDetector.getRequiredSymbols(definition, CENTER)) {
            BlockPos pos = symbol.getPos();
            world.states.put(pos.down(), Blocks.STONE.getDefaultState());
            switch (symbol.getSymbol()) {
                case '1' -> {
                    if (tallow.isEmpty()) tallow = obtainTallow();
                    place(craft("large_candle", new ItemStack(Items.STRING), ItemStack.EMPTY,
                            ItemStack.EMPTY, tallow.splitStack(1)), pos);
                }
                case '2' -> placeSkull(pos, skulls.removeFirst());
                case '4' -> placeSkull(pos, witherSkulls.removeFirst());
                case '3' -> {
                    var crystal = craft("spirit_attuned_crystal", gem(), gem(), ItemStack.EMPTY, gem(), gem());
                    assertEquals(1, crystal.getCount());
                    assertSame(Item.getItemFromBlock(ModBlocks.SPIRIT_ATTUNED_CRYSTAL), crystal.getItem());
                    place(crystal, pos);
                }
                default -> useOnGround(chalks.get(symbol.getSymbol()), pos);
            }
        }
        assertTrue(tallow.isEmpty());
        assertTrue(PentacleDetector.matches(world, CENTER, definition), id);
    }

    void placeSkull(BlockPos pos, ItemStack skull) {
        assertSame(Items.SKULL, skull.getItem());
        world.setBlockState(pos, Blocks.SKULL.getDefaultState(), 3);
        var tile = new TileEntitySkull();
        tile.setWorld(world);
        tile.setPos(pos);
        tile.setType(skull.getMetadata());
        world.tiles.put(pos, tile);
    }

    TileEntitySacrificialBowl center() {
        return (TileEntitySacrificialBowl) world.getTileEntity(CENTER);
    }

    private static final int[] BOWL_OFFSETS = {-6, -7, 6, 7, -2, -3, 2, 3};

    void offer(ItemStack... costs) throws Exception {
        ItemStack rock = new ItemStack(Blocks.STONE);
        assertTrue(costs.length <= BOWL_OFFSETS.length * 2);
        for (int i = 0; i < costs.length; i++) {
            BlockPos pos = CENTER.add(i % 2 == 0 ? 8 : -8, 0, BOWL_OFFSETS[i / 2]);
            if (world.getTileEntity(pos) == null) {
                assertTrue(world.isAirBlock(pos));
                place(craft("sacrificial_bowl", rock, ItemStack.EMPTY, rock, ItemStack.EMPTY, rock), pos);
            }
            assertEquals(1, costs[i].getCount());
            assertTrue(((TileEntitySacrificialBowl) world.getTileEntity(pos)).insertOffering(costs[i]));
        }
    }

    void activate(ItemStack book) {
        player.setHeldItem(EnumHand.MAIN_HAND, book);
        IBlockState state = world.getBlockState(CENTER);
        state.getBlock().onBlockActivated(world, CENTER, state, player, EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F);
    }

    void checkMissingSymbol(ItemStack book, char symbol) {
        var pos = PentacleDetector.getRequiredSymbols(PentacleDetector.getDefinitionById(circle), CENTER).stream()
                .filter(s -> s.getSymbol() == symbol).findFirst().orElseThrow().getPos();
        var original = world.states.remove(pos);
        var before = book.copy();
        activate(book);
        assertFalse(center().isRitualActive());
        assertTrue(ItemStack.areItemStacksEqual(before, player.getHeldItemMainhand()));
        world.states.put(pos, original);
    }

    void start(String id, ItemStack book) {
        activate(book);
        assertEquals(id, center().getActiveRitualId());
        assertTrue(player.getHeldItemMainhand().isEmpty());
    }

    List<Entity> finish() {
        int before = world.spawned.size();
        var bowl = center();
        int duration = bowl.getRitualDuration();
        for (int i = 0; i < duration; i++) {
            world.setTotalWorldTime(world.getTotalWorldTime() + 1);
            bowl.update();
        }
        assertFalse(bowl.isRitualActive());
        for (var tile : world.tiles.values()) {
            if (tile instanceof TileEntitySacrificialBowl b) assertTrue(b.isEmpty());
        }
        return world.spawned.subList(before, world.spawned.size());
    }

    private EntityFoliotJob checkCrusher(List<Entity> results, SpiritTier tier, Item callingBook) {
        return checkWorker(results, tier, SpiritJobType.CRUSHER, callingBook);
    }

    EntityFoliotJob checkWorker(List<Entity> results, SpiritTier tier, SpiritJobType job, Item callingBook) {
        var spirits = results.stream().filter(EntityFoliotJob.class::isInstance).map(EntityFoliotJob.class::cast).toList();
        assertEquals(1, spirits.size());
        var spirit = spirits.getFirst();
        assertEquals(job, spirit.getJobType());
        assertEquals(tier, spirit.getTier());
        assertEquals(2, results.size());
        var book = results.stream().filter(EntityItem.class::isInstance).map(EntityItem.class::cast)
                .findFirst().orElseThrow().getItem();
        assertSame(callingBook, book.getItem());
        assertEquals(spirit.getUniqueID(), ItemNBTUtil.getSpiritEntityUUID(book));
        return spirit;
    }

    ItemStack silver() {
        return smelt(new ItemStack(ModBlocks.SILVER_ORE));
    }

    ItemStack crush(ItemStack input) throws Exception {
        return crush(foliot, input);
    }

    ItemStack crush(EntityFoliotJob crusher, ItemStack input) throws Exception {
        assertEquals(1, input.getCount());
        int before = world.drops.size();
        var update = EntityFoliotJob.class.getDeclaredMethod("updateJob");
        update.setAccessible(true);
        crusher.setHeldItem(EnumHand.MAIN_HAND, input);
        for (int i = 0; i < 200 && !crusher.getHeldItemMainhand().isEmpty(); i++) {
            world.setTotalWorldTime(world.getTotalWorldTime() + 1);
            crusher.ticksExisted++;
            update.invoke(crusher);
        }
        assertTrue(crusher.getHeldItemMainhand().isEmpty());
        assertEquals(before + 1, world.drops.size());
        var drop = world.drops.getLast();
        drop.setDead();
        return drop.getItem();
    }

    void sacrifice(EntityLiving victim) {
        trySacrifice(victim);
        assertFalse(center().isWaitingForSacrifice());
    }

    void trySacrifice(EntityLiving victim) {
        assertTrue(center().isWaitingForSacrifice());
        victim.setPosition(1, CENTER.getY(), 1);
        victim.setHealth(0);
        RitualSacrificeHandler.onLivingDeath(new LivingDeathEvent(victim, DamageSource.causePlayerDamage(player)));
        RitualSacrificeHandler.onWorldTick(new TickEvent.WorldTickEvent(Side.SERVER, TickEvent.Phase.END, world));
    }

    ItemStack singleDrop(EntityLiving entity, Item expected) throws Exception {
        int before = world.drops.size();
        var drop = entity.getClass().getDeclaredMethod("dropFewItems", boolean.class, int.class);
        drop.setAccessible(true);
        drop.invoke(entity, true, 0);
        assertEquals(before + 1, world.drops.size());
        var result = world.drops.getLast().getItem();
        assertSame(expected, result.getItem());
        assertEquals(1, result.getCount());
        return result;
    }

    void useRitualItem(ItemStack stack) {
        assertTrue(center().isWaitingForItemUse());
        player.setHeldItem(EnumHand.MAIN_HAND, stack);
        PlayerEventHandler.onRightClickItem(new PlayerInteractEvent.RightClickItem(player, EnumHand.MAIN_HAND));
    }

    <T extends EntityLiving> T possess(String mob, Class<T> type, ItemStack... costs) throws Exception {
        offer(costs);
        start("possess_" + mob, bindingBook(mob.equals("bee") ? "djinni" : "foliot"));
        if (mob.equals("endermite")) {
            useRitualItem(new ItemStack(Items.EGG));
            assertFalse(center().isWaitingForItemUse());
        } else {
            sacrifice(new EntityChicken(world));
        }
        var results = finish();
        assertEquals(1, results.size(), mob);
        return assertInstanceOf(type, results.getFirst());
    }

    ItemStack loot(EntityLiving entity, String id, Item item) throws Exception {
        var table = RitualEntityFixtures.lootTable(entity, id);
        var drops = table.generateLootForPools(lootRandom, RitualEntityFixtures.lootContext(entity, player));
        return drops.stream().filter(stack -> stack.getItem() == item).findFirst().orElse(ItemStack.EMPTY);
    }

    ItemStack ritualProduct(String id, ItemStack book, Item expected, ItemStack... costs) throws Exception {
        return ritualProduct(id, book, expected, 1, costs);
    }

    ItemStack ritualProduct(String id, ItemStack book, Item expected, int count, ItemStack... costs) throws Exception {
        offer(costs);
        start(id, book);
        var results = finish();
        assertEquals(1, results.size(), id);
        var output = assertInstanceOf(EntityItem.class, results.getFirst()).getItem();
        assertSame(expected, output.getItem());
        assertEquals(count, output.getCount());
        return output;
    }

    ItemStack craft(String id, ItemStack... slots) throws Exception {
        var matrix = new InventoryCrafting(new Container() {
            public boolean canInteractWith(EntityPlayer player) { return true; }
        }, 3, 3);
        for (int i = 0; i < slots.length; i++) matrix.setInventorySlotContents(i, slots[i].copy());
        var key = new net.minecraft.util.ResourceLocation(id.contains(":") ? id : "occultism:" + id);
        var recipe = loadRecipe(key);
        assertTrue(recipe.matches(matrix, world), id);
        return recipe.getCraftingResult(matrix);
    }

    net.minecraft.item.crafting.IRecipe loadRecipe(net.minecraft.util.ResourceLocation key) throws Exception {
        var path = "/assets/" + key.getNamespace() + "/recipes/" + key.getPath() + ".json";
        String source;
        try (var input = getClass().getResourceAsStream(path)) {
            assertNotNull(input, path);
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        var json = new JsonParser().parse(source);
        return CraftingHelper.getRecipe(json.getAsJsonObject(), new JsonContext(key.getNamespace()));
    }

    ItemStack smelt(ItemStack stack) {
        var output = FurnaceRecipes.instance().getSmeltingResult(stack).copy();
        assertFalse(output.isEmpty(), "No smelting result for " + stack);
        return output;
    }

    ItemStack burn(ItemStack stack) {
        EntityItem input = new EntityItem(world, FIRE.getX(), FIRE.getY(), FIRE.getZ(), stack);
        IBlockState fire = world.getBlockState(FIRE);
        fire.getBlock().onEntityCollision(world, FIRE, fire, input);
        assertNotSame(stack.getItem(), input.getItem().getItem());
        return input.getItem();
    }

    void useOnGround(ItemStack held, BlockPos pos) {
        player.setHeldItem(EnumHand.MAIN_HAND, held);
        assertEquals(EnumActionResult.SUCCESS, held.getItem().onItemUse(player, world, pos.down(),
                EnumHand.MAIN_HAND, EnumFacing.UP, .5F, 1F, .5F));
    }

    void place(ItemStack result, BlockPos pos) {
        Block block = Block.getBlockFromItem(result.getItem());
        assertNotSame(Blocks.AIR, block);
        var state = block.getDefaultState();
        world.setBlockState(pos, state, 3);
        if (block.hasTileEntity(state) && !world.tiles.containsKey(pos)) {
            TileEntity tile = block.createTileEntity(world, state);
            tile.setWorld(world);
            tile.setPos(pos);
            world.tiles.put(pos, tile);
            world.loadedTileEntityList.add(tile);
        }
    }

    static class BootstrapWorld extends RitualTestWorld {
        BootstrapWorld() { super(false); }
        @Override public boolean isBlockPowered(BlockPos pos) { return false; }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            states.put(pos, state);
            if (state.getBlock() instanceof com.occultism.occultism.block.BlockStorageController
                    || state.getBlock() instanceof com.occultism.occultism.block.BlockStableWormhole) {
                var tile = state.getBlock().createTileEntity(this, state);
                tile.setWorld(this);
                tile.setPos(pos);
                tiles.put(pos, tile);
                loadedTileEntityList.add(tile);
            } else if (state.getBlock() == Blocks.AIR) {
                var old = tiles.remove(pos);
                if (old != null) {
                    old.invalidate();
                    loadedTileEntityList.remove(old);
                }
            }
            return true;
        }
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box,
                Predicate<? super T> predicate) {
            return spawned.stream().filter(type::isInstance).<T>map(type::cast)
                    .filter(e -> box.intersects(e.getEntityBoundingBox()) && (predicate == null || predicate.apply(e))).toList();
        }
    }
}
