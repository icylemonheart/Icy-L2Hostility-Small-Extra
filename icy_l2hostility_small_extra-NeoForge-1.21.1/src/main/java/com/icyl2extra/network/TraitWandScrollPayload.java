package com.icyl2extra.network;

import com.icyl2extra.IcyL2HostilitySmallExtra;
import com.icyl2extra.util.WandScroll;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 滚轮切换词条配置手杖当前选中的词条，delta 为循环位移（通常 ±1） */
public record TraitWandScrollPayload(int delta) implements CustomPacketPayload {

    public static final Type<TraitWandScrollPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(IcyL2HostilitySmallExtra.MODID, "trait_wand_scroll"));

    public static final StreamCodec<FriendlyByteBuf, TraitWandScrollPayload> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeVarInt(packet.delta),
            buf -> new TraitWandScrollPayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TraitWandScrollPayload packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                ItemStack stack = WandScroll.getHeldWand(player);
                if (stack.isEmpty()) return;
                WandScroll.cycle(stack, packet.delta);
            }
        });
    }
}
