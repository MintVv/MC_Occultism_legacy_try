package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModBlocks;
import com.occultism.occultism.registry.ModItems;
import com.occultism.occultism.tileentity.TileEntityDimensionalMineshaft;
import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

abstract class MiningProgressionFixture extends SurvivalProgressionFixture {
    static final BlockPos ORE_CHEST = CENTER.east(40);
    static final BlockPos SHAFT = ORE_CHEST.up(2);
    final IesniumHarvestFixture ore = new IesniumHarvestFixture();
    ItemStack pickaxe;
    TileEntityDimensionalMineshaft shaft;

    void obtainCyanChalk(MaridStage stage) throws Exception {
        var cyan = burn(craft("chalk_cyan_impure", makeImpureWhiteChalk(), crush(ore.mine(stage.pickaxe())).splitStack(1),
                crush(stage.crusher(), new ItemStack(FfdContent.item("echo_shard"))), new ItemStack(FfdContent.item("glow_ink_sac"))));
        assertSame(ModItems.CHALK_CYAN, cyan.getItem());
        chalks.put('C', cyan);
    }

    ItemStack foliotMiner() throws Exception {
        var lamp = craft("magic_lamp_empty", ItemStack.EMPTY, silver(), ItemStack.EMPTY, silver(), gem(), silver(),
                ItemStack.EMPTY, silver(), silver());
        return makeMiner("foliot", ModItems.MINER_FOLIOT_UNSPECIALIZED, lamp,
                tool("minecraft:iron_pickaxe", iron(), iron(), iron()), iron(), new ItemStack(Blocks.GRAVEL));
    }

    ItemStack djinniMiner(ItemStack foliot) throws Exception {
        return makeMiner("djinni", ModItems.MINER_DJINNI_ORES, foliot, iesniumPickaxe(), gold(),
                new ItemStack(Items.DYE, 1, 4), crystal());
    }

    ItemStack afritMiner(ItemStack djinni, ItemStack essence) throws Exception {
        return makeMiner("afrit", ModItems.MINER_AFRIT_DEEPS, djinni, iesniumPickaxe(), crystal(), essence,
                new ItemStack(Items.ENDER_PEARL), new ItemStack(Blocks.OBSIDIAN));
    }

    ItemStack maridMiner(ItemStack afrit, ItemStack star, ItemStack essence) throws Exception {
        var diamond = new ItemStack(Items.DIAMOND);
        return makeMiner("marid", ModItems.MINER_MARID_MASTER, afrit, iesniumPickaxe(), crystal(),
                tool("minecraft:diamond_pickaxe", diamond, diamond, diamond), new ItemStack(Items.DRAGON_BREATH),
                new ItemStack(Items.TOTEM_OF_UNDYING), star, essence);
    }

    private ItemStack makeMiner(String tier, Item expected, ItemStack... costs) throws Exception {
        var book = bindingBook(tier);
        String name = ItemNBTUtil.getBoundSpiritName(book);
        assertFalse(name.isEmpty());
        var result = ritualProduct("craft_" + expected.getRegistryName().getPath(), book, expected, costs);
        assertEquals(name, ItemNBTUtil.getBoundSpiritName(result));
        assertEquals(0, result.getItemDamage());
        return result;
    }

    void installMineshaft() throws Exception {
        var ingots = new ItemStack[9];
        for (int i = 0; i < ingots.length; i++) ingots[i] = iesnium();
        var mineshaft = ritualProduct("craft_dimensional_mineshaft", bindingBook("djinni"),
                Item.getItemFromBlock(ModBlocks.DIMENSIONAL_MINESHAFT), stone(), stone(), stone(), stone(), gold(),
                craft("iesnium_block", ingots), crystal());
        place(mineshaft, SHAFT);
        shaft = assertInstanceOf(TileEntityDimensionalMineshaft.class, world.getTileEntity(SHAFT));
    }

    ItemStack craftExtractor() throws Exception {
        var hopper = craft("minecraft:hopper", iron(), ItemStack.EMPTY, iron(), iron(), new ItemStack(Blocks.CHEST),
                iron(), ItemStack.EMPTY, iron());
        return ritualProduct("craft_dimensional_extractor", bindingBook("djinni"),
                Item.getItemFromBlock(ModBlocks.DIMENSIONAL_EXTRACTOR), pedestal(), hopper,
                vanillaBlock("gold_block", Items.GOLD_INGOT), crystal(), iesnium(), iesnium());
    }

    void tickShaft(int ticks) {
        for (int i = 0; i < ticks; i++) {
            world.setTotalWorldTime(world.getTotalWorldTime() + 1);
            shaft.update();
        }
    }

    ItemStack stone() { return burn(new ItemStack(Blocks.STONE, 1, 5)); }
    ItemStack iron() { return new ItemStack(Items.IRON_INGOT); }
    ItemStack gold() { return new ItemStack(Items.GOLD_INGOT); }
    ItemStack iesnium() throws Exception { return smelt(ore.mine(pickaxe)); }

    ItemStack pedestal() throws Exception {
        return craft("otherstone_pedestal", stone(), ItemStack.EMPTY, stone(), ItemStack.EMPTY, stone(),
                ItemStack.EMPTY, stone(), stone(), stone());
    }

    private ItemStack iesniumPickaxe() throws Exception {
        return tool("iesnium_pickaxe", iesnium(), iesnium(), iesnium());
    }

    private ItemStack tool(String id, ItemStack left, ItemStack middle, ItemStack right) throws Exception {
        return craft(id, left, middle, right, ItemStack.EMPTY, new ItemStack(Items.STICK),
                ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.STICK));
    }

    ItemStack storageBase() throws Exception {
        return ritualProduct("craft_storage_controller_base", bindingBook("foliot"),
                Item.getItemFromBlock(ModBlocks.STORAGE_CONTROLLER_BASE), pedestal(),
                new ItemStack(FfdContent.item("copper_ingot")), new ItemStack(FfdContent.item("copper_ingot")), gold());
    }

    private ItemStack quartzBlock() throws Exception {
        var quartz = new ItemStack(Items.QUARTZ);
        return craft("minecraft:quartz_block", quartz, quartz, ItemStack.EMPTY, quartz, quartz);
    }

    ItemStack controllerItem(ItemStack base) throws Exception {
        var matrix = ritualProduct("craft_dimensional_matrix", bindingBook("djinni"), ModItems.DIMENSIONAL_MATRIX,
                quartzBlock(), quartzBlock(), quartzBlock(), new ItemStack(Items.ENDER_PEARL));
        return craft("storage_controller", matrix, ItemStack.EMPTY, ItemStack.EMPTY, base);
    }

    ItemStack craftRemote() throws Exception {
        var ashes = burn(new ItemStack(Blocks.LOG, 4));
        var tablet = craft("otherstone_tablet", ashes.splitStack(1), gold(), ashes.splitStack(1), gold(), stone(),
                gold(), ashes.splitStack(1), gold(), ashes.splitStack(1));
        var button = craft("minecraft:stone_button", new ItemStack(Blocks.STONE));
        var inert = craft("storage_remote_inert", gold(), tablet, gold(), button, gold(), button, button, button, button);
        return ritualProduct("craft_storage_remote", bindingBook("djinni"), ModItems.STORAGE_REMOTE,
                inert, new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.QUARTZ));
    }

    ItemStack crystal() throws Exception {
        return craft("spirit_attuned_crystal", gem(), gem(), ItemStack.EMPTY, gem(), gem());
    }
}
