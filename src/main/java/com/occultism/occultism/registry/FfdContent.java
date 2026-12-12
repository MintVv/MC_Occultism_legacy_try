package com.occultism.occultism.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class FfdContent {
    public static final String MOD_ID = "farmers_future_delight";
    public static final String MIN_VERSION = "1.7.4";
    public static final Set<String> MOVED_BLOCKS = Set.of("amethyst_block", "bee_nest", "bell", "budding_amethyst",
            "copper_block", "copper_ore", "reinforced_deepslate");
    public static final Set<String> MOVED_ITEMS = Set.of("copper_ingot", "nautilus_shell", "phantom_membrane");
    public static final Set<String> ADDITIONAL_INPUTS = Set.of("amethyst_cluster", "amethyst_shard", "beehive", "blast_furnace",
            "crying_obsidian", "deepslate", "dried_kelp_block", "dripstone_block", "echo_shard", "glow_berries", "glow_ink_sac",
            "honey_block", "honey_bottle", "honeycomb", "honeycomb_block", "iron_chain", "netherite_block",
            "netherite_ingot", "netherite_scrap", "respawn_anchor", "sculk_catalyst", "smoker", "soul_campfire",
            "soul_lantern", "torchflower", "tube_coral");
    public static final Set<String> REQUIRED_ENTITIES = Set.of("bee", "goat", "ravager", "warden",
            "cod", "salmon", "pufferfish", "tropical_fish");

    private FfdContent() {
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public static Block block(String path) {
        ResourceLocation key = id(path);
        Block block = ForgeRegistries.BLOCKS.getValue(key);
        if (block == null || block == Blocks.AIR || !key.equals(block.getRegistryName())) {
            throw missing(List.of("block " + key));
        }
        return block;
    }

    public static Item item(String path) {
        ResourceLocation key = id(path);
        Item item = ForgeRegistries.ITEMS.getValue(key);
        if (item == null || item == Items.AIR || !key.equals(item.getRegistryName())) {
            throw missing(List.of("item " + key));
        }
        return item;
    }

    public static void validateRegistrations() {
        List<String> missing = new ArrayList<>();
        for (String path : MOVED_BLOCKS.stream().sorted().toList()) {
            ResourceLocation key = id(path);
            Block block = ForgeRegistries.BLOCKS.getValue(key);
            if (block == null || block == Blocks.AIR || !key.equals(block.getRegistryName())) {
                missing.add("block " + key);
            }
        }
        for (String path : requiredItemPaths()) {
            ResourceLocation key = id(path);
            Item item = ForgeRegistries.ITEMS.getValue(key);
            if (item == null || item == Items.AIR || !key.equals(item.getRegistryName())) {
                missing.add("item " + key);
            }
        }
        for (String path : REQUIRED_ENTITIES.stream().sorted().toList()) {
            ResourceLocation key = id(path);
            if (!ForgeRegistries.ENTITIES.containsKey(key)) {
                missing.add("entity " + key);
            }
        }
        if (!missing.isEmpty()) {
            throw missing(missing);
        }
    }

    public static List<String> requiredItemPaths() {
        List<String> paths = new ArrayList<>(MOVED_ITEMS);
        paths.addAll(MOVED_BLOCKS);
        paths.addAll(ADDITIONAL_INPUTS);
        return paths.stream().sorted().toList();
    }

    private static IllegalStateException missing(List<String> missing) {
        return new IllegalStateException("Occultism requires these Farmer's Future Delight registrations: "
                + String.join(", ", missing) + ". Install FFD " + MIN_VERSION
                + " or newer and enable these features in its configuration. Check AUTO if another backport is installed.");
    }
}
