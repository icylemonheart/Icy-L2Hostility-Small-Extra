package com.icyl2extra.network;

import com.icyl2extra.IcyL2HostilitySmallExtra;
import com.icyl2extra.hostility.HostilityOverrides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ApplyHostilityConfigPayload(String text) implements CustomPacketPayload {

    public static final Type<ApplyHostilityConfigPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(IcyL2HostilitySmallExtra.MODID, "apply_hostility_config"));

    public static final StreamCodec<FriendlyByteBuf, ApplyHostilityConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> buf.writeUtf(packet.text(), 262144),
            buf -> new ApplyHostilityConfigPayload(buf.readUtf(262144)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ApplyHostilityConfigPayload packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            MinecraftServer server = player.server;
            if (!server.isSingleplayerOwner(player.getGameProfile())) {
                player.sendSystemMessage(Component.literal("仅单人游戏或局域网主机可应用该配置")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            HostilityOverrides.applyTextAndReload(server, packet.text());
            player.sendSystemMessage(Component.literal("莱特兰恶意配置已生成并重载")
                    .withStyle(ChatFormatting.GREEN));
        });
    }
}
