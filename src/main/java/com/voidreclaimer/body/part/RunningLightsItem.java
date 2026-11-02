package com.voidreclaimer.body.part;

import com.voidreclaimer.api.body.LightPattern;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Running Lights: a cosmetic module that blinks the body's accent lights. Used in the hand, they go on to their next pattern. */
public class RunningLightsItem extends ModuleItem {
    public RunningLightsItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        LightPattern pattern = stack.get(ModDataComponents.LIGHT_PATTERN.get());
        if (pattern == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) {
            LightPattern next = pattern.next();
            stack.set(ModDataComponents.LIGHT_PATTERN.get(), next);
            player.displayClientMessage(name(next), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        LightPattern pattern = stack.get(ModDataComponents.LIGHT_PATTERN.get());
        if (pattern != null) {
            tooltip.add(name(pattern).withStyle(ChatFormatting.GRAY));
        }
    }

    private static net.minecraft.network.chat.MutableComponent name(LightPattern pattern) {
        return Component.translatable("tooltip.void_reclaimer.module.light_pattern", Component.translatable("light_pattern.void_reclaimer." + pattern.name()));
    }
}
