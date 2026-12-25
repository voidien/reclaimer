package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.flight.FlightSneakUse;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * The Stencil (the owner's answer n1225d-marks-how, "Both.", 2026-12-25): a click paints the marking its holder picked on the marking wheel
 * ({@link MarkingChoice}) into a side of a whole hull plate, where the {@link MarkingItem} lays a sheet on any block. A sneaking click wipes the side.
 * It costs nothing and is never used up.
 *
 * <p>It acts before the block's own use, as the {@link PlateCarverItem} does: a sneaking click and a plain one then go the same way.
 */
public final class StencilItem extends Item {
    public StencilItem(Properties properties) {
        super(properties);
    }

    /** Whether a click of {@code player} at {@code pos} would paint or wipe there. */
    public static boolean takes(Player player, BlockPos pos) {
        return StenciledPlateBlock.painted(player.level().getBlockState(pos)) != null && MayBuild.at(player, player.level(), pos);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !takes(player, pos)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Direction facing = context.getClickedFace();
            if (FlightSneakUse.sneaking(player)) {
                if (StenciledPlateBlock.wipe(level, pos, facing)) {
                    level.playSound(null, pos, SoundEvents.BRUSH_GENERIC, SoundSource.BLOCKS, 1.0F, 1.0F);
                } else {
                    say(player, Component.translatable("message.void_reclaimer.stencil.nothing"));
                }
            } else if (StenciledPlateBlock.paint(level, pos, facing, MarkingChoice.of(player), context.getHorizontalDirection())) {
                level.playSound(null, pos, SoundEvents.INK_SAC_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Anything that is no whole hull plate and does nothing else at a click: says so, and never on to the other hand. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        if (player != null && StenciledPlateBlock.painted(context.getLevel().getBlockState(pos)) == null) {
            say(player, Component.translatable("message.void_reclaimer.stencil.not_this", context.getLevel().getBlockState(pos).getBlock().getName()));
        }
        return InteractionResult.FAIL;
    }

    private static void say(Player player, Component what) {
        if (player instanceof ServerPlayer) {
            player.displayClientMessage(what, true);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.void_reclaimer.stencil").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.stencil.wipe").withStyle(ChatFormatting.GRAY));
        lines.add(MarkingItem.pickedLine());
    }
}
