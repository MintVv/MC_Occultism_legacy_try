package com.occultism.occultism.item;

import java.util.List;
import javax.annotation.Nullable;

import com.occultism.occultism.util.ItemNBTUtil;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class ItemAutomationFlame extends Item {
    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        String ritual = ItemNBTUtil.getBoundSpiritName(stack);
        if (!ritual.isEmpty()) {
            tooltip.add(ritual);
        }
    }
}
