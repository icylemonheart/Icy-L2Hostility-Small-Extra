package com.icyl2extra.event;

import com.icyl2extra.IcyL2HostilitySmallExtra;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;

/**
 * 空间封锁：取消附近玩家佩戴饰品时怪物的末影传送事件。
 * 反制 L2Hostility 传送词条（tick 追踪传送 + 受击闪避传送均经 EnderEntity 事件）。
 * 不影响原版末影人（不走 EnderEntity 事件）与玩家珍珠（走 ChorusFruit 事件）。
 */
@EventBusSubscriber(modid = IcyL2HostilitySmallExtra.MODID)
public class TeleportCancelHandler {

    private static final double RANGE = 48.0;

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob mob)) return;
        for (Player p : mob.level().players()) {
            if (p.distanceToSqr(mob) <= RANGE * RANGE
                    && BypassAccessoryHandler.wearsSpaceLock(p)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
