package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.occultism.occultism.entity.EntityFoliotJob;
import com.occultism.occultism.entity.EntityMercyGoat;
import com.occultism.occultism.entity.EntityPossessedZombifiedPiglin;
import com.occultism.occultism.mineshaft.DimensionalMineshaftRecipe;
import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

abstract class AncientProgressionFixture extends MiningProgressionFixture {
    private static final int LAMPS = 8;
    static final String CONTACT = "contact_eldritch_spirit";
    EntityFoliotJob crusher;
    private ItemStack dust = ItemStack.EMPTY;

    record AncientStage(ItemStack miner, ItemStack extractor) {}

    AncientStage reachAncient() throws Exception {
        RitualEntityFixtures.register("possessed_zombie_piglin", EntityPossessedZombifiedPiglin.class);
        RitualEntityFixtures.register("mercy_goat", EntityMercyGoat.class);
        var stage = reachMarid(ore);
        pickaxe = stage.pickaxe();
        crusher = stage.crusher();
        obtainCyanChalk(stage);
        var circles = List.of("craft_djinni", "possess_unbound_afrit", "summon_unbound_afrit", "craft_afrit",
                "summon_unbound_marid", "possess_marid", "craft_marid");
        buildCircle("possess_foliot");
        collectSkulls(circles);
        collectWitherSkulls(3 * LAMPS + symbolCount(circles, '4'));
        var stars = new ItemStack[LAMPS];
        for (int i = 0; i < LAMPS; i++) stars[i] = obtainNetherStar();

        buildCircle("craft_foliot");
        makeGreenChalk();
        var lamps = new ItemStack[LAMPS];
        for (int i = 0; i < LAMPS; i++) lamps[i] = foliotMiner();
        buildCircle("craft_djinni");
        for (char symbol : new char[] {'W', 'L', 'X', 'O'}) repairChalk(symbol);
        installMineshaft();
        var extractor = craftExtractor();
        for (int i = 0; i < LAMPS; i++) lamps[i] = djinniMiner(lamps[i]);

        makePinkChalk();
        var essences = new ItemStack[LAMPS];
        for (int i = 0; i < LAMPS; i++) essences[i] = obtainAfritEssence(ore, pickaxe);
        buildCircle("craft_afrit");
        for (int i = 0; i < LAMPS; i++) lamps[i] = afritMiner(lamps[i], essences[i]);
        for (int i = 0; i < LAMPS; i++) essences[i] = obtainMaridEssence();
        makeBrownChalk();
        buildCircle("craft_marid");
        makeMagentaChalk();
        color('A', "light_blue", ModItems.CHALK_LIGHT_BLUE, crush(new ItemStack(Blocks.ICE)),
                crush(new ItemStack(Blocks.PACKED_ICE)), crush(new ItemStack(Blocks.PACKED_ICE)));
        for (int i = 0; i < LAMPS; i++) lamps[i] = maridMiner(lamps[i], stars[i], essences[i]);
        var core = mineCore(lamps);
        return new AncientStage(infuseLamps(lamps, core), extractor);
    }

    @Override ItemStack iesnium() throws Exception {
        if (dust.isEmpty()) {
            dust = crush(crusher, ore.mine(pickaxe));
            assertSame(ModItems.IESNIUM_DUST, dust.getItem());
            assertEquals(6, dust.getCount());
        }
        return smelt(dust.splitStack(1));
    }

    private void color(char symbol, String color, Item expected, ItemStack... costs) throws Exception {
        var slots = new ArrayList<ItemStack>();
        slots.add(makeImpureWhiteChalk());
        slots.addAll(List.of(costs));
        var chalk = burn(craft("chalk_" + color + "_impure", slots.toArray(ItemStack[]::new)));
        assertSame(expected, chalk.getItem());
        chalks.put(symbol, chalk);
    }

    private void makeGreenChalk() throws Exception {
        var plants = new ArrayList<ItemStack>();
        for (int type = 0; type < 3; type++) {
            plants.add(new ItemStack(Blocks.LEAVES, 1, type));
            plants.add(new ItemStack(Blocks.SAPLING, 1, type));
            plants.add(new ItemStack(Items.WHEAT_SEEDS));
        }
        var paste = ritualProduct("craft_nature_paste", bindingBook("foliot"), ModItems.NATURE_PASTE,
                plants.toArray(ItemStack[]::new));
        color('E', "green", ModItems.CHALK_GREEN, paste);
    }

    private void makePinkChalk() throws Exception {
        buildCircle("possess_unbound_afrit");
        var meat = new ArrayList<ItemStack>();
        for (int i = 0; i < 3 && meat.size() < 3; i++) {
            offer(new ItemStack(Blocks.NETHERRACK), new ItemStack(Blocks.BROWN_MUSHROOM),
                    new ItemStack(Blocks.RED_MUSHROOM), new ItemStack(Items.QUARTZ));
            start("possess_zombified_piglin", bindingBook("afrit"));
            sacrifice(new EntityPig(world));
            var piglin = assertInstanceOf(EntityPossessedZombifiedPiglin.class, finish().getFirst());
            var drop = loot(piglin, "possessed_zombie_piglin", ModItems.DEMONIC_MEAT);
            assertFalse(drop.isEmpty());
            while (!drop.isEmpty() && meat.size() < 3) meat.add(drop.splitStack(1));
        }
        color('P', "pink", ModItems.CHALK_PINK, meat.toArray(ItemStack[]::new));
    }

    private void makeBrownChalk() throws Exception {
        buildCircle("possess_marid");
        var costs = new ArrayList<ItemStack>();
        for (int i = 0; i < 2; i++) costs.add(new ItemStack(Items.QUARTZ));
        for (int i = 0; i < 4; i++) costs.add(new ItemStack(Items.RABBIT_FOOT));
        for (int i = 0; i < 4; i++) costs.add(new ItemStack(Items.RABBIT_HIDE));
        for (int i = 0; i < 2; i++) costs.add(new ItemStack(Blocks.WOOL));
        offer(costs.toArray(ItemStack[]::new));
        start("possess_goat", bindingBook("marid"));
        sacrifice(new EntityHorse(world));
        var goat = assertInstanceOf(EntityMercyGoat.class, finish().getFirst());
        int before = world.drops.size();
        goat.setHealth(0);
        goat.onDeath(DamageSource.causePlayerDamage(player));
        assertEquals(before + 1, world.drops.size());
        var essence = world.drops.getLast().getItem();
        assertSame(ModItems.CRUELTY_ESSENCE, essence.getItem());
        color('B', "brown", ModItems.CHALK_BROWN, essence, new ItemStack(Items.DYE, 1, 3),
                new ItemStack(Blocks.BROWN_MUSHROOM));
    }

    private ItemStack amethystDust() throws Exception {
        return crush(new ItemStack(FfdContent.item("amethyst_shard")));
    }

    private void makeMagentaChalk() throws Exception {
        color('M', "magenta", ModItems.CHALK_MAGENTA, dragonystDust(), amethystDust(), new ItemStack(Items.CHORUS_FRUIT));
    }

    ItemStack dragonystDust() throws Exception {
        var glass = new ItemStack(Blocks.GLASS);
        var blaze = crush(new ItemStack(Items.BLAZE_ROD));
        var crystals = new ItemStack[4];
        for (int i = 0; i < crystals.length; i++) {
            var eye = craft("minecraft:ender_eye", new ItemStack(Items.ENDER_PEARL), blaze.splitStack(1));
            crystals[i] = craft("minecraft:end_crystal", glass, glass, glass, glass, eye, glass, glass,
                    new ItemStack(Items.GHAST_TEAR), glass);
        }
        return ritualProduct("craft_dragonyst_dust", bindingBook("marid"), ModItems.DRAGONYST_DUST,
                amethystDust(), amethystDust(), crush(new ItemStack(Blocks.END_STONE)),
                crystals[0], crystals[1], crystals[2], crystals[3], new ItemStack(Items.DRAGON_BREATH),
                new ItemStack(Items.DRAGON_BREATH), new ItemStack(Items.DRAGON_BREATH));
    }

    void selectOutput(ItemStack lamp, Item expected) {
        var recipe = DimensionalMineshaftRecipe.find(lamp);
        assertNotNull(recipe);
        for (int seed = 0; seed < 4096; seed++) {
            if (recipe.rollOutput(new Random(seed)).getItem() == expected) {
                world.rand.setSeed(seed);
                return;
            }
        }
        fail("No roll found for " + expected.getRegistryName());
    }

    private ItemStack mineCore(ItemStack[] lamps) {
        selectOutput(lamps[0], ModItems.MINING_DIM_CORE);
        ItemStack core = ItemStack.EMPTY;
        for (int i = 0; i < lamps.length; i++) {
            shaft.setInventorySlotContents(0, lamps[i]);
            tickShaft(101);
            var output = shaft.takeFirstOutput();
            assertEquals(1, output.getCount());
            if (output.getItem() == ModItems.MINING_DIM_CORE) core = output;
            lamps[i] = shaft.takeMiner();
            assertEquals(1, lamps[i].getItemDamage());
        }
        assertFalse(core.isEmpty());
        return core;
    }

    private ItemStack infuseLamps(ItemStack[] lamps, ItemStack core) throws Exception {
        buildCircle(CONTACT);
        assertEquals(36, chalks.get('C').getItemDamage());
        assertEquals(36, chalks.get('B').getItemDamage());
        assertEquals(24, chalks.get('M').getItemDamage());
        for (char symbol : "AEP".toCharArray()) assertEquals(16, chalks.get(symbol).getItemDamage());
        offer(lamps);
        var bowl = world.tiles.values().stream().filter(TileEntitySacrificialBowl.class::isInstance)
                .map(TileEntitySacrificialBowl.class::cast).filter(b -> !b.isEmpty()).findFirst().orElseThrow();
        var last = bowl.removeStack();
        activate(core);
        assertFalse(center().isRitualActive());
        assertSame(ModItems.MINING_DIM_CORE, player.getHeldItemMainhand().getItem());
        assertTrue(bowl.insertOffering(last));
        for (char symbol : "ABCEMP".toCharArray()) checkMissingSymbol(core, symbol);
        start("misc_miner_ancient_eldritch", core);
        trySacrifice(new EntitySheep(world));
        center().update();
        assertTrue(center().isWaitingForSacrifice());
        assertEquals(0, center().getRitualProgress());
        sacrifice(new EntityCreeper(world));
        var results = finish();
        assertEquals(1, results.size());
        var ancient = assertInstanceOf(EntityItem.class, results.getFirst()).getItem();
        assertSame(ModItems.MINER_ANCIENT_ELDRITCH, ancient.getItem());
        assertEquals(1, ancient.getCount());
        assertEquals(3200, ancient.getMaxDamage());
        assertEquals(0, ancient.getItemDamage());
        return ancient;
    }
}
