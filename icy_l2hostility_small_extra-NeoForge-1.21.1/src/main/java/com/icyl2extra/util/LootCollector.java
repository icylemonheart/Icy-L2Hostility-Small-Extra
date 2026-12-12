package com.icyl2extra.util;

import com.icyl2extra.config.HostilityInteractionConfig;
import dev.xkmc.l2core.capability.attachment.GeneralCapabilityHolder;
import dev.xkmc.l2hostility.compat.curios.CurioCompat;
import dev.xkmc.l2hostility.content.capability.mob.MobTraitCap;
import dev.xkmc.l2hostility.init.data.LHConfig;
import dev.xkmc.l2hostility.init.registrate.LHMiscs;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

/**
 * TraitLootModifier.doApply 的收集逻辑（HEAD 快照 / RETURN diff）。
 * 勿放 mixin 包内——Mixin 禁止注入代码直接引用同包普通类。
 */
public final class LootCollector {

    private LootCollector() {
    }

    private static final ThreadLocal<List<ItemStack>> SNAPSHOT = new ThreadLocal<>();

    /** 按注册名查尼德霍格之欲，避免直接引用 Registrate ItemEntry */
    private static Item nidhoggur;

    public static void snapshot(ObjectArrayList<ItemStack> generatedLoot) {
        SNAPSHOT.set(new ArrayList<>(generatedLoot));
    }

    public static void collect(LootContext context, ObjectArrayList<ItemStack> after) {
        List<ItemStack> before = SNAPSHOT.get();
        SNAPSHOT.remove();
        if (before == null) return;
        doCollect(context, before, after);
    }

    @SuppressWarnings("unchecked")
    private static void doCollect(LootContext context, List<ItemStack> before, ObjectArrayList<ItemStack> after) {
        if (!HostilityInteractionConfig.COLLECT_LOOT_INTO_CHARM.get()) return;

        // 与执行前快照逐项抵消，剩余即本次新增奖励
        List<ItemStack> added = new ArrayList<>(after);
        for (ItemStack original : before) {
            Iterator<ItemStack> it = added.iterator();
            while (it.hasNext()) {
                if (ItemStack.isSameItemSameComponents(original, it.next())) {
                    it.remove();
                    break;
                }
            }
        }
        if (added.isEmpty()) return;

        Object killer = context.getParamOrNull(LootContextParams.ATTACKING_ENTITY);
        if (!(killer instanceof Player player)) return;
        List<ItemStack> charms = CharmStorage.findEquippedCharms(player);
        if (charms.isEmpty()) return;

        HolderLookup.Provider registries = context.getLevel().registryAccess();
        int multiplier = nidhoggurMultiplier(context, player);
        for (ItemStack loot0 : added) {
            ItemStack loot = loot0.copy();
            if (multiplier > 1) {
                int n = loot.getCount() * multiplier;
                if (LHConfig.SERVER.nidhoggurCapAtItemMaxStack.get()) {
                    n = Math.min(n, loot.getMaxStackSize());
                }
                loot.setCount(n);
            }
            CharmStorage.routeLoot(charms, loot, registries);
        }
        CharmStorage.commitEquipped(player);
        after.removeAll(added);
    }

    /**
     * 复刻 MobEvents.onMobDrop 的尼德霍格倍率：
     * 1 + floor(系数×等级)，小数部分概率 +1；未佩戴为 1。
     */
    @SuppressWarnings("unchecked")
    private static int nidhoggurMultiplier(LootContext context, Player player) {
        Item item = getNidhoggur();
        if (item == Items.AIR || !CurioCompat.hasItemInCurio(player, item)) return 1;
        Object victim = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (!(victim instanceof LivingEntity living)) return 1;
        GeneralCapabilityHolder<LivingEntity, MobTraitCap> holder =
                (GeneralCapabilityHolder<LivingEntity, MobTraitCap>)
                        (GeneralCapabilityHolder<?, ?>) LHMiscs.MOB.type();
        Optional<MobTraitCap> opt = holder.getExisting(living);
        if (opt.isEmpty()) return 1;
        double extra = LHConfig.SERVER.nidhoggurDropFactor.get() * opt.get().getLevel();
        int mult = (int) Math.floor(extra);
        if (context.getRandom().nextDouble() < extra - mult) mult++;
        return mult + 1;
    }

    private static Item getNidhoggur() {
        if (nidhoggur == null) {
            nidhoggur = BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("l2hostility", "greed_of_nidhoggur"));
        }
        return nidhoggur;
    }
}
