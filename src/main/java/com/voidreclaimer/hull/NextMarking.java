package com.voidreclaimer.hull;

import com.voidreclaimer.flight.FlightSneakUse;
import com.voidreclaimer.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * What a click with a Marking or a Stencil in hand would paint and where, for the outline ({@code client/render/MarkingGhost}; the owner's answer
 * n1225h-idea-marking-outline, 2026-12-25): asked of the same rules as the click itself, so the two cannot part. {@code ring} is its place in the landing
 * circle it would make.
 */
public record NextMarking(BlockPos pos, BlockState state, Marking marking, DyeColor color, MarkRing ring) {
    /** Null when the click would paint nothing. */
    @Nullable
    public static NextMarking of(Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof StencilItem) {
            return ofStencil(player, hit);
        }
        if (!(stack.getItem() instanceof MarkingItem) || !player.mayBuild()) {
            return null;
        }
        Level level = player.level();
        Marking picked = MarkingChoice.of(player);
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!player.isSecondaryUseActive() && state.getBlock() instanceof MarkingBlock && level.getBlockEntity(pos) instanceof MarkingBlockEntity there && !there.marking().equals(picked)) {
            return at(level, pos, MarkingBlock.over(state, level, new UseOnContext(player, hand, hit), picked), picked, there.paint().colorAs(picked));
        }
        NextPlaced next = NextPlaced.of(new BlockPlaceContext(player, hand, stack, hit));
        return next == null ? null : at(level, next.pos(), next.state(), picked, picked.plain());
    }

    /** The Stencil paints into the plate's side: shown as a sheet that lies on it, in the space before it. */
    @Nullable
    private static NextMarking ofStencil(Player player, BlockHitResult hit) {
        BlockPos plate = hit.getBlockPos();
        Direction facing = hit.getDirection();
        if (FlightSneakUse.sneaking(player) || !StencilItem.takes(player, plate)) {
            return null;
        }
        Marking picked = MarkingChoice.of(player);
        StenciledPlateBlockEntity.Side next = StenciledPlateBlock.next(player.level(), plate, facing, picked, player.getDirection());
        return next == null ? null : new NextMarking(plate.relative(facing), next.lies().in(ModBlocks.MARKING.get().defaultBlockState()), picked, next.paint().color(),
                ring(plate, next.lies(), picked, StenciledPlateBlockEntity.near(player.level(), facing)));
    }

    private static NextMarking at(Level level, BlockPos pos, BlockState state, Marking marking, DyeColor color) {
        return new NextMarking(pos.immutable(), state, marking, color, ring(pos, Lying.of(state), marking, MarkingBlock.near(level, state.getValue(MarkingBlock.FACING))));
    }

    private static MarkRing ring(BlockPos pos, Lying lies, Marking marking, PaintedFace.Near near) {
        MarkRing ring = marking.circle() ? PaintedFace.wouldJoin(pos, lies, marking, near) : null;
        return ring == null ? MarkRing.ALONE : ring;
    }
}
