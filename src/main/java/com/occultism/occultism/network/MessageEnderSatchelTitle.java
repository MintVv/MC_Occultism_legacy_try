package com.occultism.occultism.network;

import com.occultism.occultism.container.ContainerEnderSatchel;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;

public class MessageEnderSatchelTitle implements IMessage {
    private int windowId;
    private String ownerName;

    public MessageEnderSatchelTitle() { }

    public MessageEnderSatchelTitle(int windowId, String ownerName) {
        this.windowId = windowId;
        this.ownerName = ownerName;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.windowId);
        ByteBufUtils.writeUTF8String(buf, this.ownerName);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.windowId = buf.readInt();
        this.ownerName = ByteBufUtils.readUTF8String(buf);
    }

    public void applyToClient(EntityPlayer player) {
        if (player != null && player.world.isRemote && player.openContainer instanceof ContainerEnderSatchel container
                && container.windowId == this.windowId) {
            container.setClientOwnerName(this.ownerName);
        }
    }

    public static class Handler implements IMessageHandler<MessageEnderSatchelTitle, IMessage> {
        @Override
        public IMessage onMessage(MessageEnderSatchelTitle message, MessageContext ctx) {
            if (ctx.side == Side.CLIENT) {
                Minecraft.getMinecraft().addScheduledTask(() -> message.applyToClient(Minecraft.getMinecraft().player));
            }
            return null;
        }
    }
}
