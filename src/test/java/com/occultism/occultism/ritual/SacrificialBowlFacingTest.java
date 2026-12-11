package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.occultism.occultism.block.BlockSacrificialBowl;
import com.occultism.occultism.client.render.TileEntitySacrificialBowlRenderer;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.tileentity.TileEntitySacrificialBowl;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.items.CapabilityItemHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SacrificialBowlFacingTest {
    private static final BlockPos POS = new BlockPos(6, 3, 6);
    private static final Path ASSETS = Path.of("src/main/resources/assets/occultism");
    private static List<Block> bowls() {
        return List.of(ModBlocks.SACRIFICIAL_BOWL, ModBlocks.COPPER_SACRIFICIAL_BOWL,
                ModBlocks.SILVER_SACRIFICIAL_BOWL, ModBlocks.DARK_SACRIFICIAL_BOWL,
                ModBlocks.DARK_COPPER_SACRIFICIAL_BOWL, ModBlocks.DARK_SILVER_SACRIFICIAL_BOWL);
    }

    @BeforeAll
    static void bootstrap() throws Exception {
        RitualBundleLoadTest.bootstrap();
        if (TileEntity.getKey(TileEntitySacrificialBowl.class) == null) {
            TileEntity.register("occultism:sacrificial_bowl", TileEntitySacrificialBowl.class);
        }
    }

    @Test
    void actualItemBlockPlacementOnEveryWallRotatesSelectionCollisionAndRayTrace() {
        for (Block block : bowls()) {
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                var world = new PlacementWorld();
                BlockPos wall = POS.offset(facing.getOpposite());
                world.states.put(wall, Blocks.STONE.getDefaultState());
                IBlockState state = place(world, block, wall, facing);
                assertEquals(facing, state.getValue(BlockSacrificialBowl.FACING));
                assertInstanceOf(TileEntitySacrificialBowl.class, world.getTileEntity(POS));
                AxisAlignedBB expected = switch (facing) {
                    case NORTH -> new AxisAlignedBB(.125, .125, .5, .875, .875, 1);
                    case SOUTH -> new AxisAlignedBB(.125, .125, 0, .875, .875, .5);
                    case WEST -> new AxisAlignedBB(.5, .125, .125, 1, .875, .875);
                    case EAST -> new AxisAlignedBB(0, .125, .125, .5, .875, .875);
                    default -> throw new AssertionError(facing);
                };
                assertEquals(expected.offset(POS), state.getSelectedBoundingBox(world, POS));
                assertEquals(expected, state.getCollisionBoundingBox(world, POS));
                Vec3d center = new Vec3d(POS).add(.5, .5, .5);
                Vec3d direction = new Vec3d(facing.getDirectionVec());
                var hit = state.collisionRayTrace(world, POS, center.add(direction.scale(1.5)), center.subtract(direction));
                assertNotNull(hit);
                assertEquals(facing, hit.sideHit);
                assertEquals(center, hit.hitVec);
                assertNull(state.collisionRayTrace(world, POS, center.add(direction.scale(.75)), center.add(direction.scale(.125))));
            }
        }
    }

    @Test
    void stackingReversesOnlyTheSameBlockAndMatchingFace() {
        for (EnumFacing face : EnumFacing.values()) {
            var world = new PlacementWorld();
            BlockPos against = POS.offset(face.getOpposite());
            var block = ModBlocks.COPPER_SACRIFICIAL_BOWL;
            world.states.put(against, block.getDefaultState().withProperty(BlockSacrificialBowl.FACING, face));
            assertEquals(face.getOpposite(), place(world, block, against, face).getValue(BlockSacrificialBowl.FACING));
            world.states.remove(POS);
            world.tiles.remove(POS);
            assertEquals(face, place(world, ModBlocks.SILVER_SACRIFICIAL_BOWL, against, face).getValue(BlockSacrificialBowl.FACING));
            world.states.remove(POS);
            world.tiles.remove(POS);
            world.states.put(against, block.getDefaultState().withProperty(BlockSacrificialBowl.FACING, face.getOpposite()));
            assertEquals(face, place(world, block, against, face).getValue(BlockSacrificialBowl.FACING));
        }
    }

    @Test
    void legacyMetadataAndNewFacingsRoundTripRotationAndMirroring() {
        var metadata = List.of(0, 1, 8, 9, 10, 11);
        var facings = List.of(EnumFacing.UP, EnumFacing.DOWN, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST);
        for (Block block : bowls()) {
            for (int i = 0; i < metadata.size(); i++) {
                int meta = metadata.get(i);
                EnumFacing facing = facings.get(i);
                var state = block.getStateFromMeta(meta);
                assertEquals(facing, state.getValue(BlockSacrificialBowl.FACING));
                assertEquals(meta, block.getMetaFromState(state));
                for (Rotation rotation : Rotation.values()) {
                    assertEquals(rotation.rotate(facing), state.withRotation(rotation).getValue(BlockSacrificialBowl.FACING));
                }
                for (Mirror mirror : Mirror.values()) {
                    assertEquals(mirror.mirror(facing), state.withMirror(mirror).getValue(BlockSacrificialBowl.FACING));
                }
            }
            for (int meta : List.of(-1, 2, 3, 4, 5, 6, 7, 12, 13, 14, 15, 16)) {
                assertEquals((meta & 1) == 0 ? EnumFacing.UP : EnumFacing.DOWN,
                        block.getStateFromMeta(meta).getValue(BlockSacrificialBowl.FACING));
            }
        }
        assertFalse(ModBlocks.GOLDEN_SACRIFICIAL_BOWL.getDefaultState().getPropertyKeys().contains(BlockSacrificialBowl.FACING));
    }

    @Test
    void wallInventorySurvivesReorientationButCachedInterfacesDoNot() throws Exception {
        var world = new PlacementWorld();
        var bowl = world.installBowl(POS, false);
        world.states.put(POS.down(), ModBlocks.SPIRIT_FIRE.getDefaultState());
        var block = ModBlocks.SACRIFICIAL_BOWL;
        world.setBlockState(POS, block.getStateFromMeta(8), 3);
        try (var ignored = RitualDispatchTest.enableItemCapability()) {
            var north = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            assertNotNull(north);
            var tagged = new ItemStack(Items.DIAMOND, 3);
            tagged.setStackDisplayName("Wall offering");
            assertEquals(2, north.insertItem(0, tagged, false).getCount());
            assertEquals(Items.DIAMOND, bowl.getStack().getItem());
            world.setBlockState(POS, block.getStateFromMeta(11), 3);
            assertTrue(north.extractItem(0, 1, false).isEmpty());
            assertSame(tagged, north.insertItem(0, tagged, false));
            assertSame(bowl, world.getTileEntity(POS));
            var east = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.EAST);
            assertNotNull(east);
            assertEquals("Wall offering", east.getStackInSlot(0).getDisplayName());
            world.setBlockState(POS, block.getStateFromMeta(1), 3);
            assertTrue(east.extractItem(0, 1, false).isEmpty());
            var down = bowl.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.DOWN);
            assertNotNull(down);
            assertSame(tagged, down.insertItem(0, tagged, false));
            assertEquals("Wall offering", down.extractItem(0, 1, false).getDisplayName());
            world.setBlockState(POS, block.getStateFromMeta(8), 3);
            assertSame(tagged, north.insertItem(0, tagged, false));
            assertTrue(down.extractItem(0, 1, false).isEmpty());

            var player = new TestPlayer(world);
            player.setHeldItem(EnumHand.MAIN_HAND, tagged);
            var state = world.getBlockState(POS);
            assertTrue(state.getBlock().onBlockActivated(world, POS, state, player, EnumHand.MAIN_HAND, EnumFacing.NORTH, .5F, .5F, 0));
            assertEquals(2, player.getHeldItemMainhand().getCount());
            assertEquals(Items.DIAMOND, bowl.getStack().getItem());
            var saved = bowl.writeToNBT(new NBTTagCompound());
            var reloaded = world.installBowl(POS, false);
            world.states.put(POS, block.getStateFromMeta(block.getMetaFromState(state)));
            reloaded.readFromNBT(saved);
            assertEquals(EnumFacing.NORTH, world.getBlockState(POS).getValue(BlockSacrificialBowl.FACING));
            assertEquals("Wall offering", reloaded.getStack().getDisplayName());
            assertTrue(state.getBlock().onBlockActivated(world, POS, state, player, EnumHand.MAIN_HAND, EnumFacing.NORTH, .5F, .5F, 0));
            assertTrue(reloaded.isEmpty());
            assertEquals(3, player.getHeldItemMainhand().getCount());
        }
    }

    @Test
    void shippedModelRotationsAndRendererOffsetFollowAllSixOrientedMouths() throws Exception {
        var itemOffset = TileEntitySacrificialBowlRenderer.class.getDeclaredMethod("itemOffset", EnumFacing.class, double.class);
        itemOffset.setAccessible(true);
        for (Block block : bowls()) {
            String id = block.getRegistryName().getPath();
            JsonObject variants = new JsonParser().parse(Files.readString(ASSETS.resolve("blockstates/" + id + ".json")))
                    .getAsJsonObject().getAsJsonObject("variants");
            assertEquals(6, variants.entrySet().size());
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/block/" + id + ".json")));
            for (EnumFacing facing : EnumFacing.values()) {
                var variant = variants.getAsJsonObject("facing=" + facing.getName());
                assertNotNull(variant);
                assertEquals("occultism:" + id, variant.get("model").getAsString());
                int x = variant.has("x") ? variant.get("x").getAsInt() : 0;
                int y = variant.has("y") ? variant.get("y").getAsInt() : 0;
                assertEquals(facing, ModelRotation.getModelRotation(x, y).rotateFace(EnumFacing.UP));
                Vec3d center = new Vec3d(.5, .5, .5);
                Vec3d normal = new Vec3d(facing.getDirectionVec());
                var start = (Vec3d) itemOffset.invoke(null, facing, 0D);
                var end = (Vec3d) itemOffset.invoke(null, facing, .25D);
                var startDelta = start.subtract(center);
                var bobDelta = end.subtract(start);
                assertEquals(0D, startDelta.crossProduct(normal).lengthSquared(), 1e-12);
                assertTrue(startDelta.dotProduct(normal) >= 0);
                assertEquals(0D, bobDelta.crossProduct(normal).lengthSquared(), 1e-12);
                assertTrue(bobDelta.dotProduct(normal) > 0);
                assertTrue(end.x > 0 && end.x < 1 && end.y > 0 && end.y < 1 && end.z > 0 && end.z < 1);
                var state = block.getDefaultState().withProperty(BlockSacrificialBowl.FACING, facing);
                assertFalse(state.getBoundingBox(new PlacementWorld(), POS).contains(end));
            }
        }
    }

    private static IBlockState place(PlacementWorld world, Block block, BlockPos against, EnumFacing face) {
        var player = new TestPlayer(world);
        var item = (ItemBlock) Item.getItemFromBlock(block);
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(item));
        assertEquals(EnumActionResult.SUCCESS, item.onItemUse(player, world, against, EnumHand.MAIN_HAND, face, .5F, .5F, .5F));
        assertTrue(player.getHeldItemMainhand().isEmpty());
        return world.getBlockState(against.offset(face));
    }

    private static final class PlacementWorld extends RitualTestWorld {
        PlacementWorld() { super(false); }

        @Override public boolean checkNoEntityCollision(AxisAlignedBB box, Entity entity) { return true; }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            var tile = tiles.get(pos);
            if (tile != null && tile.shouldRefresh(this, pos, getBlockState(pos), state)) {
                tile.invalidate();
                tiles.remove(pos);
            }
            states.put(pos, state);
            if (state.getBlock().hasTileEntity(state) && !tiles.containsKey(pos)) {
                var added = state.getBlock().createTileEntity(this, state);
                added.setWorld(this);
                added.setPos(pos);
                tiles.put(pos, added);
            }
            return true;
        }
    }

    private static final class TestPlayer extends EntityPlayer {
        TestPlayer(RitualTestWorld world) { super(world, new GameProfile(UUID.randomUUID(), "wall_bowl")); }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }
}
