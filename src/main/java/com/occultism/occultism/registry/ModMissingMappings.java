package com.occultism.occultism.registry;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.occultism.occultism.Tags;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * Handles renamed registry entries, FFD item migrations and deliberately retired items in old saves.
 *
 * <p>Without this handler Forge treats those save entries as unidentified mappings: it prints a
 * missing registry entry warning, prompts the player, and forces a full world backup on every load.
 *
 * <p>The Nautilus armor family is the only deliberately retired set. It depends on the modern mount equipment
 * system, which has no supported 1.12 gameplay path, so as recorded in
 * {@code src/main/resources/assets/occultism/lang/en_us.lang:1498}
 * ({@code guide.occultism.dictionary.animal_armor.body}) "those armor rituals and items are
 * intentionally not migrated". There is therefore no semantically equivalent item to
 * {@code remap()} onto: remapping would silently swap a different item into player inventories and
 * containers. {@code ignore()} is the honest disposition - the stale entry is abandoned and the
 * reference disappears, exactly matching the "not migrated" decision. {@code rituals.json} contains
 * no Nautilus armor ritual either, so nothing in current data can recreate these ids.
 *
 * <p>The list below was derived by diffing every {@code occultism:} registry name stored in old
 * development saves ({@code run/saves/New World-20260711-182812.zip} and
 * {@code New World-20260622-024350.zip}, 482 names each) against the registry names actually
 * present in {@code src/main/java}. Both saves yielded the same eight orphans: four armor items and
 * their four ritual dummy items.
 *
 * <p>Unexpected entries outside the retirement and replacement lists keep
 * {@link RegistryEvent.MissingMappings.Action#DEFAULT}.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class ModMissingMappings {

    /**
     * Registry paths (namespace is always {@code occultism}) of the intentionally unmigrated
     * Nautilus armor items and their ritual dummies. Note the dummy paths contain a slash.
     */
    private static final Set<String> RETIRED_ITEM_PATHS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "copper_nautilus_armor",
                    "diamond_nautilus_armor",
                    "golden_nautilus_armor",
                    "iron_nautilus_armor",
                    "ritual_dummy/misc_copper_nautilus_armor",
                    "ritual_dummy/misc_diamond_nautilus_armor",
                    "ritual_dummy/misc_golden_nautilus_armor",
                    "ritual_dummy/misc_iron_nautilus_armor")));

    private ModMissingMappings() {
    }

    /**
     * Returns the immutable set of retired item registry paths, exposed for contract tests.
     */
    public static Set<String> getRetiredItemPaths() {
        return RETIRED_ITEM_PATHS;
    }

    /**
     * @return true when the given missing registry name is a known, intentionally unmigrated entry
     *         that should be dropped instead of reported.
     */
    public static boolean isRetiredItem(ResourceLocation key) {
        return key != null
                && Tags.MOD_ID.equals(key.getNamespace())
                && RETIRED_ITEM_PATHS.contains(key.getPath());
    }

    @SubscribeEvent
    public static void onMissingItemMappings(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            if (!Tags.MOD_ID.equals(mapping.key.getNamespace())) {
                continue;
            }
            ResourceLocation replacement = ffdItemReplacement(mapping.key);
            if (replacement != null) {
                mapping.remap(FfdContent.item(replacement.getPath()));
                continue;
            }
            String renamed = RENAMED.get(mapping.key.getPath());
            if (renamed != null) {
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(Tags.MOD_ID, renamed));
                if (item != null) {
                    mapping.remap(item);
                    continue;
                }
            }
            if (isRetiredItem(mapping.key)) {
                // Abandon the stale save reference. Never remap: see the class javadoc.
                mapping.ignore();
            }
        }
    }

    static ResourceLocation ffdItemReplacement(ResourceLocation key) {
        return key != null && Tags.MOD_ID.equals(key.getNamespace()) && (FfdContent.MOVED_ITEMS.contains(key.getPath())
                || FfdContent.MOVED_BLOCKS.contains(key.getPath())) ? FfdContent.id(key.getPath()) : null;
    }

    /**
     * Registry paths renamed to match upstream 1.21.1. Existing worlds keep the old reference, so
     * it is remapped rather than ignored: the player keeps the item or block they already own.
     */
    private static final Map<String, String> RENAMED = Collections.unmodifiableMap(
            new LinkedHashMap<String, String>() {{
                put("chalk_yellow", "chalk_gold");
                put("chalk_glyph_yellow", "chalk_glyph_gold");
                put("otherrock_pedestal", "otherstone_pedestal_silver");
            }});

    private static final String[] RENAMED_FOR_BLOCKS = {
            "chalk_glyph_yellow", "otherrock_pedestal"
    };

    /** @return the new path for a renamed entry, or null when the path was not renamed. */
    public static String renamedPath(String path) {
        return RENAMED.get(path);
    }

    /** Exposed for contract tests. */
    public static Map<String, String> getRenamedPaths() {
        return RENAMED;
    }

    @SubscribeEvent
    public static void onMissingBlockMappings(RegistryEvent.MissingMappings<Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<Block> mapping : event.getAllMappings()) {
            String path = mapping.key.getPath();
            String target = RENAMED.get(path);
            if (target == null) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Tags.MOD_ID, target));
            if (block != null) {
                mapping.remap(block);
            }
        }
    }

}
