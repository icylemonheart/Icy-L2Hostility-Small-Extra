package com.icyl2extra.util;

import dev.xkmc.l2hostility.content.item.wand.TraitAdderWand;
import dev.xkmc.l2hostility.content.traits.base.MobTrait;
import dev.xkmc.l2hostility.init.registrate.LHTraits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** 词条配置手杖的手持判定与词条循环切换（客户端预测与服务端权威共用） */
public final class WandScroll {

    private WandScroll() {
    }

    public static ItemStack getHeldWand(LivingEntity entity) {
        ItemStack main = entity.getMainHandItem();
        if (main.getItem() instanceof TraitAdderWand) return main;
        ItemStack off = entity.getOffhandItem();
        if (off.getItem() instanceof TraitAdderWand) return off;
        return ItemStack.EMPTY;
    }

    public static List<MobTrait> traits() {
        List<MobTrait> list = new ArrayList<>();
        for (MobTrait trait : LHTraits.TRAITS.get()) {
            list.add(trait);
        }
        return list;
    }

    /** 按 delta 循环切换手杖上的词条，返回切换后的词条（无可用词条时返回 null） */
    public static MobTrait cycle(ItemStack stack, int delta) {
        List<MobTrait> list = traits();
        if (list.isEmpty()) return null;
        int index = list.indexOf(TraitAdderWand.get(stack));
        if (index < 0) index = 0;
        MobTrait next = list.get(Math.floorMod(index + delta, list.size()));
        TraitAdderWand.set(stack, next);
        return next;
    }
}
