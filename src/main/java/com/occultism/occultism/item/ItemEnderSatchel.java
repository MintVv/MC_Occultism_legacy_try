package com.occultism.occultism.item;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.occultism.occultism.Occultism;
import com.occultism.occultism.container.ContainerEnderSatchel;
import com.occultism.occultism.gui.ModGuiHandler;
import com.occultism.occultism.util.ItemNBTUtil;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class ItemEnderSatchel extends Item {
    public static final int OFFHAND_SLOT = 40;
    private static final String LINK = "EnderSatchelLink";
    private static final String PLAYER_ID = "Player";
    private static final String PLAYER_NAME = "Name";

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);
        if (!worldIn.isRemote) {
            if (playerIn.isSneaking()) {
                if (hasLink(stack)) {
                    stack.getTagCompound().removeTag(LINK);
                    if (stack.getTagCompound().isEmpty()) {
                        stack.setTagCompound(null);
                    }
                    playerIn.sendStatusMessage(new TextComponentTranslation("item.occultism.ender_satchel.unlinked"), true);
                } else {
                    NBTTagCompound link = new NBTTagCompound();
                    link.setUniqueId(PLAYER_ID, playerIn.getUniqueID());
                    link.setString(PLAYER_NAME, playerName(playerIn));
                    stack.setTagInfo(LINK, link);
                    playerIn.sendStatusMessage(new TextComponentTranslation("item.occultism.ender_satchel.linked",
                            getLinkedPlayerName(stack)), true);
                }
                playerIn.inventory.markDirty();
                if (playerIn.openContainer instanceof ContainerEnderSatchel container && !container.canInteractWith(playerIn)) {
                    playerIn.closeScreen();
                }
            } else {
                int slot = handIn == EnumHand.MAIN_HAND ? playerIn.inventory.currentItem : OFFHAND_SLOT;
                playerIn.openGui(Occultism.INSTANCE, ModGuiHandler.ENDER_SATCHEL, worldIn, slot, 0, 0);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    public static boolean hasLink(ItemStack stack) {
        return getLinkTag(stack) != null;
    }

    @Nullable
    public static NBTBase getLinkTag(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getTag(LINK) : null;
    }

    @Nullable
    public static UUID getLinkedPlayerId(ItemStack stack) {
        if (!hasLink(stack) || !stack.getTagCompound().hasKey(LINK, NBT.TAG_COMPOUND)) {
            return null;
        }
        NBTTagCompound link = stack.getTagCompound().getCompoundTag(LINK);
        if (!link.hasKey(PLAYER_ID + "Most", NBT.TAG_LONG) || !link.hasKey(PLAYER_ID + "Least", NBT.TAG_LONG)) {
            return null;
        }
        UUID id = link.getUniqueId(PLAYER_ID);
        return id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0 ? null : id;
    }

    public static String getLinkedPlayerName(ItemStack stack) {
        return hasLink(stack) ? stack.getTagCompound().getCompoundTag(LINK).getString(PLAYER_NAME) : "";
    }

    public static String playerName(EntityPlayer player) {
        String displayName = player.getDisplayNameString();
        return displayName == null || displayName.isEmpty() ? player.getName() : displayName;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack stack) {
        return getLinkedPlayerId(stack) != null || super.hasEffect(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        String name = ItemNBTUtil.getBoundSpiritName(stack);
        if (!name.isEmpty()) {
            tooltip.add(I18n.format("item.occultism.bound_spirit.tooltip", ItemNBTUtil.formatSpiritName(name)));
        }
        UUID linkedId = getLinkedPlayerId(stack);
        if (linkedId != null) {
            String player = getLinkedPlayerName(stack);
            tooltip.add(I18n.format("item.occultism.ender_satchel.tooltip_linked", player.isEmpty() ? linkedId.toString() : player));
        } else if (hasLink(stack)) {
            tooltip.add(I18n.format("item.occultism.ender_satchel.invalid"));
        }
    }
}
