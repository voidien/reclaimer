package com.voidreclaimer.api.control;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A join across a gap that a world-standing station's grid follows (Grid part 2b), registered in {@code void_reclaimer:grid_join} (a code
 * registry): given a block entity, the places it is joined to that do not touch it, such as the other ends of a Create chain conveyor's
 * chains. The grid's walk ({@code control.CarrierWalk}) asks every registered join of every block entity it meets, on the station and on
 * its carriers; a place joined to is walked as a carrier is, so the blocks touching it on a face join the grid, and its own carriers and
 * joins are followed. A join need not be given back from the other end.
 *
 * <p>Called on the server thread, with the block entity loaded. A join reads only the block entity's own data: it never reads the level
 * and never loads a chunk. The places it gives are absolute (world or plot positions in the block entity's level), and the grid follows
 * only those whose chunk is loaded now; the rest are left out, never loaded. Give an empty collection for a block entity it is not for:
 * {@link #of} does that by class.
 */
@FunctionalInterface
public interface GridJoin {
    /** The places {@code blockEntity} is joined to across a gap, absolute; empty when it has none or this join is not for it. Never null. */
    Collection<BlockPos> joins(BlockEntity blockEntity);

    /** A join for the block entities that are instances of {@code target} (a subclass's included), giving {@code joins} of each. */
    static <T extends BlockEntity> GridJoin of(Class<T> target, Function<T, ? extends Collection<BlockPos>> joins) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(joins, "joins");
        return blockEntity -> target.isInstance(blockEntity) ? joins.apply(target.cast(blockEntity)) : List.of();
    }
}
