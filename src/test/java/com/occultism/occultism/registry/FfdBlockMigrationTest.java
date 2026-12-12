package com.occultism.occultism.registry;

import static org.junit.jupiter.api.Assertions.*;

import com.occultism.occultism.ritual.RitualBundleLoadTest;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class FfdBlockMigrationTest {
    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
    }

    @Test
    void replacesOnlyLegacyStatesAndRetriesFailedWrites() {
        MigrationWorld world = new MigrationWorld();
        Chunk chunk = new Chunk(world, -3, 5);
        ExtendedBlockStorage section = new ExtendedBlockStorage(96, true);
        chunk.getBlockStorageArray()[6] = section;
        List<String> paths = FfdContent.MOVED_BLOCKS.stream().sorted().toList();
        for (int i = 0; i < paths.size(); i++) {
            var key = new ResourceLocation("occultism", paths.get(i));
            section.set(i, 15, 9, ForgeRegistries.BLOCKS.getValue(key).getDefaultState());
        }
        section.set(12, 15, 9, FfdContent.block("bell").getDefaultState());
        section.set(13, 15, 9, Blocks.STONE.getDefaultState());
        world.section = section;
        world.rejectFirst = true;
        assertFalse(FfdBlockMigration.migrateChunk(world, chunk));
        assertEquals(paths.size(), world.writes);
        assertTrue(FfdBlockMigration.isLegacyBlock(section.get(0, 15, 9).getBlock()));
        assertTrue(FfdBlockMigration.migrateChunk(world, chunk));
        assertTrue(FfdBlockMigration.migrateChunk(world, chunk));
        assertEquals(paths.size() + 1, world.writes);
        for (int i = 0; i < paths.size(); i++) {
            assertSame(FfdContent.block(paths.get(i)).getDefaultState(), section.get(i, 15, 9));
        }
        assertSame(FfdContent.block("bell"), section.get(12, 15, 9).getBlock());
        assertSame(Blocks.STONE, section.get(13, 15, 9).getBlock());
    }

    @Test
    void harvestingBeforeMigrationGivesOneReplacementAndPreservesExistingDrops() {
        var world = new MigrationWorld();
        var drops = new ArrayList<ItemStack>();
        var event = new BlockEvent.HarvestDropsEvent(world, BlockPos.ORIGIN, ModBlocks.LEGACY_BELL.getDefaultState(),
                0, 1.0F, drops, null, false);
        FfdBlockMigration.harvestBeforeMigration(event);
        FfdBlockMigration.harvestBeforeMigration(event);
        assertEquals(1, drops.size());
        assertSame(FfdContent.item("bell"), drops.getFirst().getItem());
        assertEquals(1, drops.getFirst().getCount());
    }

    private static final class MigrationWorld extends World {
        ExtendedBlockStorage section;
        boolean rejectFirst;
        int writes;

        MigrationWorld() {
            super(null, new WorldInfo(new NBTTagCompound()), new WorldProviderSurface(), new Profiler(), false);
        }

        @Override
        protected IChunkProvider createChunkProvider() { return null; }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return true; }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            assertEquals(-3, pos.getX() >> 4);
            assertEquals(111, pos.getY());
            assertEquals(89, pos.getZ());
            assertEquals(2, flags);
            writes++;
            if (rejectFirst && writes == 1) {
                return false;
            }
            section.set(pos.getX() & 15, 15, 9, state);
            return true;
        }
    }
}
