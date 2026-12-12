package com.icyl2extra.network;

import com.icyl2extra.hostility.HostilityOverrides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端提交编辑器文本，服务端写盘、重新生成数据包并重载 */
public class ApplyHostilityConfigPacket {

    private final String text;

    public ApplyHostilityConfigPacket(String text) {
        this.text = text;
    }

    public ApplyHostilityConfigPacket(FriendlyByteBuf buf) {
        this.text = buf.readUtf(262144);
    }

    public static ApplyHostilityConfigPacket decode(FriendlyByteBuf buf) {
        return new ApplyHostilityConfigPacket(buf);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(text, 262144);
    }

    public static void handle(ApplyHostilityConfigPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            MinecraftServer server = player.server;
            if (!server.isSingleplayerOwner(player.getGameProfile())) {
                player.sendSystemMessage(Component.literal("仅单人游戏或局域网主机可应用该配置")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            HostilityOverrides.applyTextAndReload(server, msg.text);
            player.sendSystemMessage(Component.literal("莱特兰恶意配置已生成并重载")
                    .withStyle(ChatFormatting.GREEN));
        });
        context.setPacketHandled(true);
    }
}
