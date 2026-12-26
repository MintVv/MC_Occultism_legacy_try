package com.occultism.occultism.ritual;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.occultism.occultism.registry.FfdContent;
import com.occultism.occultism.registry.ModItems;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import org.junit.jupiter.api.Test;

class FirstCrusherProgressionTest extends SurvivalProgressionFixture {
    @Test
    void summonWithCraftedEquipmentWithoutOtherworldSightOrTrading() throws Exception {
        summonFirstCrusher();
    }

    @Test
    void progressThroughPossessionsToDjinniCrusherGrayChalkAndInfusedPickaxe() throws Exception {
        reachDjinni(List.of("summon_djinni", "craft_djinni"));
    }

    @Test
    void mineIesniumAndSummonAfritCrusherWithoutTrading() throws Exception {
        reachAfrit(new IesniumHarvestFixture());
    }

    @Test
    void wildHuntToMaridCrusherWithoutTrading() throws Exception {
        var marid = reachMarid(new IesniumHarvestFixture()).crusher();
        var iron = crush(marid, new ItemStack(Blocks.IRON_ORE));
        assertSame(ModItems.IRON_DUST, iron.getItem());
        assertEquals(6, iron.getCount());
        var echo = crush(marid, new ItemStack(FfdContent.item("echo_shard")));
        assertSame(ModItems.ECHO_DUST, echo.getItem());
        assertEquals(1, echo.getCount());
    }

    @Test
    void thirdEyeRevealsStoneButNotNaturalIesnium() throws Exception {
        startSpiritFireFromHarvest();
        var seeds = new ItemStack[9];
        for (int i = 0; i < seeds.length; i++) seeds[i] = harvestSeed();
        var essence = burn(craft("demons_dream_essence_from_datura_seeds", seeds));
        assertSame(ModItems.OTHERWORLD_ESSENCE, essence.getItem());
        new IesniumHarvestFixture().checkThirdEye(essence);
    }
}
