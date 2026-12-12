package com.icyl2extra.mixin;

import com.icyl2extra.util.SplitSuppressTargets;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 分裂抑制：放开附魔附着限制。
 * 原附魔类别为 WEAPON（仅剑/斧），扩展到其他模组的武器（枪械/远程武器等），
 * 但仅限武器类物品（方块等无关物品仍返回 false，保持原版判定）。
 */
@Mixin(Enchantment.class)
public abstract class EnchantmentCanEnchantMixin {

    private static final ResourceLocation SPLIT_SUPPRESSOR_ID =
            new ResourceLocation("l2hostility", "split_suppressor");

    @Inject(method = "canEnchant(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void icy$splitSuppressCanEnchantWeapon(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        ResourceLocation id = ForgeRegistries.ENCHANTMENTS.getKey((Enchantment) (Object) this);
        if (SPLIT_SUPPRESSOR_ID.equals(id) && SplitSuppressTargets.isWeapon(stack)) {
            cir.setReturnValue(true);
        }
    }
}
