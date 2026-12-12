package com.icyl2extra.util;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;

/**
 * 分裂抑制附魔允许附着的物品判定：仅限"武器"，排除方块等无关物品。
 * 原版武器体系 + TACZ 枪械（反射识别，不硬依赖）+ 主手攻击伤害属性。
 */
public final class SplitSuppressTargets {

    /** TACZ 枪械接口；未安装 TACZ 时为 null */
    private static final Class<?> TACZ_IGUN;

    static {
        Class<?> c = null;
        try {
            c = Class.forName("com.tacz.guns.api.item.IGun");
        } catch (ClassNotFoundException e) {
            c = null;
        }
        TACZ_IGUN = c;
    }

    private SplitSuppressTargets() {
    }

    public static boolean isWeapon(ItemStack stack) {
        Item item = stack.getItem();
        // 方块一律排除
        if (item instanceof BlockItem) return false;
        // 剑/斧/镐/铲/锄及继承 TieredItem 的模组近战武器
        if (item instanceof TieredItem) return true;
        // 原版远程武器
        if (item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem) {
            return true;
        }
        // TACZ 枪械
        if (TACZ_IGUN != null && TACZ_IGUN.isInstance(item)) return true;
        // 兜底：作者把它当主手近战武器（注册了攻击伤害属性修饰符）
        var modifiers = item.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND)
                .get(Attributes.ATTACK_DAMAGE);
        return modifiers != null && !modifiers.isEmpty();
    }
}
