package com.icyl2extra.client;

import com.icyl2extra.IcyL2HostilitySmallExtra;
import com.icyl2extra.network.NetworkHandler;
import com.icyl2extra.network.TraitWandScrollPacket;
import com.icyl2extra.util.CharmInteractions;
import com.icyl2extra.util.WandScroll;
import dev.xkmc.l2hostility.content.item.wand.TraitAdderWand;
import dev.xkmc.l2hostility.content.traits.base.MobTrait;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** 客户端：手持词条配置手杖按住 Shift 时滚轮切换词条 + 屏幕中央显示当前选择 */
@Mod.EventBusSubscriber(modid = IcyL2HostilitySmallExtra.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TraitWandClientEvents {

    /** 切换后即使松开 Shift，列表仍持续显示的 tick 数 */
    private static final int DISPLAY_TICKS = 20;
    private static long showUntilTick = -1;

    private static void pulseDisplay() {
        if (Minecraft.getInstance().level != null) {
            showUntilTick = Minecraft.getInstance().level.getGameTime() + DISPLAY_TICKS;
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        if (!mc.player.isShiftKeyDown()) return;
        // 宝珠优先：同时持有时交给宝珠处理，避免一次滚轮触发两套切换
        if (!CharmInteractions.getHeldCharm(mc.player).isEmpty()) return;
        ItemStack wand = WandScroll.getHeldWand(mc.player);
        if (wand.isEmpty()) return;
        int delta = event.getScrollDelta() > 0 ? 1 : -1;
        WandScroll.cycle(wand, delta);
        NetworkHandler.CHANNEL.sendToServer(new TraitWandScrollPacket(delta));
        pulseDisplay();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderHud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        boolean active = mc.player.isShiftKeyDown() || mc.level.getGameTime() < showUntilTick;
        if (!active) return;
        ItemStack wand = WandScroll.getHeldWand(mc.player);
        if (wand.isEmpty()) return;

        List<MobTrait> list = WandScroll.traits();
        int size = list.size();
        if (size == 0) return;
        int sel = list.indexOf(TraitAdderWand.get(wand));
        if (sel < 0) sel = 0;

        var font = mc.font;
        GuiGraphics gg = event.getGuiGraphics();
        int centerX = mc.getWindow().getGuiScaledWidth() / 2;
        int centerY = mc.getWindow().getGuiScaledHeight() / 2 - 24;
        int rowH = 17;
        int radius = Math.min(2, size - 1);
        int iconX = centerX - 100;
        int textX = iconX + 20;

        for (int off = -radius; off <= radius; off++) {
            int idx = Math.floorMod(sel + off, size);
            MobTrait trait = list.get(idx);
            ItemStack icon = new ItemStack(trait.asItem());
            int rowY = centerY + off * rowH;
            boolean current = off == 0;
            int distance = Math.abs(off);
            int nameColor = current ? 0xFFFFFFFF : distance == 1 ? 0xFFB5B5B5 : 0xFF777777;
            int indexColor = current ? 0xFFFF55 : nameColor;

            if (current) {
                gg.fill(iconX - 6, rowY - 3, centerX + 112, rowY + 15, 0x90000000);
            }

            if (!icon.isEmpty()) {
                gg.renderItem(icon, iconX, rowY - 2);
                if (current) {
                    gg.renderItemDecorations(font, icon, iconX, rowY - 2);
                }
            }

            String idxStr = (idx + 1) + "/" + size + "  ";
            gg.drawString(font, idxStr, textX, rowY + 3, indexColor);
            gg.drawString(font, trait.getDesc(), textX + font.width(idxStr), rowY + 3, nameColor);
        }
    }

    /** 手杖 tooltip 补充滚轮切换提示 */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof TraitAdderWand)) return;
        event.getToolTip().add(Component.translatable(
                        "tooltip.icy_l2hostility_small_extra.wand.usage")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
