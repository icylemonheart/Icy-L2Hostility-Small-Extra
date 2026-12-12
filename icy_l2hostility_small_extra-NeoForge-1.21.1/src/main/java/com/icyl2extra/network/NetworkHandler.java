package com.icyl2extra.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 网络包注册（由主类构造器挂到 MOD 事件总线） */
public final class NetworkHandler {

    private NetworkHandler() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                ScrollSelectPayload.TYPE,
                ScrollSelectPayload.STREAM_CODEC,
                ScrollSelectPayload::handle);
        registrar.playToServer(
                ApplyHostilityConfigPayload.TYPE,
                ApplyHostilityConfigPayload.STREAM_CODEC,
                ApplyHostilityConfigPayload::handle);
        registrar.playToServer(
                TraitWandScrollPayload.TYPE,
                TraitWandScrollPayload.STREAM_CODEC,
                TraitWandScrollPayload::handle);
    }
}
