package com.voidreclaimer.hull;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What a click with a Marking in hand would paint and where, for the outline ({@code client/render/MarkingGhost}; the owner's answer
 * n1225h-idea-marking-outline, 2026-12-25): asked of the same rules as the click itself, so the two cannot part. {@code ring} is its place in the landing
 * circle it would make.
 */
public record NextMarking(BlockPos pos, BlockState state, Marking marking, DyeColor color, MarkRing ring) {
    /** Null when the click would paint nothing. */
    @Nullable
    public static NextMarking of(Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof MarkingItem) || !player.mayBuild()) {
            return null;
        }
        Level level = player.level();
        Marking picked = MarkingChoice.of(player);
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!player.isSecondaryUseActive() && state.getBlock() instanceof MarkingBlock && level.getBlockEntity(pos) instanceof MarkingBlockEntity there && there.marking() != picked) {
            return at(level, pos, MarkingBlock.over(state, level, new UseOnContext(player, hand, hit), picked), picked, there.colorAs(picked));
        }
        NextPlaced next = NextPlaced.of(new BlockPlaceContext(player, hand, stack, hit));
        return next == null ? null : at(level, next.pos(), next.state(), picked, picked.plain());
    }

    private static NextMarking at(Level level, BlockPos pos, BlockState state, Marking marking, DyeColor color) {
        MarkRing ring = marking == Marking.LANDING_CIRCLE ? MarkingBlockEntity.wouldJoin(level, pos, state) : null;
        return new NextMarking(pos.immutable(), state, marking, color, ring == null ? MarkRing.ALONE : ring);
    }
}
