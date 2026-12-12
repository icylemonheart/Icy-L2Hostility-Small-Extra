package com.icyl2extra;

import com.icyl2extra.config.HostilityInteractionConfig;
import com.icyl2extra.item.ModCreativeTabs;
import com.icyl2extra.item.ModItems;
import com.icyl2extra.network.NetworkHandler;
import com.icyl2extra.pandora.ModRecipes;
import com.icyl2extra.pandora.PandoraCharmConfig;
import com.icyl2extra.hostility.HostilityOverrides;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * Icy L2Hostility Small Extra —— L2Hostility 小型扩展饰品模组。
 *
 * 凌于物理之上（beyond_physics）：物理伤害无视护甲与一切物理防御。
 * 魔于封印之下（sealed_magic）：魔法/元素伤害无视一切魔法防御。
 *
 * 前置：icy_lib、L2Hostility、Curios。
 */
@Mod(IcyL2HostilitySmallExtra.MODID)
public class IcyL2HostilitySmallExtra {

    public static final String MODID = "icy_l2hostility_small_extra";

    public IcyL2HostilitySmallExtra(IEventBus bus, ModContainer modContainer) {
        ModItems.ITEMS.register(bus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(bus);
        ModRecipes.RECIPE_SERIALIZERS.register(bus);

        bus.addListener(NetworkHandler::register);
        bus.addListener(HostilityOverrides::onAddPackFinders);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HostilityOverrides::onServerStarted);
        HostilityOverrides.init();

        modContainer.registerConfig(ModConfig.Type.COMMON,
                HostilityInteractionConfig.SPEC,
                "icy/icy_l2hostility_small_extra-common.toml");

        modContainer.registerConfig(ModConfig.Type.COMMON,
                PandoraCharmConfig.SPEC,
                "icy/icy_pandora_charm-common.toml");
    }
}
