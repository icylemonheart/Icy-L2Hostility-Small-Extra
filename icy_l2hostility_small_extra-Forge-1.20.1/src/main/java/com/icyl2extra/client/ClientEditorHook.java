package com.icyl2extra.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 仅客户端的界面打开入口，供通用物品代码调用。 */
@OnlyIn(Dist.CLIENT)
public final class ClientEditorHook {

    private ClientEditorHook() {
    }

    public static void openEditor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        mc.setScreen(new HostilityConfigScreen());
    }
}
