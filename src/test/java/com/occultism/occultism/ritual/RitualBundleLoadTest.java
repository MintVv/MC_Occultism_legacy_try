package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.registry.ModOreDictionary;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Loads the shipped ritual bundle through the production loader.
 *
 * <p>The registry tests feed {@link RitualRecipeManager} synthetic JSON, so the real data file was
 * never parsed by the code that reads it at server start. A schema slip, a renamed item or an
 * unparsable ingredient would therefore only ever show up as a failed ritual table on a running
 * server. This parses the actual resource with every mod item available.</p>
 */
public class RitualBundleLoadTest {

    private static final String RITUAL_RESOURCE = "/assets/occultism/rituals/rituals.json";

    @BeforeAll
    public static void bootstrap() throws Exception {
        Bootstrap.register();
        withRegistryUnlocked(() -> {
            try {
                registerFfdFixtures();
                registerModItems();
                registerModBlockItems();
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
        });
    }

    @Test
    void theRequiredFfdFixturesResolveWithoutLocalItemDuplicates() {
        FfdContent.validateRegistrations();
        for (String path : FfdContent.requiredItemPaths()) {
            assertEquals(FfdContent.id(path), FfdContent.item(path).getRegistryName());
            var previous = new ResourceLocation("occultism", path);
            if (FfdContent.MOVED_BLOCKS.contains(path) || FfdContent.MOVED_ITEMS.contains(path)) {
                assertFalse(Item.REGISTRY.containsKey(previous), "Duplicate item: " + previous);
            }
            if (FfdContent.MOVED_BLOCKS.contains(path)) {
                assertTrue(ForgeRegistries.BLOCKS.containsKey(previous), "Missing legacy block: " + previous);
            }
        }
    }

    @Test
    void theShippedBundleLoadsCompletelyThroughTheLoader() throws Exception {
        JsonElement bundle = new JsonParser().parse(
                new InputStreamReader(openBundle(), StandardCharsets.UTF_8));
        RitualRecipeManager.load(openBundle());

        Set<String> expected = new HashSet<>();
        for (JsonElement element : bundle.getAsJsonArray()) {
            expected.add(element.getAsJsonObject().get("id").getAsString());
        }
        assertFalse(expected.isEmpty(), "The shipped ritual file must not be empty");

        Set<String> loaded = new HashSet<>();
        for (RitualDefinition definition : RitualRecipeManager.getDefinitions()) {
            loaded.add(definition.getId());
        }

        Set<String> missing = new HashSet<>(expected);
        missing.removeAll(loaded);
        assertTrue(missing.isEmpty(), "Rituals the loader dropped: " + missing);
        assertEquals(expected.size(), loaded.size(), "Loader produced a different number of rituals");

        // Every definition must be usable: the result stack has to resolve and the pentacle has to
        // exist, otherwise the ritual starts and then fails at completion.
        for (RitualDefinition definition : RitualRecipeManager.getDefinitions()) {
            assertFalse(definition.getResult().createStack().isEmpty(),
                    definition.getId() + " has an unresolvable result");
            assertTrue(PentacleDetector.getDefinitionById(definition.getPentacleId()) != null,
                    definition.getId() + " references unknown pentacle " + definition.getPentacleId());
        }
    }

    @Test
    void randomAnimalRitualsIncludeOnlyRegisteredFfdSpecies() {
        RitualRecipeManager.load();
        int checked = 0;
        for (var ritual : RitualRecipeManager.getDefinitions()) {
            var summon = ritual.getEntityToSummon();
            if (summon == null || !summon.isTagBased()) {
                continue;
            }
            var pool = summon.getEntityIds();
            for (var id : pool) {
                if (FfdContent.MOD_ID.equals(id.getNamespace())) {
                    assertTrue(ForgeRegistries.ENTITIES.containsKey(id), id.toString());
                }
            }
            switch (summon.getEntityTagId().getPath()) {
                case "random_animals_water" -> {
                    assertTrue(pool.contains(FfdContent.id("salmon")));
                    assertTrue(pool.contains(new ResourceLocation("minecraft:squid")));
                    assertFalse(pool.contains(FfdContent.id("dolphin")));
                }
                case "random_animals_small" -> assertTrue(pool.contains(FfdContent.id("bee")));
                case "random_animals_special" -> assertTrue(pool.contains(FfdContent.id("goat")));
                case "random_animals_rideable" -> assertTrue(pool.contains(FfdContent.id("camel")));
                default -> { continue; }
            }
            checked++;
        }
        assertEquals(8, checked);
    }

    @Test
    void minerUpgradesAcceptUsedLampsButStillRequireTheCorrectTier() {
        RitualRecipeManager.load();
        var tiers = List.of(ModItems.MINER_FOLIOT_UNSPECIALIZED, ModItems.MINER_DJINNI_ORES,
                ModItems.MINER_AFRIT_DEEPS, ModItems.MINER_MARID_MASTER);
        var upgrades = List.of("craft_miner_djinni_ores", "craft_miner_afrit_deeps", "craft_miner_marid_master",
                "misc_miner_ancient_eldritch");
        for (int i = 0; i < tiers.size(); i++) {
            var inputs = RitualRecipeManager.getById(upgrades.get(i)).getAdditionalIngredients();
            var lamp = tiers.get(i);
            int expected = i == 3 ? 8 : 1;
            assertEquals(expected, inputs.stream().filter(cost -> cost.matches(new ItemStack(lamp))).count());
            assertEquals(expected, inputs.stream().filter(cost -> cost.matches(new ItemStack(lamp, 1, 1))).count(), upgrades.get(i));
            assertEquals(expected, inputs.stream().filter(cost -> cost.matches(new ItemStack(lamp, 1, lamp.getMaxDamage() - 1))).count());
            var wrong = new ItemStack(tiers.get((i + 1) % tiers.size()), 1, 1);
            assertTrue(inputs.stream().noneMatch(cost -> cost.matches(wrong)));
        }
        var hunt = RitualRecipeManager.getById("summon_wild_hunt").getActivationIngredient();
        assertFalse(hunt.matches(new ItemStack(net.minecraft.init.Items.SKULL, 1, 1)));
    }

    @Test
    void everyShippedIngredientResolvesToAStackThatMatchesIt() {
        ModOreDictionary.register();
        RitualRecipeManager.load();
        Set<String> missing = new HashSet<>();
        assertFalse(RitualRecipeManager.getDefinitions().isEmpty());
        for (RitualDefinition ritual : RitualRecipeManager.getDefinitions()) {
            var costs = new ArrayList<>(ritual.getAdditionalIngredients());
            costs.add(ritual.getActivationIngredient());
            if (ritual.getItemToUse() != null) {
                costs.add(ritual.getItemToUse());
            }
            for (RitualIngredient ingredient : costs) {
                var stack = ingredient.createDisplayStack();
                if (stack.isEmpty() || !ingredient.matches(stack)) {
                    missing.add(ritual.getId() + ": " + ingredient.getOreName());
                }
            }
        }
        assertTrue(missing.isEmpty(), "Unusable ritual ingredients: " + missing);
    }

    private static InputStream openBundle() {
        InputStream stream = RitualBundleLoadTest.class.getResourceAsStream(RITUAL_RESOURCE);
        assertTrue(stream != null, "Missing ritual resource " + RITUAL_RESOURCE);
        return stream;
    }


    /** Forge locks the registry after pre-init; unlock it just for this fixture. */
    private static void withRegistryUnlocked(Runnable action) throws Exception {
        Object registry = Item.REGISTRY;
        Field locked = null;
        for (Class<?> type = registry.getClass(); type != null && locked == null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.getType() == boolean.class && field.getName().toLowerCase().contains("lock")) {
                    field.setAccessible(true);
                    locked = field;
                    break;
                }
            }
        }
        if (locked == null) {
            throw new IllegalStateException("No lock flag found on " + registry.getClass());
        }
        boolean previous = locked.getBoolean(registry);
        locked.setBoolean(registry, false);
        try {
            action.run();
        } finally {
            locked.setBoolean(registry, previous);
        }
    }

    private static void registerFfdFixtures() {
        // Registry-only fixtures; the official FFD coremod is not initialized in JUnit.
        FfdEntityFixtures.register();
        for (String metal : List.of("Iron", "Gold", "Copper", "Silver")) {
            var key = FfdContent.id("raw_" + metal.toLowerCase(Locale.ROOT));
            if (!Item.REGISTRY.containsKey(key)) {
                Item raw = new Item().setRegistryName(key);
                Item.REGISTRY.putObject(key, raw);
                net.minecraftforge.oredict.OreDictionary.registerOre("raw" + metal, raw);
            }
        }
        for (String path : FfdContent.requiredItemPaths()) {
            var id = FfdContent.id(path);
            if (FfdContent.MOVED_BLOCKS.contains(path) && !ForgeRegistries.BLOCKS.containsKey(id)) {
                ForgeRegistries.BLOCKS.register(new Block(Material.ROCK).setRegistryName(id));
            }
            if (!Item.REGISTRY.containsKey(id)) {
                Item fixture = FfdContent.MOVED_BLOCKS.contains(path)
                        ? new ItemBlock(FfdContent.block(path)) : new Item();
                Item.REGISTRY.putObject(id, fixture.setRegistryName(id));
            }
        }
    }

    private static void registerModItems() throws Exception {
        for (Field field : ModItems.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || !Item.class.isAssignableFrom(field.getType())) {
                continue;
            }
            Item item = (Item) field.get(null);
            if (item == null || item.getRegistryName() == null) {
                continue;
            }
            if (!Item.REGISTRY.containsKey(item.getRegistryName())) {
                Item.REGISTRY.putObject(item.getRegistryName(), item);
            }
        }
        assertTrue(Item.getByNameOrId("occultism:book_of_binding_bound_foliot") != null,
                "Item registration helper did not work");
    }

    private static void registerModBlockItems() throws Exception {
        for (Field field : ModBlocks.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || !Block.class.isAssignableFrom(field.getType())) {
                continue;
            }
            Block block = (Block) field.get(null);
            if (block == null || block.getRegistryName() == null) {
                continue;
            }
            if (!ForgeRegistries.BLOCKS.containsKey(block.getRegistryName())) {
                ForgeRegistries.BLOCKS.register(block);
            }
            if (!FfdContent.MOVED_BLOCKS.contains(block.getRegistryName().getPath())
                    && !Item.REGISTRY.containsKey(block.getRegistryName())) {
                ItemBlock item = switch (block) {
                    case com.occultism.occultism.block.BlockStorageController controller ->
                            new com.occultism.occultism.item.ItemBlockStorageController(controller);
                    case com.occultism.occultism.block.BlockStableWormhole wormhole ->
                            new com.occultism.occultism.item.ItemBlockStableWormhole(wormhole);
                    default -> new ItemBlock(block);
                };
                Item.REGISTRY.putObject(block.getRegistryName(), item.setRegistryName(block.getRegistryName()));
            }
        }
    }
}
