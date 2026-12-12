package com.icyl2extra.mixin;

import com.icyl2extra.hostility.HostilityOverrides;
import com.mojang.logging.LogUtils;
import dev.xkmc.l2hostility.content.config.EntityConfig;
import dev.xkmc.l2hostility.init.L2Hostility;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * l2library 会把各数据包文件的实体配置按 {@code HashMap<ResourceLocation, EntityConfig>} 的迭代顺序
 * 依次 addAll 进 {@code list}，随后 postMerge 按顺序写入缓存、后者覆盖前者。也就是说数据包里的单实体
 * 配置能否覆盖莱特兰内置配置完全取决于哈希顺序（实测凋灵生效、监守者被内置 bosses.json 顶掉）。
 *
 * <p>这里在 postMerge 开头把本模组生成的配置再追加到 list 末尾，使它们必定最后写入缓存。
 */
@Mixin(value = EntityConfig.class, remap = false)
public abstract class EntityConfigOverrideMixin {

    private static final Logger LOGGER = LogUtils.getLogger();

    @Inject(method = "postMerge", at = @At("HEAD"), remap = false)
    private void icy$appendOverrides(CallbackInfo ci) {
        try {
            EntityConfig self = (EntityConfig) (Object) this;
            for (ResourceLocation key : HostilityOverrides.overrideKeys()) {
                EntityConfig ours = L2Hostility.ENTITY.getEntry(key);
                if (ours == null || ours == self) continue;
                for (EntityConfig.Config cfg : ours.list) {
                    self.put(cfg);
                }
            }
        } catch (Throwable e) {
            LOGGER.warn("追加莱特兰实体配置覆盖失败", e);
        }
    }
}
