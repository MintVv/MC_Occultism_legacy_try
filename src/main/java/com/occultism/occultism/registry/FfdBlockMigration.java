package com.occultism.occultism.registry;

import com.occultism.occultism.Tags;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class FfdBlockMigration {
    private static final String SAVE_KEY = "OccultismFfdBlockMigration";
    private static final int CHUNKS_PER_TICK = 4;
    private static final Map<World, Set<Chunk>> PENDING = new IdentityHashMap<>();
    private static final Map<Chunk, Boolean> MIGRATED = new WeakHashMap<>();

    private FfdBlockMigration() {
    }

    static boolean isLegacyBlock(Block block) {
        ResourceLocation key = block.getRegistryName();
        return key != null && Tags.MOD_ID.equals(key.getNamespace()) && FfdContent.MOVED_BLOCKS.contains(key.getPath());
    }

    // Keep the old numeric block entries until loaded chunks can be rewritten. Forge 1.12's
    // registry remap cannot preserve both numeric IDs when the old save already contains FFD.
    @SubscribeEvent
    public static void loadChunk(ChunkDataEvent.Load event) {
        if (event.getWorld() instanceof WorldServer) {
            if (event.getData().getBoolean(SAVE_KEY)) {
                MIGRATED.put(event.getChunk(), true);
            } else {
                PENDING.computeIfAbsent(event.getWorld(), world -> new LinkedHashSet<>()).add(event.getChunk());
            }
        }
    }

    @SubscribeEvent
    public static void saveChunk(ChunkDataEvent.Save event) {
        if (event.getWorld() instanceof WorldServer && MIGRATED.containsKey(event.getChunk())) {
            event.getData().setBoolean(SAVE_KEY, true);
        }
    }

    @SubscribeEvent
    public static void unloadWorld(WorldEvent.Unload event) {
        PENDING.remove(event.getWorld());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tickWorld(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.world instanceof WorldServer world)) {
            return;
        }
        Set<Chunk> queue = PENDING.get(world);
        if (queue == null) {
            return;
        }
        for (int left = Math.min(CHUNKS_PER_TICK, queue.size()); left > 0 && !queue.isEmpty(); left--) {
            Iterator<Chunk> iterator = queue.iterator();
            Chunk chunk = iterator.next();
            iterator.remove();
            if (world.getChunkProvider().getLoadedChunk(chunk.x, chunk.z) != chunk) {
                continue;
            }
            if (migrateChunk(world, chunk)) {
                MIGRATED.put(chunk, true);
                chunk.markDirty();
            } else {
                queue.add(chunk);
            }
        }
        if (queue.isEmpty()) {
            PENDING.remove(world);
        }
    }

    static boolean migrateChunk(World world, Chunk chunk) {
        boolean complete = true;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty()) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        Block block = section.get(x, y, z).getBlock();
                        if (isLegacyBlock(block)) {
                            pos.setPos((chunk.x << 4) + x, section.getYLocation() + y, (chunk.z << 4) + z);
                            IBlockState replacement = FfdContent.block(block.getRegistryName().getPath()).getDefaultState();
                            complete &= world.setBlockState(pos.toImmutable(), replacement, 2);
                        }
                    }
                }
            }
        }
        return complete;
    }

    @SubscribeEvent
    public static void harvestBeforeMigration(BlockEvent.HarvestDropsEvent event) {
        Block block = event.getState().getBlock();
        if (isLegacyBlock(block) && event.getDrops().stream().allMatch(ItemStack::isEmpty)) {
            event.getDrops().add(new ItemStack(FfdContent.item(block.getRegistryName().getPath())));
        }
    }
}
