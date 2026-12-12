package com.icyl2extra.network;

import com.icyl2extra.util.WandScroll;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 滚轮切换词条配置手杖当前选中的词条，delta 为循环位移（通常 ±1） */
public class TraitWandScrollPacket {

    private final int delta;

    public TraitWandScrollPacket(int delta) {
        this.delta = delta;
    }

    public TraitWandScrollPacket(FriendlyByteBuf buf) {
        this.delta = buf.readVarInt();
    }

    public static TraitWandScrollPacket decode(FriendlyByteBuf buf) {
        return new TraitWandScrollPacket(buf);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(delta);
    }

    public static void handle(TraitWandScrollPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            ItemStack stack = WandScroll.getHeldWand(player);
            if (stack.isEmpty()) return;
            WandScroll.cycle(stack, msg.delta);
        });
        context.setPacketHandled(true);
    }
}
