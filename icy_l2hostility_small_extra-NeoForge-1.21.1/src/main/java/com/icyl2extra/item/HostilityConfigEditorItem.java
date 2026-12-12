package com.icyl2extra.item;

import com.icyl2extra.client.ClientEditorHook;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** 恶意配置编辑器：右键直接打开游戏内可视化数据包编辑器。 */
public class HostilityConfigEditorItem extends Item {

    private static final String KEY = "item.icy_l2hostility_small_extra.hostility_config_editor";

    public HostilityConfigEditorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ClientEditorHook.openEditor();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("『 ").withStyle(ChatFormatting.DARK_PURPLE)
                .append(Component.translatable(KEY + ".title").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                .append(Component.literal(" 』").withStyle(ChatFormatting.DARK_PURPLE)));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable(KEY + ".desc1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(KEY + ".desc2").withStyle(ChatFormatting.GRAY));
    }
}
