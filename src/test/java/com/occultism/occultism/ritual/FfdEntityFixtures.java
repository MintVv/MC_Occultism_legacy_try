package com.occultism.occultism.ritual;

import com.occultism.occultism.registry.FfdContent;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class FfdEntityFixtures {
    private FfdEntityFixtures() { }

    static void register() {
        register(FfdContent.id("bee"), Bee.class);
        register(FfdContent.id("goat"), Goat.class);
        register(FfdContent.id("allay"), Allay.class);
        register(FfdContent.id("camel"), Camel.class);
        register(FfdContent.id("warden"), Warden.class);
        register(FfdContent.id("ravager"), Ravager.class);
        register(FfdContent.id("cod"), Cod.class);
        register(FfdContent.id("salmon"), Salmon.class);
        register(FfdContent.id("pufferfish"), Pufferfish.class);
        register(FfdContent.id("tropical_fish"), TropicalFish.class);
        register(new ResourceLocation("unrelated", "warden"), OtherWarden.class);
    }

    private static void register(ResourceLocation id, Class<? extends EntityCow> type) {
        if (!ForgeRegistries.ENTITIES.containsKey(id)) {
            ForgeRegistries.ENTITIES.register(new EntityEntry(type, id.getPath()).setRegistryName(id));
        }
    }

    public static class Camel extends EntityCow { public Camel(World world) { super(world); } }
    public static class Bee extends EntityCow { public Bee(World world) { super(world); } }
    public static class Goat extends EntityCow { public Goat(World world) { super(world); } }
    public static class Allay extends EntityCow { public Allay(World world) { super(world); } }
    public static class Warden extends EntityCow { public Warden(World world) { super(world); } }
    public static class Ravager extends EntityCow { public Ravager(World world) { super(world); } }
    public static class Cod extends EntityCow { public Cod(World world) { super(world); } }
    public static class Salmon extends EntityCow { public Salmon(World world) { super(world); } }
    public static class Pufferfish extends EntityCow { public Pufferfish(World world) { super(world); } }
    public static class TropicalFish extends EntityCow { public TropicalFish(World world) { super(world); } }
    public static class OtherWarden extends EntityCow { public OtherWarden(World world) { super(world); } }
}
