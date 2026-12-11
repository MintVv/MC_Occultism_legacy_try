package com.occultism.occultism.network;

import java.util.Map;
import java.util.WeakHashMap;

import com.occultism.occultism.item.ItemSatchel;
import com.occultism.occultism.ritual.PentacleDefinition;
import com.occultism.occultism.ritual.PentacleDetector;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class MessageSatchelPreview implements IMessage {
    private static final Map<EntityPlayer, Pending> PENDING = new WeakHashMap<>();
    private record Pending(int dimension, long tick, ItemStack bag, MessageSatchelPreview preview) {}

    private int pattern;
    private BlockPos center;
    private BlockPos target;

    public MessageSatchelPreview() {}

    public MessageSatchelPreview(PentacleDefinition definition, BlockPos center, BlockPos target) {
        this.pattern = PentacleDetector.getDefinitions().indexOf(definition);
        this.center = center;
        this.target = target;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(this.pattern).writeLong(this.center.toLong()).writeLong(this.target.toLong());
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.pattern = buf.readUnsignedByte();
        this.center = BlockPos.fromLong(buf.readLong());
        this.target = BlockPos.fromLong(buf.readLong());
    }

    public void remember(EntityPlayer player) {
        PENDING.remove(player);
        ItemStack bag = player.getHeldItemMainhand();
        if (this.pattern < PentacleDetector.getDefinitions().size() && this.pattern >= 0 && ItemSatchel.isRitualSatchel(bag)
                && !player.isSpectator() && player.getDistanceSq(this.target) <= 64.0D) {
            PENDING.put(player, new Pending(player.dimension, player.world.getTotalWorldTime(), bag, this));
        }
    }

    public static boolean use(EntityPlayer player, BlockPos target) {
        Pending pending = PENDING.remove(player);
        if (pending == null || pending.dimension != player.dimension || pending.bag != player.getHeldItemMainhand()
                || player.world.getTotalWorldTime() - pending.tick > 5 || !target.equals(pending.preview.target)) {
            return false;
        }
        MessageSatchelPreview preview = pending.preview;
        ItemSatchel.build(player, PentacleDetector.getDefinitions().get(preview.pattern), preview.center, target);
        return true;
    }

    public static class Handler implements IMessageHandler<MessageSatchelPreview, IMessage> {
        @Override
        public IMessage onMessage(MessageSatchelPreview message, MessageContext context) {
            var player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> message.remember(player));
            return null;
        }
    }
}
