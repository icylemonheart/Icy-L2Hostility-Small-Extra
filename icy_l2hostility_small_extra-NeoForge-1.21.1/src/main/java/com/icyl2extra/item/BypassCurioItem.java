package com.icyl2extra.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** 穿透类饰品的共用基类：ICurioItem 能力与常驻附魔光效。 */
public abstract class BypassCurioItem extends Item implements ICurioItem {

    public BypassCurioItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        return true;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
