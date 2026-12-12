package com.occultism.occultism.ritual;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.occultism.occultism.registry.FfdContent;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class RitualEntityTagMappings {

    private static final Map<String, List<ResourceLocation>> MAPPINGS = createMappings();

    private RitualEntityTagMappings() {
    }

    public static List<ResourceLocation> getEntities(ResourceLocation tagId) {
        String tag = normalize(tagId);
        List<ResourceLocation> base = MAPPINGS.getOrDefault(tag, List.of());
        List<String> additions = switch (tag) {
            case "occultism:random_animals_rideable" -> List.of("camel", "trader_llama", "strider");
            case "occultism:random_animals_small" -> List.of("allay", "bee", "cat", "fox");
            case "occultism:random_animals_special" -> List.of("panda", "goat", "sniffer");
            case "occultism:random_animals_water" -> List.of("axolotl", "frog", "dolphin", "salmon", "cod",
                    "tropical_fish", "pufferfish", "glow_squid", "tadpole", "turtle");
            default -> List.of();
        };
        if (additions.isEmpty()) {
            return base;
        }
        List<ResourceLocation> pool = new ArrayList<>(base);
        for (String path : additions) {
            ResourceLocation id = FfdContent.id(path);
            if (ForgeRegistries.ENTITIES.containsKey(id)) {
                pool.add(id);
            }
        }
        return List.copyOf(pool);
    }

    private static Map<String, List<ResourceLocation>> createMappings() {
        Map<String, List<ResourceLocation>> mappings = new HashMap<>();
        // ResourceLocation in 1.12 treats one-character domains such as "c" as minecraft.
        put(mappings, "occultism:villagers",
                "minecraft:villager");
        put(mappings, "occultism:random_animals_common",
                "minecraft:chicken",
                "minecraft:cow",
                "minecraft:pig",
                "minecraft:sheep",
                "minecraft:squid",
                "minecraft:wolf");
        put(mappings, "occultism:random_animals_rideable",
                "minecraft:pig",
                "minecraft:donkey",
                "minecraft:horse",
                "minecraft:skeleton_horse",
                "minecraft:zombie_horse",
                "minecraft:llama",
                "minecraft:mule");
        put(mappings, "occultism:random_animals_small",
                "minecraft:bat",
                "minecraft:ocelot",
                "minecraft:parrot",
                "minecraft:rabbit");
        put(mappings, "occultism:random_animals_special",
                "minecraft:villager_golem",
                "minecraft:mooshroom",
                "minecraft:polar_bear");
        put(mappings, "occultism:random_animals_water",
                "minecraft:squid",
                "minecraft:snowman");
        return Collections.unmodifiableMap(mappings);
    }

    private static void put(Map<String, List<ResourceLocation>> mappings, String tagId, String... entityIds) {
        List<ResourceLocation> locations = new ArrayList<>();
        for (String entityId : Arrays.asList(entityIds)) {
            locations.add(new ResourceLocation(entityId));
        }
        mappings.put(tagId.toLowerCase(Locale.ROOT), Collections.unmodifiableList(locations));
    }

    private static String normalize(ResourceLocation tagId) {
        return tagId.toString().toLowerCase(Locale.ROOT);
    }
}
