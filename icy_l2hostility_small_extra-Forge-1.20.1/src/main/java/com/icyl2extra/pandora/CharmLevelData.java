package com.icyl2extra.pandora;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import dev.xkmc.curseofpandora.content.pandora.AttributeItem;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** 宝珠等级 NBT 工具：读取等级、倍率并构建按等级缩放的属性 Multimap。 */
public final class CharmLevelData {

    /** 等级 NBT 键：0=I，1=II，2=III */
    public static final String NBT_KEY = "CharmLevel";

    /** 无 NBT 或非法值时返回 0 */
    public static int getLevel(ItemStack stack) {
        if (stack == null || !stack.hasTag()) {
            return 0;
        }
        return Math.max(0, stack.getTag().getInt(NBT_KEY));
    }

    /** II/III 级取 tier1/tier2；更高等级等比外推：mult(n)=tier2×(tier2/tier1)^(n-2) */
    public static double getMultiplier(int level) {
        if (level <= 0) {
            return 1.0d;
        }
        double tier1 = PandoraCharmConfig.TIER1_MULTIPLIER.get();
        double tier2 = PandoraCharmConfig.TIER2_MULTIPLIER.get();
        if (level == 1) {
            return tier1;
        }
        if (level == 2) {
            return tier2;
        }
        return tier2 * Math.pow(tier2 / tier1, level - 2);
    }

    /** 罗马数字等级后缀（含前导空格），超过表长回退为 Lv.N */
    private static final String[] ROMAN = {
            "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII"
    };

    public static String levelSuffix(int level) {
        if (level <= 0) {
            return "";
        }
        if (level < ROMAN.length) {
            return " " + ROMAN[level];
        }
        return " Lv." + level;
    }

    public static Multimap<Attribute, AttributeModifier> buildScaled(
            AttributeItem.AttributeEntry[] entries, UUID uuid, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> ans = LinkedHashMultimap.create();
        double multiplier = getMultiplier(getLevel(stack));
        for (AttributeItem.AttributeEntry entry : entries) {
            double scaledValue = entry.val().getAsDouble() * multiplier;
            ans.put(entry.attr().get(),
                    new AttributeModifier(uuid, entry.name(), scaledValue, entry.op()));
        }
        return ans;
    }

    private CharmLevelData() {
    }
}
