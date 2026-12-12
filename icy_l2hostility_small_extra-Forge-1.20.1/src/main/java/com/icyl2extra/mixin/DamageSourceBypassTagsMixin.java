package com.icyl2extra.mixin;

import com.icyl2extra.event.BypassAccessoryHandler;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 穿透饰品：HEAD 注入 DamageSource.is(TagKey)，命中穿甲/穿魔防相关标签时直接返回 true。 */
// EFFECTS/RESISTANCE/ENCHANTMENTS：物理侧压制摄魂减伤、抗性与保护，魔法侧穿透破魔减伤
// 直接构造的伤害源（弹射物/铁魔法）未重写 is，标签层注入同样覆盖
@Mixin(DamageSource.class)
public abstract class DamageSourceBypassTagsMixin {

    @Inject(method = "is(Lnet/minecraft/tags/TagKey;)Z", at = @At("HEAD"), cancellable = true)
    private void icy$accessoryBypassDamageTags(TagKey<DamageType> tag, CallbackInfoReturnable<Boolean> cir) {
        DamageSource self = (DamageSource) (Object) this;
        if (tag == DamageTypeTags.BYPASSES_ARMOR) {
            if (BypassAccessoryHandler.wearsBeyondPhysics(self)) {
                cir.setReturnValue(true);
            }
        } else if (tag == DamageTypeTags.BYPASSES_EFFECTS
                || tag == DamageTypeTags.BYPASSES_RESISTANCE
                || tag == DamageTypeTags.BYPASSES_ENCHANTMENTS) {
            if (BypassAccessoryHandler.wearsSealedMagic(self)
                    || BypassAccessoryHandler.wearsBeyondPhysics(self)) {
                cir.setReturnValue(true);
            }
        }
    }
}
