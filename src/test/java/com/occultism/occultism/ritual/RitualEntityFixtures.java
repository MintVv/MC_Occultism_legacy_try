package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraft.world.storage.loot.LootTableManager;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class RitualEntityFixtures {
    static void register(String id, Class<? extends Entity> type) {
        ResourceLocation key = new ResourceLocation("occultism", id);
        if (!ForgeRegistries.ENTITIES.containsKey(key)) {
            ForgeRegistries.ENTITIES.register(new EntityEntry(type, id).setRegistryName(key));
        }
        assertEquals(type, ForgeRegistries.ENTITIES.getValue(key).getEntityClass());
    }

    static LootTable lootTable(EntityLiving entity, String id) throws Exception {
        var location = entity.getClass().getDeclaredMethod("getLootTable");
        location.setAccessible(true);
        ResourceLocation key = (ResourceLocation) location.invoke(entity);
        assertEquals(new ResourceLocation("occultism", "entities/" + id), key);
        var gson = LootTableManager.class.getDeclaredField("GSON_INSTANCE");
        gson.setAccessible(true);
        Path path = Path.of("src/main/resources/assets/occultism/loot_tables", key.getPath() + ".json");
        return ForgeHooks.loadLootTable((Gson) gson.get(null), key, Files.readString(path), true, null);
    }

    static LootContext lootContext(EntityLiving entity, EntityPlayer player) {
        return new LootContext(0, null, null, entity, player, DamageSource.causePlayerDamage(player)) {
            @Override public int getLootingModifier() { return 0; }
        };
    }
}
