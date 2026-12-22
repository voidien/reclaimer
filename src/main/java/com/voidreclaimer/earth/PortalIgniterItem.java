package com.voidreclaimer.earth;

import com.voidreclaimer.registry.DescribedItem;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Right-click a frame block to light the Atmospheric Portal it encloses. Used up by lighting (not in creative); says why when a frame does not light. */
public class PortalIgniterItem extends Item {
    public PortalIgniterItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.describe(this, tooltip);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!level.getBlockState(context.getClickedPos()).is(ModBlocks.PORTAL_FRAMES)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!AtmosphericPortals.tryLight(level, context.getClickedPos())) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(why(level, context.getClickedPos()), true);
            }
            return InteractionResult.FAIL;
        }
        level.playSound(null, context.getClickedPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.8f);
        context.getItemInHand().consume(1, context.getPlayer());
        return InteractionResult.CONSUME;
    }

    /** What the igniter says when the frame {@code clicked} belongs to does not light: for one with something inside, which block and where. */
    public static Component why(Level level, BlockPos clicked) {
        PortalShape.Problem problem = AtmosphericPortals.problem(level, clicked);
        BlockPos at = problem == PortalShape.Problem.BLOCKED ? AtmosphericPortals.blocker(level, clicked).orElse(null) : null;
        return at == null ? why(problem) : Component.translatable("message.void_reclaimer.portal.frame.blocked_by",
                level.getBlockState(at).getBlock().getName(), at.getX(), at.getY(), at.getZ());
    }

    /** What the igniter says of {@code problem} (UI 6.5b). */
    public static Component why(PortalShape.Problem problem) {
        String key = "message.void_reclaimer.portal.frame." + problem.name().toLowerCase(Locale.ROOT);
        return switch (problem) {
            case TOO_SMALL -> Component.translatable(key, PortalShape.MIN_WIDTH, PortalShape.MIN_HEIGHT);
            case TOO_BIG -> Component.translatable(key, PortalShape.MAX_SIZE, PortalShape.MAX_SIZE);
            case OPEN, BLOCKED -> Component.translatable(key);
        };
    }
}
