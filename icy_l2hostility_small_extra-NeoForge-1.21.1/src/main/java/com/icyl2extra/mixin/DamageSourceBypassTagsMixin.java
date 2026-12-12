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

/**
 * 穿透饰品的伤害源标签穿透：
 * 凌于物理之上（物理伤害）—— BYPASSES_ARMOR 穿护甲/韧性；BYPASSES_EFFECTS/RESISTANCE/ENCHANTMENTS
 *   使「摄魂」词条物理减伤、抗性药水/保护附魔均不生效；
 * 魔于封印之下（魔法/元素伤害）—— 魔法三标签返回 true，穿透「破魔」词条魔法减伤。
 * 直接构造的伤害源（弹射物/铁魔法等）同样生效：其未重写 is(TagKey)。
 */
@Mixin(value = DamageSource.class, remap = false)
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
