package com.icyl2extra.pandora;

import com.icyl2extra.IcyL2HostilitySmallExtra;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** 在宝珠物品名后追加等级后缀；经 attribute_charms 标签判定，未装潘多拉时标签为空、自然不生效。 */
@EventBusSubscriber(modid = IcyL2HostilitySmallExtra.MODID)
public final class CharmLevelTooltipHandler {

    private static final TagKey<Item> ATTRIBUTE_CHARMS = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curseofpandora", "attribute_charms"));

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getToolTip().isEmpty() || !event.getItemStack().is(ATTRIBUTE_CHARMS)) {
            return;
        }

        String suffix = CharmLevelData.levelSuffix(CharmLevelData.getLevel(event.getItemStack()));
        if (suffix.isEmpty()) {
            return;
        }

        Component name = event.getToolTip().get(0);
        MutableComponent updated = name.copy()
                .append(Component.literal(suffix).withStyle(ChatFormatting.GOLD));
        event.getToolTip().set(0, updated);
    }

    private CharmLevelTooltipHandler() {
    }
}
